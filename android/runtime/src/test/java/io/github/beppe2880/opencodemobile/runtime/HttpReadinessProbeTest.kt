package io.github.beppe2880.opencodemobile.runtime

import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.Base64

class HttpReadinessProbeTest {

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)

    @After
    fun tearDown() = server.stop(0)

    private fun serve(requireAuth: Boolean) {
        val expected = "Basic " + Base64.getEncoder().encodeToString("opencode:pw".toByteArray())
        server.createContext("/api/info") { exchange ->
            val code = if (!requireAuth || exchange.requestHeaders.getFirst("Authorization") == expected) 200 else 401
            exchange.sendResponseHeaders(code, -1)
            exchange.close()
        }
        server.start()
    }

    @Test
    fun `ready when the credentials are required and accepted`() {
        serve(requireAuth = true)
        assertEquals(Readiness.Ready, HttpReadinessProbe().check(server.address.port, "pw"))
    }

    @Test
    fun `not ready with a wrong password`() {
        serve(requireAuth = true)
        assertEquals(Readiness.NotYet, HttpReadinessProbe().check(server.address.port, "other"))
    }

    @Test
    fun `an open service is refused`() {
        serve(requireAuth = false)
        assertEquals(Readiness.Unprotected, HttpReadinessProbe().check(server.address.port, "pw"))
    }

    @Test
    fun `not ready while nothing listens`() {
        serve(requireAuth = true)
        val port = server.address.port
        server.stop(0)
        assertEquals(Readiness.NotYet, HttpReadinessProbe(timeoutMs = 500).check(port, "pw"))
    }
}
