package io.github.beppe2880.opencodemobile.feature.connect

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

enum class AuthMethod { PairingCode, Password }

@Immutable
sealed interface ProbeResult {
    data class Reachable(val version: String) : ProbeResult

    /** Server answered but needs the pairing code to authenticate. */
    data object NeedsPairing : ProbeResult
    data class Failed(val message: UiText) : ProbeResult
}

/** What the This device entry shows of the companion; never its password. */
enum class ThisDeviceStatus { Checking, Missing, Unsupported, NoAnswer, Unavailable, Stopped, Starting, Running, Stopping, Failed }

/** Downloading and installing the companion from inside the app. */
@Immutable
sealed interface ThisDeviceDownload {
    /** Android must allow this app to install apps first. */
    data object NeedsPermission : ThisDeviceDownload

    /** [total] is 0 until it is known. */
    data class Running(val downloaded: Long, val total: Long) : ThisDeviceDownload

    /** Downloaded: the system installer was opened, and can be opened again. */
    data object Ready : ThisDeviceDownload
    data object Failed : ThisDeviceDownload
}

@Immutable
data class ThisDeviceState(
    val status: ThisDeviceStatus = ThisDeviceStatus.Checking,
    /** The loopback port while [status] is Running. */
    val port: Int? = null,
    /** A start, stop or connection is in progress. */
    val busy: Boolean = false,
    /** Why connecting to the running server failed. */
    val error: UiText? = null,
    /** This build downloads the companion itself; otherwise its page opens in the browser. */
    val canDownload: Boolean = false,
    /** Null until the download is asked for, and again once the companion is installed. */
    val download: ThisDeviceDownload? = null,
)

@Immutable
data class ConnectState(
    val url: String = "",
    val method: AuthMethod = AuthMethod.PairingCode,
    val secret: String = "",
    val urlError: UiText? = null,
    val secretError: UiText? = null,
    val probing: Boolean = false,
    val probe: ProbeResult? = null,
    val submitting: Boolean = false,
    val submitError: UiText? = null,
    val servers: List<ServerProfile> = emptyList(),
    val activeServerId: String? = null,
    val scannerOpen: Boolean = false,
    /** Base URLs of OpenCode servers found on the local network, in the order they answered. */
    val discovered: List<String> = emptyList(),
    val discovering: Boolean = false,
    /** The saved server whose sign-in expired, when this screen signs in to it again. */
    val signingInTo: ServerProfile? = null,
    /** The server the companion app runs on this phone; null where this build cannot control one or does not show it ([io.github.beppe2880.opencodemobile.core.domain.ThisDeviceServer.shown]). */
    val thisDevice: ThisDeviceState? = null,
    /** This build can run a server on this phone as a beta feature, still turned off: offers to turn it on. */
    val thisDeviceOffered: Boolean = false,
    /**
     * Opened for the server on this phone (it stopped, or was never asked): only its status and
     * controls and the saved servers to switch to, never a sign-in form.
     */
    val thisDeviceFocus: Boolean = false,
    /** The optional Cloudflare Access service token fields are shown. */
    val accessOpen: Boolean = false,
    val accessClientId: String = "",
    val accessClientSecret: String = "",
    val accessError: UiText? = null,
) {
    /** Signing in again to a server that keeps its saved service token when the fields stay empty. */
    val accessSaved: Boolean get() = signingInTo?.usesCloudflareAccess == true

    val busy: Boolean get() = probing || submitting
    val canSubmit: Boolean get() = url.isNotBlank() && secret.isNotBlank() && !busy

    /** Found servers that are not saved yet. */
    val newDiscovered: List<String> get() = discovered.filterNot { url -> servers.any { it.baseUrl == url } }
}

sealed interface ConnectEvent {
    data class UrlChanged(val value: String) : ConnectEvent
    data class SecretChanged(val value: String) : ConnectEvent
    data class MethodChanged(val method: AuthMethod) : ConnectEvent
    data object TestConnection : ConnectEvent
    data object Submit : ConnectEvent
    data class LinkPasted(val text: String?) : ConnectEvent
    data object OpenScanner : ConnectEvent
    data object CloseScanner : ConnectEvent
    data class QrScanned(val text: String) : ConnectEvent
    data class SelectServer(val serverId: String) : ConnectEvent
    data class UseDiscovered(val baseUrl: String) : ConnectEvent
    data object Rediscover : ConnectEvent
    data object ToggleAccess : ConnectEvent
    data class AccessClientIdChanged(val value: String) : ConnectEvent
    data class AccessClientSecretChanged(val value: String) : ConnectEvent

    /** Opens the form for the saved server [serverId]: its address filled in, the secret empty. */
    data class SignInAgain(val serverId: String) : ConnectEvent

    /** Turns on the beta features, which show This device. */
    data object EnableThisDevice : ConnectEvent
    data object RefreshThisDevice : ConnectEvent

    /** Back on this screen, maybe from the system installer or the install permission. */
    data object Resumed : ConnectEvent
    data object DownloadThisDevice : ConnectEvent
    data object CancelThisDeviceDownload : ConnectEvent
    data object AllowThisDeviceInstall : ConnectEvent
    data object InstallThisDevice : ConnectEvent

    /** Starts the server on this phone, then connects to it; [name] names it when first saved. */
    data class StartThisDevice(val name: String) : ConnectEvent

    /** Connects to the server already running on this phone. */
    data class ConnectThisDevice(val name: String) : ConnectEvent
    data object StopThisDevice : ConnectEvent

    /** Leaves [ConnectState.thisDeviceFocus] for every way to connect a server. */
    data object ShowAllWays : ConnectEvent
}

sealed interface ConnectEffect {
    data object Connected : ConnectEffect
    data class ShowMessage(val message: UiText) : ConnectEffect
    data object FocusSecret : ConnectEffect
}
