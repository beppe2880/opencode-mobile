package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * How much is known of one value of the shared session state. "Never read" and "read and empty"
 * are different answers: only the second may clear what a screen shows.
 */
sealed interface Tracked<out T> {
    /** Never read, or dropped to bound memory: nothing may be concluded from it. */
    data object Unknown : Tracked<Nothing>

    /**
     * The value as last read or as events left it. [stale] when it may have changed unseen (the
     * event stream was down, the app was in the background, a read failed): it is still shown,
     * as provisional, until the server confirms it.
     */
    data class Known<T>(val value: T, val stale: Boolean = false) : Tracked<T>
}

val <T> Tracked<T>.valueOrNull: T? get() = (this as? Tracked.Known)?.value

/** Known and confirmed while the event stream kept it current. */
val Tracked<*>.isFresh: Boolean get() = this is Tracked.Known && !stale

/**
 * What the app knows about the sessions of one saved server, shared by every screen, the
 * notification monitor and the widget. Kept in memory; never a reason to ask the server.
 *
 * [sessions] holds the sessions seen (rows of lists, open chats, subagents read for their parent),
 * each as last confirmed, with what events said since. [deleted] are sessions known to be gone:
 * an answer that still lists one is older than its deletion.
 *
 * [running] are the executing sessions at any depth. [permissions] and [forms] are the requests
 * waiting for the user, by the session that asked. [shells] are the background commands listed
 * in each directory asked for (keyed by its normalized path). [work] and [unassigned] are derived from those: what runs under
 * each session (its running subagents, and the commands it or anything below it started), and the
 * commands of each directory no session is proven to own.
 */
data class ServerSessionState(
    val serverId: String = "",
    val sessions: Map<String, Session> = emptyMap(),
    val deleted: Set<String> = emptySet(),
    val running: Tracked<Set<String>> = Tracked.Unknown,
    val permissions: Map<String, Tracked<List<PermissionRequest>>> = emptyMap(),
    val forms: Map<String, Tracked<List<Form>>> = emptyMap(),
    val shells: Map<String, Tracked<List<RunningCommand>>> = emptyMap(),
    val work: Map<String, RunningWork> = emptyMap(),
    val unassigned: Map<String, List<RunningCommand>> = emptyMap(),
    /** Epoch milliseconds of when [running] was last known to be current: its last read, or when it turned stale. */
    val runningAt: Long = 0,
    /** The same for the commands of each directory of [shells]. */
    val shellsAt: Map<String, Long> = emptyMap(),
) {
    fun isRunning(sessionId: String): Boolean = running.valueOrNull?.contains(sessionId) == true

    /**
     * What runs under [session]: [Tracked.Unknown] until both the running sessions and the
     * commands of its directory were read (a directory that could not be listed says nothing
     * about its commands), and stale while either is. An empty, fresh value is a confirmed zero.
     */
    fun workOf(session: Session): Tracked<RunningWork> {
        val active = running as? Tracked.Known ?: return Tracked.Unknown
        val stale = if (session.directory.isEmpty()) {
            active.stale
        } else {
            val listed = shells[ServerPaths.normalize(session.directory)] as? Tracked.Known ?: return Tracked.Unknown
            active.stale || listed.stale
        }
        return Tracked.Known(work[session.id] ?: RunningWork(), stale)
    }

    /**
     * Epoch milliseconds of when what runs under [session] was last known to be current: the older
     * of its two sources, the running sessions and the commands of its own directory. What
     * happened in another project says nothing about this one.
     */
    fun workKnownAt(session: Session): Long {
        if (session.directory.isEmpty()) return runningAt
        return minOf(runningAt, shellsAt[ServerPaths.normalize(session.directory)] ?: 0L)
    }

    /** Commands listed in [directory] that no session is proven to own. */
    fun unassignedIn(directory: String): List<RunningCommand> = unassigned[ServerPaths.normalize(directory)].orEmpty()

    /** Whether the requests and forms of [sessionId] are both known and confirmed. */
    fun requestsFresh(sessionId: String): Boolean = permissions[sessionId]?.isFresh == true && forms[sessionId]?.isFresh == true

    /**
     * What [sessionIds] (a root and the subagents known under it) wait for. A pending request of
     * any of them answers at once; "nothing" needs every one of them read. Null while unknown.
     */
    fun attentionOf(sessionIds: Collection<String>): Tracked<SessionAttention>? {
        var complete = true
        var stale = false
        var permission = false
        var form = false
        for (id in sessionIds) {
            val asked = permissions[id] ?: Tracked.Unknown
            val questions = forms[id] ?: Tracked.Unknown
            if (asked !is Tracked.Known || questions !is Tracked.Known) complete = false
            if (asked is Tracked.Known) {
                stale = stale || asked.stale
                permission = permission || asked.value.isNotEmpty()
            }
            if (questions is Tracked.Known) {
                stale = stale || questions.stale
                form = form || questions.value.isNotEmpty()
            }
        }
        val attention = when {
            permission -> SessionAttention.Permission
            form -> SessionAttention.Question
            complete -> SessionAttention.None
            else -> return null
        }
        return Tracked.Known(attention, stale)
    }
}

/** What a session waits for from the user; a permission request comes before a question. */
enum class SessionAttention { None, Permission, Question }

/**
 * The shared, reactive state of the sessions of each saved server. One instance serves the
 * session list, the chats, the notification monitor and the widget, so what one of them learns
 * (a command that ended, a request that was answered, a session renamed) shows in the others at
 * once, in both directions.
 *
 * It is fed by the event stream and by every read and write the repositories make; it opens no
 * connection and reads nothing by itself on a timer. An answer older than an event or a write is
 * never allowed to undo it, and an answer of one server never reaches another.
 */
interface SessionStateRepository {
    /** Hot and conflated: collecting it asks the server nothing. */
    fun observe(serverId: String): StateFlow<ServerSessionState>

    /**
     * Commands a transcript proves [owners] (shell id to session id) started: servers that do not
     * put the session on the shell leave no other proof. Remembered for every reader.
     */
    fun noteShellOwners(serverId: String, owners: Map<String, String>) {}

    /**
     * Says that the caller is about to list the commands of [directories] itself (the session
     * list, scanning the folders of its rows one after another): until it gives the claim back, the
     * shared state leaves those folders to it instead of reading them a second time. A folder is
     * the caller's only until it was listed; one the caller did not get to (its scan stopped or
     * failed) is read by the shared state once the claim is given back, if it still needs it.
     */
    fun claimShellReads(serverId: String, directories: Collection<String>): ReadClaim = ReadClaim.None

    companion object {
        /** Shares nothing: every screen only knows what it read itself. For previews and tests. */
        val Detached: SessionStateRepository = object : SessionStateRepository {
            private val nothing = MutableStateFlow(ServerSessionState())
            override fun observe(serverId: String): StateFlow<ServerSessionState> = nothing
        }
    }
}

/** Reads a caller took on, see [SessionStateRepository.claimShellReads]. Giving it back twice is giving it back once. */
fun interface ReadClaim {
    fun release()

    companion object {
        val None = ReadClaim { }
    }
}

/**
 * [live] as the shared state has it, keeping from this what only a detailed read knows (a
 * subagent's title, agent and start); its model is the one [live] knows, which follows every switch. Entries [live] no longer has are gone; new ones are added.
 */
fun RunningWork.following(live: RunningWork): RunningWork {
    val known = agents.associateBy { it.session.id }
    return RunningWork(
        agents = live.agents.map { agent ->
            val detailed = known[agent.session.id]
            if (detailed == null || agent.startedAt != null) {
                agent
            } else {
                detailed.copy(
                    session = detailed.session.copy(model = agent.session.model ?: detailed.session.model),
                    waiting = agent.waiting,
                )
            }
        },
        commands = live.commands,
    )
}
