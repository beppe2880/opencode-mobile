package io.github.beppe2880.opencodemobile.core.data.events

import io.github.beppe2880.opencodemobile.core.data.FakeServerStore
import io.github.beppe2880.opencodemobile.core.data.TestGraph
import io.github.beppe2880.opencodemobile.core.data.baseUrl
import io.github.beppe2880.opencodemobile.core.data.profile
import io.github.beppe2880.opencodemobile.core.data.server.ServerRoutes
import io.github.beppe2880.opencodemobile.core.data.server.StoredServers
import io.github.beppe2880.opencodemobile.core.data.state.SessionProjection
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerLink
import io.github.beppe2880.opencodemobile.core.domain.valueOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Several saved servers connected at once, each with its own stream. */
class MultiServerEventsTest {

    /** Answers every stream request with an open stream that starts [sessionId], or fails with [failWith]. */
    private class Streams(private val sessionId: String) : Dispatcher() {
        val requests = AtomicInteger()

        @Volatile
        var failWith: Int? = null

        override fun dispatch(request: RecordedRequest): MockResponse {
            requests.incrementAndGet()
            failWith?.let { return MockResponse().setResponseCode(it) }
            return MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(
                    "data: {\"id\":\"e0\",\"type\":\"server.connected\",\"data\":{}}\n\n" +
                        "data: {\"id\":\"e_$sessionId\",\"created\":1,\"type\":\"session.execution.started\"," +
                        "\"data\":{\"sessionID\":\"$sessionId\"},\"durable\":{\"aggregateID\":\"$sessionId\",\"seq\":1,\"version\":1}}\n\n" +
                        ": heartbeat\n\n".repeat(10_000),
                )
                .throttleBody(1024, 1, TimeUnit.SECONDS)
        }
    }

    /** Each server reports its own OpenCode version. */
    private class Versions(private val versions: Map<String, String>) : ServerRoutes {
        override suspend fun reroute(serverId: String) = false
        override suspend fun refresh(serverId: String) = versions[serverId]?.let { ServerInfo(it, emptyList()) }
    }

    private val first = MockWebServer()
    private val second = MockWebServer()
    private val firstStreams = Streams("ses_a")
    private val secondStreams = Streams("ses_b")
    private val scope = CoroutineScope(Job())
    private val visible = MutableStateFlow(true)
    private val limit = MutableStateFlow(2)
    private val projection = SessionProjection()
    private lateinit var graph: TestGraph
    private lateinit var repository: SseEventRepository

    @Before
    fun setUp() {
        first.dispatcher = firstStreams
        second.dispatcher = secondStreams
        first.start()
        second.start()
        graph = TestGraph(FakeServerStore(StoredServers(listOf(profile("s1", first.baseUrl()), profile("s2", second.baseUrl())), activeId = "s1")))
        repository = SseEventRepository(
            servers = graph.servers,
            clients = graph.clients,
            visibility = object : AppVisibility {
                override val isVisible = visible
            },
            network = object : NetworkMonitor {
                override val connected = MutableStateFlow(true)
            },
            scope = scope,
            backoff = Backoff(initialMillis = 1, maxMillis = 1),
            stopTimeoutMillis = 0,
            routes = Versions(mapOf("s1" to "2.3.0", "s2" to "1.14.0")),
            networkRecheckMillis = listOf(0),
            projection = projection,
            limit = limit,
            recent = MutableStateFlow(listOf("s1", "s2")),
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
        first.shutdown()
        second.shutdown()
    }

    private suspend fun awaitLinks(condition: (Map<String, ServerLink>) -> Boolean) = withTimeout(5_000) { repository.links.first(condition) }

    private fun Map<String, ServerLink>.connected(id: String) = this[id]?.connection == ConnectionState.Connected

    @Test
    fun `keeps another server connected, folds its events and only the active one's reach the screens`() = runBlocking {
        val received = CopyOnWriteArrayList<ServerEvent>()
        val collecting = repository.events.onEach { received += it }.launchIn(scope)

        // Each reports its own version: servers may run different ones.
        val links = awaitLinks { it.connected("s1") && it.connected("s2") && it["s1"]?.version != null && it["s2"]?.version != null }
        assertEquals("2.3.0", links.getValue("s1").version)
        assertEquals("1.14.0", links.getValue("s2").version)
        // The other server's events keep its shared state current without reaching the screens.
        withTimeout(5_000) { projection.flow("s2").first { it.running.valueOrNull == setOf("ses_b") } }
        withTimeout(5_000) { while (ServerEvent.ExecutionStarted("ses_a") !in received) delay(10) }
        assertTrue(received.none { it == ServerEvent.ExecutionStarted("ses_b") })
        assertEquals(ConnectionState.Connected, repository.connection.value)
        collecting.cancel()
    }

    @Test
    fun `switching to a connected server reuses its stream and tells the screens it is connected`() = runBlocking {
        val received = CopyOnWriteArrayList<ServerEvent>()
        val collecting = repository.events.onEach { received += it }.launchIn(scope)
        awaitLinks { it.connected("s1") && it.connected("s2") }
        received.clear()

        graph.servers.activate("s2")

        withTimeout(5_000) { while (ServerEvent.Connected !in received) delay(10) }
        assertEquals(ConnectionState.Connected, repository.connection.value)
        // Neither stream was opened again: the server switched away from stays connected too.
        delay(200)
        assertEquals(1, firstStreams.requests.get())
        assertEquals(1, secondStreams.requests.get())
        assertTrue(repository.links.value.connected("s1"))
        collecting.cancel()
    }

    @Test
    fun `with one connection allowed only the active server is connected`() = runBlocking {
        limit.value = 1
        val collecting = repository.events.launchIn(scope)
        awaitLinks { it.connected("s1") }
        delay(200)

        assertEquals(0, secondStreams.requests.get())
        assertEquals(setOf("s1"), repository.links.value.keys)

        // Raising the limit connects the other one without touching the active stream.
        limit.value = 2
        awaitLinks { it.connected("s2") }
        assertEquals(1, firstStreams.requests.get())
        collecting.cancel()
    }

    @Test
    fun `in the background only the active server stays, while kept alive for notifications`() = runBlocking {
        val collecting = repository.events.launchIn(scope)
        awaitLinks { it.connected("s1") && it.connected("s2") }

        repository.keepAliveInBackground(true)
        visible.value = false

        awaitLinks { "s2" !in it }
        assertTrue(repository.links.value.connected("s1"))
        assertEquals(1, firstStreams.requests.get())
        withTimeout(5_000) { projection.liveness("s2").first { !it } }

        // Back in the foreground the other server connects again.
        visible.value = true
        awaitLinks { it.connected("s2") }
        assertEquals(2, secondStreams.requests.get())
        collecting.cancel()
    }

    @Test
    fun `a server that fails or rejects the sign-in never interrupts the other`() = runBlocking {
        secondStreams.failWith = 503
        val received = CopyOnWriteArrayList<ServerEvent>()
        val collecting = repository.events.onEach { received += it }.launchIn(scope)

        awaitLinks { it.connected("s1") && it["s2"]?.connection == ConnectionState.Reconnecting }
        withTimeout(5_000) { while (secondStreams.requests.get() < 3) delay(10) }
        secondStreams.failWith = 401
        awaitLinks { it["s2"]?.connection == ConnectionState.Unauthorized }

        assertEquals(1, firstStreams.requests.get())
        assertEquals(ConnectionState.Connected, repository.connection.value)
        // Retries of one server are not events of the active one.
        assertEquals(1, received.count { it == ServerEvent.Connected })
        collecting.cancel()
    }

    @Test
    fun `no server stays connected once nothing collects the events`() = runBlocking {
        val collecting = repository.events.launchIn(scope)
        awaitLinks { it.connected("s1") && it.connected("s2") }

        collecting.cancel()

        awaitLinks { it.isEmpty() }
        assertEquals(ConnectionState.Disconnected, repository.connection.value)
        assertNull(repository.links.value["s2"])
    }
}
