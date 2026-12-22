package io.github.beppe2880.opencodemobile.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.engine.darwin.KtorNSURLSessionDelegate
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration

internal actual fun platformHttpClient(pingIntervalMillis: Long, block: HttpClientConfig<*>.() -> Unit): PlatformHttpClient {
    // The session Ktor would make itself, made here to reach its connections.
    val delegate = KtorNSURLSessionDelegate()
    val configuration = NSURLSessionConfiguration.defaultSessionConfiguration().apply { setHTTPCookieStorage(null) }
    val session = NSURLSession.sessionWithConfiguration(configuration, delegate, delegateQueue = null)
    val client = HttpClient(Darwin) {
        engine { usePreconfiguredSession(session, delegate) }
        block()
        // After HttpTimeout, which sets the connect timeout it reads.
        install(ConnectProbe)
    }
    // Requests from here on open new connections; those under way keep theirs.
    return PlatformHttpClient(client, dropIdleConnections = { session.flushWithCompletionHandler {} })
}
