package io.github.beppe2880.opencodemobile.core.network

import io.github.beppe2880.opencodemobile.core.domain.CloudflareAccess
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class CloudflareAccessTest {

    private val server = MockWebServer()
    private val factory = OpenCodeClientFactory()
    private lateinit var baseUrl: String

    private val token = CloudflareAccess.headers("test-id.access", "test-client-secret")
    private val info = """{"version":"2.0.27","pid":1,"urls":["http://localhost:4096"],"paths":{"tmp":"/tmp"}}"""

    @Before
    fun setUp() {
        server.start()
        baseUrl = server.url("/").toString().trimEnd('/')
    }

    @After
    fun tearDown() = server.shutdown()

    private fun client() = factory.create(baseUrl, BasicCredentials(password = "p"), token)

    private fun loginRedirect(location: String = "https://team.cloudflareaccess.com/cdn-cgi/access/login/app.example.com?kid=1") =
        MockResponse().setResponseCode(302).setHeader("Location", location).setHeader("CF-RAY", "8f00-MXP")

    @Test
    fun `service token headers go with every request beside basic auth`() = runBlocking {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(info))
        val connected = "data: {\"id\":\"e1\",\"type\":\"server.connected\",\"data\":{}}\n\n"
        server.enqueue(MockResponse().setHeader("Content-Type", "text/event-stream").setBody(connected))
        server.enqueue(MockResponse().setHeader("Content-Type", "text/plain").setBody("hello"))
        val client = client()

        awaitBody { client.server.serverInfo() }
        withTimeout(5_000) { client.events().toList() }
        client.readFile("/repo", "a.txt", 1024)

        repeat(3) {
            val request = server.takeRequest()
            assertEquals("test-id.access", request.getHeader(CloudflareAccess.CLIENT_ID))
            assertEquals("test-client-secret", request.getHeader(CloudflareAccess.CLIENT_SECRET))
            assertTrue(request.getHeader("Authorization")!!.startsWith("Basic "))
        }
    }

    @Test
    fun `pairing sends the service token`() = runBlocking {
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"token":"tok_abc"}"""))

        assertEquals("tok_abc", factory.redeemPairing(baseUrl, "C0DE", token))

        assertEquals("test-client-secret", server.takeRequest().getHeader(CloudflareAccess.CLIENT_SECRET))
    }

    @Test
    fun `a redirect to the Access login is AccessBlocked and is not followed`() = runBlocking {
        server.enqueue(loginRedirect("/cdn-cgi/access/login/app.example.com"))
        server.enqueue(MockResponse().setBody("<html>Sign in</html>"))

        val error = failure { awaitBody { client().server.serverInfo() } }

        assertTrue(error is OpenCodeError.AccessBlocked)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a redirect to the team domain is AccessBlocked`() = runBlocking {
        server.enqueue(loginRedirect())

        assertTrue(failure { awaitBody { factory.create(baseUrl, BasicCredentials(password = "p")).server.serverInfo() } } is OpenCodeError.AccessBlocked)
    }

    @Test
    fun `a Cloudflare 403 page is AccessBlocked but an OpenCode 403 is not`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(403).setHeader("Server", "cloudflare").setHeader("Content-Type", "text/html").setBody("<html>Forbidden</html>"),
        )
        server.enqueue(
            MockResponse().setResponseCode(403).setHeader("CF-RAY", "8f00-MXP").setHeader("Content-Type", "application/json")
                .setBody("""{"_tag":"ForbiddenError","message":"Denied"}"""),
        )
        val client = client()

        assertTrue(failure { awaitBody { client.server.serverInfo() } } is OpenCodeError.AccessBlocked)
        val opencode = failure { awaitBody { client.server.serverInfo() } }
        assertTrue(opencode is OpenCodeError.Server && opencode.status == 403)
    }

    @Test
    fun `a Cloudflare 401 is AccessBlocked but the OpenCode basic challenge stays Unauthorized`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setHeader("CF-RAY", "8f00-MXP").setBody("Unauthorized"))
        server.enqueue(
            MockResponse().setResponseCode(401).setHeader("CF-RAY", "8f00-MXP").setHeader("WWW-Authenticate", "Basic realm=\"Secure Area\"")
                .setBody("""{"_tag":"UnauthorizedError","message":"Authentication required"}"""),
        )
        val client = client()

        assertTrue(failure { awaitBody { client.server.serverInfo() } } is OpenCodeError.AccessBlocked)
        assertTrue(failure { awaitBody { client.server.serverInfo() } } is OpenCodeError.Unauthorized)
    }

    @Test
    fun `the event stream and downloads fail with AccessBlocked`() = runBlocking {
        server.enqueue(loginRedirect())
        server.enqueue(loginRedirect())
        val client = client()

        assertTrue(failure { client.events().toList() } is OpenCodeError.AccessBlocked)
        assertTrue(failure { client.readFile("/repo", "a.txt", 1024) } is OpenCodeError.AccessBlocked)
    }

    @Test
    fun `a refused terminal handshake is AccessBlocked and carries the token`() = runBlocking {
        server.enqueue(loginRedirect())
        // The engine hides the handshake headers: a plain request confirms that Access refused it.
        server.enqueue(loginRedirect())

        val error = failure { withTimeout(5_000) { client().ptyConnect("pty_1", "/repo", null, emptyFlow()).toList() } }

        assertTrue("was $error", error is OpenCodeError.AccessBlocked)
        assertEquals("test-client-secret", server.takeRequest().getHeader(CloudflareAccess.CLIENT_SECRET))
    }

    @Test
    fun `a terminal handshake refused by the server itself keeps its status`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(403).setHeader("Content-Type", "application/json").setBody("{}"))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(info))

        val error = failure { withTimeout(5_000) { client().ptyConnect("pty_1", "/repo", null, emptyFlow()).toList() } }

        assertTrue("was $error", error is OpenCodeError.Server && error.status == 403)
    }

    @Test
    fun `handshake statuses are read from both engines`() {
        assertEquals(401, handshakeStatus(io.ktor.client.plugins.websocket.WebSocketException("Handshake exception, expected status code 101 but was 401")))
        assertEquals(302, handshakeStatus(java.net.ProtocolException("Expected HTTP 101 response but was '302 Found'")))
        assertEquals(null, handshakeStatus(java.net.ConnectException("refused")))
    }

    @Test
    fun `only Access login locations count`() {
        assertTrue(CloudflareAccessResponse.isAccessLogin("https://team.cloudflareaccess.com/cdn-cgi/access/login/x"))
        assertTrue(CloudflareAccessResponse.isAccessLogin("https://TEAM.cloudflareaccess.com/"))
        assertTrue(CloudflareAccessResponse.isAccessLogin("/cdn-cgi/access/login/app.example.com"))
        assertFalse(CloudflareAccessResponse.isAccessLogin("https://cloudflareaccess.com.evil.example/"))
        assertFalse(CloudflareAccessResponse.isAccessLogin("https://example.com/login"))
        assertFalse(CloudflareAccessResponse.isBlock(302, headersOf("Location", "https://example.com/next")))
        assertFalse(CloudflareAccessResponse.isBlock(403, headersOf()))
        assertFalse(CloudflareAccessResponse.isBlock(500, headersOf("CF-RAY", "1")))
    }

    private suspend fun failure(block: suspend () -> Any?): Throwable {
        try {
            block()
        } catch (e: OpenCodeError) {
            return e
        }
        fail("Expected an OpenCodeError")
        error("unreachable")
    }
}
