package io.github.beppe2880.opencodemobile.core.data.server

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.domain.ConnectedServersRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * How many saved servers stay connected ([settings]), and the order they were last used in, in the
 * non-sensitive settings: `recent_servers` (ids separated by new lines, the most recent first); ids
 * of servers that are no longer saved are dropped as the saved servers change.
 */
internal class PreferencesConnectedServers(
    private val prefs: Settings,
    settings: SettingsRepository,
    servers: ServerRepository,
    scope: CoroutineScope,
) : ConnectedServersRepository {
    private val lock = SynchronizedObject()

    override val limit: StateFlow<Int> = settings.settings
        .map { it.connectedServers }
        .stateIn(scope, SharingStarted.Eagerly, settings.settings.value.connectedServers)

    private val _recent = MutableStateFlow(readRecent(prefs))
    override val recent: StateFlow<List<String>> = _recent.asStateFlow()

    init {
        scope.launch {
            servers.activeServer.map { it?.id }.filterNotNull().distinctUntilChanged().collect(::used)
        }
        scope.launch {
            // Empty until the saved servers are read: nothing is forgotten before that.
            servers.loaded.first { it }
            servers.servers.collect { saved -> retain(saved.mapTo(HashSet()) { it.id }) }
        }
    }

    private fun used(serverId: String) = update { listOf(serverId) + (it - serverId) }

    private fun retain(saved: Set<String>) = update { recent -> recent.filter { it in saved } }

    private fun update(transform: (List<String>) -> List<String>) = synchronized(lock) {
        val next = transform(_recent.value).take(MAX_RECENT)
        if (next == _recent.value) return@synchronized
        _recent.value = next
        if (next.isEmpty()) prefs.remove(KEY_RECENT) else prefs.putString(KEY_RECENT, next.joinToString("\n"))
    }

    companion object {
        private const val KEY_RECENT = "recent_servers"
        private const val MAX_RECENT = 20

        private fun readRecent(prefs: Settings): List<String> =
            prefs.getStringOrNull(KEY_RECENT)?.split('\n')?.filter { it.isNotBlank() }?.distinct().orEmpty()
    }
}
