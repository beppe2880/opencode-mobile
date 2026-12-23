package io.github.beppe2880.opencodemobile.core.data.server

import com.russhwolf.settings.MapSettings
import io.github.beppe2880.opencodemobile.core.data.FakeServerStore
import io.github.beppe2880.opencodemobile.core.data.TestGraph
import io.github.beppe2880.opencodemobile.core.data.profile
import io.github.beppe2880.opencodemobile.core.data.settings.PreferencesSettingsRepository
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
    fun `three servers by default, then as many as the settings say`() = runBlocking {
        val settings = PreferencesSettingsRepository(prefs)
        val connected = PreferencesConnectedServers(prefs, settings, graph.servers, scope)
        assertEquals(DEFAULT_CONNECTED_SERVERS, connected.limit.value)

        settings.update { it.copy(connectedServers = 5) }
        withTimeout(5_000) { connected.limit.first { it == 5 } }
        assertEquals(5, PreferencesConnectedServers(prefs, PreferencesSettingsRepository(prefs), graph.servers, scope).limit.value)

        prefs.putInt("connected_servers", 42)
        assertEquals(DEFAULT_CONNECTED_SERVERS, PreferencesSettingsRepository(prefs).settings.value.connectedServers)
    }

    @Test
    fun `remembers the servers used last, most recent first, and forgets removed ones`() = runBlocking {
        val connected = PreferencesConnectedServers(prefs, PreferencesSettingsRepository(prefs), graph.servers, scope)
        withTimeout(5_000) { connected.recent.first { it == listOf("a") } }

        graph.servers.activate("c")
        graph.servers.activate("b")
        withTimeout(5_000) { connected.recent.first { it == listOf("b", "c", "a") } }
        assertEquals(listOf("b", "c", "a"), PreferencesConnectedServers(prefs, PreferencesSettingsRepository(prefs), graph.servers, scope).recent.value)

        graph.servers.remove("c")
        withTimeout(5_000) { connected.recent.first { it == listOf("b", "a") } }
        assertEquals("b\na", prefs.getStringOrNull("recent_servers"))
    }
}
