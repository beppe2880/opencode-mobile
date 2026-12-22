package io.github.beppe2880.opencodemobile.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.concurrent.AtomicReference

internal actual fun platformHttpClient(pingIntervalMillis: Long, block: HttpClientConfig<*>.() -> Unit): PlatformHttpClient {
    val engine = RenewableDarwinEngine()
    val client = HttpClient(engine) {
        block()
        // After HttpTimeout, which sets the connect timeout it reads.
        install(ConnectProbe)
    }
    return PlatformHttpClient(client, engine::renew)
}

/**
 * The Darwin engine, replaced by a new one on [renew]. Each has its own NSURLSession, and so its own
 * connections: NSURLSession has no way to close the idle ones, and its `flush` goes on using them.
 */
@OptIn(InternalAPI::class)
private class RenewableDarwinEngine : HttpClientEngineBase("darwin-renewable") {
    override val config = HttpClientEngineConfig()
    private val current = AtomicReference<HttpClientEngine>(Darwin.create())
    override val supportedCapabilities = current.value.supportedCapabilities

    /** Requests from here on open new connections; those under way end on theirs. */
    fun renew() {
        current.getAndSet(Darwin.create()).close()
    }

    override suspend fun execute(data: HttpRequestData): HttpResponseData {
        while (true) {
            val engine = current.value
            try {
                return engine.execute(data)
            } catch (e: CancellationException) {
                // Replaced just before the request was sent: it goes to the new one.
                currentCoroutineContext().ensureActive()
                if (engine === current.value) throw e
            }
        }
    }

    override fun close() {
        super.close()
        current.value.close()
    }
}
