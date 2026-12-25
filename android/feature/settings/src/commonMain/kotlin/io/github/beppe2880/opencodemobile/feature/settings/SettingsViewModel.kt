package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.APP_REPOSITORY_URL
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.CloudflareAccess
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.GitHubStarRepository
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsRepository
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsStatus
import io.github.beppe2880.opencodemobile.core.domain.ServerLink
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.SpeechToTextRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalFontRepository
import io.github.beppe2880.opencodemobile.core.domain.TranscriptionError
import io.github.beppe2880.opencodemobile.core.domain.WifiNetworks
import io.github.beppe2880.opencodemobile.core.domain.chosen
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontException
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontFile
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontProblem
import io.github.beppe2880.opencodemobile.core.domain.reset
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import io.github.beppe2880.opencodemobile.core.ui.theme.loadFontFamily
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.customize.area
import io.github.beppe2880.opencodemobile.feature.settings.customize.listedParts
import io.github.beppe2880.opencodemobile.feature.settings.customize.listedWith
import io.github.beppe2880.opencodemobile.feature.settings.customize.options
import io.github.beppe2880.opencodemobile.feature.settings.customize.withDefault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(
    private val servers: ServerRepository,
    private val settings: SettingsRepository,
    appInfo: AppInfo,
    private val stt: SpeechToTextRepository,
    private val star: GitHubStarRepository,
    /** The category to open first, from a link into Settings; null for the first page. */
    initialArea: SettingsArea? = null,
    private val wifi: WifiNetworks = WifiNetworks { null },
    /** The connection of the active server, to tell a rejected sign-in apart. */
    connection: Flow<ConnectionState> = emptyFlow(),
    /** The saved servers connected now, to mark them in the list. */
    links: Flow<Map<String, ServerLink>> = emptyFlow(),
    private val fonts: TerminalFontRepository = TerminalFontRepository.InMemory(),
    /** The option to open first, from a link to it: Back returns to where the link was. */
    initialOption: SettingOption? = null,
    private val nerdFonts: NerdFontsRepository = NerdFontsRepository.None,
    /** Whether, and how, the system can draw a font file. */
    private val fontFamily: (ByteArray) -> FontFamily? = ::loadFontFamily,
    /** Connects again to a server that Cloudflare Access refused. */
    private val reconnect: (serverId: String) -> Unit = {},
) : BaseViewModel<SettingsState, SettingsEvent, SettingsEffect>(
    SettingsState(
        appVersion = appInfo.versionName,
        apiVersion = appInfo.apiVersion,
        hasBetaFeatures = appInfo.hasBetaFeatures,
        updateTarget = appInfo.updateTarget,
        area = initialOption?.area ?: initialArea,
        selected = initialOption?.part ?: initialArea?.let { listedParts(it, settings.settings.value).firstOrNull() },
        focus = initialOption,
    ),
) {
    /** Still on the page a link opened. */
    private var linked = initialOption != null
    private var probeJob: Job? = null
    private var sttJob: Job? = null
    private var accessJob: Job? = null

    /** The switch asked for the notification permission and turns on once it is granted. */
    private var awaitingPermission = false

    init {
        viewModelScope.launch { servers.servers.collect { list -> updateState { it.copy(servers = list) } } }
        viewModelScope.launch { settings.settings.collect { s -> updateState { it.copy(settings = s) } } }
        viewModelScope.launch { stt.savedKeys.collect { keys -> updateState { it.copy(sttKeys = keys) } } }
        viewModelScope.launch { star.state.collect { s -> updateState { it.copy(starred = s.thanked) } } }
        viewModelScope.launch { links.collect { l -> updateState { it.copy(serverLinks = l) } } }
        viewModelScope.launch {
            nerdFonts.status.collect { status ->
                updateState { it.copy(nerdFonts = status) }
                val file = if (status == NerdFontsStatus.Ready) nerdFonts.read() else null
                updateState { it.copy(nerdFontsFile = file) }
            }
        }
        viewModelScope.launch { fonts.fonts.collect { f -> updateState { it.copy(importedFonts = f) } } }
        viewModelScope.launch {
            settings.settings.distinctUntilChangedBy { it.terminalFont to it.terminalFontFile }.collect { chosen ->
                val font = fonts.chosen(chosen)
                updateState { it.copy(terminalFont = font) }
            }
        }
        viewModelScope.launch {
            connection.collect { c ->
                val blocked = c == ConnectionState.AccessBlocked
                updateState { it.copy(signInExpired = c == ConnectionState.Unauthorized || blocked, accessBlocked = blocked) }
            }
        }
        viewModelScope.launch {
            servers.activeServer.distinctUntilChangedBy { it?.id }.collect { active ->
                updateState { it.copy(activeServerId = active?.id) }
                probe(active)
            }
        }
    }

    override fun onEvent(event: SettingsEvent) {
        when (event) {
            SettingsEvent.Back -> if (currentState.area != null) closeArea() else sendEffect(SettingsEffect.NavigateBack)
            SettingsEvent.Leave -> sendEffect(SettingsEffect.NavigateBack)
            SettingsEvent.AddServer -> sendEffect(SettingsEffect.OpenConnect)
            SettingsEvent.OpenUsage -> sendEffect(SettingsEffect.OpenUsage)
            is SettingsEvent.OpenAssistant -> sendEffect(SettingsEffect.OpenAssistant(event.request))
            SettingsEvent.OpenWhatsNew -> sendEffect(SettingsEffect.OpenWhatsNew)
            SettingsEvent.StarOnGitHub -> {
                sendEffect(SettingsEffect.OpenUrl(APP_REPOSITORY_URL))
                viewModelScope.launch { star.starred() }
            }
            is SettingsEvent.OpenArea -> {
                linked = false
                val part = event.part ?: event.option?.part ?: listedParts(event.area, currentState.settings).firstOrNull()
                if (event.option?.listedWith(currentState.settings) == false) {
                    updateState { it.copy(developerPrompt = DeveloperPrompt(event.area, part, event.option)) }
                } else {
                    updateState { it.copy(area = event.area, selected = part, focus = event.option) }
                }
            }
            SettingsEvent.ConfirmDeveloperMode -> {
                val prompt = currentState.developerPrompt ?: return
                update { it.copy(developerMode = true) }
                updateState { it.copy(developerPrompt = null, area = prompt.area, selected = prompt.part, focus = prompt.option) }
            }
            SettingsEvent.CloseArea -> closeArea()
            // A part of another group (the composer in the chat) opens that group.
            is SettingsEvent.SelectPart -> updateState {
                if (event.part.listedWith(it.settings)) {
                    it.copy(area = event.part.area, selected = event.part, focus = null)
                } else {
                    it.copy(developerPrompt = DeveloperPrompt(event.part.area, event.part))
                }
            }
            is SettingsEvent.PreviewRunning -> updateState { it.copy(running = event.running) }
            is SettingsEvent.QueryChanged -> updateState { it.copy(query = event.query) }
            is SettingsEvent.SelectServer -> viewModelScope.launch {
                servers.activate(event.serverId)
                // Finish persisting the selection before leaving this ViewModel's scope.
                if (event.returnToSessions) sendEffect(SettingsEffect.NavigateBack)
            }
            is SettingsEvent.RequestRename -> updateState { it.copy(renaming = event.server) }
            is SettingsEvent.RequestRemove -> updateState { it.copy(removing = event.server) }
            is SettingsEvent.SignInAgain -> sendEffect(SettingsEffect.SignInAgain(event.serverId))
            is SettingsEvent.RequestAccess -> updateState { it.copy(editingAccess = event.server, accessSaving = false, accessError = null) }
            is SettingsEvent.EditAccess -> editAccess(event.serverId)
            is SettingsEvent.SaveAccess -> saveAccess(CloudflareAccess.headers(event.clientId, event.clientSecret))
            SettingsEvent.RemoveAccess -> saveAccess(emptyMap())
            SettingsEvent.DismissDialog -> {
                accessJob?.cancel()
                if (currentState.editingAccess != null) sendEffect(SettingsEffect.AccessClosed)
                updateState {
                    it.copy(
                        renaming = null,
                        removing = null,
                        resetting = false,
                        resettingArea = null,
                        developerPrompt = null,
                        editingAccess = null,
                        accessSaving = false,
                        accessError = null,
                        // A font being copied is finished, not dropped halfway.
                        fontPreview = it.fontPreview.takeIf { _ -> it.fontImporting },
                        fontProblem = null,
                        renamingFont = null,
                        removingFont = null,
                    )
                }
            }
            SettingsEvent.RequestReset -> updateState { it.copy(resetting = true) }
            SettingsEvent.ConfirmReset -> {
                updateState { it.copy(resetting = false) }
                update { it.reset() }
            }
            is SettingsEvent.RequestResetArea -> updateState { it.copy(resettingArea = event.area) }
            SettingsEvent.ConfirmResetArea -> {
                val area = currentState.resettingArea ?: return
                updateState { it.copy(resettingArea = null) }
                if (area == SettingsArea.VoiceInput) clearSttTest()
                update { (area.options - SettingOption.DeveloperMode).fold(it, AppSettings::withDefault) }
            }
            is SettingsEvent.ConfirmRename -> {
                val server = currentState.renaming ?: return
                updateState { it.copy(renaming = null) }
                if (event.name.isNotBlank() && event.name != server.name) {
                    viewModelScope.launch { servers.rename(server.id, event.name.trim()) }
                }
            }
            SettingsEvent.ConfirmRemove -> {
                val server = currentState.removing ?: return
                updateState { it.copy(removing = null) }
                viewModelScope.launch { servers.remove(server.id) }
            }
            is SettingsEvent.NotificationsChanged -> when {
                !event.enabled || currentState.notificationsAllowed -> update { it.copy(notifications = event.enabled) }
                else -> {
                    awaitingPermission = true
                    sendEffect(
                        if (currentState.notificationsBlocked) SettingsEffect.OpenNotificationSettings
                        else SettingsEffect.RequestNotificationPermission,
                    )
                }
            }
            is SettingsEvent.NotificationAccess -> {
                updateState {
                    it.copy(
                        notificationsAllowed = event.allowed,
                        notificationsBlocked = !event.allowed && (event.blocked || it.notificationsBlocked),
                    )
                }
                // Granting the permission asked for by the switch turns notifications on.
                if (event.allowed && awaitingPermission) update { it.copy(notifications = true) }
                if (event.allowed || event.blocked) awaitingPermission = false
            }
            is SettingsEvent.SaveSttKey -> {
                val provider = settings.settings.value.sttProvider
                clearSttTest()
                viewModelScope.launch { stt.saveKey(provider, event.key) }
            }
            SettingsEvent.RemoveSttKey -> {
                val provider = settings.settings.value.sttProvider
                clearSttTest()
                viewModelScope.launch { stt.removeKey(provider) }
            }
            SettingsEvent.TestStt -> {
                sttJob?.cancel()
                updateState { it.copy(sttTest = SttTest.Running) }
                sttJob = viewModelScope.launch {
                    val result = stt.test()
                    updateState {
                        it.copy(
                            sttTest = result.exceptionOrNull()?.let { e ->
                                SttTest.Failed(e as? TranscriptionError ?: TranscriptionError.Network(e))
                            } ?: SttTest.Passed,
                        )
                    }
                }
            }
            SettingsEvent.LoadSttModels -> {
                val provider = settings.settings.value.sttProvider
                if (currentState.sttModelsLoading) return
                updateState { it.copy(sttModelsLoading = true) }
                viewModelScope.launch {
                    val models = stt.listModels(provider).getOrNull()
                    updateState { state ->
                        state.copy(
                            sttModelsLoading = false,
                            sttListedModels = if (models.isNullOrEmpty()) state.sttListedModels else state.sttListedModels + (provider to models),
                        )
                    }
                }
            }
            SettingsEvent.AddCurrentWifi -> viewModelScope.launch {
                val name = wifi.currentName()
                updateState { it.copy(wifiNameMissing = name == null) }
                if (name != null) settings.update { it.copy(appLockTrustedWifi = (it.appLockTrustedWifi + name).distinct()) }
            }
            SettingsEvent.PickFont -> sendEffect(SettingsEffect.PickFont)
            is SettingsEvent.FontPicked -> previewFont(event.name, event.bytes)
            SettingsEvent.ConfirmFont -> importFont()
            is SettingsEvent.RequestRenameFont -> updateState { it.copy(renamingFont = event.font) }
            is SettingsEvent.ConfirmRenameFont -> {
                val font = currentState.renamingFont ?: return
                updateState { it.copy(renamingFont = null) }
                if (event.name.isNotBlank()) viewModelScope.launch { fonts.rename(font.id, event.name.trim()) }
            }
            is SettingsEvent.RequestRemoveFont -> updateState { it.copy(removingFont = event.font) }
            SettingsEvent.ConfirmRemoveFont -> {
                val font = currentState.removingFont ?: return
                updateState { it.copy(removingFont = null) }
                viewModelScope.launch {
                    // The default first: nothing ever looks for the file being removed.
                    settings.update { if (it.terminalFontFile == font.id) it.withDefault(SettingOption.TerminalFont) else it }
                    fonts.remove(font.id)
                }
            }
            SettingsEvent.DownloadNerdFonts -> nerdFonts.download()
            SettingsEvent.RemoveNerdFonts -> viewModelScope.launch { nerdFonts.remove() }
            // Switches and choices of a single setting.
            else -> {
                // A test speaks for the provider, address and model it was made with.
                if (event is SettingsEvent.SttProviderChanged || event is SettingsEvent.SttModelChanged || event is SettingsEvent.SttBaseUrlChanged) {
                    clearSttTest()
                }
                update { it.updatedBy(event) ?: it }
            }
        }
    }

    private fun previewFont(file: String, bytes: ByteArray?) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                if (bytes == null) return@withContext Result.failure(FontException(FontProblem.Unreadable))
                FontFile.inspect(bytes).mapCatching { info ->
                    val family = fontFamily(bytes) ?: throw FontException(FontProblem.Unsupported)
                    FontPreview(info.name ?: file.substringBeforeLast('.'), info.monospaced, bytes, family)
                }
            }
            updateState { it.copy(fontPreview = result.getOrNull(), fontProblem = result.exceptionOrNull()?.problem()) }
        }
    }

    private fun importFont() {
        val preview = currentState.fontPreview ?: return
        if (currentState.fontImporting) return
        updateState { it.copy(fontImporting = true) }
        viewModelScope.launch {
            val result = fonts.import(preview.name, preview.bytes)
            result.onSuccess { font -> settings.update { it.copy(terminalFontFile = font.id) } }
            updateState { it.copy(fontPreview = null, fontImporting = false, fontProblem = result.exceptionOrNull()?.problem()) }
        }
    }

    private fun Throwable.problem(): FontProblem = (this as? FontException)?.problem ?: FontProblem.Unreadable

    private fun editAccess(serverId: String) {
        // Asked again when the screen is recreated: keep the check in progress.
        if (currentState.editingAccess?.id == serverId) return
        viewModelScope.launch {
            servers.loaded.first { it }
            servers.servers.value.firstOrNull { it.id == serverId }?.let { onEvent(SettingsEvent.RequestAccess(it)) }
        }
    }

    /** Keeps [headers] for the server being edited once the server accepts them; empty removes the token. */
    private fun saveAccess(headers: Map<String, String>) {
        val server = currentState.editingAccess ?: return
        if (currentState.accessSaving || (headers.isEmpty() && !server.usesCloudflareAccess)) return
        updateState { it.copy(accessSaving = true, accessError = null) }
        accessJob = viewModelScope.launch {
            servers.setHeaders(server.id, headers).fold(
                onSuccess = {
                    // The same token can be accepted again, after its policy changed: nothing else would tell the stream.
                    if (headers.isNotEmpty()) reconnect(server.id)
                    updateState { it.copy(editingAccess = null, accessSaving = false) }
                    sendEffect(SettingsEffect.AccessClosed)
                },
                onFailure = { error -> updateState { it.copy(accessSaving = false, accessError = error.toUiText()) } },
            )
        }
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settings.update(transform) }
    }

    private fun clearSttTest() {
        sttJob?.cancel()
        updateState { it.copy(sttTest = null) }
    }

    private fun closeArea() {
        if (linked) sendEffect(SettingsEffect.NavigateBack)
        else updateState { it.copy(area = null, selected = null, focus = null) }
    }

    private fun probe(server: ServerProfile?) {
        probeJob?.cancel()
        if (server == null) {
            updateState { it.copy(serverVersion = null, serverVersionLoading = false) }
            return
        }
        updateState { it.copy(serverVersionLoading = true) }
        probeJob = viewModelScope.launch {
            val version = servers.probe(server.baseUrl, server.secret).getOrNull()?.version
            updateState { it.copy(serverVersion = version, serverVersionLoading = false) }
        }
    }
}
