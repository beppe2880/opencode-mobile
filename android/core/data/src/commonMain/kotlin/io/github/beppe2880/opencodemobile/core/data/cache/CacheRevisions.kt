package io.github.beppe2880.opencodemobile.core.data.cache

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * Which stored transcripts are known not to have changed, for [MessageCache.revision]. A
 * session gets a new revision whenever its rows are read or written, and loses it whenever
 * they may have changed in a way nobody can vouch for: a write that did not find what it built
 * on, a failed or cancelled one, an eviction, a removed server, or two changes at once.
 *
 * Revisions live in memory only: after a restart nothing is known, and everything is read again.
 * Unknown is always safe; a revision is only ever given for content that was seen in one piece.
 */
internal class CacheRevisions {
    private val lock = SynchronizedObject()
    private val known = HashMap<Pair<String, String>, Long>()
    private var last = 0L

    /** Moves whenever a change starts or ends, so a read or a change can tell it ran alone. */
    private var changes = 0L

    /** Changes being stored, by server: one of them may be evicting any session of that server. */
    private val changing = HashMap<String, Int>()

    fun current(serverId: String, sessionId: String): Long? = synchronized(lock) {
        if (serverId in changing) null else known[serverId to sessionId]
    }

    fun beginRead(): Long = synchronized(lock) { changes }

    /**
     * The revision of what a read that started at [began] returned: the session's current one,
     * or a new one. Null when a change started or ended meanwhile, as the read may show the
     * rows before or after it.
     */
    fun endRead(serverId: String, sessionId: String, began: Long): Long? = synchronized(lock) {
        if (changes != began) null else known.getOrPut(serverId to sessionId) { ++last }
    }

    /** A change of [sessionId] starts, or of every session of [serverId] when null. */
    fun beginChange(serverId: String, sessionId: String?): Long = synchronized(lock) {
        forget(serverId, sessionId)
        changing[serverId] = (changing[serverId] ?: 0) + 1
        ++changes
    }

    /**
     * The change that started at [began] ended, dropping the [evicted] sessions. With
     * [asExpected] the session holds exactly what its caller meant to store, and gets a new
     * revision unless another change overlapped. A null [sessionId] also stands for a change
     * that did not complete: nothing of the server is known then.
     */
    fun endChange(serverId: String, sessionId: String?, began: Long, asExpected: Boolean, evicted: List<String>): Long? = synchronized(lock) {
        val left = (changing[serverId] ?: 1) - 1
        if (left > 0) changing[serverId] = left else changing.remove(serverId)
        val alone = changes == began
        changes++
        evicted.forEach { known.remove(serverId to it) }
        if (sessionId != null && asExpected && alone) {
            (++last).also { known[serverId to sessionId] = it }
        } else {
            forget(serverId, sessionId)
            null
        }
    }

    private fun forget(serverId: String, sessionId: String?) {
        if (sessionId != null) known.remove(serverId to sessionId) else known.keys.removeAll { it.first == serverId }
    }
}
