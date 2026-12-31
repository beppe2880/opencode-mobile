package io.github.beppe2880.opencodemobile.core.domain

/** Non-interactive commands only; PTY terminals are managed by the terminal screen. */
data class RunningCommand(
    val id: String,
    val command: String,
    val directory: String,
    /** Server clock, epoch milliseconds. */
    val startedAt: Long,
    /** The session that started it, which may be a subagent at any depth below a root. */
    val sessionId: String? = null,
    /** The root's subagent it runs under when a subagent (or one of its own) started it. */
    val subagentId: String? = null,
)

/**
 * [startedAt] is on the server clock; null when unknown (counts only). [waiting] is set when the
 * subagent ended its turn but background commands it (or its own subagents) started still run.
 */
data class RunningAgent(val session: Session, val startedAt: Long?, val waiting: Boolean = false)

data class RunningWork(
    val agents: List<RunningAgent> = emptyList(),
    val commands: List<RunningCommand> = emptyList(),
) {
    val isEmpty: Boolean get() = agents.isEmpty() && commands.isEmpty()
}

data class RunningSnapshot(
    val sessions: Map<String, RunningWork> = emptyMap(),
    /** Commands without a proven session owner are never attributed just by directory. */
    val unassigned: List<RunningCommand> = emptyList(),
    /** Roots whose work could not be read completely; a missing project must not hide work in other projects. */
    val errors: Map<String, Throwable> = emptyMap(),
    /** Directories asked for in this read whose commands could not be listed, with the failure. */
    val failedDirectories: Map<String, Throwable> = emptyMap(),
)

/**
 * Reads what runs under some root sessions: running child sessions (subagents) and background
 * commands. Owned by one screen and refreshed only while that screen is visible; no jobs.
 *
 * A command counts under the root its owner descends from, at any depth; the root's subagent it
 * runs under counts as running too, [RunningAgent.waiting] when it already ended its turn.
 *
 * Costs per refresh: one active-sessions request (none when the caller passes what it just read),
 * one shell list per distinct directory asked for, and one session request for each running
 * session that is not a root and for each session on the parent chain of a command's owner. A session's parent never changes, so without [details] parents are
 * remembered and each of those session requests happens once while the session keeps running or
 * owning commands. Only with [details] (the chat sheet) are the subagents' sessions and
 * transcripts read, to show their task, when each started, which agent it runs and on which model.
 */
class RunningWorkLoader(
    private val sessions: SessionRepository,
    private val chat: ChatRepository,
) {
    private val parents = mutableMapOf<String, String?>()

    /** The commands last listed in each directory, for the reads that do not ask for it again. */
    private val listed = mutableMapOf<String, List<RunningCommand>>()

    /** Directories whose last list failed: their roots stay in [RunningSnapshot.errors] until one succeeds. */
    private val unread = mutableMapOf<String, Throwable>()

    /**
     * [shellOwners] maps shell IDs to the session whose transcript started them (older servers do
     * not put the session on the shell); callers pass what they already have in memory.
     * One session that cannot be read is skipped, with the commands it owns, instead of failing
     * the refresh; it is retried next time.
     *
     * [active] is the set of running sessions when the caller has just read it. [directories]
     * narrows the shell lists to the directories something happened in: every other directory keeps
     * the commands (or the failure) of its last list, so the snapshot is still about all [roots].
     * Null lists every directory.
     */
    suspend fun load(
        roots: List<Session>,
        details: Boolean = false,
        shellOwners: Map<String, String> = emptyMap(),
        active: Set<String>? = null,
        directories: Set<String>? = null,
    ): Result<RunningSnapshot> {
        val active = active ?: sessions.active().getOrElse { return Result.failure(it) }
        val rootIds = roots.mapTo(HashSet()) { it.id }
        val errors = mutableMapOf<String, Throwable>()
        // Sessions read in this refresh, and those whose parent is still needed next time.
        val read = mutableMapOf<String, Session>()
        val seen = HashSet<String>(active)
        val children = mutableListOf<RunningAgent>()
        for (id in active) {
            if (id in rootIds) continue
            if (!details && id in parents) {
                val parent = parents[id]
                if (parent in rootIds) children += RunningAgent(placeholder(id, parent!!, roots), null)
                continue
            }
            // Ended or deleted after the active snapshot, or unreadable: skipped, retried next time.
            val session = sessions.get(id).getOrNull() ?: continue
            read[id] = session
            parents[id] = session.parentId
            val parent = session.parentId ?: continue
            if (parent !in rootIds) continue
            children += if (details) detailed(session, parent, errors) else RunningAgent(session, null)
        }
        val commands = mutableListOf<RunningCommand>()
        val failed = mutableMapOf<String, Throwable>()
        val shown = roots.map { it.directory }.filter { it.isNotEmpty() }.distinct()
        listed.keys.retainAll(shown)
        unread.keys.retainAll(shown)
        for (directory in shown) {
            if (directories == null || directory in directories) {
                chat.runningShells(directory).fold(
                    onSuccess = {
                        listed[directory] = it
                        unread -= directory
                    },
                    onFailure = {
                        failed[directory] = it
                        unread[directory] = it
                    },
                )
            }
            val error = unread[directory]
            if (error != null) {
                roots.filter { it.directory == directory }.forEach { errors[it.id] = error }
            } else {
                commands += listed[directory].orEmpty()
            }
        }
        val owned = mutableMapOf<String, MutableList<RunningCommand>>()
        val unassigned = mutableListOf<RunningCommand>()
        // Subagents of a root that own commands, directly or through their own subagents.
        val owning = linkedMapOf<String, String>()
        for (command in commands) {
            val owner = command.sessionId ?: shellOwners[command.id]
            if (owner == null) {
                unassigned += command.copy(sessionId = null)
                continue
            }
            val (root, subagent) = rootOf(owner, rootIds, read, seen) ?: continue
            owned.getOrPut(root) { mutableListOf() } += command.copy(sessionId = owner, subagentId = subagent)
            if (subagent != null) owning.getOrPut(subagent) { root }
        }
        val running = children.mapTo(HashSet()) { it.session.id }
        for ((id, root) in owning) {
            if (id in running) continue
            children += if (details) {
                val session = read[id] ?: sessions.get(id).getOrNull() ?: continue
                detailed(session, root, errors).copy(waiting = true)
            } else {
                RunningAgent(read[id] ?: placeholder(id, root, roots), null, waiting = true)
            }
        }
        parents.keys.retainAll(seen)
        return Result.success(
            RunningSnapshot(
                sessions = roots.associate { root ->
                    root.id to RunningWork(children.filter { it.session.parentId == root.id }, owned[root.id].orEmpty())
                },
                unassigned = unassigned,
                errors = errors,
                failedDirectories = failed,
            ),
        )
    }

    /**
     * The root [owner] descends from (or is) and the root's child on the way, null for the root
     * itself; null when [owner] is under no root or a session on the way cannot be read.
     */
    private suspend fun rootOf(
        owner: String,
        rootIds: Set<String>,
        read: MutableMap<String, Session>,
        seen: MutableSet<String>,
    ): Pair<String, String?>? {
        var id = owner
        var below: String? = null
        repeat(MAX_DEPTH) {
            if (id in rootIds) return id to below
            seen += id
            val parent = if (id in parents) {
                parents[id]
            } else {
                val session = sessions.get(id).getOrNull() ?: return null
                read[id] = session
                parents[id] = session.parentId
                session.parentId
            }
            below = id
            id = parent ?: return null
        }
        return null
    }

    /** The subagent's start, and its agent and model when the session does not say, from its transcript; a transcript that fails is reported on [parent]. */
    private suspend fun detailed(session: Session, parent: String, errors: MutableMap<String, Throwable>): RunningAgent {
        val messages = chat.messages(session.id).getOrElse {
            errors[parent] = it
            emptyList()
        }
        val start = messages.lastOrNull { it is Message.User || it is Message.Synthetic }?.createdAt
        val last = messages.lastOrNull { it is Message.Assistant } as? Message.Assistant
        return RunningAgent(session.copy(agent = session.agent ?: last?.agent, model = session.model ?: last?.model), start)
    }

    /** A remembered child for counting: only its ID and parent matter. */
    private fun placeholder(id: String, parent: String, roots: List<Session>): Session =
        roots.first { it.id == parent }.copy(id = id, parentId = parent, title = "", agent = null, model = null)

    private companion object {
        /** Guards against a parent cycle in a broken server reply. */
        const val MAX_DEPTH = 32
    }
}

/** Shell IDs started by tools in [messages], with the session that owns them. */
fun shellOwners(sessionId: String, messages: List<Message>): Map<String, String> = buildMap {
    for (message in messages) {
        if (message !is Message.Assistant) continue
        for (part in message.parts) {
            if (part is Part.Tool) part.metadata["shellID"]?.let { put(it, sessionId) }
        }
    }
}
