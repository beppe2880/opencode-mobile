package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.ConnectTarget
import io.github.beppe2880.opencodemobile.core.domain.PairingProblem
import io.github.beppe2880.opencodemobile.core.domain.ServerAddresses
import io.ktor.http.parseQueryString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.io.encoding.Base64

/** Parses scanned QR codes, pasted links and typed hosts into a [ConnectTarget]. */
object ConnectLinkParser {

    const val DEFAULT_PORT = 4096

    private val DEEP_LINK = Regex("""^opencode(?:-ios)?://(?:pair|connect)(?:/([^?#]*))?(?:\?([^#]*))?(?:#(.*))?$""", RegexOption.IGNORE_CASE)

    /** The code OpenCode Link shows: 16 bytes in base64url, without any server address. */
    private val LINK_TOKEN = Regex("^[A-Za-z0-9_-]{21}[AQgw]$")

    fun parse(raw: String): ConnectTarget? {
        val text = raw.trim()
        if (text.startsWith("{")) return parsePairQr(text)
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null
        DEEP_LINK.matchEntire(text)?.let { return parseDeepLink(it) }
        val withScheme = if ("://" in text) text else "http://$text"
        val url = HttpUrl.parse(withScheme) ?: return null
        if (url.host.isBlank()) return null

        val segments = url.pathSegments.filter { it.isNotEmpty() }
        // The OpenCode website is never a server: only its pairing page carries one, in the fragment.
        if (url.host == "opencode.ai" || url.host == "www.opencode.ai") {
            return if (segments.firstOrNull() == "pair") parsePairFragment(text.substringAfter('#', "")) else null
        }
        val connectIndex = segments.indexOf("connect")
        val base = baseUrl(url, explicitPort = "://" in text || hasExplicitPort(text))
        if (connectIndex > 0 && segments[connectIndex - 1] == "auth") {
            val code = segments.getOrNull(connectIndex + 1)?.takeIf { it.isNotBlank() } ?: return damaged
            return ConnectTarget.Pairing(base, code)
        }
        return ConnectTarget.Url(base)
    }

    /** Normalizes a server URL to `scheme://host:port` without a trailing slash. */
    fun normalizeBaseUrl(raw: String): String? = when (val target = parse(raw)) {
        is ConnectTarget.Pairing -> target.baseUrl
        is ConnectTarget.Url -> target.baseUrl
        is ConnectTarget.Unusable, null -> null
    }

    /**
     * The QR code of `opencode pair` and OpenCode Desktop:
     * `{"code":"…","urls":["http://192.168.1.20:4096", …]}`, with every address of the server.
     */
    private fun parsePairQr(text: String): ConnectTarget? {
        val json = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return damaged
        val code = (json["code"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
        val urls = (json["urls"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
        return pairing(code, urls)
    }

    /** `https://opencode.ai/pair#<payload>`: the QR code JSON in base64url, or an OpenCode Link code. */
    private fun parsePairFragment(fragment: String): ConnectTarget {
        if (LINK_TOKEN.matches(fragment)) return ConnectTarget.Unusable(PairingProblem.NoAddress)
        val json = runCatching { base64Url.decode(fragment).decodeToString() }.getOrNull() ?: return damaged
        return parsePairQr(json) ?: damaged
    }

    /** `opencode://pair?code=…&url=…` with one `url` per address, as the official app shares it. */
    private fun parseDeepLink(link: MatchResult): ConnectTarget {
        val (path, query, fragment) = link.destructured
        if (fragment.isNotEmpty()) return parsePairFragment(fragment)
        val parameters = runCatching { parseQueryString(query) }.getOrNull() ?: return damaged
        return pairing(parameters["code"] ?: path.trim('/'), parameters.getAll("url").orEmpty() + parameters.getAll("urls").orEmpty())
    }

    /** Loopback addresses go last: on a phone they only work on an emulator through `adb reverse`. */
    private fun pairing(rawCode: String, addresses: List<String>): ConnectTarget {
        val code = rawCode.trim().ifEmpty { return damaged }
        if (addresses.isEmpty()) return ConnectTarget.Unusable(PairingProblem.NoAddress)
        val urls = addresses.mapNotNull { (parse(it) as? ConnectTarget.Url)?.baseUrl }.distinct().sortedBy(ServerAddresses::isLoopback)
        if (urls.isEmpty()) return damaged
        return ConnectTarget.Pairing(urls.first(), code, urls.drop(1))
    }

    private val damaged = ConnectTarget.Unusable(PairingProblem.Damaged)

    private val base64Url = Base64.UrlSafe.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)

    private fun hasExplicitPort(text: String): Boolean =
        Regex("""^(\[[^\]]+]|[^/:\[]+):\d+""").containsMatchIn(text)

    private fun baseUrl(url: HttpUrl, explicitPort: Boolean): String {
        val port = if (explicitPort) url.port else DEFAULT_PORT
        val default = (url.scheme == "http" && port == 80) || (url.scheme == "https" && port == 443)
        val host = if (url.host.contains(':')) "[${url.host}]" else url.host
        return if (default) "${url.scheme}://$host" else "${url.scheme}://$host:$port"
    }
}
