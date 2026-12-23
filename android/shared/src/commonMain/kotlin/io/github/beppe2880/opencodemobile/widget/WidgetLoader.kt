package io.github.beppe2880.opencodemobile.widget

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.MutedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionStateRepository
import io.github.beppe2880.opencodemobile.core.domain.valueOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reads the widget's sessions from the active server, falling back to the ones stored on the device.
 *
 * Every placed widget asks for its model on each refresh: callers that ask while a load for the
 * same server is on its way share it, so one refresh reads the server once.
 */
class WidgetLoader(
    private val servers: ServerRepository,
    private val sessions: SessionRepository,
    private val timeoutMillis: Long = LOAD_TIMEOUT_MILLIS,
    private val mutes: MutedSessionRepository,
    /** What the app last knew to be running, for when the server lists the sessions but not what runs. */
    private val live: SessionStateRepository = SessionStateRepository.Detached,
    /** How many sessions the widget shows, at most (setting). */
    private val limit: () -> Int = { AppSettings().widgetSessions },
) {
    /** A load on its way; the whole profile is the key, so new credentials or another server never join it. */
    private class Flight(val server: ServerProfile, val result: CompletableDeferred<WidgetModel>)

    private val lock = Mutex()
    private var flight: Flight? = null

    suspend fun load(): WidgetModel {
        // The widget can update in a fresh process, before the saved servers are read.
        servers.loaded.first { it }
        val server = servers.activeServer.value ?: return WidgetModel.NoServer
        while (true) {
            val (shared, owner) = lock.withLock {
                // A finished load is never joined: a later refresh reads the server again.
                flight?.takeIf { it.server == server && !it.result.isCompleted }?.let { it.result to false }
                    ?: (CompletableDeferred<WidgetModel>().also { flight = Flight(server, it) } to true)
            }
            if (!owner) {
                try {
                    return shared.await()
                } catch (e: CancellationException) {
                    // The caller that loaded left before finishing: load again unless this caller left too.
                    currentCoroutineContext().ensureActive()
                    continue
                }
            }
            try {
                return loadFrom(server).also { shared.complete(it) }
            } catch (e: Throwable) {
                shared.cancel(e as? CancellationException ?: CancellationException("Widget load failed", e))
                throw e
            } finally {
                withContext(NonCancellable) {
                    lock.withLock { if (flight?.result === shared) flight = null }
                }
            }
        }
    }

    private suspend fun loadFrom(server: ServerProfile): WidgetModel {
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
            return WidgetModel.Sessions(server.name, withMutes(server.id, widgetSessions(recent, running, limit())), stale = read == null)
        }
        val cached = sessions.cachedList(server.id).orEmpty()
        // Without the server nothing is known to be running.
        return WidgetModel.Sessions(server.name, withMutes(server.id, widgetSessions(cached, emptySet(), limit())), stale = true)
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
