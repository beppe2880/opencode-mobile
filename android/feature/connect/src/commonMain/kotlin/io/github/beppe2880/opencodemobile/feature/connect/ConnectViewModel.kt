package io.github.beppe2880.opencodemobile.feature.connect

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.CloudflareAccess
import io.github.beppe2880.opencodemobile.core.domain.ConnectTarget
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.LocalRuntimeState
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PairingProblem
import io.github.beppe2880.opencodemobile.core.domain.RuntimeInstaller
import io.github.beppe2880.opencodemobile.core.domain.ServerAddresses
import io.github.beppe2880.opencodemobile.core.domain.ServerDiscovery
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceAnswer
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceServer
import io.github.beppe2880.opencodemobile.core.domain.UpdateDownloadProgress
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import io.github.beppe2880.opencodemobile.feature.connect.resources.Res
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_access_incomplete
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_code_required
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_loopback
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_no_reachable_url
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_pairing_damaged
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_pairing_no_address
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_password_required
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_url_invalid
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_error_url_required
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_paste_invalid
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_scan_invalid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val PROBE_TIMEOUT_MS = 4_000L

class ConnectViewModel(
    private val servers: ServerRepository,
    private val discovery: ServerDiscovery,
    /** Null, or not [ThisDeviceServer.supported], where this build controls no companion. */
    private val thisDevice: ThisDeviceServer? = null,
    /** Null where this build cannot download the companion itself. */
    private val runtimeInstaller: RuntimeInstaller? = null,
) : BaseViewModel<ConnectState, ConnectEvent, ConnectEffect>(ConnectState()) {

    private var probeJob: Job? = null
    private var discoveryJob: Job? = null
    private var downloadJob: Job? = null

    init {
        viewModelScope.launch {
            combine(servers.servers, servers.activeServer) { list, active -> list to active?.id }
                .collect { (list, activeId) -> updateState { it.copy(servers = list, activeServerId = activeId) } }
        }
        discover()
        if (thisDevice != null) {
            viewModelScope.launch { thisDevice.offered.collect { offered -> updateState { it.copy(thisDeviceOffered = offered) } } }
            viewModelScope.launch {
                thisDevice.shown.collect { shown ->
                    if (!shown) {
                        downloadJob?.cancel()
                        updateState { it.copy(thisDevice = null, thisDeviceFocus = false) }
                    } else if (openThisDevice()) {
                        refreshThisDevice()
                    }
                }
            }
        }
    }

    private fun discover() {
        discoveryJob?.cancel()
        updateState { it.copy(discovering = true, discovered = emptyList()) }
        discoveryJob = viewModelScope.launch {
            discovery.discover()
                .catch { /* No network or no permission: discovery is best effort. */ }
                .collect { url ->
                    updateState { if (url in it.discovered) it else it.copy(discovered = it.discovered + url) }
                }
            updateState { it.copy(discovering = false) }
        }
    }

    private fun useDiscovered(baseUrl: String) {
        updateState {
            it.copy(url = baseUrl, method = AuthMethod.PairingCode, secret = "", urlError = null, secretError = null, submitError = null, probe = null)
        }
        sendEffect(ConnectEffect.FocusSecret)
    }

    override fun onEvent(event: ConnectEvent) {
        when (event) {
            is ConnectEvent.UrlChanged -> onUrlChanged(event.value)
            is ConnectEvent.SecretChanged -> updateState {
                // Pairing codes tolerate stray whitespace; passwords keep spaces but lose pasted line breaks.
                val secret = if (it.method == AuthMethod.Password) event.value.trim('\r', '\n') else event.value.trim()
                it.copy(secret = secret, secretError = null, submitError = null)
            }
            is ConnectEvent.MethodChanged -> updateState {
                it.copy(method = event.method, secret = "", secretError = null, submitError = null, probe = null)
            }
            ConnectEvent.TestConnection -> testConnection()
            ConnectEvent.Submit -> submit()
            is ConnectEvent.LinkPasted -> applyLink(event.text, fromScanner = false)
            ConnectEvent.OpenScanner -> updateState { it.copy(scannerOpen = true) }
            ConnectEvent.CloseScanner -> updateState { it.copy(scannerOpen = false) }
            is ConnectEvent.QrScanned -> {
                updateState { it.copy(scannerOpen = false) }
                applyLink(event.text, fromScanner = true)
            }
            is ConnectEvent.SelectServer -> selectServer(event.serverId)
            is ConnectEvent.UseDiscovered -> useDiscovered(event.baseUrl)
            ConnectEvent.Rediscover -> discover()
            is ConnectEvent.SignInAgain -> signInAgain(event.serverId)
            ConnectEvent.EnableThisDevice -> thisDevice?.let { viewModelScope.launch { it.enableBeta() } }
            ConnectEvent.RefreshThisDevice -> refreshThisDevice()
            ConnectEvent.Resumed -> resumed()
            ConnectEvent.DownloadThisDevice -> downloadThisDevice()
            ConnectEvent.CancelThisDeviceDownload -> {
                downloadJob?.cancel()
                showDownload(null)
            }
            ConnectEvent.AllowThisDeviceInstall -> runtimeInstaller?.openInstallSettings()
            ConnectEvent.InstallThisDevice -> runtimeInstaller?.install()
            is ConnectEvent.StartThisDevice -> startThisDevice(event.name)
            is ConnectEvent.ConnectThisDevice -> connectThisDevice(event.name)
            ConnectEvent.StopThisDevice -> stopThisDevice()
            ConnectEvent.ShowAllWays -> updateState { it.copy(thisDeviceFocus = false) }
            ConnectEvent.ToggleAccess -> updateState { it.copy(accessOpen = !it.accessOpen) }
            // Tokens are pasted: stray whitespace and line breaks are never part of them.
            is ConnectEvent.AccessClientIdChanged -> updateState {
                it.copy(accessClientId = event.value.trim(), accessError = null, submitError = null, probe = null)
            }
            is ConnectEvent.AccessClientSecretChanged -> updateState {
                it.copy(accessClientSecret = event.value.trim(), accessError = null, submitError = null, probe = null)
            }
        }
    }

    private fun selectServer(serverId: String) {
        // Its password lives only while the server runs: ask the companion for the current one.
        if (serverId == ThisDevice.SERVER_ID && thisDevice?.supported == true) {
            openThisDevice()
            connectThisDevice(name = null)
            return
        }
        viewModelScope.launch {
            servers.activate(serverId)
            sendEffect(ConnectEffect.Connected)
        }
    }

    /** Adds the This device entry where this build can have one; false when it was already there or cannot be. */
    private fun openThisDevice(): Boolean {
        if (thisDevice?.supported != true || currentState.thisDevice != null) return false
        updateState { it.copy(thisDevice = ThisDeviceState(canDownload = runtimeInstaller != null)) }
        return true
    }

    /** Runs one This device action at a time, marked busy until it ends. */
    private fun thisDeviceAction(block: suspend (ThisDeviceServer) -> Unit) {
        val server = thisDevice ?: return
        if (currentState.thisDevice?.busy != false) return
        updateState { it.copy(thisDevice = it.thisDevice?.copy(busy = true, error = null)) }
        viewModelScope.launch {
            try {
                block(server)
            } finally {
                updateState { it.copy(thisDevice = it.thisDevice?.copy(busy = false)) }
            }
        }
    }

    private fun showThisDevice(state: LocalRuntimeState) = updateState {
        it.copy(thisDevice = it.thisDevice?.copy(status = state.toStatus(), port = (state as? LocalRuntimeState.Running)?.port))
    }

    private fun refreshThisDevice() = thisDeviceAction { server ->
        val answer = server.refresh()
        showThisDevice(answer)
        if (answer != LocalRuntimeState.Missing && currentState.thisDevice?.download == ThisDeviceDownload.Ready) {
            showDownload(null)
            runtimeInstaller?.deleteDownloaded()
        }
    }

    private fun resumed() {
        val device = currentState.thisDevice ?: return
        if (device.status != ThisDeviceStatus.Missing) return
        if (device.download == ThisDeviceDownload.NeedsPermission && runtimeInstaller?.canInstall() == true) {
            downloadThisDevice()
        } else {
            refreshThisDevice()
        }
    }

    private fun showDownload(download: ThisDeviceDownload?) = updateState { it.copy(thisDevice = it.thisDevice?.copy(download = download)) }

    /** Downloads the companion and opens the system installer, asking for the permission first. */
    private fun downloadThisDevice() {
        val installer = runtimeInstaller ?: return
        if (currentState.thisDevice?.download is ThisDeviceDownload.Running) return
        if (!installer.canInstall()) {
            showDownload(ThisDeviceDownload.NeedsPermission)
            return
        }
        showDownload(ThisDeviceDownload.Running(0, 0))
        downloadJob = viewModelScope.launch {
            try {
                installer.download().collect { progress ->
                    when (progress) {
                        is UpdateDownloadProgress.Progress -> showDownload(ThisDeviceDownload.Running(progress.downloaded, progress.total))
                        UpdateDownloadProgress.Done -> {
                            showDownload(ThisDeviceDownload.Ready)
                            installer.install()
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Offline, no build for this phone, or the checksums did not match.
                showDownload(ThisDeviceDownload.Failed)
            }
        }
    }

    private fun startThisDevice(name: String) = thisDeviceAction { server ->
        showThisDevice(LocalRuntimeState.Starting)
        useThisDevice(server.start(name))
    }

    private fun connectThisDevice(name: String?) = thisDeviceAction { server ->
        useThisDevice(server.connect(name))
    }

    private fun useThisDevice(answer: ThisDeviceAnswer) {
        showThisDevice(answer.state)
        answer.connection?.fold(
            onSuccess = { sendEffect(ConnectEffect.Connected) },
            onFailure = { error -> updateState { it.copy(thisDevice = it.thisDevice?.copy(error = error.toUiText())) } },
        )
    }

    private fun stopThisDevice() = thisDeviceAction { server ->
        showThisDevice(LocalRuntimeState.Stopping)
        showThisDevice(server.stop())
    }

    private fun signInAgain(serverId: String) {
        // The server on this device has no password to type: its entry shows what the companion reports.
        if (serverId == ThisDevice.SERVER_ID && thisDevice?.supported == true) {
            openThisDevice()
            updateState { it.copy(thisDeviceFocus = true, signingInTo = null) }
            refreshThisDevice()
            return
        }
        // Asked again when the screen is recreated: keep what was typed.
        if (currentState.signingInTo?.id == serverId) return
        viewModelScope.launch {
            servers.loaded.first { it }
            val profile = servers.servers.value.firstOrNull { it.id == serverId } ?: return@launch
            // Signing in updates this profile (same address): it keeps its name, drafts and sessions.
            discoveryJob?.cancel()
            probeJob?.cancel()
            updateState {
                it.copy(
                    url = profile.chosenUrl ?: profile.baseUrl,
                    method = if (profile.credential == CredentialKind.Password) AuthMethod.Password else AuthMethod.PairingCode,
                    secret = "",
                    urlError = null,
                    secretError = null,
                    submitError = null,
                    probe = null,
                    discovering = false,
                    discovered = emptyList(),
                    signingInTo = profile,
                    accessOpen = profile.usesCloudflareAccess,
                    accessClientId = "",
                    accessClientSecret = "",
                    accessError = null,
                )
            }
            sendEffect(ConnectEffect.FocusSecret)
        }
    }

    private fun onUrlChanged(value: String) {
        // A full pairing link typed or pasted in the URL field fills both fields; the text of an
        // `opencode pair` QR code (copied by another scanner app) pairs like a scan.
        val looksLikePairing = "/auth/connect/" in value || "/pair#" in value || value.trimStart().let { it.startsWith("{") || it.startsWith("opencode") }
        val target = value.takeIf { looksLikePairing }?.let(servers::parseConnectTarget)
        if (target is ConnectTarget.Pairing && target.otherUrls.isNotEmpty()) {
            applyLink(value, fromScanner = false)
            return
        }
        if (target is ConnectTarget.Pairing) {
            updateState {
                it.copy(
                    url = target.baseUrl,
                    method = AuthMethod.PairingCode,
                    secret = target.code,
                    urlError = null,
                    secretError = null,
                    probe = null,
                    submitError = null,
                )
            }
            return
        }
        updateState { it.copy(url = value, urlError = null, probe = null, submitError = null) }
    }

    private fun applyLink(text: String?, fromScanner: Boolean) {
        val target = text?.let(servers::parseConnectTarget)
        when (target) {
            is ConnectTarget.Pairing -> {
                updateState {
                    it.copy(
                        url = target.baseUrl,
                        method = AuthMethod.PairingCode,
                        secret = target.code,
                        urlError = null,
                        secretError = null,
                        submitError = null,
                        probe = null,
                    )
                }
                // Plain HTTP towards a public host waits for the user, who reads the warning first.
                if (target.otherUrls.isNotEmpty()) {
                    pairWithReachableUrl(target.urls)
                } else if (!isPublicCleartext(target.baseUrl)) {
                    submit()
                }
            }
            is ConnectTarget.Url -> {
                updateState { it.copy(url = target.baseUrl, urlError = null, submitError = null, probe = null) }
                sendEffect(ConnectEffect.FocusSecret)
            }
            is ConnectTarget.Unusable -> sendEffect(ConnectEffect.ShowMessage(target.problem.message()))
            null -> sendEffect(
                ConnectEffect.ShowMessage(
                    UiText.Resource(if (fromScanner) Res.string.connect_scan_invalid else Res.string.connect_paste_invalid),
                ),
            )
        }
    }

    /**
     * The `opencode pair` QR code lists every server address; most are unreachable from the
     * phone (Docker bridges, loopback, other networks). Probe them all at once and pair through
     * the first one in the server's order that answers, so the one-time code is spent only once.
     * Over plain HTTP towards a public host it only fills the form: the user sees the warning
     * and pairs from there.
     */
    private fun pairWithReachableUrl(urls: List<String>) {
        if (currentState.submitting) return
        probeJob?.cancel()
        updateState { it.copy(submitting = true) }
        viewModelScope.launch {
            val reachable = firstReachable(urls)
            updateState {
                it.copy(
                    submitting = false,
                    url = reachable ?: it.url,
                    submitError = when {
                        reachable != null -> null
                        urls.all(ServerAddresses::isLoopback) -> UiText.Resource(Res.string.connect_error_loopback)
                        else -> UiText.Resource(Res.string.connect_error_no_reachable_url)
                    },
                )
            }
            if (reachable != null && !isPublicCleartext(reachable)) submit()
        }
    }

    private suspend fun firstReachable(urls: List<String>): String? = coroutineScope {
        val headers = accessHeaders() ?: emptyMap()
        val checks = urls.map { url ->
            async {
                // Unauthorized still proves the server answers on this address, and so does
                // Cloudflare Access in front of it: pairing then tells why it is refused.
                val result = withTimeoutOrNull(PROBE_TIMEOUT_MS) { servers.probe(url, null, headers) }
                val error = result?.exceptionOrNull()
                result != null && (result.isSuccess || error is OpenCodeError.Unauthorized || error is OpenCodeError.AccessBlocked)
            }
        }
        val index = checks.indexOfFirst { it.await() }
        checks.forEach { it.cancel() }
        urls.getOrNull(index)
    }

    /** Returns the normalized base URL or sets a field error. */
    private fun validatedUrl(): String? {
        val raw = currentState.url.trim()
        if (raw.isEmpty()) {
            updateState { it.copy(urlError = UiText.Resource(Res.string.connect_error_url_required)) }
            return null
        }
        val error = when (val target = servers.parseConnectTarget(raw)) {
            is ConnectTarget.Pairing -> return target.baseUrl
            is ConnectTarget.Url -> return target.baseUrl
            is ConnectTarget.Unusable -> target.problem.message()
            null -> UiText.Resource(Res.string.connect_error_url_invalid)
        }
        updateState { it.copy(urlError = error) }
        return null
    }

    /**
     * The typed Cloudflare Access service token: empty when both fields are empty, null (with a
     * field error) when only one of them is filled in.
     */
    private fun accessHeaders(): Map<String, String>? {
        val state = currentState
        if (state.accessClientId.isEmpty() && state.accessClientSecret.isEmpty()) return emptyMap()
        val headers = CloudflareAccess.headers(state.accessClientId, state.accessClientSecret)
        if (headers.isEmpty()) {
            updateState { it.copy(accessOpen = true, accessError = UiText.Resource(Res.string.connect_access_incomplete)) }
            return null
        }
        return headers
    }

    /** Cloudflare Access refused the request: the token fields are where to act. */
    private fun revealAccessOn(error: Throwable) {
        if (error is OpenCodeError.AccessBlocked) updateState { it.copy(accessOpen = true) }
    }

    private fun testConnection() {
        val base = validatedUrl() ?: return
        val headers = accessHeaders() ?: return
        val state = currentState
        val password = state.secret.takeIf { state.method == AuthMethod.Password && it.isNotEmpty() }
        probeJob?.cancel()
        updateState { it.copy(url = base, probing = true, probe = null, submitError = null) }
        probeJob = viewModelScope.launch {
            val result = servers.probe(base, password, headers).fold(
                onSuccess = { ProbeResult.Reachable(it.version) },
                onFailure = { error ->
                    revealAccessOn(error)
                    if (error is OpenCodeError.Unauthorized && password == null) ProbeResult.NeedsPairing
                    else ProbeResult.Failed(error.toUiText(base))
                },
            )
            updateState { it.copy(probing = false, probe = result) }
        }
    }

    private fun submit() {
        if (currentState.submitting) return
        val base = validatedUrl()
        val state = currentState
        val secretMissing = if (state.method == AuthMethod.PairingCode) state.secret.isBlank() else state.secret.isEmpty()
        if (secretMissing) {
            updateState {
                it.copy(
                    secretError = UiText.Resource(
                        if (state.method == AuthMethod.PairingCode) Res.string.connect_error_code_required else Res.string.connect_error_password_required,
                    ),
                )
            }
        }
        val headers = accessHeaders()
        if (base == null || secretMissing || headers == null) return
        probeJob?.cancel()
        updateState { it.copy(url = base, submitting = true, probing = false, submitError = null) }
        viewModelScope.launch {
            val result = when (state.method) {
                AuthMethod.PairingCode -> servers.pair(base, state.secret, null, headers)
                AuthMethod.Password -> servers.addWithPassword(base, state.secret, null, headers)
            }
            result.fold(
                onSuccess = {
                    updateState { it.copy(submitting = false, secret = "", accessClientId = "", accessClientSecret = "") }
                    sendEffect(ConnectEffect.Connected)
                },
                onFailure = { error ->
                    revealAccessOn(error)
                    val message = error.toUiText(base)
                    val secretRelated = error is OpenCodeError.Unauthorized || error is OpenCodeError.PairingFailed
                    updateState {
                        it.copy(
                            submitting = false,
                            secretError = if (secretRelated) message else null,
                            submitError = if (secretRelated) null else message,
                        )
                    }
                },
            )
        }
    }
}

private fun PairingProblem.message(): UiText = UiText.Resource(
    when (this) {
        PairingProblem.Damaged -> Res.string.connect_error_pairing_damaged
        PairingProblem.NoAddress -> Res.string.connect_error_pairing_no_address
    },
)

/** On a phone a loopback address is the phone itself: the usual cause is a link meant for the computer. */
private fun Throwable.toUiText(baseUrl: String): UiText =
    if (this is OpenCodeError.Unreachable && ServerAddresses.isLoopback(baseUrl)) UiText.Resource(Res.string.connect_error_loopback) else toUiText()

private fun LocalRuntimeState.toStatus(): ThisDeviceStatus = when (this) {
    LocalRuntimeState.Missing -> ThisDeviceStatus.Missing
    LocalRuntimeState.Unsupported -> ThisDeviceStatus.Unsupported
    LocalRuntimeState.NoAnswer -> ThisDeviceStatus.NoAnswer
    LocalRuntimeState.Unavailable -> ThisDeviceStatus.Unavailable
    LocalRuntimeState.Stopped -> ThisDeviceStatus.Stopped
    LocalRuntimeState.Starting -> ThisDeviceStatus.Starting
    LocalRuntimeState.Stopping -> ThisDeviceStatus.Stopping
    LocalRuntimeState.Failed -> ThisDeviceStatus.Failed
    is LocalRuntimeState.Running -> ThisDeviceStatus.Running
}
