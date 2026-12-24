package io.github.beppe2880.opencodemobile.core.network

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.CancellationException
import kotlinx.io.readByteArray

/**
 * Downloads a public file the app knows the address of, with its own HTTP client: nothing of the
 * OpenCode connections (Basic auth) reaches its host. The caller checks what arrives.
 */
class PublicFileClient(private val http: HttpClient = defaultClient()) {

    /** The file at [url]; null when it cannot be downloaded or is larger than [maxBytes]. */
    suspend fun download(url: String, maxBytes: Long): ByteArray? = try {
        http.prepareGet(url) { header(HttpHeaders.UserAgent, "opencode-mobile") }.execute { response ->
            if (!response.status.isSuccess()) return@execute null
            response.bodyAsChannel().readRemaining(maxBytes + 1).readByteArray().takeIf { it.size <= maxBytes }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logWarning("PublicFileClient", "Download failed: ${e::class.simpleName}")
        null
    }

    private companion object {
        fun defaultClient(): HttpClient = HttpClient {
            expectSuccess = false
            followRedirects = false
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 20_000
                // A few megabytes on a slow mobile network.
                requestTimeoutMillis = 180_000
            }
        }
    }
}
