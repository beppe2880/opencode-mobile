package io.github.beppe2880.opencodemobile.core.domain

/** Enough for the first layout, never for opening or stopping a command. */
data class RunningCounts(val commands: Int, val agents: Int, val unassigned: Int = 0) {
    val isEmpty: Boolean get() = commands == 0 && agents == 0 && unassigned == 0
}

/**
 * What the shared state knows to run under [sessionId], for a chat to show at once while it reads
 * its own work: only counts. Confirmed values are current, whenever they were read. Values not
 * confirmed since the stream dropped or the app came back are only shown while recent: they were
 * current no longer than [RUNNING_COUNTS_MAX_AGE_MS] before [now], counted for this session's own
 * sources, and older ones would more likely mislead. Null when nothing is known or nothing runs.
 */
fun ServerSessionState.runningCounts(sessionId: String, now: Long): RunningCounts? {
    val session = sessions[sessionId] ?: return null
    val work = workOf(session) as? Tracked.Known ?: return null
    if (work.stale && now - workKnownAt(session) !in 0L..RUNNING_COUNTS_MAX_AGE_MS) return null
    return RunningCounts(work.value.commands.size, work.value.agents.size, unassignedIn(session.directory).size).takeUnless { it.isEmpty }
}

const val RUNNING_COUNTS_MAX_AGE_MS = 30_000L
