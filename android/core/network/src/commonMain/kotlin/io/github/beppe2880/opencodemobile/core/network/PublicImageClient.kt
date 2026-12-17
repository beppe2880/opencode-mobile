package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.PublicImageLoader
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.CancellationException
import kotlinx.io.readByteArray

/**
 * Downloads public images for markdown messages with its own HTTP client: no Basic auth, no
 * cookies, no cache and no redirects, so nothing of the OpenCode connections reaches the image's
 * host and a link cannot bounce the request elsewhere. Bodies over [maxBytes] are refused.
 */
class PublicImageClient(
    private val http: HttpClient = defaultClient(),
    private val maxBytes: Long = MAX_BYTES,
    private val allowed: (Url) -> Boolean = { it.protocol == URLProtocol.HTTPS && it.user == null },
) : PublicImageLoader {

    override suspend fun load(url: String): ByteArray? = try {
        if (allowed(Url(url))) fetch(url) else null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logWarning(TAG, "Image download failed: ${e::class.simpleName}")
        null
    }

    private suspend fun fetch(url: String): ByteArray? = http.prepareGet(url) {
        header(HttpHeaders.Accept, "image/*")
        header(HttpHeaders.UserAgent, USER_AGENT)
    }.execute { response ->
        if (!response.status.isSuccess()) return@execute null
        if ((response.contentLength() ?: 0) > maxBytes) return@execute null
        // Streamed with a limit: a body without length cannot fill the memory either.
        val bytes = response.bodyAsChannel().readRemaining(maxBytes + 1).readByteArray()
        bytes.takeIf { it.isNotEmpty() && it.size <= maxBytes }
    }

    companion object {
        /** Enough for a large screenshot or photo. */
        const val MAX_BYTES = 8L * 1024 * 1024
        private const val USER_AGENT = "opencode-mobile"
        private const val TAG = "PublicImageClient"

        private fun defaultClient(): HttpClient = HttpClient {
            expectSuccess = false
            followRedirects = false
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 15_000
                requestTimeoutMillis = 30_000
            }
        }
    }
}
