package io.github.beppe2880.opencodemobile.core.data.server

import com.russhwolf.settings.MapSettings
import io.github.beppe2880.opencodemobile.core.data.FakeServerStore
import io.github.beppe2880.opencodemobile.core.data.TestGraph
import io.github.beppe2880.opencodemobile.core.data.profile
import io.github.beppe2880.opencodemobile.core.domain.DEFAULT_CONNECTED_SERVERS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesConnectedServersTest {
    private val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
    private val prefs = MapSettings()
    private val graph = TestGraph(
        FakeServerStore(
            StoredServers(
                listOf(profile("a", "http://a:4096", addedAt = 3), profile("b", "http://b:4096", addedAt = 2), profile("c", "http://c:4096", addedAt = 1)),
                activeId = "a",
            ),
        ),
    )

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `three servers by default and only the offered counts are kept`() {
        val connected = PreferencesConnectedServers(prefs, graph.servers, scope)
        assertEquals(DEFAULT_CONNECTED_SERVERS, connected.limit.value)

        connected.setLimit(5)
        connected.setLimit(9)
        assertEquals(5, connected.limit.value)
        assertEquals(5, PreferencesConnectedServers(prefs, graph.servers, scope).limit.value)

        prefs.putInt("connected_servers", 42)
        assertEquals(DEFAULT_CONNECTED_SERVERS, PreferencesConnectedServers(prefs, graph.servers, scope).limit.value)
    }

    @Test
    fun `remembers the servers used last, most recent first, and forgets removed ones`() = runBlocking {
        val connected = PreferencesConnectedServers(prefs, graph.servers, scope)
        withTimeout(5_000) { connected.recent.first { it == listOf("a") } }

        graph.servers.activate("c")
        graph.servers.activate("b")
        withTimeout(5_000) { connected.recent.first { it == listOf("b", "c", "a") } }
        assertEquals(listOf("b", "c", "a"), PreferencesConnectedServers(prefs, graph.servers, scope).recent.value)

        graph.servers.remove("c")
        withTimeout(5_000) { connected.recent.first { it == listOf("b", "a") } }
        assertEquals("b\na", prefs.getStringOrNull("recent_servers"))
    }
}
