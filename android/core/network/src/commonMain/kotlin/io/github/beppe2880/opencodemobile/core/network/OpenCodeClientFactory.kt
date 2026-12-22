package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.api.apis.ServerApi
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.header
import io.ktor.client.utils.EmptyContent
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlin.io.encoding.Base64

/** HTTP Basic credentials. [toString] never reveals the secret. */
class BasicCredentials(val username: String = ServerProfile.DEFAULT_USERNAME, val password: String) {
    internal val header: String get() = "Basic " + Base64.encode("$username:$password".encodeToByteArray())
    override fun toString(): String = "BasicCredentials(username=$username)"
}

/**
 * Builds [OpenCodeClient]s that share one HTTP engine and its connection pool. With
 * [debugLogging] only request lines and headers are logged, with `Authorization` redacted;
 * bodies (prompts, tokens) never are.
 */
class OpenCodeClientFactory(private val debugLogging: Boolean = false) {

    private val platform = platformHttpClient(PING_INTERVAL_MILLIS) {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 30_000
        }
        // Encodes request bodies and sends `Accept: application/json`, which /auth/connect needs
        // to answer with JSON. Responses are decoded by [awaitBody].
        install(ContentNegotiation) { json(OpenCodeJson) }
        install(NoContentTypeWithoutBody)
        install(SessionGenerationTimeouts)
        install(CloudflareAccessGuard)
        // Pings detect a dead terminal connection; OkHttp sends its own (see platformHttpClient).
        install(WebSockets) { pingIntervalMillis = PING_INTERVAL_MILLIS }
    }
    private val baseHttp: HttpClient = platform.client

    /**
     * Closes the pooled connections no request is using, so the next requests open new ones. After
     * the phone slept or changed network a pooled connection can be dead without any sign of it,
     * and a request sent on it only fails at its read timeout.
     */
    fun dropIdleConnections() = platform.dropIdleConnections()

    /**
     * A client for [baseUrl] that sends [credentials] and the custom [headers] of the server (a
     * Cloudflare Access service token) with every request, WebSocket handshakes included.
     */
    fun create(baseUrl: String, credentials: BasicCredentials?, headers: Map<String, String> = emptyMap()): OpenCodeClient {
        val clock = ServerClock()
        val http = baseHttp.config {
            install(serverClockPlugin(clock))
            if (credentials != null || headers.isNotEmpty()) {
                defaultRequest {
                    headers.forEach { (name, value) -> header(name, value) }
                    if (credentials != null) header(HttpHeaders.Authorization, credentials.header)
                }
            }
            if (debugLogging) {
                install(Logging) {
                    level = LogLevel.HEADERS
                    logger = object : Logger {
                        override fun log(message: String) = logDebug("OpenCodeHttp", message)
                    }
                    sanitizeHeader { name ->
                        name.equals(HttpHeaders.Authorization, ignoreCase = true) || name.equals(HttpHeaders.SetCookie, ignoreCase = true) ||
                            headers.keys.any { it.equals(name, ignoreCase = true) }
                    }
                }
            }
        }
        return OpenCodeClient(baseUrl, http, clock)
    }

    /**
     * Exchanges a single-use pairing [code] for a session token, sending the custom [headers] of
     * the server. Never logged: the URL holds the code.
     */
    suspend fun redeemPairing(baseUrl: String, code: String, headers: Map<String, String> = emptyMap()): String {
        val http = if (headers.isEmpty()) baseHttp else baseHttp.config { defaultRequest { headers.forEach { (name, value) -> header(name, value) } } }
        return try {
            awaitBody { ServerApi(baseUrl, http).serverConnect(code) }.token
        } catch (e: OpenCodeError) {
            throw pairingError(e)
        } finally {
            if (http !== baseHttp) http.close()
        }
    }

    private companion object {
        const val PING_INTERVAL_MILLIS = 20_000L
    }
}

/** The client on the platform engine, with what the engine offers to renew its pooled connections. */
internal class PlatformHttpClient(val client: HttpClient, val dropIdleConnections: () -> Unit)

/** [pingIntervalMillis] applies to WebSockets. */
internal expect fun platformHttpClient(pingIntervalMillis: Long, block: HttpClientConfig<*>.() -> Unit): PlatformHttpClient

/**
 * The generated client marks every POST/PUT/PATCH as JSON, also without a body (interrupt,
 * revert commit, pair); send those without `Content-Type`, as before.
 */
private val NoContentTypeWithoutBody = createClientPlugin("NoContentTypeWithoutBody") {
    onRequest { request, _ ->
        if (request.body is EmptyContent) request.headers.remove(HttpHeaders.ContentType)
    }
}
