package io.github.beppe2880.opencodemobile.core.data.session

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SourcesVisibilityRepository
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Persists the choice of each chat per saved server; corrupt or absent data means no choices. */
internal class PreferencesSourcesVisibilityRepository(
    private val prefs: Settings,
    private val servers: ServerRepository,
    scope: CoroutineScope,
) : SourcesVisibilityRepository {
    private val lock = SynchronizedObject()
    private val state = MutableStateFlow(read(servers.activeServer.value?.id))
    override val chats = state.asStateFlow()

    init {
        scope.launch {
            servers.activeServer.map { it?.id }.distinctUntilChanged().collect {
                synchronized(lock) { state.value = read(servers.activeServer.value?.id) }
            }
        }
    }

    override fun set(sessionId: String, visible: Boolean?) = synchronized(lock) {
        val serverId = servers.activeServer.value?.id ?: return@synchronized
        val next = read(serverId) - sessionId + listOfNotNull(visible?.let { sessionId to it })
        if (next.isEmpty()) prefs.remove(key(serverId)) else prefs.putString(key(serverId), Json.encodeToString(Entries, next))
        state.value = next
    }

    private val ignored = MutableStateFlow(prefs.getInt(IGNORED_OFFERS, 0))
    override val ignoredOffers = ignored.asStateFlow()

    override fun offerIgnored() = synchronized(lock) {
        ignored.value++
        prefs.putInt(IGNORED_OFFERS, ignored.value)
    }

    private fun read(serverId: String?): Map<String, Boolean> {
        val raw = serverId?.let { prefs.getStringOrNull(key(it)) } ?: return emptyMap()
        return try {
            Json.decodeFromString(Entries, raw)
        } catch (_: IllegalArgumentException) {
            emptyMap()
        }
    }

    companion object {
        private val Entries = MapSerializer(String.serializer(), Boolean.serializer())
        private const val IGNORED_OFFERS = "sources_offers_ignored"
        private fun key(serverId: String) = "reply_sources/$serverId"
        fun clearServer(prefs: Settings, serverId: String) = prefs.remove(key(serverId))
    }
}
