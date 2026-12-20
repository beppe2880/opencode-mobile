package io.github.beppe2880.opencodemobile.core.data.server

import io.github.beppe2880.opencodemobile.core.data.FakeServerStore
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.TestGraph
import io.github.beppe2880.opencodemobile.core.data.profile
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.domain.isThisDevice
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClientFactory
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/** The server the companion runs on this device: one entry, a password never stored. */
class ThisDeviceServerTest {

    private val server = MockWebServer()
    private val store = FakeServerStore()
    private val info = """{"version":"2.0.27","pid":1,"urls":["http://192.168.1.9:4096"],"paths":{"tmp":"/tmp"}}"""

    @Before
    fun setUp() = server.start(InetAddress.getByName("127.0.0.1"), 0)

    @After
    fun tearDown() = server.shutdown()

    private fun answerInfo() = server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(info))

    @Test
    fun `the server is validated then saved and activated without its password in storage`() = runBlocking {
        answerInfo()
        val repository = TestGraph(store).servers

        val saved = repository.connectThisDevice(server.port, "temp-pass", name = "This device").getOrThrow()

        assertEquals(ThisDevice.SERVER_ID, saved.id)
        assertEquals("This device", saved.name)
        assertEquals("http://127.0.0.1:${server.port}", saved.baseUrl)
        assertEquals("temp-pass", repository.activeServer.value?.secret)
        assertEquals("", store.stored.profiles.single().secret)
        assertEquals(ThisDevice.SERVER_ID, store.stored.activeId)
        // Only loopback: the addresses the server reports are not kept.
        assertTrue(saved.addresses.isEmpty())
        assertTrue(server.takeRequest().getHeader("Authorization")!!.startsWith("Basic "))
    }

    @Test
    fun `a new port keeps the same entry`() = runBlocking {
        store.stored = StoredServers(
            listOf(profile(ThisDevice.SERVER_ID, "http://127.0.0.1:1", secret = "").copy(name = "Phone")),
            activeId = null,
        )
        answerInfo()
        val repository = TestGraph(store).servers

        repository.connectThisDevice(server.port, "next", name = "Ignored", activate = false).getOrThrow()

        val entry = repository.servers.value.single()
        assertEquals("Phone", entry.name)
        assertEquals("http://127.0.0.1:${server.port}", entry.baseUrl)
        assertEquals("next", entry.secret)
        assertEquals(null, repository.activeServer.value)
    }

    @Test
    fun `a rejected password saves nothing`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"_tag":"UnauthorizedError","message":"Authentication required"}"""))
        val repository = TestGraph(store).servers

        val error = repository.connectThisDevice(server.port, "wrong", name = "This device").exceptionOrNull()

        assertTrue(error is OpenCodeError.Unauthorized)
        assertTrue(repository.servers.value.isEmpty())
        assertEquals(0, store.saves)
    }

    @Test
    fun `an invalid port or empty password is refused before any request`() = runBlocking {
        val repository = TestGraph(store).servers

        assertTrue(repository.connectThisDevice(0, "pw").isFailure)
        assertTrue(repository.connectThisDevice(70_000, "pw").isFailure)
        assertTrue(repository.connectThisDevice(server.port, "").isFailure)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `forgetting drops the password and keeps the entry`() = runBlocking {
        answerInfo()
        val repository = TestGraph(store).servers
        repository.connectThisDevice(server.port, "temp-pass", name = "This device").getOrThrow()

        repository.forgetThisDevice()

        val entry = repository.servers.value.single()
        assertTrue(entry.isThisDevice)
        assertEquals("", entry.secret)
        assertEquals(ThisDevice.SERVER_ID, repository.activeServer.value?.id)
    }

    @Test
    fun `a server added by hand on the same address stays a separate entry`() = runBlocking {
        answerInfo()
        answerInfo()
        val repository = TestGraph(store).servers
        repository.connectThisDevice(server.port, "temp-pass", name = "This device").getOrThrow()

        val manual = repository.addWithPassword("http://127.0.0.1:${server.port}", "typed").getOrThrow()

        assertEquals(2, repository.servers.value.size)
        assertTrue(!manual.isThisDevice)
        assertEquals("temp-pass", repository.servers.value.single { it.isThisDevice }.secret)
        // The password typed by hand is stored as usual.
        assertEquals("typed", store.stored.profiles.single { !it.isThisDevice }.secret)
    }

    @Test
    fun `refreshing never learns other addresses for the server on this device`() = runBlocking {
        answerInfo()
        val repository = TestGraph(store).servers
        repository.connectThisDevice(server.port, "temp-pass", name = "This device").getOrThrow()

        repository.refresh(ThisDevice.SERVER_ID)

        assertTrue(repository.servers.value.single().addresses.isEmpty())
        assertEquals(1, server.requestCount)
    }

    /** A repository and clients wired like the app: a dropped password closes the cached client. */
    private class Graph(store: FakeServerStore) {
        val factory = OpenCodeClientFactory()
        val replaced = mutableListOf<Int>()
        lateinit var clients: OpenCodeClients
        val servers = StoredServerRepository(
            store, factory, Dispatchers.Unconfined, clock = { 100 }, newId = { "new-id" },
            onLeaseDropped = { clients.forget(it) },
        )

        init {
            clients = OpenCodeClients(factory, servers) { _, generation -> replaced += generation }
        }
    }

    @Test
    fun `without its password no request leaves the app, not even to the last port`() = runBlocking {
        store.stored = StoredServers(listOf(profile(ThisDevice.SERVER_ID, "http://127.0.0.1:${server.port}", secret = "")), ThisDevice.SERVER_ID)
        val graph = Graph(store)

        val result = resultOf { awaitBody { graph.clients.active().server.serverInfo() } }

        assertTrue(result.exceptionOrNull() is OpenCodeError.Unauthorized)
        assertTrue(runCatching { graph.clients.activeCall() }.exceptionOrNull() is OpenCodeError.Unauthorized)
        assertTrue(runCatching { graph.clients.callTo(ThisDevice.SERVER_ID) }.exceptionOrNull() is OpenCodeError.Unauthorized)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `dropping the password closes the cached client and a new one never reuses its generation`() = runBlocking {
        answerInfo()
        answerInfo()
        val graph = Graph(store)
        graph.servers.connectThisDevice(server.port, "first", name = "This device").getOrThrow()
        val first = graph.clients.activeCall().generation

        graph.servers.forgetThisDevice()
        assertTrue(runCatching { graph.clients.active() }.exceptionOrNull() is OpenCodeError.Unauthorized)
        graph.servers.connectThisDevice(server.port, "second").getOrThrow()
        val second = graph.clients.activeCall()

        assertTrue(second.generation > first)
        assertEquals(listOf(second.generation), graph.replaced)
        assertEquals("second", second.profile.secret)
    }

    @Test
    fun `a password dropped during validation is not brought back`() = runBlocking {
        store.stored = StoredServers(listOf(profile(ThisDevice.SERVER_ID, "http://127.0.0.1:1", secret = "")), ThisDevice.SERVER_ID)
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(info).setHeadersDelay(500, TimeUnit.MILLISECONDS))
        val repository = TestGraph(store).servers

        val connecting = async(Dispatchers.IO) { repository.connectThisDevice(server.port, "late", activate = false) }
        server.takeRequest(5, TimeUnit.SECONDS)
        repository.forgetThisDevice()

        assertTrue(connecting.await().isFailure)
        assertEquals("", repository.servers.value.single().secret)
    }

    @Test
    fun `a removed server is not brought back by a refresh of its password`() = runBlocking {
        answerInfo()
        answerInfo()
        val repository = TestGraph(store).servers
        repository.connectThisDevice(server.port, "lease", name = "This device").getOrThrow()
        repository.remove(ThisDevice.SERVER_ID)

        val result = repository.connectThisDevice(server.port, "lease", activate = false)

        assertTrue(result.isFailure)
        assertTrue(repository.servers.value.isEmpty())
    }

    @Test
    fun `switching to the server on this device drops its password until the companion is asked again`() = runBlocking {
        answerInfo()
        val dropped = mutableListOf<String>()
        store.stored = StoredServers(listOf(profile("remote", "http://192.168.1.9:4096")), "remote")
        val repository = StoredServerRepository(store, OpenCodeClientFactory(), Dispatchers.Unconfined, onLeaseDropped = { dropped += it })
        repository.connectThisDevice(server.port, "lease", name = "This device").getOrThrow()
        repository.activate("remote")
        assertEquals("lease", repository.servers.value.single { it.isThisDevice }.secret)

        repository.activate(ThisDevice.SERVER_ID)

        assertEquals(ThisDevice.SERVER_ID, repository.activeServer.value?.id)
        assertEquals("", repository.activeServer.value?.secret)
        assertEquals(listOf(ThisDevice.SERVER_ID), dropped)
    }
}
