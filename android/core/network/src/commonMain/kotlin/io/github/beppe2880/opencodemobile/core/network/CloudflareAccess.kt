package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.parseUrl

/**
 * Recognizes Cloudflare Access refusing a request before it reaches the server, so the user gets
 * [OpenCodeError.AccessBlocked] instead of an HTML login page that fails to decode:
 * - a redirect to the Access login (`<team>.cloudflareaccess.com` or `/cdn-cgi/access/`);
 * - 401 from Cloudflare without the `Basic` challenge OpenCode always sends with its own 401;
 * - 403 from Cloudflare that is not an OpenCode JSON error (strict service token authentication).
 */
internal object CloudflareAccessResponse {

    fun isBlock(status: Int, headers: Headers): Boolean {
        val fromCloudflare = headers[CF_RAY] != null || headers[HttpHeaders.Server].equals("cloudflare", ignoreCase = true)
        return when (status) {
            in 300..399 -> headers[HttpHeaders.Location]?.let(::isAccessLogin) == true
            401 -> fromCloudflare && headers[HttpHeaders.WWWAuthenticate]?.trimStart()?.startsWith("Basic", ignoreCase = true) != true
            403 -> fromCloudflare && headers[HttpHeaders.ContentType]?.contains("json", ignoreCase = true) != true
            else -> false
        }
    }

    fun isAccessLogin(location: String): Boolean {
        if (ACCESS_PATH in location.lowercase()) return true
        val host = parseUrl(location)?.host?.lowercase() ?: return false
        return host == ACCESS_DOMAIN || host.endsWith(".$ACCESS_DOMAIN")
    }

    private const val CF_RAY = "CF-RAY"
    private const val ACCESS_DOMAIN = "cloudflareaccess.com"
    private const val ACCESS_PATH = "/cdn-cgi/access/"
}

/**
 * Fails every exchange that Cloudflare Access refused with [OpenCodeError.AccessBlocked]: REST
 * calls, the event stream, downloads and the terminal WebSocket handshake. Sees each response
 * before redirects are followed, so the service token never travels to the login page.
 */
internal val CloudflareAccessGuard = createClientPlugin("CloudflareAccessGuard") {
    on(Send) { request ->
        val call = proceed(request)
        if (CloudflareAccessResponse.isBlock(call.response.status.value, call.response.headers)) throw OpenCodeError.AccessBlocked()
        call
    }
}
