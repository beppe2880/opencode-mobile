package io.github.beppe2880.opencodemobile.core.domain

/**
 * A saved OpenCode server. [secret] is either the server password or a paired session token.
 * [baseUrl] is the address in use; [addresses] are every address the server reported (LAN, VPN,
 * OpenTunnel), among which the app picks the route automatically; [networkRoutes] remembers
 * the address that worked on each network the phone was on. [chosenUrl] is the direct address the
 * user typed or paired with, always tried first; null when that was the OpenTunnel relay, and for
 * servers saved before it was kept (a direct HTTPS [baseUrl] then takes its place). [headers] are sent with every request
 * to the server, such as a Cloudflare Access service token ([CloudflareAccess]); they are secrets
 * like [secret].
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
    val headers: Map<String, String> = emptyMap(),
    val chosenUrl: String? = null,
) {
    /** Whether requests to [other] go to the same address with the same credentials. */
    fun connectsLike(other: ServerProfile): Boolean =
        baseUrl == other.baseUrl && secret == other.secret && headers == other.headers

    /** Whether the server is reached with a Cloudflare Access service token. */
    val usesCloudflareAccess: Boolean get() = CloudflareAccess.CLIENT_ID in headers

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

/**
 * A Cloudflare Access (Zero Trust) service token: two headers that let the app through Access, which
 * otherwise wants an interactive browser login before any request reaches the server.
 */
object CloudflareAccess {
    const val CLIENT_ID = "CF-Access-Client-Id"
    const val CLIENT_SECRET = "CF-Access-Client-Secret"

    /** The headers of a service token; empty when either part is blank. */
    fun headers(clientId: String, clientSecret: String): Map<String, String> {
        val id = clientId.trim()
        val secret = clientSecret.trim()
        return if (id.isEmpty() || secret.isEmpty()) emptyMap() else mapOf(CLIENT_ID to id, CLIENT_SECRET to secret)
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
     * address; the QR code of `opencode pair` and OpenCode Desktop lists the addresses of the
     * server, so the ones after [baseUrl] are in [otherUrls] and the client picks the first
     * reachable one.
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

    /** Recognized as a pairing code or link, but there is no server in it to pair with. */
    data class Unusable(val problem: PairingProblem) : ConnectTarget
}

enum class PairingProblem {
    /** Cut off or altered while copying. */
    Damaged,

    /** Only a code, without the address of a server: OpenCode Link finds it peer to peer. */
    NoAddress,
}
