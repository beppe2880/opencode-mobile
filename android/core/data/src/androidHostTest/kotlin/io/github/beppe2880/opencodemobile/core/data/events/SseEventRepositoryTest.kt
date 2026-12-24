package io.github.beppe2880.opencodemobile.core.data.events

import io.github.beppe2880.opencodemobile.core.data.TestGraph
import io.github.beppe2880.opencodemobile.core.data.cache.InMemoryListCache
import io.github.beppe2880.opencodemobile.core.data.cache.ListCache
import io.github.beppe2880.opencodemobile.core.data.cache.SessionListCodec
import io.github.beppe2880.opencodemobile.core.data.server.ServerRoutes
import io.github.beppe2880.opencodemobile.core.data.state.InMemorySessionStore
import io.github.beppe2880.opencodemobile.core.data.state.SessionProjection
import io.github.beppe2880.opencodemobile.core.data.state.SessionWriter
import io.github.beppe2880.opencodemobile.core.data.state.fullPage
import io.github.beppe2880.opencodemobile.core.data.state.wholeList
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionEventObserver
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import io.github.beppe2880.opencodemobile.core.domain.isFresh
import io.github.beppe2880.opencodemobile.core.domain.valueOrNull
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClient
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class SseEventRepositoryTest {

    /** Real sockets: without it a lost request waits for ever. */
    @get:Rule
    val timeout: Timeout = Timeout.seconds(20)

    private val server = MockWebServer()
    private val scope = CoroutineScope(Job())
    private val visible = MutableStateFlow(true)
    private val networkSignals = MutableStateFlow(true)
    private lateinit var graph: TestGraph
    private lateinit var repository: SseEventRepository

    @Before
    fun setUp() {
        server.start()
        graph = TestGraph.activeOn(server)
        repository = repository()
    }

    @After
    fun tearDown() {
        scope.cancel()
        server.shutdown()
    }

    private fun repository(
        backoff: Backoff = Backoff(initialMillis = 1, maxMillis = 1),
        readTimeoutMillis: Long = OpenCodeClient.STREAM_READ_TIMEOUT_MILLIS,
        lists: ListCache = ListCache.None,
        routes: ServerRoutes = ServerRoutes.None,
        observer: SessionEventObserver = SessionEventObserver.None,
        projection: SessionProjection? = null,
        // The mock server listens on loopback; unless a test says otherwise it stands for a server across the network.
        onDevice: (String) -> Boolean = { false },
    ) = SseEventRepository(
        servers = graph.servers,
        clients = graph.clients,
        visibility = object : AppVisibility {
            override val isVisible = visible
        },
        network = object : NetworkMonitor {
            override val connected = networkSignals
        },
        scope = scope,
        backoff = backoff,
        stopTimeoutMillis = 0,
        readTimeoutMillis = readTimeoutMillis,
        lists = lists,
        routes = routes,
        networkRecheckMillis = listOf(0),
        observer = observer,
        projection = projection,
        onDevice = onDevice,
    )

    private class CountingRoutes : ServerRoutes {
        val reroutes = MutableStateFlow(0)
        val refreshes = MutableStateFlow(0)
        override suspend fun reroute(serverId: String): Boolean {
            reroutes.value++
            return false
        }
        override suspend fun refresh(serverId: String): ServerInfo? {
            refreshes.value++
            return null
        }
    }

    @Test
    fun `looks for a better route at start, after a failure and on a new network`() = runBlocking {
        val routes = CountingRoutes()
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(stream("ses_1", open = true))
        val collecting = repository(routes = routes).events.launchIn(scope)

        withTimeout(5_000) { routes.refreshes.first { it == 1 } }
        // Once when the stream starts and once after the failed attempt.
        assertEquals(2, routes.reroutes.value)

        // A state flow keeps only the latest value: let the loss be seen before the new network.
        networkSignals.value = false
        delay(200)
        networkSignals.value = true
        withTimeout(5_000) { routes.reroutes.first { it == 3 } }
        collecting.cancel()
    }

    private val connectedEvent = "data: {\"id\":\"e0\",\"type\":\"server.connected\",\"data\":{}}\n\n"

    /**
     * `server.connected` and one execution per session. An [open] stream then keeps sending
     * heartbeats, so the 1 ms test backoff cannot reconnect (and add a request) before the asserts.
     */
    private fun stream(vararg sessionIds: String, open: Boolean = false) = MockResponse()
        .setHeader("Content-Type", "text/event-stream")
        .setBody(
            connectedEvent +
                sessionIds.joinToString("") { id ->
                    "data: {\"id\":\"e_$id\",\"created\":1,\"type\":\"session.execution.started\"," +
                        "\"data\":{\"sessionID\":\"$id\"},\"durable\":{\"aggregateID\":\"$id\",\"seq\":1,\"version\":1}}\n\n"
                } +
                if (open) ": heartbeat\n\n".repeat(10_000) else "",
        )
        .apply { if (open) throttleBody(1024, 1, TimeUnit.SECONDS) }

    @Test
    fun `announces every reconnect and maps events`() = runBlocking {
        server.enqueue(stream("ses_1"))
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(stream("ses_2", open = true))

        val events = withTimeout(5_000) { repository.events.take(4).toList() }

        assertEquals(
            listOf(
                ServerEvent.Connected,
                ServerEvent.ExecutionStarted("ses_1"),
                ServerEvent.Connected,
                ServerEvent.ExecutionStarted("ses_2"),
            ),
            events,
        )
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `the observer is told of the connection and of session events as they arrive`() = runBlocking {
        val seen = java.util.concurrent.CopyOnWriteArrayList<String>()
        val observer = object : SessionEventObserver {
            override fun onConnected(serverId: String) {
                seen += "connected $serverId"
            }
            override fun onSessionEvent(serverId: String, event: ServerEvent.SessionScoped) {
                seen += "$serverId $event"
            }
        }
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(
                    connectedEvent +
                        "data: {\"id\":\"e_del\",\"created\":1,\"type\":\"session.deleted\"," +
                        "\"data\":{\"sessionID\":\"ses_gone\"},\"durable\":{\"aggregateID\":\"ses_gone\",\"seq\":2,\"version\":2}}\n\n" +
                        ": heartbeat\n\n".repeat(10_000),
                )
                .throttleBody(1024, 1, TimeUnit.SECONDS),
        )

        // One collector, as any screen is: the observer adds none and hears the same stream.
        val events = withTimeout(5_000) { repository(observer = observer).events.take(2).toList() }

        assertEquals(listOf(ServerEvent.Connected, ServerEvent.SessionChanged("ses_gone", deleted = true)), events)
        assertEquals(listOf("connected s1", "s1 ${ServerEvent.SessionChanged("ses_gone", deleted = true)}"), seen.toList())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a session deleted elsewhere leaves the saved lists of its server`() = runBlocking {
        val lists = InMemoryListCache()
        val saved = SessionListCodec.encodeSessions(listOf(session("ses_gone"), session("ses_kept")))
        lists.write("s1", ListCache.sessionsKey(null), saved)
        lists.write("s1", ListCache.sessionsKey("/tmp/other"), saved)
        lists.write("s2", ListCache.sessionsKey(null), saved)
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(
                    connectedEvent +
                        "data: {\"id\":\"e_del\",\"created\":1,\"type\":\"session.deleted\"," +
                        "\"data\":{\"sessionID\":\"ses_gone\"},\"durable\":{\"aggregateID\":\"ses_gone\",\"seq\":2,\"version\":2}}\n\n" +
                        ": heartbeat\n\n".repeat(10_000),
                )
                .throttleBody(1024, 1, TimeUnit.SECONDS),
        )

        val events = withTimeout(5_000) { repository(lists = lists).events.take(2).toList() }

        assertEquals(ServerEvent.SessionChanged("ses_gone", deleted = true), events.last())
        val kept = listOf("ses_kept")
        assertEquals(kept, SessionListCodec.decodeSessions(lists.lists.getValue("s1" to ListCache.sessionsKey(null)))?.map { it.id })
        assertEquals(kept, SessionListCodec.decodeSessions(lists.lists.getValue("s1" to ListCache.sessionsKey("/tmp/other")))?.map { it.id })
        assertEquals(saved, lists.lists.getValue("s2" to ListCache.sessionsKey(null)))
    }

    @Test
    fun `events reach the shared state before any screen and a deleted session leaves the stored lists`() = runBlocking {
        val store = InMemorySessionStore()
        val writer = SessionWriter(store, scope)
        val projection = SessionProjection(writes = writer)
        val saved = listOf(session("ses_gone"), session("ses_kept"))
        store.writeList("s1", "sessions:", saved, wholeList(100))
        store.writeList("s1", "sessions:/tmp/other", saved, wholeList(100))
        store.writeList("s2", "sessions:", saved, wholeList(100))
        projection.restored("s1", saved)
        fun event(id: String, seq: Int, type: String, data: String, aggregate: String = "ses_kept", version: Int = 1) =
            "data: {\"id\":\"$id\",\"created\":7,\"type\":\"$type\",\"data\":$data," +
                "\"durable\":{\"aggregateID\":\"$aggregate\",\"seq\":$seq,\"version\":$version}}\n\n"
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(
                    connectedEvent +
                        event("e1", 4, "session.execution.started", "{\"sessionID\":\"ses_kept\"}") +
                        event("e2", 5, "session.renamed", "{\"sessionID\":\"ses_kept\",\"title\":\"Renamed elsewhere\"}") +
                        // A durable event this client does not know: still a step of the sequence, not a hole.
                        event("e3", 6, "session.future.thing", "{\"sessionID\":\"ses_kept\"}") +
                        event("e4", 7, "session.deleted", "{\"sessionID\":\"ses_gone\"}", aggregate = "ses_gone", version = 2) +
                        event("e5", 8, "session.execution.succeeded", "{\"sessionID\":\"ses_kept\"}") +
                        ": heartbeat\n\n".repeat(10_000),
                )
                .throttleBody(4096, 1, TimeUnit.SECONDS),
        )
        val seen = mutableListOf<String>()

        val events = withTimeout(5_000) {
            repository(projection = projection).events
                // What a screen receives is already in the shared state.
                .onEach { event ->
                    if (event !is ServerEvent.SessionChanged) return@onEach
                    seen += if (event.deleted) "gone ${projection.session("s1", "ses_gone")}" else "title ${projection.session("s1", "ses_kept")?.title}"
                }
                .take(5).toList()
        }
        writer.flush()

        assertEquals(listOf("title Renamed elsewhere", "gone null"), seen)
        assertEquals(ServerEvent.SessionChanged("ses_gone", deleted = true), events[3])
        val state = projection.flow("s1").value
        assertEquals(emptySet<String>(), state.running.valueOrNull)
        assertEquals("Renamed elsewhere", state.sessions.getValue("ses_kept").title)
        assertTrue("ses_gone" in state.deleted)
        // One hole (7), told by the raw sequence; the unknown event (6) was none.
        assertEquals(1, projection.gaps("s1"))
        assertEquals(listOf("ses_kept"), store.lists.getValue("s1" to "sessions:"))
        assertEquals(listOf("ses_kept"), store.lists.getValue("s1" to "sessions:/tmp/other"))
        assertEquals("Renamed elsewhere", store.sessions.getValue("s1" to "ses_kept").title)
        assertEquals(listOf("ses_gone", "ses_kept"), store.lists.getValue("s2" to "sessions:"))
    }

    @Test
    fun `positions are compared within one connection, in the order of its events`() = runBlocking {
        val projection = SessionProjection()
        fun started(seq: Int) = "data: {\"id\":\"e$seq\",\"created\":1,\"type\":\"session.execution.started\"," +
            "\"data\":{\"sessionID\":\"ses_1\"},\"durable\":{\"aggregateID\":\"ses_1\",\"seq\":$seq,\"version\":1}}\n\n"
        // The first connection ends at 5; the second starts at 40, with everything in between missed while away.
        val first = connectedEvent + started(4) + started(5)
        // It ends a moment after its events: what is read because of it is asked while it is still open.
        server.enqueue(
            MockResponse().setHeader("Content-Type", "text/event-stream")
                .setBody("$first: heartbeat\n\n")
                .throttleBody(first.length.toLong(), 300, TimeUnit.MILLISECONDS),
        )
        server.enqueue(
            MockResponse().setHeader("Content-Type", "text/event-stream")
                .setBody(connectedEvent + started(40) + started(41) + ": heartbeat\n\n".repeat(10_000))
                .throttleBody(4096, 1, TimeUnit.SECONDS),
        )
        val fresh = mutableListOf<Boolean>()

        withTimeout(5_000) {
            repository(projection = projection).events
                .onEach { event ->
                    if (event != ServerEvent.Connected) return@onEach
                    // A read started because of the connection is asked after it: its answer confirms what it read.
                    projection.activeRead(projection.begin("s1"), setOf("ses_1"))
                    fresh += projection.flow("s1").value.running.isFresh
                }
                .take(6).toList()
        }

        // What happened between the two connections is read after the second, not counted as a hole of it.
        assertEquals(0, projection.gaps("s1"))
        assertEquals(listOf(true, true), fresh)
    }

    @Test
    fun `what the shared state knows becomes provisional when the stream stops`() = runBlocking<Unit> {
        val projection = SessionProjection()
        server.enqueue(stream("ses_1", open = true))
        val collecting = repository(projection = projection).events.launchIn(scope)
        withTimeout(5_000) { projection.flow("s1").first { it.running.valueOrNull == setOf("ses_1") } }
        // Known from one event only: the whole set was never read.
        assertEquals(Tracked.Known(setOf("ses_1"), stale = true), projection.flow("s1").value.running)
        projection.activeRead(projection.begin("s1"), setOf("ses_1"))
        assertEquals(Tracked.Known(setOf("ses_1")), projection.flow("s1").value.running)

        collecting.cancel()

        withTimeout(5_000) { projection.flow("s1").first { it.running == Tracked.Known(setOf("ses_1"), stale = true) } }
    }

    private fun session(id: String) = Session(
        id = id, parentId = null, projectId = "p", title = id, directory = "/tmp", agent = null, model = null,
        cost = 0.0, tokens = TokenUsage(), outcome = null, createdAt = 1, updatedAt = 1, archivedAt = null,
    )

    /** A stream that delivers `server.connected` and then stays open for a long time. */
    private fun openStream() = MockResponse()
        .setHeader("Content-Type", "text/event-stream")
        .setBody(connectedEvent + ": heartbeat\n\n".repeat(10_000))
        .throttleBody(256, 1, TimeUnit.SECONDS)

    @Test
    fun `pauses while the app is in the background`() = runBlocking {
        visible.value = false
        server.enqueue(openStream())
        val collecting = repository.events.launchIn(scope)

        assertEquals(ConnectionState.Disconnected, repository.connection.value)

        visible.value = true
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }
        assertEquals(1, server.requestCount)

        visible.value = false
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Disconnected } }
        collecting.cancel()
    }

    @Test
    fun `stays connected in the background while kept alive`() = runBlocking {
        server.enqueue(openStream())
        val collecting = repository.events.launchIn(scope)
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }

        repository.keepAliveInBackground(true)
        visible.value = false
        delay(300)
        assertEquals(ConnectionState.Connected, repository.connection.value)
        assertEquals(1, server.requestCount)

        repository.keepAliveInBackground(false)
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Disconnected } }
        collecting.cancel()
    }

    @Test
    fun `a stream kept in the background is opened again when the app returns`() = runBlocking {
        server.enqueue(openStream())
        server.enqueue(openStream())
        val collecting = repository.events.launchIn(scope)
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }
        repository.keepAliveInBackground(true)
        visible.value = false
        delay(300)
        assertEquals(1, server.requestCount)

        // The connection may have died unseen while the phone slept: nothing tells before the read timeout.
        visible.value = true

        withTimeout(5_000) { while (server.requestCount < 2) delay(10) }
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }
        collecting.cancel()
    }

    @Test
    fun `requests after a return never use a connection from before the background`() = runBlocking {
        val connections = java.util.concurrent.CopyOnWriteArrayList<Int>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.path == "/api/event") return openStream()
                // 0 for the first request of a connection, more when a pooled one is used again.
                connections += request.sequenceNumber
                return MockResponse().setHeader("Content-Type", "application/json").setBody("""{"data":{}}""").setBodyDelay(200, TimeUnit.MILLISECONDS)
            }
        }
        val collecting = repository.events.launchIn(scope)
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }
        val api = graph.clients.active().sessions
        // Several at once, as a chat opening does: the pool is left with more than the stream takes.
        List(3) { async { awaitBody { api.sessionActive() } } }.awaitAll()
        awaitBody { api.sessionActive() }
        assertTrue("the pool is used while the app stays open", connections.last() > 0)

        visible.value = false
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Disconnected } }
        visible.value = true
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }
        awaitBody { api.sessionActive() }

        assertEquals(0, connections.last())
        collecting.cancel()
    }

    @Test
    fun `disconnects when the last collector leaves`(): Unit = runBlocking {
        server.enqueue(openStream())
        val collecting = repository.events.launchIn(scope)
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }

        collecting.cancel()

        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Disconnected } }
    }

    @Test
    fun `stops retrying when the credentials are rejected`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(stream("ses_1"))
        val collecting = repository.events.launchIn(scope)

        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Unauthorized } }

        assertNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        // With a 1 ms backoff a retry would arrive well within this window.
        assertNull(server.takeRequest(300, TimeUnit.MILLISECONDS))
        assertEquals(1, server.requestCount)
        assertEquals(ConnectionState.Unauthorized, repository.connection.value)
        collecting.cancel()
    }

    @Test
    fun `connects again on request once Access lets the same credentials through`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(403).setHeader("Server", "cloudflare").setBody("Forbidden"))
        server.enqueue(openStream())
        val collecting = repository.events.launchIn(scope)
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.AccessBlocked } }

        repository.reconnect("s1")
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }

        // A stream that works is left alone.
        repository.reconnect("s1")
        assertNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertNull(server.takeRequest(300, TimeUnit.MILLISECONDS))
        assertEquals(ConnectionState.Connected, repository.connection.value)
        collecting.cancel()
    }

    @Test
    fun `reconnects when the stream stalls`() = runBlocking {
        repository = repository(readTimeoutMillis = 300)
        // Sends `server.connected`, then nothing (not even heartbeats) for longer than the read timeout.
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(connectedEvent + ": heartbeat\n\n")
                .throttleBody(connectedEvent.length.toLong(), 2, TimeUnit.SECONDS),
        )
        server.enqueue(stream("ses_1", open = true))

        val events = withTimeout(5_000) { repository.events.take(3).toList() }

        assertEquals(
            listOf(ServerEvent.Connected, ServerEvent.Connected, ServerEvent.ExecutionStarted("ses_1")),
            events,
        )
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `network recovering cuts the reconnect wait`() = runBlocking {
        repository = repository(backoff = Backoff(initialMillis = 60_000, maxMillis = 60_000))
        server.enqueue(MockResponse().setResponseCode(503).setHeadersDelay(100, TimeUnit.MILLISECONDS))
        // Kept open: a closed stream lets a third request race the request count below.
        server.enqueue(stream("ses_1", open = true))
        val connected = scope.async { repository.events.first() }

        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Reconnecting } }
        withTimeout(5_000) { networkSignals.subscriptionCount.first { it > 0 } }
        // An offline window that outlives the failed attempt freezes the retry.
        networkSignals.value = false
        delay(300)
        networkSignals.value = true

        // Without recovery the next attempt would wait at least 30 s.
        assertEquals(ServerEvent.Connected, withTimeout(5_000) { connected.await() })
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `an open stream starts again on a new network`() = runBlocking {
        server.enqueue(openStream())
        server.enqueue(openStream())
        val collecting = repository.events.launchIn(scope)
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }
        delay(200)
        assertEquals(1, server.requestCount)

        // The old connection says nothing: it belonged to the previous network.
        networkSignals.value = false
        delay(200)
        networkSignals.value = true

        withTimeout(5_000) { while (server.requestCount < 2) delay(10) }
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }
        delay(300)
        assertEquals(2, server.requestCount)
        collecting.cancel()
    }

    @Test
    fun `no connection is attempted while offline`() = runBlocking {
        networkSignals.value = false
        repository = repository()
        server.enqueue(stream("ses_1", open = true))
        val collecting = repository.events.launchIn(scope)

        withTimeout(5_000) { networkSignals.subscriptionCount.first { it > 0 } }
        delay(200)
        assertEquals(ConnectionState.Disconnected, repository.connection.value)
        assertEquals(0, server.requestCount)

        networkSignals.value = true
        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }
        assertEquals(1, server.requestCount)
        collecting.cancel()
    }

    @Test
    fun `a server on this device connects with no network`() = runBlocking {
        networkSignals.value = false
        repository = repository(onDevice = { it == graph.servers.activeServer.value?.baseUrl })
        server.enqueue(stream("ses_1", open = true))
        val collecting = repository.events.launchIn(scope)

        withTimeout(5_000) { repository.connection.first { it == ConnectionState.Connected } }
        assertEquals(1, server.requestCount)
        collecting.cancel()
    }

    @Test
    fun `backoff grows, is capped and jittered within half of the delay`() {
        val backoff = Backoff(initialMillis = 100, maxMillis = 1_000, random = Random(42))
        repeat(50) {
            assertTrue(backoff.delayMillis(0) in 50L..100L)
            assertTrue(backoff.delayMillis(2) in 200L..400L)
            assertTrue(backoff.delayMillis(30) in 500L..1_000L)
        }
    }
}
