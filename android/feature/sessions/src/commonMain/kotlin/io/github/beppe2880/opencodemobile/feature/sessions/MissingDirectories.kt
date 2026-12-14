package io.github.beppe2880.opencodemobile.feature.sessions

/**
 * Project directories whose commands the server cannot list because the folder is gone (its
 * sessions stay listed). Asking again on every pass is a request that fails every time, so a
 * missing directory sits out a growing number of passes over every directory: 1, 2, 4, then
 * [MAX_SKIPPED] between two asks. It is asked at once when something happens in it or after a
 * reconnect, and forgotten as soon as it answers.
 */
internal class MissingDirectories {
    private class Entry(var failures: Int = 0, var skip: Int = 0)

    private val entries = mutableMapOf<String, Entry>()

    /** Whether [directory] is sitting out: only a pass that is due, or something happening in it, asks. */
    fun isSkipped(directory: String): Boolean = (entries[directory]?.skip ?: 0) > 0

    fun failed(directory: String) {
        val entry = entries.getOrPut(directory) { Entry() }
        entry.failures++
        entry.skip = minOf(1 shl (entry.failures - 1).coerceAtMost(MAX_SHIFT), MAX_SKIPPED)
    }

    fun answered(directory: String) {
        entries -= directory
    }

    /** Something happened in [directory]: the next scan asks it, and keeps backing off if it still fails. */
    fun retry(directory: String) {
        entries[directory]?.skip = 0
    }

    /** After a reconnect or a refresh by hand every directory is asked once more. */
    fun retryAll() {
        entries.values.forEach { it.skip = 0 }
    }

    fun clear() = entries.clear()

    /** The directories the pass starting now leaves out; calling it counts the pass. */
    fun sitOut(): Set<String> {
        val skipped = HashSet<String>()
        entries.forEach { (directory, entry) ->
            if (entry.skip > 0) {
                entry.skip--
                skipped += directory
            }
        }
        return skipped
    }

    private companion object {
        const val MAX_SKIPPED = 8
        const val MAX_SHIFT = 16
    }
}
