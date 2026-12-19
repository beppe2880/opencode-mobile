package io.github.beppe2880.opencodemobile.widget

import io.github.beppe2880.opencodemobile.core.domain.MutedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionStateRepository
import io.github.beppe2880.opencodemobile.core.domain.valueOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Reads the widget's sessions from the active server, falling back to the ones stored on the device. */
class WidgetLoader(
    private val servers: ServerRepository,
    private val sessions: SessionRepository,
    private val timeoutMillis: Long = LOAD_TIMEOUT_MILLIS,
    private val mutes: MutedSessionRepository,
    /** What the app last knew to be running, for when the server lists the sessions but not what runs. */
    private val live: SessionStateRepository = SessionStateRepository.Detached,
) {
    suspend fun load(): WidgetModel {
        // The widget can update in a fresh process, before the saved servers are read.
        servers.loaded.first { it }
        val server = servers.activeServer.value ?: return WidgetModel.NoServer
        val fresh = withTimeoutOrNull(timeoutMillis) {
            coroutineScope {
                val running = async { sessions.active() }
                val recent = sessions.list(limit = LIST_LIMIT)
                recent.getOrNull()?.let { list -> list to running.await().getOrNull() }
            }
        }
        if (fresh != null) {
            val (recent, read) = fresh
            // Not read: the sessions last known to run, and the widget does not pass for current.
            val running = read ?: live.observe(server.id).value.running.valueOrNull.orEmpty()
            return WidgetModel.Sessions(server.name, withMutes(server.id, widgetSessions(recent, running)), stale = read == null)
        }
        val cached = sessions.cachedList(server.id).orEmpty()
        // Without the server nothing is known to be running.
        return WidgetModel.Sessions(server.name, withMutes(server.id, widgetSessions(cached, emptySet())), stale = true)
    }

    private fun withMutes(serverId: String, sessions: List<WidgetSession>): List<WidgetSession> {
        val muted = mutes.mutedForServer(serverId)
        return sessions.map { it.copy(muted = it.id in muted) }
    }

    private companion object {
        const val LIST_LIMIT = 30
        const val LOAD_TIMEOUT_MILLIS = 15_000L
    }
}
