package io.github.beppe2880.opencodemobile.core.data.state

import io.github.beppe2880.opencodemobile.core.data.cache.ListPage
import io.github.beppe2880.opencodemobile.core.data.cache.SessionStore
import io.github.beppe2880.opencodemobile.core.domain.Session
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile

/**
 * Writes the shared state's sessions to the device store, a little after they change, so a burst
 * of events is one transaction:
 *
 * - changes of the same session replace each other while they wait; only the last is written;
 * - a quiet [debounceMillis] writes what waits, and no change waits longer than [maxDelayMillis],
 *   however steadily others keep arriving;
 * - a deletion or an urgent change (a rename) writes at once, with everything waiting, and
 *   deletions go first in the transaction;
 * - [flush] writes what waits now, for when the app leaves the foreground.
 *
 * Every write of the store, single sessions and whole lists, runs here one at a time, and what a
 * write stores is decided when its turn comes, not when it was asked for: each session as
 * [snapshots] knows it then, and none that is deleted. So the order in which writes were asked for
 * or their answers arrived does not matter: a list read before a rename is stored with the new
 * title, and a change that waited through a newer list does not put the older row back.
 *
 * Nothing that was to be written is lost to a failure or a cancellation: what a write did not
 * store waits again, unless something newer already waits for the same session. A store that keeps
 * failing is tried again a few times, further and further apart ([retryDelaysMillis]), and then
 * only when there is something else to write; a deletion keeps waiting meanwhile, so a deleted
 * session does not come back from the store.
 */
internal class SessionWriter(
    private val store: SessionStore,
    private val scope: CoroutineScope,
    private val debounceMillis: Long = 500,
    private val maxDelayMillis: Long = 2_000,
    private val retryDelaysMillis: List<Long> = listOf(2_000, 10_000, 60_000),
    private val maxPending: Int = MAX_PENDING,
) : SessionWrites {

    /** What memory knows when a write's turn comes; the shared state, once it exists. */
    @Volatile
    var snapshots: SessionSnapshots = SessionSnapshots.AsGiven

    /** A session to store as last known ([session], when memory no longer holds it) or to delete (null). */
    private class Change(val session: Session?)

    private val lock = SynchronizedObject()
    private val pending = LinkedHashMap<Pair<String, String>, Change>()

    /** Servers being emptied right now: nothing of them waits again. Empty otherwise. */
    private val clearing = HashSet<String>()
    private var quiet: Job? = null
    private var deadline: Job? = null

    /** Writes in a row the store refused. */
    private var failures = 0

    /** One transaction at a time, so a list and the changes of its sessions never interleave. */
    private val writing = Mutex()

    /** Changes waiting to be written, for tests and diagnostics. */
    val waiting: Int get() = synchronized(lock) { pending.size }

    override fun update(serverId: String, session: Session, urgent: Boolean) {
        synchronized(lock) {
            val key = serverId to session.id
            // A deletion is never undone by an update that was computed before it.
            val deleting = key in pending && pending[key]?.session == null
            if (serverId in clearing || deleting) return
            pending.remove(key)
            pending[key] = Change(session)
            bound()
        }
        schedule(urgent)
    }

    override fun delete(serverId: String, sessionId: String) {
        synchronized(lock) {
            if (serverId in clearing) return
            pending.remove(serverId to sessionId)
            pending[serverId to sessionId] = Change(null)
            bound()
        }
        schedule(urgent = true)
    }

    /** A store that never takes anything must not grow memory: the oldest updates go first, deletions last. */
    private fun bound() {
        if (pending.size <= maxPending) return
        val oldest = pending.entries.firstOrNull { it.value.session != null } ?: pending.entries.first()
        pending.remove(oldest.key)
    }

    private fun schedule(urgent: Boolean) {
        synchronized(lock) {
            quiet?.cancel()
            quiet = if (urgent) {
                null
            } else {
                scope.launch {
                    delay(debounceMillis)
                    requestFlush()
                }
            }
            if (deadline?.isActive != true) {
                deadline = scope.launch {
                    delay(maxDelayMillis)
                    requestFlush()
                }
            }
        }
        if (urgent) requestFlush()
    }

    /** In a job of its own: the timers are cancelled by newer changes, a write in progress must not be. */
    private fun requestFlush() {
        scope.launch { flush() }
    }

    /** Writes everything that waits. Best effort: a failure is logged by the store and not thrown. */
    suspend fun flush() {
        writing.withLock { writePending() }
    }

    private suspend fun writePending() {
        val batch = synchronized(lock) {
            quiet?.cancel()
            quiet = null
            deadline?.cancel()
            deadline = null
            LinkedHashMap(pending).also { pending.clear() }
        }
        if (batch.isEmpty()) return
        // What is not stored yet: given back to wait if this ends early, for whatever reason.
        val unwritten = LinkedHashMap(batch)
        var refused = false
        try {
            for ((serverId, changes) in batch.entries.groupBy { it.key.first }) {
                val keys = changes.map { it.key }
                if (!snapshots.alive(serverId)) {
                    keys.forEach(unwritten::remove)
                    continue
                }
                val asked = changes.mapNotNull { it.value.session }
                val updates = snapshots.resolve(serverId, asked)
                // Deleted since they were to be updated, and deletions of sessions the server has again.
                val gone = asked.mapTo(HashSet()) { it.id } - updates.mapTo(HashSet()) { it.id }
                val deletions = changes.filter { it.value.session == null }.map { it.key.second }
                val deletes = (deletions - snapshots.existing(serverId, deletions)) + gone
                if (store.apply(serverId, updates, deletes)) {
                    keys.forEach(unwritten::remove)
                } else {
                    refused = true
                    gone.forEach { unwritten[serverId to it] = Change(null) }
                }
            }
        } finally {
            synchronized(lock) {
                failures = if (refused) failures + 1 else if (unwritten.isEmpty()) 0 else failures
                for ((key, change) in unwritten) {
                    // Something newer already waits for it, or its server is going away.
                    if (key in pending || key.first in clearing) continue
                    pending[key] = change
                }
                while (pending.size > maxPending) bound()
                // Tried again by itself a few times; after that with the next thing there is to write.
                val wait = retryDelaysMillis.getOrNull(failures - 1)
                if (pending.isNotEmpty() && quiet?.isActive != true && deadline?.isActive != true && (wait != null || !refused)) {
                    deadline = scope.launch {
                        delay(wait ?: maxDelayMillis)
                        requestFlush()
                    }
                }
            }
        }
    }

    /**
     * Stores a list. [sessions] are stored as memory knows them when the write's turn comes, and
     * a session deleted meanwhile, or whose deletion still waits to be stored, is left out.
     * Nothing is stored when [current] says the list is no longer wanted (its server was removed
     * or re-paired since it was read), or when the server is gone.
     */
    suspend fun writeList(serverId: String, key: String, sessions: List<Session>, page: ListPage, current: () -> Boolean = { true }) {
        writing.withLock {
            if (synchronized(lock) { serverId in clearing } || !snapshots.alive(serverId) || !current()) return
            val known = snapshots.resolve(serverId, sessions)
            val deleting = synchronized(lock) { pending.filter { it.key.first == serverId && it.value.session == null }.map { it.key.second } }
            val deleted = deleting - snapshots.existing(serverId, deleting)
            store.writeList(serverId, key, if (deleted.isEmpty()) known else known.filterNot { it.id in deleted }, page)
        }
    }

    /** Forgets what waits for [serverId], lets a write in progress end, then empties its store. */
    suspend fun clearServer(serverId: String) {
        synchronized(lock) {
            clearing += serverId
            pending.keys.removeAll { it.first == serverId }
        }
        try {
            writing.withLock { store.clearServer(serverId) }
        } finally {
            synchronized(lock) {
                pending.keys.removeAll { it.first == serverId }
                clearing -= serverId
            }
        }
    }

    private companion object {
        const val MAX_PENDING = 4_096
    }
}
