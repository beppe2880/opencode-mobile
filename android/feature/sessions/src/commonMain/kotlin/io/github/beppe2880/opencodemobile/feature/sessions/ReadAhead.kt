package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Keeps the stored transcripts of the chats on screen up to date, so they open with their newest
 * messages. [show] says which chats those are now: at most [MAX_CHATS], [PARALLEL] at a time, each
 * read once for every `time.updated` it had. A chat that is no longer among them stops being read,
 * and one that only passed by while scrolling is never asked for ([settleMillis]).
 */
internal class ReadAhead(
    private val scope: CoroutineScope,
    private val settleMillis: Long = SETTLE_MS,
    private val read: suspend (sessionId: String, updatedAt: Long) -> Result<Unit>,
) {
    private class Reading(val updatedAt: Long, val job: Job)

    private val reading = HashMap<String, Reading>()

    /** The `time.updated` each chat was last read for. */
    private val done = HashMap<String, Long>()
    private val permits = Semaphore(PARALLEL)

    fun show(sessions: List<Session>) {
        val wanted = sessions.take(MAX_CHATS).associateBy { it.id }
        reading.entries.filter { (id, current) -> wanted[id]?.updatedAt != current.updatedAt }.forEach { (id, current) ->
            reading.remove(id)
            current.job.cancel()
        }
        for ((id, session) in wanted) {
            val updatedAt = session.updatedAt
            if (id in reading || done[id] == updatedAt) continue
            val job = scope.launch {
                delay(settleMillis)
                // A failed read is tried again the next time the rows on screen or their sessions change.
                if (permits.withPermit { read(id, updatedAt) }.isSuccess) done[id] = updatedAt
                reading.remove(id)
            }
            reading[id] = Reading(updatedAt, job)
        }
    }

    /** Another server is shown: nothing read so far says anything about its chats. */
    fun reset() {
        show(emptyList())
        done.clear()
    }

    companion object {
        const val MAX_CHATS = 10
        const val PARALLEL = 2
        const val SETTLE_MS = 400L
    }
}
