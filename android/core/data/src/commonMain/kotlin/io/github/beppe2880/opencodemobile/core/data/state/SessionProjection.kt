package io.github.beppe2880.opencodemobile.core.data.state

import io.github.beppe2880.opencodemobile.core.data.nowMillis
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.RunningAgent
import io.github.beppe2880.opencodemobile.core.domain.RunningCommand
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.ServerSessionState
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the projection wants kept on the device; calls return at once and never fail. */
internal interface SessionWrites {
    /** [session] changed: its stored row follows, if it has one. [urgent] for what must not wait (a rename). */
    fun update(serverId: String, session: Session, urgent: Boolean = false)

    /** The session is gone: its row and its place in every stored list go before anything else. */
    fun delete(serverId: String, sessionId: String)

    companion object {
        val None = object : SessionWrites {
            override fun update(serverId: String, session: Session, urgent: Boolean) = Unit
            override fun delete(serverId: String, sessionId: String) = Unit
        }
    }
}

/**
 * What memory knows now, asked by whoever stores sessions at the moment it stores them: what is
 * written is then never older than what was written before it, whatever was read when.
 */
internal interface SessionSnapshots {
    /** Whether anything of [serverId] may still be stored: false once the server was removed. */
    fun alive(serverId: String): Boolean

    /** [sessions] each as known now, without those known to be deleted; one memory does not hold stays as given. */
    fun resolve(serverId: String, sessions: List<Session>): List<Session>

    /** Those of [sessionIds] that memory holds as existing sessions, whatever was said of them before. */
    fun existing(serverId: String, sessionIds: Collection<String>): Set<String>

    companion object {
        /** Knows nothing: everything is stored as given. */
        val AsGiven = object : SessionSnapshots {
            override fun alive(serverId: String) = true
            override fun resolve(serverId: String, sessions: List<Session>) = sessions
            override fun existing(serverId: String, sessionIds: Collection<String>) = emptySet<String>()
        }
    }
}

/** How much the projection keeps in memory for one server; what is dropped reads as unknown. */
internal data class ProjectionLimits(
    val sessions: Int = 2_000,
    val requests: Int = 512,
    val directories: Int = 256,
    val tombstones: Int = 512,
    val owners: Int = 2_048,
    val sequences: Int = 1_024,
    /** Starts and ends remembered until the running sessions are read again. */
    val runningMarks: Int = 1_024,
    /** Sessions with changes told before they were ever read. */
    val overlays: Int = 256,
)

/**
 * Taken before a request is sent, given back with its answer: everything an event or a local
 * write changed after it is newer than the answer and survives it. A ticket commits nothing once
 * its server was removed or its connection (address or secret, counted by [generation]) changed.
 */
internal class ReadTicket internal constructor(
    val serverId: String,
    internal val owner: Any,
    internal val stamp: Long,
    internal val generation: Int,
)

/**
 * Folders someone is about to list the commands of, see [SessionProjection.claimShells]. [stamp]
 * is when it was taken: a folder listed since is no longer waited for. [at] is the wall clock,
 * for a claim nobody gave back.
 */
internal class ShellClaim internal constructor(
    val serverId: String,
    internal val owner: Any,
    internal val directories: Set<String>,
    internal val stamp: Long,
    internal val at: Long,
)

/** What a single-flight read is about; equal keys of one server share one request. */
internal sealed interface ReadKey {
    data object Active : ReadKey
    data class Session(val id: String) : ReadKey
    data class Permissions(val sessionId: String) : ReadKey
    data class Forms(val sessionId: String) : ReadKey
    data class Shells(val directory: String) : ReadKey
}

/**
 * The shared state of every saved server ([ServerSessionState]), in memory. Events of the stream
 * and answers of the server are folded into it under one lock, in the order they arrive:
 *
 * - every change gets a stamp from a per-server counter, and every read a [ReadTicket] with the
 *   stamp of when it was sent. Committing an answer keeps what changed after its ticket (a
 *   session that started, a request answered, a rename, a deletion) and returns the answer as
 *   reconciled, which is what callers show;
 * - an answer that arrives after a newer answer of the same kind is dropped;
 * - values are fresh only when read while the event stream was connected and since it last
 *   connected; everything else stays, marked stale, until read again.
 *
 * It never reads or writes anything itself: persistence goes through [writes].
 */
internal class SessionProjection(
    private val writes: SessionWrites = SessionWrites.None,
    private val clock: () -> Long = ::nowMillis,
    private val limits: ProjectionLimits = ProjectionLimits(),
    /** Whether a server is saved: nothing is kept, committed or stored for one that is not. */
    private val isSaved: (serverId: String) -> Boolean = { true },
) : SessionSnapshots {
    private val lock = SynchronizedObject()
    private val servers = HashMap<String, ServerProjection>()

    /** Told (outside the lock) when the stream of a server connected or an event left something only a read can settle. */
    var onReconcileNeeded: (serverId: String) -> Unit = {}

    /** Told (outside the lock) of a hole in the event sequence of session [aggregateId]. */
    var onGap: (serverId: String, aggregateId: String) -> Unit = { _, _ -> }

    /**
     * The state of [serverId]. A server that is not saved (removed, with an answer or a screen
     * still on its way) gets a throwaway that keeps and publishes nothing, so no trace of it is
     * built up again.
     */
    private fun server(serverId: String): ServerProjection {
        servers[serverId]?.let { return it }
        val created = ServerProjection(serverId, writes, clock, limits)
        if (isSaved(serverId)) servers[serverId] = created else created.close()
        return created
    }

    private inline fun <T> on(serverId: String, block: ServerProjection.() -> T): T = synchronized(lock) {
        val server = server(serverId)
        val result = server.block()
        server.publish()
        result
    }

    /** Runs [block] on what is kept of [serverId]; a server nothing is kept of stays that way. */
    private inline fun onKnown(serverId: String, block: ServerProjection.() -> Unit) = synchronized(lock) {
        val server = servers[serverId] ?: return@synchronized
        server.block()
        server.publish()
    }

    private fun ServerProjection.takes(ticket: ReadTicket): Boolean = this === ticket.owner && !closed && generation == ticket.generation

    /** Runs [block] when [ticket] still belongs to the server's state; otherwise returns [stale]. */
    private inline fun <T> commit(ticket: ReadTicket, stale: T, block: ServerProjection.() -> T): T = synchronized(lock) {
        val server = servers[ticket.serverId]?.takeIf { it.takes(ticket) } ?: return@synchronized stale
        val result = server.block()
        server.publish()
        result
    }

    /**
     * Whether an answer read with [ticket] was committed, or would be: false once the server was
     * removed or its connection changed. Such an answer is about a server that is no longer the
     * one saved, and is not to be shown either.
     */
    fun accepts(ticket: ReadTicket): Boolean = synchronized(lock) { servers[ticket.serverId]?.takes(ticket) == true }

    /**
     * The address or secret of [serverId] changed: answers asked through the connection before
     * [generation] are void, and what was known stays only as provisional.
     */
    fun connectionChanged(serverId: String, generation: Int) = on(serverId) { connection(generation) }

    /** Forgets every server not in [savedIds]; a ticket taken before commits nothing. */
    fun retainServers(savedIds: Set<String>) {
        synchronized(lock) {
            val gone = servers.keys.filter { it !in savedIds }
            gone.forEach { servers.remove(it)?.close() }
        }
    }

    override fun alive(serverId: String): Boolean = isSaved(serverId)

    override fun resolve(serverId: String, sessions: List<Session>): List<Session> =
        synchronized(lock) { servers[serverId]?.let { server -> sessions.mapNotNull(server::current) } ?: sessions }

    override fun existing(serverId: String, sessionIds: Collection<String>): Set<String> =
        synchronized(lock) { servers[serverId]?.let { server -> sessionIds.filterTo(HashSet()) { server.session(it) != null } }.orEmpty() }

    fun flow(serverId: String): StateFlow<ServerSessionState> = synchronized(lock) { server(serverId).flow }

    /** How many collectors watch [serverId]; 0 for a server nothing was asked about. */
    fun watchers(serverId: String): Int = synchronized(lock) { servers[serverId]?.flow?.subscriptionCount?.value ?: 0 }

    /**
     * A ticket for a request about to be sent through connection [generation] of the server (see
     * `ServerCall`). A newer generation than the one known voids the tickets of the older.
     */
    fun begin(serverId: String, generation: Int = 0): ReadTicket = synchronized(lock) {
        val server = server(serverId)
        if (generation > server.generation) {
            server.connection(generation)
            server.publish()
        }
        ReadTicket(serverId, server, server.next(), generation)
    }

    /** Moves whenever an event or a write changed what [key] reads: a request sent before it is not joined. */
    fun version(serverId: String, key: ReadKey): Long = synchronized(lock) { servers[serverId]?.version(key) ?: 0L }

    fun session(serverId: String, sessionId: String): Session? = synchronized(lock) { servers[serverId]?.session(sessionId) }

    /** Drops everything of a removed server; tickets taken before commit nothing. */
    fun forgetServer(serverId: String) {
        synchronized(lock) { servers.remove(serverId)?.close() }
    }

    /**
     * The event stream of [serverId] connected, or stopped. A stream that stops for a server
     * nothing is kept of (it was removed) leaves it that way.
     */
    fun onStream(serverId: String, connected: Boolean) {
        if (connected) {
            on(serverId) { stream(true) }
            onReconcileNeeded(serverId)
        } else {
            onKnown(serverId) { stream(false) }
        }
    }

    /** The app came back: what it knew may have changed unseen, whether or not the stream stayed up. */
    fun markStale(serverId: String) = onKnown(serverId) { markAllStale() }

    /** Whether the event stream of [serverId] is connected, to wait for it. */
    fun liveness(serverId: String): StateFlow<Boolean> = synchronized(lock) { server(serverId).liveness }

    fun onEvent(serverId: String, event: ServerEvent) {
        if (event == ServerEvent.Connected) return
        if (on(serverId) { reduce(event) }) onReconcileNeeded(serverId)
    }

    /** Whether the event stream of [serverId] is connected: only then do events keep its state current. */
    fun isLive(serverId: String): Boolean = synchronized(lock) { servers[serverId]?.liveness?.value == true }

    /**
     * The `durable` position of a raw event, of every type, also those this client skips. The
     * sequence of one aggregate (a session) counts up, so a jump hints that events were missed.
     * It is only a hint: whether every durable event reaches the stream is the server's business
     * and differs between versions, and the server replays nothing. So nothing is dropped,
     * reordered or marked for it; [onGap] may read the session again, and the holes are counted.
     */
    fun onSequence(serverId: String, aggregateId: String, seq: Long) {
        if (on(serverId) { sequence(aggregateId, seq) }) onGap(serverId, aggregateId)
    }

    fun gaps(serverId: String): Int = synchronized(lock) { servers[serverId]?.gaps ?: 0 }

    /** Rows read from the device: only what memory does not know yet, never over it. */
    fun restored(serverId: String, sessions: List<Session>): List<Session> = on(serverId) { restore(sessions) }

    /** A list the caller stores as a whole itself: its sessions are not also queued to be stored one by one. */
    fun sessionsRead(ticket: ReadTicket, sessions: List<Session>): List<Session> =
        commit(ticket, sessions) { sessions.mapNotNull { readSession(ticket.stamp, it, persist = false) } }

    /** Null when the session was deleted after the request was sent. */
    fun sessionRead(ticket: ReadTicket, session: Session): Session? = commit(ticket, session) { readSession(ticket.stamp, session) }

    /**
     * The server answered that it has no such session. That is what this one answer says, not a
     * deletion: the session leaves memory, so nothing shows it as known, and an answer asked
     * before this one does not bring it back, but it is neither told as deleted nor taken out of
     * the device's lists. Only a deletion the server confirmed ([removed], its event) does that.
     */
    fun sessionGone(ticket: ReadTicket, sessionId: String) = commit(ticket, Unit) { missing(sessionId, ticket.stamp) }

    fun renamed(serverId: String, sessionId: String, title: String) = on(serverId) { rename(sessionId, title, at = 0, urgent = true) }
    fun archived(serverId: String, sessionId: String, archived: Boolean) = on(serverId) { archive(sessionId, if (archived) clock() else null, at = 0) }
    fun removed(serverId: String, sessionId: String) = on(serverId) { remove(sessionId) }
    fun viewed(serverId: String, sessionId: String, idleAt: Long) = on(serverId) { view(sessionId, idleAt) }

    /** The server accepted [agent] or [model] for the session. */
    fun selected(serverId: String, sessionId: String, agent: String? = null, model: ModelRef? = null) =
        on(serverId) { select(sessionId, agent, model) }

    fun activeRead(ticket: ReadTicket, ids: Set<String>): Set<String> = commit(ticket, ids) { readActive(ticket.stamp, ids) }

    fun permissionsRead(ticket: ReadTicket, sessionId: String, requests: List<PermissionRequest>): List<PermissionRequest> =
        commit(ticket, requests) { readPermissions(ticket.stamp, sessionId, requests) }

    fun formsRead(ticket: ReadTicket, sessionId: String, forms: List<Form>): List<Form> =
        commit(ticket, forms) { readForms(ticket.stamp, sessionId, forms) }

    fun shellsRead(ticket: ReadTicket, directory: String, commands: List<RunningCommand>): List<RunningCommand> =
        commit(ticket, commands) { readShells(ticket.stamp, directory, commands) }

    /**
     * Someone is about to list the commands of [directories] one after another. While the claim
     * is held, [claimedShells] names those of them not listed yet, so nobody lists them twice.
     */
    fun claimShells(serverId: String, directories: Collection<String>): ShellClaim = synchronized(lock) { server(serverId).claim(directories) }

    /**
     * Gives [claim] back. True when a folder it held was not listed and still shows commands
     * nobody confirmed: whoever was to read it did not, and someone else has to.
     */
    fun release(claim: ShellClaim): Boolean = synchronized(lock) {
        servers[claim.serverId]?.takeIf { it === claim.owner }?.release(claim) ?: false
    }

    /** Folders whose commands a claim holder is still about to list. */
    fun claimedShells(serverId: String): Set<String> = synchronized(lock) { servers[serverId]?.claimed().orEmpty() }

    fun permissionAnswered(serverId: String, sessionId: String, requestId: String) = on(serverId) { answerPermission(sessionId, requestId) }
    fun formSettled(serverId: String, sessionId: String, formId: String) = on(serverId) { settleForm(sessionId, formId) }
    fun shellStopped(serverId: String, shellId: String) = on(serverId) { endShell(shellId) }
    fun noteShellOwners(serverId: String, owners: Map<String, String>) {
        if (owners.isNotEmpty()) on(serverId) { own(owners) }
    }
}

/**
 * A list of items with ids, as last read, with what events and writes did to it since. Before
 * the first read an item an event told is kept so the answer on its way cannot lose it; with
 * [surfaceUnread] it also shows meanwhile, as a provisional list of what is known so far.
 */
private class ListSlot<T>(private val surfaceUnread: Boolean = true, private val idOf: (T) -> String) {
    var value: List<T>? = null
    var stale = false

    /** Stamp of the ticket of the last committed read. */
    var readAt = -1L

    /** Stamp of the last event or write. */
    var changed = 0L

    /** Epoch milliseconds of when the value was last known to be current: its last read, or when it turned stale. */
    var at = 0L

    /** Marks older than this were dropped to bound memory: an answer asked before it cannot be reconciled. */
    private var floor = 0L
    private val added = LinkedHashMap<String, Pair<Long, T>>()
    private val removed = LinkedHashMap<String, Long>()

    val tracked: Tracked<List<T>> get() = value?.let { Tracked.Known(it, stale) } ?: Tracked.Unknown

    /** Nothing shown and nothing waiting for an answer: dropping it loses nothing. */
    val idle: Boolean get() = value.isNullOrEmpty() && added.isEmpty()

    fun add(item: T, stamp: Long, now: Long) {
        val id = idOf(item)
        changed = stamp
        removed.remove(id)
        added.remove(id)
        added[id] = stamp to item
        val current = value
        if (current == null) {
            // One known item is not the whole list: an unread list is provisional, or stays unknown.
            if (surfaceUnread) {
                value = listOf(item)
                stale = true
                at = now
            }
        } else {
            value = current.filterNot { idOf(it) == id } + item
        }
        bound()
    }

    fun remove(id: String, stamp: Long) {
        changed = stamp
        added.remove(id)
        removed.remove(id)
        removed[id] = stamp
        value = value?.let { list -> if (list.any { idOf(it) == id }) list.filterNot { idOf(it) == id } else list }
        bound()
    }

    /** Something changed that the event does not describe. */
    fun touch(stamp: Long, now: Long) {
        changed = stamp
        outdate(now)
    }

    /** The value may have changed unseen from [now] on. True when that is news. */
    fun outdate(now: Long): Boolean {
        if (value == null || stale) return false
        stale = true
        at = now
        return true
    }

    fun read(raw: List<T>, sent: Long, fresh: Boolean, now: Long): List<T> {
        // An answer sent before the one already committed says nothing newer.
        if (sent < readAt) return value ?: raw
        val ids = raw.mapTo(HashSet()) { idOf(it) }
        val result = raw.filter { item -> removed[idOf(item)].let { it == null || it <= sent } } +
            added.entries.filter { (id, entry) -> entry.first > sent && id !in ids }.map { it.value.second }
        added.values.removeAll { it.first <= sent }
        removed.values.removeAll { it <= sent }
        value = result
        // What happened between the request and the marks still kept is not known: read again.
        stale = !fresh || sent < floor
        readAt = sent
        at = now
        return result
    }

    private fun bound() {
        while (removed.size > MAX_MARKS) floor = maxOf(floor, removed.remove(removed.keys.first()) ?: 0L)
        while (added.size > MAX_MARKS) floor = maxOf(floor, added.remove(added.keys.first())?.first ?: 0L)
    }

    private companion object {
        const val MAX_MARKS = 64
    }
}

/** What of a session an event or a write can change by itself, each with the stamp of its last change. */
private enum class Field { Title, Archive, Location, Usage, Selection, Outcome, Revert, Viewed }

/** A change told of a session that was never read: applied to the answer that was asked before it. */
private class Pending(val stamp: Long, val field: Field, val apply: (Session) -> Session)

/** A session as last confirmed, with the stamps of what events and writes changed since. */
private class Entry(var session: Session) {
    var readAt = -1L
    var touched = 0L
    val stamps = LongArray(Field.entries.size)

    /** The last change a read sent earlier must not undo; a view only ever moves forward and joins any answer. */
    val changed: Long get() = Field.entries.maxOf { if (it == Field.Viewed) 0L else stamps[it.ordinal] }
}

private class ServerProjection(
    private val serverId: String,
    private val writes: SessionWrites,
    private val clock: () -> Long,
    private val limits: ProjectionLimits,
) {
    val flow = MutableStateFlow(ServerSessionState(serverId))

    /** Counts every change; a ticket holds its value when the request was sent. */
    var tick = 0L
        private set

    /** Whether the event stream is connected. */
    val liveness = MutableStateFlow(false)

    /** Stamp of when everything known last became provisional: only an answer asked after it confirms a value. */
    private var invalidatedAt = 0L
    var closed = false
        private set

    /** The connection (address and secret) of the server the tickets in use were taken for. */
    var generation = 0
        private set

    private val entries = HashMap<String, Entry>()

    /** Sessions the server last answered it does not have, with the stamp of that request. */
    private val absent = LinkedHashMap<String, Long>()

    /** Changes told of sessions never read, until the answer on its way or a later one arrives. */
    private val overlays = LinkedHashMap<String, MutableList<Pending>>()
    private val tombstones = LinkedHashMap<String, Long>()

    /** Parents of sessions known only from their creation event. */
    private val parents = LinkedHashMap<String, String?>()

    private var running: Set<String>? = null
    private var runningStale = false

    /** Epoch milliseconds of when the running sessions were last known to be current. */
    private var runningAt = 0L
    private var runningReadAt = -1L
    private var runningChanged = 0L
    private val runningMarks = LinkedHashMap<String, Pair<Long, Boolean>>()

    /** Marks older than this were dropped: an answer asked before it is committed as provisional. */
    private var runningFloor = 0L

    private val permissions = HashMap<String, ListSlot<PermissionRequest>>()
    private val forms = HashMap<String, ListSlot<Form>>()
    private val shells = HashMap<String, ListSlot<RunningCommand>>()
    private val endedShells = LinkedHashMap<String, Long>()
    private var shellsChanged = 0L

    /** Folders someone took on listing, until given back or too old to be believed. */
    private val claims = ArrayList<ShellClaim>()
    private val owners = LinkedHashMap<String, String>()
    private val sequences = LinkedHashMap<String, Long>()
    var gaps = 0
        private set

    private var sessionsDirty = false
    private var requestsDirty = false
    private var workDirty = false

    /** A new stamp: every change and every ticket has its own, so two of them are always ordered. */
    fun next(): Long = ++tick

    /**
     * An answer confirms what it read when it was asked after everything last became provisional
     * (the stream connected or stopped, the app came back). With the stream down it still does:
     * the server just said so, and nothing shown is newer.
     */
    private fun fresh(sent: Long): Boolean = sent >= invalidatedAt

    /** The key of a folder: the same folder is one list however its path is written. */
    private fun folder(directory: String): String = ServerPaths.normalize(directory)

    fun close() {
        closed = true
    }

    fun session(sessionId: String): Session? = entries[sessionId]?.session

    /** [given] as known now: null when deleted, [given] itself when memory does not hold it. */
    fun current(given: Session): Session? = if (given.id in tombstones) null else entries[given.id]?.session ?: given

    /** A new connection: what was asked through an older one is void, what is known is provisional. */
    fun connection(next: Int) {
        if (next <= generation) return
        // The first connection known voids nothing: nothing was asked through another.
        val changed = generation != 0
        generation = next
        if (changed) markAllStale()
    }

    fun version(key: ReadKey): Long = maxOf(
        invalidatedAt,
        when (key) {
            ReadKey.Active -> runningChanged
            is ReadKey.Session -> entries[key.id]?.changed ?: overlays[key.id]?.maxOfOrNull { it.stamp } ?: tombstones[key.id] ?: 0L
            is ReadKey.Permissions -> permissions[key.sessionId]?.changed ?: 0L
            is ReadKey.Forms -> forms[key.sessionId]?.changed ?: 0L
            is ReadKey.Shells -> maxOf(shells[folder(key.directory)]?.changed ?: 0L, shellsChanged)
        },
    )

    fun publish() {
        if (closed || !(sessionsDirty || requestsDirty || workDirty)) return
        bound()
        var state = flow.value
        if (sessionsDirty) {
            state = state.copy(sessions = entries.mapValues { it.value.session }, deleted = tombstones.keys.toSet())
        }
        if (requestsDirty) {
            state = state.copy(permissions = permissions.mapValues { it.value.tracked }, forms = forms.mapValues { it.value.tracked })
        }
        // Who owns what follows the parents, which sessions carry.
        if (workDirty || sessionsDirty) {
            val derived = deriveWork()
            state = state.copy(
                running = running?.let { Tracked.Known(it, runningStale) } ?: Tracked.Unknown,
                shells = shells.mapValues { it.value.tracked },
                work = derived.first,
                unassigned = derived.second,
                runningAt = runningAt,
                shellsAt = shells.mapValues { it.value.at },
            )
        }
        sessionsDirty = false
        requestsDirty = false
        workDirty = false
        flow.value = state
    }

    fun stream(connected: Boolean) {
        // Sequences restart their comparison: what was missed while away is read, not counted.
        if (connected) sequences.clear()
        if (liveness.value == connected && !connected) return
        liveness.value = connected
        markAllStale()
    }

    fun markAllStale() {
        invalidatedAt = next()
        val now = clock()
        if (running != null && !runningStale) {
            runningStale = true
            runningAt = now
            workDirty = true
        }
        for (slot in permissions.values) if (slot.outdate(now)) requestsDirty = true
        for (slot in forms.values) if (slot.outdate(now)) requestsDirty = true
        for (slot in shells.values) if (slot.outdate(now)) workDirty = true
    }

    fun sequence(aggregateId: String, seq: Long): Boolean {
        val previous = sequences[aggregateId]
        if (previous == null || seq > previous) sequences[aggregateId] = seq
        if (sequences.size > limits.sequences) sequences.remove(sequences.keys.first())
        if (previous == null || seq <= previous + 1) return false
        gaps++
        return true
    }

    /** True when the event leaves something only a read can settle. */
    fun reduce(event: ServerEvent): Boolean {
        var unsettled = false
        when (event) {
            is ServerEvent.SessionChanged -> reduceSession(event)
            is ServerEvent.Viewed -> view(event.sessionId, event.idleAt)
            is ServerEvent.ExecutionStarted -> mark(event.sessionId, true)
            is ServerEvent.ExecutionEnded -> {
                mark(event.sessionId, false)
                patch(event.sessionId, Field.Outcome) { it.copy(outcome = event.outcome, updatedAt = maxOf(it.updatedAt, event.at)) }
                // A request that was waiting when the execution ended is most likely gone with it,
                // but no event says so: it stays, as provisional, and is read again.
                for (slot in listOfNotNull(permissions[event.sessionId], forms[event.sessionId])) {
                    if (slot.value.isNullOrEmpty()) continue
                    slot.touch(next(), clock())
                    requestsDirty = true
                    unsettled = true
                }
            }
            is ServerEvent.StepStarted -> {
                // A step only runs inside an execution, also when its start was missed.
                if (running?.contains(event.sessionId) != true) mark(event.sessionId, true)
                // The same for every step of a turn: stored only when it changes.
                patch(event.sessionId, Field.Selection, persist = true) { it.copy(agent = event.agent.ifEmpty { it.agent }, model = event.model) }
            }
            is ServerEvent.TranscriptChanged -> if (event.agent != null || event.model != null) select(event.sessionId, event.agent, event.model)
            is ServerEvent.UsageUpdated -> patch(event.sessionId, Field.Usage) { it.copy(cost = event.cost, tokens = event.tokens) }
            is ServerEvent.RevertChanged -> patch(event.sessionId, Field.Revert) { it.copy(revertMessageId = event.messageId) }
            is ServerEvent.PermissionChanged -> {
                val slot = permissions.getOrPut(event.sessionId) { ListSlot { it.id } }
                val asked = event.asked
                val replied = event.repliedId
                when {
                    asked != null -> slot.add(asked, next(), clock())
                    replied != null -> slot.remove(replied, next())
                    else -> slot.touch(next(), clock())
                }
                requestsDirty = true
            }
            is ServerEvent.FormsChanged -> {
                val slot = forms.getOrPut(event.sessionId) { ListSlot { it.id } }
                val created = event.created
                val removed = event.removedId
                when {
                    created != null -> slot.add(created, next(), clock())
                    removed != null -> slot.remove(removed, next())
                    else -> slot.touch(next(), clock())
                }
                requestsDirty = true
            }
            is ServerEvent.ShellsChanged -> reduceShells(event)
            else -> Unit
        }
        return unsettled
    }

    fun select(sessionId: String, agent: String?, model: ModelRef?) =
        patch(sessionId, Field.Selection, persist = true) { it.copy(agent = agent ?: it.agent, model = model ?: it.model) }

    private fun reduceSession(event: ServerEvent.SessionChanged) {
        val id = event.sessionId
        if (event.deleted) return remove(id)
        val change = event.change
        val relocation = event.relocation
        when {
            change is ServerEvent.SessionChange.Created -> if (id !in entries) {
                parents[id] = change.parentId
                if (parents.size > limits.sessions * 2) parents.remove(parents.keys.first())
                workDirty = true
            }
            change is ServerEvent.SessionChange.Renamed -> rename(id, change.title, event.at, urgent = true)
            change == ServerEvent.SessionChange.Archived -> archive(id, event.at.takeIf { it > 0 } ?: clock(), event.at)
            change == ServerEvent.SessionChange.Unarchived -> archive(id, null, event.at)
            relocation != null -> patch(id, Field.Location, persist = true) {
                it.copy(directory = relocation.directory, projectId = relocation.projectId, updatedAt = maxOf(it.updatedAt, event.at))
            }
            else -> Unit
        }
    }

    private fun reduceShells(event: ServerEvent.ShellsChanged) {
        val stamp = next()
        val now = clock()
        shellsChanged = stamp
        val ended = event.endedId
        val started = event.started
        if (ended != null) endShell(ended, stamp)
        val directory = event.directory?.let(::folder)
        // Never listed, or being listed right now: the command is kept for the answer, which was asked before it started.
        if (started != null && directory != null) shells.getOrPut(directory) { ListSlot(surfaceUnread = false) { it.id } }
        for ((listed, slot) in shells) {
            when {
                // The command that ended left every list by its id, wherever it ran: nothing else is in doubt.
                ended != null && started == null -> Unit
                directory == null -> slot.touch(stamp, now)
                !sameTree(listed, directory) -> Unit
                // The list of exactly that directory holds the command; a folder around or inside it may.
                started != null && listed == directory -> slot.add(started, stamp, now)
                else -> slot.touch(stamp, now)
            }
        }
        workDirty = true
    }

    fun endShell(shellId: String, stamp: Long = next()) {
        shellsChanged = stamp
        endedShells.remove(shellId)
        endedShells[shellId] = stamp
        if (endedShells.size > limits.tombstones) endedShells.remove(endedShells.keys.first())
        shells.values.forEach { it.remove(shellId, stamp) }
        workDirty = true
    }

    private fun mark(sessionId: String, isRunning: Boolean) {
        val stamp = next()
        runningChanged = stamp
        runningMarks.remove(sessionId)
        runningMarks[sessionId] = stamp to isRunning
        while (runningMarks.size > limits.runningMarks) runningFloor = maxOf(runningFloor, runningMarks.remove(runningMarks.keys.first())?.first ?: 0L)
        val current = running
        when {
            // One session that started is not the whole set: provisional until it is read.
            current == null && isRunning -> {
                running = setOf(sessionId)
                runningStale = true
                runningAt = clock()
            }
            current == null -> return
            isRunning -> running = current + sessionId
            else -> running = current - sessionId
        }
        workDirty = true
    }

    fun readActive(sent: Long, ids: Set<String>): Set<String> {
        if (sent < runningReadAt) return running ?: ids
        var result = ids
        for ((id, mark) in runningMarks) {
            if (mark.first <= sent) continue
            result = if (mark.second) result + id else result - id
        }
        runningMarks.values.removeAll { it.first <= sent }
        // A session known to be gone cannot run, whatever an answer on its way said.
        result = result - tombstones.filterValues { it > sent }.keys
        running = result
        // Starts and ends between the request and the marks still kept are not known: read again.
        runningStale = !fresh(sent) || sent < runningFloor
        runningReadAt = sent
        runningAt = clock()
        workDirty = true
        return result
    }

    fun readPermissions(sent: Long, sessionId: String, requests: List<PermissionRequest>): List<PermissionRequest> {
        requestsDirty = true
        return permissions.getOrPut(sessionId) { ListSlot { it.id } }.read(requests, sent, fresh(sent), clock())
    }

    fun readForms(sent: Long, sessionId: String, list: List<Form>): List<Form> {
        requestsDirty = true
        return forms.getOrPut(sessionId) { ListSlot { it.id } }.read(list, sent, fresh(sent), clock())
    }

    fun readShells(sent: Long, directory: String, commands: List<RunningCommand>): List<RunningCommand> {
        workDirty = true
        val running = commands.filter { command -> endedShells[command.id].let { it == null || it <= sent } }
        return shells.getOrPut(folder(directory)) { ListSlot(surfaceUnread = false) { it.id } }.read(running, sent, fresh(sent), clock())
    }

    fun claim(directories: Collection<String>): ShellClaim {
        val claim = ShellClaim(serverId, this, directories.mapTo(HashSet(), ::folder), next(), clock())
        claims += claim
        while (claims.size > MAX_CLAIMS) claims.removeAt(0)
        return claim
    }

    /**
     * Folders still waiting for their claim holder: claimed and not listed since. A claim nobody
     * gave back for [CLAIM_MAX_AGE_MS] is dropped, so a holder that went away cannot keep a
     * folder from ever being read.
     */
    fun claimed(): Set<String> {
        if (claims.isEmpty()) return emptySet()
        val now = clock()
        claims.removeAll { now - it.at !in 0L..CLAIM_MAX_AGE_MS }
        return claims.flatMapTo(HashSet()) { claim -> claim.directories.filter { (shells[it]?.readAt ?: -1L) < claim.stamp } }
    }

    fun release(claim: ShellClaim): Boolean {
        if (!claims.remove(claim)) return false
        val others = claimed()
        return claim.directories.any { directory ->
            val slot = shells[directory] ?: return@any false
            slot.readAt < claim.stamp && slot.stale && !slot.value.isNullOrEmpty() && directory !in others
        }
    }

    fun answerPermission(sessionId: String, requestId: String) {
        permissions.getOrPut(sessionId) { ListSlot { it.id } }.remove(requestId, next())
        requestsDirty = true
    }

    fun settleForm(sessionId: String, formId: String) {
        forms.getOrPut(sessionId) { ListSlot { it.id } }.remove(formId, next())
        requestsDirty = true
    }

    fun own(known: Map<String, String>) {
        var changed = false
        for ((shell, session) in known) {
            if (owners[shell] != session) {
                owners[shell] = session
                changed = true
            }
        }
        while (owners.size > limits.owners) owners.remove(owners.keys.first())
        if (changed) workDirty = true
    }

    fun restore(sessions: List<Session>): List<Session> = sessions.mapNotNull { stored ->
        if (stored.id in tombstones) return@mapNotNull null
        val entry = entries[stored.id]
        if (entry != null) return@mapNotNull entry.session
        // Stored before anything this process was told: what an event said since is newer.
        adopt(stored, sent = -1L).session
    }

    /** A session memory did not hold, with the changes told of it after [sent]. */
    private fun adopt(read: Session, sent: Long): Entry {
        val entry = Entry(read)
        entry.readAt = sent
        entry.touched = tick
        overlays.remove(read.id)?.forEach { pending ->
            if (pending.stamp <= sent) return@forEach
            entry.session = pending.apply(entry.session)
            entry.stamps[pending.field.ordinal] = pending.stamp
        }
        entries[read.id] = entry
        parents.remove(read.id)
        sessionsDirty = true
        return entry
    }

    /** The server has no session [sessionId], as of the request sent at [sent]. */
    fun missing(sessionId: String, sent: Long) {
        // An answer sent before the one already kept, or before an event about the session, is older.
        val entry = entries[sessionId]
        if (entry != null && (sent < entry.readAt || entry.changed > sent)) return
        absent.remove(sessionId)
        absent[sessionId] = sent
        if (absent.size > limits.tombstones) absent.remove(absent.keys.first())
        overlays.remove(sessionId)
        if (entries.remove(sessionId) != null) sessionsDirty = true
    }

    fun readSession(sent: Long, read: Session, persist: Boolean = true): Session? {
        val absentAt = absent[read.id]
        if (absentAt != null) {
            // Asked before the request the server answered "not found" to.
            if (absentAt > sent) return null
            absent.remove(read.id)
        }
        val deletedAt = tombstones[read.id]
        if (deletedAt != null) {
            if (deletedAt > sent) return null
            // The server still has it after the deletion was noted: the answer is the newer word.
            tombstones.remove(read.id)
        }
        val entry = entries[read.id]
        if (entry == null) {
            val adopted = adopt(read, sent).session
            if (persist) writes.update(serverId, adopted)
            return adopted
        }
        entry.touched = tick
        // An answer sent before the one already kept is older.
        if (sent < entry.readAt) return entry.session
        val known = entry.session
        var merged = read
        // What an event or a write changed after the request was sent stays.
        for (field in Field.entries) {
            if (entry.stamps[field.ordinal] > sent) merged = merged.keep(field, known)
        }
        // A session the server lists without its agent or model keeps the ones a step confirmed.
        if (merged.agent == null || merged.model == null) merged = merged.copy(agent = merged.agent ?: known.agent, model = merged.model ?: known.model)
        merged = merged.copy(
            // The server only moves it forward, and it may have been reported after the request was sent.
            viewedAt = maxOfOrNull(merged.viewedAt, known.viewedAt),
            updatedAt = if (entry.changed > sent) maxOf(merged.updatedAt, known.updatedAt) else merged.updatedAt,
        )
        entry.readAt = sent
        if (merged != known) {
            entry.session = merged
            sessionsDirty = true
            if (persist && merged.persisted() != known.persisted()) writes.update(serverId, merged)
        }
        return merged
    }

    /** Usage changes with every step and is never a reason to write: it is stored with the next real change. */
    private fun Session.persisted(): Session = copy(cost = 0.0, tokens = EMPTY_TOKENS)

    private fun Session.keep(field: Field, from: Session): Session = when (field) {
        Field.Title -> copy(title = from.title)
        Field.Archive -> copy(archivedAt = from.archivedAt)
        Field.Location -> copy(directory = from.directory, projectId = from.projectId)
        Field.Usage -> copy(cost = from.cost, tokens = from.tokens)
        Field.Selection -> copy(agent = from.agent ?: agent, model = from.model ?: model)
        Field.Outcome -> copy(outcome = from.outcome)
        Field.Revert -> copy(revertMessageId = from.revertMessageId)
        Field.Viewed -> copy(viewedAt = maxOfOrNull(viewedAt, from.viewedAt))
    }

    /**
     * Changes [field] of a session. One that was never read has no row to change: the change is
     * kept for the answer that may be on its way, which was asked before it and does not have it.
     */
    private fun patch(sessionId: String, field: Field, persist: Boolean = false, urgent: Boolean = false, change: (Session) -> Session) {
        val stamp = next()
        val entry = entries[sessionId]
        if (entry == null) {
            if (sessionId in tombstones) return
            val pending = overlays.remove(sessionId) ?: ArrayList()
            pending.removeAll { it.field == field && field != Field.Viewed }
            pending += Pending(stamp, field, change)
            overlays[sessionId] = pending
            while (overlays.size > limits.overlays) overlays.remove(overlays.keys.first())
            return
        }
        val changed = change(entry.session)
        entry.touched = stamp
        entry.stamps[field.ordinal] = stamp
        if (changed == entry.session) return
        entry.session = changed
        sessionsDirty = true
        if (persist) writes.update(serverId, changed, urgent)
    }

    fun rename(sessionId: String, title: String, at: Long, urgent: Boolean) =
        patch(sessionId, Field.Title, persist = true, urgent = urgent) { it.copy(title = title, updatedAt = maxOf(it.updatedAt, at)) }

    fun archive(sessionId: String, archivedAt: Long?, at: Long) =
        patch(sessionId, Field.Archive, persist = true) { it.copy(archivedAt = archivedAt, updatedAt = maxOf(it.updatedAt, at)) }

    fun view(sessionId: String, idleAt: Long) =
        patch(sessionId, Field.Viewed, persist = true) { it.copy(viewedAt = maxOfOrNull(it.viewedAt, idleAt)) }

    fun remove(sessionId: String) {
        val stamp = next()
        tombstones.remove(sessionId)
        tombstones[sessionId] = stamp
        if (tombstones.size > limits.tombstones) tombstones.remove(tombstones.keys.first())
        entries.remove(sessionId)
        absent.remove(sessionId)
        overlays.remove(sessionId)
        parents.remove(sessionId)
        val asked = permissions.remove(sessionId)
        val questions = forms.remove(sessionId)
        if (asked != null || questions != null) requestsDirty = true
        if (running?.contains(sessionId) == true) {
            running = running.orEmpty() - sessionId
            runningChanged = stamp
        }
        runningMarks.remove(sessionId)
        sessionsDirty = true
        workDirty = true
        writes.delete(serverId, sessionId)
    }

    /**
     * Keeps memory bounded: what is dropped reads as unknown and is simply read again. What runs
     * or waits goes last, but goes: an unread, stale value is no reason to keep growing.
     */
    private fun bound() {
        if (entries.size > limits.sessions) {
            val active = running.orEmpty()
            val keep = limits.sessions - limits.sessions / 10
            entries.entries
                .sortedWith(
                    compareBy<Map.Entry<String, Entry>>(
                        { (id, _) -> id in active || permissions[id]?.idle == false || forms[id]?.idle == false },
                        { it.value.touched },
                    ),
                )
                .take(entries.size - keep)
                .forEach { entries.remove(it.key) }
            sessionsDirty = true
        }
        if (trim(permissions, limits.requests)) requestsDirty = true
        if (trim(forms, limits.requests)) requestsDirty = true
        if (trim(shells, limits.directories)) workDirty = true
    }

    /** Drops the slots over [limit]: idle ones first, then stale ones, each oldest first. */
    private fun <T> trim(slots: MutableMap<String, ListSlot<T>>, limit: Int): Boolean {
        if (slots.size <= limit) return false
        slots.entries
            .sortedWith(compareBy<Map.Entry<String, ListSlot<T>>>({ !it.value.idle }, { !it.value.stale }, { maxOf(it.value.changed, it.value.readAt) }))
            .take(slots.size - limit)
            .forEach { slots.remove(it.key) }
        return true
    }

    private fun knowsParent(sessionId: String): Boolean = sessionId in entries || sessionId in parents

    /** The parent of [sessionId], null for a root; only meaningful when [knowsParent]. */
    private fun parentOf(sessionId: String): String? = entries[sessionId]?.session?.parentId ?: parents[sessionId]

    /**
     * What runs under each session, as a screen showing that session counts it: the running
     * sessions right under it, and the commands it or anything below it started, each with the
     * child of that session it runs under. A child that only owns commands counts as waiting.
     * A command whose owner is not proven, or whose chain of parents is not known up to a
     * session, is not attributed to it.
     */
    private fun deriveWork(): Pair<Map<String, RunningWork>, Map<String, List<RunningCommand>>> {
        val agents = LinkedHashMap<String, MutableList<RunningAgent>>()
        for (id in running.orEmpty()) {
            val parent = parentOf(id) ?: continue
            val session = entries[id]?.session ?: placeholder(id, parent) ?: continue
            agents.getOrPut(parent) { mutableListOf() } += RunningAgent(session, null)
        }
        val owned = LinkedHashMap<String, MutableList<RunningCommand>>()
        val unassigned = LinkedHashMap<String, MutableList<RunningCommand>>()
        // For each session, its children that own commands, directly or through their own subagents.
        val owning = LinkedHashMap<String, LinkedHashSet<String>>()
        val seen = HashSet<String>()
        for ((directory, slot) in shells) {
            for (command in slot.value.orEmpty()) {
                val owner = command.sessionId ?: owners[command.id]
                if (owner == null) {
                    unassigned.getOrPut(directory) { mutableListOf() } += command.copy(sessionId = null)
                    continue
                }
                // The same command may be listed in a folder and in one around it.
                if (!seen.add(command.id)) continue
                var above: String = owner
                var below: String? = null
                var depth = 0
                while (depth++ < MAX_DEPTH) {
                    owned.getOrPut(above) { mutableListOf() } += command.copy(sessionId = owner, subagentId = below)
                    below?.let { owning.getOrPut(above) { LinkedHashSet() } += it }
                    if (!knowsParent(above)) break
                    below = above
                    above = parentOf(above) ?: break
                }
            }
        }
        for ((session, children) in owning) {
            for (id in children) {
                if (agents[session]?.any { it.session.id == id } == true) continue
                val child = entries[id]?.session ?: placeholder(id, session) ?: continue
                agents.getOrPut(session) { mutableListOf() } += RunningAgent(child, null, waiting = true)
            }
        }
        val work = (agents.keys + owned.keys).associateWith { id -> RunningWork(agents[id].orEmpty(), owned[id].orEmpty()) }
        return work to unassigned
    }

    /**
     * A child known only by id, for counting: only its id and parent matter. The rest is taken
     * from the nearest session above it that is known; null when none is.
     */
    private fun placeholder(id: String, parent: String): Session? {
        var above: String = parent
        repeat(MAX_DEPTH) {
            entries[above]?.let { return it.session.copy(id = id, parentId = parent, title = "", agent = null, model = null) }
            above = parentOf(above) ?: return null
        }
        return null
    }

    private fun maxOfOrNull(a: Long?, b: Long?): Long? = if (a == null) b else if (b == null) a else maxOf(a, b)

    /** The same folder, or one inside the other; both normalized. */
    private fun sameTree(a: String, b: String): Boolean = a == b || inside(a, b) || inside(b, a)

    private fun inside(path: String, folder: String): Boolean {
        if (path.length <= folder.length || !path.startsWith(folder)) return false
        return folder.endsWith('/') || folder.endsWith('\\') || path[folder.length] == '/' || path[folder.length] == '\\'
    }

    private companion object {
        const val MAX_CLAIMS = 16

        /** Longer than any scan of the folders of a list; one poll of the list. */
        const val CLAIM_MAX_AGE_MS = 15_000L
        const val MAX_DEPTH = 32
        val EMPTY_TOKENS = TokenUsage()
    }
}
