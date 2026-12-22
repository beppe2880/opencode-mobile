package io.github.beppe2880.opencodemobile.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.ConnectionPool
import java.util.concurrent.TimeUnit

// OkHttp ignores the WebSockets plugin's ping interval and sends pings itself.
internal actual fun platformHttpClient(pingIntervalMillis: Long, block: HttpClientConfig<*>.() -> Unit): PlatformHttpClient {
    // Its own idle limit does not count the time the phone sleeps.
    val pool = ConnectionPool()
    val client = HttpClient(OkHttp) {
        engine {
            config {
                pingInterval(pingIntervalMillis, TimeUnit.MILLISECONDS)
                connectionPool(pool)
            }
        }
        block()
    }
    return PlatformHttpClient(client, pool::evictAll)
}
