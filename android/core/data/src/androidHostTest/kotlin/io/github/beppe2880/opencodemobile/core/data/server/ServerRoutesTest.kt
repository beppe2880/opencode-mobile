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
import java.util.concurrent.TimeUnit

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

    private fun repository(networks: LocalNetworks = LocalNetworks.Unknown, graceMillis: Long = 1_000) = StoredServerRepository(
        store,
        OpenCodeClientFactory(),
        Dispatchers.Unconfined,
        newId = { "new-id" },
        localNetworks = networks,
        routeProbeTimeoutMillis = 2_000,
        directGraceMillis = graceMillis,
        isRelay = { it == relayUrl },
    )

    private val home = LocalNetworks { listOf(LocalSubnet.of(byteArrayOf(192.toByte(), 168.toByte(), 1, 20), 24)) }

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

        val repository = repository()

        assertFalse(repository.reroute("s1"))
        assertEquals(directUrl, repository.activeServer.value?.baseUrl)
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
    fun `skips private addresses of networks the phone is not on`() = runBlocking {
        // Unroutable: a probe would wait for the whole timeout.
        val elsewhere = "http://10.255.255.1:4096"
        saved(elsewhere, elsewhere, relayUrl)
        val repository = repository(networks = home)

        val elapsed = kotlin.system.measureTimeMillis { assertTrue(repository.reroute("s1")) }

        assertEquals(relayUrl, repository.activeServer.value?.baseUrl)
        assertTrue("took $elapsed ms", elapsed < 1_000)
    }

    @Test
    fun `remembers the route that worked on each network`() = runBlocking {
        // On mobile data only loopback (here the test server) and the relay are worth probing.
        saved(relayUrl, directUrl, relayUrl)
        val repository = repository(networks = home)

        repository.reroute("s1")

        assertEquals(mapOf("192.168.1.0/24" to directUrl), repository.activeServer.value?.networkRoutes)
    }

    @Test
    fun `on mobile data plain HTTP addresses are not probed`() = runBlocking {
        saved(directUrl, directUrl, relayUrl)
        val repository = repository(networks = LocalNetworks { emptyList() })

        assertTrue(repository.reroute("s1"))

        assertEquals(relayUrl, repository.activeServer.value?.baseUrl)
        assertEquals(0, direct.requestCount)
    }

    @Test
    fun `on mobile data a Tailscale address in use is still probed`() {
        assertTrue(worthProbing("http://100.98.210.125:4096", emptyList(), inUse = true))
        assertTrue(worthProbing("http://desktop.tail1234.ts.net:4096", emptyList(), inUse = true))
        assertFalse(worthProbing("http://192.168.1.7:4096", emptyList(), inUse = true))
    }

    @Test
    fun `a slow but working direct address is kept`() = runBlocking {
        direct.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = InfoDispatcher.dispatch(request).setHeadersDelay(800, TimeUnit.MILLISECONDS)
        }
        saved(directUrl, directUrl, relayUrl)
        val repository = repository(graceMillis = 200)

        assertFalse(repository.reroute("s1"))
        assertEquals(directUrl, repository.activeServer.value?.baseUrl)
    }

    @Test
    fun `a failing save keeps the address instead of throwing`() = runBlocking {
        saved(down, down, relayUrl)
        val failing = object : ServerStore {
            override fun load() = store.stored
            override fun save(servers: StoredServers) = throw IllegalStateException("keystore unavailable")
        }
        val repository = StoredServerRepository(failing, OpenCodeClientFactory(), Dispatchers.Unconfined, isRelay = { it == relayUrl })

        assertFalse(repository.reroute("s1"))
        assertEquals(down, repository.activeServer.value?.baseUrl)
    }

    @Test
    fun `a direct address slower than the grace period loses to the relay`() = runBlocking {
        direct.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = InfoDispatcher.dispatch(request).setHeadersDelay(800, TimeUnit.MILLISECONDS)
        }
        saved(down, down, directUrl, relayUrl)
        val repository = repository(graceMillis = 200)

        assertTrue(repository.reroute("s1"))

        assertEquals(relayUrl, repository.activeServer.value?.baseUrl)
    }

    @Test
    fun `a direct HTTPS address is never replaced by plain HTTP`() = runBlocking {
        val https = "https://127.0.0.1:1"
        // Saved before the chosen address was kept, then with it.
        listOf(null, https).forEach { chosen ->
            store.stored = StoredServers(
                listOf(
                    profile("s1", https).copy(
                        addresses = listOf(https, directUrl),
                        networkRoutes = mapOf("192.168.1.0/24" to directUrl),
                        chosenUrl = chosen,
                    ),
                ),
                activeId = "s1",
            )
            val repository = repository(networks = home)

            assertFalse(repository.reroute("s1"))
            assertEquals(https, repository.activeServer.value?.baseUrl)
        }
        assertEquals(0, direct.requestCount)
    }

    @Test
    fun `leaves the relay for a plain HTTP address on the LAN`() = runBlocking {
        val tunnel = "https://localhost:1"
        store.stored = StoredServers(listOf(profile("s1", tunnel).copy(addresses = listOf(tunnel, directUrl))), activeId = "s1")
        val onRelay = StoredServerRepository(store, OpenCodeClientFactory(), Dispatchers.Unconfined, isRelay = { it == tunnel })

        assertTrue(onRelay.reroute("s1"))
        assertEquals(directUrl, onRelay.activeServer.value?.baseUrl)
    }

    @Test
    fun `returns to the chosen address over the route remembered for the network`() = runBlocking {
        MockWebServer().use { other ->
            other.dispatcher = InfoDispatcher
            other.start()
            val otherUrl = other.baseUrl()
            store.stored = StoredServers(
                listOf(
                    profile("s1", otherUrl).copy(
                        addresses = listOf(otherUrl, relayUrl),
                        networkRoutes = mapOf("192.168.1.0/24" to otherUrl),
                        chosenUrl = directUrl,
                    ),
                ),
                activeId = "s1",
            )
            val repository = repository(networks = home)

            assertTrue(repository.reroute("s1"))
            assertEquals(directUrl, repository.activeServer.value?.baseUrl)
        }
    }

    @Test
    fun `falls back when the chosen address does not answer and keeps it as chosen`() = runBlocking {
        relay.dispatcher = InfoDispatcher(listOf("http://10.0.0.5:4096", relayUrl))
        store.stored = StoredServers(listOf(profile("s1", down).copy(addresses = listOf(down, relayUrl), chosenUrl = down)), activeId = "s1")
        val repository = repository()

        assertTrue(repository.reroute("s1"))
        repository.refresh("s1")

        val server = repository.activeServer.value
        assertEquals(relayUrl, server?.baseUrl)
        assertEquals(down, server?.chosenUrl)
        assertEquals(listOf(relayUrl, down, "http://10.0.0.5:4096"), server?.addresses)
    }

    @Test
    fun `signing in keeps the address it was done with unless it is the relay`() = runBlocking {
        val repository = repository()

        assertEquals(directUrl, repository.addWithPassword(directUrl, "pw").getOrThrow().chosenUrl)
        relay.dispatcher = InfoDispatcher(listOf(relayUrl))
        assertNull(repository.addWithPassword(relayUrl, "pw").getOrThrow().chosenUrl)

        saved(relayUrl, relayUrl)
        store.stored = store.stored.copy(profiles = store.stored.profiles.map { it.copy(chosenUrl = directUrl) })
        val again = repository().addWithPassword(relayUrl, "new-pw").getOrThrow()
        assertEquals("s1", again.id)
        assertEquals(directUrl, again.chosenUrl)
    }

    @Test
    fun `another server at the same plain HTTP address does not replace one that is on its relay`() = runBlocking {
        fun homeOnRelay() {
            store.stored = StoredServers(listOf(profile("s1", relayUrl).copy(addresses = listOf(relayUrl, directUrl), chosenUrl = directUrl)), "s1")
        }
        // The same private address on another network: nothing says it is the same server.
        homeOnRelay()
        assertEquals("new-id", repository().addWithPassword(directUrl, "other-pw").getOrThrow().id)
        assertEquals(setOf("s1", "new-id"), store.stored.profiles.map { it.id }.toSet())

        // It reports the relay of the saved server, so it is that one.
        homeOnRelay()
        direct.dispatcher = InfoDispatcher(listOf(directUrl, relayUrl))
        assertEquals("s1", repository().addWithPassword(directUrl, "new-pw").getOrThrow().id)
        assertEquals(1, store.stored.profiles.size)
    }

    @Test
    fun `an HTTPS server saved before the chosen address was kept does not reach plain HTTP through the relay`() = runBlocking {
        val https = "https://127.0.0.1:1"
        relay.dispatcher = InfoDispatcher(listOf(directUrl, relayUrl))
        saved(https, https, directUrl, relayUrl)
        val repository = repository()

        assertTrue(repository.reroute("s1"))
        repository.refresh("s1")
        assertFalse(repository.reroute("s1"))

        val server = repository.activeServer.value
        assertEquals(relayUrl, server?.baseUrl)
        assertEquals(https, server?.chosenUrl)
        assertEquals(0, direct.requestCount)
    }

    @Test
    fun `signing in through the relay keeps the HTTPS address of a server saved before it was kept`() = runBlocking {
        val https = "https://127.0.0.1:1"
        relay.dispatcher = InfoDispatcher(listOf(directUrl, relayUrl))
        saved(https, https, relayUrl)

        val again = repository().addWithPassword(relayUrl, "new-pw").getOrThrow()

        assertEquals("s1", again.id)
        assertEquals(https, again.chosenUrl)
    }

    @Test
    fun `addresses worth probing from the phone's networks`() {
        val subnets = home.subnets()
        assertTrue(worthProbing("http://192.168.1.7:4096", subnets))
        assertFalse(worthProbing("http://192.168.80.1:4096", subnets))
        assertFalse(worthProbing("http://172.17.0.1:4096", subnets))
        assertTrue(worthProbing("http://100.98.210.125:4096", subnets))
        assertTrue(worthProbing("http://127.0.0.1:4096", subnets))
        assertFalse(worthProbing("http://100.98.210.125:4096", emptyList()))
        assertTrue(worthProbing("https://abc.xyz1.opentunnel.xyz", emptyList()))
        val wide = LocalSubnet.of(byteArrayOf(200.toByte(), 168.toByte(), 1, 5), 0)
        assertTrue(wide.contains(LocalSubnet.parseIpv4("8.8.8.8")!!))
        val single = LocalSubnet.of(byteArrayOf(200.toByte(), 168.toByte(), 1, 5), 32)
        assertTrue(single.contains(LocalSubnet.parseIpv4("200.168.1.5")!!))
        assertFalse(single.contains(LocalSubnet.parseIpv4("200.168.1.6")!!))
        assertTrue(worthProbing("http://desktop.local:4096", subnets))
        assertTrue(worthProbing("http://192.168.80.1:4096", null))
        assertFalse(worthProbing("http://192.168.1.7:4096", emptyList()))
        assertEquals("192.168.1.0/24", networkKey(subnets))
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
