package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AttachedImageSize
import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderStyle
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.ComposerReading
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.FormAnswer
import io.github.beppe2880.opencodemobile.core.domain.ImageQuality
import io.github.beppe2880.opencodemobile.core.domain.McpServer
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.PROMPT_HIDE_IDLE_DEFAULT_MS
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.PromptReference
import io.github.beppe2880.opencodemobile.core.domain.QueuedPrompt
import io.github.beppe2880.opencodemobile.core.domain.ReplySource
import io.github.beppe2880.opencodemobile.core.domain.RunningCommand
import io.github.beppe2880.opencodemobile.core.domain.RunningCounts
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.SwipeSensitivity
import io.github.beppe2880.opencodemobile.core.domain.ToolMediaSize
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

@Immutable
data class ChatState(
    val sessionId: String = "",
    val title: String = "",
    /** The rename dialog is open. */
    val renaming: Boolean = false,
    /** The delete confirmation is open. */
    val deleting: Boolean = false,
    /** Pinned to the top of the session list on this device. */
    val pinned: Boolean = false,
    val exportOpen: Boolean = false,
    val exportFormat: TranscriptFormat = TranscriptFormat.Markdown,
    val exporting: Boolean = false,
    val exportPhase: ExportPhase = ExportPhase.PreparingFile,
    val exportFraction: Float? = null,
    val muted: Boolean = false,
    /** The session is in the server's archive. */
    val archived: Boolean = false,
    /** The server supports archiving sessions. */
    val archiveSupported: Boolean = true,
    val directory: String = "",
    val projectId: String = "",
    val movingToWorktree: String? = null,
    val agent: String? = null,
    val model: ModelRef? = null,
    val items: List<ChatItem> = emptyList(),
    val loading: Boolean = true,
    val error: UiText? = null,
    val running: Boolean = false,
    val connection: ConnectionState = ConnectionState.Connected,
    /** The chat is on the server this phone runs, which has no sign-in to renew. */
    val onThisDevice: Boolean = false,
    val draft: String = "",
    /** Grows when the composer should take the focus and open the keyboard (a quote was added). */
    val composerFocus: Int = 0,
    val delivery: PromptDelivery = PromptDelivery.Steer,
    val btwMode: Boolean = false,
    val btw: BtwState? = null,
    val btwOpen: Boolean = false,
    val sending: Boolean = false,
    val stopping: Boolean = false,
    val permissions: List<PermissionRequest> = emptyList(),
    val replyingPermission: String? = null,
    /** Permission requests start folded into a bar (setting). */
    val permissionsCollapsedByDefault: Boolean = false,
    /** Requests whose folding differs from [permissionsCollapsedByDefault] (see [isPermissionCollapsed]). */
    val toggledPermissions: Set<String> = emptySet(),
    val agents: List<Agent> = emptyList(),
    val models: List<ModelInfo> = emptyList(),
    val recentModels: List<ModelRef> = emptyList(),
    /** Models starred on this server, read when the picker opens. */
    val favoriteModels: List<ModelRef> = emptyList(),
    val modelSheetOpen: Boolean = false,
    val closeModelPickerOnSelect: Boolean = true,
    /** Row keys whose expansion differs from the default (see [ChatEvent.Toggle]). */
    val toggled: Set<String> = emptySet(),
    /** Absolute expansion choices for groups (see [ChatEvent.SetGroupExpanded]). */
    val groupExpansion: Map<String, Boolean> = emptyMap(),
    val expandToolsByDefault: Boolean = false,
    /** Which running work stays open (settings); null when following is off. */
    val live: LiveFollow? = LiveFollow(),
    /** Lines of tool output before "Show more" (setting). */
    val outputPreviewLines: Int = 12,
    /** Lines of a diff before "Show more" (setting). */
    val diffPreviewLines: Int = 60,
    /** How long archiving can be undone, in seconds (setting). */
    val undoSeconds: Int = 5,
    /** Steps followed live stay open after the answer (setting). */
    val keepLiveStepsOpen: Boolean = false,
    /** Transcript text size relative to the system one (setting). */
    val chatTextScale: Float = 1f,
    /** An opened tool group shows each tool's output (setting). */
    val showToolDetails: Boolean = true,
    /** Tool rows wrap long commands and paths (setting). */
    val showFullCommands: Boolean = false,
    /** How big images read by tools show under their row (setting). */
    val toolMediaSize: ToolMediaSize = ToolMediaSize.Medium,
    /** How big the images attached to a prompt show above its bubble (setting). */
    val attachedImageSize: AttachedImageSize = AttachedImageSize.Medium,
    val showCost: Boolean = true,
    /** Every chat lists the sources of its replies (setting), and what this chat chose instead. */
    val sourcesByDefault: Boolean = true,
    val sourcesHere: Boolean? = null,
    /** Replies whose sources are all on GitHub list them too (setting). */
    val gitHubOnlySources: Boolean = true,
    /** Right after hiding the sources: what stands in the place of the list, for a moment. */
    val sourcesOffer: SourcesOffer? = null,
    /** How long it stays (setting, and how often it was left unused); 0 offers nothing. */
    val sourcesOfferMs: Long = 0,
    /** Links show the icon of their site (setting). */
    val siteIcons: Boolean = true,
    val agentColorOutline: Boolean = true,
    /** A sent message closes the keyboard (setting). */
    val hideKeyboardAfterSend: Boolean = true,
    /** How the empty message box stands while the keyboard is closed (setting). */
    val composerReading: ComposerReading = ComposerReading.OneLine,
    /** Scrolling the transcript hides the header while the scroll keeps one way (setting). */
    val fullScreenOnScroll: Boolean = false,
    /** Undo focuses the message box with its prompt; off it lets go of the keyboard (setting). */
    val openKeyboardAfterUndo: Boolean = true,
    /** The microphone button of the composer (setting). */
    val dictation: Boolean = true,
    /** Uploaded files and picked `@` mentions for the next prompt. */
    val attachments: List<PromptAttachment> = emptyList(),
    /** The attachment menu; null while closed. */
    val attachMenu: AttachMenu? = null,
    /**
     * Images just picked, captured or chosen again, shown full screen to adjust before they join
     * [attachments]; that screen is open while this is not empty.
     */
    val pickedImages: List<PromptAttachment> = emptyList(),
    /** Every encoding of the picked images in [pickedImages] and [attachments], by the URI of the one attached. */
    val composerImages: Map<String, ComposerImage> = emptyMap(),
    /** The attachment opened large with its quality, caption and order; null while closed. */
    val attachmentPreview: String? = null,
    /** `@` file or `/` command completions for the end of the draft. */
    val suggestions: List<Suggestion> = emptyList(),
    /** The `@` menu while a mention is typed; null otherwise. */
    val mentionMenu: MentionMenu? = null,
    /** Agents, skills and sessions picked with `@` for the next prompt (files are [attachments]). */
    val references: List<PromptReference> = emptyList(),
    /** False once the server refused agent and skill references: they are then written as text. */
    val nativeReferences: Boolean = true,
    val commands: List<Command> = emptyList(),
    /** Pending questions; the first one is shown with [formAnswers]. */
    val forms: List<Form> = emptyList(),
    val formAnswers: Map<String, FormAnswer> = emptyMap(),
    val submittingForm: Boolean = false,
    /** Questions start folded into a bar (setting); folding keeps [formAnswers]. */
    val questionsCollapsedByDefault: Boolean = false,
    /** Questions whose folding differs from [questionsCollapsedByDefault] (see [isFormCollapsed]). */
    val toggledForms: Set<String> = emptySet(),
    /** Messages hidden by a staged revert; 0 when none. */
    val revertedCount: Int = 0,
    val reverting: Boolean = false,
    val forking: Boolean = false,
    val creatingSession: Boolean = false,
    /** Availability of the existing undo/redo commands, also offered by the header menu. */
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    /** Blocking work the user can move to the background; the hint shows once it runs long. */
    val backgroundable: BackgroundableWork? = null,
    /** Context the next step will use; null before the first reply or right after a compaction. */
    val context: ContextUsage? = null,
    val compacting: Boolean = false,
    /** Neighbors in the session list, reached by swiping right (previous) or left (next). */
    val previousSession: SessionPeek? = null,
    val nextSession: SessionPeek? = null,
    /** What a horizontal swipe does (setting). */
    val swipe: ChatSwipe = ChatSwipe.SessionDrawer,
    /** How easily the [ChatSwipe.SessionDrawer] swipe starts pulling the chat list (setting). */
    val swipeSensitivity: SwipeSensitivity = SwipeSensitivity.Medium,
    /** The server transcript has been loaded at least once (cached content may show before). */
    val synced: Boolean = false,
    /** Older history may exist above the oldest loaded message. */
    val hasOlder: Boolean = true,
    val loadingOlder: Boolean = false,
    /** The last older page failed; the top of the transcript offers to retry. */
    val olderFailed: Boolean = false,
    /** Full-screen image open over the chat. */
    val preview: ImagePreview? = null,
    /** The composer image open in the image editor. */
    val imageEditor: ImageEditorRequest? = null,
    /** Images picked in the transcript to copy or share; null outside image selection. */
    val imageSelection: Set<ChatImageRef>? = null,
    /** The selected images are being fetched or handed to the system. */
    val exportingImages: Boolean = false,
    /**
     * Tool calls ([ToolMedia.fetchKey]) whose files were fetched in this chat, successfully or
     * not: their images that still have no content show as file chips.
     */
    val toolMediaLoaded: Set<String> = emptySet(),
    /** Where the user left this chat last time; null opens it at the bottom. */
    val savedScroll: ScrollMemory.Anchor? = null,
    /** Prompts queued to run after the current work, oldest first; shown above the composer. */
    val queued: List<QueuedPrompt> = emptyList(),
    /** The actions of a waiting prompt tapped in the transcript; null while closed. */
    val queuedActions: QueuedActions? = null,
    /** The sheet of files the session changed; null while closed. */
    val changes: ChangesPanel? = null,
    /** Comments on lines of the changes, kept on this device until they go into the message box. */
    val review: List<ReviewNote> = emptyList(),
    /** Lines picked in the open changes to comment on; null when none. */
    val diffSelection: DiffSelection? = null,
    /** The comment being written or edited; null when the editor is closed. */
    val reviewEditor: ReviewEditor? = null,
    /** The list of every review comment is open. */
    val reviewOpen: Boolean = false,
    /** Review comments added to the message box: a card above the text, sent with the next prompt. */
    val reviewDraft: List<ReviewNote> = emptyList(),
    val mcps: McpPanel? = null,
    val work: RunningWork = RunningWork(),
    val initialCounts: RunningCounts? = null,
    val unassignedCommands: List<RunningCommand> = emptyList(),
    val workOpen: Boolean = false,
    val workLoading: Boolean = true,
    /** [work] is as last known, not confirmed since the event stream dropped or the app came back: the chips are dimmed. */
    val workProvisional: Boolean = false,
    val workError: UiText? = null,
    val workOutput: Map<String, String> = emptyMap(),
    val workOutputErrors: Map<String, UiText> = emptyMap(),
    val stoppingCommands: Set<String> = emptySet(),
    /** The command whose Stop waits for confirmation; null when none. */
    val confirmingStop: String? = null,
    /** Child sessions (subagents) being interrupted. */
    val stoppingAgents: Set<String> = emptySet(),
    /** The subagent whose Stop waits for confirmation; null when none. */
    val confirmingStopAgent: String? = null,
    /** What a "Stop all" waiting for confirmation stops; null when none. */
    val confirmingStopAll: StopAllTarget? = null,
    /** Server clock minus device clock, for elapsed times of server timestamps. */
    val clockOffsetMs: Long = 0L,
    /** Chips above the composer count what runs (setting). */
    val runningChips: Boolean = true,
    /** The chips show an icon and a count, all the same size; off, words when they fit (setting). */
    val compactRunningChips: Boolean = true,
    /** The list or item the running chips opened; null when closed. */
    val runningPanel: RunningPanel? = null,
    /** The branch line under the title; null while unknown, empty or turned off (setting). */
    val vcs: VcsLine? = null,
    /** How the header line is written (setting). */
    val headerStyle: ChatHeaderStyle = ChatHeaderStyle.Icons,
    /** The folder is a repository: the changes sheet offers its uncommitted changes. */
    val folderChanges: Boolean = false,
    /** "Search in chat" is open; null when it is closed. */
    val search: ChatSearchState? = null,
    /**
     * Folds the search opened to show its matches. They stay open while stepping, so the list does
     * not shift, and the shown match's stay open after the search closes; a tap folds them again.
     */
    val searchOpened: Set<String> = emptySet(),
    /** The index of every prompt, open in a sheet; null while it is closed. */
    val promptIndex: PromptIndexState? = null,
    /** The last move to a prompt: the transcript brings that prompt to its top. */
    val promptJump: PromptJump? = null,
    /** The drag handle on the edge of the transcript while it scrolls (setting). */
    val fastScroll: Boolean = true,
    /** With [fastScroll]: how long the handle stays after the scroll (setting). */
    val fastScrollHideMs: Long = 1_500,
    /** The prompt toolbar while the transcript is scrolled up; off, only the small jump to the latest content (setting). */
    val promptToolbar: Boolean = true,
    /** With [promptToolbar]: the toolbar stays at the latest message too, with its arrows; off it shows only while reading earlier messages. (setting) */
    val promptArrowsAtBottom: Boolean = false,
    /** With [promptToolbar]: the button of the list of prompts. (setting) */
    val promptIndexButton: Boolean = true,
    /** With [promptIndexButton]: the number of the prompt being read beside it ("12 / 38"), when known and it fits. (setting) */
    val promptPosition: Boolean = true,
    /** With [promptIndexButton]: the list button on the end side, by the arrows, so the activity counters keep their place on the start side. (setting) */
    val promptIndexEnd: Boolean = true,
    /** With [promptToolbar]: the button straight to the latest message. (setting) */
    val promptJumpLatest: Boolean = true,
    /** With [promptToolbar]: its buttons hide [promptHideIdleMs] after scrolling stops and come back with the next scroll (setting). */
    val promptHideIdle: Boolean = false,
    /** How long the toolbar's buttons wait before hiding, in milliseconds (setting). */
    val promptHideIdleMs: Long = PROMPT_HIDE_IDLE_DEFAULT_MS,
    /** The row "Show in chat" of the media gallery scrolled to last, marked for a moment; null before. */
    val jump: TranscriptJump? = null,
) {
    val uploads: List<PromptAttachment> get() = attachments.filter { it.mention == null }

    /** The draft is a `!command` for the session's shell; never with a review, which makes it a prompt. */
    val isShell: Boolean get() = reviewDraft.isEmpty() && Completions.shell(draft) != null
    val isBtw: Boolean get() = reviewDraft.isEmpty() && (btwMode || Completions.slash(draft.trim())?.name == "btw")
    val canSend: Boolean get() = when {
        sending || reverting || creatingSession -> false
        isBtw -> btw?.loading != true && attachments.isEmpty() && references.isEmpty() && draft.isNotBlank()
        isShell -> !Completions.shell(draft).isNullOrEmpty()
        else -> draft.isNotBlank() || uploads.isNotEmpty() || reviewDraft.isNotEmpty()
    }
    val modelLabel: ModelLabel? get() = model?.let(models::labelFor)

    /** Images are attached or being picked, and the selected model is known not to read them. */
    val imagesUnsupported: Boolean get() {
        val images = pickedImages.isNotEmpty() || uploads.any { it.mime?.startsWith("image/") == true }
        return images && model?.let { ref -> models.firstOrNull { it.ref.key == ref.key } }?.supportsImages == false
    }

    fun isExpanded(key: String, defaultExpanded: Boolean = false): Boolean = (key in toggled) != defaultExpanded

    fun isPermissionCollapsed(requestId: String): Boolean = (requestId in toggledPermissions) != permissionsCollapsedByDefault

    fun isFormCollapsed(formId: String): Boolean = (formId in toggledForms) != questionsCollapsedByDefault
}

/** "Search in chat": what was typed, what it found, and which match is shown. */
data class ChatSearchState(
    /** The typed query; blank or shorter than two characters finds nothing. */
    val query: String = "",
    /** Every match in the history, newest first (the newest is match 1), on screen or not yet. */
    val matches: List<ChatSearchMatch> = emptyList(),
    /** Index of the shown match in [matches]; 0 is the newest. */
    val current: Int = 0,
    /** The count can still grow: older history is being read, or a search is running. */
    val searching: Boolean = false,
    /** More matches exist than [matches] lists (the newest [MAX_SEARCH_MATCHES]); the UI shows "9,999+". */
    val capped: Boolean = false,
    /** The transcript row of the shown match; null when none is shown. */
    val shownRow: String? = null,
    /** Counts the moves to a match: the transcript scrolls to [shownRow] each time it changes. */
    val jump: Int = 0,
    /** Rows of the transcript holding matches, marked along its edge. */
    val rows: Set<String> = emptySet(),
    /** The field still has to take the keyboard: only right after the search opens. */
    val focus: Boolean = true,
    /** The list of every match, open in a sheet over the transcript; null when it is closed. */
    val list: ChatSearchList? = null,
) {
    /** The match on screen; null before a query or when nothing matches. */
    val shown: ChatSearchMatch? get() = matches.getOrNull(current)

    /** At least [MIN_QUERY] characters are typed, so the count means something. */
    val typed: Boolean get() = searchNeedle(query).length >= MIN_QUERY
}

/**
 * A prompt in the server inbox, not delivered yet, whose actions are open. [steerable] while it
 * waits for the current work to end (a steered one already goes at the next step); [aside] when
 * it can be asked as a side question, that is text without attachments.
 */
data class QueuedActions(
    val id: String,
    val text: String,
    val steerable: Boolean,
    val aside: Boolean,
)

/** Transient side conversation, never included in the transcript or saved on disk. */
data class BtwState(
    val question: String = "",
    val answer: String? = null,
    val loading: Boolean = false,
    val error: UiText? = null,
)

/** The display settings of the chat; shared by the chat and its preview in Settings. */
internal fun ChatState.withSettings(s: AppSettings): ChatState = copy(
    expandToolsByDefault = s.expandToolsByDefault,
    live = LiveFollow.of(s),
    showFullCommands = s.showFullCommands,
    showToolDetails = s.showToolDetails,
    toolMediaSize = s.toolMediaSize,
    attachedImageSize = s.attachedImageSize,
    outputPreviewLines = s.outputPreviewLines,
    diffPreviewLines = s.diffPreviewLines,
    undoSeconds = s.undoSeconds,
    keepLiveStepsOpen = s.keepLiveStepsOpen,
    chatTextScale = s.chatTextScale,
    showCost = s.showCost,
    sourcesByDefault = s.replySources,
    gitHubOnlySources = s.gitHubOnlySources,
    siteIcons = s.siteIcons,
    swipe = s.chatSwipe,
    swipeSensitivity = s.swipeSensitivity,
    fastScroll = s.chatFastScroll,
    fastScrollHideMs = s.fastScrollHideMs,
    promptToolbar = s.chatPromptToolbar,
    promptArrowsAtBottom = s.chatPromptArrowsAtBottom,
    promptIndexButton = s.chatPromptIndex,
    promptPosition = s.chatPromptPosition,
    promptIndexEnd = s.chatPromptIndexEnd,
    promptJumpLatest = s.chatPromptJumpLatest,
    promptHideIdle = s.chatPromptHideIdle,
    promptHideIdleMs = s.chatPromptHideIdleMs,
    agentColorOutline = s.agentColorOutline,
    hideKeyboardAfterSend = s.hideKeyboardAfterSend,
    composerReading = s.composerReading,
    fullScreenOnScroll = s.fullScreenOnScroll,
    openKeyboardAfterUndo = s.openKeyboardAfterUndo,
    closeModelPickerOnSelect = s.closeModelPickerOnSelect,
    dictation = s.dictation,
    permissionsCollapsedByDefault = s.permissionsCollapsed,
    questionsCollapsedByDefault = s.questionsCollapsed,
    headerStyle = s.chatHeaderStyle,
    runningChips = s.runningChips,
    compactRunningChips = s.compactRunningChips,
    workOpen = workOpen && !s.runningChips,
    runningPanel = runningPanel?.takeIf { s.runningChips || it.item != null },
)

/** The folder name of the header line, when [line] includes it. */
internal fun headerFolder(line: ChatHeaderLine, directory: String): String? =
    folderName(directory).takeIf { line == ChatHeaderLine.FolderBranchFiles }

/** Whether a reply with [sources] lists them: as this chat chose, else as the settings say. */
internal fun ChatState.lists(sources: List<ReplySource>): Boolean =
    sources.isNotEmpty() && (sourcesHere ?: (sourcesByDefault && (gitHubOnlySources || !sources.all { it.onGitHub })))

/** Whether any reply on screen lists its sources; null when none has any. */
internal val ChatState.sourcesListed: Boolean?
    get() = items.filterIsInstance<ChatItem.Footer>().filter { it.sources.isNotEmpty() }.takeIf { it.isNotEmpty() }?.any { lists(it.sources) }

/** The sources were just hidden from the list at [row], as far as [hidden] says. */
data class SourcesOffer(val row: String, val hidden: HiddenSources)

enum class HiddenSources {
    /** Those of this chat; the other two are on offer. */
    ThisChat,

    /** In every chat, the lists with only GitHub links. */
    GitHubOnly,
    Everywhere,
}

data class SessionPeek(val id: String, val title: String)

/**
 * A section of the running list that can be stopped at once: the subagents, or the commands
 * attributed to this session (never the unassigned ones).
 */
enum class RunningGroup { Agents, Commands }

/** What a "Stop all" stops: every item of one [Group], or [Everything] that runs. */
sealed interface StopAllTarget {
    data class Group(val group: RunningGroup) : StopAllTarget

    /** The subagents and the commands of this session (never the unassigned ones). */
    data object Everything : StopAllTarget
}

/**
 * The project's [folder] name (null when the setting leaves it out), [branch] (null on a
 * detached HEAD) and its [files] with uncommitted changes. Outside a repository there is no
 * branch and [files] only counts what the agent edited ([agentEdits]): changes made by shell
 * commands are not known.
 */
data class VcsLine(val folder: String?, val branch: String?, val files: Int, val agentEdits: Boolean = false)

/** The icon before a part of the header line in the [ChatHeaderStyle.Icons] style. */
internal enum class VcsIcon { Folder, Branch, Changes, Edits }

/** One part of the header line: [icon] (only in the icons style) and its [text]. */
internal data class VcsPart(val icon: VcsIcon?, val text: String)

/** The header line split where it may shrink: the [folder] first, then the [rest]. */
internal data class VcsText(val folder: VcsPart?, val rest: List<VcsPart>)

/**
 * The words of the header line, resolved for its file count: the count alone ([count]),
 * short ("4 files", "4 agent edits") and full ("4 files changed", "4 files edited by the
 * agent"); [folderDescription] and [branchDescription] name the parts for screen readers.
 */
internal data class VcsStrings(
    val detached: String,
    val detachedShort: String,
    val count: String,
    val filesShort: String,
    val filesFull: String,
    val editsShort: String,
    val editsFull: String,
    val folderDescription: String,
    val branchDescription: String,
)

/** The header line in [style]; outside a repository there is no branch, only the agent's edits. */
internal fun VcsLine.text(style: ChatHeaderStyle, strings: VcsStrings): VcsText {
    val icons = style == ChatHeaderStyle.Icons
    val branchText = when {
        agentEdits -> null
        branch != null -> branch
        style == ChatHeaderStyle.Full -> strings.detached
        else -> strings.detachedShort
    }
    val filesText = when {
        files == 0 -> null
        icons -> strings.count
        style == ChatHeaderStyle.Short -> if (agentEdits) strings.editsShort else strings.filesShort
        else -> if (agentEdits) strings.editsFull else strings.filesFull
    }
    return VcsText(
        folder = folder?.let { VcsPart(VcsIcon.Folder.takeIf { icons }, it) },
        rest = listOfNotNull(
            branchText?.let { VcsPart(VcsIcon.Branch.takeIf { icons }, it) },
            filesText?.let { VcsPart((if (agentEdits) VcsIcon.Edits else VcsIcon.Changes).takeIf { icons }, it) },
        ),
    )
}

/** One sentence for screen readers, the same in every style: "Folder app, Branch main, 4 files changed". */
internal fun VcsLine.description(strings: VcsStrings): String = listOfNotNull(
    strings.folderDescription.takeIf { folder != null },
    strings.branchDescription.takeUnless { agentEdits },
    (if (agentEdits) strings.editsFull else strings.filesFull).takeIf { files > 0 },
).joinToString(", ")

/** The last segment of [directory], `/` or `\\` separated; the directory itself when it has none. */
internal fun folderName(directory: String): String =
    directory.trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\').ifEmpty { directory }

data class McpPanel(
    val servers: List<McpServer>? = null,
    val loading: Boolean = true,
    val error: UiText? = null,
    val changing: Set<String> = emptySet(),
)

/** Changed files of [scope]; [files] is null until first loaded, and kept while it refreshes. */
data class ChangesPanel(
    val scope: ChangesScope,
    val files: List<FileDiff>? = null,
    val loading: Boolean = true,
    val error: UiText? = null,
    /** Outside a repository: the files the agent's tools edited, read from the transcript. */
    val fromTranscript: Boolean = false,
)

/**
 * Images shown full screen, opened at [index]: those of one prompt, one tool group or the
 * composer, so swiping goes to the others.
 */
data class ImagePreview(
    val images: List<PreviewImage>,
    val index: Int = 0,
    /** Opened from image selection: every selectable image of the chat, one per page, to pick in the viewer too. */
    val selectable: List<ChatImageRef>? = null,
)

/**
 * An image being picked, or in the composer, open in the editor. Its numbered markers start at
 * [firstMarker], after those already drawn into it by an earlier edit. [source] is its best
 * encoding to edit (the original quality of a picked image); null edits [attachment] as it is.
 */
data class ImageEditorRequest(val attachment: PromptAttachment, val firstMarker: Int = 1, val source: ImageVariant? = null)

/**
 * One image of the viewer; [dataUri] is null while it is fetched or when that [failed]. Images
 * of the transcript have their [messageId] and can be copied or shared; composer ones have none.
 */
data class PreviewImage(val name: String?, val dataUri: String?, val failed: Boolean = false, val messageId: String? = null)

/** An image of the transcript that can be selected: one sent with a prompt or returned by a tool. */
sealed interface ChatImageRef {
    val messageId: String

    data class Prompt(override val messageId: String, val index: Int) : ChatImageRef
    data class Tool(override val messageId: String, val callId: String, val index: Int) : ChatImageRef
}

/** A completion offered above the composer. */
sealed interface Suggestion {
    val key: String

    /** Picked last in this folder, listed first while nothing is typed after `@`. */
    val recent: Boolean get() = false

    data class File(val path: String, override val recent: Boolean = false) : Suggestion {
        override val key: String get() = "file:$path"
    }

    data class Agent(val name: String, val description: String?, override val recent: Boolean = false) : Suggestion {
        override val key: String get() = "agent:$name"
    }

    data class Skill(val id: String, val name: String, val description: String?, override val recent: Boolean = false) : Suggestion {
        override val key: String get() = "skill:$id"
    }

    data class Session(val id: String, val title: String, val updatedAt: Long, override val recent: Boolean = false) : Suggestion {
        override val key: String get() = "session:$id"
    }

    data class Slash(val name: String, val description: UiText?) : Suggestion {
        override val key: String get() = "cmd:$name"
    }
}

/** Catalog names for [ref]; raw IDs when the model is not in the catalog (e.g. disabled). */
fun List<ModelInfo>.labelFor(ref: ModelRef): ModelLabel =
    firstOrNull { it.ref.key == ref.key }?.let { ModelLabel(it.name, it.providerName) }
        ?: ModelLabel(ref.id, ref.providerId)

/** The outcome of reading files from a picker, the pasteboard or the keyboard. */
sealed interface AttachmentReadResult {
    /**
     * The files that could be read; [skipped] ones could not be read and were left out. [images]
     * open full screen, optimized, before they join the composer. [unsupported] names the files left
     * out because the model would not see them, [pagesOnly] the web archives reduced to their page.
     */
    data class Success(
        val attachments: List<PromptAttachment>,
        val skipped: Int = 0,
        val images: List<PickedImage> = emptyList(),
        val unsupported: List<String> = emptyList(),
        val pagesOnly: List<String> = emptyList(),
    ) : AttachmentReadResult

    /** Nothing could be read: the files were unsupported, unreadable or too large. */
    data object Failed : AttachmentReadResult

    /** A paste found no image on the clipboard. */
    data object NoImage : AttachmentReadResult

    /** The camera permission was refused, so no photo was taken. */
    data object CameraDenied : AttachmentReadResult
}

/** Folds one entry per offered file, null for one that could not be read, into a result. */
fun List<PromptAttachment?>.toReadResult(): AttachmentReadResult {
    val attachments = filterNotNull()
    val skipped = size - attachments.size
    return if (attachments.isEmpty()) AttachmentReadResult.Failed else AttachmentReadResult.Success(attachments, skipped)
}

sealed interface ChatEvent {
    data class ExportSheet(val open: Boolean) : ChatEvent
    data class SelectExportFormat(val format: TranscriptFormat) : ChatEvent
    data class Export(val save: Boolean) : ChatEvent
    data object ExportFailed : ChatEvent
    data object ExportReady : ChatEvent
    data object ExportCancelled : ChatEvent
    data class ExportFileProgress(val completed: Long, val total: Long) : ChatEvent

    /** "Hide all" on the list at [row]; what is offered in its place leaves after [offerMs], 0 offers nothing. */
    data class HideSources(val row: String, val offerMs: Long) : ChatEvent
    data class HideSourcesEverywhere(val offerMs: Long) : ChatEvent

    /** Instead of hiding this chat's: hides, in every chat, the lists with only GitHub links. */
    data class HideGitHubOnlySources(val offerMs: Long) : ChatEvent

    /** Takes back the last of the three. */
    data object UndoHideSources : ChatEvent

    /** From the chat menu, for this chat only. */
    data class ShowSources(val shown: Boolean) : ChatEvent
    data class SetMuted(val muted: Boolean, val untilFinished: Boolean = false) : ChatEvent

    /** Archives the session or restores it from the archive. */
    data class SetArchived(val archived: Boolean) : ChatEvent

    /** Starts a fresh chat in the same folder, like /new, without consuming the draft. */
    data object NewSession : ChatEvent

    /** Runs the existing /undo behavior. */
    data object Undo : ChatEvent
    data class Visible(val visible: Boolean) : ChatEvent
    data class RunningSheet(val open: Boolean) : ChatEvent
    data object RefreshRunning : ChatEvent
    data class StopCommand(val id: String) : ChatEvent
    data object ConfirmStopCommand : ChatEvent
    data object DismissStopCommand : ChatEvent

    /** Interrupts one subagent's child session; this session keeps running. */
    data class StopAgent(val sessionId: String) : ChatEvent
    data object ConfirmStopAgent : ChatEvent
    data object DismissStopAgent : ChatEvent

    /** Stops every running item of [target]; always asks for confirmation first. */
    data class StopAll(val target: StopAllTarget) : ChatEvent {
        constructor(group: RunningGroup) : this(StopAllTarget.Group(group))
    }
    data object ConfirmStopAll : ChatEvent
    data object DismissStopAll : ChatEvent

    /** Opens the list of a running chip above the composer; null closes it. */
    data class ShowRunningList(val group: RunningGroup?) : ChatEvent

    /** Opens one running item of the chips in its sheet. */
    data class ShowRunningItem(val group: RunningGroup, val id: String) : ChatEvent
    data object CloseRunningItem : ChatEvent
    data object Retry : ChatEvent
    data class DraftChanged(val text: String) : ChatEvent

    /** "Ask" on selected transcript text: a quote line in the composer, ready for the question. */
    data class Quote(val text: String) : ChatEvent
    data class DeliveryChanged(val delivery: PromptDelivery) : ChatEvent
    data object Send : ChatEvent
    data class BtwMode(val selected: Boolean) : ChatEvent
    data class BtwOpen(val open: Boolean) : ChatEvent
    data class BtwQuestion(val text: String) : ChatEvent
    data object AskBtw : ChatEvent

    /** Discards the side question and its answer. */
    data object DismissBtw : ChatEvent
    data object Stop : ChatEvent

    /** Moves the running shell command or subagent to the background (TUI ctrl+b). */
    data object MoveToBackground : ChatEvent

    /** Summarizes the history to free context (`/compact`). */
    data object Compact : ChatEvent

    /** Opens a subagent's child session. */
    data class OpenSession(val sessionId: String) : ChatEvent

    /** Opens a file of the server read-only; [path] is absolute or relative to the session folder. */
    data class OpenFile(val path: String, val content: String? = null, val name: String? = null) : ChatEvent
    data object BrowseFiles : ChatEvent

    /** Replaces this chat with a neighbor in the session list (swipe); only with [ChatSwipe.SwitchChats]. */
    data class SwitchSession(val sessionId: String) : ChatEvent

    /** Opens "search in chat", empty, and reads the older history it searches. */
    data object OpenSearch : ChatEvent

    /** Opens the gallery of the session's images, videos, audio, documents and links. */
    data object OpenMedia : ChatEvent

    /** Scrolls the transcript to message [messageId] (its tool call [callId], when set), reading older pages up to it. */
    data class ShowSource(val messageId: String, val callId: String? = null) : ChatEvent

    /** The typed query; the matches are recomputed and the newest one shown. */
    data class SearchQuery(val query: String) : ChatEvent

    /** The next older match, wrapping around to the newest. */
    data object SearchNext : ChatEvent

    /** The match before the shown one, wrapping around to the oldest. */
    data object SearchPrevious : ChatEvent

    /** Closes the search: no query, no matches; the scroll position and the shown match's folds stay. */
    data object CloseSearch : ChatEvent

    /** Opens or closes the sheet listing every match ([ChatSearchState.list]). */
    data class SearchList(val open: Boolean) : ChatEvent

    /** A match picked in the list of matches: the list closes and the transcript shows it. */
    data class SelectSearchMatch(val match: ChatSearchMatch) : ChatEvent

    /** The search field took the keyboard; it does not ask again (a theme change recreates the screen). */
    data object SearchFocused : ChatEvent

    /**
     * The chat is on screen again, maybe in the other layout (folding a phone switches between the
     * phone and the two-pane screen, each with its own chat state): take up the search left there.
     */
    data object RestoreSearch : ChatEvent

    /** The user scrolled near the oldest loaded message. */
    data object LoadOlder : ChatEvent

    /** Opens or closes the index of every prompt ([ChatState.promptIndex]). */
    data class PromptIndex(val open: Boolean) : ChatEvent

    /** Brings the prompt [messageId] to the top of the transcript, loading older pages up to it first. */
    data class JumpToPrompt(val messageId: String) : ChatEvent

    /**
     * Brings the last prompt before the row [beforeRow] to the top of the transcript (null: before
     * the end), loading older pages until one is found or the history starts.
     */
    data class PreviousPrompt(val beforeRow: String?) : ChatEvent

    /** The transcript scrolled; null once back at the bottom. */
    data class ScrollMoved(val anchor: ScrollMemory.Anchor?) : ChatEvent

    /** Flips a row relative to its default expansion. */
    data class Toggle(val key: String) : ChatEvent

    /** Sets a group's expansion regardless of its default or live follow. */
    data class SetGroupExpanded(val key: String, val expanded: Boolean) : ChatEvent
    data class SelectAgent(val agent: String) : ChatEvent
    data class ModelSheet(val open: Boolean) : ChatEvent
    data class SelectModel(val model: ModelRef) : ChatEvent

    /** Reasoning level of the current model; null is its default. */
    data class SelectVariant(val variant: String?) : ChatEvent

    /** Stars or unstars [model] in the picker, on this server. */
    data class ToggleFavoriteModel(val model: ModelRef) : ChatEvent
    data class ReplyPermission(val requestId: String, val decision: PermissionDecision) : ChatEvent

    /** Folds a permission card into a bar or opens it again; nothing is sent to the server. */
    data class CollapsePermission(val requestId: String, val collapsed: Boolean) : ChatEvent
    data object Back : ChatEvent

    /** Files read from the system pickers, ready to send. */
    data class AddAttachments(val attachments: List<PromptAttachment>) : ChatEvent

    /** The outcome of a read from a picker, the pasteboard or the keyboard. */
    data class ReadAttachments(val result: AttachmentReadResult) : ChatEvent

    /** Removes an upload of the composer, or an image being picked. */
    data class RemoveAttachment(val uri: String) : ChatEvent

    /** Opens an image of the composer full screen, with its quality, caption and order. */
    data class PreviewAttachment(val uri: String) : ChatEvent

    data object CloseAttachmentPreview : ChatEvent

    /** Adds the images being picked (see [ChatState.pickedImages]) to the composer as they are now. */
    data object AddPickedImages : ChatEvent

    data object DiscardPickedImages : ChatEvent

    /** Switches a picked image, being picked or in the composer, to another of its prepared [quality]; others keep theirs. */
    data class AttachmentQuality(val uri: String, val quality: ImageQuality) : ChatEvent

    /** Moves an image being picked, or an upload of the composer, [by] places. */
    data class MoveAttachment(val uri: String, val by: Int) : ChatEvent

    /** Sets the caption of an image being picked or of an upload of the composer; blank removes it. */
    data class CaptionAttachment(val uri: String, val caption: String) : ChatEvent

    /** Opens the attachment menu with this chat's recent images, or closes it. */
    data class AttachMenuOpen(val open: Boolean) : ChatEvent

    /** Attaches again the [index]th image of the earlier prompt [messageId]. */
    data class AttachRecent(val messageId: String, val index: Int) : ChatEvent

    /** Opens an image being picked, or an image of the composer, in the image editor. */
    data class EditAttachment(val uri: String) : ChatEvent

    /** Closes the image editor; the image stays as it was. */
    data object CloseImageEditor : ChatEvent

    /**
     * Replaces the image [originalUri] with its [edited] copy, in the quality it had when the copy
     * has it, and adds the [notes] of its [markers] numbered markers to its caption.
     */
    data class SaveEditedImage(val originalUri: String, val edited: PickedImage, val markers: Int, val notes: String) : ChatEvent

    /** Opens the [index]th image of a sent prompt full screen. */
    data class OpenImage(val messageId: String, val index: Int) : ChatEvent

    /** Opens the [index]th image tool call [callId] of [messageId] returned full screen. */
    data class OpenToolImage(val messageId: String, val callId: String, val index: Int) : ChatEvent

    /** A card of a tool's image is on screen without its content: fetch the call's files. */
    data class LoadToolMedia(val messageId: String, val callId: String) : ChatEvent

    /** The viewer shows its [index]th image: fetched when the cache dropped it. */
    data class PreviewPage(val index: Int) : ChatEvent
    data object ClosePreview : ChatEvent

    /** A long press on an image of the transcript: starts image selection with it, or toggles it while selecting. */
    data class SelectImage(val image: ChatImageRef) : ChatEvent

    /** A tap on an image while selecting. */
    data class ToggleImage(val image: ChatImageRef) : ChatEvent

    /** Selects or deselects every image shown in the full-screen viewer. */
    data class SelectAllImages(val all: Boolean) : ChatEvent

    /** Selects or deselects only the images belonging to this transcript message. */
    data class SelectMessageImages(val messageId: String, val all: Boolean) : ChatEvent
    data object ExitImageSelection : ChatEvent

    /** Opens the viewer on every selectable image, at the one tapped last (or the first selected), keeping the selection. */
    data object ViewSelectedImages : ChatEvent

    /** Copies (exactly one) or shares the selected images; missing payloads are fetched first. */
    data class ExportSelectedImages(val mode: ImageExportMode) : ChatEvent

    /** The system took the images of [ChatEffect.ExportImages] ([ok]) or could not. */
    data class ImagesExported(val ok: Boolean) : ChatEvent
    data class PickSuggestion(val suggestion: Suggestion) : ChatEvent
    data class MentionFilterChanged(val filter: MentionKind?) : ChatEvent
    data class RemoveReference(val mention: String) : ChatEvent

    data class FormAnswerChanged(val key: String, val answer: FormAnswer?) : ChatEvent
    data object SubmitForm : ChatEvent
    data object DismissForm : ChatEvent

    /** Folds the question card into a bar or opens it again; nothing is sent to the server. */
    data class CollapseForm(val formId: String, val collapsed: Boolean) : ChatEvent

    /** Undo [messageId] and everything after it; its text returns to the composer. */
    data class Revert(val messageId: String) : ChatEvent
    data object RestoreRevert : ChatEvent

    /** Copies history before [messageId] with that prompt as draft; null copies the whole chat, like /fork. */
    data class Fork(val messageId: String? = null) : ChatEvent

    data object OpenChanges : ChatEvent

    /** The header line was tapped: opens the folder or the session changes (setting). */
    data class MoveWorktree(val directory: String) : ChatEvent
    data object OpenMcps : ChatEvent

    /** Pins the session to the top of the session list, or unpins it. */
    data class SetPinned(val pinned: Boolean) : ChatEvent

    /** Opens the rename dialog for this chat. */
    data object RequestRename : ChatEvent
    data class ConfirmRename(val title: String) : ChatEvent

    /** Opens the delete confirmation for this chat. */
    data object RequestDelete : ChatEvent
    data object ConfirmDelete : ChatEvent
    data object DismissDialog : ChatEvent

    data object OpenProviders : ChatEvent

    /** The server rejected the saved credentials: opens the sign-in for this server. */
    data object SignInAgain : ChatEvent
    data object ProvidersConnected : ChatEvent
    data object CloseMcps : ChatEvent
    data object RefreshMcps : ChatEvent
    data class SetMcpConnected(val name: String, val connected: Boolean) : ChatEvent
    data object OpenTerminal : ChatEvent
    data object CloseChanges : ChatEvent

    /** Shows another range in the open changes sheet, or reloads the current one. */
    data class LoadChanges(val scope: ChangesScope) : ChatEvent

    /** A tap on line [index] of [path]'s diff: selects it, extends the selection to it, or clears it. */
    data class SelectDiffLine(val path: String, val index: Int) : ChatEvent
    data object ClearDiffSelection : ChatEvent

    /** Opens the comment editor on the selected lines. */
    data object CommentOnSelection : ChatEvent
    data class EditReviewNote(val id: String) : ChatEvent
    data class ReviewCommentChanged(val text: String) : ChatEvent
    data object SaveReviewNote : ChatEvent
    data object CloseReviewEditor : ChatEvent
    data class RemoveReviewNote(val id: String) : ChatEvent

    /** Opens or closes the list of every review comment. */
    data class ReviewSheet(val open: Boolean) : ChatEvent

    /** Adds every review comment to the message box as a card; nothing is sent. */
    data object AddReviewToDraft : ChatEvent

    /** Takes the review card out of the message box; its comments go back to the review list. */
    data object RemoveReviewFromDraft : ChatEvent

    /** Delivers a queued prompt at the next step instead of after the current work. */
    data class SteerQueued(val id: String) : ChatEvent

    /** Takes a queued prompt back into the composer. */
    data class EditQueued(val id: String) : ChatEvent
    data class RemoveQueued(val id: String) : ChatEvent

    /** Opens the actions of a waiting prompt shown in the transcript; null closes them. */
    data class QueuedActionsFor(val id: String?) : ChatEvent

    /** Takes a waiting prompt out of the inbox and asks it as a `/btw` side question instead. */
    data class AskQueuedAside(val id: String) : ChatEvent
}

sealed interface ChatEffect {
    data class ExportTranscript(val file: TranscriptFile, val save: Boolean) : ChatEffect
    data object OpenProviders : ChatEffect
    data object SignInAgain : ChatEffect
    data class ShowMessage(val message: UiText) : ChatEffect

    /** Hands the original bytes of [images] to the clipboard or the share sheet. */
    data class ExportImages(val images: List<PreviewImage>, val mode: ImageExportMode) : ChatEffect

    /** Offers Undo after archiving or restoring the session. */
    data class ShowArchiveUndo(val archived: Boolean) : ChatEffect
    data object NavigateBack : ChatEffect
    data object PromptSent : ChatEffect

    /**
     * A message reached the server with the hide keyboard setting on, or Undo restored a prompt
     * with the open keyboard setting off: the message box lets go of the keyboard.
     */
    data object HideKeyboard : ChatEffect
    data object BtwSent : ChatEffect
    data class OpenSession(val sessionId: String) : ChatEffect
    data class SwitchSession(val sessionId: String) : ChatEffect
    data class OpenTerminal(val directory: String) : ChatEffect
    data class OpenFile(val file: ViewedFile) : ChatEffect
    data class BrowseFiles(val directory: String) : ChatEffect

    /** Opens the media gallery of the session. */
    data object OpenMedia : ChatEffect
}
