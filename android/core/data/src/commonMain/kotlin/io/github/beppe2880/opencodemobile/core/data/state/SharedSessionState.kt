package io.github.beppe2880.opencodemobile.core.data.state

import io.github.beppe2880.opencodemobile.core.domain.ReadClaim
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerSessionState
import io.github.beppe2880.opencodemobile.core.domain.SessionStateRepository
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import io.github.beppe2880.opencodemobile.core.domain.isFresh
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The reads a reconciliation makes, each of one saved server named by its id: never of whichever
 * server happens to be active when the request is sent.
 */
internal interface SessionReads {
    suspend fun active(serverId: String): Result<Set<String>>
    suspend fun permissions(serverId: String, sessionId: String): Result<*>
    suspend fun forms(serverId: String, sessionId: String): Result<*>
    suspend fun shells(serverId: String, directory: String): Result<*>
}

/**
 * The shared session state behind [SessionStateRepository]: the [projection], which the event
 * stream and the repositories feed, plus the one thing it does by itself, reconciling.
 *
 * When the app returns to the foreground (always, also when the stream stayed connected), when the
 * stream of a server (re)connects and when an execution ends with requests still waiting, what is
 * known may be out of date without any event saying so. It is then marked stale and one
 * reconciliation reads what is still stale a moment later: the running sessions, and the requests, forms and
 * commands last known to be pending, which would otherwise stay shown after they ended elsewhere.
 *
 * A hole in the event sequence of a session is a weaker hint (see [SessionProjection.onSequence]):
 * the running sessions and that session's requests are read again, at most once per
 * [gapIntervalMillis] for a server, and nothing is marked meanwhile.
 *
 * Triggers that arrive together cause one reconciliation. What a screen read meanwhile is fresh
 * again and is not read twice, and reads made at the same moment are shared. Nothing is read for
 * a server nobody watches, and nothing is ever read on a timer. Every read names its server ([reads]).
 * Folders a screen claimed for its own scan ([claimShellReads]) are not read here as well.
 */
internal class SharedSessionState(
    private val projection: SessionProjection,
    private val reads: SessionReads,
    private val servers: ServerRepository,
    private val visible: Flow<Boolean>,
    private val scope: CoroutineScope,
    private val writer: SessionWriter? = null,
    private val settleMillis: Long = RECONCILE_SETTLE_MILLIS,
    private val gapIntervalMillis: Long = GAP_INTERVAL_MILLIS,
    private val streamGraceMillis: Long = STREAM_GRACE_MILLIS,
) : SessionStateRepository {

    private val lock = SynchronizedObject()
    private val reconciling = HashMap<String, Job>()
    private val again = HashSet<String>()

    /** Sessions whose event sequence had a hole, by server, until the next reconciliation reads them. */
    private val suspects = HashMap<String, MutableSet<String>>()
    private val lastGapRead = HashMap<String, TimeMark>()

    /** Reconciliations run since the start, for tests and diagnostics. */
    var reconciliations = 0
        private set

    override fun observe(serverId: String): StateFlow<ServerSessionState> = projection.flow(serverId)

    override fun noteShellOwners(serverId: String, owners: Map<String, String>) = projection.noteShellOwners(serverId, owners)

    /**
     * The folders are the caller's to list until the claim is given back: a reconciliation leaves
     * them alone meanwhile. One the caller did not get to is reconciled then, so nothing shown as
     * running stays unread because a scan stopped half way.
     */
    override fun claimShellReads(serverId: String, directories: Collection<String>): ReadClaim {
        val claim = projection.claimShells(serverId, directories)
        return ReadClaim { if (projection.release(claim)) requestReconcile(serverId) }
    }

    /** Starts following the app's visibility and the saved servers; called once, by whoever owns [scope]. */
    fun start() {
        projection.onReconcileNeeded = ::requestReconcile
        projection.onGap = ::onGap
        scope.launch {
            // Empty until the saved servers are read: nothing is forgotten before that.
            servers.loaded.first { it }
            servers.servers.collect { saved -> retainServers(saved.mapTo(HashSet()) { it.id }) }
        }
        scope.launch {
            visible.distinctUntilChanged().drop(1).collect { shown ->
                val serverId = servers.activeServer.value?.id
                if (shown) {
                    if (serverId != null) {
                        // Always, also when the stream stayed connected: nothing says what was missed.
                        projection.markStale(serverId)
                        requestReconcile(serverId)
                    }
                } else {
                    // Leaving the foreground: what waits to be stored is written while the process still runs.
                    writer?.flush()
                }
            }
        }
    }

    /** Nothing is kept, here or in the projection, of a server that is no longer saved. */
    private fun retainServers(savedIds: Set<String>) {
        projection.retainServers(savedIds)
        synchronized(lock) {
            reconciling.entries.filter { it.key !in savedIds }.forEach { (id, job) ->
                reconciling.remove(id)
                job.cancel()
            }
            again.retainAll(savedIds)
            suspects.keys.retainAll(savedIds)
            lastGapRead.keys.retainAll(savedIds)
        }
    }

    /** A server that does not send every event of a sequence would otherwise be read at every turn. */
    private fun onGap(serverId: String, sessionId: String) {
        synchronized(lock) {
            val last = lastGapRead[serverId]
            if (last != null && last.elapsedNow().inWholeMilliseconds < gapIntervalMillis) return
            lastGapRead[serverId] = TimeSource.Monotonic.markNow()
            suspects.getOrPut(serverId) { HashSet() } += sessionId
        }
        requestReconcile(serverId)
    }

    /**
     * Coalesces the triggers that arrive together (a return to the app that also reconnects the
     * stream). One job per server: a trigger that finds it at work asks it for one more pass, and
     * the job only ends, under the same lock, when no pass is asked for, so no trigger is lost
     * between its last check and its end.
     */
    fun requestReconcile(serverId: String) {
        synchronized(lock) {
            if (serverId in reconciling) {
                again += serverId
                return
            }
            lateinit var job: Job
            job = scope.launch(start = CoroutineStart.LAZY) {
                try {
                    while (true) {
                        delay(settleMillis)
                        awaitStream(serverId)
                        synchronized(lock) { again -= serverId }
                        reconcile(serverId)
                        val done = synchronized(lock) {
                            if (again.remove(serverId)) false else reconciling.remove(serverId).let { true }
                        }
                        if (done) return@launch
                    }
                } finally {
                    // Cancelled or failed: the next trigger starts a new one.
                    synchronized(lock) { if (reconciling[serverId] === job) reconciling.remove(serverId) }
                }
            }
            reconciling[serverId] = job
            job.start()
        }
    }

    /**
     * A stream that paused in the background reconnects when the app returns: the reconciliation
     * waits a moment for it, so what it reads is read once, after the connection, and not again.
     * Without a stream it reads all the same.
     */
    private suspend fun awaitStream(serverId: String) {
        if (projection.isLive(serverId)) return
        withTimeoutOrNull(streamGraceMillis) { projection.liveness(serverId).first { it } }
    }

    /** The active server, or another one kept connected: a stream keeps what is read of it current. */
    private fun current(serverId: String): Boolean = servers.activeServer.value?.id == serverId || projection.isLive(serverId)

    private suspend fun reconcile(serverId: String) {
        // Only a server with a stream stays current once read; one nobody shows waits for its screens.
        if (!current(serverId) || projection.watchers(serverId) == 0) return
        reconciliations++
        val state = projection.flow(serverId).value
        val suspected = synchronized(lock) { suspects.remove(serverId).orEmpty() }
        coroutineScope {
            // Every read names its server: a switch while they are sent cannot send one server's
            // sessions or folders to another.
            val wanted = mutableListOf<suspend () -> Result<*>>()
            // Whatever a screen already read again since the trigger is fresh, and left alone.
            if (!state.running.isFresh || suspected.isNotEmpty()) wanted += { reads.active(serverId) }
            state.permissions.filter { (id, known) -> known.isPending() || (id in suspected && known is Tracked.Known) }.keys.take(MAX_READS)
                .forEach { id -> wanted += { reads.permissions(serverId, id) } }
            state.forms.filter { (id, known) -> known.isPending() || (id in suspected && known is Tracked.Known) }.keys.take(MAX_READS)
                .forEach { id -> wanted += { reads.forms(serverId, id) } }
            // A folder the session list is about to list in its own scan is left to it, and read here
            // only if that scan ends without getting to it.
            val claimed = projection.claimedShells(serverId)
            state.shells.filter { (directory, known) -> known.isPending() && directory !in claimed }.keys.take(MAX_READS)
                .forEach { directory -> wanted += { reads.shells(serverId, directory) } }
            // Each answer is committed by the repository that read it; a failed one leaves its value stale.
            wanted.map { read -> async { if (current(serverId)) read() else null } }.awaitAll()
        }
    }

    /** Shown as pending or running, and not confirmed since it may have changed. */
    private fun Tracked<List<*>>.isPending(): Boolean = this is Tracked.Known && stale && value.isNotEmpty()

    private companion object {
        /** Triggers closer than this share one reconciliation. */
        const val RECONCILE_SETTLE_MILLIS = 300L

        /** How long a reconciliation waits for a stream that is connecting. */
        const val STREAM_GRACE_MILLIS = 1_000L

        /** A hole in a sequence reads a server again at most this often. */
        const val GAP_INTERVAL_MILLIS = 60_000L

        /** Sessions and directories read again per kind: what was pending is few. */
        const val MAX_READS = 8
    }
}
