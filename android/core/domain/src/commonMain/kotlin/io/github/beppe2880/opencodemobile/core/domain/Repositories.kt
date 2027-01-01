package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Contracts between presentation and data. Implementations live in `:core:data`;
 * features depend only on these interfaces and the domain models.
 *
 * Failures are reported as [OpenCodeError] inside [Result] for one-shot calls.
 */

sealed class OpenCodeError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** Credentials rejected (HTTP 401). */
    class Unauthorized(message: String = "Authentication failed", val httpStatus: Int? = null) : OpenCodeError(message)

    /** Server could not be reached (DNS, refused, timeout, TLS). */
    class Unreachable(message: String, cause: Throwable? = null) : OpenCodeError(message, cause)

    /** Pairing code expired, already used or invalid. */
    class PairingFailed(message: String) : OpenCodeError(message)

    class NotFound(message: String, val httpStatus: Int? = null) : OpenCodeError(message)

    /** The server refused to remove a worktree without forcing it. */
    class WorktreeRemovalBlocked : OpenCodeError("Git refused to remove the worktree without force")

    /** A file above the size the app reads; [size] in bytes when the server told it. */
    class TooLarge(val size: Long? = null) : OpenCodeError("The file is too large")

    /** Any other HTTP or decoding failure. [tag] is the server `_tag` when present. */
    class Server(val status: Int, val tag: String?, message: String) : OpenCodeError(message)

    /**
     * Cloudflare Access stopped the request before it reached the server (a redirect to its login
     * page, or 401/403 from Cloudflare): the service token of the server is missing or rejected.
     */
    class AccessBlocked(message: String = "Blocked by Cloudflare Access") : OpenCodeError(message)
}

/**
 * [Unauthorized]: the server rejected the saved credentials; [AccessBlocked]: Cloudflare Access
 * rejected the service token before the server saw the request. Neither retries until the server
 * is signed in again.
 */
enum class ConnectionState { Disconnected, Connecting, Connected, Reconnecting, Unauthorized, AccessBlocked }

interface ServerRepository {
    /** Saved servers, most recently added first. */
    val servers: StateFlow<List<ServerProfile>>

    /** The server the app is currently using, or null when the user must connect. */
    val activeServer: StateFlow<ServerProfile?>

    /** False until the saved servers have been read from storage; [activeServer] is null until then. */
    val loaded: StateFlow<Boolean> get() = AlwaysLoaded

    /** Checks reachability and credentials without saving anything. */
    suspend fun probe(baseUrl: String, password: String?): Result<ServerInfo>

    /** Redeems a pairing code for a session token and saves + activates the server. */
    suspend fun pair(baseUrl: String, code: String, name: String? = null): Result<ServerProfile>

    /** Validates the password and saves + activates the server. */
    suspend fun addWithPassword(baseUrl: String, password: String, name: String? = null): Result<ServerProfile>

    /**
     * [probe], [pair] and [addWithPassword] with custom [headers] sent on every request (a
     * Cloudflare Access service token). Empty [headers] keep those already saved for a server at
     * that address.
     */
    suspend fun probe(baseUrl: String, password: String?, headers: Map<String, String>): Result<ServerInfo> = probe(baseUrl, password)

    suspend fun pair(baseUrl: String, code: String, name: String?, headers: Map<String, String>): Result<ServerProfile> = pair(baseUrl, code, name)

    suspend fun addWithPassword(baseUrl: String, password: String, name: String?, headers: Map<String, String>): Result<ServerProfile> =
        addWithPassword(baseUrl, password, name)

    /**
     * Replaces the custom headers of a saved server after checking that Cloudflare Access lets them
     * through; empty removes them without a check. The server's own refusal of the saved sign-in does
     * not reject them.
     */
    suspend fun setHeaders(serverId: String, headers: Map<String, String>): Result<Unit> =
        Result.failure(OpenCodeError.NotFound("Custom headers are not supported"))

    suspend fun activate(serverId: String)
    suspend fun rename(serverId: String, name: String)
    suspend fun remove(serverId: String)

    /** Parses a scanned QR code, pasted pairing link or typed host; null when it is not a server address. */
    fun parseConnectTarget(raw: String): ConnectTarget? = null

    /**
     * Validates the server the companion runs on this device at loopback [port] with [password],
     * then saves it under [ThisDevice.SERVER_ID] (created as [name] the first time), activating it
     * when [activate]. The password is kept only in memory: it changes with every start.
     */
    suspend fun connectThisDevice(port: Int, password: String, name: String? = null, activate: Boolean = true): Result<ServerProfile> =
        Result.failure(OpenCodeError.Unreachable("No server on this device"))

    /** Drops the in-memory password of the server on this device, which stopped. It stays saved. */
    suspend fun forgetThisDevice() {}
}

private val AlwaysLoaded: StateFlow<Boolean> = MutableStateFlow(true)
private val NoLinks: StateFlow<Map<String, ServerLink>> = MutableStateFlow(emptyMap())

/**
 * A saved server with a live connection: how its stream is doing and the OpenCode version it
 * reported when it last connected (null until known). Servers may run different versions.
 */
data class ServerLink(val connection: ConnectionState, val version: String? = null)

/** How many saved servers may stay connected at once, the active one included. */
val CONNECTED_SERVER_CHOICES = listOf(1, 2, 3, 4, 5)
const val DEFAULT_CONNECTED_SERVERS = 3

/**
 * Which saved servers stay connected while the app is in the foreground: the active one and the
 * most recently used others, [limit] in all.
 */
interface ConnectedServersRepository {
    /** One of [CONNECTED_SERVER_CHOICES]; 1 keeps only the active server connected. */
    val limit: StateFlow<Int>

    /** Saved server ids, the most recently active first. */
    val recent: StateFlow<List<String>>

    /** Kept in memory only: previews, the demo and tests. */
    class InMemory(limit: Int = DEFAULT_CONNECTED_SERVERS) : ConnectedServersRepository {
        override val limit: StateFlow<Int> = MutableStateFlow(limit)
        override val recent: StateFlow<List<String>> = MutableStateFlow(emptyList())
    }
}

/**
 * Live `/api/event` streams, one per connected saved server ([links]); [events] and [connection]
 * are those of the active server, shared by all screens.
 */
interface EventRepository {
    val connection: StateFlow<ConnectionState>

    /** Observe the connection for the server a screen is displaying during an active-server switch. */
    fun connectionFor(serverId: String): Flow<ConnectionState> = connection

    /** The saved servers connected now, the active one included, by id. */
    val links: StateFlow<Map<String, ServerLink>> get() = NoLinks

    /**
     * Typed events of the active server; reconnects automatically while collected. Emits
     * [ServerEvent.Connected] after each (re)connect, and when the active server changes to one
     * whose stream was already connected.
     */
    val events: Flow<ServerEvent>

    /**
     * While enabled, [events] stays connected with no screen visible: a foreground service is
     * watching running sessions to notify the user. Normally the stream pauses in the background.
     */
    fun keepAliveInBackground(enabled: Boolean) {}

    /**
     * Connects again to a server whose stream stopped at a refusal ([ConnectionState.Unauthorized] or
     * [ConnectionState.AccessBlocked]), for when what refused it changed but its address and credentials did not.
     */
    fun reconnect(serverId: String) {}
}

/**
 * A project's checkouts; [branches] maps a directory to its branch once known. [vcs] is the
 * project's version control ("git"), null outside a repository, where there are no worktrees.
 */
data class ProjectWorktrees(
    val root: String?,
    val directories: List<String>,
    val branches: Map<String, String> = emptyMap(),
    val vcs: String? = null,
)

interface WorktreeRepository {
    /** The last [list] of the active server, shown at once while it is read again. */
    fun cached(projectId: String): ProjectWorktrees?
    suspend fun list(projectId: String): Result<ProjectWorktrees>

    /** Also forgets the branches read before, so the next [list] reads them again. */
    suspend fun refresh(projectId: String): Result<Unit>
    suspend fun create(projectId: String, name: String): Result<String>
    suspend fun remove(serverId: String, projectId: String, directory: String, force: Boolean = false): Result<Unit>

    /** A checkout switched branch (from the event stream). */
    fun branchChanged(directory: String, branch: String?)
}

interface SessionRepository {
    /**
     * Root sessions (no parent), newest first. [search] filters by title on the server.
     * [archived] true lists only archived sessions, false only active ones, null lets the server decide.
     */
    suspend fun list(search: String? = null, directory: String? = null, limit: Int = 100, archived: Boolean? = null): Result<List<Session>>

    /**
     * Like [list], but follows the server's cursor until [notBefore] (epoch millis) is passed or
     * [limit] sessions are read, so a date range is filled on a large history too. Servers that do
     * not paginate return a single page, like [list].
     */
    suspend fun listUntil(
        search: String? = null,
        directory: String? = null,
        limit: Int = 100,
        archived: Boolean? = null,
        notBefore: Long,
    ): Result<List<Session>> = list(search, directory, limit, archived)

    /** IDs of sessions currently executing. */
    suspend fun active(): Result<Set<String>>

    suspend fun get(sessionId: String): Result<Session>
    suspend fun create(directory: String, agent: String? = null, model: ModelRef? = null): Result<Session>

    /** Moves an existing session without interrupting an active turn. */
    suspend fun move(serverId: String, sessionId: String, directory: String): Result<Unit> =
        Result.failure(OpenCodeError.NotFound("Moving sessions is not available"))

    suspend fun rename(sessionId: String, title: String): Result<Unit>
    suspend fun delete(sessionId: String): Result<Unit>

    /** Archives the session (hidden from the default list) or restores it. */
    suspend fun setArchived(sessionId: String, archived: Boolean): Result<Unit> =
        Result.failure(OpenCodeError.NotFound("Archiving is not available"))

    /**
     * Whether the server supports archiving. Servers before OpenCode 2.1.0 accept the update but
     * ignore `archived`, so the app offers neither the action nor the archived filter there.
     */
    suspend fun archiveSupported(): Boolean = true

    /**
     * The active server's temp folder (`paths.tmp` of `/api/info`), which marks temporary project
     * folders ([ProjectFolders]); null when the server does not report it or cannot be reached.
     * Read once per server and process: [archiveSupported] reads it too.
     */
    suspend fun temporaryDirectory(): String? = null

    /**
     * Reports [idleAt] (the session's `idle` watermark) as seen. The server moves `viewed` forward
     * only, and accepts an idle it already knows; an older value is ignored.
     */
    suspend fun markViewed(sessionId: String, idleAt: Long): Result<Unit> =
        Result.failure(OpenCodeError.NotFound("Viewing is not available"))

    /**
     * Copies the session into a new root session ("… (fork #n)"): the history before
     * [beforeMessageId], or all of it when null. The original is left untouched.
     */
    suspend fun fork(sessionId: String, beforeMessageId: String? = null): Result<Session>

    /** Complete projected transcript, not just the locally loaded page; no inline images. */
    suspend fun export(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit = {}): Result<List<Message>>

    /** Native OpenCode export document (`info` and `messages`), including original metadata. */
    suspend fun exportJson(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit = {}): Result<String>

    suspend fun projects(): Result<List<Project>>

    /** Usage between [from] and [to] (epoch millis), with days counted in [timeZone] (IANA id). */
    suspend fun usage(from: Long, to: Long, timeZone: String): Result<UsageStats> =
        Result.failure(OpenCodeError.NotFound("Usage statistics are not available"))

    /**
     * The sessions of saved server [serverId] last loaded by [list] without a search for
     * [directory], kept on the device so they show before the server answers; null when never loaded.
     */
    suspend fun cachedList(serverId: String, directory: String? = null): List<Session>? = null

    /**
     * Keeps [sessions] as the list [cachedList] returns for [directory] on saved server [serverId]:
     * the list as [list] loaded it, with the changes live events made to it since.
     */
    suspend fun cacheList(serverId: String, directory: String?, sessions: List<Session>) {}

    /** The [projects] last loaded from saved server [serverId]; null when never loaded. */
    suspend fun cachedProjects(serverId: String): List<Project>? = null

    /** The session as last seen in [list] or [get] in this process, to show before loading. */
    fun cached(sessionId: String): Session? = null

    /** Session IDs in the order the session list last showed them; swiping in a chat follows it. */
    fun browseOrder(): List<String> = emptyList()

    fun setBrowseOrder(sessionIds: List<String>) {}
}

/** Unsent composer text per session, kept on the device so it survives switching chats. */
interface DraftRepository {
    /** Emits after each [save] that changed a draft; the session list reads [drafts] again. */
    val changes: Flow<Unit> get() = emptyFlow()

    fun load(sessionId: String): String

    /** Blank [text] removes the draft. */
    fun save(sessionId: String, text: String)

    /** The drafts of the active server, by session ID. */
    fun drafts(): Map<String, String> = emptyMap()
}

/**
 * Sessions pinned to the top of the session list. The server has no such flag: pins are kept on
 * the device, separately for each saved server, and every call is about the active one.
 */
interface PinnedSessionRepository {
    /** Emits after each [setPinned] that changed something; screens showing pins read [pinned] again. */
    val changes: Flow<Unit>

    /** IDs of the sessions pinned on the active server. */
    fun pinned(): Set<String>

    /** Unpinning is also how the pin of a deleted session is forgotten. */
    fun setPinned(sessionId: String, pinned: Boolean)
}

/** Pins kept in memory only, for the offline demo and tests. */
class InMemoryPinnedSessions(initial: Set<String> = emptySet()) : PinnedSessionRepository {
    private val ids = MutableStateFlow(initial)
    private val changed = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val changes: Flow<Unit> = changed

    override fun pinned(): Set<String> = ids.value

    override fun setPinned(sessionId: String, pinned: Boolean) {
        val next = if (pinned) ids.value + sessionId else ids.value - sessionId
        if (next == ids.value) return
        ids.value = next
        changed.tryEmit(Unit)
    }
}

/**
 * Sessions marked unread by hand. The server only moves its `viewed` watermark forward, so an
 * unread mark is kept on the device, separately for each saved server, and every call is about the
 * active one. Opening the session or marking it read clears its mark.
 */
interface UnreadSessionRepository {
    /** Emits after each [setUnread] that changed something; screens showing unread marks read [unread] again. */
    val changes: Flow<Unit>

    /** IDs of the sessions marked unread on the active server. */
    fun unread(): Set<String>

    /** Marks a session unread (true) or clears its mark (false). */
    fun setUnread(sessionId: String, unread: Boolean)
}

/** Unread marks kept in memory only, for the offline demo and tests. */
class InMemoryUnreadSessions(initial: Set<String> = emptySet()) : UnreadSessionRepository {
    private val ids = MutableStateFlow(initial)
    private val changed = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val changes: Flow<Unit> = changed

    override fun unread(): Set<String> = ids.value

    override fun setUnread(sessionId: String, unread: Boolean) {
        val next = if (unread) ids.value + sessionId else ids.value - sessionId
        if (next == ids.value) return
        ids.value = next
        changed.tryEmit(Unit)
    }
}

/**
 * Models this device sent prompts with and the models starred on the active server, kept on
 * the device: the OpenCode server has no API for either.
 */
interface RecentModelRepository {
    /** Most recently used first, at most [RECENT_MODELS]. */
    fun recent(): List<ModelRef>

    /** A prompt was sent with [model]: it moves to the front. */
    fun used(model: ModelRef)

    /** Models starred on the active server, in the order they were starred; variants are not kept. */
    fun favorites(): List<ModelRef> = emptyList()

    /** Stars or unstars [model] on the active server, whatever its variant. */
    fun setFavorite(model: ModelRef, favorite: Boolean) {}
}

/** `@` choices picked in the composer, kept on the device per server and project folder. */
interface RecentMentionRepository {
    /** Keys of the choices picked last in [directory] on [serverId], newest first, at most [RECENT_MENTIONS]. */
    fun recent(serverId: String, directory: String): List<String>

    /** [key] was picked in [directory] on [serverId]: it moves to the front. */
    fun used(serverId: String, directory: String, key: String)

    /** Keeps choices for the app run only; for previews, tests and demo data. */
    class InMemory : RecentMentionRepository {
        private val picked = mutableMapOf<Pair<String, String>, List<String>>()

        override fun recent(serverId: String, directory: String): List<String> = picked[serverId to directory].orEmpty()

        override fun used(serverId: String, directory: String, key: String) {
            picked[serverId to directory] = (listOf(key) + recent(serverId, directory)).distinct().take(RECENT_MENTIONS)
        }
    }
}

const val RECENT_MENTIONS = 8

interface FolderPreferences {
    /** Project directories hidden on this device for [serverId]. */
    fun hiddenDirectories(serverId: String): Set<String>
    fun setDirectoryHidden(serverId: String, directory: String, hidden: Boolean)

    /** Folders last picked in the folder browser for [serverId], most recent first, at most [RECENT_FOLDERS]. */
    fun recentFolders(serverId: String): List<String>

    /** [path] moves to the front; duplicates removed; list capped at [RECENT_FOLDERS]. */
    fun folderPicked(serverId: String, path: String)
}

/** Folders kept; [AppSettings.recentFolders] says how many are shown. */
const val RECENT_FOLDERS = 20

enum class PromptDelivery { Steer, Queue }

/**
 * A page of history read by [ChatRepository.historyPage]: [messages] oldest first, and the cursor to
 * the page before them; [next] is null once the history starts with this page.
 */
data class HistoryPage(val messages: List<Message>, val next: String?)

/** A prompt the user sent, as the prompt index lists it: the start of its [text] and when it was sent. */
data class PromptSummary(val id: String, val text: String, val createdAt: Long, val attachments: Int = 0)

/**
 * A page of the prompts of a session read by [ChatRepository.promptPage]: [prompts] oldest first,
 * and the cursor to the page before them; [next] is null once the session starts with this page.
 */
data class PromptPage(val prompts: List<PromptSummary>, val next: String?)

/** A page of a shell command's combined output; [cursor] is the byte offset after [text]. */
data class ShellOutput(val text: String, val cursor: Long)

/** A prompt waiting in the session inbox: [Queue]d ones run after the current work ends. */
data class QueuedPrompt(val id: String, val text: String, val delivery: PromptDelivery, val createdAt: Long)

/**
 * Range of file changes: a session's newest turn, every turn from its first prompt, or all
 * uncommitted changes of its folder ([Folder], read through [VcsRepository.workingChanges]).
 */
enum class ChangesScope { LastTurn, Session, Folder }

interface McpRepository {
    suspend fun list(directory: String): Result<List<McpServer>>

    /** Changes the runtime connection in this project, not the persistent configuration. */
    suspend fun setConnected(directory: String, name: String, connected: Boolean): Result<Unit>
}

interface ChatRepository {
    /** One-shot text without editing history. [serverId] pins requests that outlive screen/server navigation. */
    suspend fun generate(sessionId: String, prompt: String, serverId: String? = null): Result<String> =
        Result.failure(OpenCodeError.NotFound("Side questions are not available"))

    /**
     * Transcript, oldest first. System instructions are omitted; [Message.Idle] and
     * [Message.Synthetic] are kept as turn boundaries and are not rendered.
     * Syncs the newest part of the local copy: only messages newer than what is already stored
     * are downloaded, and a session never opened starts from its newest page.
     *
     * [updatedAt] is the session's `time.updated` when the caller already read it and [running]
     * whether a step is running: an unchanged, idle session whose newest stored entry is the
     * turn's [Message.Idle] then returns the stored transcript without reading the server.
     */
    suspend fun messages(sessionId: String, updatedAt: Long? = null, running: Boolean? = null): Result<List<Message>>

    /** The locally stored transcript, shown before [messages] completes; empty when none. */
    suspend fun cachedMessages(sessionId: String): List<Message> = emptyList()

    /** A short, revision-matched tail for first paint only. Never a paging or sync anchor. */
    suspend fun cachedPreview(serverId: String, sessionId: String, updatedAt: Long, limit: Int): List<Message> = emptyList()

    /**
     * The page of history right before the stored transcript, oldest first, or null when the
     * history is complete. Pages beyond the on-device cache cap are returned but not stored.
     * Call repeatedly to fill in older messages.
     */
    suspend fun olderMessages(sessionId: String): Result<List<Message>?> = Result.success(null)

    /**
     * One page of the history for "search in chat", read from the server with the caller's own
     * [cursor] (null: the newest page): nothing is stored, and the transcript's [olderMessages]
     * continues where it was. [HistoryPage.next] reads the page before it.
     */
    suspend fun historyPage(sessionId: String, cursor: String?): Result<HistoryPage> = Result.success(HistoryPage(emptyList(), null))

    /**
     * One page of the prompts the user sent in the session, newest page first ([cursor] null), read
     * from the server without the replies between them: the prompt index lists the whole chat
     * without loading it. Nothing is stored; [PromptPage.next] reads the page before it.
     */
    suspend fun promptPage(sessionId: String, cursor: String?): Result<PromptPage> =
        Result.failure(OpenCodeError.NotFound("The prompt list is not available"))

    /**
     * The images attached to one prompt as `data:` URIs, fetched from the server, one entry per
     * attachment in prompt order. An attachment without an inline payload (for example a file
     * referenced by path) keeps its place as a null.
     */
    suspend fun messageImages(sessionId: String, messageId: String): Result<List<String?>> = Result.success(emptyList())

    /**
     * The content of the files tool call [callId] of [messageId] returned, as `data:` URIs, one
     * entry per [Part.Tool.files] in order. Inline content is fetched again with its message;
     * images referenced by server path (absolute, `file://` or relative to [directory]) are read
     * through the file API. An entry is null when its content is not available (another type, a
     * web URL, too large or unreadable).
     */
    suspend fun toolFileData(sessionId: String, directory: String, messageId: String, callId: String): Result<List<String?>> =
        Result.success(emptyList())

    /** Stores the last [lastMessages] of sessions not cached yet so they open instantly. Never fails. */
    suspend fun prefetch(sessionIds: List<String>, lastMessages: Int = 2) {}

    /**
     * Brings the stored transcript of a session last changed at [updatedAt] up to date without
     * showing it, so the chat opens with its newest messages and has none to wait for. Reads
     * nothing when it already is, only messages otherwise: the session is not marked as viewed.
     */
    suspend fun readAhead(sessionId: String, updatedAt: Long): Result<Unit> = Result.success(Unit)

    suspend fun prompt(
        sessionId: String,
        text: String,
        delivery: PromptDelivery = PromptDelivery.Steer,
        attachments: List<PromptAttachment> = emptyList(),
    ): Result<Unit>

    /** [prompt] with agents and skills named by `@` sent as server references; sessions are not sent. */
    suspend fun prompt(
        sessionId: String,
        text: String,
        delivery: PromptDelivery,
        attachments: List<PromptAttachment>,
        references: List<PromptReference>,
    ): Result<Unit> = prompt(sessionId, text, delivery, attachments)

    /** Runs the server slash command [name] with [arguments] (the text after the name). */
    suspend fun command(
        sessionId: String,
        name: String,
        arguments: String,
        delivery: PromptDelivery = PromptDelivery.Steer,
        attachments: List<PromptAttachment> = emptyList(),
    ): Result<Unit> = Result.success(Unit)

    /** [command] with agents and skills named by `@` in [arguments] sent as server references. */
    suspend fun command(
        sessionId: String,
        name: String,
        arguments: String,
        delivery: PromptDelivery,
        attachments: List<PromptAttachment>,
        references: List<PromptReference>,
    ): Result<Unit> = command(sessionId, name, arguments, delivery, attachments)

    /**
     * Runs [command] in the session's shell, like `!` in the TUI; the output joins the
     * transcript. Long commands keep running on the server after this returns.
     */
    suspend fun shell(sessionId: String, command: String): Result<Unit> = Result.success(Unit)

    /**
     * Output a shell command (for example a running `bash` tool) has written since byte
     * [cursor]; the returned cursor is where the next read starts.
     */
    suspend fun shellOutput(directory: String, shellId: String, cursor: Long): Result<ShellOutput> =
        Result.success(ShellOutput("", cursor))

    suspend fun runningShells(directory: String): Result<List<RunningCommand>> = Result.success(emptyList())

    /**
     * Milliseconds the active server's clock is ahead of this device (negative when behind), so
     * server timestamps can be compared with the device clock; 0 while unknown.
     */
    fun serverClockOffsetMs(): Long = 0L

    /** Bounded tail, including output written before this screen opened. */
    suspend fun shellTail(directory: String, shellId: String): Result<String> = shellOutput(directory, shellId, 0).map { it.text.takeLast(8_192) }

    suspend fun stopShell(directory: String, shellId: String): Result<Unit> =
        Result.failure(OpenCodeError.NotFound("Stopping shell commands is not available"))

    /** Prompts sent but not delivered yet, oldest first. */
    suspend fun inbox(sessionId: String): Result<List<QueuedPrompt>> = Result.success(emptyList())

    /** Removes a prompt that has not been delivered; a no-op once it was. */
    suspend fun cancelQueued(sessionId: String, inboxId: String): Result<Unit> = Result.success(Unit)

    /** Delivers a queued prompt at the next step instead of after the current work. */
    suspend fun steerQueued(sessionId: String, inboxId: String): Result<Unit> = Result.success(Unit)

    suspend fun interrupt(sessionId: String): Result<Unit>

    /**
     * Moves running shell commands and subagents to the background, so the agent can go
     * on while they finish (the TUI's ctrl+b). A no-op when nothing is running.
     */
    suspend fun background(sessionId: String): Result<Unit> = Result.success(Unit)

    /** Summarizes the history to free context; runs at the next step boundary if busy. */
    suspend fun compact(sessionId: String): Result<Unit> = Result.success(Unit)

    /** Waits until the session stops executing (after [interrupt]). */
    suspend fun awaitIdle(sessionId: String): Result<Unit> = Result.success(Unit)

    suspend fun switchAgent(sessionId: String, agent: String): Result<Unit>
    suspend fun switchModel(sessionId: String, model: ModelRef): Result<Unit>

    suspend fun permissions(sessionId: String): Result<List<PermissionRequest>>
    suspend fun replyPermission(sessionId: String, requestId: String, decision: PermissionDecision, message: String? = null): Result<Unit>

    /** Pending questions of the session. */
    suspend fun forms(sessionId: String): Result<List<Form>> = Result.success(emptyList())
    suspend fun replyForm(sessionId: String, formId: String, answers: Map<String, FormAnswer>): Result<Unit> = Result.success(Unit)
    suspend fun cancelForm(sessionId: String, formId: String): Result<Unit> = Result.success(Unit)

    /** Hides [messageId] and everything after it and restores the files changed since. */
    suspend fun revert(sessionId: String, messageId: String): Result<Unit> = Result.success(Unit)

    /**
     * The newest prompt older than [beforeMessageId] (any prompt when null), read from the
     * server: it may be older than the loaded history. Null when there is none.
     */
    suspend fun previousPrompt(sessionId: String, beforeMessageId: String?): Result<Message.User?> = Result.success(null)

    /** Brings back what a staged revert hid. */
    suspend fun clearRevert(sessionId: String): Result<Unit> = Result.success(Unit)

    /** Makes a staged revert permanent (done before sending a new prompt). */
    suspend fun commitRevert(sessionId: String): Result<Unit> = Result.success(Unit)

    /**
     * Files the session changed in [scope], with unified diffs; empty before the first prompt.
     * [ChangesScope.Folder] is not the session's: it is read with [VcsRepository.workingChanges]
     * and fails here.
     */
    suspend fun changes(sessionId: String, scope: ChangesScope): Result<List<FileDiff>> = Result.success(emptyList())
}

/** [reachedLimit] is the request cap when the raw response filled it, before path filtering. */
data class FileMatches(val paths: List<String>, val reachedLimit: Int? = null)

interface CatalogRepository {
    /** Drop cached models after provider connection, including other folders on this server. */
    fun invalidateModels(serverId: String) {}

    /** Agents available in [directory]; hidden and subagent-only agents are included and flagged. */
    suspend fun agents(directory: String?): Result<List<Agent>>

    /** Enabled models as the server offers them now (asked at most minutes ago), newest release first. */
    suspend fun models(directory: String?): Result<List<ModelInfo>>

    /**
     * The last [models] of [directory] saved on this device, without asking the server; empty when
     * none. To show while [models] is read: one of them may be gone, so a new chat must not start
     * with it before [models] confirms it.
     */
    suspend fun savedModels(directory: String?): List<ModelInfo> = emptyList()

    /**
     * The model set explicitly in the server configuration (`opencode.json` "model") for
     * [directory]; null when none is set. Not the server's implicit fallback.
     */
    suspend fun configuredModel(directory: String?): Result<ModelRef?> = Result.success(null)

    /** Slash commands available in [directory]. */
    suspend fun commands(directory: String?): Result<List<Command>> = Result.success(emptyList())

    /** Skills available in [directory]; empty on servers that do not list skills. */
    suspend fun skills(directory: String?): Result<List<Skill>> = Result.success(emptyList())

    /** Up to [limit] paths relative to [directory]. The default is for composer mentions. */
    suspend fun findFiles(directory: String, query: String, limit: Int = 20): Result<FileMatches> = Result.success(FileMatches(emptyList()))

    /** Child folders of [path] (absolute) on the server's machine; null lists the server's own folder. */
    suspend fun listFolders(path: String?): Result<FolderListing> = Result.success(FolderListing("/", null, emptyList()))

    /** The folder the server itself runs in (its default location), absolute in its own path style; null when unknown. */
    suspend fun serverDirectory(): Result<String?> = Result.success(null)
}

enum class ThemeMode { System, Light, Dark }

/** When an agent, model or reasoning level picked in a chat reaches the server. */
enum class SelectionApply {
    /** Kept in the composer and applied right before the next prompt, like the OpenCode TUI. */
    NextMessage,

    /** Sent to the session as soon as it is picked. */
    Immediately,
}

/** A configurable slot for one action or a pair of opposite actions in selection mode. */
enum class SessionShortcut {
    Pin,
    Read,
    Mute,
    Archive,
    Rename,
    Delete,
    ;

    companion object {
        val defaults = listOf(Pin, Read)
    }
}

/** Which sessions the session list shows. */
enum class SessionListView {
    /** Sessions waiting for a permission or an answer, then unread ones. */
    NeedsAttention,

    /** Every session, grouped by day. */
    All,
}

/** How the session list shows sessions whose latest turn the user has not viewed. */
enum class UnreadSessions {
    /** No unread dots, no Unread group and no read filter. */
    Off,

    /** A dot next to the time; the sessions stay in their day. */
    Dot,

    /** The dot, and the unread sessions grouped above the days. */
    DotAndGroup,
}

/** The model a new chat starts with when none is picked. */
enum class NewChatModel {
    /** The agent's configured model, else the last one used that is still available. */
    LastUsed,

    /** None: the server decides. */
    ServerDefault,
}

/**
 * The line under the chat title: the folder name, the Git branch and the changed files; only
 * the branch and files; or only the folder's full path, without asking the server anything.
 */
enum class ChatHeaderLine { FolderBranchFiles, BranchFiles, Folder }

/** Icons before the folder, branch and count; or the same as short ("4 files") or full words ("4 files changed"). */
enum class ChatHeaderStyle { Icons, Short, Full }

/**
 * How big images a tool returned (a screenshot the agent read) show under their tool row:
 * [Hidden] keeps only the file chip, which still opens the image.
 */
enum class ToolMediaSize { Hidden, Small, Medium, Large }

/** How the empty message box stands while the keyboard is closed: [OneLine] leaves the most room to read, [TwoRows] keeps the agent and the model in view. */
enum class ComposerReading { OneLine, TwoRows }

/**
 * How big the images attached to a prompt show above its bubble: [Thumbnails] is a row of small
 * squares; [Small], [Medium] and [Large] are as big as the same [ToolMediaSize].
 */
enum class AttachedImageSize { Thumbnails, Small, Medium, Large }

/** What a horizontal swipe in a chat does. */
enum class ChatSwipe {
    /** Left or right opens the next or previous session of the list. */
    SwitchChats,

    /** Left to right opens the session list in a drawer over the chat (narrow windows only). */
    SessionDrawer,

    /** Nothing. */
    Off,
}

/** How a wide window (an unfolded foldable, a tablet) shows the session list and the open chat. */
enum class UnfoldedLayout {
    /** The list beside the chat. */
    SideBySide,

    /** The chat full screen, as on phones; the list opens over it in a panel. */
    ListPanel,
}

/** What a chat open full screen does when the window becomes wide (a foldable unfolded). */
enum class UnfoldChat {
    /** It moves beside the session list. */
    BesideList,

    /** It stays full screen above the list. */
    FullScreen,
}

/** What the chat open beside the list does when the window becomes narrow (a foldable folded). */
enum class FoldChat {
    /** It stays open, full screen. */
    KeepChat,

    /** The session list shows; the chat closes. */
    ShowList,
}

/**
 * How easily the chat's swipe pulls the chat list ([ChatSwipe.SessionDrawer]) open or closed:
 * [High] starts sooner and settles after a shorter drag or slower fling, [Low] needs a longer,
 * clearly horizontal drag. [Medium] is the original behaviour.
 */
enum class SwipeSensitivity { Low, Medium, High }

/** What Browse files shows first when a file with uncommitted changes is opened. */
enum class ChangedFileView { Diff, FullFile }

/** Scopes the chat header line can open. */
val HEADER_OPENS_CHOICES = listOf(ChangesScope.Folder, ChangesScope.Session)

val OUTPUT_LINE_CHOICES = listOf(6, 12, 24, 50)
val LIVE_INTERVAL_CHOICES = listOf(300L, 700L, 1_500L, 3_000L)

/** How long the prompt toolbar's buttons wait before hiding by default, in milliseconds. */
const val PROMPT_HIDE_IDLE_DEFAULT_MS = 800L

/** The wait the setting offers, in milliseconds, in steps of [PROMPT_HIDE_IDLE_STEP_MS]. */
val PROMPT_HIDE_IDLE_RANGE_MS = 300L..5_000L
const val PROMPT_HIDE_IDLE_STEP_MS = 100L

/** [ms] as a wait the setting offers: on a step, within [PROMPT_HIDE_IDLE_RANGE_MS]. */
fun promptHideIdleMs(ms: Long): Long {
    val bounded = ms.coerceIn(PROMPT_HIDE_IDLE_RANGE_MS)
    return (bounded + PROMPT_HIDE_IDLE_STEP_MS / 2) / PROMPT_HIDE_IDLE_STEP_MS * PROMPT_HIDE_IDLE_STEP_MS
}

/** The quick text sizes, for every [TextRole] at once. */
val TEXT_SCALE_CHOICES = listOf(0.85f, 1f, 1.15f, 1.3f)

/** Defaults for everything a user can change, keeping what is not a preference (seen intros, terminal keys, Developer mode). */
fun AppSettings.reset(): AppSettings =
    AppSettings(notificationsIntroShown = notificationsIntroShown, terminalKeys = terminalKeys, developerMode = developerMode)

data class AppSettings(
    val theme: ThemeMode = ThemeMode.System,
    val showReasoning: Boolean = true,
    val expandToolsByDefault: Boolean = false,
    /** Running work stays open while the agent works; the kinds below choose which. */
    val followRunningTools: Boolean = true,
    /** With [followRunningTools]: thinking in progress. */
    val liveThinking: Boolean = true,
    /** With [followRunningTools]: shell commands, with their output as it arrives. */
    val liveShell: Boolean = true,
    /** With [followRunningTools]: file edits and writes, with their diff once applied. */
    val liveEdits: Boolean = true,
    /** With [followRunningTools]: reads and searches, with their result. */
    val liveReads: Boolean = false,
    /** With [followRunningTools]: every other tool (web, subagents, todos, MCP...). */
    val liveOther: Boolean = false,
    /** Lines of tool output shown before "Show more"; one of [OUTPUT_LINE_CHOICES]. */
    val outputPreviewLines: Int = 12,
    /** How often a running command's output is read, in milliseconds; one of [LIVE_INTERVAL_CHOICES]. */
    val liveOutputIntervalMs: Long = 700,
    /** The steps followed live stay open after the answer ends instead of folding back. */
    val keepLiveStepsOpen: Boolean = false,
    /** Size of [TextRole.Chat] text relative to the system one, like the other text sizes. */
    val chatTextScale: Float = 1f,
    val codeTextScale: Float = 1f,
    val terminalTextScale: Float = 1f,
    val interfaceTextScale: Float = 1f,
    /** Font of [TextRole.Code] text. */
    val codeFont: MonoFont = MonoFont.PlexMono,
    val terminalFont: MonoFont = MonoFont.PlexMono,
    /** Id of the [ImportedFont] the terminal uses instead of [terminalFont]; null for none. */
    val terminalFontFile: String? = null,
    /**
     * Id of the OpenCode terminal theme the app takes its colors from (markdown included); null
     * keeps the app's own colors. One of [OpenCodeThemeIds].
     */
    val openCodeTheme: String? = null,
    /** Opening a tool group shows each tool's output or diff, not only its name. */
    val showToolDetails: Boolean = true,
    /** Long commands and paths in tool rows wrap instead of being cut to one line. */
    val showFullCommands: Boolean = false,
    /** How big images read by the agent show under their tool row. */
    val toolMediaSize: ToolMediaSize = ToolMediaSize.Medium,
    /** How big the images attached to a prompt show above its bubble; by default as big as [toolMediaSize]. */
    val attachedImageSize: AttachedImageSize = AttachedImageSize.Medium,
    /** Cost of each turn in the turn footer. */
    val showCost: Boolean = true,
    /** The links of a finished reply listed under it. A chat can differ, see [SourcesVisibilityRepository]. */
    val replySources: Boolean = true,
    /** With [replySources]: a reply whose sources are all on GitHub lists them too. */
    val gitHubOnlySources: Boolean = true,
    /** With [replySources]: how long hiding more, or taking it back, is offered after "Hide all". */
    val sourcesOfferTime: SourcesOfferTime = SourcesOfferTime.Automatic,
    /** Site icons and GitHub titles of links are downloaded. */
    val siteIcons: Boolean = true,
    /** What the line under the chat title shows. */
    val chatHeaderLine: ChatHeaderLine = ChatHeaderLine.FolderBranchFiles,
    /** How the header line is written: icons, short or full words. */
    val chatHeaderStyle: ChatHeaderStyle = ChatHeaderStyle.Icons,
    /** Changes opened by tapping the header line: [ChangesScope.Folder] or [ChangesScope.Session]. */
    val headerOpens: ChangesScope = ChangesScope.Folder,
    /** What a changed file opens on in Browse files; a deleted one only has its diff. */
    val changedFileView: ChangedFileView = ChangedFileView.Diff,
    /** Session rows show what runs in the background (subagents, commands); refreshed while the list is visible. */
    val showRunningWorkInList: Boolean = true,
    /** Cards of the most recently active projects next to the project filter, filtering with one tap. */
    val projectCards: Boolean = true,
    /** Projects show the icon and color the server has for them; off, a plain initial. */
    val projectIcons: Boolean = true,
    /** Stopping a running shell or subagent asks first. */
    val confirmStopCommand: Boolean = true,
    /** How the session list marks and groups unread sessions. */
    val unreadSessions: UnreadSessions = UnreadSessions.DotAndGroup,
    /** Which sessions the session list shows; the last choice made in the list. */
    val sessionListView: SessionListView = SessionListView.NeedsAttention,
    /** The session list offers Needs attention, All and the quick review; off (the default), it lists every session plainly. */
    val sessionAttention: Boolean = false,
    /** Preferred selection toolbar slots in priority order; empty keeps all actions in the menu. */
    val sessionShortcuts: List<SessionShortcut> = SessionShortcut.defaults,
    /** The menu over selected text: what it shows, in order; empty for no menu. */
    val selectionMenu: List<SelectionMenuItem> = SelectionAction.defaults,
    /** Chips above the composer count the running shells and subagents, and open them. */
    val runningChips: Boolean = true,
    /** With [runningChips]: each chip shows an icon and its count instead of words, all of the same size. */
    val compactRunningChips: Boolean = true,
    /** What a horizontal swipe in a chat does. */
    val chatSwipe: ChatSwipe = ChatSwipe.SessionDrawer,
    /** With [ChatSwipe.SessionDrawer]: how easily the swipe opens and closes the chat list. */
    val swipeSensitivity: SwipeSensitivity = SwipeSensitivity.Medium,
    /** While the transcript scrolls, a handle on its edge can be dragged to move through the whole chat. */
    val chatFastScroll: Boolean = true,
    /** While the transcript is scrolled up, a toolbar above the message box steps between prompts and opens their list. */
    val chatPromptToolbar: Boolean = true,
    /** With [chatPromptToolbar]: the toolbar stays at the latest message too, with its arrows; off it shows only while reading earlier messages. */
    val chatPromptArrowsAtBottom: Boolean = false,
    /** With [chatPromptToolbar]: the button of the list of prompts. */
    val chatPromptIndex: Boolean = true,
    /** With [chatPromptIndex]: the number of the prompt being read beside it ("12 / 38"), when known and it fits. */
    val chatPromptPosition: Boolean = true,
    /** With [chatPromptIndex]: the list button on the end side, by the arrows, so the activity counters keep their place on the start side. */
    val chatPromptIndexEnd: Boolean = true,
    /** With [chatPromptToolbar]: the button straight to the latest message. */
    val chatPromptJumpLatest: Boolean = true,
    /**
     * With [chatPromptToolbar]: its buttons hide [chatPromptHideIdleMs] after scrolling stops and come back with the next scroll;
     * the activity counters and new message alerts stay.
     */
    val chatPromptHideIdle: Boolean = false,
    /** With [chatPromptHideIdle]: how long the buttons wait before hiding, in milliseconds; see [PROMPT_HIDE_IDLE_RANGE_MS]. */
    val chatPromptHideIdleMs: Long = PROMPT_HIDE_IDLE_DEFAULT_MS,
    /** The composer outline takes the selected agent's color. */
    val agentColorOutline: Boolean = true,
    /** Once a message is sent, the keyboard closes and the message box loses the focus, leaving the transcript the whole screen. */
    val hideKeyboardAfterSend: Boolean = false,
    /** The message box while the keyboard is closed; a box that holds something is always on two rows. */
    val composerReading: ComposerReading = ComposerReading.OneLine,
    /** Full screen while scrolling: the chat header slides away while the scroll keeps one way and comes back when it turns. */
    val fullScreenOnScroll: Boolean = false,
    /** After Undo the reverted prompt returns to the message box focused, with the keyboard open; off it waits there with the keyboard closed. */
    val openKeyboardAfterUndo: Boolean = true,
    /** A microphone button in the composer dictates through the system speech recognizer. */
    val dictation: Boolean = true,
    /** With [dictation]: what turns the voice into text. */
    val voiceEngine: VoiceEngine = VoiceEngine.System,
    /** With [VoiceEngine.Cloud]: where the audio is sent; its API key is kept in secure storage, not here. */
    val sttProvider: SttProvider = SttProvider.OpenRouter,
    /** The model picked for each provider; a missing one uses the provider's default (see [sttModel]). */
    val sttModels: Map<SttProvider, String> = emptyMap(),
    /** Address of the [SttProvider.Custom] server, e.g. `http://192.168.1.10:8000/v1`. */
    val sttBaseUrl: String = "",
    /**
     * With [VoiceEngine.Cloud]: the app language is sent as the language of the audio, otherwise the provider detects it.
     * Off by default: some providers translate speech in another language into the hinted one.
     */
    val sttLanguageHint: Boolean = false,
    /** With [VoiceEngine.Cloud]: how the message box shows the recording. */
    val voiceRecordingStyle: VoiceRecordingStyle = VoiceRecordingStyle.Waveform,
    /** With [VoiceEngine.Cloud]: holding the microphone records, releasing transcribes, sliding away cancels. */
    val voiceHoldToRecord: Boolean = false,
    /** When agent and model changes in a chat reach the server. */
    val selectionApply: SelectionApply = SelectionApply.NextMessage,
    /** Close the chat's model picker on a model tap; otherwise keep it open for reasoning. */
    val closeModelPickerOnSelect: Boolean = true,
    /** The model a new chat starts with. */
    val newChatModel: NewChatModel = NewChatModel.LastUsed,
    /** Other apps can share text, links and images to OpenCode (Android share menu). */
    val showInShareMenu: Boolean = true,
    /** With [showInShareMenu]: what a share opens. */
    val shareOpens: ShareOpens = ShareOpens.NewSession,
    /** Consecutive thinking and tool rows collapse into one summary row. */
    val groupActivity: Boolean = true,
    /** Thoughts that follow each other with nothing in between collapse into one row, also while running. */
    val groupThoughts: Boolean = true,
    /** A question from the agent first shows as a one-line bar above the composer instead of the full card. */
    val questionsCollapsed: Boolean = false,
    /** A permission request first shows as a one-line bar above the composer instead of the full card. */
    val permissionsCollapsed: Boolean = false,
    /**
     * While sessions run, keep the connection in the background and notify when one needs an
     * answer or finishes. Only works once the notification permission is granted.
     */
    val notifications: Boolean = true,
    /** With [notifications] on: permission requests, with Allow and Reject actions. */
    val notifyPermissions: Boolean = true,
    /** With [notifications] on: questions the agent asks. */
    val notifyQuestions: Boolean = true,
    /** With [notifications] on: sessions that finish, fail or are interrupted. */
    val notifyFinished: Boolean = true,
    /** The one-time explanation of notifications, shown once a server is connected, was answered. */
    val notificationsIntroShown: Boolean = false,
    /**
     * Rows of the key bar above the keyboard in the terminal, as key specs owned by the terminal
     * screen; null for its default layout.
     */
    val terminalKeys: List<List<String>>? = null,
    /** Opening the terminal also shows the on-screen keyboard. */
    val terminalOpenKeyboard: Boolean = true,
    /** Entering the terminal starts in full screen, without the title bar and the system bars. */
    val terminalFullscreenByDefault: Boolean = false,
    /** On wide screens (unfolded foldables, tablets) the open chat is shown next to the session list. */
    val splitView: Boolean = true,
    /** Share of the window width taken by the session list beside the chat; null for the default. */
    val listPaneFraction: Float? = null,
    /** With [splitView]: a handle on the divider hides the list or resizes it by dragging. */
    val listPaneHandle: Boolean = true,
    /**
     * How a newer release of the app is announced; the app looks for one on GitHub at launch, at
     * most every [updateCheckHours], unless [UpdateNoticeStyle.Off].
     */
    val updateNotice: UpdateNoticeStyle = UpdateNoticeStyle.Window,
    /** The "Tips & new features" button above the session list; off hides it for good. */
    val whatsNewButton: Boolean = true,
    /** Shows the features still in beta, where the build has any: for now This device ([ThisDeviceServer.shown]). */
    val betaFeatures: Boolean = false,
    /** With [listPaneHandle]: Back shows a hidden session list again instead of leaving the app. */
    val backShowsList: Boolean = true,
    /** With [splitView]: whether wide windows put the list beside the chat or in a panel over it. */
    val unfoldedLayout: UnfoldedLayout = UnfoldedLayout.SideBySide,
    /** With the list beside the chat: what a chat open full screen does when the window widens. */
    val unfoldOpenChat: UnfoldChat = UnfoldChat.BesideList,
    /** With the list beside the chat: what the chat beside it does when the window narrows. */
    val foldOpenChat: FoldChat = FoldChat.KeepChat,
    /**
     * With [splitView], on wide windows: a swipe on the chat hides and shows the session list
     * (beside it, or its panel), whatever [chatSwipe] chooses.
     */
    val listSwipe: Boolean = true,
    /** The previews in Settings outline the parts that can be tapped and mark them with a pencil. */
    val showEditMarks: Boolean = true,
    /** How Settings opens: the classic list or the previews of each group. */
    val settingsStyle: SettingsStyle = SettingsStyle.List,
    /** Settings shows the advanced options too. Only what Settings shows: hidden options keep their values and their effect. */
    val developerMode: Boolean = false,
    /** Share of the height the preview takes above its options on narrow screens; 0 hides it, null for the default. */
    val settingsPreviewFraction: Float? = null,
    /** The app asks for the face, a fingerprint or the device passcode before showing anything. */
    val appLock: Boolean = false,
    /** With [appLock]: it asks again when the user comes back from another app or the home screen. */
    val appLockOnLeave: Boolean = true,
    /** With [appLockOnLeave]: minutes in other apps before it asks again; 0 asks every time. */
    val appLockAfterMinutes: Int = 0,
    /** With [appLock]: it asks again when the screen turned off while the app was open. */
    val appLockOnScreenOff: Boolean = true,
    /** With [appLockOnScreenOff]: minutes with the screen off before it asks again; 0 asks every time. */
    val appLockScreenOffMinutes: Int = 0,
    /** With [appLock]: Wi-Fi networks (by name) where it never asks. */
    val appLockTrustedWifi: List<String> = emptyList(),
    /**
     * With [appLock]: it never asks while the active server answers on the local network of the
     * phone's Wi-Fi (same subnet, with its credentials).
     */
    val appLockTrustLocalServer: Boolean = false,
    /** Saved servers connected at once, the active one included; one of [CONNECTED_SERVER_CHOICES]. */
    val connectedServers: Int = DEFAULT_CONNECTED_SERVERS,
    /** How the New session sheet lists the projects, on every server; with the two below, [projectListOptions]. */
    val projectSort: ProjectSort = ProjectSort.MostUsed,
    val showTemporaryProjects: Boolean = false,
    val showWorktreeProjects: Boolean = false,
    /** Who answers "Ask AI" while a server is connected; without one only the API key can. */
    val assistantSource: AssistantSource = AssistantSource.Agent,
    /** The "Personalize with your AI" button above the session list; its X turns it off. */
    val assistantButton: Boolean = true,
    /** What a message sent while the agent works does, until another choice is made in the chat. */
    val sendWhileBusy: PromptDelivery = PromptDelivery.Steer,
    /** The quality picked images start with, where they have it. */
    val imageQuality: ImageQuality = ImageQuality.Optimized,
    /** Files open with their long lines wrapped. */
    val wrapFileLines: Boolean = true,
    /** Browse files lists hidden entries and those Git ignores too. */
    val showHiddenFiles: Boolean = false,
    /** Browse files shows folders that hold only one folder as one row, such as `src/main/kotlin`. */
    val joinSingleFolders: Boolean = true,
    /** The period the usage statistics open on. */
    val usagePeriod: UsagePeriod = UsagePeriod.Week,
    /** With the two below: the filters the session list starts with. */
    val sessionDates: SessionDates = SessionDates.AnyTime,
    val onlyUnreadSessions: Boolean = false,
    val archivedSessionsToo: Boolean = false,
    /** What the media gallery of a chat opens on. */
    val mediaFilter: MediaFilter = MediaFilter.All,
    /** Lines of a diff before "Show more"; one of [DIFF_LINE_CHOICES]. */
    val diffPreviewLines: Int = 60,
    /** With [projectCards]: at most this many; one of [PROJECT_CARD_CHOICES]. */
    val maxProjectCards: Int = 10,
    /** How long archiving and discarding a recording can be undone; one of [UNDO_SECONDS_CHOICES]. */
    val undoSeconds: Int = 5,
    /** With [chatFastScroll]: how long the handle stays after the scroll; one of [FAST_SCROLL_HIDE_CHOICES]. */
    val fastScrollHideMs: Long = 1_500,
    /** With [VoiceEngine.Cloud]: a recording stops by itself after this; one of [VOICE_MINUTE_CHOICES]. */
    val voiceMaxMinutes: Int = 5,
    /** Recent models a picker lists; one of [RECENT_COUNT_CHOICES]. */
    val recentModels: Int = 5,
    /** Recent folders the folder browser lists; one of [RECENT_COUNT_CHOICES]. */
    val recentFolders: Int = 5,
    /** Sessions of the home screen widget, at most; one of [WIDGET_SESSION_CHOICES]. */
    val widgetSessions: Int = 12,
    /** Unless [updateNotice] is off: hours between two checks for a newer version; one of [UPDATE_HOUR_CHOICES]. */
    val updateCheckHours: Int = 3,
)

val AppSettings.projectListOptions: ProjectListOptions
    get() = ProjectListOptions(projectSort, showTemporaryProjects, showWorktreeProjects)

/** The name of the Wi-Fi network the phone is connected to, for [AppSettings.appLockTrustedWifi]. */
fun interface WifiNetworks {
    /** Null when not on Wi-Fi, or when the system hides the name (location permission or location off). */
    suspend fun currentName(): String?
}

/** The minutes Settings offers for the app lock besides a custom value. */
val APP_LOCK_MINUTE_CHOICES = listOf(0, 1, 5, 15, 60)

/** The longest custom wait before the app lock asks again: one day. */
const val APP_LOCK_MAX_MINUTES = 24 * 60

/**
 * Whether the app content is hidden behind the lock screen (see [AppSettings.appLock]): it locks
 * at launch, when the user comes back from other apps ([AppSettings.appLockOnLeave]) or turns the
 * screen on again ([AppSettings.appLockOnScreenOff]), unless the phone is on a trusted network.
 */
interface AppLock {
    val locked: StateFlow<Boolean>

    /**
     * Counts the times the lock screen should open the system prompt by itself: at launch and at
     * each return that locks, once the trusted networks were checked; 0 until the first.
     */
    val promptRequests: StateFlow<Int>

    /** The user authenticated: the app shows until the next time it locks. */
    fun unlock()

    /**
     * A system authentication screen is about to cover the app (or has closed): leaving the
     * app for it neither counts as time away nor locks it again.
     */
    fun authenticating(active: Boolean)
}

/** Wide windows show the session list beside the chat: [AppSettings.splitView] with [UnfoldedLayout.SideBySide]. */
val AppSettings.listBesideChat: Boolean get() = splitView && unfoldedLayout == UnfoldedLayout.SideBySide

/** Share of the window width the session list can be given from Settings. */
val LIST_PANE_FRACTION_RANGE = 0.25f..0.6f

/** Share of the window width taken by the session list until it is changed. */
const val DEFAULT_LIST_PANE_FRACTION = 0.4f

/**
 * The OpenCode themes this build ships, by id (the catalog lives in `core:ui`): a stored id of a
 * removed theme reads as none.
 */
fun interface OpenCodeThemeIds {
    operator fun contains(id: String): Boolean
}

interface SettingsRepository {
    val settings: StateFlow<AppSettings>
    suspend fun update(transform: (AppSettings) -> AppSettings)
}
