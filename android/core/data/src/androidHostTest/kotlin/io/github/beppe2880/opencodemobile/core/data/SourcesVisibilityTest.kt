package io.github.beppe2880.opencodemobile.core.data

import com.russhwolf.settings.SharedPreferencesSettings
import io.github.beppe2880.opencodemobile.core.data.server.StoredServers
import io.github.beppe2880.opencodemobile.core.data.session.PreferencesSourcesVisibilityRepository
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SourcesVisibilityTest {
    @Test
    fun `the choice of a chat survives a restart and belongs to its server`() = runTest {
        val raw = InMemoryPreferences()
        val prefs = SharedPreferencesSettings(raw)
        val store = FakeServerStore(StoredServers(listOf(profile("s1", "http://a"), profile("s2", "http://b")), activeId = "s1"))
        val servers = TestGraph(store).servers
        val visibility = PreferencesSourcesVisibilityRepository(prefs, servers, backgroundScope)
        runCurrent()
        visibility.set("chat", false)
        repeat(2) { visibility.offerIgnored() }
        assertEquals(2, PreferencesSourcesVisibilityRepository(prefs, servers, backgroundScope).ignoredOffers.value)
        assertEquals(mapOf("chat" to false), PreferencesSourcesVisibilityRepository(prefs, servers, backgroundScope).chats.value)
        servers.activate("s2")
        runCurrent()
        assertEquals(emptyMap<String, Boolean>(), visibility.chats.value)
        servers.activate("s1")
        runCurrent()
        visibility.set("chat", null)
        assertFalse(raw.contains("reply_sources/s1"))
    }
}
