package io.github.beppe2880.opencodemobile.runtime

import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import java.util.Base64

enum class Readiness { NotYet, Ready, Unprotected }

fun interface ReadinessProbe {
    fun check(port: Int, password: String): Readiness
}

/**
 * Ready when `GET /api/info` answers 200 with the launch credentials and 401 without them:
 * other apps on the device can reach loopback too, so an open service is refused.
 */
class HttpReadinessProbe(private val timeoutMs: Int = 2_000) : ReadinessProbe {
    override fun check(port: Int, password: String): Readiness {
        val authorized = status(port, "Basic " + Base64.getEncoder().encodeToString("$USERNAME:$password".toByteArray())) ?: return Readiness.NotYet
        if (authorized != 200) return Readiness.NotYet
        return when (status(port, authorization = null)) {
            401 -> Readiness.Ready
            null -> Readiness.NotYet
            else -> Readiness.Unprotected
        }
    }

    private fun status(port: Int, authorization: String?): Int? {
        val connection = URL("http://127.0.0.1:$port/api/info").openConnection(Proxy.NO_PROXY) as HttpURLConnection
        return try {
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            authorization?.let { connection.setRequestProperty("Authorization", it) }
            // Only the status matters; the body is left unread.
            connection.responseCode
        } catch (_: IOException) {
            null
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val USERNAME = "opencode"
    }
}
