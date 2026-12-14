package io.github.beppe2880.opencodemobile.core.domain

/**
 * A saved OpenCode server. [secret] is either the server password or a paired session token.
 * [baseUrl] is the address in use; [addresses] are every address the server reported (LAN, VPN,
 * OpenTunnel), among which the app picks the route automatically; [networkRoutes] remembers
 * the address that worked on each network the phone was on.
 */
data class ServerProfile(
    val id: String,
    val name: String,
    val baseUrl: String,
    val username: String = DEFAULT_USERNAME,
    val secret: String,
    val credential: CredentialKind,
    val addedAt: Long,
    val addresses: List<String> = emptyList(),
    val networkRoutes: Map<String, String> = emptyMap(),
) {
    /** How the server is reached; null unless it also has an OpenTunnel address to switch to. */
    val route: ServerRoute?
        get() = when {
            addresses.none(ServerAddresses::isTunnel) -> null
            ServerAddresses.isTunnel(baseUrl) -> ServerRoute.Remote
            else -> ServerRoute.Local
        }

    companion object {
        const val DEFAULT_USERNAME = "opencode"
    }
}

/** A direct address (LAN or VPN) or the OpenTunnel relay reaching the server from anywhere. */
enum class ServerRoute { Local, Remote }

enum class CredentialKind { Password, PairingToken }

data class ServerInfo(
    val version: String,
    val urls: List<String>,
    /** The server's temp folder (`paths.tmp`: `os.tmpdir()` + `/opencode`); null when not reported. */
    val tmp: String? = null,
)

/** Result of parsing anything the user can scan or paste to connect. */
sealed interface ConnectTarget {
    /**
     * A pairing code for a server. Links (`http(s)://host:port/auth/connect/<code>`) carry one
     * address; the `opencode pair` QR code lists every address of the server, so the ones after
     * [baseUrl] are in [otherUrls] and the client picks the first reachable one.
     */
    data class Pairing(
        val baseUrl: String,
        val code: String,
        val otherUrls: List<String> = emptyList(),
    ) : ConnectTarget {
        val urls: List<String> get() = listOf(baseUrl) + otherUrls
    }

    /** A bare server URL that still needs a password or pairing code. */
    data class Url(val baseUrl: String) : ConnectTarget
}
