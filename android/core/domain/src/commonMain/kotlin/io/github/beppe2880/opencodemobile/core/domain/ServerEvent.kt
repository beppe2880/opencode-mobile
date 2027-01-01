package io.github.beppe2880.opencodemobile.core.domain

/**
 * Typed subset of the OpenCode `/api/event` stream that the app reacts to.
 * Unknown event types are dropped by the network layer.
 */
sealed interface ServerEvent {
    data object Connected : ServerEvent

    data object McpsChanged : ServerEvent

    /** Models or their providers changed: also once a server that just started has loaded them. */
    data object ModelsChanged : ServerEvent

    /** The project in [directory] switched to [branch] (null: detached HEAD). */
    data class BranchChanged(val directory: String?, val branch: String?) : ServerEvent

    /** [project] is new or changed: its name, icon or folder, or only when it was last used. */
    data class ProjectChanged(val project: Project) : ServerEvent

    /** A worktree of [projectId] was created, removed or found by a refresh. */
    data class WorktreesChanged(val projectId: String) : ServerEvent

    /**
     * A file the server watches (`filesystem.changed`) was added, changed or removed. Servers only
     * watch files a client asked for, so most changes of a folder are never told. [file] is the
     * path the server reports, usually absolute; [directory] is the location of the event.
     */
    data class FileChanged(val directory: String?, val file: String, val kind: Kind) : ServerEvent {
        enum class Kind { Added, Changed, Removed }
    }

    sealed interface SessionScoped : ServerEvent {
        val sessionId: String
    }

    /**
     * [change] is what the event says changed, null when it only says that something did (a move is
     * told by [relocation]). [at] is the server clock of the event, epoch milliseconds, which the
     * server also stores as the session's `time.updated`; 0 when unknown.
     */
    data class SessionChanged(
        override val sessionId: String,
        val deleted: Boolean = false,
        val relocation: SessionLocation? = null,
        val change: SessionChange? = null,
        val at: Long = 0,
    ) : SessionScoped

    data class SessionLocation(val directory: String, val projectId: String)

    /** What a [SessionChanged] changed, so a list can update its row without reading the session again. */
    sealed interface SessionChange {
        /** A new session; [parentId] is set for a subagent, which session lists never show. */
        data class Created(val parentId: String?) : SessionChange

        /** A copy of another session: a new session of its own. */
        data object Forked : SessionChange

        data class Renamed(val title: String) : SessionChange

        data object Archived : SessionChange

        data object Unarchived : SessionChange

        /** Metadata that no list shows. */
        data object Metadata : SessionChange
    }

    /**
     * A background command started, ended or was removed in the project at [directory]; null when
     * the event does not say where. Servers before these events never send it. [started] is the
     * command a creation announces and [endedId] the one that exited or was removed, so a known
     * list follows without being read again.
     */
    data class ShellsChanged(
        val directory: String?,
        val started: RunningCommand? = null,
        val endedId: String? = null,
    ) : ServerEvent

    /** A client reported the idle transition [idleAt] as viewed; the server stores it as `time.viewed`. */
    data class Viewed(override val sessionId: String, val idleAt: Long) : SessionScoped

    data class ExecutionStarted(override val sessionId: String) : SessionScoped

    /**
     * End of an execution. The server stores it as an idle message whose id is the event id with
     * `msg_` instead of `evt_`; [idleId] lets the live transcript insert the same [Message.Idle].
     */
    data class ExecutionEnded(
        override val sessionId: String,
        val outcome: SessionOutcome,
        val idleId: String? = null,
        val at: Long = 0,
        val error: String? = null,
    ) : SessionScoped

    data class StepStarted(
        override val sessionId: String,
        val messageId: String,
        val agent: String,
        val model: ModelRef,
        val startedAt: Long,
    ) : SessionScoped

    data class StepEnded(
        override val sessionId: String,
        val messageId: String,
        val finish: String?,
        val cost: Double,
        val tokens: TokenUsage,
        val at: Long,
    ) : SessionScoped

    data class StepStreamed(override val sessionId: String, val messageId: String, val at: Long) : SessionScoped

    data class StepFailed(override val sessionId: String, val messageId: String, val error: String) : SessionScoped

    data class TextStarted(override val sessionId: String, val messageId: String, val ordinal: Int) : SessionScoped
    data class TextDelta(override val sessionId: String, val messageId: String, val ordinal: Int, val delta: String) : SessionScoped
    data class TextEnded(override val sessionId: String, val messageId: String, val ordinal: Int, val text: String) : SessionScoped

    data class ReasoningStarted(override val sessionId: String, val messageId: String, val ordinal: Int, val at: Long) : SessionScoped
    data class ReasoningDelta(override val sessionId: String, val messageId: String, val ordinal: Int, val delta: String) : SessionScoped
    data class ReasoningEnded(override val sessionId: String, val messageId: String, val ordinal: Int, val text: String, val at: Long) : SessionScoped

    data class ToolInputStarted(override val sessionId: String, val messageId: String, val callId: String, val name: String, val at: Long) : SessionScoped
    data class ToolInputDelta(override val sessionId: String, val messageId: String, val callId: String, val delta: String) : SessionScoped
    data class ToolInputEnded(override val sessionId: String, val messageId: String, val callId: String, val text: String) : SessionScoped
    data class ToolCalled(override val sessionId: String, val messageId: String, val callId: String, val input: String) : SessionScoped
    data class ToolProgress(override val sessionId: String, val messageId: String, val callId: String, val metadata: Map<String, String>) : SessionScoped
    data class ToolSucceeded(
        override val sessionId: String,
        val messageId: String,
        val callId: String,
        val output: String,
        val metadata: Map<String, String>,
        val at: Long,
        val diffs: List<FileDiff> = emptyList(),
        val files: List<ToolFile> = emptyList(),
    ) : SessionScoped
    data class ToolFailed(override val sessionId: String, val messageId: String, val callId: String, val error: String, val at: Long) : SessionScoped

    data class InboxEnqueued(override val sessionId: String, val inboxId: String, val text: String, val at: Long) : SessionScoped
    data class InboxDelivered(override val sessionId: String, val inboxId: String) : SessionScoped
    data class InboxCancelled(override val sessionId: String, val inboxId: String) : SessionScoped
    data class InboxDeliveryChanged(override val sessionId: String, val inboxId: String, val delivery: PromptDelivery) : SessionScoped

    data class UsageUpdated(override val sessionId: String, val cost: Double, val tokens: TokenUsage) : SessionScoped

    /** A permission was [asked], or the request [repliedId] was answered by any client. */
    data class PermissionChanged(
        override val sessionId: String,
        val asked: PermissionRequest? = null,
        val repliedId: String? = null,
    ) : SessionScoped {
        /** The event says all that changed: a list that is known and confirmed follows it without being read. */
        val complete: Boolean get() = asked != null || repliedId != null
    }

    /** A form was [created], or the form [removedId] was answered or cancelled. */
    data class FormsChanged(
        override val sessionId: String,
        val created: Form? = null,
        val removedId: String? = null,
    ) : SessionScoped {
        /** The event says all that changed: a list that is known and confirmed follows it without being read. */
        val complete: Boolean get() = created != null || removedId != null
    }

    /**
     * A revert was staged ([messageId] set), cleared, or committed ([committed]: the hidden
     * messages are now deleted on the server).
     */
    data class RevertChanged(
        override val sessionId: String,
        val messageId: String?,
        val committed: Boolean = false,
    ) : SessionScoped

    /**
     * Events that change session transcript structure without a dedicated live reducer. A selection
     * event also carries the [agent] or [model] the server confirmed for the session.
     */
    data class TranscriptChanged(
        override val sessionId: String,
        val type: String,
        val agent: String? = null,
        val model: ModelRef? = null,
    ) : SessionScoped
}
