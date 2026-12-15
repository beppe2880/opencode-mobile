package io.github.beppe2880.opencodemobile.core.domain

/** Enough for the first layout, never for opening or stopping a command. */
data class RunningCounts(val commands: Int, val agents: Int, val unassigned: Int = 0) {
    val isEmpty: Boolean get() = commands == 0 && agents == 0 && unassigned == 0
}

/** Shared by the list and chat on the UI thread. No command text, output or child sessions. */
class RunningCountsMemory {
    private data class Entry(val counts: RunningCounts, val at: Long)

    private val entries = linkedMapOf<Pair<String, String>, Entry>()

    fun remember(server: String, session: String, work: RunningWork, now: Long, unassigned: Int = 0) {
        val key = server to session
        entries.remove(key)
        if (work.isEmpty && unassigned == 0) return
        entries[key] = Entry(RunningCounts(work.commands.size, work.agents.size, unassigned), now)
        if (entries.size > 100) entries.remove(entries.keys.first())
    }

    fun get(server: String, session: String, now: Long): RunningCounts? =
        entries[server to session]?.takeIf { now - it.at in 0L..30_000L }?.counts
}
