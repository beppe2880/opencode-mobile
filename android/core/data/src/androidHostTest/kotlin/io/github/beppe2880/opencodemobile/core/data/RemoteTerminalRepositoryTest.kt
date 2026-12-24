package io.github.beppe2880.opencodemobile.core.data

import io.github.beppe2880.opencodemobile.core.data.events.NetworkMonitor
import io.github.beppe2880.opencodemobile.core.data.server.StoredServers
import io.github.beppe2880.opencodemobile.core.data.terminal.RemoteTerminalRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.TerminalLink
import io.github.beppe2880.opencodemobile.core.domain.TerminalUpdate
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** The mock server listens on loopback; these tests treat it as a server across the network. */
private val AsRemote: (String) -> Boolean = { false }

class RemoteTerminalRepositoryTest {

    private val server = MockWebServer()
    private val network = FakeNetwork()
    private lateinit var terminals: RemoteTerminalRepository

    @Before
    fun setUp() {
        server.start()
        network.state.value = true
        terminals = RemoteTerminalRepository(TestGraph.activeOn(server).clients, retryDelaysMillis = listOf(0), network = network, onDevice = AsRemote)
    }

    @After
    fun tearDown() = server.shutdown()

    private fun cursorFrame(cursor: Long): ByteString = (byteArrayOf(0) + """{"cursor":$cursor}""".encodeToByteArray()).toByteString()

    private fun socket(onOpen: (WebSocket) -> Unit, onBytes: (WebSocket, ByteString) -> Unit = { _, _ -> }) = MockResponse().withWebSocketUpgrade(
        object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) = onOpen(webSocket)
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = onBytes(webSocket, bytes)
        },
    )

    private fun List<TerminalUpdate>.describe() = map(::describeOne)

    private fun describeOne(update: TerminalUpdate) = when (update) {
        is TerminalUpdate.Output -> "out:${update.text}"
        is TerminalUpdate.Link -> update.state.name
    }

    @Test
    fun `a dropped connection resumes from the cursor instead of replaying the output again`() = runBlocking {
        server.enqueue(
            socket({ ws ->
                ws.send("hello")
                ws.send(cursorFrame(5))
                ws.send("abc")
                ws.close(1001, "server restart")
            }),
        )
        server.enqueue(
            socket({ ws ->
                ws.send(cursorFrame(8))
                ws.send("xyz")
                ws.close(1000, null)
            }),
        )

        val updates = withTimeout(10_000) { terminals.attach("/work", "pty_1", emptyFlow()).toList() }

        assertEquals(
            listOf("Connecting", "out:hello", "Connected", "out:abc", "Reconnecting", "Connected", "out:xyz", "Exited"),
            updates.describe(),
        )
        assertEquals("/api/pty/pty_1/connect?location%5Bdirectory%5D=%2Fwork", server.takeRequest().path)
        assertEquals("/api/pty/pty_1/connect?location%5Bdirectory%5D=%2Fwork&cursor=8", server.takeRequest().path)
    }

    @Test
    fun `typed input reaches the server as binary frames with the saved credentials`() = runBlocking {
        val received = LinkedBlockingQueue<String>()
        server.enqueue(
            socket(
                onOpen = { ws -> ws.send(cursorFrame(0)) },
                onBytes = { ws, bytes ->
                    received += bytes.utf8()
                    if (bytes.utf8() == "\r") ws.close(1000, null)
                },
            ),
        )

        val updates = withTimeout(10_000) {
            terminals.attach("/work", "pty_1", flowOf("ls".encodeToByteArray(), "\r".encodeToByteArray())).toList()
        }

        assertEquals(listOf("ls", "\r"), listOf(received.poll(5, TimeUnit.SECONDS), received.poll(5, TimeUnit.SECONDS)))
        assertEquals(listOf("Connecting", "Connected", "Exited"), updates.describe())
        assertTrue(server.takeRequest().getHeader("Authorization")!!.startsWith("Basic "))
    }

    @Test
    fun `a hidden terminal pauses reconnects and resumes from its cursor when shown`() = runBlocking {
        val visible = MutableStateFlow(true)
        terminals = RemoteTerminalRepository(TestGraph.activeOn(server).clients, retryDelaysMillis = listOf(200), network = network, onDevice = AsRemote)
        server.enqueue(
            socket({ ws ->
                ws.send("hello")
                ws.send(cursorFrame(5))
                ws.close(1001, "server restart")
            }),
        )
        server.enqueue(
            socket({ ws ->
                ws.send(cursorFrame(5))
                ws.send("xyz")
                ws.close(1000, null)
            }),
        )
        val updates = Channel<TerminalUpdate>(Channel.UNLIMITED)
        val collector = launch {
            terminals.attach("/work", "pty_1", emptyFlow(), visible).collect { updates.send(it) }
            updates.close()
        }

        assertEquals("Connecting", describeOne(updates.receive()))
        assertEquals("out:hello", describeOne(updates.receive()))
        assertEquals("Connected", describeOne(updates.receive()))
        assertEquals("Reconnecting", describeOne(updates.receive()))
        visible.value = false
        delay(400)
        assertEquals(1, server.requestCount)
        visible.value = true
        assertEquals("Connected", describeOne(updates.receive()))
        assertEquals("out:xyz", describeOne(updates.receive()))
        assertEquals("Exited", describeOne(updates.receive()))
        assertEquals("/api/pty/pty_1/connect?location%5Bdirectory%5D=%2Fwork", server.takeRequest().path)
        assertEquals("/api/pty/pty_1/connect?location%5Bdirectory%5D=%2Fwork&cursor=5", server.takeRequest().path)
    }

    @Test
    fun `an offline network pauses terminal reconnects until it recovers`() = runBlocking {
        network.state.value = false
        terminals = RemoteTerminalRepository(TestGraph.activeOn(server).clients, retryDelaysMillis = listOf(200), network = network, onDevice = AsRemote)
        server.enqueue(
            socket({ ws ->
                ws.send(cursorFrame(0))
                ws.send("xyz")
                ws.close(1000, null)
            }),
        )
        val updates = Channel<TerminalUpdate>(Channel.UNLIMITED)
        val collector = launch {
            terminals.attach("/work", "pty_1", emptyFlow()).collect { updates.send(it) }
            updates.close()
        }

        assertEquals("Connecting", describeOne(updates.receive()))
        delay(300)
        assertEquals(0, server.requestCount)

        network.state.value = true
        assertEquals("Connected", describeOne(updates.receive()))
        assertEquals("out:xyz", describeOne(updates.receive()))
        assertEquals("Exited", describeOne(updates.receive()))
        collector.cancel()
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a terminal on this device connects with no network`() = runBlocking {
        network.state.value = false
        terminals = RemoteTerminalRepository(TestGraph.activeOn(server).clients, retryDelaysMillis = listOf(200), network = network)
        server.enqueue(
            socket({ ws ->
                ws.send(cursorFrame(0))
                ws.send("xyz")
                ws.close(1000, null)
            }),
        )
        val updates = Channel<TerminalUpdate>(Channel.UNLIMITED)
        val collector = launch {
            terminals.attach("/work", "pty_1", emptyFlow()).collect { updates.send(it) }
            updates.close()
        }

        assertEquals("Connecting", describeOne(updates.receive()))
        assertEquals("Connected", describeOne(withTimeout(5_000) { updates.receive() }))
        assertEquals("out:xyz", describeOne(updates.receive()))
        collector.cancel()
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a terminal on this device waits for its password instead of failing`() = runBlocking {
        val local = profile("s1", server.url("/").toString().trimEnd('/')).copy(id = ThisDevice.SERVER_ID, secret = "")
        val graph = TestGraph(FakeServerStore(StoredServers(listOf(local), activeId = local.id)))
        terminals = RemoteTerminalRepository(graph.clients, retryDelaysMillis = listOf(0), network = network)
        server.enqueue(MockResponse().setBody("""{"version":"2.5.1","pid":1,"urls":[],"paths":{"tmp":"/tmp"}}"""))
        server.enqueue(
            socket({ ws ->
                ws.send(cursorFrame(0))
                ws.close(1000, null)
            }),
        )
        val updates = Channel<TerminalUpdate>(Channel.UNLIMITED)
        val collector = launch { terminals.attach("/work", "pty_1", emptyFlow()).collect { updates.send(it) } }
        assertEquals("Connecting", describeOne(updates.receive()))
        assertEquals("Reconnecting", describeOne(withTimeout(5_000) { updates.receive() }))
        assertEquals(0, server.requestCount)

        graph.servers.connectThisDevice(server.port, "fresh", activate = false).getOrThrow()

        assertEquals("Connected", describeOne(withTimeout(5_000) { updates.receive() }))
        collector.cancel()
    }

    @Test
    fun `a terminal shown while offline waits, looks disconnected and resumes from its cursor online`() = runBlocking {
        val visible = MutableStateFlow(true)
        val closed = CountDownLatch(1)
        server.enqueue(
            MockResponse().withWebSocketUpgrade(
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        webSocket.send(cursorFrame(3))
                    }

                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                        webSocket.close(1000, null)
                        closed.countDown()
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = closed.countDown()
                },
            ),
        )
        server.enqueue(
            socket({ ws ->
                ws.send(cursorFrame(3))
                ws.send("new")
                ws.close(1000, null)
            }),
        )
        val updates = Channel<TerminalUpdate>(Channel.UNLIMITED)
        val collector = launch {
            terminals.attach("/work", "pty_1", emptyFlow(), visible).collect { updates.send(it) }
            updates.close()
        }
        assertEquals("Connecting", describeOne(updates.receive()))
        assertEquals("Connected", describeOne(updates.receive()))

        // Hidden first, then the network goes: the network was online when the loop last checked it.
        visible.value = false
        assertTrue(withContext(Dispatchers.IO) { closed.await(5, TimeUnit.SECONDS) })
        // Lets the attach loop come back to its wait while still online.
        delay(300)
        network.state.value = false
        visible.value = true
        assertEquals("Reconnecting", describeOne(withTimeout(5_000) { updates.receive() }))
        delay(500)
        assertEquals(1, server.requestCount)

        network.state.value = true
        assertEquals("Connected", describeOne(withTimeout(5_000) { updates.receive() }))
        assertEquals("out:new", describeOne(updates.receive()))
        assertEquals("Exited", describeOne(updates.receive()))
        collector.join()
        server.takeRequest()
        assertEquals("/api/pty/pty_1/connect?location%5Bdirectory%5D=%2Fwork&cursor=3", server.takeRequest().path)
    }

    @Test
    fun `a network that returns while the terminal is hidden waits until it is shown`() = runBlocking {
        val visible = MutableStateFlow(true)
        network.state.value = false
        server.enqueue(
            socket({ ws ->
                ws.send(cursorFrame(0))
                ws.close(1000, null)
            }),
        )
        val updates = Channel<TerminalUpdate>(Channel.UNLIMITED)
        val collector = launch {
            terminals.attach("/work", "pty_1", emptyFlow(), visible).collect { updates.send(it) }
            updates.close()
        }
        assertEquals("Connecting", describeOne(updates.receive()))
        visible.value = false
        network.state.value = true
        delay(500)
        assertEquals(0, server.requestCount)

        visible.value = true
        assertEquals("Connected", describeOne(withTimeout(5_000) { updates.receive() }))
        assertEquals("Exited", describeOne(updates.receive()))
        collector.join()
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a connection cut without a close frame reconnects instead of ending the shell`() = runBlocking {
        server.enqueue(
            socket(
                onOpen = { ws -> ws.send(cursorFrame(2)) },
                // The client answers once it has the cursor; then the TCP connection is dropped
                // without a close frame, like a lost network.
                onBytes = { ws, _ -> ws.cancel() },
            ),
        )
        server.enqueue(
            socket({ ws ->
                ws.send(cursorFrame(4))
                ws.close(1000, null)
            }),
        )
        val input = Channel<ByteArray>(Channel.UNLIMITED)

        val updates = withTimeout(10_000) {
            terminals.attach("/work", "pty_1", input.receiveAsFlow()).onEach { update ->
                if ((update as? TerminalUpdate.Link)?.state == TerminalLink.Connected) input.send("x".encodeToByteArray())
            }.toList()
        }

        assertEquals(listOf("Connecting", "Connected", "Reconnecting", "Connected", "Exited"), updates.describe())
        server.takeRequest()
        assertEquals("/api/pty/pty_1/connect?location%5Bdirectory%5D=%2Fwork&cursor=2", server.takeRequest().path)
    }

    @Test
    fun `a terminal that is gone ends without retrying`() = runBlocking {
        server.enqueue(socket({ ws -> ws.close(4404, "session exited") }))

        val updates = withTimeout(10_000) { terminals.attach("/work", "pty_1", emptyFlow()).toList() }

        assertEquals(listOf("Connecting", "Exited"), updates.describe())
        assertEquals(1, server.requestCount)
    }

    @Test(expected = OpenCodeError.Unauthorized::class)
    fun `rejected credentials stop the terminal`(): Unit = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401))
        terminals.attach("/work", "pty_1", emptyFlow()).toList()
    }
}

private class FakeNetwork : NetworkMonitor {
    val state = MutableStateFlow(true)
    override val connected = state
}
