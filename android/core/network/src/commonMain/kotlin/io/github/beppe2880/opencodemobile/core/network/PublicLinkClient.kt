package io.github.beppe2880.opencodemobile.core.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.CancellationException
import kotlinx.io.readByteArray

/**
 * Asks the icon services and GitHub's public API about links, with its own HTTP client: no
 * credentials, cookies or redirects, so nothing of the OpenCode connections leaves with it.
 */
class PublicLinkClient(private val http: HttpClient = defaultClient()) {
    class Answer(val status: Int, val body: ByteArray, val location: String? = null)

    /** The answer of [url]; null when it cannot be reached or its body is over [maxBytes]. */
    suspend fun get(url: String, accept: String, maxBytes: Long): Answer? = try {
        http.prepareGet(url) {
            header(HttpHeaders.Accept, accept)
            header(HttpHeaders.UserAgent, "opencode-mobile")
        }.execute { response ->
            val body = response.bodyAsChannel().readRemaining(maxBytes + 1).readByteArray()
            if (body.size > maxBytes) null else Answer(response.status.value, body, response.headers[HttpHeaders.Location])
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Only the kind of failure: the address tells what the reply cites.
        logWarning("PublicLinkClient", "Link details not loaded: ${e::class.simpleName}")
        null
    }

    private companion object {
        fun defaultClient(): HttpClient = HttpClient {
            expectSuccess = false
            followRedirects = false
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 10_000
                requestTimeoutMillis = 15_000
            }
        }
    }
}
