package io.github.beppe2880.opencodemobile.feature.chat

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.DraftRepository
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.ImageAttachment
import io.github.beppe2880.opencodemobile.core.domain.ImageQuality
import io.github.beppe2880.opencodemobile.core.domain.InMemorySourcesVisibility
import io.github.beppe2880.opencodemobile.core.domain.McpRepository
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.MutedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.NoticeKind
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.PinnedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.PromptReference
import io.github.beppe2880.opencodemobile.core.domain.PromptSummary
import io.github.beppe2880.opencodemobile.core.domain.QueuedPrompt
import io.github.beppe2880.opencodemobile.core.domain.RecentMentionRepository
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.RunningCommand
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.RunningWorkLoader
import io.github.beppe2880.opencodemobile.core.domain.SelectionApply
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.ServerSessionState
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionExportProgress
import io.github.beppe2880.opencodemobile.core.domain.SessionExportStage
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionStateRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ShareRepository
import io.github.beppe2880.opencodemobile.core.domain.SourcesOfferTime
import io.github.beppe2880.opencodemobile.core.domain.SourcesVisibilityRepository
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import io.github.beppe2880.opencodemobile.core.domain.TranscriptReducer
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.VcsBranch
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.domain.following
import io.github.beppe2880.opencodemobile.core.domain.initialAnswers
import io.github.beppe2880.opencodemobile.core.domain.isComplete
import io.github.beppe2880.opencodemobile.core.domain.isFresh
import io.github.beppe2880.opencodemobile.core.domain.reply
import io.github.beppe2880.opencodemobile.core.domain.runningCounts
import io.github.beppe2880.opencodemobile.core.domain.shellOwners
import io.github.beppe2880.opencodemobile.core.domain.valueOrNull
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.components.selectablePrimary
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_models_gone
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_camera_denied
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attachment_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attachment_page_only
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attachment_unsupported
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attachments_limit
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_btw_text_only
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_export_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_export_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_skipped
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nothing_to_redo
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nothing_to_undo
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_paste_no_image
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queued_aside_busy
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_agents_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_commands_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_session_deleted
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_move_queued
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_source_missing
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_sent_as_text
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.PluralStringResource
import kotlin.time.Clock
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** Reads of the model list while a server that just started has none, and the wait before each. */
private const val MODELS_ATTEMPTS = 10
private const val MODELS_RETRY_MS = 1_500L

class ChatViewModel(
    private val sessionId: String,
    private val sessions: SessionRepository,
    private val chat: ChatRepository,
    private val catalog: CatalogRepository,
    private val events: EventRepository,
    private val settings: SettingsRepository,
    private val drafts: DraftRepository,
    private val images: ImageMemory,
    private val scroll: ScrollMemory,
    private val mcps: McpRepository,
    private val recents: RecentModelRepository,
    private val vcs: VcsRepository,
    private val shares: ShareRepository,
    private val pins: PinnedSessionRepository,
    private val mutes: MutedSessionRepository,
    private val unreadStore: UnreadSessionRepository,
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val btwMemory: BtwMemory,
    internal val serverId: String = "",
    private val recentChats: RecentChats = RecentChats(),
    /**
     * What every screen knows about the sessions of the server: what the list, the notification
     * monitor or an event learned shows here at once, and what this chat learns shows there.
     */
    private val live: SessionStateRepository = SessionStateRepository.Detached,
    private val exportDispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** Where "search in chat" scans the history, off the main thread. */
    private val searchDispatcher: CoroutineDispatcher = Dispatchers.Default,
    mentionRecents: RecentMentionRepository = RecentMentionRepository.InMemory(),
    /** The review comments of each chat, kept for the whole app run. */
    private val reviews: DiffReviewMemory = DiffReviewMemory(),
    private val sourcesVisibility: SourcesVisibilityRepository = InMemorySourcesVisibility(),
    /** A draft before session creation uses the same composer events, without loading or storing a chat. */
    private val draftOnly: Boolean = false,
) : BaseViewModel<ChatState, ChatEvent, ChatEffect>(
    ChatState(
        sessionId = sessionId,
        onThisDevice = serverId == ThisDevice.SERVER_ID,
        savedScroll = scroll.get(serverId, sessionId),
        btw = btwMemory.get(serverId, sessionId),
        review = reviews.get(serverId, sessionId),
        reviewDraft = reviews.attached(serverId, sessionId),
        initialCounts = live.observe(serverId).value.runningCounts(sessionId, clock()),
        // Known from the connection: a running tool's time is right before running work is first read.
        clockOffsetMs = chat.serverClockOffsetMs(),
    ),
) {

    private var messages: List<Message> = emptyList()
    private var sourcesOfferJob: Job? = null

    /** What this chat had chosen before its sources were hidden, for Undo. */
    private var sourcesBefore: Boolean? = null

    /** The stored transcript or the server's was shown: until then [messages] only holds what live events brought. */
    private var transcriptLoaded = false

    /** [messages] as the server last confirmed them, while nothing changed them since. */
    private var confirmed: List<Message>? = null

    /**
     * Prompts delivered by event since this chat opened, oldest first. A transcript asked for before
     * one arrived may lack it, or be the stored one when the fetch is skipped: see [deliveredSince].
     */
    private val delivered = mutableListOf<String>()

    /** Reloads asked for ([scheduleReload]) and the last of them the server answered. */
    private var reloadsAsked = 0
    private var reloadsAnswered = 0

    /**
     * The rows this chat showed at its end when it was last left ([RecentChats]), on screen
     * until the stored transcript is read; null once that is shown, or when nothing was kept.
     */
    private var preview: RecentChat? = null

    private var tryDiskPreview = !recentChats.contains(serverId, sessionId)

    /** The server answered that the session is not as [preview] left it: it is not kept for another visit. */
    private var previewOutdated = false

    /** The rows of [preview] on screen: all of them, or those before a prompt undone elsewhere. */
    private var previewRows: List<ChatItem> = emptyList()

    /** Model names of the last visit, for the footers until the catalog is read. */
    private var keptLabels: Map<String, ModelLabel> = emptyMap()

    /** The rows of [messages]; a streamed delta only builds those of the open turn again. */
    private val chatItems = ChatItemsMemo()
    private var showReasoning: Boolean = settings.settings.value.showReasoning
    private var groupActivity: Boolean = settings.settings.value.groupActivity
    private var groupThoughts: Boolean = settings.settings.value.groupThoughts
    private var reloadJob: Job? = null
    private var olderJob: Job? = null

    /**
     * Searches the transcript for "search in chat", keeping its work between searches; null while
     * the search is closed, so closing it frees everything the search kept.
     */
    private var searchEngine: ChatSearchEngine? = null

    /** The history the search read with its own pager and the transcript does not show: a light index. */
    private var searchHistory: ChatSearchHistory? = null

    /** Where the search's own reading of the history is ([ChatRepository.historyPage]). */
    private var searchPager: ChatSearchPager? = null

    /** [searchHistory] is read by a search and added to by [readHistory], one at a time. */
    private val historyLock = Mutex()

    /** Loads the transcript's older pages up to the match the user stepped to. */
    private var jumpJob: Job? = null

    /** Loads the transcript's older pages up to the prompt the user moved to. */
    private var promptJob: Job? = null

    /** Reads the prompts of the open index from the server; cancelled when the index closes. */
    private var promptIndexJob: Job? = null

    /** The prompts the server listed for the open index, oldest first. */
    private var serverPrompts: List<PromptSummary> = emptyList()

    /** Loads the transcript's older pages up to the message "Show in chat" of the media gallery asked for. */
    private var sourceJob: Job? = null

    /** Opens the list of matches once the index is read; cancelled when the list closes first. */
    private var listJob: Job? = null

    /** The running search; the next one waits for it to end, as [searchEngine] is not thread-safe. */
    private var scanJob: Job? = null

    /** The history changed while [scanJob] ran: it searches once more when done. */
    private var rescan = false

    /** A search that takes up another layout's ([ChatEvent.RestoreSearch]) shows this match first. */
    private var restoredMatch: ChatSearchMatch? = null

    /** Reads the history with the search's own pager, without showing it, while "search in chat" is open. */
    private var historyJob: Job? = null

    /** One older page of the transcript is fetched at a time, on scroll or for a match. */
    private val olderLock = Mutex()

    /** The rows [locations] were computed for. */
    private var locationsOf: List<ChatItem>? = null
    private var locations: Map<SearchTarget, SearchLocation> = emptyMap()

    /** The cached history ended before the first sync; the sync may start the cache over. */
    private var olderEndedBeforeSync = false

    /** Fetches of the open viewer's missing images, by message or tool call. */
    private val previewJobs = mutableMapOf<String, Job>()

    /** Where each image of the open viewer comes from, in the same order. */
    private var previewSources: List<PreviewSource> = emptyList()

    /** The image last added to the selection, where the selection viewer opens. */
    private var lastSelectedImage: ChatImageRef? = null
    private var workPoll: Job? = null
    private var workVisible = false
    private var workJob: Job? = null
    private var workEventJob: Job? = null
    private val runningWork = RunningWorkLoader(sessions, chat)
    private val commandStops = mutableMapOf<String, Job>()
    private val agentStops = mutableMapOf<String, Job>()
    private var confirmStop: Boolean = settings.settings.value.confirmStopCommand

    /** Messages whose images were requested in this chat; a failure is retried on reopen. */
    private val imageRequests = HashSet<String>()

    /**
     * Images of prompts sent from here, by the server id of the prompt, shown in its place until
     * the server's copy has its own: it may come without them for a while ([withSentImages]).
     */
    private val sentImages = HashMap<String, List<ImageAttachment>>()

    /** Tool calls whose files were requested in this chat ([ToolMedia.fetchKey]). */
    private val toolMediaRequests = HashSet<String>()
    private var suggestJob: Job? = null
    private val mentions = MentionSource(catalog, sessions, mentionRecents, clock)
    private var changesJob: Job? = null
    private var openChangesJob: Job? = null
    private var queueJob: Job? = null
    private var mcpJob: Job? = null
    private var branchJob: Job? = null
    private var changedJob: Job? = null
    private var catalogJob: Job? = null
    private var modelsJob: Job? = null

    /** The server answered with the models shown; false while they are the ones saved on this device. */
    private var modelsConfirmed = false
    private var locationRevision = 0
    private val changingMcps = mutableSetOf<String>()

    /** Models of the most recently updated sessions, across every project. */
    private var recentFromSessions: List<ModelRef> = emptyList()

    /** The session's agent and model as the server last reported them. */
    private var sessionAgent: String? = null
    private var sessionModel: ModelRef? = null

    /**
     * Picked in the composer but not sent to the server yet ([SelectionApply.NextMessage]):
     * applied right before the next prompt. Null when it matches the session.
     */
    private var pendingAgent: String? = null
    private var pendingModel: ModelRef? = null

    /** [pendingModel] was picked by the user rather than taken from the picked agent's configuration. */
    private var modelPicked = false
    private var selectionApply: SelectionApply = settings.settings.value.selectionApply

    /** Completed compactions when `/compact` was requested; null when none is pending. */
    private var compactRequestedWith: Int? = null

    /** Keys of [BackgroundableWork] already sent to the background, so the hint hides at once. */
    private val movedToBackground = mutableSetOf<String>()

    /** What running shell tools have printed so far, by call id, and the jobs reading it. */
    private val liveOutput = HashMap<String, String>()
    private val liveJobs = HashMap<String, Job>()

    /** Shell of each followed tool, by call id: kept across reloads, which drop it from the metadata. */
    private val toolShells = HashMap<String, String>()
    private var liveOutputIntervalMs: Long = settings.settings.value.liveOutputIntervalMs

    private var headerLine: ChatHeaderLine = settings.settings.value.chatHeaderLine

    // Keep the existing persisted preference; the branch header itself now opens worktrees.
    private var defaultDiffScope: ChangesScope = settings.settings.value.headerOpens

    /** The header line shows the branch and the changed files, which are then kept up to date. */
    private val vcsInHeader: Boolean get() = headerLine != ChatHeaderLine.Folder

    /** Whether the project is in a repository; null until known. */
    private var inRepository: Boolean? = null
    private var branch: VcsBranch? = null
    private var changedFiles: Int = 0

    /** What a message sent while the agent works does until this chat chooses (setting). */
    private var defaultDelivery = PromptDelivery.Steer

    /** Shell readers and the reads that follow a step wait on it, so a hidden chat makes no such requests. */
    private val chatVisible = MutableStateFlow(true)

    /** First message of a staged revert; it and everything after are hidden. */
    private var revertMessageId: String? = null

    /** What the undo of [revertMessageId] did to the message box, taken back by [restoreRevert]. */
    private var undoneComposer: UndoneComposer? = null
    private var localIds = 0

    /** Commands the server took: it stores their own text, so the typed one is never found in the transcript. */
    private val acceptedCommands = mutableSetOf<String>()

    /** The session's idle and viewed watermarks as last loaded; the viewed one is reported once. */
    private var sessionIdleAt: Long? = null
    private var sessionViewedAt: Long? = null
    private var reportedViewedAt: Long? = null

    /** A turn ended while the chat was hidden: its idle watermark is read when the chat shows again. */
    private var idleUnread = false

    /** What the shared state last said of this session, so only its changes are taken. */
    private var liveSession: Session? = null
    private var liveRunning: Boolean? = null
    private var livePermissions: List<PermissionRequest>? = null
    private var liveForms: List<Form>? = null
    private var liveWork: Tracked<RunningWork> = Tracked.Unknown
    private var liveUnassigned: List<RunningCommand> = emptyList()

    /** This chat read what runs under it at least once: from then on the shared state only changes it. */
    private var workRead = false

    /** This chat read the session's permission requests or forms at least once. */
    private var requestsRead = false
    private var provisionalJob: Job? = null

    /** A delete was started here: the server's deleted event must not add a message. */
    private var deleteRequested = false

    /** The chat already left after deletion: the REST result and the event leave only once. */
    private var sessionDeleted = false

    init {
        if (draftOnly) {
            updateState { it.withSettings(settings.settings.value).copy(loading = false) }
            viewModelScope.launch { settings.settings.collect { s -> updateState { it.withSettings(s) } } }
        } else {
            observeSession()
        }
    }

    private var lastPrefill = ""

    /** The message on its way to a new chat, out of the box until the chat opens or the start fails. */
    private var startingDraft: ChatState? = null

    /** Keeps the box of a draft in step with its page; [starting] while its message becomes a chat. */
    internal fun prepareDraft(directory: String, commands: List<Command>, prefill: String, starting: Boolean) {
        check(draftOnly)
        updateState { it.copy(directory = directory, commands = commands) }
        if (starting) {
            if (startingDraft != null) return
            startingDraft = currentState
            updateState { it.copy(attachments = emptyList(), references = emptyList()) }
            onEvent(ChatEvent.DraftChanged(""))
            return
        }
        startingDraft?.let { held ->
            startingDraft = null
            val text = listOf(held.draft, currentState.draft).filter { it.isNotBlank() }.joinToString("\n\n")
            updateState {
                it.copy(
                    draft = text,
                    attachments = (held.attachments + it.attachments).distinctBy { file -> file.uri },
                    references = (held.references + it.references).distinctBy { reference -> reference.mention },
                )
            }
        }
        // Only into an empty box: what was typed is never replaced.
        val text = if (prefill != lastPrefill) currentState.draft.ifBlank { prefill } else currentState.draft
        lastPrefill = prefill
        onEvent(ChatEvent.DraftChanged(text))
    }

    /** The chat takes over the confirmed draft exactly once, including local and server commands. */
    fun sendFirst(prompt: FirstPrompt) {
        check(!draftOnly)
        val builtin = Completions.Builtin.of(Completions.slash(prompt.text.trim())?.name)
        // The new session already exists.
        if (builtin == Completions.Builtin.New) return
        val files = if (builtin != null || Completions.shell(prompt.text) != null) emptyList() else prompt.attachments
        updateState {
            it.copy(draft = prompt.text, attachments = files, references = prompt.references, commands = prompt.commands)
        }
        send()
    }

    private fun observeSession() {
        viewModelScope.launch {
            combine(settings.settings, sourcesVisibility.ignoredOffers) { s, ignored -> s.sourcesOfferTime.millis(ignored) }
                .collect { ms -> updateState { it.copy(sourcesOfferMs = ms) } }
        }
        viewModelScope.launch {
            sourcesVisibility.chats.collect { chats -> updateState { it.copy(sourcesHere = chats[sessionId]) } }
        }
        viewModelScope.launch {
            mutes.muted.collect { ids -> updateState { it.copy(muted = sessionId in ids) } }
        }
        // Header from the session list, so the title shows before anything loads.
        val known = sessions.cached(sessionId)
        known?.let { s ->
            revertMessageId = s.revertMessageId
            updateState { it.copy(title = s.title, directory = s.directory, projectId = s.projectId, archived = s.archivedAt != null) }
            sessionSelection(s.agent, s.model)
        }
        showPreview(recentChats.open(serverId, sessionId), known)
        known?.let { s -> viewModelScope.launch { showSavedModels(s.directory) } }
        drafts.load(sessionId).takeIf { it.isNotEmpty() }?.let { text -> updateState { it.copy(draft = text) } }
        updateState { it.copy(previousSession = neighbor(-1), nextSession = neighbor(+1), pinned = sessionId in pins.pinned()) }
        viewModelScope.launch {
            // Also pinned or unpinned from the session list while this chat is open beside it.
            pins.changes.collect { updateState { it.copy(pinned = sessionId in pins.pinned()) } }
        }
        viewModelScope.launch {
            val supported = sessions.archiveSupported()
            updateState { it.copy(archiveSupported = supported) }
        }
        viewModelScope.launch {
            // Every change of the composer text (typing, send, revert, picked mention) is kept.
            state.map { it.draft }.distinctUntilChanged().collect { drafts.save(sessionId, it) }
        }
        viewModelScope.launch {
            btwMemory.observe(serverId, sessionId).collect { btw -> updateState { it.copy(btw = btw) } }
        }
        viewModelScope.launch {
            // Also written by this chat in the other layout (phone or two-pane).
            reviews.observe(serverId, sessionId).collect { notes -> updateState { it.copy(review = notes) } }
        }
        viewModelScope.launch {
            reviews.observeAttached(serverId, sessionId).collect { notes -> updateState { it.copy(reviewDraft = notes) } }
        }
        viewModelScope.launch {
            settings.settings.collect { s ->
                showReasoning = s.showReasoning
                liveOutputIntervalMs = s.liveOutputIntervalMs
                groupActivity = s.groupActivity
                groupThoughts = s.groupThoughts
                selectionApply = s.selectionApply
                confirmStop = s.confirmStopCommand
                val vcsTurnedOn = s.chatHeaderLine != ChatHeaderLine.Folder && !vcsInHeader
                headerLine = s.chatHeaderLine
                defaultDiffScope = s.headerOpens
                if (vcsTurnedOn) refreshBranch()
                updateState { it.withSettings(s) }
                if (s.sendWhileBusy != defaultDelivery) {
                    defaultDelivery = s.sendWhileBusy
                    updateState { it.copy(delivery = s.sendWhileBusy) }
                }
                updateState { it.copy(recentModels = recentModels()) }
                rebuild()
            }
        }
        viewModelScope.launch { events.connection.collect { c -> updateState { it.copy(connection = c) } } }
        viewModelScope.launch {
            // Content shared from another app and sent to this chat: into the composer, to edit and send.
            shares.pending.filter { it?.sessionId == sessionId }.collect {
                val shared = shares.take(sessionId) ?: return@collect
                updateState { s ->
                    s.copy(
                        draft = listOf(s.draft, shared.text).filter { it.isNotBlank() }.joinToString("\n\n"),
                        attachments = (s.attachments + shared.attachments).distinctBy { it.uri },
                    )
                }
            }
        }
        viewModelScope.launch { events.events.collect(::onServerEvent) }
        viewModelScope.launch { live.observe(serverId).collect(::onLiveState) }
        loadAll()
    }

    /** Hides sources through the settings, from the offer that followed hiding those of this chat. */
    private fun hideSources(hidden: HiddenSources, offerMs: Long, change: (AppSettings) -> AppSettings) {
        val offer = currentState.sourcesOffer ?: return
        viewModelScope.launch {
            settings.update(change)
            // This chat follows the settings again, so turning them back on shows its sources too.
            sourcesVisibility.set(sessionId, null)
        }
        offerSources(offer.copy(hidden = hidden), offerMs)
    }

    private fun offerSources(offer: SourcesOffer?, forMs: Long) {
        sourcesOfferJob?.cancel()
        val shown = offer?.takeIf { forMs > 0 }
        updateState { it.copy(sourcesOffer = shown) }
        if (shown == null) return
        sourcesOfferJob = viewModelScope.launch {
            delay(forMs)
            updateState { it.copy(sourcesOffer = null) }
            // Left unused: with the automatic time the next ones get shorter.
            val automatic = settings.settings.value.sourcesOfferTime == SourcesOfferTime.Automatic
            if (automatic && shown.hidden == HiddenSources.ThisChat) sourcesVisibility.offerIgnored()
        }
    }

    override fun onEvent(event: ChatEvent) {
        when (event) {
            is ChatEvent.ExportSheet -> updateState { it.copy(exportOpen = event.open) }
            is ChatEvent.SelectExportFormat -> if (!currentState.exporting) updateState { it.copy(exportFormat = event.format) }
            is ChatEvent.Export -> exportSession(event.save)
            ChatEvent.ExportReady -> updateState { it.copy(exporting = false, exportOpen = false) }
            ChatEvent.ExportCancelled -> updateState { it.copy(exporting = false) }
            is ChatEvent.ExportFileProgress -> if (currentState.exporting) {
                val fraction = SessionExportProgress(SessionExportStage.Preparing, event.completed, event.total).fraction
                updateState { it.copy(exportPhase = ExportPhase.PreparingFile, exportFraction = fraction) }
            }
            ChatEvent.ExportFailed -> {
                updateState { it.copy(exporting = false) }
                sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_export_failed)))
            }
            is ChatEvent.HideSources -> {
                sourcesBefore = currentState.sourcesHere
                sourcesVisibility.set(sessionId, false)
                offerSources(SourcesOffer(event.row, HiddenSources.ThisChat), event.offerMs)
            }
            is ChatEvent.HideSourcesEverywhere -> hideSources(HiddenSources.Everywhere, event.offerMs) { it.copy(replySources = false) }
            is ChatEvent.HideGitHubOnlySources -> hideSources(HiddenSources.GitHubOnly, event.offerMs) { it.copy(gitHubOnlySources = false) }
            ChatEvent.UndoHideSources -> currentState.sourcesOffer?.let { offer ->
                viewModelScope.launch {
                    when (offer.hidden) {
                        HiddenSources.ThisChat -> Unit
                        HiddenSources.GitHubOnly -> settings.update { it.copy(gitHubOnlySources = true) }
                        HiddenSources.Everywhere -> settings.update { it.copy(replySources = true) }
                    }
                    sourcesVisibility.set(sessionId, sourcesBefore)
                }
                offerSources(null, 0)
            }
            is ChatEvent.ShowSources -> {
                // Follows the settings again when they already give what was asked.
                val asSettings = with(currentState) { if (event.shown) sourcesByDefault && gitHubOnlySources else !sourcesByDefault }
                sourcesVisibility.set(sessionId, event.shown.takeIf { !asSettings })
                offerSources(null, 0)
            }
            is ChatEvent.SetMuted -> {
                if (!event.untilFinished || (currentState.running && currentState.connection == ConnectionState.Connected)) {
                    mutes.setMuted(sessionId, event.muted, if (event.untilFinished) sessionIdleAt ?: 0 else null)
                }
            }
            ChatEvent.NewSession -> if (currentState.menuReady) newSession(currentState.draft)
            ChatEvent.Undo -> if (currentState.historyReady) undo()
            is ChatEvent.Visible -> {
                workVisible = event.visible
                if (event.visible) {
                    // Coming back reads everything again: the wait before dimming starts over.
                    provisionalJob?.cancel()
                    provisionalJob = null
                    if (currentState.workProvisional) updateState { it.copy(workProvisional = false) }
                    showProvisional((liveWork as? Tracked.Known)?.stale == true)
                }
                restartRunningPoll()
            }
            is ChatEvent.RunningSheet -> {
                updateState { it.copy(workOpen = event.open) }
                restartRunningPoll()
            }
            ChatEvent.RefreshRunning -> refreshRunning()
            is ChatEvent.StopCommand -> if (confirmStop) {
                updateState { it.copy(confirmingStop = event.id) }
            } else {
                stopCommands(listOf(event.id))
            }
            ChatEvent.ConfirmStopCommand -> {
                val id = currentState.confirmingStop
                updateState { it.copy(confirmingStop = null) }
                if (id != null) stopCommands(listOf(id))
            }
            ChatEvent.DismissStopCommand -> updateState { it.copy(confirmingStop = null) }
            is ChatEvent.StopAgent -> if (confirmStop) {
                updateState { it.copy(confirmingStopAgent = event.sessionId) }
            } else {
                stopAgents(listOf(event.sessionId))
            }
            ChatEvent.ConfirmStopAgent -> {
                val id = currentState.confirmingStopAgent
                updateState { it.copy(confirmingStopAgent = null) }
                if (id != null) stopAgents(listOf(id))
            }
            ChatEvent.DismissStopAgent -> updateState { it.copy(confirmingStopAgent = null) }
            is ChatEvent.StopAll -> updateState { it.copy(confirmingStopAll = event.target) }
            ChatEvent.ConfirmStopAll -> {
                val groups = when (val target = currentState.confirmingStopAll) {
                    is StopAllTarget.Group -> listOf(target.group)
                    StopAllTarget.Everything -> RunningGroup.entries
                    null -> emptyList()
                }
                updateState { it.copy(confirmingStopAll = null) }
                val work = currentState.work
                // Only commands proven to belong to this session; unassigned ones keep their own Stop.
                if (RunningGroup.Commands in groups) stopCommands(work.commands.map { it.id })
                if (RunningGroup.Agents in groups) stopAgents(work.agents.map { it.session.id })
            }
            ChatEvent.DismissStopAll -> updateState { it.copy(confirmingStopAll = null) }
            is ChatEvent.ShowRunningList -> {
                updateState { s -> s.copy(runningPanel = if (s.runningChips) event.group?.let { RunningPanel(it) } else null) }
                restartRunningPoll()
            }
            is ChatEvent.ShowRunningItem -> {
                val entry = currentState.runningEntry(event.group, event.id) ?: return
                updateState { it.copy(workOpen = false, runningPanel = RunningPanel(event.group, entry)) }
                restartRunningPoll()
            }
            ChatEvent.CloseRunningItem -> {
                updateState { it.copy(runningPanel = null) }
                restartRunningPoll()
            }
            ChatEvent.Retry -> loadAll()
            is ChatEvent.DraftChanged -> {
                // A reference whose `@` text was deleted is no longer sent, so its chip goes too.
                updateState { it.copy(draft = event.text, references = it.references.filter { r -> event.text.contains(r.mention) }) }
                updateSuggestions(event.text)
            }
            is ChatEvent.Quote -> {
                val draft = withQuote(currentState.draft, event.text)
                if (draft != currentState.draft) {
                    updateState { it.copy(draft = draft, composerFocus = it.composerFocus + 1) }
                    updateSuggestions(draft)
                }
            }
            is ChatEvent.DeliveryChanged -> updateState { it.copy(delivery = event.delivery) }
            ChatEvent.Send -> send()
            is ChatEvent.BtwMode -> updateState { it.copy(btwMode = event.selected) }
            is ChatEvent.BtwOpen -> {
                // Closing a side question that was never asked or typed leaves nothing behind.
                if (!event.open && currentState.btw == BtwState()) {
                    dismissBtw()
                } else {
                    updateState { it.copy(btwOpen = event.open) }
                }
            }
            ChatEvent.DismissBtw -> dismissBtw()
            is ChatEvent.BtwQuestion -> {
                btwMemory.put(serverId, sessionId, BtwState(question = event.text))
                updateState { it.copy(btw = btwMemory.get(serverId, sessionId)) }
            }
            ChatEvent.AskBtw -> askBtw(currentState.btw?.question.orEmpty())
            ChatEvent.Stop -> stop()
            ChatEvent.MoveToBackground -> moveToBackground()
            ChatEvent.Compact -> compact()
            is ChatEvent.OpenSession -> {
                // Otherwise the running list is still open on return, and the first Back only closes it.
                updateState { it.copy(workOpen = false, runningPanel = null) }
                sendEffect(ChatEffect.OpenSession(event.sessionId))
            }
            is ChatEvent.OpenFile -> sendEffect(ChatEffect.OpenFile(ViewedFile(currentState.directory, event.path, event.content, event.name)))
            ChatEvent.BrowseFiles -> currentState.directory.takeIf { it.isNotBlank() }?.let { sendEffect(ChatEffect.BrowseFiles(it)) }
            is ChatEvent.SwitchSession -> if (currentState.swipe == ChatSwipe.SwitchChats) sendEffect(ChatEffect.SwitchSession(event.sessionId))
            ChatEvent.LoadOlder -> loadOlder()
            is ChatEvent.PromptIndex -> promptIndex(event.open)
            is ChatEvent.JumpToPrompt -> jumpToPrompt(event.messageId)
            is ChatEvent.PreviousPrompt -> previousPrompt(event.beforeRow)
            ChatEvent.OpenSearch -> openSearch()
            ChatEvent.OpenMedia -> sendEffect(ChatEffect.OpenMedia)
            is ChatEvent.ShowSource -> showSource(event.messageId, event.callId)
            is ChatEvent.SearchQuery -> searchQuery(event.query)
            ChatEvent.SearchNext -> moveSearch(1)
            ChatEvent.SearchPrevious -> moveSearch(-1)
            ChatEvent.CloseSearch -> closeSearch()
            is ChatEvent.SearchList -> searchList(event.open)
            is ChatEvent.SelectSearchMatch -> selectSearchMatch(event.match)
            ChatEvent.SearchFocused -> updateState { it.copy(search = it.search?.copy(focus = false)) }
            ChatEvent.RestoreSearch -> restoreSearch()
            // Not part of the state: only read back when the chat opens again.
            is ChatEvent.ScrollMoved -> scroll.put(serverId, sessionId, event.anchor)
            is ChatEvent.Toggle -> updateState {
                // A fold the search opened closes on its first tap, whatever it was before.
                if (event.key in it.searchOpened) {
                    it.copy(searchOpened = it.searchOpened - event.key)
                } else {
                    it.copy(toggled = if (event.key in it.toggled) it.toggled - event.key else it.toggled + event.key)
                }
            }
            is ChatEvent.SetGroupExpanded -> updateState {
                it.copy(groupExpansion = it.groupExpansion + (event.key to event.expanded), searchOpened = it.searchOpened - event.key)
            }
            is ChatEvent.SelectAgent -> selectAgent(event.agent)
            is ChatEvent.ModelSheet -> updateState {
                it.copy(modelSheetOpen = event.open, favoriteModels = if (event.open) recents.favorites() else it.favoriteModels)
            }
            is ChatEvent.SelectModel -> selectModel(event.model)
            is ChatEvent.SelectVariant -> selectVariant(event.variant)
            is ChatEvent.ToggleFavoriteModel -> {
                recents.setFavorite(event.model, currentState.favoriteModels.none { it.key == event.model.key })
                updateState { it.copy(favoriteModels = recents.favorites()) }
            }
            is ChatEvent.ReplyPermission -> reply(event.requestId, event.decision)
            is ChatEvent.CollapsePermission -> updateState { s ->
                s.copy(toggledPermissions = s.toggledPermissions.toggle(event.requestId, event.collapsed != s.permissionsCollapsedByDefault))
            }
            ChatEvent.Back -> sendEffect(ChatEffect.NavigateBack)
            is ChatEvent.AddAttachments -> addAttachments(event.attachments)
            is ChatEvent.ReadAttachments -> when (val result = event.result) {
                is AttachmentReadResult.Success -> {
                    if (result.skipped > 0) {
                        sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_attachment_failed)))
                    }
                    if (result.unsupported.isNotEmpty()) {
                        sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_attachment_unsupported, listOf(result.unsupported.joinToString()))))
                    }
                    if (result.pagesOnly.isNotEmpty()) {
                        sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_attachment_page_only, listOf(result.pagesOnly.joinToString()))))
                    }
                    addAttachments(result.attachments)
                    // Picked images open full screen, in the quality chosen in Settings, before they join the composer.
                    val images = result.images.map { image ->
                        val quality = settings.settings.value.imageQuality.takeIf { it in image.variants } ?: ImageQuality.Optimized
                        image.attachment(quality) to ComposerImage(image, quality)
                    }
                    pickImages(images.map { it.first }, images.associate { (attachment, image) -> attachment.uri to image })
                }
                AttachmentReadResult.CameraDenied -> sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.attach_camera_denied)))
                AttachmentReadResult.Failed -> sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_attachment_failed)))
                AttachmentReadResult.NoImage -> sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_paste_no_image)))
            }
            is ChatEvent.RemoveAttachment -> removeAttachment(event.uri)
            is ChatEvent.PreviewAttachment -> updateState { s ->
                if (s.uploads.any { it.uri == event.uri && it.isImage }) s.copy(attachmentPreview = event.uri) else s
            }
            ChatEvent.CloseAttachmentPreview -> updateState { it.copy(attachmentPreview = null) }
            ChatEvent.AddPickedImages -> {
                val picked = currentState.pickedImages
                updateState { it.copy(pickedImages = emptyList()) }
                addAttachments(picked)
            }
            ChatEvent.DiscardPickedImages -> updateState { s ->
                val attached = s.attachments.mapTo(HashSet()) { it.uri }
                val discarded = s.pickedImages.map { it.uri }.filterNot { it in attached }
                s.copy(pickedImages = emptyList(), composerImages = s.composerImages - discarded.toSet())
            }
            is ChatEvent.AttachmentQuality -> changeQuality(event.uri, event.quality)
            is ChatEvent.MoveAttachment -> updateState { s -> s.inListOf(event.uri) { it.moveUpload(event.uri, event.by) } }
            // Kept as typed, so the preview's field keeps its spaces; trimmed when sent.
            is ChatEvent.CaptionAttachment -> updateState { s ->
                val caption = event.caption.takeIf { it.isNotBlank() }
                s.inListOf(event.uri) { list -> list.map { if (it.uri == event.uri) it.copy(caption = caption) else it } }
            }
            is ChatEvent.AttachMenuOpen -> updateState { it.copy(attachMenu = if (event.open) AttachMenu(recentImages()) else null) }
            is ChatEvent.AttachRecent -> attachRecent(event.messageId, event.index)
            is ChatEvent.EditAttachment -> editAttachment(event.uri)
            ChatEvent.CloseImageEditor -> updateState { it.copy(imageEditor = null) }
            is ChatEvent.SaveEditedImage -> saveEditedImage(event)
            is ChatEvent.OpenImage -> openImage(event.messageId, event.index)
            is ChatEvent.OpenToolImage -> openToolImage(event.messageId, event.callId, event.index)
            is ChatEvent.LoadToolMedia -> loadToolMedia(event.messageId, event.callId)
            is ChatEvent.PreviewPage -> showPreviewPage(event.index)
            ChatEvent.ClosePreview -> closePreview()
            is ChatEvent.SelectImage ->
                if (currentState.imageSelection == null) {
                    lastSelectedImage = event.image
                    updateState { it.copy(imageSelection = setOf(event.image)) }
                } else {
                    toggleImage(event.image)
                }
            is ChatEvent.ToggleImage -> toggleImage(event.image)
            is ChatEvent.SelectAllImages -> updateState { s ->
                val viewerImages = s.preview?.selectable ?: return@updateState s
                s.selectImageGroup(viewerImages, event.all)
            }
            is ChatEvent.SelectMessageImages -> updateState { s ->
                s.selectImageGroup(selectableImages(s.items).filter { it.messageId == event.messageId }, event.all)
            }
            ChatEvent.ExitImageSelection -> updateState { it.copy(imageSelection = null) }
            ChatEvent.ViewSelectedImages -> viewSelectedImages()
            is ChatEvent.ExportSelectedImages -> exportSelectedImages(event.mode)
            is ChatEvent.ImagesExported -> {
                updateState { it.copy(exportingImages = false, imageSelection = if (event.ok) null else it.imageSelection) }
                // Done with the selection: a viewer opened on it closes with it.
                if (event.ok && currentState.preview?.selectable != null) closePreview()
                if (!event.ok) sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_image_export_failed)))
            }
            is ChatEvent.PickSuggestion -> pickSuggestion(event.suggestion)
            is ChatEvent.MentionFilterChanged -> {
                updateState { it.copy(mentionMenu = it.mentionMenu?.copy(filter = event.filter)) }
                updateSuggestions(currentState.draft)
            }
            is ChatEvent.RemoveReference -> updateState { s -> s.copy(references = s.references.filterNot { it.mention == event.mention }) }
            is ChatEvent.FormAnswerChanged -> updateState { s ->
                s.copy(formAnswers = if (event.answer == null) s.formAnswers - event.key else s.formAnswers + (event.key to event.answer))
            }
            ChatEvent.SubmitForm -> submitForm()
            ChatEvent.DismissForm -> dismissForm()
            is ChatEvent.CollapseForm -> updateState { s ->
                s.copy(toggledForms = s.toggledForms.toggle(event.formId, event.collapsed != s.questionsCollapsedByDefault))
            }
            is ChatEvent.Revert -> revert(event.messageId)
            ChatEvent.RestoreRevert -> restoreRevert()
            is ChatEvent.Fork -> fork(event.messageId)
            ChatEvent.OpenChanges -> {
                val openScope = currentState.changes?.scope
                if (openScope == null && defaultDiffScope == ChangesScope.Folder && inRepository == null && currentState.directory.isNotEmpty()) {
                    // The folder-only header does not probe Git until Diff is opened.
                    refreshBranch(force = true, openPreferredDiff = true)
                } else {
                    loadChanges(openScope ?: preferredDiffScope())
                    if (inRepository == null) refreshBranch(force = true)
                }
            }
            is ChatEvent.MoveWorktree -> moveWorktree(event.directory)
            is ChatEvent.SetPinned -> {
                pins.setPinned(sessionId, event.pinned)
                updateState { it.copy(pinned = sessionId in pins.pinned()) }
            }
            ChatEvent.RequestRename -> updateState { it.copy(renaming = true) }
            is ChatEvent.ConfirmRename -> rename(event.title)
            is ChatEvent.SetArchived -> setArchived(event.archived)
            ChatEvent.RequestDelete -> updateState { it.copy(deleting = true) }
            ChatEvent.ConfirmDelete -> delete()
            ChatEvent.DismissDialog -> updateState { it.copy(renaming = false, deleting = false) }
            ChatEvent.OpenProviders -> if (currentState.directory.isNotEmpty()) sendEffect(ChatEffect.OpenProviders)
            ChatEvent.SignInAgain -> sendEffect(ChatEffect.SignInAgain)
            ChatEvent.ProvidersConnected -> {
                viewModelScope.launch {
                    val directory = currentState.directory
                    catalog.models(directory).onSuccess { models -> if (directory == currentState.directory) showModels(models) }
                }
            }
            ChatEvent.OpenMcps -> {
                updateState { it.copy(mcps = it.mcps ?: McpPanel(changing = changingMcps.toSet())) }
                refreshMcps()
            }
            ChatEvent.RefreshMcps -> refreshMcps()
            ChatEvent.CloseMcps -> {
                mcpJob?.cancel()
                updateState { it.copy(mcps = null) }
            }
            is ChatEvent.SetMcpConnected -> setMcpConnected(event.name, event.connected)
            ChatEvent.OpenTerminal -> currentState.directory.takeIf { it.isNotEmpty() }?.let { sendEffect(ChatEffect.OpenTerminal(it)) }
            ChatEvent.CloseChanges -> {
                changesJob?.cancel()
                updateState { it.copy(changes = null, diffSelection = null) }
            }
            is ChatEvent.LoadChanges -> loadChanges(event.scope)
            is ChatEvent.SelectDiffLine -> updateState { it.selectDiffLine(event.path, event.index) }
            ChatEvent.ClearDiffSelection -> updateState { it.copy(diffSelection = null) }
            ChatEvent.CommentOnSelection -> updateState { it.commentOnSelection() }
            is ChatEvent.EditReviewNote -> updateState { s ->
                val note = s.review.firstOrNull { it.id == event.id } ?: return@updateState s
                s.copy(reviewEditor = ReviewEditor(note.id, note.path, note.scope, note.lines, note.comment))
            }
            is ChatEvent.ReviewCommentChanged -> updateState { s -> s.copy(reviewEditor = s.reviewEditor?.copy(comment = event.text)) }
            ChatEvent.SaveReviewNote -> saveReviewNote()
            ChatEvent.CloseReviewEditor -> updateState { it.copy(reviewEditor = null) }
            is ChatEvent.RemoveReviewNote -> {
                val notes = reviews.update(serverId, sessionId) { notes -> notes.filterNot { it.id == event.id } }
                updateState { s ->
                    s.copy(review = notes, reviewEditor = s.reviewEditor?.takeUnless { it.noteId == event.id })
                }
            }
            is ChatEvent.ReviewSheet -> updateState { it.copy(reviewOpen = event.open) }
            ChatEvent.AddReviewToDraft -> addReviewToDraft()
            ChatEvent.RemoveReviewFromDraft -> {
                val back = reviews.attached(serverId, sessionId)
                reviews.updateAttached(serverId, sessionId) { emptyList() }
                val notes = reviews.update(serverId, sessionId) { back + it }
                updateState { it.copy(reviewDraft = emptyList(), review = notes) }
            }
            is ChatEvent.SteerQueued -> steerQueued(event.id)
            is ChatEvent.EditQueued -> editQueued(event.id)
            is ChatEvent.RemoveQueued -> removeQueued(event.id)
            is ChatEvent.QueuedActionsFor -> updateState { it.copy(queuedActions = event.id?.let(::queuedActions)) }
            is ChatEvent.AskQueuedAside -> askQueuedAside(event.id)
        }
    }

    /**
     * Adds attachments from any source. The merge and the cap run inside one [updateState], so
     * two reads arriving together cannot both start from the same snapshot and drop a file.
     * Mentions are files the prompt references, not uploads: they never count.
     */
    private fun addAttachments(attachments: List<PromptAttachment>) {
        var overflow = false
        updateState { s ->
            val merged = (s.attachments + attachments).distinctBy { it.uri }
            val uploads = merged.filter { it.mention == null }
            val kept = merged.filter { it.mention != null } + uploads.take(AttachmentLimits.MAX_PICKED)
            overflow = uploads.size > AttachmentLimits.MAX_PICKED
            s.copy(attachments = kept)
        }
        if (overflow) {
            sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_attachments_limit, listOf(AttachmentLimits.MAX_PICKED))))
        }
    }

    /** Picked [images] open full screen, after any already there; [encodings] keeps their other qualities. */
    private fun pickImages(images: List<PromptAttachment>, encodings: Map<String, ComposerImage> = emptyMap()) {
        if (images.isEmpty()) return
        updateState { s ->
            s.copy(
                attachMenu = null,
                pickedImages = (s.pickedImages + images).distinctBy { it.uri },
                composerImages = s.composerImages + encodings.filterKeys { it !in s.composerImages },
            )
        }
    }

    /** [change] applied to the list holding [uri]: the images being picked or the composer's attachments. */
    private fun ChatState.inListOf(uri: String, change: (List<PromptAttachment>) -> List<PromptAttachment>): ChatState =
        if (pickedImages.any { it.uri == uri }) copy(pickedImages = change(pickedImages)) else copy(attachments = change(attachments))

    /** Removes an image being picked or an upload with its other encodings; the preview moves to another image or closes. */
    private fun removeAttachment(uri: String) = updateState { s ->
        val left = s.inListOf(uri) { list -> list.filterNot { it.uri == uri } }
        val preview = s.attachmentPreview?.takeIf { it != uri }
            ?: s.attachmentPreview?.let { left.uploads.firstOrNull { it.isImage }?.uri }
        val used = left.attachments.any { it.uri == uri } || left.pickedImages.any { it.uri == uri }
        left.copy(composerImages = if (used) s.composerImages else s.composerImages - uri, attachmentPreview = preview)
    }

    /** Swaps a picked image for its encoding at [quality], in place and with its caption. */
    private fun changeQuality(uri: String, quality: ImageQuality) = updateState { s ->
        val picked = s.composerImages[uri]?.takeIf { it.quality != quality && it.available(quality) } ?: return@updateState s
        val current = (s.pickedImages + s.attachments).firstOrNull { it.uri == uri } ?: return@updateState s
        val swapped = picked.image.attachment(quality, current.caption)
        // Another image already sends these bytes: leave both as they are.
        if (swapped.uri != uri && (s.pickedImages + s.attachments).any { it.uri == swapped.uri }) return@updateState s
        s.inListOf(uri) { list -> list.map { if (it.uri == uri) swapped else it } }.copy(
            composerImages = s.composerImages - uri + (swapped.uri to picked.copy(quality = quality)),
            attachmentPreview = if (s.attachmentPreview == uri) swapped.uri else s.attachmentPreview,
        )
    }

    /**
     * Opens an image being picked, or in the composer, in the editor, from its best encoding. New
     * markers are numbered after those already drawn into it.
     */
    private fun editAttachment(uri: String) {
        val state = currentState
        val attachment = (state.pickedImages + state.attachments).firstOrNull { it.uri == uri && it.mention == null && it.isImage } ?: return
        val picked = state.composerImages[uri]
        val request = ImageEditorRequest(attachment, firstMarker = (picked?.markers ?: 0) + 1, source = picked?.image?.variant(ImageQuality.Original))
        updateState { it.copy(imageEditor = request) }
    }

    /**
     * Puts the edited copy in place of the original, in the quality the original had when the copy
     * has it, and adds the marker instructions to its caption, where they can still be changed.
     */
    private fun saveEditedImage(event: ChatEvent.SaveEditedImage) = updateState { s ->
        val uri = event.originalUri
        val original = (s.pickedImages + s.attachments).firstOrNull { it.uri == uri } ?: return@updateState s.copy(imageEditor = null)
        val before = s.composerImages[uri]
        val edited = ComposerImage(
            event.edited,
            quality = before?.quality?.takeIf { it in event.edited.variants } ?: ImageQuality.Optimized,
            markers = (before?.markers ?: 0) + event.markers,
        )
        val caption = listOfNotNull(original.caption?.trimEnd(), event.notes).filter { it.isNotBlank() }.joinToString("\n").takeIf { it.isNotEmpty() }
        val replacement = event.edited.attachment(edited.quality, caption)
        s.inListOf(uri) { list -> list.map { if (it.uri == uri) replacement else it }.distinctBy { it.uri } }.copy(
            composerImages = s.composerImages - uri + (replacement.uri to edited),
            attachmentPreview = if (s.attachmentPreview == uri) replacement.uri else s.attachmentPreview,
            imageEditor = null,
        )
    }

    /** Images of this chat's earlier prompts, newest first, that are not attached already. */
    private fun recentImages(): List<RecentImage> {
        val attached = currentState.attachments.mapTo(HashSet()) { it.uri }
        return messages.asReversed().asSequence()
            .filterIsInstance<Message.User>()
            .filterNot { it.id.startsWith(LOCAL_PREFIX) }
            .flatMap { message ->
                withSentImages(message).images.withIndex().reversed().mapNotNull { (i, image) ->
                    val uri = image.dataUri ?: return@mapNotNull null
                    RecentImage(message.id, i, image.name ?: "image-${i + 1}", image.mime, uri)
                }
            }
            .filterNot { it.uri in attached }
            .distinctBy { it.uri }
            .take(MAX_RECENT_IMAGES)
            .toList()
    }

    /** Attaches an image sent before as it was sent; a payload the cache dropped is fetched again. */
    private fun attachRecent(messageId: String, index: Int) {
        val recent = currentState.attachMenu?.recents?.firstOrNull { it.messageId == messageId && it.index == index }
        updateState { it.copy(attachMenu = null) }
        val image = recent ?: return
        viewModelScope.launch {
            val uri = image.uri.takeUnless(CachedMedia::isCached)
                ?: (images.get(messageId) ?: chat.messageImages(sessionId, messageId).getOrNull())?.getOrNull(index)
            if (uri == null) {
                sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_attachment_failed)))
            } else {
                pickImages(listOf(PromptAttachment(uri = uri, name = image.name, mime = image.mime)))
            }
        }
    }

    private fun refreshRunning() {
        if (!workVisible || workJob?.isActive == true) return
        workJob = viewModelScope.launch {
            val root = sessions.get(sessionId).getOrElse {
                updateState { s -> s.copy(workLoading = false, workError = it.toUiText()) }
                return@launch
            }
            // Commands started by this transcript's tools are owned through the messages already in memory.
            val owners = shellOwners(sessionId, messages) + toolShells.values.associateWith { sessionId }
            // Every other screen attributes them the same way.
            live.noteShellOwners(serverId, owners)
            // Subagent titles and start times are read for the sheet and for the chips' lists.
            val details = currentState.workOpen || currentState.runningPanel != null
            runningWork.load(listOf(root), details = details, shellOwners = owners).fold(
                onSuccess = { snapshot ->
                    // The read took a while (transcripts of the subagents, for the sheet): a command that
                    // ended or started meanwhile is in the shared state, which also has every answer of this
                    // read. Only while it is confirmed: what it merely knew from before is older than this answer.
                    val shared = liveState()
                    val known = (shared?.workOf(shared.sessions[sessionId] ?: root) as? Tracked.Known)?.takeUnless { it.stale }
                    val loaded = snapshot.sessions[sessionId] ?: RunningWork()
                    val work = if (known != null && sessionId !in snapshot.errors) loaded.following(known.value) else loaded
                    val unassigned = if (known != null && shared != null) shared.unassignedIn(root.directory) else snapshot.unassigned
                    if (known != null) {
                        liveWork = known
                        liveUnassigned = unassigned
                        showProvisional(known.stale)
                    }
                    workRead = true
                    val offset = chat.serverClockOffsetMs()
                    // The item open in its sheet keeps its last output once it ended.
                    val ids = (work.commands + unassigned).map { it.id }.toSet() + listOfNotNull(currentState.runningPanel?.item?.id)
                    val newShells = work.commands.map { it.id } != currentState.work.commands.map { it.id }
                    updateState {
                        it.copy(
                            work = work,
                            clockOffsetMs = offset,
                            unassignedCommands = unassigned,
                            workLoading = false,
                            workError = snapshot.errors[sessionId]?.toUiText(),
                            workOutput = it.workOutput.filterKeys { id -> id in ids },
                            workOutputErrors = it.workOutputErrors.filterKeys { id -> id in ids },
                            runningPanel = it.runningPanel?.follow(work, clock() + offset, unassigned),
                        )
                    }
                    // Running tools whose shell id the transcript lost can follow these shells.
                    if (newShells) rebuild()
                    // Fetch output only for the open shell, whether session-owned or unassigned.
                    val open = currentState.runningPanel?.takeIf { it.endedAt == null }?.item?.takeIf { it.group == RunningGroup.Commands }
                    val command = open?.let { item -> (work.commands + unassigned).firstOrNull { it.id == item.id } }
                    if (command != null) {
                        chat.shellTail(command.directory, command.id).fold(
                            onSuccess = { output ->
                                updateState {
                                    it.copy(workOutput = it.workOutput + (command.id to output), workOutputErrors = it.workOutputErrors - command.id)
                                }
                            },
                            onFailure = { error ->
                                updateState {
                                    it.copy(workOutputErrors = it.workOutputErrors + (command.id to error.toUiText()))
                                }
                            },
                        )
                    }
                },
                onFailure = { error -> updateState { it.copy(workLoading = false, workError = error.toUiText()) } },
            )
        }
    }

    /**
     * Refreshes running work now, then while the chat is visible: often while an item's live
     * output is open, so it stays fresh, rarely otherwise, as events keep the summary current.
     */
    private fun restartRunningPoll() {
        workPoll?.cancel()
        workJob?.cancel()
        workEventJob?.cancel()
        workPoll = if (workVisible) {
            viewModelScope.launch {
                while (true) {
                    // Offline or unreachable a refresh only fails; reconnecting refreshes anyway.
                    if (events.connection.value == ConnectionState.Connected) refreshRunning()
                    val outputShown = currentState.runningPanel?.item != null
                    delay(if (outputShown) RUNNING_SHEET_POLL_MS else RUNNING_POLL_MS)
                }
            }
        } else {
            null
        }
    }

    /** Streaming tools send many events: one refresh per burst. */
    private fun requestRunningRefresh() {
        if (!workVisible || workEventJob?.isActive == true) return
        workEventJob = viewModelScope.launch {
            delay(RUNNING_EVENT_DEBOUNCE_MS)
            refreshRunning()
        }
    }

    /**
     * Stops the listed commands concurrently, skipping those already stopping. Stopped ones leave
     * the list at once, failed ones stay; then the list is refreshed.
     */
    private fun stopCommands(ids: List<String>) {
        val known = currentState.work.commands + currentState.unassignedCommands
        val targets = ids.distinct().mapNotNull { id -> known.firstOrNull { it.id == id } }.filter { commandStops[it.id]?.isActive != true }
        if (targets.isEmpty()) return
        val targetIds = targets.map { it.id }.toSet()
        updateState { it.copy(stoppingCommands = it.stoppingCommands + targetIds) }
        val job = viewModelScope.launch {
            try {
                val failures = stopConcurrently(targets, { it.id }) { chat.stopShell(it.directory, it.id) }
                val stopped = targetIds - failures.keys
                if (stopped.isNotEmpty()) {
                    workJob?.cancel()
                    updateState { s ->
                        s.copy(
                            work = s.work.copy(commands = s.work.commands.filterNot { it.id in stopped }),
                            unassignedCommands = s.unassignedCommands.filterNot { it.id in stopped },
                        )
                    }
                    refreshRunning()
                }
                reportStopFailures(failures.values, targets.size, Res.plurals.chat_running_stop_commands_failed)
            } finally {
                updateState { it.copy(stoppingCommands = it.stoppingCommands - targetIds) }
                targetIds.forEach { commandStops.remove(it) }
            }
        }
        targetIds.forEach { commandStops[it] = job }
    }

    /**
     * Interrupts the listed subagents' child sessions concurrently; never this session itself. A
     * subagent that only waits for its background commands has nothing to interrupt: those
     * commands are stopped instead.
     */
    private fun stopAgents(ids: List<String>) {
        val running = currentState.work.agents.associateBy { it.session.id }
        val targets = ids.distinct().filter { it != sessionId && it in running && agentStops[it]?.isActive != true }
        if (targets.isEmpty()) return
        val targetIds = targets.toSet()
        // Stop all may already be stopping them as commands.
        val shells = currentState.work.commands.filter { running[it.subagentId]?.waiting == true && commandStops[it.id]?.isActive != true }
        updateState { it.copy(stoppingAgents = it.stoppingAgents + targetIds) }
        val job = viewModelScope.launch {
            try {
                val failures = stopConcurrently(targets, { it }) { id ->
                    if (running[id]?.waiting != true) return@stopConcurrently chat.interrupt(id)
                    val own = shells.filter { it.subagentId == id }
                    stopConcurrently(own, {
                        it.id
                    }) { chat.stopShell(it.directory, it.id) }.values.firstOrNull()?.let { Result.failure(it) } ?: Result.success(Unit)
                }
                val stopped = targetIds - failures.keys
                if (stopped.isNotEmpty()) {
                    workJob?.cancel()
                    updateState { s ->
                        s.copy(
                            work = s.work.copy(
                                agents = s.work.agents.filterNot { it.session.id in stopped },
                                commands = s.work.commands.filterNot { it.subagentId in stopped && running[it.subagentId]?.waiting == true },
                            ),
                        )
                    }
                    refreshRunning()
                }
                reportStopFailures(failures.values, targets.size, Res.plurals.chat_running_stop_agents_failed)
            } finally {
                updateState { it.copy(stoppingAgents = it.stoppingAgents - targetIds) }
                targetIds.forEach { agentStops.remove(it) }
            }
        }
        targetIds.forEach { agentStops[it] = job }
    }

    /** Runs [stop] for every item at once; the failures by item id. */
    private suspend fun <T> stopConcurrently(items: List<T>, id: (T) -> String, stop: suspend (T) -> Result<Unit>): Map<String, Throwable> =
        coroutineScope {
            items.map { item -> async { id(item) to stop(item).exceptionOrNull() } }
                .awaitAll()
                .mapNotNull { (key, error) -> error?.let { key to it } }
                .toMap()
        }

    /** A single stop shows its error; several are counted in one message. */
    private fun reportStopFailures(failures: Collection<Throwable>, attempted: Int, counted: PluralStringResource) {
        when {
            failures.isEmpty() -> Unit
            attempted == 1 -> sendEffect(ChatEffect.ShowMessage(failures.first().toUiText()))
            else -> sendEffect(ChatEffect.ShowMessage(UiText.Plural(counted, failures.size, listOf(failures.size))))
        }
    }

    private fun loadAll() {
        val revision = locationRevision
        val deliveredBefore = delivered.size
        updateState { it.copy(loading = messages.isEmpty() && preview == null, error = null) }
        viewModelScope.launch {
            // The server is asked while the stored transcript is read: neither waits for the other.
            val session = async { sessions.get(sessionId).onSuccess(::revalidate) }
            val active = async { sessions.active() }
            val perms = async { chat.permissions(sessionId) }
            val pendingForms = async { chat.forms(sessionId) }
            if (!transcriptLoaded) {
                if (tryDiskPreview) {
                    tryDiskPreview = false
                    showDiskPreview()
                }
                showCached(deliveredBefore)
            }
            val asked = reloadsAsked
            // The session and its running state decide whether the transcript is read at all.
            val transcript = async {
                chat.messages(
                    sessionId,
                    updatedAt = session.await().getOrNull()?.updatedAt,
                    running = active.await().getOrNull()?.contains(sessionId),
                )
            }

            val sessionResult = session.await()
            val transcriptResult = transcript.await()
            val failure = sessionResult.exceptionOrNull() ?: transcriptResult.exceptionOrNull()
            if (failure != null) {
                // Rows of the last visit are not a transcript to stay on: without one, the error shows.
                if (!transcriptLoaded) dropPreview()
                updateState { it.copy(loading = false, error = if (messages.isEmpty()) failure.toUiText() else null) }
                if (messages.isNotEmpty()) sendEffect(ChatEffect.ShowMessage(failure.toUiText()))
                return@launch
            }
            val formsRead = pendingForms.await().getOrNull()
            val activeRead = active.await().getOrNull()
            val permissionsRead = perms.await().getOrNull()
            // Every answer is in. Each is as old as its request, and the transcript may have taken a while:
            // what the shared state knows by now (a rename, a request answered, a turn that ended) is not undone.
            val shared = liveState()
            val read = sessionResult.getOrThrow()
            val s = shared?.sessions?.get(sessionId) ?: read
            if (shared?.sessions?.get(sessionId) != null) liveSession = s
            revertMessageId = s.revertMessageId
            sessionIdleAt = listOfNotNull(sessionIdleAt, s.idleAt).maxOrNull()
            sessionViewedAt = listOfNotNull(sessionViewedAt, s.viewedAt).maxOrNull()
            val formList = currentOf(shared?.forms?.get(sessionId), formsRead)
            if (formList != null) {
                requestsRead = true
                liveForms = formList
                showForms(formList)
            }
            val server = transcriptResult.getOrThrow()
            keepSentImages(server)
            showServer(server, deliveredBefore)
            reloadsAnswered = maxOf(reloadsAnswered, asked)
            val lastAssistant = messages.lastOrNull { it is Message.Assistant } as? Message.Assistant
            val activeIds = currentOf(shared?.running, activeRead)
            val permissionList = currentOf(shared?.permissions?.get(sessionId), permissionsRead)
            if (permissionList != null) {
                requestsRead = true
                livePermissions = permissionList
            }
            if (activeIds != null) liveRunning = sessionId in activeIds
            if (locationRevision == revision) updateSessionLocation(s.directory, s.projectId)
            sessionSelection(s.agent ?: lastAssistant?.agent, s.model ?: lastAssistant?.model)
            updateState {
                it.copy(
                    title = s.title,
                    archived = s.archivedAt != null,
                    running = activeIds?.contains(sessionId) ?: it.running,
                    // Stop only asks the server to interrupt. If its ExecutionEnded was lost with
                    // the connection, a fresh server view must not leave the button disabled.
                    stopping = if (activeIds != null) false else it.stopping,
                    permissions = permissionList ?: it.permissions,
                    recentModels = recentModels(),
                    loading = false,
                    synced = true,
                    hasOlder = it.hasOlder || olderEndedBeforeSync,
                    error = null,
                )
            }
            olderEndedBeforeSync = false
            rebuild()
            // Steered prompts go after the transcript; an inbox event meanwhile cancels a stale read.
            refreshQueue()
            reportViewed()
            // `/mcps` can open the panel before the project directory is known.
            if (currentState.mcps?.servers == null && mcpJob?.isActive != true) refreshMcps()
            loadCatalog(currentState.directory)
            refreshBranch()
            prefetchNeighbors()
        }
    }

    /**
     * What to show of something this chat just [read]: what the shared state holds of it now, which
     * has the answer and everything that happened since. A value the shared state only pieced
     * together from events, never read and not confirmed, does not stand in for an answer.
     */
    private fun <T> currentOf(known: Tracked<T>?, read: T?): T? {
        val live = known as? Tracked.Known ?: return read
        return if (read != null || !live.stale) live.value else null
    }

    /**
     * Loads one older page above what is shown, when the user scrolls near the top. Loading
     * the whole history up front rebuilt the list once per page and made opening chats stutter.
     */
    private fun loadOlder() {
        // Before the sync, pages continue the cached transcript on screen; it does not wait for the sync.
        if (olderJob?.isActive == true || !currentState.hasOlder || (!currentState.synced && messages.isEmpty())) return
        olderJob = viewModelScope.launch { loadOlderPage() }
    }

    /**
     * Fetches the transcript's next older page and shows it; false when nothing was added because
     * the history is complete or the page failed.
     */
    private suspend fun loadOlderPage(): Boolean {
        updateState { it.copy(loadingOlder = true, olderFailed = false) }
        val page = olderLock.withLock { chat.olderMessages(sessionId) }
        val older = page.getOrNull()
        // A failed page is offered again with a retry row; null means the history is complete.
        val hasOlder = page.isFailure || older != null
        // A sync that starts the cache over has older history again.
        if (!hasOlder && !currentState.synced) olderEndedBeforeSync = true
        val known = messages.mapTo(HashSet()) { it.id }
        val added = older.orEmpty().filter { it.id !in known }
        if (added.isNotEmpty()) {
            val wasConfirmed = messages === confirmed
            messages = added + messages
            if (wasConfirmed) confirmed = messages
        }
        val revealsHead = hasOlder != currentState.hasOlder
        updateState { it.copy(loadingOlder = false, olderFailed = page.isFailure, hasOlder = hasOlder) }
        if (added.isNotEmpty() || revealsHead) rebuild()
        return hasOlder && page.isSuccess
    }

    /**
     * Opens the index of every prompt: the prompts the transcript holds show at once, then the
     * server lists them all, a page at a time from the newest, without loading the replies. When
     * it cannot, the index keeps the loaded prompts and says older ones may be missing.
     */
    private fun promptIndex(open: Boolean) {
        promptIndexJob?.cancel()
        promptIndexJob = null
        serverPrompts = emptyList()
        if (!open) {
            updateState { it.copy(promptIndex = null) }
            return
        }
        updateState { it.copy(promptIndex = PromptIndexState(entries = promptEntries())) }
        promptIndexJob = viewModelScope.launch {
            var cursor: String? = null
            var partial = false
            while (true) {
                val page = chat.promptPage(sessionId, cursor).getOrNull()
                if (page == null) {
                    partial = true
                    break
                }
                serverPrompts = page.prompts + serverPrompts
                cursor = page.next
                if (cursor == null) break
                updateState { s -> s.copy(promptIndex = s.promptIndex?.copy(entries = promptEntries())) }
            }
            updateState { s -> s.copy(promptIndex = s.promptIndex?.copy(entries = promptEntries(), loading = false, partial = partial)) }
        }
    }

    /** The prompts of the index: those the server listed and those of the transcript, without queued or undone ones. */
    private fun promptEntries(
        visible: List<Message> = visibleMessages(),
        queued: Set<String> = currentState.queued.mapTo(HashSet()) { it.id },
    ): List<PromptEntry> {
        val local = visible.filterIsInstance<Message.User>().filter { it.id !in queued }
        return mergePrompts(serverPrompts.filter { it.id !in queued }, local, revertMessageId)
    }

    /** Shows the prompt [id]: the index closes, the pages up to it join the transcript, and the transcript scrolls to it. */
    private fun jumpToPrompt(id: String) {
        promptJob?.cancel()
        promptJob = null
        if (currentState.promptIndex != null) promptIndex(open = false)
        if (messages.any { it.id == id }) {
            showPrompt(id)
            return
        }
        promptJob = viewModelScope.launch {
            while (messages.none { it.id == id } && currentState.hasOlder) {
                if (!loadOlderPage()) break
            }
            promptJob = null
            showPrompt(id)
        }
    }

    /**
     * Shows the last prompt before the row [beforeRow]: when none is loaded above it, older pages
     * load one at a time until one is, or the history starts.
     */
    private fun previousPrompt(beforeRow: String?) {
        promptJob?.cancel()
        promptJob = viewModelScope.launch {
            while (true) {
                val items = currentState.items
                val boundary = beforeRow?.let { key -> items.indexOfFirst { it.key == key } }?.takeIf { it >= 0 } ?: items.size
                val row = previousPromptRow(promptRows(items), boundary)
                if (row != null) {
                    promptJob = null
                    showPrompt(items[row].key)
                    return@launch
                }
                if (!currentState.hasOlder || !loadOlderPage()) break
            }
            promptJob = null
        }
    }

    private fun showPrompt(id: String) {
        if (currentState.items.none { it.key == id }) return
        updateState { it.copy(promptJump = PromptJump(id, (it.promptJump?.seq ?: 0) + 1)) }
    }

    /**
     * Scrolls to the row showing message [messageId] (its tool call [callId], when set), for the
     * media gallery: older pages load the usual way until it is in the transcript.
     */
    private fun showSource(messageId: String, callId: String?) {
        sourceJob?.cancel()
        sourceJob = viewModelScope.launch {
            while (messages.none { it.id == messageId } && currentState.hasOlder) {
                if (!loadOlderPage()) break
            }
            val row = sourceRow(currentState.items, messageId, callId)
            if (row == null) {
                sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.media_source_missing)))
            } else {
                updateState { it.copy(jump = TranscriptJump(row, (it.jump?.seq ?: 0) + 1)) }
            }
        }
    }

    /** Opens "search in chat" empty; its first query starts reading the history. */
    private fun openSearch(focus: Boolean = true) {
        if (currentState.search != null) return
        searchEngine = ChatSearchEngine()
        searchHistory = ChatSearchHistory()
        searchPager = ChatSearchPager()
        updateState { it.copy(search = ChatSearchState(focus = focus)) }
        rememberSearch()
    }

    /**
     * The typed query. The field shows it at once and every match of it is marked; the count and
     * the shown match follow from a search in the background, after a short pause in typing, that
     * a newer query cancels.
     */
    private fun searchQuery(query: String) {
        val search = currentState.search ?: return
        if (query == search.query) return
        val typed = searchNeedle(query).length >= MIN_QUERY
        updateState {
            it.copy(
                search = search.copy(
                    query = query,
                    matches = emptyList(),
                    current = 0,
                    capped = false,
                    shownRow = null,
                    rows = emptySet(),
                    searching = typed,
                    list = null,
                ),
            )
        }
        rememberSearch()
        if (!typed) {
            scanJob?.cancel()
            return
        }
        readHistoryIfNeeded()
        requestScan(query = true)
    }

    /** Starts reading the history with the search's pager, unless it is read or being read. */
    private fun readHistoryIfNeeded() {
        val pager = searchPager ?: return
        if (historyJob != null || pager.complete || (!currentState.hasOlder && !pager.started)) return
        historyJob = viewModelScope.launch { readHistory(pager) }
    }

    /**
     * Reads the history while the search is open, one page at a time from the newest, with the
     * search's own cursor: the transcript's paging stays where it is. Of each message the
     * transcript does not show only its texts and matches are kept ([ChatSearchHistory]), so the
     * count covers the whole chat without keeping or rendering it.
     */
    private suspend fun readHistory(pager: ChatSearchPager) {
        try {
            // Keep a page already in flight if the query is cleared, but pause before fetching the next one.
            while (currentState.search?.typed == true && searchPager === pager && !pager.complete) {
                val page = chat.historyPage(sessionId, pager.cursor).getOrNull() ?: break
                val needle = currentState.search?.let { searchNeedle(it.query) } ?: break
                val shown = messages.mapTo(HashSet()) { it.id }
                val directory = currentState.directory
                val reasoning = showReasoning
                val entries = withContext(searchDispatcher) {
                    page.messages.asReversed()
                        .filter { it.id !in shown }
                        .map { ChatSearchHistory.entry(it, needle, reasoning, directory) }
                }
                // Replaced meanwhile (closed, or read again for another query): the page is not this index's.
                if (searchPager !== pager) break
                val history = searchHistory ?: break
                historyLock.withLock { history.add(entries) }
                pager.advance(page.next)
                requestScan(query = false)
            }
        } finally {
            if (searchPager === pager) historyJob = null
        }
        // The count is final now.
        requestScan(query = false)
    }

    /**
     * Searches again: after [SEARCH_DEBOUNCE_MS] for a new [query], cancelling the search of the
     * one before; otherwise (a streamed update, a page of history) once the running search ends.
     */
    private fun requestScan(query: Boolean) {
        if (currentState.search?.typed != true) return
        if (!query && scanJob?.isActive == true) {
            rescan = true
            return
        }
        val previous = scanJob
        previous?.cancel()
        rescan = false
        scanJob = viewModelScope.launch {
            previous?.join()
            delay(if (query) SEARCH_DEBOUNCE_MS else SEARCH_REFRESH_MS)
            var newest = query
            do {
                rescan = false
                scan(newest)
                newest = false
            } while (rescan)
        }
    }

    /**
     * One search of the history: the messages on screen first, so the newest matches show before
     * the older history is counted, then everything. [newest]: a new query, which shows its
     * newest match; otherwise the shown match stays the same one.
     */
    private suspend fun scan(newest: Boolean) {
        val search = currentState.search ?: return
        val engine = searchEngine ?: return
        val history = searchHistory ?: return
        val needle = searchNeedle(search.query)
        if (needle.length < MIN_QUERY) return
        val queued = currentState.queued.mapTo(HashSet()) { it.id }
        val shown = visibleMessages().filterNot { it is Message.User && it.id in queued }
        val ids = messages.mapTo(HashSet()) { it.id }
        val directory = currentState.directory
        val reasoning = showReasoning
        var first = newest
        val hasHistory = historyLock.withLock { history.size > 0 }
        if (hasHistory && newest) {
            val result = withContext(searchDispatcher) { engine.search(shown, needle, reasoning, directory) }
            applyMatches(result, newest = true, done = false)
            first = false
        }
        val listOpen = search.list != null
        var indexed: Map<String, ChatSearchHistory.Entry>? = null
        val (result, stale) = withContext(searchDispatcher) {
            val live = engine.search(shown, needle, reasoning, directory)
            val older = historyLock.withLock {
                history.search(needle) { it !in ids }.also { if (listOpen) indexed = history.snapshot() }
            }
            if (older == null) {
                live to true
            } else {
                val room = MAX_SEARCH_MATCHES - live.matches.size
                val capped = live.capped || older.size > room
                ChatSearchResult(live.matches + older.take(room.coerceAtLeast(0)), capped) to false
            }
        }
        if (stale) {
            // The history kept only the matches of another query: it is read again for this one.
            historyJob?.cancel()
            historyJob = null
            searchHistory = ChatSearchHistory()
            searchPager = ChatSearchPager()
            readHistoryIfNeeded()
        }
        // Final once no page of history is being read (the start reached, or a page failed).
        applyMatches(result, newest = first, done = !stale && historyJob?.isActive != true, listHistory = indexed)
    }

    /**
     * Takes the matches of a search. A new query shows its newest match (or the one a restored
     * search had); otherwise the shown match stays the same one while the count changes around it.
     */
    private fun applyMatches(
        result: ChatSearchResult,
        newest: Boolean,
        done: Boolean,
        listHistory: Map<String, ChatSearchHistory.Entry>? = null,
    ) {
        val search = currentState.search ?: return
        val matches = result.matches
        val previous = search.shown
        val restored = restoredMatch?.let(matches::indexOf)?.takeIf { it >= 0 }
        // A restored match deep in the history is only found once its page is read.
        if (done || restored != null) restoredMatch = null
        val kept = if (newest || previous == null) -1 else matches.indexOf(previous)
        val current = restored ?: when {
            kept >= 0 -> kept
            newest || previous == null -> 0
            else -> search.current.coerceAtMost(matches.lastIndex).coerceAtLeast(0)
        }
        val searching = !done || historyJob?.isActive == true
        val list = search.list?.let { list -> listHistory?.let { list.refresh(searchedMessages(), it) } ?: list }
        updateState { it.copy(search = search.copy(matches = matches, current = current, capped = result.capped, searching = searching, list = list)) }
        // The first matches of a query are shown; later counts leave the view where it is.
        if (matches.isNotEmpty() && (newest || restored != null || previous == null)) {
            showMatch(current)
        } else {
            updateState { s -> s.copy(search = s.search?.let { withLocations(it, s.items) }) }
            rememberSearch()
        }
    }

    /** Shows the match [step] away from the shown one, wrapping around. */
    private fun moveSearch(step: Int) {
        val search = currentState.search ?: return
        val count = search.matches.size
        if (count == 0) return
        restoredMatch = null
        showMatch(((search.current + step) % count + count) % count)
    }

    /**
     * Shows the match at [index]: the pages up to its message join the transcript, its folds open
     * (and stay open while the search does, so the list does not shift while stepping) and the
     * transcript scrolls to it ([ChatSearchState.jump]).
     */
    private fun showMatch(index: Int) {
        val match = currentState.search?.matches?.getOrNull(index) ?: return
        jumpJob?.cancel()
        jumpJob = null
        if (messages.none { it.id == match.messageId }) {
            // Older than the transcript: its pages load the usual way, then it is shown.
            updateState { s -> s.copy(search = s.search?.copy(current = index)) }
            rememberSearch()
            jumpJob = viewModelScope.launch {
                while (messages.none { it.id == match.messageId } && currentState.hasOlder) {
                    if (!loadOlderPage()) break
                }
                jumpJob = null
                val at = currentState.search?.matches?.indexOf(match) ?: -1
                if (at >= 0 && messages.any { it.id == match.messageId }) showMatch(at)
            }
            return
        }
        val items = currentState.items
        val reveal = locate(items)[match.target]?.reveal.orEmpty()
        updateState { s ->
            val search = s.search ?: return@updateState s
            s.copy(search = withLocations(search.copy(current = index, jump = search.jump + 1), items), searchOpened = s.searchOpened + reveal)
        }
        rememberSearch()
    }

    /**
     * Opens or closes the list of every match; it opens only once something matched. Its rows come
     * from the transcript and from the index of the history ([ChatSearchHistory]), read under its lock.
     */
    private fun searchList(open: Boolean) {
        val search = currentState.search ?: return
        // A close also stops a list still being opened.
        if (!open) listJob?.cancel()
        if (open == (search.list != null) || (open && search.matches.isEmpty())) return
        listJob?.cancel()
        if (!open) {
            updateState { it.copy(search = it.search?.copy(list = null)) }
            return
        }
        val history = searchHistory ?: return
        val needle = searchNeedle(search.query)
        listJob = viewModelScope.launch {
            val indexed = historyLock.withLock { history.snapshot() }
            // The query changed or the search closed meanwhile: that list is not wanted any more.
            val current = currentState.search ?: return@launch
            if (searchNeedle(current.query) != needle || searchHistory !== history) return@launch
            val list = ChatSearchList(searchedMessages(), indexed, needle, showReasoning, currentState.directory)
            updateState { it.copy(search = it.search?.copy(list = list)) }
        }
    }

    /**
     * Shows a match picked in the list: the list closes, and the match is shown like a step to it,
     * its page of older history and its folds included.
     */
    private fun selectSearchMatch(match: ChatSearchMatch) {
        updateState { it.copy(search = it.search?.copy(list = null)) }
        val index = currentState.search?.matches?.indexOf(match) ?: -1
        if (index >= 0) showMatch(index)
    }

    /** The transcript's messages the search reads, by id; older ones are in [searchHistory]. */
    private fun searchedMessages(): Map<String, Message> = visibleMessages().associateBy { it.id }

    /** Closes the search; the folds of the shown match stay open, so what is on screen stays put. */
    private fun closeSearch() {
        scanJob?.cancel()
        historyJob?.cancel()
        historyJob = null
        jumpJob?.cancel()
        listJob?.cancel()
        jumpJob = null
        restoredMatch = null
        // Everything the search kept goes: the engine's texts, the index of the history, the pager.
        searchEngine = null
        searchHistory = null
        searchPager = null
        val shown = currentState.search?.shown
        val keep = shown?.let { locate(currentState.items)[it.target]?.reveal }.orEmpty()
        updateState { it.copy(search = null, searchOpened = keep) }
        rememberSearch()
    }

    /** Takes up the search the other layout of this chat left ([ScrollMemory.search]). */
    private fun restoreSearch() {
        val saved = scroll.search(serverId, sessionId)
        val search = currentState.search
        when {
            saved == null -> if (search != null) closeSearch()
            search != null && search.query == saved.query -> {
                val index = saved.shown?.let(search.matches::indexOf) ?: -1
                if (index >= 0 && index != search.current) showMatch(index)
            }
            else -> {
                openSearch(focus = false)
                restoredMatch = saved.shown
                searchQuery(saved.query)
            }
        }
    }

    private fun rememberSearch() {
        scroll.putSearch(serverId, sessionId, currentState.search?.let { ScrollMemory.Search(it.query, it.shown) })
    }

    /** Where each searchable text of [items] is shown, computed once per transcript. */
    private fun locate(items: List<ChatItem>): Map<SearchTarget, SearchLocation> {
        if (locationsOf !== items) {
            locations = searchLocations(items)
            locationsOf = items
        }
        return locations
    }

    /** [search] with the rows of its matches and of the shown one in [items]. */
    private fun withLocations(search: ChatSearchState, items: List<ChatItem>): ChatSearchState {
        val at = locate(items)
        return search.copy(
            rows = search.matches.mapNotNullTo(HashSet()) { at[it.target]?.rowKey },
            shownRow = search.shown?.let { at[it.target]?.rowKey },
        )
    }

    /**
     * While older history is still to come, the leading tool and thought groups (and the footer
     * of their partial turn) wait for it: the next page can extend them, and a group takes the
     * key of its first member, so the row being read would lose its place in the list when the
     * page arrives. They show with that page.
     */
    private fun withoutOpenHead(items: List<ChatItem>): List<ChatItem> {
        if (!currentState.hasOlder) return items
        val head = items.indexOfFirst { !it.extendsWithOlder() }
        return if (head > 0) items.subList(head, items.size) else items
    }

    private fun ChatItem.extendsWithOlder() = this is ChatItem.Tools || this is ChatItem.Activity ||
        this is ChatItem.Reasoning || this is ChatItem.Thoughts || this is ChatItem.Footer

    /**
     * Shown messages older than a reloaded transcript: history loaded beyond the local cache
     * (or dropped from it at its cap) stays on screen instead of vanishing on every reload.
     */
    private fun olderThan(server: List<Message>): List<Message> {
        val oldestId = server.firstOrNull()?.id ?: return emptyList()
        val index = messages.indexOfFirst { it.id == oldestId }
        // Prompts not confirmed yet go after the transcript, see [localPending].
        return if (index > 0) messages.subList(0, index).filterNot { it.id.startsWith(LOCAL_PREFIX) } else emptyList()
    }

    /**
     * Shows the images of a sent prompt, opened at [index]. The local cache keeps prompts without
     * their image payload (too big to store), so a missing one is fetched with its message.
     */
    private fun openImage(messageId: String, index: Int) {
        val message = messages.firstOrNull { it.id == messageId } as? Message.User ?: return
        val prompt = withSentImages(message).images
        if (index !in prompt.indices) return
        val fetched = images.get(messageId)
        openPreview(
            prompt.mapIndexed { i, image ->
                PreviewImage(image.name, image.dataUri ?: fetched?.getOrNull(i), messageId = messageId) to PreviewSource.Prompt(messageId, i)
            },
            index,
        )
    }

    /**
     * Shows the images the tools of one group returned, opened at the [index]th file of tool call
     * [callId]; payloads the cache dropped are fetched again.
     */
    private fun openToolImage(messageId: String, callId: String, index: Int) {
        val group = currentState.items.firstNotNullOfOrNull { item ->
            val media = when (item) {
                is ChatItem.Tools -> item.media
                is ChatItem.Activity -> item.media
                else -> return@firstNotNullOfOrNull null
            }
            media.takeIf { list -> list.any { it.messageId == messageId && it.callId == callId && it.index == index } }
        } ?: return
        val viewable = group.filter { it.kind == MediaKind.Image && (it.file.isDecodable() || it.file.needsFetch()) }
        val opened = viewable.indexOfFirst { it.messageId == messageId && it.callId == callId && it.index == index }
        if (opened < 0) return
        openPreview(
            viewable.map { media ->
                val known = media.file.uri.takeIf { media.file.isDecodable() } ?: images.get(media.fetchKey)?.getOrNull(media.index)
                PreviewImage(media.file.displayName, known, messageId = media.messageId) to PreviewSource.Tool(media.messageId, media.callId, media.index)
            },
            opened,
        )
    }

    private fun openPreview(shown: List<Pair<PreviewImage, PreviewSource>>, index: Int, selectable: List<ChatImageRef>? = null) {
        closePreview()
        previewSources = shown.map { it.second }
        updateState { it.copy(preview = ImagePreview(shown.map { image -> image.first }, index, selectable = selectable)) }
        showPreviewPage(index)
    }

    private fun closePreview() {
        previewJobs.values.forEach { it.cancel() }
        previewJobs.clear()
        previewSources = emptyList()
        updateState { it.copy(preview = null) }
    }

    /** Remembers the image on screen and fetches it, with the others of its message or tool call, when missing. */
    private fun showPreviewPage(index: Int) {
        val preview = currentState.preview ?: return
        if (index !in preview.images.indices) return
        if (preview.index != index) updateState { s -> s.copy(preview = s.preview?.copy(index = index)) }
        loadPreviewImage(index)
    }

    private fun loadPreviewImage(index: Int) {
        val image = currentState.preview?.images?.getOrNull(index) ?: return
        if (image.dataUri != null || image.failed) return
        val source = previewSources.getOrNull(index) ?: return
        val key = when (source) {
            is PreviewSource.Prompt -> source.messageId
            is PreviewSource.Tool -> toolMediaKey(source.messageId, source.callId)
        }
        if (previewJobs[key]?.isActive == true) return
        previewJobs[key] = viewModelScope.launch {
            val uris = when (source) {
                is PreviewSource.Prompt -> chat.messageImages(sessionId, source.messageId).getOrNull()
                is PreviewSource.Tool -> chat.toolFileData(sessionId, currentState.directory, source.messageId, source.callId).getOrNull()
                    ?.also { images.put(key, it) }
            }
            updateState { s ->
                val open = s.preview ?: return@updateState s
                s.copy(
                    preview = open.copy(
                        images = open.images.mapIndexed { i, shown ->
                            val from = previewSources.getOrNull(i)
                            val position = when {
                                from is PreviewSource.Prompt && key == from.messageId -> from.index
                                from is PreviewSource.Tool && key == toolMediaKey(from.messageId, from.callId) -> from.index
                                else -> null
                            }
                            if (position == null || shown.dataUri != null) {
                                shown
                            } else {
                                val uri = uris?.getOrNull(position)
                                shown.copy(dataUri = uri, failed = uri == null)
                            }
                        },
                    ),
                )
            }
        }
    }

    private fun ChatState.selectImageGroup(group: List<ChatImageRef>, all: Boolean): ChatState {
        val selection = imageSelection ?: return this
        if (exportingImages || group.isEmpty()) return this
        return copy(imageSelection = if (all) selection + group else selection - group.toSet())
    }

    private fun toggleImage(image: ChatImageRef) {
        updateState { s ->
            val selection = s.imageSelection
            if (selection == null || s.exportingImages) {
                s
            } else if (image in selection) {
                s.copy(imageSelection = selection - image)
            } else {
                lastSelectedImage = image
                s.copy(imageSelection = selection + image)
            }
        }
    }

    /** Every selectable image of the chat full screen, at the one selected last; their payloads load as pages show. */
    private fun viewSelectedImages() {
        val selection = currentState.imageSelection ?: return
        val refs = selectableImages(currentState.items)
        if (refs.isEmpty()) return
        val start = refs.indexOf(lastSelectedImage?.takeIf { it in selection }).takeIf { it >= 0 }
            ?: refs.indexOfFirst { it in selection }.coerceAtLeast(0)
        val media = currentState.items.flatMap { it.toolMedia() }
        val shown = refs.map { ref ->
            when (ref) {
                is ChatImageRef.Prompt -> {
                    val message = messages.firstOrNull { it.id == ref.messageId } as? Message.User
                    val image = message?.let { withSentImages(it).images.getOrNull(ref.index) }
                    PreviewImage(image?.name, image?.dataUri ?: images.get(ref.messageId)?.getOrNull(ref.index), messageId = ref.messageId) to
                        PreviewSource.Prompt(ref.messageId, ref.index)
                }
                is ChatImageRef.Tool -> {
                    val item = media.firstOrNull { it.messageId == ref.messageId && it.callId == ref.callId && it.index == ref.index }
                    val known = item?.file?.uri?.takeIf { item.file.isDecodable() } ?: images.get(toolMediaKey(ref.messageId, ref.callId))?.getOrNull(ref.index)
                    PreviewImage(item?.file?.displayName, known, messageId = ref.messageId) to PreviewSource.Tool(ref.messageId, ref.callId, ref.index)
                }
            }
        }
        openPreview(shown, start, selectable = refs)
    }

    /**
     * Copies or shares the selected images in transcript order. Payloads the cache dropped are
     * fetched first; images still unavailable (or not a supported format) are left out with a
     * message, and nothing is handed over when none is left.
     */
    private fun exportSelectedImages(mode: ImageExportMode) {
        val state = currentState
        val selection = state.imageSelection ?: return
        val ordered = (state.preview?.selectable ?: selectableImages(state.items)).filter { it in selection }
        val requestedCount = if (state.preview?.selectable != null) ordered.size else selection.size
        if (state.exportingImages || requestedCount == 0) return
        if (mode == ImageExportMode.Copy && requestedCount != 1) return
        updateState { it.copy(exportingImages = true) }
        viewModelScope.launch {
            val ready = ordered.mapNotNull { resolveImage(it) }
            when {
                ready.isEmpty() -> {
                    updateState { it.copy(exportingImages = false) }
                    sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_image_export_failed)))
                }
                else -> {
                    sendEffect(ChatEffect.ExportImages(ready, mode))
                    if (ready.size < requestedCount) sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_image_skipped)))
                }
            }
        }
    }

    /** The original payload of [image], fetched when the cache dropped it; null when not available. */
    private suspend fun resolveImage(image: ChatImageRef): PreviewImage? {
        val (name, uri) = when (image) {
            is ChatImageRef.Prompt -> {
                val message = messages.firstOrNull { it.id == image.messageId } as? Message.User ?: return null
                val attached = withSentImages(message).images.getOrNull(image.index) ?: return null
                attached.name to (
                    attached.dataUri ?: (
                        images.get(image.messageId)
                            ?: chat.messageImages(sessionId, image.messageId).getOrNull()?.also { images.put(image.messageId, it) }
                        )?.getOrNull(image.index)
                    )
            }
            is ChatImageRef.Tool -> {
                val media = currentState.items.asSequence().flatMap { it.toolMedia() }
                    .firstOrNull { it.messageId == image.messageId && it.callId == image.callId && it.index == image.index } ?: return null
                val key = media.fetchKey
                media.file.displayName to (
                    media.file.uri.takeIf { media.file.isDecodable() } ?: (
                        images.get(key)
                            ?: chat.toolFileData(sessionId, currentState.directory, media.messageId, media.callId).getOrNull()?.also { images.put(key, it) }
                        )?.getOrNull(media.index)
                    )
            }
        }
        if (uri == null || imageFileType(uri) == null) return null
        return PreviewImage(name, uri, messageId = image.messageId)
    }

    /**
     * Fetches the files of one tool call whose image cards have no content (the message cache
     * drops inline payloads; images by path are read from the server), once per chat.
     */
    private fun loadToolMedia(messageId: String, callId: String) {
        val key = toolMediaKey(messageId, callId)
        if (images.get(key) != null) {
            // Fetched in an earlier visit: what is still missing is not available.
            updateState { it.copy(toolMediaLoaded = it.toolMediaLoaded + key) }
            return
        }
        if (!toolMediaRequests.add(key)) return
        viewModelScope.launch {
            chat.toolFileData(sessionId, currentState.directory, messageId, callId).onSuccess { images.put(key, it) }
            updateState { it.copy(toolMediaLoaded = it.toolMediaLoaded + key) }
            rebuild()
        }
    }

    /** Fills in tool images fetched by [loadToolMedia], kept in [images] across chats. */
    private fun withToolMedia(visible: List<Message>): List<Message> = visible.map { message ->
        if (message !is Message.Assistant || message.parts.none { it is Part.Tool && it.files.any { f -> f.needsFetch() } }) {
            return@map message
        }
        message.copy(
            parts = message.parts.map { part ->
                val tool = part as? Part.Tool
                val fetched = tool?.takeIf { it.files.any { f -> f.needsFetch() } }?.let { images.get(toolMediaKey(message.id, it.callId)) }
                if (tool == null || fetched == null) {
                    part
                } else {
                    tool.copy(
                        files = tool.files.mapIndexed { i, file ->
                            val uri = fetched.getOrNull(i)
                            if (uri != null && file.needsFetch()) file.copy(uri = uri) else file
                        },
                    )
                }
            },
        )
    }

    /** Caches the newest messages of the sessions a swipe would open, so they show at once. */
    private fun prefetchNeighbors() {
        val ids = listOfNotNull(currentState.previousSession?.id, currentState.nextSession?.id)
        if (ids.isNotEmpty()) viewModelScope.launch { chat.prefetch(ids, NEIGHBOR_MESSAGES) }
    }

    /**
     * Shows the rows this chat ended with when it was last left, until its stored transcript is
     * read. Only when nothing is known to have changed since: the session is as it was, the
     * rows are built the same way, and the place the user was reading is among them or at the
     * end. Otherwise the chat opens from its stored transcript, as it does without a preview.
     */
    private fun showPreview(kept: RecentChat?, session: Session?) {
        if (kept == null) return
        keptLabels = kept.labels
        val saved = currentState.savedScroll
        val current = session != null && session.revertMessageId == null &&
            kept.isCurrent(session.updatedAt, showReasoning, groupActivity, groupThoughts)
        val inPlace = scroll.search(serverId, sessionId) == null && (saved == null || kept.rows.any { it.key == saved.key })
        if (!current || !inPlace) return
        preview = kept
        previewRows = kept.rows
        updateState { it.copy(items = kept.rows, loading = false, context = kept.context) }
    }

    /**
     * The server answered with the session before any transcript is shown. An undo staged from
     * another client applies from now on, so neither the rows of the last visit nor the stored
     * transcript show the prompts it took back. Any other change leaves the rows of the last
     * visit on screen until the sync replaces them, rather than a blank chat in between; they
     * are only no longer kept for another visit.
     */
    private fun revalidate(session: Session) {
        if (transcriptLoaded) return
        revertMessageId = session.revertMessageId
        val shown = preview ?: return
        val undone = session.revertMessageId
        if (undone == null) {
            if (session.updatedAt != shown.updatedAt) previewOutdated = true
            return
        }
        previewOutdated = true
        val ids = ArrayList<String>()
        previewRows = previewRows.takeWhile { row ->
            ids.clear()
            row.messageIds(ids)
            ids.none { it >= undone }
        }
        if (previewRows.isEmpty()) dropPreview() else rebuild()
    }

    private fun dropPreview() {
        if (preview == null) return
        preview = null
        previewRows = emptyList()
        updateState { it.copy(items = emptyList(), loading = messages.isEmpty(), context = null) }
        if (messages.isNotEmpty()) rebuild()
    }

    /**
     * While only the rows of the last visit are shown: what happened since the chat opened (a
     * prompt sent from here, a step that started) shows after them at once.
     */
    private fun showPreviewWithLive() {
        val state = currentState
        val live = if (messages.isEmpty()) {
            emptyList()
        } else {
            ChatItemsBuilder.build(withSentImages(messages), state.running, showReasoning, state.models::labelFor, groupActivity, groupThoughts)
        }
        val items = if (live.isEmpty()) previewRows else previewRows + live
        if (items != state.items) updateState { it.copy(items = items) }
    }

    /**
     * What this chat leaves for its next visit: its newest rows, when they are the end of a
     * transcript the server confirmed and nothing is under way. A chat that is running, has
     * prompts waiting, an undo staged or a reload pending leaves nothing, and opens from its
     * stored transcript.
     */
    private fun leavePreview(): RecentChat? {
        // Left before its transcript was read: what it showed is still its end, unless the server
        // said otherwise or something happened here meanwhile.
        if (!transcriptLoaded) return preview?.takeIf { !previewOutdated && messages.isEmpty() }
        val state = currentState
        val settled = messages === confirmed && reloadsAnswered == reloadsAsked && state.synced && !state.running && !state.compacting &&
            state.error == null && state.queued.isEmpty() && revertMessageId == null && liveOutput.isEmpty() &&
            messages.none { (it is Message.User && it.pending) || (it is Message.Assistant && it.isStreaming) }
        if (!settled) return null
        val models = state.models
        return RecentChat.of(
            items = state.items,
            showReasoning = showReasoning,
            groupActivity = groupActivity,
            groupThoughts = groupThoughts,
            updatedAt = sessions.cached(sessionId)?.updatedAt,
            messages = messages,
            modelLabel = { ref -> if (models.isEmpty()) keptLabels[ref.key] else models.labelFor(ref) },
            context = state.context,
        )
    }

    override fun onCleared() {
        if (!draftOnly) {
            if (sessionDeleted) recentChats.forget(serverId, sessionId) else recentChats.keep(serverId, sessionId, leavePreview())
        }
        super.onCleared()
    }

    /** After a process restart read just the last few entries before decoding the full history. */
    private suspend fun showDiskPreview() {
        val known = sessions.cached(sessionId) ?: return
        if (known.revertMessageId != null || currentState.savedScroll != null || scroll.search(serverId, sessionId) != null) return
        val tail = chat.cachedPreview(serverId, sessionId, known.updatedAt, RecentChats.PREVIEW_MESSAGES)
        if (tail.isEmpty() || transcriptLoaded || messages.isNotEmpty() || revertMessageId != null || sessionDeleted) return
        val models = currentState.models
        val rows = ChatItemsBuilder.build(tail, false, showReasoning, models::labelFor, groupActivity, groupThoughts)
        val kept = RecentChat.of(rows, showReasoning, groupActivity, groupThoughts, known.updatedAt, tail, models::labelFor)
        showPreview(kept, sessions.cached(sessionId))
    }

    /** Shows the locally stored transcript right away; the server sync then brings it up to date. */
    private suspend fun showCached(deliveredBefore: Int) {
        val cached = chat.cachedMessages(sessionId)
        if (cached.isEmpty() || transcriptLoaded) return
        // What live events brought while it was read (a step that started, a prompt sent) stays after it.
        messages = if (messages.isEmpty()) cached else TranscriptReducer.merge(cached, messages, deliveredSince(deliveredBefore))
        transcriptLoaded = true
        val lastAssistant = cached.lastOrNull { it is Message.Assistant } as? Message.Assistant
        sessionSelection(sessionAgent ?: lastAssistant?.agent, sessionModel ?: lastAssistant?.model)
        updateState { it.copy(loading = false) }
        rebuild()
    }

    private fun loadCatalog(directory: String) {
        if (directory.isBlank() || modelsConfirmed || catalogJob?.isActive == true) return
        catalogJob = viewModelScope.launch {
            launch { showSavedModels(directory) }
            val agents = async { catalog.agents(directory) }
            val models = async { catalog.models(directory) }
            val commands = async { catalog.commands(directory) }
            val recent = async { sessions.recentModels() }
            val agentList = agents.await().getOrDefault(emptyList()).selectablePrimary()
            val modelList = models.await().getOrDefault(emptyList())
            val commandList = commands.await().getOrDefault(emptyList())
            recentFromSessions = recent.await()
            updateState { it.copy(agents = agentList, commands = commandList, recentModels = recentModels()) }
            showModels(modelList)
            rebuild()
            if (modelList.isEmpty()) reloadModels()
        }
    }

    /** Fills the picker with the last known models of [directory] until the server answers. */
    private suspend fun showSavedModels(directory: String) {
        if (directory.isBlank() || currentState.models.isNotEmpty()) return
        val saved = catalog.savedModels(directory)
        if (saved.isEmpty() || currentState.models.isNotEmpty() || currentState.directory != directory) return
        updateState { it.copy(models = saved) }
        rebuild()
    }

    /**
     * Shows the [models] the server answered with. An empty answer (a server still starting) keeps
     * those shown. A model picked for the next message that is gone gives way to the session's.
     */
    private fun showModels(models: List<ModelInfo>) {
        if (models.isEmpty()) return
        modelsConfirmed = true
        updateState { it.copy(models = models) }
        val pending = pendingModel ?: return
        if (models.any { it.ref.key == pending.key }) return
        val picked = modelPicked
        pendingModel = null
        showSelection()
        if (picked) sendEffect(ChatEffect.ShowMessage(UiText.Resource(UiRes.string.oc_models_gone)))
    }

    /**
     * Reads the models again after the server said they changed. A server that just started has none
     * until it loaded its providers: asked a few more times, in case that event was missed.
     */
    private fun reloadModels() {
        val directory = currentState.directory
        if (directory.isBlank()) return
        modelsJob?.cancel()
        modelsJob = viewModelScope.launch {
            repeat(MODELS_ATTEMPTS) {
                delay(MODELS_RETRY_MS)
                catalog.invalidateModels(serverId)
                val models = catalog.models(directory).getOrDefault(emptyList())
                if (models.isNotEmpty()) {
                    showModels(models)
                    rebuild()
                    return@launch
                }
            }
        }
    }

    /** Replaces the transcript with [server], asked for when [delivered] had [deliveredBefore] prompts. */
    private fun showServer(server: List<Message>, deliveredBefore: Int) {
        val since = deliveredSince(deliveredBefore)
        messages = olderThan(server) + TranscriptReducer.merge(server, localPending(server), since)
        transcriptLoaded = true
        // With a prompt the server's answer lacks, this is not the transcript it confirmed.
        val known = if (since.isEmpty()) emptySet() else server.mapTo(HashSet()) { it.id }
        confirmed = messages.takeIf { known.containsAll(since) }
    }

    private fun deliveredSince(count: Int): Set<String> = delivered.drop(count).toSet()

    private fun reloadMessages() {
        val asked = reloadsAsked
        val deliveredBefore = delivered.size
        viewModelScope.launch {
            chat.messages(sessionId).onSuccess { server ->
                keepSentImages(server)
                showServer(server, deliveredBefore)
                reloadsAnswered = maxOf(reloadsAnswered, asked)
                updateState { it.copy(recentModels = recentModels()) }
                rebuild()
            }
        }
    }

    /**
     * Reads the transcript again once events settle; a hidden chat does it once, when it is shown.
     * [whileHidden] reads at once even when hidden: a notification posted at that moment may open
     * this chat, and the next visit starts from the transcript this read leaves stored.
     */
    private fun scheduleReload(whileHidden: Boolean = false) {
        reloadsAsked++
        reloadJob?.cancel()
        reloadJob = viewModelScope.launch {
            delay(RELOAD_DEBOUNCE_MS)
            if (!whileHidden) chatVisible.first { it }
            reloadMessages()
        }
    }

    private fun rename(title: String) {
        val next = title.trim()
        val previous = currentState.title
        updateState { it.copy(renaming = false) }
        if (next.isEmpty() || next == previous) return
        updateState { it.copy(title = next) }
        viewModelScope.launch {
            sessions.rename(sessionId, next).onFailure { error ->
                updateState { it.copy(title = previous) }
                sendEffect(ChatEffect.ShowMessage(error.toUiText()))
            }
        }
    }

    private fun setArchived(archived: Boolean) {
        if (currentState.archived == archived) return
        val previous = currentState.archived
        updateState { it.copy(archived = archived) }
        viewModelScope.launch {
            sessions.setArchived(sessionId, archived).onSuccess {
                sendEffect(ChatEffect.ShowArchiveUndo(archived))
            }.onFailure { error ->
                updateState { it.copy(archived = previous) }
                sendEffect(ChatEffect.ShowMessage(error.toUiText()))
            }
        }
    }

    private fun delete() {
        updateState { it.copy(deleting = false) }
        deleteRequested = true
        viewModelScope.launch {
            sessions.delete(sessionId).onSuccess {
                pins.setPinned(sessionId, false)
                mutes.setMuted(sessionId, false)
                leaveDeletedChat(inform = false)
            }.onFailure { error ->
                deleteRequested = false
                if (!sessionDeleted) sendEffect(ChatEffect.ShowMessage(error.toUiText()))
            }
        }
    }

    /** Leaves a deleted chat once, whichever of the server event and the delete call reports it first. */
    private fun leaveDeletedChat(inform: Boolean) {
        if (sessionDeleted) return
        sessionDeleted = true
        if (inform) sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_session_deleted)))
        sendEffect(ChatEffect.NavigateBack)
    }

    private fun moveWorktree(directory: String) {
        if (directory.isBlank() || directory == currentState.directory || currentState.movingToWorktree != null) return
        updateState { it.copy(movingToWorktree = directory) }
        viewModelScope.launch {
            sessions.move(serverId, sessionId, directory).fold(
                onSuccess = {
                    // Acceptance is not completion: a busy session delivers the move after the turn.
                    val revision = locationRevision
                    sessions.get(sessionId).onSuccess { session ->
                        if (locationRevision == revision) updateSessionLocation(session.directory, session.projectId)
                    }
                    if (currentState.movingToWorktree != null) {
                        sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_worktrees_move_queued)))
                    }
                },
                onFailure = { error ->
                    updateState { it.copy(movingToWorktree = null) }
                    sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                },
            )
        }
    }

    /** Keeps the transcript, draft and navigation in place, but drops data read from the old checkout. */
    private fun updateSessionLocation(directory: String, projectId: String) {
        val previous = currentState
        if (directory == previous.directory && projectId == previous.projectId) return
        locationRevision++
        modelsConfirmed = false
        catalogJob?.cancel()
        catalogJob = null
        modelsJob?.cancel()
        branchJob?.cancel()
        changedJob?.cancel()
        changesJob?.cancel()
        mcpJob?.cancel()
        suggestJob?.cancel()
        branch = null
        inRepository = null
        changedFiles = 0
        updateState {
            it.copy(
                directory = directory,
                projectId = projectId,
                movingToWorktree = it.movingToWorktree?.takeUnless { target -> target == directory },
                vcs = null,
                folderChanges = false,
                changes = null,
                agents = emptyList(),
                models = emptyList(),
                commands = emptyList(),
                suggestions = emptyList(),
                mcps = it.mcps?.copy(servers = null),
            )
        }
        if (previous.directory.isNotEmpty()) {
            loadCatalog(directory)
            refreshBranch()
            refreshMcps()
        }
    }

    /**
     * The shared state changed, whoever learned it (an event, the session list, the notification
     * monitor, this chat). Only what changed there since it was last taken is applied, so what
     * this chat shows ahead of the server (a rename being sent, a stop) is not undone by it.
     */
    private fun onLiveState(shared: ServerSessionState) {
        if (shared.serverId != serverId) return
        if (sessionId in shared.deleted) return leaveDeletedChat(inform = !deleteRequested)
        val session = shared.sessions[sessionId]
        val previous = liveSession
        if (session != null && session != previous) {
            liveSession = session
            if (previous != null) adoptSession(previous, session)
        }
        (shared.running as? Tracked.Known)?.let { known ->
            val runs = sessionId in known.value
            if (runs != liveRunning) {
                // What was known before this chat opened only counts when it is confirmed; later changes are news.
                val trusted = liveRunning != null || !known.stale
                liveRunning = runs
                if (trusted && runs != currentState.running) {
                    updateState { it.copy(running = runs, stopping = if (runs) it.stopping else false) }
                    rebuild()
                }
            }
        }
        (shared.permissions[sessionId] as? Tracked.Known)?.let { known ->
            val requests = settled(known, currentState.permissions) { it.id }
            if (requests != livePermissions) {
                livePermissions = requests
                if (requests != currentState.permissions) updateState { it.copy(permissions = requests) }
            }
        }
        (shared.forms[sessionId] as? Tracked.Known)?.let { known ->
            val forms = settled(known, currentState.forms) { it.id }
            if (forms != liveForms) {
                liveForms = forms
                if (forms != currentState.forms) showForms(forms)
            }
        }
        val work = (shared.sessions[sessionId] ?: liveSession)?.let(shared::workOf) ?: Tracked.Unknown
        val unassigned = liveSession?.let { shared.unassignedIn(it.directory) }.orEmpty()
        if (work is Tracked.Known && (work != liveWork || unassigned != liveUnassigned)) {
            liveWork = work
            liveUnassigned = unassigned
            // Commands last known before this chat read them are counted (the first layout), not offered to open or stop.
            if (workRead || !work.stale) adoptWork(work.value, unassigned)
            showProvisional(work.stale)
        }
    }

    /**
     * The list of requests to show for what the shared state holds. A list it only pieced together
     * from events, before this chat ever read the session's requests, is not the whole list: what
     * it names is added, and nothing shown is taken away on its word.
     */
    private fun <T> settled(known: Tracked.Known<List<T>>, shown: List<T>, idOf: (T) -> String): List<T> {
        if (!known.stale || requestsRead) return known.value
        val ids = shown.mapTo(HashSet()) { idOf(it) }
        return shown + known.value.filterNot { idOf(it) in ids }
    }

    /**
     * Dims what runs once it stayed unconfirmed for [PROVISIONAL_GRACE_MS] while on screen. A return
     * to the app reads everything again right away, which is over before the dimming would show.
     */
    private fun showProvisional(stale: Boolean) {
        if (!stale) {
            provisionalJob?.cancel()
            provisionalJob = null
            if (currentState.workProvisional) updateState { it.copy(workProvisional = false) }
            return
        }
        if (currentState.workProvisional || provisionalJob?.isActive == true) return
        provisionalJob = viewModelScope.launch {
            delay(PROVISIONAL_GRACE_MS)
            if ((liveWork as? Tracked.Known)?.stale == true) updateState { it.copy(workProvisional = true) }
        }
    }

    /** Title, archive, place and watermarks as another screen or an event changed them. */
    private fun adoptSession(previous: Session, session: Session) {
        if (session.title != previous.title) updateState { it.copy(title = session.title) }
        if ((session.archivedAt != null) != (previous.archivedAt != null)) updateState { it.copy(archived = session.archivedAt != null) }
        if (session.directory.isNotEmpty() && (session.directory != previous.directory || session.projectId != previous.projectId)) {
            updateSessionLocation(session.directory, session.projectId)
        }
        if (session.agent != previous.agent || session.model != previous.model) sessionSelection(session.agent, session.model)
        // A turn that ended is seen as soon as anyone reads the session, not at this chat's next load.
        val idle = listOfNotNull(sessionIdleAt, session.idleAt).maxOrNull()
        val viewed = listOfNotNull(sessionViewedAt, session.viewedAt).maxOrNull()
        if (idle != sessionIdleAt || viewed != sessionViewedAt) {
            sessionIdleAt = idle
            sessionViewedAt = viewed
            reportViewed()
        }
    }

    /**
     * What runs under this session as the shared state knows it: a command that ended or was
     * stopped anywhere leaves the chips at once. Details only this chat read (a subagent's title
     * and start) are kept for the entries that are still there.
     */
    private fun adoptWork(known: RunningWork, unassigned: List<RunningCommand>) {
        val state = currentState
        val work = state.work.following(known)
        val sameWork = work.commands.map { it.id } == state.work.commands.map { it.id } &&
            work.agents.map { Triple(it.session.id, it.waiting, it.session.model) } ==
            state.work.agents.map { Triple(it.session.id, it.waiting, it.session.model) }
        if (sameWork && unassigned.map { it.id } == state.unassignedCommands.map { it.id }) return
        val newShells = work.commands.map { it.id } != state.work.commands.map { it.id }
        val offset = state.clockOffsetMs
        updateState {
            it.copy(
                work = work,
                unassignedCommands = unassigned,
                runningPanel = it.runningPanel?.follow(work, clock() + offset, unassigned),
            )
        }
        if (newShells) rebuild()
    }

    /** A command started or ended in this session's folder, or in one around or inside it. */
    private fun concernsThisFolder(event: ServerEvent.ShellsChanged): Boolean {
        val directory = event.directory?.let(ServerPaths::normalize)?.trimEnd('/', '\\') ?: return true
        val own = ServerPaths.normalize(currentState.directory).trimEnd('/', '\\')
        fun inside(path: String, folder: String) = path.startsWith(folder) && path.getOrNull(folder.length).let { it == '/' || it == '\\' }
        return own.isEmpty() || own == directory || inside(own, directory) || inside(directory, own)
    }

    /** Whether the shared state holds the list [of] names as read and confirmed, with this chat having read it too. */
    private fun requestsConfirmed(of: (ServerSessionState) -> Tracked<*>?): Boolean {
        val shared = live.observe(serverId).value
        return requestsRead && shared.serverId == serverId && of(shared)?.isFresh == true
    }

    private fun onServerEvent(event: ServerEvent) {
        if (event == ServerEvent.Connected || event is ServerEvent.ExecutionStarted || event is ServerEvent.ExecutionEnded ||
            event is ServerEvent.ToolProgress || event is ServerEvent.ToolSucceeded ||
            // Without it a command stopped elsewhere stayed in the chips until the next poll.
            (event is ServerEvent.ShellsChanged && concernsThisFolder(event))
        ) {
            requestRunningRefresh()
        }
        if (event == ServerEvent.Connected) {
            loadAll()
            refreshMcps()
            return
        }
        if (event == ServerEvent.ModelsChanged) {
            reloadModels()
            return
        }
        if (event == ServerEvent.McpsChanged) {
            refreshMcps()
            return
        }
        if (event is ServerEvent.BranchChanged) {
            onBranchChanged(event)
            return
        }
        if (event !is ServerEvent.SessionScoped || event.sessionId != sessionId) return
        when (event) {
            is ServerEvent.ExecutionStarted -> {
                updateState { it.copy(running = true) }
                rebuild()
            }
            is ServerEvent.ExecutionEnded -> {
                compactRequestedWith = null
                updateState { it.copy(running = false, stopping = false) }
                // Inserts the idle marker that closes the turn, before the reload confirms it.
                applyEvent(event)
                // A finished notification may open this chat from its stored transcript.
                scheduleReload(whileHidden = true)
                refreshChangedFiles()
                // The new idle watermark is read from the session: the reload only reads messages.
                if (chatVisible.value) readIdle() else idleUnread = true
            }
            is ServerEvent.SessionChanged -> if (event.deleted) {
                leaveDeletedChat(inform = !deleteRequested)
            } else {
                event.relocation?.let { updateSessionLocation(it.directory, it.projectId) }
                viewModelScope.launch {
                    sessions.get(sessionId).onSuccess { s ->
                        updateState { it.copy(title = s.title, archived = s.archivedAt != null) }
                        sessionSelection(s.agent, s.model)
                    }
                }
            }
            // An event that says all that changed already changed a list that was read and confirmed: the
            // shared state shows it without a request. Anything less is read.
            is ServerEvent.PermissionChanged -> {
                if (!event.complete || !requestsConfirmed { it.permissions[sessionId] }) refreshPermissions()
                // A permission notification may bring the user here: the prompt it asks about is in the transcript.
                if (event.asked != null) scheduleReload(whileHidden = true)
            }
            is ServerEvent.FormsChanged -> {
                if (!event.complete || !requestsConfirmed { it.forms[sessionId] }) refreshForms()
                if (event.created != null) scheduleReload(whileHidden = true)
            }
            is ServerEvent.RevertChanged -> {
                revertMessageId = event.messageId
                rebuild()
                if (event.committed) scheduleReload()
            }
            is ServerEvent.TranscriptChanged -> {
                scheduleReload()
                // A `!command` may have changed files.
                if (event.type == SHELL_ENDED) refreshChangedFiles()
            }
            is ServerEvent.StepStarted -> {
                applyEvent(event)
                updateState { it.copy(running = true) }
                sessionSelection(event.agent, event.model)
            }
            is ServerEvent.StepEnded -> {
                applyEvent(event)
                scheduleReload()
                // A step may have edited files: the open sheet and the branch line follow along.
                refreshOpenChanges()
                refreshChangedFiles()
            }
            is ServerEvent.InboxEnqueued -> {
                enqueued(event)
                rebuild()
                refreshQueue()
            }
            is ServerEvent.InboxDelivered, is ServerEvent.InboxCancelled, is ServerEvent.InboxDeliveryChanged -> {
                if (event is ServerEvent.InboxDelivered) delivered += event.inboxId
                applyEvent(event)
                refreshQueue()
            }
            else -> applyEvent(event)
        }
    }

    private fun applyEvent(event: ServerEvent.SessionScoped) {
        val next = TranscriptReducer.reduce(messages, event)
        if (next !== messages) {
            messages = next
            rebuild()
        }
    }

    /** Shows an inbox entry as a pending prompt, once; [rebuild] hides it while it is [ChatState.queued]. */
    private fun enqueued(event: ServerEvent.InboxEnqueued) {
        val sent = messages.filter { it is Message.User && it.id.startsWith(LOCAL_PREFIX) && it.text == event.text }
        // The inbox entry takes the local prompt's place with its images and files, in
        // one update, so the thumbnails do not blink.
        val local = sent.firstOrNull() as? Message.User
        messages = TranscriptReducer.reduce(messages - sent.toSet(), event).map { message ->
            if (local == null || message !is Message.User || message.id != event.inboxId || message.attachments > 0) return@map message
            if (local.images.isNotEmpty()) sentImages[message.id] = local.images
            message.copy(attachments = local.attachments, images = local.images, files = local.files)
        }
    }

    /**
     * Reads the inbox: queued prompts go above the composer, steered ones wait in the transcript
     * as pending prompts until delivered. These are shown even when their [ServerEvent.InboxEnqueued]
     * was missed: the chat opened later, the app restarted or another client sent them. Inbox
     * events cancel the read in flight, so a stale list cannot bring back a cancelled prompt.
     */
    private fun refreshQueue() {
        queueJob?.cancel()
        queueJob = viewModelScope.launch {
            chat.inbox(sessionId).onSuccess { list ->
                list.filter { it.delivery == PromptDelivery.Steer && messages.none { m -> m.id == it.id } }
                    .sortedBy { it.createdAt }
                    .forEach { enqueued(ServerEvent.InboxEnqueued(sessionId, it.id, it.text, it.createdAt)) }
                updateState { it.copy(queued = list.queuedOnly()) }
                rebuild()
            }
        }
    }

    /**
     * A prompt still in the server inbox: queued above the composer, or steered and waiting in
     * the transcript for the next step. Null once the session took it or it was never there;
     * prompts still being sent from here are not in the inbox yet.
     */
    private fun queuedActions(id: String): QueuedActions? {
        val queued = currentState.queued.firstOrNull { it.id == id }
        val message = messages.firstOrNull { it.id == id } as? Message.User
        val waiting = message?.takeIf { it.pending && !it.id.startsWith(LOCAL_PREFIX) }
        val text = queued?.text ?: waiting?.text ?: return null
        return QueuedActions(id, text, steerable = queued != null, aside = text.isNotBlank() && (message?.attachments ?: 0) == 0)
    }

    private fun steerQueued(id: String) {
        val prompt = currentState.queued.firstOrNull { it.id == id } ?: return
        updateState { s -> s.copy(queued = s.queued - prompt, queuedActions = null) }
        // Shown in the transcript as pending until delivered at the next step.
        if (messages.none { it.id == id }) messages = messages + Message.User(id, prompt.createdAt, prompt.text, pending = true)
        rebuild()
        viewModelScope.launch {
            chat.steerQueued(sessionId, id).onFailure { error ->
                sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                refreshQueue()
            }
        }
    }

    /** Cancels the queued prompt and puts its text back in the composer, before what is typed there. */
    private fun editQueued(id: String) {
        val prompt = queuedActions(id) ?: return
        removeQueued(id)
        updateState { s ->
            s.copy(draft = listOf(prompt.text, s.draft).filter { it.isNotBlank() }.joinToString("\n\n"), composerFocus = s.composerFocus + 1)
        }
        updateSuggestions(currentState.draft)
    }

    /** Removes a queued or steered prompt that has not been delivered yet. */
    private fun removeQueued(id: String) {
        if (queuedActions(id) == null) return
        updateState { s -> s.copy(queued = s.queued.filterNot { it.id == id }, queuedActions = null) }
        messages = messages.filterNot { it.id == id }
        rebuild()
        viewModelScope.launch {
            chat.cancelQueued(sessionId, id).onFailure { error ->
                sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                refreshQueue()
            }
        }
    }

    /**
     * Asks a waiting prompt as a side question. It leaves the inbox only once the side question
     * started, so a prompt that cannot be asked aside stays where it was.
     */
    private fun askQueuedAside(id: String) {
        val prompt = queuedActions(id) ?: return updateState { it.copy(queuedActions = null) }
        if (!prompt.aside) {
            updateState { it.copy(queuedActions = null) }
            return sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_btw_text_only)))
        }
        if (!askBtw(prompt.text)) {
            updateState { it.copy(queuedActions = null) }
            return sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_queued_aside_busy)))
        }
        sendEffect(ChatEffect.BtwSent)
        removeQueued(id)
    }

    private fun List<QueuedPrompt>.queuedOnly(): List<QueuedPrompt> = filter { it.delivery == PromptDelivery.Queue }

    private fun refreshPermissions() {
        viewModelScope.launch {
            chat.permissions(sessionId).onSuccess { read ->
                requestsRead = true
                // The answer, with what happened to the list since it arrived.
                val list = currentOf(liveState()?.permissions?.get(sessionId), read) ?: read
                livePermissions = list
                updateState { it.copy(permissions = list) }
            }
        }
    }

    private fun refreshForms() {
        viewModelScope.launch {
            chat.forms(sessionId).onSuccess { read ->
                requestsRead = true
                val list = currentOf(liveState()?.forms?.get(sessionId), read) ?: read
                liveForms = list
                showForms(list)
            }
        }
    }

    /** The shared state of this chat's server; null when nothing is shared (previews, tests). */
    private fun liveState(): ServerSessionState? = live.observe(serverId).value.takeIf { it.serverId == serverId }

    /** Shows [forms]; answers restart from the defaults when the first form changes. */
    private fun showForms(forms: List<Form>) = updateState { s ->
        val first = forms.firstOrNull()
        val answers = if (first?.id == s.forms.firstOrNull()?.id) s.formAnswers else first?.initialAnswers().orEmpty()
        s.copy(forms = forms, formAnswers = answers)
    }

    private fun submitForm() {
        val state = currentState
        val form = state.forms.firstOrNull() ?: return
        if (state.submittingForm || !form.isComplete(state.formAnswers)) return
        updateState { it.copy(submittingForm = true) }
        viewModelScope.launch {
            chat.replyForm(sessionId, form.id, form.reply(state.formAnswers)).fold(
                onSuccess = { showForms(currentState.forms.filterNot { it.id == form.id }) },
                onFailure = { error -> sendEffect(ChatEffect.ShowMessage(error.toUiText())) },
            )
            updateState { it.copy(submittingForm = false) }
        }
    }

    private fun dismissForm() {
        val form = currentState.forms.firstOrNull() ?: return
        showForms(currentState.forms.drop(1))
        viewModelScope.launch {
            chat.cancelForm(sessionId, form.id).onFailure { error ->
                sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                refreshForms()
            }
        }
    }

    /**
     * Messages before the staged revert point; all of them when nothing is reverted. Server ids
     * sort by creation, so the cut also works when the reverted prompt is older than the
     * loaded history (then everything loaded is hidden).
     */
    private fun visibleMessages(): List<Message> {
        val id = revertMessageId ?: return messages
        val cut = messages.indexOfFirst { !it.id.startsWith(LOCAL_PREFIX) && it.id >= id }
        return if (cut < 0) messages else messages.subList(0, cut)
    }

    /**
     * A new prompt or shell command commits the staged revert, which deletes its messages on the
     * server: they leave the transcript now instead of showing again while the commit runs.
     * Returns them for [restoreReverted].
     */
    private fun takeReverted(): List<Message> {
        if (revertMessageId == null) return emptyList()
        val visible = visibleMessages()
        val reverted = messages.subList(visible.size, messages.size).toList()
        messages = visible.toList()
        revertMessageId = null
        return reverted
    }

    /** The commit failed, so the revert is still only staged: its messages are hidden again. */
    private fun restoreReverted(messageId: String, reverted: List<Message>) {
        val known = messages.mapTo(HashSet()) { it.id }
        messages = messages + reverted.filter { it.id !in known }
        revertMessageId = messageId
    }

    /**
     * Fills in prompt images the message cache dropped, from [images]; the missing ones are
     * fetched in the background (once per message) and the transcript rebuilt when they arrive.
     */
    private fun withImages(visible: List<Message>): List<Message> = visible.map { message ->
        if (message !is Message.User || message.images.none { it.dataUri == null }) return@map message
        val fetched = images.get(message.id)
        if (fetched == null) {
            fetchImages(message.id)
            message
        } else {
            message.copy(images = message.images.mapIndexed { i, image -> image.copy(dataUri = image.dataUri ?: fetched.getOrNull(i)) })
        }
    }

    private fun fetchImages(messageId: String) {
        if (!imageRequests.add(messageId)) return
        viewModelScope.launch {
            chat.messageImages(sessionId, messageId).onSuccess { uris ->
                images.put(messageId, uris)
                rebuild()
            }
        }
    }

    /** Running tools show what their shell has printed so far; finished ones keep their final output. */
    private fun withLiveOutput(visible: List<Message>): List<Message> {
        if (liveOutput.isEmpty()) return visible
        return visible.map { message ->
            if (message !is Message.Assistant || message.parts.none { it is Part.Tool && it.callId in liveOutput }) return@map message
            message.copy(
                parts = message.parts.map { part ->
                    val live = (part as? Part.Tool)?.takeIf { it.status == ToolStatus.Running }?.let { liveOutput[it.callId] }
                    if (live != null) (part as Part.Tool).copy(output = live) else part
                },
            )
        }
    }

    fun setChatVisible(visible: Boolean) {
        chatVisible.value = visible
        if (visible) {
            unreadStore.setUnread(sessionId, false)
            // The watermark known from before the chat was hidden is not the turn that ended since.
            if (idleUnread) readIdle() else reportViewed()
        }
    }

    /** Reads the session for the idle watermark of the turn that just ended, and reports it viewed. */
    private fun readIdle() {
        idleUnread = false
        viewModelScope.launch {
            val revision = locationRevision
            sessions.get(sessionId).onSuccess { s ->
                if (locationRevision == revision) updateSessionLocation(s.directory, s.projectId)
                sessionIdleAt = listOfNotNull(sessionIdleAt, s.idleAt).maxOrNull()
                sessionViewedAt = listOfNotNull(sessionViewedAt, s.viewedAt).maxOrNull()
                reportViewed()
            }.onFailure {
                // Still to read, the next time the chat shows or its session is read by anyone.
                idleUnread = true
            }
        }
    }

    /**
     * Reports the session's latest idle transition as viewed while this chat is on screen, once per
     * idle, like the desktop app. A session already viewed at that idle makes no request; a failed
     * one (an older server, a dropped connection) is retried by the next load or visit.
     */
    private fun reportViewed() {
        if (!chatVisible.value) return
        val idle = sessionIdleAt ?: return
        val viewed = sessionViewedAt
        if (viewed != null && viewed >= idle) return
        if (reportedViewedAt == idle) return
        reportedViewedAt = idle
        viewModelScope.launch {
            sessions.markViewed(sessionId, idle)
                .onSuccess { sessionViewedAt = idle }
                .onFailure { if (reportedViewedAt == idle) reportedViewedAt = null }
        }
    }

    /**
     * The server streams a `bash` tool's output only to its shell, not to the event stream:
     * while the tool runs, its shell output is read every [liveOutputIntervalMs] (setting).
     * The shell is found as described in [LiveShells].
     */
    private fun followShells(visible: List<Message>) {
        val running = if (currentState.live?.shell == true) runningShells(visible) else emptyMap()
        // Ended, or now known to print to another shell.
        liveJobs.keys.filter { running[it] != toolShells[it] }.forEach { callId ->
            liveJobs.remove(callId)?.cancel()
            liveOutput.remove(callId)
        }
        toolShells.clear()
        toolShells.putAll(running)
        running.forEach { (callId, shellId) ->
            if (callId in liveJobs) return@forEach
            // Registered before it starts: the first read can rebuild, and with it call this again.
            val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
                var cursor = 0L
                while (true) {
                    // Hidden, offline or with the server unreachable, a read cannot show anything.
                    combine(chatVisible, events.connection) { shown, link -> shown && link == ConnectionState.Connected }.first { it }
                    val directory = currentState.directory
                    chat.shellOutput(directory, shellId, cursor).onSuccess { page ->
                        if (page.text.isNotEmpty()) {
                            liveOutput[callId] = liveOutput[callId].orEmpty() + page.text
                            cursor = page.cursor
                            rebuild()
                        }
                    }
                    delay(liveOutputIntervalMs)
                }
            }
            liveJobs[callId] = job
            job.start()
        }
    }

    /** Shell ids of the running `bash` tools, by call id; remembered, as a reload drops them from the metadata. */
    private fun runningShells(visible: List<Message>): Map<String, String> {
        val running = visible.asSequence()
            .filterIsInstance<Message.Assistant>()
            .flatMap { it.parts }
            .filterIsInstance<Part.Tool>()
            .filter { it.status == ToolStatus.Running }
            .toList()
        return LiveShells.match(sessionId, running, currentState.work.commands, toolShells)
    }

    private fun rebuild() {
        // Until the stored transcript is read, the rows of the last visit stay.
        if (preview != null) {
            if (!transcriptLoaded) return showPreviewWithLive()
            preview = null
            previewRows = emptyList()
        }
        val state = currentState
        val visible = visibleMessages()
        val reverted = messages.subList(visible.size, messages.size).count { it is Message.User }
        // Queued prompts show above the composer instead of as pending bubbles.
        val queuedIds = state.queued.mapTo(HashSet()) { it.id }
        val shown = if (queuedIds.isEmpty()) visible else visible.filterNot { it is Message.User && it.id in queuedIds }
        followShells(shown)
        // Before the catalog is read, the models the last visit named keep their names.
        val models = state.models
        val named = models.isNotEmpty() || keptLabels.isEmpty()
        val modelLabel: (ModelRef) -> ModelLabel = if (named) models::labelFor else { ref -> keptLabels[ref.key] ?: models.labelFor(ref) }
        val items = chatItems.build(
            withLiveOutput(withToolMedia(withImages(withSentImages(shown)))),
            state.running,
            showReasoning,
            modelLabel,
            labels = if (named) models else keptLabels,
            groupActivity,
            groupThoughts,
        ).let(::withoutOpenHead)
        val backgroundable = BackgroundableWork.find(visible)?.takeIf { it.key !in movedToBackground }
        val compactions = visible.filterIsInstance<Message.Notice>()
            .filter { it.kind == NoticeKind.Compacting || it.kind == NoticeKind.Compaction }
        val requestedWith = compactRequestedWith
        if (requestedWith != null && compactions.count { it.kind == NoticeKind.Compaction } > requestedWith) {
            compactRequestedWith = null
        }
        val compacting = compactRequestedWith != null || compactions.lastOrNull()?.kind == NoticeKind.Compacting
        updateState {
            it.copy(
                items = items,
                revertedCount = reverted,
                canUndo = visible.any { it is Message.User && !it.pending && !it.id.startsWith(LOCAL_PREFIX) } ||
                    (visible.isNotEmpty() && currentState.hasOlder),
                canRedo = revertMessageId != null,
                backgroundable = backgroundable,
                context = SessionInsights.context(visible, state.models),
                compacting = compacting,
                vcs = vcsLine(visible),
                search = it.search?.let { search -> withLocations(search, items) },
                // An open index follows the prompts sent, undone or loaded meanwhile.
                promptIndex = it.promptIndex?.copy(entries = promptEntries(visible, queuedIds)),
                // The session took the prompt, or it was removed elsewhere: its actions close.
                queuedActions = it.queuedActions?.let { open -> queuedActions(open.id) },
            )
        }
        requestScan(query = false)
        // The revert point is older than the loaded history: bring it in so the chat is not blank.
        if (revertMessageId != null && visible.isEmpty() && messages.isNotEmpty()) loadOlder()
    }

    /**
     * Prompts sent from here already have their images on the device, so the thumbnails do not
     * blink when a prompt is confirmed. Local prompts are matched to their copies in [server] by
     * text like [localPending] (inbox ones were matched by id when enqueued) and shown with
     * their images until the server's copy has its own ([withSentImages]). Then the images go to
     * [images], as the message cache drops their payload, instead of being fetched again.
     */
    private fun keepSentImages(server: List<Message>) {
        val recent = server.takeLast(LOCAL_MATCH_WINDOW).filterIsInstance<Message.User>()
        messages.forEach { sent ->
            if (sent !is Message.User || sent.images.isEmpty() || !sent.id.startsWith(LOCAL_PREFIX)) return@forEach
            recent.lastOrNull { it.text.trim() == sent.text }?.let { confirmed -> sentImages.getOrPut(confirmed.id) { sent.images } }
        }
        if (sentImages.isEmpty()) return
        val users = server.filterIsInstance<Message.User>().filter { it.id in sentImages }.associateBy { it.id }
        sentImages.entries.removeAll { (id, sent) ->
            val confirmed = users[id] ?: return@removeAll false
            // The same images in the same order; mentioned image files would add more on the server.
            if (confirmed.images.size == sent.size && confirmed.images.any { it.dataUri == null }) images.put(id, sent.map { it.dataUri })
            confirmed.images.size >= sent.size
        }
    }

    /** [withSentImages] of each message. */
    private fun withSentImages(visible: List<Message>): List<Message> =
        if (sentImages.isEmpty()) visible else visible.map { if (it is Message.User) withSentImages(it) else it }

    /** [message] with the images it was sent with from here, while the server's copy lacks them or their payload. */
    private fun withSentImages(message: Message.User): Message.User {
        val sent = sentImages[message.id] ?: return message
        return when {
            message.images.size < sent.size -> message.copy(images = sent)
            message.images.size == sent.size && message.images.any { it.dataUri == null } ->
                message.copy(images = message.images.mapIndexed { i, image -> image.copy(dataUri = image.dataUri ?: sent[i].dataUri) })
            else -> message
        }
    }

    /** Local optimistic prompts and live streaming state not yet reflected by [server]. */
    private fun localPending(server: List<Message>): List<Message> {
        val serverTexts = server.takeLast(LOCAL_MATCH_WINDOW).filterIsInstance<Message.User>().mapTo(HashSet()) { it.text.trim() }
        return messages.filter { message ->
            when {
                message is Message.User && message.id.startsWith(LOCAL_PREFIX) ->
                    message.text !in serverTexts && message.id !in acceptedCommands
                else -> true
            }
        }
    }

    /**
     * The session's model, then those this device sent prompts with, then the models of recently
     * updated sessions, then this transcript's. A model picked but not sent yet does not move up.
     */
    private fun recentModels(): List<ModelRef> {
        val fromTranscript = messages.asReversed().filterIsInstance<Message.Assistant>().map { it.model }
        return (listOfNotNull(sessionModel) + recents.recent() + recentFromSessions + fromTranscript)
            .distinctBy { it.key }
            .take(settings.settings.value.recentModels)
    }

    private fun send() {
        val state = currentState
        if (!state.canSend) return
        val text = state.draft.trim()
        val review = state.reviewDraft
        if (state.isBtw) return sendBtw()
        // With a review the message is a prompt, whatever its text starts with.
        if (review.isEmpty()) Completions.shell(text)?.let { return runShell(it, text) }
        val slash = if (review.isEmpty()) Completions.slash(text) else null
        Completions.Builtin.of(slash?.name)?.let { return runBuiltin(it) }
        val command = slash?.name?.takeIf { name -> state.commands.any { it.name == name } }
        val arguments = slash?.arguments.orEmpty()
        val attachments = state.attachments.map { it.copy(caption = it.caption?.trim()?.takeIf(String::isNotEmpty)) }
        val references = state.references.filter { text.contains(it.mention) }
        val reviewText = review.takeIf { it.isNotEmpty() }?.let { reviewPrompt(it, state.directory) }
        // Captions join the text sent after the references, and the review comes last so the
        // transcript can show it as a card; the draft kept for a retry stays without them.
        val sentText = { native: Boolean ->
            val prompt = promptWithCaptions(ReferenceText.append(text, references, native), attachments)
            reviewText?.let { withReview(prompt, it) } ?: prompt
        }
        // Queueing by default is for a working agent: an idle one takes the message, and what was picked, at once.
        val delivery = if (state.running || state.delivery != defaultDelivery) state.delivery else PromptDelivery.Steer
        val revert = revertMessageId
        val local = Message.User(
            "$LOCAL_PREFIX${localIds++}",
            clock(),
            if (command != null) ReferenceText.append(text, references, state.nativeReferences) else sentText(state.nativeReferences),
            pending = true,
            attachments = attachments.size,
            // Shown at once, while they upload.
            images = attachments.sentImages(),
            files = attachments.filter { it.mention != null }.map { it.uri.removePrefix("file://") },
        )
        val reverted = takeReverted()
        messages = messages + local
        if (review.isNotEmpty()) reviews.updateAttached(serverId, sessionId) { emptyList() }
        updateState {
            it.copy(
                draft = "",
                attachments = emptyList(),
                references = emptyList(),
                reviewDraft = emptyList(),
                suggestions = emptyList(),
                mentionMenu = null,
                sending = true,
            )
        }
        rebuild()
        sendEffect(ChatEffect.PromptSent)
        viewModelScope.launch {
            var committed = revert == null
            val settle: (suspend () -> Result<Unit>)? = revert?.let { { chat.commitRevert(sessionId).onSuccess { committed = true } } }
            val deliver: suspend (Boolean) -> Result<Unit> = { native ->
                val nativeReferences = ReferenceText.nativeOnly(references, native)
                if (command != null) {
                    val sentArguments = promptWithCaptions(ReferenceText.append(arguments, references, native), attachments)
                    chat.command(sessionId, command, sentArguments, delivery, attachments, nativeReferences)
                } else {
                    chat.prompt(sessionId, sentText(native), delivery, attachments, nativeReferences)
                }
            }
            val result = prepareSend(apply = delivery == PromptDelivery.Steer, settle).fold(
                onSuccess = { deliverReferences(local.id, text, references, deliver, if (command != null) null else sentText) },
                onFailure = { Result.failure(it) },
            )
            result.fold(
                onSuccess = {
                    if (command != null) acceptedCommands += local.id
                    sent()
                    updateState { s ->
                        // The sent images' other encodings are no longer needed; a failed send keeps them for the retry.
                        val attached = (s.attachments + s.pickedImages).mapTo(HashSet()) { it.uri }
                        s.copy(sending = false, running = true, composerImages = s.composerImages.filterKeys { it in attached })
                    }
                    rebuild()
                    scheduleReload()
                    hideKeyboardIfWanted()
                },
                onFailure = { error ->
                    messages = messages.filterNot { it.id == local.id }
                    if (revert != null && !committed) restoreReverted(revert, reverted)
                    val restored = if (review.isEmpty()) emptyList() else reviews.updateAttached(serverId, sessionId) { it.ifEmpty { review } }
                    updateState {
                        it.copy(
                            sending = false,
                            draft = if (it.draft.isEmpty()) text else it.draft,
                            attachments = if (it.attachments.isEmpty()) attachments else it.attachments,
                            references = if (it.draft.isEmpty()) references else it.references,
                            reviewDraft = restored.ifEmpty { it.reviewDraft },
                        )
                    }
                    rebuild()
                    sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                },
            )
        }
    }

    /**
     * `!command`: runs it in the session's shell like the TUI. Its output joins the transcript
     * through the event stream; attachments stay in the composer for the next prompt.
     */
    private fun runShell(command: String, draft: String) {
        val revert = revertMessageId
        val reverted = takeReverted()
        updateState { it.copy(draft = "", suggestions = emptyList(), sending = true) }
        rebuild()
        sendEffect(ChatEffect.PromptSent)
        viewModelScope.launch {
            var committed = revert == null
            // Like OpenCode Desktop, a shell command runs with the session's selection.
            val ready = prepareSend(apply = false, revert?.let { { chat.commitRevert(sessionId).onSuccess { committed = true } } })
            // The server answers when the command exits; the composer is free again at once.
            updateState { it.copy(sending = false) }
            ready.fold(onSuccess = { chat.shell(sessionId, command) }, onFailure = { Result.failure(it) }).fold(
                onSuccess = {
                    scheduleReload()
                    hideKeyboardIfWanted()
                },
                onFailure = { error ->
                    if (revert != null && !committed) restoreReverted(revert, reverted)
                    rebuild()
                    updateState { if (it.draft.isEmpty()) it.copy(draft = draft) else it }
                    sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                },
            )
        }
    }

    private fun runBuiltin(builtin: Completions.Builtin) {
        if (currentState.creatingSession) return
        if (builtin == Completions.Builtin.Btw) return sendBtw(command = true)
        val draft = currentState.draft
        updateState { it.copy(draft = "", suggestions = emptyList()) }
        when (builtin) {
            Completions.Builtin.Btw -> Unit // Handled before clearing the draft.
            Completions.Builtin.New -> newSession(draft)
            Completions.Builtin.Undo -> undo()
            Completions.Builtin.Redo -> restoreRevert()
            Completions.Builtin.Compact -> compact()
            Completions.Builtin.Fork -> fork(null)
            Completions.Builtin.Mcps -> onEvent(ChatEvent.OpenMcps)
            Completions.Builtin.Connect -> onEvent(ChatEvent.OpenProviders)
        }
    }

    private fun sendBtw(command: Boolean = false) {
        val state = currentState
        if (state.btw?.loading == true) return
        if (state.attachments.isNotEmpty() || state.references.isNotEmpty()) {
            sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_btw_text_only)))
            return
        }
        val slash = Completions.slash(state.draft.trim())
        val question = if (command || slash?.name == "btw") slash?.arguments.orEmpty() else state.draft.trim()
        updateState { it.copy(draft = "", suggestions = emptyList(), btwMode = false) }
        if (question.isBlank()) {
            btwMemory.put(serverId, sessionId, BtwState())
            updateState { it.copy(btw = btwMemory.get(serverId, sessionId), btwOpen = true) }
        } else {
            sendEffect(ChatEffect.BtwSent)
            askBtw(question)
        }
    }

    private fun dismissBtw() {
        btwMemory.remove(serverId, sessionId)
        updateState { it.copy(btw = btwMemory.get(serverId, sessionId), btwOpen = false) }
    }

    /** Returns false when the side question could not start, for example while another is answered. */
    private fun askBtw(question: String): Boolean {
        val started = btwMemory.ask(serverId, sessionId, question) {
            val instructions = "The user is asking a quick side question about the conversation so far. " +
                "Answer directly and concisely in markdown from what you already know. " +
                "Do not call any tools and do not take any actions."
            chat.generate(sessionId, "$instructions\n\n$question", serverId = serverId.takeIf { it.isNotEmpty() })
        }
        updateState { it.copy(btw = btwMemory.get(serverId, sessionId)) }
        return started
    }

    private fun exportSession(save: Boolean) {
        if (!currentState.menuReady || currentState.exporting) return
        val title = currentState.title
        val format = currentState.exportFormat
        updateState { it.copy(exporting = true, exportPhase = ExportPhase.PreparingFile, exportFraction = null) }
        viewModelScope.launch {
            val progress: suspend (SessionExportProgress) -> Unit = { progress ->
                val phase = when (progress.stage) {
                    SessionExportStage.WaitingForServer -> ExportPhase.WaitingForServer
                    SessionExportStage.Downloading -> ExportPhase.Downloading
                    SessionExportStage.Decoding, SessionExportStage.Preparing -> ExportPhase.Decoding
                    SessionExportStage.PreparingMessages -> ExportPhase.PreparingMessages
                }
                withContext(Dispatchers.Main.immediate) { updateState { it.copy(exportPhase = phase, exportFraction = progress.fraction) } }
            }
            val content = when (format) {
                TranscriptFormat.Markdown -> sessions.export(sessionId, progress).map { messages ->
                    updateState { it.copy(exportPhase = ExportPhase.PreparingMarkdown, exportFraction = null) }
                    withContext(exportDispatcher) {
                        transcriptMarkdown(title, messages) { completed, total ->
                            val fraction = SessionExportProgress(SessionExportStage.Preparing, completed, total).fraction
                            withContext(Dispatchers.Main.immediate) { updateState { it.copy(exportFraction = fraction) } }
                        }
                    }
                }
                TranscriptFormat.Json -> sessions.exportJson(sessionId, progress)
            }
            content.fold(
                onSuccess = { text ->
                    updateState { it.copy(exportPhase = ExportPhase.PreparingFile, exportFraction = null) }
                    sendEffect(ChatEffect.ExportTranscript(TranscriptFile(title, text, format), save))
                },
                onFailure = { error ->
                    updateState { it.copy(exporting = false) }
                    sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                },
            )
        }
    }

    /**
     * A fresh session in this folder, without history. The server resolves its agent; its model
     * follows the "Model for new chats" setting, as in the New session sheet.
     */
    private fun newSession(draft: String) {
        val directory = currentState.directory
        updateState { it.copy(creatingSession = true) }
        viewModelScope.launch {
            sessions.create(directory, agent = null, model = modelForNewChat(directory, settings, catalog, recents, sessions)).fold(
                onSuccess = { session ->
                    updateState { it.copy(creatingSession = false) }
                    sendEffect(ChatEffect.OpenSession(session.id))
                },
                onFailure = { error ->
                    updateState { it.copy(creatingSession = false, draft = it.draft.ifEmpty { draft }) }
                    sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                },
            )
        }
    }

    /**
     * `/undo`: reverts the last prompt, like the OpenCode TUI. A long turn can push the prompt
     * before it out of the loaded history; then it is looked up on the server.
     */
    private fun undo() {
        if (currentState.reverting) return
        val last = visibleMessages().lastOrNull { it is Message.User && !it.pending && !it.id.startsWith(LOCAL_PREFIX) } as? Message.User
        if (last != null) return revert(last)
        updateState { it.copy(reverting = true) }
        viewModelScope.launch {
            val previous = chat.previousPrompt(sessionId, revertMessageId).getOrElse { error ->
                updateState { it.copy(reverting = false) }
                sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                return@launch
            }
            updateState { it.copy(reverting = false) }
            if (previous == null) sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_nothing_to_undo))) else revert(previous)
        }
    }

    private fun revert(messageId: String) {
        (messages.firstOrNull { it.id == messageId } as? Message.User)?.let(::revert)
    }

    private fun revert(message: Message.User) {
        val messageId = message.id
        if (currentState.reverting) return
        // Undoing one more prompt: Restore brings them all back, so the message box of before the first counts.
        val earlier = undoneComposer?.takeIf { it.messageId == revertMessageId }
        updateState { it.copy(reverting = true) }
        viewModelScope.launch {
            // The server refuses to revert a busy session: stop it first.
            if (currentState.running) {
                chat.interrupt(sessionId)
                chat.awaitIdle(sessionId)
            }
            chat.revert(sessionId, messageId).fold(
                onSuccess = {
                    revertMessageId = messageId
                    val restored = restoredImages(message)
                    val openKeyboard = currentState.openKeyboardAfterUndo
                    val before = currentState
                    undoneComposer = UndoneComposer(
                        messageId = messageId,
                        text = message.text,
                        draftBefore = if (earlier?.owns(before.draft) == true) earlier.draftBefore else before.draft,
                        images = earlier?.images.orEmpty() + restored.filter { image -> before.attachments.none { it.uri == image.uri } },
                    )
                    updateState { s ->
                        s.copy(
                            reverting = false,
                            draft = message.text,
                            attachments = (s.attachments + restored).distinctBy { it.uri },
                            composerFocus = if (openKeyboard) s.composerFocus + 1 else s.composerFocus,
                        )
                    }
                    rebuild()
                    // The message box may still hold the focus from before, which reopens the keyboard.
                    if (!openKeyboard) sendEffect(ChatEffect.HideKeyboard)
                },
                onFailure = { error ->
                    updateState { it.copy(reverting = false) }
                    sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                },
            )
        }
    }

    /** The images of an undone prompt, back in the composer like its text; those not available are skipped. */
    private suspend fun restoredImages(undone: Message.User): List<PromptAttachment> {
        val message = withSentImages(undone)
        if (message.images.isEmpty()) return emptyList()
        // The server needs the content: a cached file is fetched again like a dropped payload.
        val known = message.images.map { image -> image.dataUri?.takeUnless(CachedMedia::isCached) }
        val uris = if (known.all { it != null }) known
        else images.get(message.id) ?: chat.messageImages(sessionId, message.id).getOrNull().orEmpty()
        return message.images.mapIndexedNotNull { i, image ->
            val uri = known[i] ?: uris.getOrNull(i) ?: return@mapIndexedNotNull null
            PromptAttachment(uri = uri, name = image.name ?: "image-${i + 1}", mime = image.mime)
        }
    }

    /**
     * Like the OpenCode TUI: the fork holds the history before [messageId], whose text waits in
     * its composer; `/fork` (null) copies the whole session.
     */
    private fun fork(messageId: String?) {
        if (currentState.forking || messageId?.startsWith(LOCAL_PREFIX) == true) return
        val message = messageId?.let { id -> messages.firstOrNull { it.id == id } as? Message.User ?: return }
        updateState { it.copy(forking = true) }
        viewModelScope.launch {
            sessions.fork(sessionId, messageId).fold(
                onSuccess = { fork ->
                    message?.let { drafts.save(fork.id, it.text) }
                    updateState { it.copy(forking = false) }
                    sendEffect(ChatEffect.OpenSession(fork.id))
                },
                onFailure = { error ->
                    updateState { it.copy(forking = false) }
                    sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                },
            )
        }
    }

    private fun restoreRevert() {
        val previous = revertMessageId
        if (previous == null) {
            sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_nothing_to_redo)))
            return
        }
        // Opened again since the undo, the chat only knows the prompt it put in the kept draft.
        val undone = undoneComposer?.takeIf { it.messageId == previous }
            ?: (messages.firstOrNull { it.id == previous } as? Message.User)?.let { UndoneComposer(previous, it.text) }
        revertMessageId = null
        rebuild()
        viewModelScope.launch {
            chat.clearRevert(sessionId).onSuccess {
                if (undone != null) takeBackUndone(undone)
            }.onFailure { error ->
                revertMessageId = previous
                rebuild()
                sendEffect(ChatEffect.ShowMessage(error.toUiText()))
            }
        }
    }

    /** The message box as it was before the undo; one written in since then is the user's and stays. */
    private fun takeBackUndone(undone: UndoneComposer) = updateState { s ->
        if (undone.owns(s.draft)) s.copy(draft = undone.draftBefore, attachments = s.attachments - undone.images.toSet()) else s
    }

    /**
     * The undo of [messageId] put [text] and [images] in the message box, in place of [draftBefore].
     */
    private class UndoneComposer(
        val messageId: String,
        val text: String,
        val draftBefore: String = "",
        val images: List<PromptAttachment> = emptyList(),
    ) {
        /** [draft] is still what the undo left, or nothing: a command such as `/redo` empties the box. */
        fun owns(draft: String): Boolean = draft == text || draft.isEmpty()
    }

    /** Offers `/` commands at the start of the draft and `@` files for the word being typed. */
    private fun updateSuggestions(draft: String) {
        suggestJob?.cancel()
        if (Completions.shell(draft) != null) {
            if (currentState.suggestions.isNotEmpty() || currentState.mentionMenu != null) {
                updateState { it.copy(suggestions = emptyList(), mentionMenu = null) }
            }
            return
        }
        Completions.slashSuggestions(draft, currentState.commands)?.let { commands ->
            updateState { it.copy(suggestions = commands, mentionMenu = null) }
            return
        }
        val query = Completions.mentionQuery(draft)
        val directory = currentState.directory
        if (query == null || directory.isEmpty()) {
            if (currentState.suggestions.isNotEmpty() || currentState.mentionMenu != null) {
                updateState { it.copy(suggestions = emptyList(), mentionMenu = null) }
            }
            return
        }
        val filter = currentState.mentionMenu?.filter
        updateState { it.copy(mentionMenu = MentionMenu(filter, searching = true)) }
        suggestJob = viewModelScope.launch {
            delay(SUGGEST_DEBOUNCE_MS)
            val found = mentions.suggest(serverId, directory, sessionId, query, filter)
            updateState { it.copy(suggestions = found, mentionMenu = it.mentionMenu?.copy(searching = false)) }
        }
    }

    /**
     * Sends with agents and skills as server references. A refusal (400, for example a skill removed
     * since it was listed) sends them once more as text and tells the user; after that, the
     * prompts of this chat write them as text.
     */
    private suspend fun deliverReferences(
        localId: String,
        text: String,
        references: List<PromptReference>,
        deliver: suspend (Boolean) -> Result<Unit>,
        /** The text the prompt is sent with, by whether references go natively; [text] with them by default. */
        sentText: ((Boolean) -> String)? = null,
    ): Result<Unit> {
        val native = currentState.nativeReferences
        val first = deliver(native)
        val refused = (first.exceptionOrNull() as? OpenCodeError.Server)?.status == 400
        if (!native || !refused || ReferenceText.nativeOnly(references, native = true).isEmpty()) return first
        // Once at most; a prompt that fails for another reason keeps the references for the next one.
        return deliver(false).onSuccess {
            updateState { it.copy(nativeReferences = false) }
            val sent = sentText?.invoke(false) ?: ReferenceText.append(text, references, native = false)
            messages = messages.map { if (it.id == localId && it is Message.User) it.copy(text = sent) else it }
            sendEffect(ChatEffect.ShowMessage(UiText.Resource(Res.string.mentions_sent_as_text)))
        }
    }

    private fun pickSuggestion(suggestion: Suggestion) {
        suggestJob?.cancel()
        val state = currentState
        when (suggestion) {
            // Built-ins run on tap, like the TUI; server commands may take arguments.
            is Suggestion.Slash -> Completions.Builtin.of(suggestion.name)?.let(::runBuiltin)
                ?: updateState { it.copy(draft = "/${suggestion.name} ", suggestions = emptyList()) }
            is Suggestion.File -> {
                val (draft, attachment) = Completions.pickFile(state.draft, state.directory, suggestion.path) ?: return
                updateState { s ->
                    s.copy(
                        draft = draft,
                        suggestions = emptyList(),
                        mentionMenu = null,
                        attachments = s.attachments.filterNot { it.uri == attachment.uri } + attachment,
                    )
                }
                mentions.used(serverId, state.directory, suggestion)
            }
            is Suggestion.Agent -> pickReference(suggestion, PromptReference.Agent(suggestion.name, "@${suggestion.name}"))
            is Suggestion.Skill -> pickReference(suggestion, PromptReference.Skill(suggestion.id, suggestion.name, "@${suggestion.name}"))
            is Suggestion.Session ->
                pickReference(suggestion, PromptReference.Session(suggestion.id, suggestion.title, sessionMention(suggestion.title)))
        }
    }

    private fun pickReference(suggestion: Suggestion, reference: PromptReference) {
        val draft = Completions.replaceMention(currentState.draft, reference.mention) ?: return
        updateState { s ->
            s.copy(
                draft = draft,
                suggestions = emptyList(),
                mentionMenu = null,
                references = s.references.filterNot { it.mention == reference.mention } + reference,
            )
        }
        mentions.used(serverId, currentState.directory, suggestion)
    }

    /** The session [step] places away from this one in the session list, for swiping. */
    private fun neighbor(step: Int): SessionPeek? {
        val order = sessions.browseOrder()
        val index = order.indexOf(sessionId).takeIf { it >= 0 } ?: return null
        val id = order.getOrNull(index + step) ?: return null
        return SessionPeek(id, sessions.cached(id)?.title.orEmpty())
    }

    /**
     * Reads the branch of the project, then its changed files for the header. Without them in
     * the header nothing is asked unless [force]d by the changes sheet, which needs to know
     * whether the folder is a repository.
     */
    private fun preferredDiffScope(): ChangesScope =
        if (defaultDiffScope == ChangesScope.Folder && inRepository == true) ChangesScope.Folder else ChangesScope.Session

    private fun refreshBranch(force: Boolean = false, openPreferredDiff: Boolean = false) {
        val directory = currentState.directory
        if ((!vcsInHeader && !force) || directory.isEmpty()) return
        branchJob?.cancel()
        branchJob = viewModelScope.launch {
            vcs.branch(directory).onSuccess { found ->
                inRepository = found != null
                branch = found
                updateState { it.copy(folderChanges = found != null) }
                if (found != null && vcsInHeader) loadChangedFiles(directory) else showVcs()
            }
            if (openPreferredDiff && currentState.changes == null) loadChanges(preferredDiffScope())
        }
    }

    /** Files change with every step: re-read once the step settles and the chat shows. Not needed outside a repository. */
    private fun refreshChangedFiles() {
        val directory = currentState.directory
        if (!vcsInHeader || inRepository != true || directory.isEmpty()) return
        changedJob?.cancel()
        changedJob = viewModelScope.launch {
            delay(RELOAD_DEBOUNCE_MS)
            chatVisible.first { it }
            loadChangedFiles(directory)
        }
    }

    /** Reads the open changes sheet again, when the chat shows. */
    private fun refreshOpenChanges() {
        openChangesJob?.cancel()
        openChangesJob = viewModelScope.launch {
            chatVisible.first { it }
            currentState.changes?.let { loadChanges(it.scope) }
        }
    }

    private suspend fun loadChangedFiles(directory: String) {
        vcs.changedFiles(directory).onSuccess { files ->
            changedFiles = files.size
            showVcs()
        }
    }

    private fun onBranchChanged(event: ServerEvent.BranchChanged) {
        if (event.directory != currentState.directory) return
        if (inRepository != true) return refreshBranch()
        branch = branch?.copy(current = event.branch) ?: VcsBranch(event.branch, null)
        showVcs()
        // Another branch has another working copy.
        refreshChangedFiles()
        currentState.changes?.takeIf { it.scope == ChangesScope.Folder }?.let { loadChanges(it.scope) }
    }

    private fun showVcs() = updateState { it.copy(vcs = vcsLine(visibleMessages())) }

    private fun vcsLine(visible: List<Message>): VcsLine? {
        if (!vcsInHeader) return null
        val folder = headerFolder(headerLine, currentState.directory)
        return when (inRepository) {
            true -> VcsLine(folder, branch?.current, changedFiles)
            false -> agentEditedFiles(visible).takeIf { it > 0 }?.let { VcsLine(folder, null, it, agentEdits = true) }
            null -> null
        }
    }

    /** Distinct files the agent's edit, write and patch tools changed. */
    private fun agentEditedFiles(visible: List<Message>): Int = visible.asSequence()
        .filterIsInstance<Message.Assistant>()
        .flatMap { it.parts }
        .filterIsInstance<Part.Tool>()
        .filter { it.status == ToolStatus.Completed }
        .flatMap { it.diffs }
        .mapTo(HashSet()) { it.path }
        .size

    private fun refreshMcps() {
        if (currentState.mcps == null || currentState.directory.isEmpty()) return
        mcpJob?.cancel()
        updateState { it.copy(mcps = it.mcps?.copy(loading = true, error = null)) }
        val directory = currentState.directory
        mcpJob = viewModelScope.launch {
            mcps.list(directory).fold(
                onSuccess = { servers -> updateState { it.copy(mcps = it.mcps?.copy(servers = servers, loading = false)) } },
                onFailure = { error ->
                    updateState { it.copy(mcps = it.mcps?.copy(loading = false, error = error.toUiText())) }
                },
            )
        }
    }

    private fun setMcpConnected(name: String, connected: Boolean) {
        if (currentState.mcps?.servers?.none { it.name == name } != false || !changingMcps.add(name)) return
        val directory = currentState.directory
        updateState { it.copy(mcps = it.mcps?.copy(changing = changingMcps.toSet())) }
        viewModelScope.launch {
            try {
                mcps.setConnected(directory, name, connected).onFailure { error ->
                    sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                }
            } finally {
                changingMcps.remove(name)
                updateState { it.copy(mcps = it.mcps?.copy(changing = changingMcps.toSet())) }
            }
            // A successful HTTP response need not mean connected (e.g. OAuth is required).
            refreshMcps()
        }
    }

    private fun compact() {
        if (currentState.compacting) return
        compactRequestedWith = messages.count { it is Message.Notice && it.kind == NoticeKind.Compaction }
        updateState { it.copy(compacting = true) }
        viewModelScope.launch {
            chat.compact(sessionId).fold(
                onSuccess = { scheduleReload() },
                onFailure = { error ->
                    compactRequestedWith = null
                    updateState { it.copy(compacting = false) }
                    sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                },
            )
        }
    }

    private fun moveToBackground() {
        val work = currentState.backgroundable ?: return
        movedToBackground += work.key
        updateState { it.copy(backgroundable = null) }
        viewModelScope.launch {
            chat.background(sessionId).onFailure { error ->
                movedToBackground -= work.key
                rebuild()
                sendEffect(ChatEffect.ShowMessage(error.toUiText()))
            }
        }
    }

    private fun stop() {
        if (currentState.stopping) return
        updateState { it.copy(stopping = true) }
        viewModelScope.launch {
            chat.interrupt(sessionId).onFailure { error ->
                updateState { it.copy(stopping = false) }
                sendEffect(ChatEffect.ShowMessage(error.toUiText()))
            }
        }
    }

    private fun selectAgent(agent: String) {
        if (agent == currentState.agent) return
        if (selectionApply == SelectionApply.NextMessage) {
            pendingAgent = agent.takeIf { it != sessionAgent }
            // Like OpenCode Desktop, an agent with a configured model brings it along unless one was picked.
            if (!modelPicked) {
                pendingModel = configuredModel(agent)?.takeIf { pendingAgent != null && it != sessionModel }
            }
            showSelection()
            return
        }
        // A choice left pending before the setting changed gives way to this one.
        pendingAgent = null
        val previous = sessionAgent
        sessionSelection(agent, null)
        viewModelScope.launch {
            chat.switchAgent(sessionId, agent).onFailure { error ->
                if (sessionAgent == agent) sessionAgent = previous
                showSelection()
                sendEffect(ChatEffect.ShowMessage(error.toUiText()))
            }
        }
    }

    /** The model [agent] is configured with on the server, when it is available. */
    private fun configuredModel(agent: String): ModelRef? {
        val model = currentState.agents.firstOrNull { it.id == agent }?.model ?: return null
        return model.takeIf { currentState.models.any { it.ref.key == model.key } }
    }

    private fun selectModel(model: ModelRef) {
        val previous = currentState.model
        if (currentState.closeModelPickerOnSelect) updateState { it.copy(modelSheetOpen = false) }
        // Picking the same model again keeps its variant; another one gets the reasoning level it
        // was last used with on this server, when it still offers it, else its default.
        if (model.key != previous?.key) switchModel(model.copy(variant = rememberedVariant(model)))
    }

    private fun rememberedVariant(model: ModelRef): String? {
        val offered = currentState.models.firstOrNull { it.ref.key == model.key }?.variants.orEmpty()
        return (currentState.recentModels + recents.recent()).firstOrNull { it.key == model.key }?.variant?.takeIf { it in offered }
    }

    /** Changes the reasoning level of the current model; the sheet stays open. */
    private fun selectVariant(variant: String?) {
        val current = currentState.model ?: return
        if (variant != current.variant) switchModel(current.copy(variant = variant))
    }

    private fun switchModel(model: ModelRef) {
        if (selectionApply == SelectionApply.NextMessage) {
            pendingModel = model.takeIf { it != sessionModel }
            modelPicked = pendingModel != null
            showSelection()
            return
        }
        pendingModel = null
        val previous = sessionModel
        sessionSelection(null, model)
        viewModelScope.launch {
            chat.switchModel(sessionId, model).onFailure { error ->
                if (sessionModel == model) sessionModel = previous
                showSelection()
                sendEffect(ChatEffect.ShowMessage(error.toUiText()))
            }
        }
    }

    /**
     * The agent and model reported by the server; null keeps what was known. A selection picked
     * but not sent yet stays shown over them.
     */
    private fun sessionSelection(agent: String?, model: ModelRef?) {
        if (agent != null) sessionAgent = agent
        if (model != null) sessionModel = model
        if (pendingAgent == sessionAgent) pendingAgent = null
        if (pendingModel == sessionModel) pendingModel = null
        showSelection()
    }

    /** Shows the agent and model the next prompt will use. */
    private fun showSelection() {
        if (pendingModel == null) modelPicked = false
        updateState { it.copy(agent = pendingAgent ?: sessionAgent, model = pendingModel ?: sessionModel) }
    }

    /**
     * Runs before a prompt, command or shell command. When [apply] is set, the selection picked
     * in the composer is applied in OpenCode Desktop's order: the agent, then [settle] when
     * given (committing a staged revert, which would otherwise delete the model switch), then
     * the model. What was applied stops being pending, so after a failure only the rest is
     * applied on the next try. Like Desktop, only a steered prompt or command applies it: a
     * queued one must not reconfigure the work it waits behind, and a shell command runs with
     * the session's selection, so the choice stays pending for the next steered prompt.
     */
    private suspend fun prepareSend(apply: Boolean, settle: (suspend () -> Result<Unit>)?): Result<Unit> {
        if (!apply) return settle?.invoke() ?: Result.success(Unit)
        pendingAgent?.let { agent ->
            chat.switchAgent(sessionId, agent).onFailure { return Result.failure(it) }
            sessionSelection(agent, null)
        }
        settle?.invoke()?.onFailure { return Result.failure(it) }
        pendingModel?.let { model ->
            chat.switchModel(sessionId, model).onFailure { return Result.failure(it) }
            sessionSelection(null, model)
        }
        return Result.success(Unit)
    }

    /** A prompt went out: its model becomes the most recently used one. */
    private fun sent() {
        sessionModel?.let(recents::used)
        updateState { it.copy(recentModels = recentModels()) }
    }

    /**
     * After a message reached the server, closes the keyboard when the setting asks to; never over
     * a new message typed while it was sending. A failed send keeps the text and the keyboard.
     */
    private fun hideKeyboardIfWanted() {
        if (currentState.hideKeyboardAfterSend && currentState.draft.isEmpty()) sendEffect(ChatEffect.HideKeyboard)
    }

    /** Whether [directory] is a repository, asking only when the header has not found out yet. */
    private suspend fun isRepository(directory: String): Boolean =
        inRepository ?: (vcs.branch(directory).getOrNull() != null)

    /** Saves the comment of the editor: a new note on its lines, or the edited one. */
    private fun saveReviewNote() {
        val editor = currentState.reviewEditor ?: return
        val comment = editor.comment.trim()
        if (comment.isEmpty()) return
        val notes = reviews.update(serverId, sessionId) { notes ->
            if (editor.noteId != null && notes.any { it.id == editor.noteId }) {
                notes.map { if (it.id == editor.noteId) it.copy(comment = comment) else it }
            } else {
                notes + ReviewNote(reviews.newId(), editor.path, editor.scope, editor.lines, comment)
            }
        }
        updateState { it.copy(review = notes, reviewEditor = null, diffSelection = null) }
    }

    /**
     * Adds every review comment to the message box as a card, next to its text and attachments, and
     * closes the sheets so the draft shows. Nothing is sent: the comments wait for Send.
     */
    private fun addReviewToDraft() {
        val state = currentState
        if (state.review.isEmpty()) return
        changesJob?.cancel()
        reviews.update(serverId, sessionId) { emptyList() }
        val attached = reviews.updateAttached(serverId, sessionId) { it + state.review }
        updateState {
            it.copy(
                reviewDraft = attached,
                // A side question would take the review as its question.
                btwMode = false,
                review = emptyList(),
                reviewOpen = false,
                reviewEditor = null,
                diffSelection = null,
                changes = null,
                composerFocus = it.composerFocus + 1,
            )
        }
    }

    /** Loads [scope] into the changes sheet; files of the same scope stay shown while it reloads. */
    private fun loadChanges(scope: ChangesScope) {
        changesJob?.cancel()
        updateState { s ->
            val kept = s.changes?.takeIf { it.scope == scope }?.files
            s.copy(
                changes = ChangesPanel(scope, files = kept, loading = true),
                diffSelection = s.diffSelection?.takeIf { it.scope == scope },
            )
        }
        val directory = currentState.directory
        changesJob = viewModelScope.launch {
            val result = if (scope == ChangesScope.Folder) {
                vcs.workingChanges(directory).onSuccess { files ->
                    // Read together with the header count: both show the same files.
                    if (vcsInHeader && inRepository == true) {
                        changedFiles = files.size
                        showVcs()
                    }
                }
            } else {
                chat.changes(sessionId, scope)
            }
            // The server computes session diffs only inside a repository: elsewhere the edits
            // recorded by the agent's tools are what is known.
            val fromTranscript = scope != ChangesScope.Folder && result.getOrNull()?.isEmpty() == true &&
                transcriptChanges(visibleMessages(), lastTurn = scope == ChangesScope.LastTurn).isNotEmpty() &&
                !isRepository(directory)
            val files = if (fromTranscript) {
                Result.success(transcriptChanges(visibleMessages(), lastTurn = scope == ChangesScope.LastTurn))
            } else {
                result
            }
            updateState { s ->
                val panel = s.changes ?: return@updateState s
                s.copy(
                    changes = files.fold(
                        onSuccess = { panel.copy(files = it, loading = false, error = null, fromTranscript = fromTranscript) },
                        onFailure = { panel.copy(loading = false, error = it.toUiText()) },
                    ),
                    diffSelection = files.fold(onSuccess = { s.diffSelection?.keptIn(scope, it) }, onFailure = { s.diffSelection }),
                )
            }
            files.getOrNull()?.let { loaded ->
                val notes = reviews.update(serverId, sessionId) { it.checkedAgainst(scope, loaded) }
                updateState { it.copy(review = notes) }
            }
        }
    }

    private fun reply(requestId: String, decision: PermissionDecision) {
        if (currentState.replyingPermission != null) return
        updateState { it.copy(replyingPermission = requestId) }
        viewModelScope.launch {
            chat.replyPermission(sessionId, requestId, decision).fold(
                onSuccess = {
                    updateState { s -> s.copy(replyingPermission = null, permissions = s.permissions.filterNot { it.id == requestId }) }
                },
                onFailure = { error ->
                    updateState { it.copy(replyingPermission = null) }
                    sendEffect(ChatEffect.ShowMessage(error.toUiText()))
                    refreshPermissions()
                },
            )
        }
    }

    private companion object {
        const val RELOAD_DEBOUNCE_MS = 400L
        const val SHELL_ENDED = "session.shell.ended"
        const val LOCAL_MATCH_WINDOW = 10
        const val SUGGEST_DEBOUNCE_MS = 150L

        /** Pause in typing before "search in chat" searches. */
        const val SEARCH_DEBOUNCE_MS = 150L

        /** Streamed updates within this time share one search. */
        const val SEARCH_REFRESH_MS = 100L
        const val RUNNING_POLL_MS = 15_000L
        const val RUNNING_SHEET_POLL_MS = 5_000L
        const val RUNNING_EVENT_DEBOUNCE_MS = 1_000L

        /** How long what runs stays unconfirmed on screen before it is dimmed. */
        const val PROVISIONAL_GRACE_MS = 2_000L

        /** Newest messages cached for the neighbors in the list: about a screen of transcript. */
        const val NEIGHBOR_MESSAGES = 50

        /** Earlier images the attachment menu offers again. */
        const val MAX_RECENT_IMAGES = 12
    }
}

/** Id prefix of prompts sent from here that the server has not acknowledged yet. */
internal const val LOCAL_PREFIX = "local-"

/** The uploaded images of a prompt, as its transcript row shows them. */
private fun List<PromptAttachment>.sentImages(): List<ImageAttachment> = mapNotNull { attachment ->
    val mime = attachment.mime?.takeIf { it.startsWith("image/") }
    if (attachment.mention != null || mime == null || !attachment.uri.startsWith("data:", ignoreCase = true)) null
    else ImageAttachment(attachment.name, mime, attachment.uri)
}

private fun Set<String>.toggle(id: String, present: Boolean): Set<String> = if (present) this + id else this - id

/** Where an image of the viewer comes from, to fetch it when the cache dropped it. */
private sealed interface PreviewSource {
    data class Prompt(val messageId: String, val index: Int) : PreviewSource
    data class Tool(val messageId: String, val callId: String, val index: Int) : PreviewSource
}
