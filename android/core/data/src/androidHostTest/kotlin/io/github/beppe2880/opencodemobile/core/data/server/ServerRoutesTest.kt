package io.github.beppe2880.opencodemobile.core.data.server

import io.github.beppe2880.opencodemobile.core.data.FakeServerStore
import io.github.beppe2880.opencodemobile.core.data.baseUrl
import io.github.beppe2880.opencodemobile.core.data.profile
import io.github.beppe2880.opencodemobile.core.domain.ServerRoute
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ServerRoutesTest {

    private val direct = MockWebServer()
    private val relay = MockWebServer()
    private val store = FakeServerStore()
    private lateinit var directUrl: String
    private lateinit var relayUrl: String
    private val down = "http://127.0.0.1:1"

    @Before
    fun setUp() {
        listOf(direct, relay).forEach {
            it.dispatcher = InfoDispatcher
            it.start()
        }
        directUrl = direct.baseUrl()
        relayUrl = relay.baseUrl()
    }

    @After
    fun tearDown() {
        direct.shutdown()
        relay.shutdown()
    }

    private fun repository() = StoredServerRepository(
        store,
        OpenCodeClientFactory(),
        Dispatchers.Unconfined,
        newId = { "new-id" },
        routeProbeTimeoutMillis = 2_000,
        isRelay = { it == relayUrl },
    )

    private fun saved(baseUrl: String, vararg addresses: String) {
        store.stored = StoredServers(listOf(profile("s1", baseUrl).copy(addresses = addresses.toList())), activeId = "s1")
    }

    @Test
    fun `pairing keeps the reported addresses usable from a phone`() = runBlocking {
        val reported = listOf("http://10.0.0.5:4096", "http://203.0.113.5:4096", "https://abc.xyz1.opentunnel.xyz", directUrl)
        direct.dispatcher = InfoDispatcher(reported)

        val profile = repository().addWithPassword(directUrl, "pw").getOrThrow()

        // Public plain HTTP would send the secret over the internet unencrypted.
        assertEquals(listOf(directUrl, "http://10.0.0.5:4096", "https://abc.xyz1.opentunnel.xyz"), profile.addresses)
        assertEquals(ServerRoute.Local, profile.route)
    }

    @Test
    fun `switches to the relay when no direct address answers`() = runBlocking {
        saved(down, down, relayUrl)
        val repository = repository()

        assertTrue(repository.reroute("s1"))

        assertEquals(relayUrl, repository.activeServer.value?.baseUrl)
        assertEquals(relayUrl, store.stored.profiles.single().baseUrl)
    }

    @Test
    fun `returns to a direct address once it answers`() = runBlocking {
        saved(relayUrl, down, directUrl, relayUrl)
        val repository = repository()

        assertTrue(repository.reroute("s1"))

        assertEquals(directUrl, repository.activeServer.value?.baseUrl)
    }

    @Test
    fun `keeps a direct address that answers`() = runBlocking {
        saved(directUrl, directUrl, relayUrl)

        assertFalse(repository().reroute("s1"))
        assertEquals(0, relay.requestCount)
    }

    @Test
    fun `keeps the address when nothing answers`() = runBlocking {
        relay.shutdown()
        saved(directUrl, directUrl, relayUrl)
        direct.shutdown()
        val repository = repository()

        assertFalse(repository.reroute("s1"))
        assertEquals(directUrl, repository.activeServer.value?.baseUrl)
    }

    @Test
    fun `a server rejecting the credentials is not a route`() = runBlocking {
        relay.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setResponseCode(401)
        }
        saved(down, down, relayUrl)

        assertFalse(repository().reroute("s1"))
    }

    @Test
    fun `refreshing replaces the addresses and keeps the one in use`() = runBlocking {
        saved(directUrl, directUrl, "http://10.0.0.9:4096")
        direct.dispatcher = InfoDispatcher(listOf("http://10.0.0.5:4096/", "https://abc.xyz1.opentunnel.xyz"))
        val repository = repository()

        repository.refresh("s1")

        assertEquals(listOf(directUrl, "http://10.0.0.5:4096", "https://abc.xyz1.opentunnel.xyz"), repository.activeServer.value?.addresses)
    }

    @Test
    fun `pairing again through the relay updates the same server`() = runBlocking {
        saved(directUrl, directUrl, relayUrl)
        relay.dispatcher = InfoDispatcher(listOf(directUrl, relayUrl))

        val profile = repository().addWithPassword(relayUrl, "new-pw").getOrThrow()

        assertEquals("s1", profile.id)
        assertEquals(relayUrl, profile.baseUrl)
        assertEquals(1, store.stored.profiles.size)
    }

    @Test
    fun `route is shown only for servers with a relay`() {
        val tunnel = "https://abc.xyz1.opentunnel.xyz"
        assertNull(profile("a", "http://10.0.0.5:4096").route)
        assertEquals(ServerRoute.Local, profile("a", "http://10.0.0.5:4096").copy(addresses = listOf(tunnel)).route)
        assertEquals(ServerRoute.Remote, profile("a", tunnel).copy(addresses = listOf(tunnel)).route)
    }

    private open class InfoDispatcher(private val urls: List<String> = emptyList()) : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse {
            val list = urls.joinToString(",") { "\"$it\"" }
            return MockResponse().setHeader("Content-Type", "application/json")
                .setBody("""{"version":"2.4.3","pid":1,"urls":[$list],"paths":{"tmp":"/tmp"}}""")
        }

        companion object : InfoDispatcher()
    }
}
