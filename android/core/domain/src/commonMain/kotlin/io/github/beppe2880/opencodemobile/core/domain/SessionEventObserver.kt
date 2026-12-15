package io.github.beppe2880.opencodemobile.core.domain

/**
 * Told what the event stream of a server brings as it arrives, whoever collects
 * [EventRepository.events] and whichever screen is open: what the app remembers of a session
 * between two visits is dropped here. It adds no collector, so it never keeps the stream open.
 * Called from the stream: implementations are quick and thread-safe.
 */
interface SessionEventObserver {
    /** The stream of [serverId] connected or reconnected: events before it may have been missed. */
    fun onConnected(serverId: String)

    /** Fresh server data, never a locally restored or filtered-out row. */
    fun onSessionsRead(serverId: String, sessions: List<Session>) {}

    fun onSessionEvent(serverId: String, event: ServerEvent.SessionScoped)

    companion object {
        val None = object : SessionEventObserver {
            override fun onConnected(serverId: String) = Unit
            override fun onSessionEvent(serverId: String, event: ServerEvent.SessionScoped) = Unit
        }
    }
}
