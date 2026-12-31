package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.DraftRepository
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FolderPreferences
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.MutedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PendingShare
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.PinnedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ReadClaim
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.RunningWorkLoader
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerSessionState
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionAttention
import io.github.beppe2880.opencodemobile.core.domain.SessionListView
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionStateRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ShareOpens
import io.github.beppe2880.opencodemobile.core.domain.ShareRepository
import io.github.beppe2880.opencodemobile.core.domain.SharedContent
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import io.github.beppe2880.opencodemobile.core.domain.isFresh
import io.github.beppe2880.opencodemobile.core.domain.newChatAgent
import io.github.beppe2880.opencodemobile.core.domain.newChatModel
import io.github.beppe2880.opencodemobile.core.domain.projectListOptions
import io.github.beppe2880.opencodemobile.core.domain.recentModels
import io.github.beppe2880.opencodemobile.core.domain.valueOrNull
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.components.selectablePrimary
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_models_gone
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_mark_read_failed
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_bulk_failed
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_mark_all_read_failed
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_mark_unread_local
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_share_discarded
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_switch_server_failed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@OptIn(ExperimentalCoroutinesApi::class)
class SessionsViewModel(
    private val sessions: SessionRepository,
    private val catalog: CatalogRepository,
    private val events: EventRepository,
    private val servers: ServerRepository,
    private val chat: ChatRepository,
    private val settings: SettingsRepository,
    private val recents: RecentModelRepository,
    private val shares: ShareRepository,
    private val folderPreferences: FolderPreferences,
    private val pins: PinnedSessionRepository,
    private val mutes: MutedSessionRepository,
    private val unreadStore: UnreadSessionRepository,
    /** Unsent messages: the rows of their sessions show them. */
    private val drafts: DraftRepository? = null,
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
    /**
     * What every screen knows about the sessions of a server: what a chat, the notification
     * monitor or an event learned shows in the rows at once, also while the list is not on screen.
     */
    private val live: SessionStateRepository = SessionStateRepository.Detached,
) : BaseViewModel<SessionsState, SessionsEvent, SessionsEffect>(SessionsState()) {

    private var loadJob: Job? = null
    private var projectsJob: Job? = null

    /** The stream reconnected while the list was away: changes of the projects may be missing. */
    private var projectsStale = false
    private var debounceJob: Job? = null
    private var browseJob: Job? = null
    private var archiveJob: Job? = null
    private var useJob: Job? = null

    /** Reads the agents and models of the New session sheet, which decide its default model. */
    private var newSessionJob: Job? = null
    private var newSessionDirectoryCleared = false
    private var sessionList: List<Session> = emptyList()

    /** Sessions pinned on the server shown, as last read from [pins]. */
    private var pinnedIds: Set<String> = emptySet()

    /** Sessions of [sessionList] the server did not list: read one by one because they are pinned. */
    private var listedForPin: Set<String> = emptySet()
    private var listVisible = false

    /**
     * The list was left after it was last read: while it is away only what an event itself says is
     * applied to it, and showing it again reads everything, whether or not the stream stayed connected.
     */
    private var leftSinceLoad = false
    private val hidden: Boolean get() = !listVisible && leftSinceLoad

    /** The list load in flight, see [LoadRun]. */
    private var loadRun: LoadRun? = null

    /** Times the list was asked again in a row after it could not be read, see [retryList]. */
    private var listRetries = 0

    /** What [sessionList] was read from the server for; null while it shows stored rows or nothing. */
    private var listView: ListView? = null

    /** The search and filters the rows shown answer, read from the server or on this device; null when they answer none. */
    private var rowsView: ListView? = null

    /** Times the stream of the server shown was seen not connected. */
    private var connectionDrops = 0

    /** Sessions known to have a parent: lists never show them, so their events change no row. */
    private val subagents = LinkedHashSet<String>()

    /** Sessions being read one by one right now. */
    private var reading: Set<String> = emptySet()
    private val sessionReads = RefreshQueue<Set<String>>(viewModelScope, { a, b -> a + b }, ::readSessions)
    private val listStore = RefreshQueue<Unit>(viewModelScope, { _, _ -> }, { storeList() })

    private var workTimer: Job? = null

    /** Timer ticks since every directory was last scanned. */
    private var ticksSinceSweep = 0
    private val missing = MissingDirectories()
    private val work = RefreshQueue(viewModelScope, WorkScan::plus, ::scanWork)
    private val waitingReads = RefreshQueue(viewModelScope, WaitingScan::plus, ::refreshWaiting)
    private val runningWork = RunningWorkLoader(sessions, chat)
    private val showRunningWork: Boolean get() = settings.settings.value.showRunningWorkInList

    /** The saved server shown; its cached lists are shown before each server answers. */
    private val serverId: String? get() = currentState.serverId
    private val serverSwitch = Mutex()

    /** The rows on screen, top to bottom, see [readAhead]. */
    private var shownRows: List<String> = emptyList()
    private val ahead = ReadAhead(viewModelScope) { id, updatedAt -> chat.readAhead(id, updatedAt) }

    /** The next load first shows the stored list of the server and filter. */
    private var showCachedFirst = false

    /**
     * The last list of every project read from the server, with the statuses it was read for: a
     * project filter shows its sessions from it at once, before the server answers.
     */
    private var allSessions: Pair<Set<SessionStatus>, List<Session>>? = null

    /** The next unfiltered list from the server orders the project cards again. */
    private var reorderProjects = true

    /** Directory filter last chosen on each server while this screen lives. */
    private val filters = mutableMapOf<String, String?>()

    /** The shared state's version of each row when it last changed it: only a newer one changes the row again. */
    private var adopted: Map<String, Session> = emptyMap()

    /**
     * The folders whose commands this list is about to scan, or is scanning: held so the shared
     * state does not list them a second time after a return or a reconnect, and given back when
     * the scan ends, fails, is cancelled or will not happen.
     */
    private var workClaim: ReadClaim? = null

    /** What runs is known but not confirmed since it may have changed; shown as such only after a while. */
    private var liveStale = false
    private var provisionalJob: Job? = null

    /** The share from another app this screen opened the sheet or the chat choice for. */
    private var shownShare: Long? = null

    /** The share this screen handed to a chat, which takes it when it opens. */
    private var assignedShare: Long? = null

    /**
     * The session last opened from the Needs attention view: it stays listed after the chat marks
     * it read, while the list stays on screen (beside the chat), and leaves when the list comes back.
     */
    private var kept: Set<String> = emptySet()

    /** Sessions marked read in the review and not sent yet: Undo takes them back without the server. */
    private val pendingReads = mutableMapOf<String, PendingRead>()

    init {
        viewModelScope.launch { mutes.muted.collect { ids -> updateState { it.copy(muted = ids) } } }
        viewModelScope.launch {
            servers.activeServer.collectLatest { server ->
                if (server?.id != serverId) {
                    onServerChanged(server)
                } else {
                    updateState { it.copy(serverName = server?.name.orEmpty(), serverRoute = server?.route) }
                }
                if (server != null) {
                    events.connectionFor(server.id).collect { connection ->
                        if (connection != ConnectionState.Connected) connectionDrops++
                        updateState { it.copy(connection = connection) }
                        readAhead()
                    }
                }
            }
        }
        viewModelScope.launch {
            servers.servers.map { profiles ->
                profiles.map { server ->
                    // Only the host and port distinguish aliases; never carry URL credentials or paths into the picker.
                    val host = server.baseUrl.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@')
                    SavedServer(server.id, server.name, host.takeUnless { it.isBlank() || it.equals(server.name, ignoreCase = true) })
                }
            }.distinctUntilChanged().collect { saved ->
                updateState { it.copy(savedServers = saved) }
            }
        }
        viewModelScope.launch { events.events.collect(::onServerEvent) }
        // The other connected servers, with what their shared state knows: the picker and the header show it.
        viewModelScope.launch {
            events.links.map { it.keys }.distinctUntilChanged().flatMapLatest { ids ->
                if (ids.isEmpty()) {
                    flowOf(emptyMap())
                } else {
                    combine(
                        ids.map { id ->
                            combine(events.links, live.observe(id)) { links, shared -> links[id]?.let { id to serverActivity(it, shared) } }
                        },
                    ) { all ->
                        all.filterNotNull().toMap()
                    }
                }
            }.distinctUntilChanged().collect { activity -> updateState { it.copy(serverActivity = activity) } }
        }
        viewModelScope.launch {
            state.map { it.serverId }.distinctUntilChanged().collectLatest { id ->
                adopted = emptyMap()
                if (id != null) live.observe(id).collect(::onLiveState)
            }
        }
        viewModelScope.launch { shares.pending.collect(::onShare) }
        viewModelScope.launch { pins.changes.collect { showPins() } }
        updateState { it.copy(manualUnread = unreadStore.unread(), drafts = drafts?.drafts().orEmpty()) }
        drafts?.let { store ->
            viewModelScope.launch { store.changes.collect { updateState { it.copy(drafts = store.drafts()) } } }
        }
        viewModelScope.launch {
            unreadStore.changes.collect {
                val marks = unreadStore.unread()
                updateState { s -> s.copy(manualUnread = marks, groups = group(sessionList, s.filters, s.waiting, marks)) }
            }
        }
        viewModelScope.launch {
            settings.settings.map { it.showRunningWorkInList }.distinctUntilChanged().collect { enabled ->
                updateState { it.copy(showRunningWork = enabled, work = if (enabled) it.work else emptyMap()) }
                restartWorkTimer()
                requestWork(WorkScan(sweep = true))
            }
        }
        viewModelScope.launch {
            settings.settings.collect { s ->
                updateState {
                    it.copy(
                        showProjectCards = s.projectCards,
                        maxProjectCards = s.maxProjectCards,
                        showProjectIcons = s.projectIcons,
                        undoSeconds = s.undoSeconds,
                        projectListOptions = s.projectListOptions,
                    )
                }
            }
        }
        viewModelScope.launch {
            // Changed in Settings while the list is open: it starts over with them.
            settings.settings.map { startFilters(it.copy(unreadSessions = UnreadSessions.DotAndGroup)) }.distinctUntilChanged().drop(1).collect {
                setFilters(startFilters(settings.settings.value))
            }
        }
        viewModelScope.launch {
            settings.settings.map { it.sessionAttention to it.sessionListView }.distinctUntilChanged().collect { (enabled, view) ->
                // Switched off in Settings: every session plainly, without the choice or the review.
                updateState { it.copy(attentionEnabled = enabled, review = it.review.takeIf { enabled }) }
                showView(if (enabled) view else SessionListView.All)
            }
        }
        viewModelScope.launch {
            // What needs the user changed: the review follows it.
            state.map { s -> Triple(s.review != null, s.groups, s.waiting to s.manualUnread) }
                .distinctUntilChanged()
                .collect { (reviewing) -> if (reviewing) syncReview() }
        }
        viewModelScope.launch {
            settings.settings.map { it.sessionShortcuts }.distinctUntilChanged().collect { shortcuts ->
                updateState { it.copy(sessionShortcuts = shortcuts) }
            }
        }
        viewModelScope.launch {
            settings.settings.map { it.unreadSessions }.distinctUntilChanged().collect { unread ->
                updateState { s ->
                    // Without unread state the read filter has nothing to narrow.
                    val filters = if (unread == UnreadSessions.Off) s.filters.copy(readState = null) else s.filters
                    val next = s.copy(unreadSessions = unread, filters = filters)
                    next.copy(groups = group(sessionList, filters, s.waiting, s.manualUnread, next))
                }
            }
        }
        viewModelScope.launch {
            // The order shown (filters included) is the one a chat swipes through.
            state.map { s -> s.groups.flatMap { group -> group.sessions.map { it.id } } }
                .distinctUntilChanged()
                .collect(sessions::setBrowseOrder)
        }
    }

    override fun onEvent(event: SessionsEvent) {
        when (event) {
            is SessionsEvent.Visible -> if (event.visible != listVisible) onVisible(event.visible)
            is SessionsEvent.RowsShown -> {
                shownRows = event.sessionIds
                readAhead()
            }
            SessionsEvent.Refresh -> {
                reorderProjects = true
                missing.retryAll()
                load(initial = currentState.groups.isEmpty(), pull = currentState.groups.isNotEmpty())
                loadProjects()
            }
            is SessionsEvent.SwitchServer -> switchServer(event)
            is SessionsEvent.QueryChanged -> {
                updateState { it.copy(query = event.query, selection = emptySet(), bulkDeleteCount = null) }
                // An answer to the previous query must not show under this one while it waits to be asked.
                loadJob?.cancel()
                scheduleReload(SEARCH_DEBOUNCE_MS)
            }
            is SessionsEvent.FilterChanged -> {
                if (currentState.projectPicker?.browser != null) browseJob?.cancel()
                updateState { it.copy(directoryFilter = event.directory, projectPicker = null, selection = emptySet(), bulkDeleteCount = null) }
                showCachedFirst = true
                load(initial = false)
            }
            SessionsEvent.OpenProjectPicker -> updateState { it.copy(projectPicker = ProjectPickerState()) }
            SessionsEvent.DismissProjectPicker -> {
                if (currentState.projectPicker?.browser != null) browseJob?.cancel()
                updateState { it.copy(projectPicker = null) }
            }
            is SessionsEvent.ProjectPickerQuery -> updatePicker { it.copy(query = event.query) }
            SessionsEvent.ChooseFilterFolder -> chooseFilterFolder()
            SessionsEvent.OpenFilters -> updateState { it.copy(filterSheetOpen = true) }
            SessionsEvent.DismissFilters -> updateState { it.copy(filterSheetOpen = false) }
            is SessionsEvent.ToggleStatus -> toggleStatus(event.status)
            is SessionsEvent.SetDateFilter -> if (event.filter != currentState.filters.date) {
                updateFilters { it.copy(date = event.filter) }
                // A range is read from the server page by page; the loaded page may be too narrow.
                load(initial = false)
            }
            is SessionsEvent.ToggleOutcome -> updateFilters { current ->
                current.copy(
                    outcomes = if (event.outcome in current.outcomes) {
                        current.outcomes - event.outcome
                    } else {
                        current.outcomes + event.outcome
                    },
                )
            }
            is SessionsEvent.ToggleRead -> if (currentState.unreadSessions != UnreadSessions.Off) updateFilters { it.toggleRead(event.state) }
            SessionsEvent.MarkAllRead -> markRead(currentState.unreadShown)
            SessionsEvent.MarkUnreadGroupRead -> markRead(currentState.unreadGroup)
            SessionsEvent.ResetFilters -> setFilters(SessionFilters())
            is SessionsEvent.HideProject -> setProjectHidden(event.directory, hidden = true)
            is SessionsEvent.UnhideProject -> setProjectHidden(event.directory, hidden = false)
            is SessionsEvent.SetProjectListOptions -> {
                val options = event.options
                viewModelScope.launch {
                    settings.update {
                        it.copy(projectSort = options.sort, showTemporaryProjects = options.showTemporary, showWorktreeProjects = options.showWorktrees)
                    }
                }
            }
            is SessionsEvent.Open -> if (currentState.sharing != null) {
                shareTo(event.sessionId)
            } else {
                // Opening the chat shows it, so a hand-set unread mark is done.
                unreadStore.setUnread(event.sessionId, false)
                if (currentState.showsAttention) kept = setOf(event.sessionId)
                sendEffect(SessionsEffect.OpenChat(event.sessionId))
            }
            is SessionsEvent.SetListView -> setListView(event.view)
            SessionsEvent.StartReview -> startReview()
            is SessionsEvent.ReviewMarkRead -> reviewMarkRead(event.sessionId)
            is SessionsEvent.ReviewLater -> decide(event.sessionId, ReviewAction.Later)
            is SessionsEvent.ReviewOpen -> if (decide(event.sessionId, ReviewAction.Opened)) onEvent(SessionsEvent.Open(event.sessionId))
            SessionsEvent.ReviewUndo -> reviewUndo()
            SessionsEvent.ReviewAgain -> currentState.review?.let { review ->
                flushReads()
                updateState { it.copy(review = review.again(attentionNow())) }
                loadReviewDetails()
            }
            SessionsEvent.CloseReview -> {
                flushReads()
                updateState { it.copy(review = null) }
            }
            SessionsEvent.OpenSettings -> sendEffect(SessionsEffect.OpenSettings)
            is SessionsEvent.SetPinned -> setPinned(event.sessionId, event.pinned)
            is SessionsEvent.SetMuted -> {
                if (!event.untilFinished || (event.sessionId in currentState.running && currentState.connection == ConnectionState.Connected)) {
                    val idle = sessionList.firstOrNull { it.id == event.sessionId }?.idleAt
                    mutes.setMuted(event.sessionId, event.muted, if (event.untilFinished) idle ?: 0 else null)
                }
            }
            is SessionsEvent.SetSelectedMuted -> setSelectedMuted(event.muted)
            is SessionsEvent.SetArchived -> setArchived(event.session, event.archived)
            is SessionsEvent.RequestDelete -> updateState { it.copy(deleting = event.session) }
            SessionsEvent.DismissDialog -> updateState { it.copy(renaming = null, deleting = null, bulkDeleteCount = null) }
            is SessionsEvent.ConfirmRename -> rename(event.title)
            SessionsEvent.ConfirmDelete -> if (currentState.bulkDeleteCount != null) deleteSelected() else delete()
            is SessionsEvent.StartSelection -> updateState { it.copy(selection = setOf(event.sessionId), deleteFailures = emptyList()) }
            is SessionsEvent.ToggleSelection -> updateState {
                it.copy(selection = if (event.sessionId in it.selection) it.selection - event.sessionId else it.selection + event.sessionId)
            }
            SessionsEvent.ExitSelection -> updateState { it.copy(selection = emptySet(), bulkDeleteCount = null) }
            is SessionsEvent.SetSelectedPinned -> setSelectedPinned(event.pinned)
            is SessionsEvent.SetSelectedArchived -> setSelectedArchived(event.archived)
            SessionsEvent.MarkSelectedRead -> markSelectedRead()
            SessionsEvent.MarkSelectedUnread -> markSelectedUnread()
            SessionsEvent.RenameSelected -> renameSelected()
            SessionsEvent.RequestDeleteSelected -> requestDeleteSelected()
            SessionsEvent.DismissDeleteFailures -> updateState { it.copy(deleteFailures = emptyList()) }
            // While a chat is picked for a share, a new session takes it.
            SessionsEvent.StartNewSession -> startNewSession(currentState.sharing)
            SessionsEvent.DismissNewSession -> {
                browseJob?.cancel()
                useJob?.cancel()
                newSessionJob?.cancel()
                val shared = currentState.newSession?.shared
                updateState { it.copy(newSession = null) }
                // Opened by the share itself: closing it drops the share; picking a chat goes on.
                if (shared != null && currentState.sharing == null) discardShare()
            }
            SessionsEvent.DiscardShare -> discardShare()
            is SessionsEvent.NewSessionDirectory -> updateNew { it.copy(directory = event.directory, customDirectory = event.custom, error = null) }
            SessionsEvent.BrowseFolders -> browseFolders()
            is SessionsEvent.BrowseTo -> loadFolders(event.path)
            SessionsEvent.CloseFolderBrowser -> {
                browseJob?.cancel()
                updateBrowser { null }
            }
            SessionsEvent.PickBrowsedFolder -> pickFolder(browser()?.path)
            is SessionsEvent.PickFolder -> pickFolder(event.path)
            is SessionsEvent.NewSessionAgent -> updateNew { withDefaultModel(it.copy(agent = event.agent)) }
            is SessionsEvent.NewSessionModelPicker -> updateNew { it.copy(pickingModel = event.open) }
            is SessionsEvent.NewSessionModel -> updateNew { it.copy(model = event.model, pickingModel = false, error = null) }
            is SessionsEvent.ToggleFavoriteModel -> {
                val starred = currentState.newSession?.favoriteModels.orEmpty().any { it.key == event.model.key }
                recents.setFavorite(event.model, !starred)
                updateNew { it.copy(favoriteModels = recents.favorites()) }
            }
            SessionsEvent.CreateSession -> create()
        }
    }

    private fun switchServer(request: SessionsEvent.SwitchServer) {
        viewModelScope.launch {
            serverSwitch.withLock {
                val changed = try {
                    if (servers.activeServer.value?.id == request.fromServerId && request.targetServerId != request.fromServerId) {
                        servers.activate(request.targetServerId)
                        servers.activeServer.value?.id == request.targetServerId
                    } else {
                        false
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    sendEffect(SessionsEffect.ShowMessage(UiText.Resource(Res.string.sessions_switch_server_failed)))
                    false
                }
                if (!changed) updateState { it.copy(failedServerSwitches = it.failedServerSwitches + 1) }
            }
        }
    }

    /**
     * Shows the new server's stored lists at once instead of the previous server's, then
     * refreshes them from the network. An unreachable server keeps showing what was stored.
     */
    private fun onServerChanged(server: ServerProfile?) {
        val id = server?.id
        serverId?.let { filters[it] = currentState.directoryFilter }
        loadJob?.cancel()
        projectsJob?.cancel()
        debounceJob?.cancel()
        browseJob?.cancel()
        archiveJob?.cancel()
        useJob?.cancel()
        work.cancel()
        releaseWork()
        waitingReads.cancel()
        sessionReads.cancel()
        listStore.cancel()
        reading = emptySet()
        ahead.reset()
        subagents.clear()
        missing.clear()
        kept = emptySet()
        // Never sent to the next server: those sessions stay unread on theirs.
        pendingReads.values.forEach { it.job.cancel() }
        pendingReads.clear()
        sessionList = emptyList()
        listView = null
        rowsView = null
        listedForPin = emptySet()
        allSessions = null
        pinnedIds = pins.pinned()
        reorderProjects = true
        updateState {
            it.copy(
                serverId = id,
                serverName = server?.name.orEmpty(),
                serverRoute = server?.route,
                connection = if (id == null) ConnectionState.Disconnected else ConnectionState.Connecting,
                pinned = pinnedIds,
                query = "",
                localSearch = false,
                projects = emptyList(),
                projectsById = emptyMap(),
                projectActivity = emptyMap(),
                sessionDirectories = emptyMap(),
                hiddenDirectories = id?.let(folderPreferences::hiddenDirectories).orEmpty(),
                temporaryDirectory = null,
                directoryFilter = id?.let(filters::get),
                filters = startFilters(settings.settings.value),
                filterSheetOpen = false,
                projectPicker = null,
                review = null,
                groups = emptyList(),
                running = emptySet(),
                work = emptyMap(),
                waiting = emptyMap(),
                provisional = false,
                loading = id != null,
                refreshing = false,
                error = null,
                newSession = null,
                sharing = null,
                selection = emptySet(),
                manualUnread = unreadStore.unread(),
                drafts = drafts?.drafts().orEmpty(),
                bulkDeleteCount = null,
                deleteFailures = emptyList(),
                renaming = null,
                deleting = null,
            )
        }
        if (id == null) return
        showCachedFirst = true
        load(initial = true, awaitStream = true)
        loadProjects(cachedFirst = true)
        checkArchiveSupport(id)
        // A share still to place opens again on the new server.
        shownShare = null
        onShare(shares.pending.value)
    }

    /**
     * Archive arrived in OpenCode 2.1.0. Older servers accept the update and ignore `archived`, so
     * the action and the archived filter are hidden instead of silently doing nothing; a filter
     * already narrowed to archived sessions falls back to active ones. The same server answer
     * reports the temp folder that marks temporary projects.
     */
    private fun checkArchiveSupport(id: String) {
        archiveJob?.cancel()
        archiveJob = viewModelScope.launch {
            val supported = sessions.archiveSupported()
            if (serverId != id) return@launch
            val temporary = sessions.temporaryDirectory()
            if (serverId != id) return@launch
            updateState { it.copy(temporaryDirectory = temporary) }
            if (supported) {
                updateState { it.copy(archiveSupported = true) }
                return@launch
            }
            val dropped = SessionStatus.Archived in currentState.filters.effectiveStatuses
            updateState {
                it.copy(
                    archiveSupported = false,
                    filters = if (dropped) it.filters.copy(statuses = setOf(SessionStatus.Active)) else it.filters,
                )
            }
            if (dropped) {
                sessionList = emptyList()
                listView = null
                rowsView = null
                showCachedFirst = true
                updateState { it.copy(groups = emptyList(), loading = true) }
                load(initial = true)
            }
        }
    }

    /**
     * A share from another app (the active server's): opens the new session sheet with it, or
     * asks for its chat (Settings). One handed to a chat before this screen existed, because
     * the app was stopped before the chat opened, opens that chat.
     */
    private fun onShare(share: PendingShare?) {
        if (share == null) {
            shownShare = null
            updateState { it.copy(sharing = null, newSession = it.newSession?.copy(shared = null)) }
            return
        }
        val server = serverId ?: return
        val sessionId = share.sessionId
        if (!share.needsChatOn(server) && sessionId != null) {
            if (assignedShare != share.id) {
                assignedShare = share.id
                sendEffect(SessionsEffect.OpenChat(sessionId))
            }
            return
        }
        if (shownShare == share.id) return
        shownShare = share.id
        when (settings.settings.value.shareOpens) {
            ShareOpens.NewSession -> {
                updateState { it.copy(sharing = null) }
                startNewSession(share.content)
            }
            ShareOpens.ChooseChat -> {
                browseJob?.cancel()
                updateState { it.copy(sharing = share.content, newSession = null) }
            }
        }
    }

    /** The picked chat takes the share into its composer when it opens. */
    private fun shareTo(sessionId: String) {
        val share = shares.pending.value ?: return sendEffect(SessionsEffect.OpenChat(sessionId))
        assignedShare = share.id
        updateState { it.copy(sharing = null) }
        viewModelScope.launch {
            shares.assign(sessionId, serverId)
            sendEffect(SessionsEffect.OpenChat(sessionId))
        }
    }

    private fun discardShare() {
        updateState { it.copy(sharing = null, newSession = it.newSession?.copy(shared = null)) }
        viewModelScope.launch {
            shares.discard()
            sendEffect(SessionsEffect.ShowMessage(UiText.Resource(Res.string.sessions_share_discarded)))
        }
    }

    private fun onVisible(shown: Boolean) {
        listVisible = shown
        listRetries = 0
        // Coming back reads everything again: the wait before dimming starts over.
        provisionalJob?.cancel()
        provisionalJob = null
        if (currentState.provisional) updateState { it.copy(provisional = false) }
        showProvisional()
        restartWorkTimer()
        if (!shown) {
            leftSinceLoad = true
            readAhead()
            // Showing the list again reads it whole: what waited to be read is part of that.
            sessionReads.cancel()
            reading = emptySet()
            debounceJob?.cancel()
            waitingReads.cancel()
            return
        }
        reorderProjectCards()
        if (kept.isNotEmpty()) {
            kept = emptySet()
            updateState { it.copy(groups = group(sessionList)) }
        }
        when {
            leftSinceLoad -> {
                missing.retryAll()
                // The user is not touching the cards yet: the fresh list orders them.
                reorderProjects = true
                load(initial = currentState.groups.isEmpty(), awaitStream = true)
                if (projectsStale) loadProjects()
            }
            // A load in flight scans the work and the requests itself when it ends.
            loadJob?.isActive != true -> {
                requestWork(WorkScan(sweep = true))
                requestWaiting()
            }
        }
    }

    private fun onServerEvent(event: ServerEvent) {
        when (event) {
            ServerEvent.Connected -> onStreamConnected()
            is ServerEvent.ExecutionStarted -> {
                updateState { it.copy(running = it.running + event.sessionId) }
                val root = rootOf(event.sessionId)
                // A listed session that starts has no new work yet; any other may be a new subagent.
                if (root != event.sessionId) requestWork(WorkScan(), RUNNING_EVENT_DEBOUNCE_MS)
                if (root != null) requestWaiting(setOf(root))
            }
            is ServerEvent.ExecutionEnded -> {
                val root = rootOf(event.sessionId)
                updateState { it.copy(running = it.running - event.sessionId, waiting = it.waiting - event.sessionId) }
                val directory = sessionList.firstOrNull { it.id == root }?.directory?.takeIf { it.isNotEmpty() }
                directory?.let(missing::retry)
                requestWork(WorkScan(directories = setOfNotNull(directory)), RUNNING_EVENT_DEBOUNCE_MS)
                // A subagent that ended no longer asks; its root may still.
                if (root != null && root != event.sessionId) requestWaiting(setOf(root))
                onListEvent(event)
            }
            // A session under no known root may be a subagent not found yet: every running row is read.
            is ServerEvent.PermissionChanged -> if (!event.complete || !waitingConfirmed(event.sessionId)) requestWaiting(rootOf(event.sessionId)?.let(::setOf))
            is ServerEvent.FormsChanged -> if (!event.complete || !waitingConfirmed(event.sessionId)) requestWaiting(rootOf(event.sessionId)?.let(::setOf))
            is ServerEvent.ShellsChanged -> onShellsChanged(event.directory)
            is ServerEvent.SessionChanged -> onListEvent(event)
            is ServerEvent.ProjectChanged -> onProjectChanged(event.project)
            ServerEvent.ModelsChanged -> onModelsChanged()
            // Another client (or this one, from the chat) reported the idle transition as viewed.
            is ServerEvent.Viewed -> onListEvent(event)
            else -> Unit
        }
    }

    /**
     * The stream (re)connected: events before it may be missing, so the list is read again, unless
     * a load already covers this connection (it has not asked the server yet, or it asked while
     * this same connection was up) or the list is away, whose return reads it anyway.
     */
    private fun onStreamConnected() {
        // The server on this phone has just started: asked now, its models are ready by the first chat.
        if (serverId == ThisDevice.SERVER_ID) viewModelScope.launch { catalog.models(null) }
        missing.retryAll()
        listRetries = 0
        if (hidden) {
            projectsStale = true
            return
        }
        val run = loadRun?.takeIf { loadJob?.isActive == true }
        if (run != null && (!run.reading || (run.live && run.drops == connectionDrops))) return
        load(initial = currentState.loading)
        loadProjects()
    }

    /** Drops the kept models, and fills an open New session sheet with the new ones. */
    private fun onModelsChanged() {
        serverId?.let(catalog::invalidateModels)
        val directory = currentState.newSession?.directory ?: return
        viewModelScope.launch {
            val models = catalog.models(directory.ifBlank { null }).getOrDefault(emptyList())
            updateNew { withModels(it, models) }
        }
    }

    /** A project's name or icon changed, or it is new. The event also comes each time one is used, which changes nothing here. */
    private fun onProjectChanged(project: Project) {
        if (project.id == GLOBAL_PROJECT_ID) return
        val known = currentState.projectsById[project.id]
        if (known?.copy(updatedAt = project.updatedAt) != project) loadProjects()
    }

    /**
     * Whether what the row of [sessionId] waits for is already known and confirmed in the shared
     * state, which an event that says all that changed has just updated: the row follows it
     * without a request. Not so for a session under no known row, or lists never read or in doubt.
     */
    private fun waitingConfirmed(sessionId: String): Boolean {
        val root = rootOf(sessionId) ?: return false
        val ids = listOf(root) + currentState.work[root]?.agents.orEmpty().map { it.session.id }
        return liveState()?.attentionOf(ids)?.isFresh == true
    }

    /** The listed session [sessionId] is or runs under: itself, or the root of a known subagent. */
    private fun rootOf(sessionId: String): String? =
        if (sessionList.any { it.id == sessionId }) {
            sessionId
        } else {
            currentState.work.entries.firstOrNull { (_, work) -> work.agents.any { it.session.id == sessionId } }?.key
        }

    /**
     * A command started or ended in [directory]: only the rows there are scanned, those in a folder
     * inside it or around it included, since a session can work in a subfolder of its project.
     */
    private fun onShellsChanged(directory: String?) {
        if (directory == null) {
            requestWork(WorkScan(directories = busyDirectories()), RUNNING_EVENT_DEBOUNCE_MS)
            return
        }
        val key = directoryKey(directory)
        val listed = sessionList.mapNotNullTo(HashSet()) { session ->
            session.directory.takeIf { it.isNotEmpty() && sameTree(directoryKey(it), key) }
        }
        if (listed.isEmpty()) return
        // A command in it proves the directory is there again.
        listed.forEach(missing::retry)
        requestWork(WorkScan(directories = listed), RUNNING_EVENT_DEBOUNCE_MS)
    }

    /**
     * An event that changes one row. The row changes at once where the event says how. What must be
     * read from the server depends on the list load in flight: none reads the session; one that has
     * not asked the server yet will answer with it (it is only kept in case the load fails); one
     * that has asked may answer without it, so the event is applied again after its answer.
     */
    private fun onListEvent(event: ServerEvent.SessionScoped) {
        val run = loadRun?.takeIf { loadJob?.isActive == true }
        when {
            hidden -> applyListEvent(event, read = false)
            run == null -> applyListEvent(event, read = true)
            else -> {
                applyListEvent(event, read = false)
                val kept = if (run.reading) run.events else run.early
                if (kept.size < MAX_REPLAYED_EVENTS) kept += event else run.overflow = true
            }
        }
    }

    private fun sameTree(a: String, b: String): Boolean =
        a == b || a.startsWith(b.trimEnd('/') + "/") || b.startsWith(a.trimEnd('/') + "/")

    /** [read] allows reading the session (or, under a search, the list) when the event alone is not enough. */
    private fun applyListEvent(event: ServerEvent.SessionScoped, read: Boolean) {
        when (event) {
            is ServerEvent.Viewed -> {
                unreadStore.setUnread(event.sessionId, false)
                sessionList = sessionList.map { session ->
                    if (session.id == event.sessionId) session.copy(viewedAt = event.idleAt) else session
                }
                updateState { it.copy(groups = group(sessionList)) }
            }
            // The turn's outcome, cost and idle watermark are only on the session.
            is ServerEvent.ExecutionEnded -> if (read) readSession(event.sessionId)
            is ServerEvent.SessionChanged -> if (event.deleted) {
                dropRow(event.sessionId)
                forgetPin(event.sessionId)
                unreadStore.setUnread(event.sessionId, false)
            } else {
                applySessionChange(event, read)
            }
            else -> Unit
        }
    }

    private fun applySessionChange(event: ServerEvent.SessionChanged, read: Boolean) {
        val id = event.sessionId
        val change = event.change
        if (change is ServerEvent.SessionChange.Created && change.parentId != null) return noteSubagent(id)
        if (id in subagents || change == ServerEvent.SessionChange.Metadata) return
        val row = sessionList.firstOrNull { it.id == id }
        val relocation = event.relocation
        val patched = when {
            row == null -> null
            change is ServerEvent.SessionChange.Renamed -> row.copy(title = change.title)
            change == ServerEvent.SessionChange.Archived -> row.copy(archivedAt = event.at.takeIf { it > 0 } ?: clock())
            change == ServerEvent.SessionChange.Unarchived -> row.copy(archivedAt = null)
            relocation != null -> row.copy(directory = relocation.directory, projectId = relocation.projectId)
            else -> null
        }
        val statuses = currentState.filters.effectiveStatuses
        when {
            patched != null -> {
                // The server stores the event's time as the session's last update.
                showRow(patched.copy(updatedAt = maxOf(patched.updatedAt, event.at)))
                // An answer already on its way may be older than this change.
                if (read && id in reading) readSession(id)
                // Which titles a search matches is the server's to say.
                if (read && change is ServerEvent.SessionChange.Renamed && currentState.query.isNotBlank()) {
                    scheduleReload(EVENT_DEBOUNCE_MS)
                }
            }
            // Not listed, and the change keeps it out of the statuses shown.
            row == null && change == ServerEvent.SessionChange.Archived && SessionStatus.Archived !in statuses -> Unit
            row == null && change == ServerEvent.SessionChange.Unarchived && SessionStatus.Active !in statuses -> Unit
            read -> readSession(id)
        }
    }

    private fun noteSubagent(sessionId: String) {
        subagents += sessionId
        if (subagents.size > MAX_SUBAGENTS) subagents.remove(subagents.first())
    }

    /**
     * Reads one session to place its row, shortly after the event so a burst is read together.
     * Under a search only the server knows which rows match: the list is read again instead.
     */
    private fun readSession(sessionId: String) {
        if (sessionId in subagents) return
        if (currentState.query.isNotBlank()) return scheduleReload(EVENT_DEBOUNCE_MS)
        sessionReads.request(setOf(sessionId), SESSION_READ_DEBOUNCE_MS)
    }

    /**
     * Reads [ids] and shows each as its row. A session that is gone leaves the list; one that
     * cannot be read may be stale, so the whole list is read once instead, as it is when more
     * rows changed than are worth reading one by one.
     */
    private suspend fun readSessions(ids: Set<String>) {
        val server = serverId ?: return
        if (hidden) return
        if (ids.size > MAX_SESSION_READS) return load(initial = false)
        reading = ids
        val results = try {
            coroutineScope { ids.map { id -> async { id to sessions.get(id) } }.awaitAll() }
        } finally {
            reading = emptySet()
        }
        if (serverId != server) return
        var unread = false
        results.forEach { (id, result) ->
            result.fold(
                onSuccess = { session ->
                    if (session.parentId != null) {
                        noteSubagent(id)
                        dropRow(id)
                    } else {
                        showRow(session)
                    }
                },
                onFailure = { error -> if (error is OpenCodeError.NotFound) dropRow(id) else unread = true },
            )
        }
        if (unread) load(initial = false)
    }

    /**
     * Puts [session] where the list shown has it, most recently updated first, or takes it out
     * when the statuses or the project shown leave it out. The viewed watermark only moves forward.
     */
    private fun showRow(session: Session) = placeRows(listOf(session), emptyList())

    /** [showRow] for every session of [changed] and [dropRow] for every id of [gone], shown in one step. */
    private fun placeRows(changed: List<Session>, gone: Collection<String>) {
        if (changed.isEmpty()) {
            gone.forEach(::dropRow)
            return
        }
        val state = currentState
        val listed = sessionList.associateBy { it.id }
        val rows = changed.map { session -> session.copy(viewedAt = listOfNotNull(listed[session.id]?.viewedAt, session.viewedAt).maxOrNull()) }
        val touched = rows.mapTo(HashSet()) { it.id } + gone
        allSessions = allSessions?.let { (statuses, list) ->
            val kept = rows.filter { it.parentId == null && it.status in statuses }
            statuses to list.filterNot { it.id in touched }.let { rest -> if (kept.isEmpty()) rest else (rest + kept).sortedByDescending { it.updatedAt } }
        }
        val directory = state.directoryFilter
        val shown = rows.filter { row ->
            row.parentId == null && row.status in state.filters.effectiveStatuses &&
                (directory == null || directoryKey(row.directory) == directoryKey(directory))
        }
        if (shown.isNotEmpty()) updateState {
            it.copy(sessionDirectories = it.sessionDirectories + shown.associate { row -> row.id to directoryKey(row.directory) })
        }
        val rest = sessionList.filterNot { it.id in touched }
        showRows(if (shown.isEmpty()) rest else (rest + shown).sortedByDescending { it.updatedAt })
    }

    private fun dropRow(sessionId: String) {
        allSessions = allSessions?.let { (statuses, list) -> statuses to list.filterNot { it.id == sessionId } }
        if (sessionList.any { it.id == sessionId }) showRows(sessionList.filterNot { it.id == sessionId })
    }

    /** Shows [list] after a change to single rows: the selection keeps the rows still shown, and the stored list follows. */
    private fun showRows(list: List<Session>) {
        sessionList = list
        val groups = group(list)
        val visible = groups.flatMapTo(HashSet()) { group -> group.sessions.map { it.id } }
        updateState {
            val selection = it.selection.intersect(visible)
            it.copy(
                groups = groups,
                selection = selection,
                bulkDeleteCount = it.bulkDeleteCount.takeIf { count -> count == selection.size },
            )
        }
        readAhead()
        listStore.request(Unit, LIST_STORE_DEBOUNCE_MS)
    }

    /**
     * Stores the list as changed by events, so a cold start shows the same rows. Only a list the
     * server answered for the view still shown, of the kind the repository stores itself: no
     * search, active sessions, no date range, without the rows read only for their pin.
     */
    private suspend fun storeList() {
        val id = serverId ?: return
        // The repository stores the answer of a load in flight; rows from before it must not replace that.
        if (loadJob?.isActive == true) return
        val view = listView ?: return
        if (view != currentView() || view.search != null || view.date != SessionDateFilter.AnyTime) return
        if (SessionStatus.Active !in view.statuses) return
        sessions.cacheList(id, view.directory, sessionList.filter { it.archivedAt == null && it.id !in listedForPin })
    }

    private fun currentView(): ListView = currentState.let { state ->
        ListView(state.query.trim().ifEmpty { null }, state.directoryFilter, state.filters.effectiveStatuses, state.filters.date)
    }

    private val Session.status: SessionStatus get() = if (archivedAt != null) SessionStatus.Archived else SessionStatus.Active

    /**
     * While the list is visible and the setting is on: every [RUNNING_POLL_MS] the directories
     * with something at work are scanned (nothing is asked when nothing works), and every
     * [SWEEP_TICKS] ticks all of them, for commands no event told about (older servers, a missed
     * event). A scan of every directory for another reason starts the count again.
     */
    private fun restartWorkTimer() {
        workTimer?.cancel()
        work.cancel()
        releaseWork()
        ticksSinceSweep = 0
        workTimer = if (listVisible && showRunningWork) {
            viewModelScope.launch {
                while (true) {
                    delay(RUNNING_POLL_MS)
                    ticksSinceSweep++
                    // Offline or unreachable a scan only fails; reconnecting reads everything anyway.
                    if (events.connection.value != ConnectionState.Connected) continue
                    if (ticksSinceSweep >= SWEEP_TICKS) {
                        requestWork(WorkScan(sweep = true))
                    } else {
                        busyDirectories().takeIf { it.isNotEmpty() }?.let { requestWork(WorkScan(directories = it)) }
                    }
                }
            }
        } else {
            null
        }
    }

    /** Directories of the rows that run or have something running under them, without those sitting out. */
    private fun busyDirectories(): Set<String> {
        val state = currentState
        return sessionList
            .filter { it.id in state.running || state.work[it.id]?.isEmpty == false }
            .mapNotNullTo(HashSet()) { session -> session.directory.takeIf { it.isNotEmpty() && !missing.isSkipped(it) } }
    }

    /** Requests merge while one waits: bursts of events (several subagents starting) cause one scan. */
    private fun requestWork(scan: WorkScan, delayMs: Long = 0) {
        if (!listVisible || !showRunningWork || serverId == null) {
            // No scan will come: the folders are not this list's to read.
            releaseWork()
            return
        }
        work.request(scan, delayMs)
    }

    override fun onCleared() {
        // A scan that will never run must not keep its folders from being read by anyone else.
        releaseWork()
        super.onCleared()
    }

    /** Takes [directories] on. The new claim first, then the old one back: the folders are never unclaimed in between. */
    private fun claimWork(server: String, directories: Collection<String>): ReadClaim {
        val claim = live.claimShellReads(server, directories)
        workClaim?.release()
        workClaim = claim
        return claim
    }

    private fun releaseWork(claim: ReadClaim? = workClaim) {
        if (claim == null) return
        if (workClaim === claim) workClaim = null
        claim.release()
    }

    /** The folders a scan of every row would list. */
    private fun scannedDirectories(): Set<String> =
        sessionList.mapNotNullTo(LinkedHashSet()) { session -> session.directory.takeIf { it.isNotEmpty() && !missing.isSkipped(it) } }

    /**
     * Counts only: no transcripts are read. A session whose project could not be read keeps
     * its previous counts; a failure of the whole scan keeps everything shown.
     */
    private suspend fun scanWork(scan: WorkScan) {
        val server = serverId
        val roots = sessionList
        if (!listVisible || !showRunningWork || server == null || roots.isEmpty()) return releaseWork()
        val shown = roots.mapNotNullTo(LinkedHashSet()) { session -> session.directory.takeIf { it.isNotEmpty() } }
        val directories = if (scan.sweep) {
            shown - missing.sitOut()
        } else {
            scan.directories.filterTo(HashSet()) { it in shown && !missing.isSkipped(it) }
        }
        val agents = currentState.work.mapValues { (_, work) -> work.agents.mapTo(HashSet()) { it.session.id } }
        // These folders are listed here, one after another: nobody else lists them meanwhile.
        val claim = claimWork(server, directories)
        val result = try {
            runningWork.load(roots, active = scan.active, directories = directories)
        } finally {
            // Also when the scan stopped half way: what it did not get to is then read by the shared state.
            releaseWork(claim)
        }
        result.onSuccess { snapshot ->
            if (serverId != server) return@onSuccess
            directories.forEach { directory ->
                val error = snapshot.failedDirectories[directory]
                when {
                    error == null -> missing.answered(directory)
                    error is OpenCodeError.NotFound -> missing.failed(directory)
                }
            }
            if (scan.sweep) ticksSinceSweep = 0
            // The shared state already holds these answers, reconciled with what happened while they were read.
            val shared = live.observe(server).value
            updateState { state ->
                val work = snapshot.sessions.mapValues { (id, work) -> if (id in snapshot.errors) state.work[id] ?: work else work }
                state.copy(work = withLiveWork(work.filterValues { !it.isEmpty }, shared))
            }
            // Subagents found since may be the ones asking; a scan of everything also reads every request again.
            val changed = snapshot.sessions.filter { (id, work) ->
                work.agents.mapTo(HashSet()) { it.session.id } != agents[id].orEmpty()
            }.keys
            if (scan.sweep) requestWaiting() else if (changed.isNotEmpty()) requestWaiting(changed)
        }
    }

    /**
     * The shared state changed: whoever learned it (an event, a chat, the notification monitor,
     * this list), the rows follow at once, without asking the server and also while the list is
     * not on screen. Only what the shared state knows is taken: unknown leaves the rows as they are.
     */
    private fun onLiveState(shared: ServerSessionState) {
        if (shared.serverId != serverId) return
        adoptSessions(shared)
        val state = currentState
        val running = shared.running.valueOrNull ?: state.running
        val work = if (state.showRunningWork) withLiveWork(state.work, shared) else state.work
        val waiting = withLiveWaiting(state.waiting, running, work, shared)
        // Known, but not confirmed since the stream dropped or the app came back.
        liveStale = (shared.running as? Tracked.Known)?.stale == true
        showProvisional()
        if (running == state.running && work == state.work && waiting == state.waiting) return
        updateState {
            it.copy(
                running = running,
                work = work,
                waiting = waiting,
                // Also a permission turning into a question: the Needs attention view orders by it.
                groups = if (waiting != it.waiting) group(sessionList, it.filters, waiting, it.manualUnread) else it.groups,
            )
        }
    }

    /**
     * Dims what runs once it stayed unconfirmed for [PROVISIONAL_GRACE_MS] while the list is on
     * screen. A return to the list or to the app reads everything again right away, which is over
     * before the dimming would show; what an answer confirmed is not dimmed, with or without a stream.
     */
    private fun showProvisional() {
        if (!liveStale || !listVisible) {
            provisionalJob?.cancel()
            provisionalJob = null
            if (currentState.provisional) updateState { it.copy(provisional = false) }
            return
        }
        if (currentState.provisional || provisionalJob?.isActive == true) return
        provisionalJob = viewModelScope.launch {
            delay(PROVISIONAL_GRACE_MS)
            if (liveStale && listVisible) updateState { it.copy(provisional = true) }
        }
    }

    /** The shared state of the server shown; null when nothing is shared (previews, tests) or it is another's. */
    private fun liveState(): ServerSessionState? = serverId?.let { id -> live.observe(id).value.takeIf { it.serverId == id } }

    /** [work] with what the shared state knows of each row: a confirmed zero clears it, unknown keeps it. */
    private fun withLiveWork(work: Map<String, RunningWork>, shared: ServerSessionState): Map<String, RunningWork> {
        if (shared.serverId != serverId) return work
        var next = work
        for (root in sessionList) {
            val known = (shared.workOf(root) as? Tracked.Known)?.value ?: continue
            val shown = next[root.id]
            when {
                known.isEmpty && shown != null -> next = next - root.id
                !known.isEmpty && !known.sameAs(shown) -> next = next + (root.id to known)
            }
        }
        return next
    }

    /** The same subagents and commands; a row does not change for a title only a detailed read knows. */
    private fun RunningWork.sameAs(other: RunningWork?): Boolean = other != null &&
        commands.map { it.id } == other.commands.map { it.id } &&
        agents.map { it.session.id to it.waiting } == other.agents.map { it.session.id to it.waiting }

    /** [waiting] with what the shared state knows the running rows and their subagents wait for. */
    private fun withLiveWaiting(
        waiting: Map<String, SessionWaiting>,
        running: Set<String>,
        work: Map<String, RunningWork>,
        shared: ServerSessionState,
    ): Map<String, SessionWaiting> {
        var next = waiting
        for (root in sessionList) {
            if (root.id !in running && root.id !in waiting) continue
            val ids = listOf(root.id) + work[root.id]?.agents.orEmpty().map { it.session.id }
            val attention = shared.attentionOf(ids) as? Tracked.Known ?: continue
            val known = when (attention.value) {
                SessionAttention.Permission -> SessionWaiting.Permission
                SessionAttention.Question -> SessionWaiting.Answer
                // "Nothing" clears a badge only when it is confirmed: lists not read again since they
                // may have changed can name a request, not rule one out.
                SessionAttention.None -> if (attention.stale) continue else null
            }
            if (known == next[root.id]) continue
            next = if (known == null) next - root.id else next + (root.id to known)
        }
        return next
    }

    /**
     * Rows whose session changed in the shared state since it last changed them here (renamed or
     * archived in a chat, read with a newer turn, marked viewed) take that version; rows of
     * sessions deleted anywhere leave. A change made here and not confirmed yet is not undone:
     * only a change of the shared state moves a row. Cost and tokens change with every step and
     * move no row by themselves: the row gets them with its next change.
     */
    private fun adoptSessions(shared: ServerSessionState) {
        val changed = ArrayList<Session>()
        val seen = HashMap<String, Session>(sessionList.size)
        val gone = ArrayList<String>()
        for (row in sessionList) {
            if (row.id in shared.deleted) {
                gone += row.id
                continue
            }
            val known = shared.sessions[row.id] ?: continue
            seen[row.id] = known
            val before = adopted[row.id]
            // First sight only notes the version: the row was just read by this list or shown from its store.
            if (before != null && !before.sameRow(known) && known != row) changed += known
        }
        adopted = seen
        // All of them at once: one sort and one grouping, however many rows changed.
        placeRows(changed, gone)
    }

    private fun Session.sameRow(other: Session): Boolean = this == other.copy(cost = cost, tokens = tokens)

    /** Bursts of events (a request asked and answered) cause one read, of the sessions they are about. */
    private fun requestWaiting(roots: Set<String>? = null) {
        if (!listVisible || serverId == null) return
        waitingReads.request(WaitingScan(roots), WAITING_DEBOUNCE_MS)
    }

    /**
     * Reads the pending permissions and questions of the running listed sessions ([WaitingScan.roots]
     * of them, or all) and of their known subagents. A session whose requests could not be read keeps
     * what it showed.
     */
    private suspend fun refreshWaiting(scan: WaitingScan) {
        val server = serverId
        val state = currentState
        val listed = sessionList.mapTo(HashSet()) { it.id }
        val roots = state.running.filter { it in listed && (scan.roots == null || it in scan.roots) }
        val waiting = coroutineScope {
            roots.map { root ->
                async {
                    val ids = listOf(root) + state.work[root]?.agents.orEmpty().map { it.session.id }
                    root to waitingFor(ids).getOrElse { state.waiting[root] }
                }
            }.awaitAll()
        }
        if (serverId != server) return
        val read = roots.toSet()
        // Running sessions that were not read keep what they waited for: those nothing happened to, and
        // those a project filter leaves out, whose project cards show it.
        val kept = currentState.waiting.filterKeys { id ->
            id in currentState.running && id !in read && (scan.roots != null || id !in listed)
        }
        val answered = kept + waiting.mapNotNull { (id, w) -> w?.let { id to it } }.toMap()
        // The requests were read one session after another: one answered or asked meanwhile is in the
        // shared state, which also has every answer of this read.
        val next = liveState()?.let { shared -> withLiveWaiting(answered, currentState.running, currentState.work, shared) } ?: answered
        updateState {
            // A session that starts or stops waiting enters or leaves the unread group.
            it.copy(waiting = next, groups = group(sessionList, it.filters, next, it.manualUnread))
        }
    }

    /** What [ids] wait for, null when nothing; a failure when a request list could not be read. */
    private suspend fun waitingFor(ids: List<String>): Result<SessionWaiting?> {
        var answer = false
        for (id in ids) {
            val permissions = chat.permissions(id).getOrElse { return Result.failure(it) }
            if (permissions.isNotEmpty()) return Result.success(SessionWaiting.Permission)
            if (!answer) answer = chat.forms(id).getOrElse { return Result.failure(it) }.isNotEmpty()
        }
        return Result.success(if (answer) SessionWaiting.Answer else null)
    }

    /** Reads the whole list after [delayMs]: a search being typed, or a change no single row can show. */
    private fun scheduleReload(delayMs: Long) {
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(delayMs)
            load(initial = false)
        }
    }

    /**
     * Reads the whole list for the search and filters shown, replacing any load in flight. With
     * [awaitStream] (the start, a return to the list) it first gives the event stream a moment to
     * connect, so the connection does not read the list a second time.
     */
    private fun load(initial: Boolean, pull: Boolean = false, awaitStream: Boolean = false) {
        loadJob?.cancel()
        // This load is the reload that waited.
        debounceJob?.cancel()
        val run = LoadRun()
        loadRun = run
        updateState { it.copy(loading = initial && it.groups.isEmpty(), refreshing = pull, error = null) }
        // A list that loads while on screen scans the folders of its rows right after: they are its to
        // read from now, so a return or a reconnect does not have them read twice.
        val claim = if (listVisible && showRunningWork) serverId?.let { claimWork(it, scannedDirectories()) } else null
        loadJob = viewModelScope.launch {
            // Given back unless the scan takes it over: the load failed, was replaced, or no scan follows.
            var scanFollows = false
            try {
                scanFollows = loadList(run, pull, awaitStream) && workClaim === claim
            } finally {
                if (!scanFollows) releaseWork(claim)
            }
        }
    }

    /** Reads the list for [run]; true when it was shown and the scan of its rows was asked for. */
    private suspend fun loadList(run: LoadRun, pull: Boolean, awaitStream: Boolean): Boolean {
        val state = currentState
        val filters = state.filters
        val search = state.query.trim().ifEmpty { null }
        if (showCachedFirst) {
            if (search == null) showCached(state.directoryFilter)
            // A reconnect can replace this load mid-read; let the replacement try the cache again.
            currentCoroutineContext().ensureActive()
            showCachedFirst = false
        }
        if (awaitStream && currentState.connection != ConnectionState.Connected) {
            withTimeoutOrNull(STREAM_GRACE_MS) { this@SessionsViewModel.state.first { it.connection == ConnectionState.Connected } }
        }
        // Without a stream the server may take long to be given up: meanwhile the rows answer what is asked now.
        if (currentState.connection != ConnectionState.Connected && !rowsAnswer(search, state.directoryFilter)) {
            showLocal(search, state.directoryFilter)
        }
        // From here an event may be newer than the answer, and the answer newer than a session read one by one.
        run.reading = true
        run.live = currentState.connection == ConnectionState.Connected
        run.drops = connectionDrops
        if (listVisible) leftSinceLoad = false
        sessionReads.cancel()
        reading = emptySet()
        val result = listSessions(filters, search, state.directoryFilter)
        val active = sessions.active().getOrNull()
        // A newer filter or search cancels this load; never show its answer under the newer one.
        currentCoroutineContext().ensureActive()
        return result.fold(
            onSuccess = { listed ->
                listRetries = 0
                val beyond = pinnedBeyond(listed, search, state.directoryFilter, filters)
                listedForPin = beyond.mapTo(HashSet()) { it.id }
                val list = listed + beyond
                if (search == null && state.directoryFilter == null) allSessions = filters.effectiveStatuses to list
                sessionList = list
                listView = ListView(search, state.directoryFilter, filters.effectiveStatuses, filters.date)
                rowsView = listView
                noteListed(list, unfiltered = search == null && isUnfiltered(state.directoryFilter, filters), final = true)
                val groups = group(list, filters)
                val visible = groups.flatMapTo(HashSet()) { group -> group.sessions.map { it.id } }
                updateState {
                    val selection = it.selection.intersect(visible)
                    it.copy(
                        groups = groups,
                        localSearch = false,
                        selection = selection,
                        bulkDeleteCount = it.bulkDeleteCount.takeIf { count -> count == selection.size },
                        // The answer, with the sessions that started or ended since it arrived.
                        running = liveState()?.running?.valueOrNull ?: active ?: it.running,
                        loading = false,
                        refreshing = false,
                        error = null,
                    )
                }
                fillNewSessionDirectory()
                fillProjectUse()
                replay(run, run.events)
                readAhead()
                // The running sessions were just read: the scan does not ask for them again.
                requestWork(WorkScan(sweep = true, active = active))
                requestWaiting()
                true
            },
            onFailure = { error ->
                // The rows of another search or project are no answer to this one.
                if (!rowsAnswer(search, state.directoryFilter)) showLocal(search, state.directoryFilter)
                updateState {
                    // No match among the sessions on this device is an answer, not a failure.
                    it.copy(loading = false, refreshing = false, error = if (it.groups.isEmpty() && !it.localSearch) error.toUiText() else null)
                }
                // An unreachable server keeps its shown (possibly stored) list; the connection indicator tells.
                val background = !pull && error is OpenCodeError.Unreachable
                if (currentState.groups.isNotEmpty() && !background) sendEffect(SessionsEffect.ShowMessage(error.toUiText()))
                // No answer covers the events it was to include: each is read by itself, while the server answers at all.
                if (error !is OpenCodeError.Unreachable) replay(run, run.early + run.events)
                listStore.request(Unit, LIST_STORE_DEBOUNCE_MS)
                if (background) retryList()
                false
            },
        )
    }

    /**
     * The list could not be read while the stream is connected, so no reconnect will ask for it: it
     * is asked again a few times, further and further apart. Without a stream its connection does.
     */
    private fun retryList() {
        if (!listVisible || currentState.connection != ConnectionState.Connected || listRetries >= MAX_LIST_RETRIES) return
        scheduleReload(LIST_RETRY_MS shl listRetries++)
    }

    /** Applies again [events], received while [run] was at work; too many are read as one more list. */
    private fun replay(run: LoadRun, events: List<ServerEvent.SessionScoped>) {
        // No load is in flight for them any more: what they need is read now.
        loadRun = null
        events.forEach { applyListEvent(it, read = true) }
        if (run.overflow) scheduleReload(EVENT_DEBOUNCE_MS)
    }

    /**
     * Brings the stored transcripts of the chats on screen up to date. Only once the server answered
     * the last list asked for: the rows shown before that do not say which chats changed.
     */
    private fun readAhead() {
        val current = listVisible && loadRun == null && listView != null && currentState.connection == ConnectionState.Connected
        ahead.show(if (current) sessionList.associateBy { it.id }.let { rows -> shownRows.mapNotNull(rows::get) } else emptyList())
    }

    /**
     * Shows the sessions of [directory] (every project when null) known without the network, while the
     * server is asked: at once those of the last list of every project held in memory, then together
     * with the stored list of [directory]; without either, the stored list of every project narrowed
     * to [directory]. With nothing known the list shows it is loading instead of another project's sessions.
     */
    private suspend fun showCached(directory: String?) {
        val id = serverId ?: return
        val statuses = currentState.filters.effectiveStatuses
        val inMemory = allSessions?.takeIf { (loadedWith, _) -> loadedWith == statuses }?.second?.inDirectory(directory)
        // An empty narrowing of a single page proves nothing: the project's sessions may be older.
        val local = inMemory?.takeIf { it.isNotEmpty() || directory == null }
        if (local != null) showKnown(local, directory)
        val stored = sessions.cachedList(id, directory)
        val known = when {
            stored != null -> mergeSessions(stored, local.orEmpty())
            local != null -> return
            directory != null -> sessions.cachedList(id, null)?.inDirectory(directory)?.takeIf { it.isNotEmpty() }
            else -> null
        }
        currentCoroutineContext().ensureActive()
        when {
            known == null -> showLoading()
            known != sessionList -> showKnown(known, directory)
        }
    }

    /**
     * Whether the rows shown answer [search] in [directory]. Without a search other filters only
     * narrow the rows; under one, rows read for other filters may miss some of its matches.
     */
    private fun rowsAnswer(search: String?, directory: String?): Boolean {
        val rows = rowsView ?: return false
        return if (search == null) rows.search == null && rows.directory == directory else rows == currentView()
    }

    /**
     * Shows what this device knows of [search] in [directory] when the server does not answer it: the
     * titles of every session known, never only the rows of the previous search, so a shorter query
     * finds again what a longer one left out. Statuses none of whose sessions are known here are no
     * answer: the list then says it could not be read instead of finding nothing.
     */
    private suspend fun showLocal(search: String?, directory: String?) {
        if (search == null) return showCached(directory)
        val id = serverId ?: return
        val statuses = currentState.filters.effectiveStatuses
        val inMemory = allSessions?.takeIf { (loadedWith, _) -> loadedWith.any(statuses::contains) }?.second?.inDirectory(directory)
        // Only active sessions are stored.
        val stored = if (SessionStatus.Active in statuses) {
            listOfNotNull(directory?.let { sessions.cachedList(id, it) }, sessions.cachedList(id, null)?.inDirectory(directory))
        } else {
            emptyList()
        }
        currentCoroutineContext().ensureActive()
        val known = listOfNotNull(inMemory) + stored
        if (known.isEmpty()) return showLoading()
        val matching = known.reduce(::mergeSessions).asKnownNow().filter { it.matches(search, directory = null) }
        showKnown(matching, directory, search)
    }

    /** Stored rows with what the shared state learned since: renamed, archived or deleted sessions are not shown as they were. */
    private fun List<Session>.asKnownNow(): List<Session> {
        val shared = liveState() ?: return this
        return mapNotNull { row ->
            val known = shared.sessions[row.id]
            when {
                row.id in shared.deleted -> null
                known == null || known.updatedAt < row.updatedAt -> row
                else -> known.copy(viewedAt = listOfNotNull(row.viewedAt, known.viewedAt).maxOrNull())
            }
        }
    }

    /** Both lists, each session once in its latest version, most recently updated first. */
    private fun mergeSessions(first: List<Session>, second: List<Session>): List<Session> =
        if (second.isEmpty()) {
            first
        } else {
            (first + second).groupBy { it.id }.values.map { versions -> versions.maxBy { it.updatedAt } }.sortedByDescending { it.updatedAt }
        }

    private fun showKnown(known: List<Session>, directory: String?, search: String? = null) {
        val list = known.asKnownNow()
        sessionList = list
        listView = null
        rowsView = currentState.filters.let { ListView(search, directory, it.effectiveStatuses, it.date) }
        noteListed(list, unfiltered = search == null && isUnfiltered(directory, currentState.filters), final = false)
        updateState { it.copy(groups = group(list, currentState.filters), localSearch = search != null, loading = false, error = null) }
        fillNewSessionDirectory()
        fillProjectUse()
    }

    /** Nothing known about the list asked for: the skeleton, not the sessions of the previous filter. */
    private fun showLoading() {
        sessionList = emptyList()
        listView = null
        rowsView = null
        updateState { it.copy(groups = emptyList(), localSearch = false, loading = true, error = null) }
    }

    /** The sessions of [directory] as the server's filter lists them; all of them when null. */
    private fun List<Session>.inDirectory(directory: String?): List<Session> =
        if (directory == null) this else directoryKey(directory).let { key -> filter { directoryKey(it.directory) == key } }

    /** Lists every project's active sessions (a date or outcome narrowing them still shows recent ones). */
    private fun isUnfiltered(directory: String?, filters: SessionFilters): Boolean =
        directory == null && SessionStatus.Active in filters.effectiveStatuses

    /**
     * Remembers the directory of every listed session (for the dots of the project cards) and, when
     * asked to and [unfiltered], orders the cards by its activity. A [final] (network) list ends the ask.
     */
    private fun noteListed(list: List<Session>, unfiltered: Boolean, final: Boolean) {
        val reorder = reorderProjects && unfiltered
        if (reorder && final) reorderProjects = false
        updateState { state ->
            state.copy(
                sessionDirectories = state.sessionDirectories + list.associate { it.id to directoryKey(it.directory) },
                projectActivity = if (reorder) projectActivity(list) else state.projectActivity,
            )
        }
    }

    /** Orders the project cards by the list shown, when it is unfiltered: the user is not touching them yet. */
    private fun reorderProjectCards() {
        val state = currentState
        if (state.query.isBlank() && isUnfiltered(state.directoryFilter, state.filters) && sessionList.isNotEmpty()) {
            updateState { it.copy(projectActivity = projectActivity(sessionList)) }
        }
    }

    private fun loadProjects(cachedFirst: Boolean = false) {
        projectsStale = false
        projectsJob?.cancel()
        projectsJob = viewModelScope.launch {
            val id = serverId
            if (cachedFirst && id != null) {
                sessions.cachedProjects(id)?.let { projects ->
                    updateState { it.withProjects(projects) }
                    fillNewSessionDirectory()
                }
            }
            sessions.projects().onSuccess { projects ->
                updateState { it.withProjects(projects) }
                fillNewSessionDirectory()
            }
        }
    }

    private fun SessionsState.withProjects(projects: List<Project>) = copy(
        projects = listed(projects),
        projectsById = projects.filter { it.id != GLOBAL_PROJECT_ID }.associateBy { it.id },
    )

    /**
     * Most recent first, each folder once. OpenCode makes a project for every folder a session runs
     * in; its built-in "global" project is no folder of its own, and asking for its "/" creates a real one.
     */
    private fun listed(projects: List<Project>): List<Project> =
        projects.sortedByDescending { it.updatedAt }.filter { it.id != GLOBAL_PROJECT_ID }.distinctBy { it.directory }

    internal fun group(list: List<Session>): List<SessionGroup> = group(list, currentState.filters)

    private fun group(list: List<Session>, filters: SessionFilters): List<SessionGroup> =
        group(list, filters, currentState.waiting, currentState.manualUnread)

    /** The groups of [list] in the view of [state]: what needs the user, or every session by day. */
    private fun group(
        list: List<Session>,
        filters: SessionFilters,
        waiting: Map<String, SessionWaiting>,
        manualUnread: Set<String>,
        state: SessionsState = currentState,
    ): List<SessionGroup> =
        if (state.showsAttention) {
            attentionGroups(list.withPendingReads(), clock(), zone, filters, waiting, state.unreadSessions, manualUnread, kept)
        } else {
            groupSessions(list.withPendingReads(), pinnedIds, clock(), zone, filters, waiting.keys, state.unreadSessions, manualUnread)
        }

    /**
     * Marks [unread] as viewed at their idle watermark, a few requests at a time. The rows clear at
     * once; those the server refuses become unread again, with one message for all of them.
     */
    private fun markRead(unread: List<Session>) {
        if (currentState.markingAllRead) return
        val ids = unread.mapTo(HashSet()) { it.id }
        ids.forEach { unreadStore.setUnread(it, false) }
        val remaining = currentState.manualUnread - ids
        val marks = unread.mapNotNull { session -> session.idleAt?.let { session.id to it } }.toMap()
        if (marks.isEmpty()) {
            updateState { it.copy(manualUnread = remaining, groups = group(sessionList, it.filters, it.waiting, remaining)) }
            retainVisibleSelection()
            return
        }
        val previous = sessionList.filter { it.id in marks }.associate { it.id to it.viewedAt }
        sessionList = sessionList.map { session -> marks[session.id]?.let { session.copy(viewedAt = it) } ?: session }
        updateState {
            it.copy(
                markingAllRead = true,
                filterSheetOpen = false,
                manualUnread = remaining,
                groups = group(sessionList, it.filters, it.waiting, remaining),
            )
        }
        retainVisibleSelection()
        viewModelScope.launch {
            val permits = Semaphore(BULK_PARALLEL)
            val failed = marks.map { (id, idle) ->
                async { permits.withPermit { id.takeIf { sessions.markViewed(id, idle).isFailure } } }
            }.awaitAll().filterNotNull().toSet()
            if (failed.isNotEmpty()) {
                // A newer watermark from another client stays; only the failed marks are undone.
                sessionList = sessionList.map { session ->
                    if (session.id in failed && session.viewedAt == marks[session.id]) session.copy(viewedAt = previous[session.id]) else session
                }
                sendEffect(SessionsEffect.ShowMessage(UiText.Resource(Res.string.sessions_mark_all_read_failed)))
            }
            updateState { it.copy(markingAllRead = false, groups = group(sessionList)) }
            retainVisibleSelection()
        }
    }

    /** Shows [view]; the list keeps its rows and only groups them again. */
    private fun showView(view: SessionListView) {
        if (view == currentState.listView) return
        kept = emptySet()
        updateState { it.copy(listView = view) }
        updateState { it.copy(groups = group(sessionList)) }
        retainVisibleSelection()
    }

    /** The user's choice: shown at once and kept for the next start. */
    private fun setListView(view: SessionListView) {
        if (!currentState.attentionEnabled) return
        showView(view)
        viewModelScope.launch { settings.update { it.copy(sessionListView = view) } }
    }

    /** The listed sessions that need the user now, in the order of the Needs attention view. */
    private fun attentionNow(): List<Pair<Session, AttentionReason>> = currentState.let { s ->
        attentionSessions(sessionList.withPendingReads(), clock(), zone, s.filters, s.waiting, s.unreadSessions, s.manualUnread)
    }

    private fun startReview() {
        if (currentState.review != null || !currentState.attentionEnabled) return
        val attention = attentionNow()
        if (attention.isEmpty()) return
        updateState { it.copy(review = ReviewState.start(attention), selection = emptySet(), bulkDeleteCount = null) }
        loadReviewDetails()
    }

    /** Records [action] for the review card of [sessionId]; false when it is not a card to decide. */
    private fun decide(sessionId: String, action: ReviewAction): Boolean {
        val review = currentState.review ?: return false
        if (sessionId !in review.pending) return false
        updateState { it.copy(review = review.decide(sessionId, action)) }
        loadReviewDetails()
        return true
    }

    private fun syncReview() {
        val review = currentState.review ?: return
        val next = review.synced(attentionNow(), sessionList.associateBy { it.id })
        if (next != review) updateState { it.copy(review = next) }
        loadReviewDetails()
    }

    /**
     * Marks the card read: at once on this device, on the server only after [REVIEW_UNDO_MS] (or when
     * the review closes), so Undo meanwhile leaves no trace there. Cards waiting for a permission or
     * an answer are never marked from the review: they need the chat.
     */
    private fun reviewMarkRead(sessionId: String) {
        val review = currentState.review ?: return
        if (review.reasons[sessionId] != AttentionReason.Unread) return
        val session = sessionList.firstOrNull { it.id == sessionId } ?: review.sessions[sessionId] ?: return
        if (!decide(sessionId, ReviewAction.Read)) return
        val wasMarked = sessionId in currentState.manualUnread
        unreadStore.setUnread(sessionId, false)
        val idle = session.idleAt?.takeIf { session.isUnread }
        if (idle != null) {
            val server = serverId
            val job = viewModelScope.launch {
                delay(REVIEW_UNDO_MS)
                pendingReads.remove(sessionId)?.let { sendRead(server, sessionId, it) }
            }
            pendingReads[sessionId] = PendingRead(idle, wasMarked, job)
        }
        val marks = unreadStore.unread()
        updateState { it.copy(manualUnread = marks, groups = group(sessionList, it.filters, it.waiting, marks)) }
    }

    /** Sends every read still held back now: the review closed or starts over. */
    private fun flushReads() {
        val held = pendingReads.toMap()
        pendingReads.clear()
        val server = serverId
        held.forEach { (id, read) ->
            read.job.cancel()
            viewModelScope.launch { sendRead(server, id, read) }
        }
    }

    private suspend fun sendRead(server: String?, sessionId: String, read: PendingRead) {
        if (server == null || serverId != server) return
        sessions.markViewed(sessionId, read.idle).onSuccess {
            sessionList = sessionList.map { if (it.id == sessionId) it.copy(viewedAt = maxOf(it.viewedAt ?: 0, read.idle)) else it }
        }.onFailure {
            if (serverId != server) return
            updateState { it.copy(groups = group(sessionList)) }
            sendEffect(SessionsEffect.ShowMessage(UiText.Resource(Res.string.review_queue_mark_read_failed)))
        }
    }

    /** [this] with the reads the review holds back shown as done. */
    private fun List<Session>.withPendingReads(): List<Session> =
        if (pendingReads.isEmpty()) {
            this
        } else {
            map { session ->
                pendingReads[session.id]?.let { read -> session.copy(viewedAt = maxOf(session.viewedAt ?: 0, read.idle)) } ?: session
            }
        }

    /**
     * Takes the last review action back. A read not sent yet is simply dropped; one the server has,
     * whose watermark never moves back, becomes an unread mark on this device.
     */
    private fun reviewUndo() {
        val review = currentState.review ?: return
        val (back, step) = review.undo() ?: return
        if (step.action == ReviewAction.Read) {
            val held = pendingReads.remove(step.sessionId)
            held?.job?.cancel()
            if (held == null || held.wasMarked) unreadStore.setUnread(step.sessionId, true)
            val marks = unreadStore.unread()
            updateState { it.copy(manualUnread = marks, groups = group(sessionList, it.filters, it.waiting, marks)) }
        }
        updateState { it.copy(review = back) }
        syncReview()
    }

    /** Reads what the card of [sessionId] shows beyond the row, for the current card and the one under it. */
    private fun loadReviewDetails() {
        val review = currentState.review ?: return
        val missing = listOfNotNull(review.current, review.next).filter { it !in review.details }
        if (missing.isEmpty()) return
        updateState { s -> s.copy(review = s.review?.let { r -> r.copy(details = r.details + missing.associateWith { ReviewDetail() }) }) }
        val server = serverId
        missing.forEach { id ->
            val session = review.sessions[id] ?: return@forEach
            viewModelScope.launch {
                val detail = reviewDetail(session, review.reasons[id])
                if (serverId != server) return@launch
                updateState { s ->
                    s.copy(review = s.review?.let { r -> if (id in r.sessions) r.copy(details = r.details + (id to detail)) else r })
                }
            }
        }
    }

    /**
     * The last exchange of [session], from the stored chat when it is current, else read like the chat
     * does; and, when it waits for the user, its first request, from the shared state or the server.
     * Only read: nothing is answered or dismissed here.
     */
    private suspend fun reviewDetail(session: Session, reason: AttentionReason?): ReviewDetail {
        var permission: PermissionRequest? = null
        var question: Form? = null
        var requests = 0
        if (reason == AttentionReason.Permission || reason == AttentionReason.Answer) {
            val shared = liveState()
            val ids = listOf(session.id) + currentState.work[session.id]?.agents.orEmpty().map { it.session.id }
            for (id in ids) {
                val asked = shared?.permissions?.get(id)?.valueOrNull ?: chat.permissions(id).getOrNull().orEmpty()
                val forms = shared?.forms?.get(id)?.valueOrNull ?: chat.forms(id).getOrNull().orEmpty()
                if (permission == null) permission = asked.firstOrNull()
                if (question == null) question = forms.firstOrNull()
                requests += asked.size + forms.size
            }
        }
        val stored = serverId?.let { chat.cachedPreview(it, session.id, session.updatedAt, REVIEW_PREVIEW_MESSAGES) }.orEmpty()
        val messages = stored.ifEmpty {
            chat.messages(session.id, session.updatedAt, session.id in currentState.running).getOrNull().orEmpty()
        }
        val (prompt, reply) = lastExchange(messages)
        return ReviewDetail(loading = false, prompt = prompt, reply = reply, permission = permission, question = question, requests = requests)
    }

    private fun setPinned(sessionId: String, pinned: Boolean) {
        pins.setPinned(sessionId, pinned)
        showPins()
    }

    /** Adds or removes a status; when both are selected the two server lists are merged. */
    private fun toggleStatus(status: SessionStatus) {
        if (status == SessionStatus.Archived && !currentState.archiveSupported) return
        val filters = currentState.filters.toggleStatus(status)
        if (filters.statuses == currentState.filters.statuses) return
        sessionList = emptyList()
        listView = null
        rowsView = null
        showCachedFirst = SessionStatus.Active in filters.effectiveStatuses
        updateState { it.copy(filters = filters, groups = emptyList(), selection = emptySet(), bulkDeleteCount = null, loading = true, error = null) }
        load(initial = true)
    }

    /** Narrows the loaded list without asking the server; grouping applies the filters. */
    private fun updateFilters(transform: (SessionFilters) -> SessionFilters) {
        val filters = transform(currentState.filters)
        if (filters == currentState.filters) return
        updateState { it.copy(filters = filters, groups = group(sessionList, filters), selection = emptySet(), bulkDeleteCount = null) }
    }

    /** Replaces every filter; the server is asked again when they need other sessions. */
    private fun setFilters(wanted: SessionFilters) {
        val current = currentState.filters
        val filters = if (currentState.archiveSupported) wanted else wanted.copy(statuses = setOf(SessionStatus.Active))
        if (current.effectiveStatuses != filters.effectiveStatuses || current.date != filters.date) {
            sessionList = emptyList()
            listView = null
            rowsView = null
            showCachedFirst = true
            updateState { it.copy(filters = filters, groups = emptyList(), selection = emptySet(), bulkDeleteCount = null, loading = true, error = null) }
            load(initial = true)
        } else {
            updateState { it.copy(filters = filters, groups = group(sessionList, filters), selection = emptySet(), bulkDeleteCount = null) }
        }
    }

    /** Archives or restores [session], removing it from the list shown until the server confirms. */
    private fun setArchived(session: Session, archived: Boolean) {
        val previous = sessionList
        val status = if (archived) SessionStatus.Archived else SessionStatus.Active
        if (status !in currentState.filters.effectiveStatuses) {
            sessionList = sessionList.filterNot { it.id == session.id }
        } else {
            sessionList = sessionList.map {
                if (it.id == session.id) {
                    it.copy(archivedAt = if (archived) clock() else null)
                } else {
                    it
                }
            }
        }
        updateState { it.copy(groups = group(sessionList)) }
        viewModelScope.launch {
            sessions.setArchived(session.id, archived).onSuccess {
                sendEffect(SessionsEffect.ShowArchiveUndo(session, archived))
            }.onFailure { error ->
                sessionList = previous
                updateState { it.copy(groups = group(sessionList)) }
                sendEffect(SessionsEffect.ShowMessage(error.toUiText()))
            }
        }
    }

    private fun requestDeleteSelected() {
        val selected = currentState.selectedSessions
        if (selected.isEmpty()) return
        if (selected.size == 1) {
            updateState { it.copy(deleting = selected.single(), bulkDeleteCount = null) }
        } else {
            updateState { it.copy(bulkDeleteCount = selected.size, deleting = null) }
        }
    }

    private fun renameSelected() {
        val session = currentState.selectedSessions.singleOrNull() ?: return
        updateState { it.copy(selection = emptySet(), renaming = session) }
    }

    private fun setSelectedPinned(pinned: Boolean) {
        val selected = currentState.selectedSessions.filter { (it.id in currentState.pinned) != pinned }
        if (selected.isEmpty()) return
        selected.forEach { pins.setPinned(it.id, pinned) }
        showPins()
        retainVisibleSelection()
    }

    /** Permanent mute: the single-session sheet keeps offering the temporary choice. */
    private fun setSelectedMuted(muted: Boolean) {
        val selected = currentState.selectedSessions.filter { (it.id in currentState.muted) != muted }
        if (selected.isEmpty()) return
        selected.forEach { mutes.setMuted(it.id, muted) }
    }

    private fun setSelectedArchived(archived: Boolean) {
        if (!currentState.archiveSupported) return
        val selection = currentState.selectedSessions
        val selected = selection.filter { (it.archivedAt != null) != archived }
        if (selected.isEmpty()) return
        if (selection.size == 1) {
            setArchived(selected.single(), archived)
            retainVisibleSelection()
            return
        }
        val previous = sessionList
        val ids = selected.mapTo(HashSet()) { it.id }
        val status = if (archived) SessionStatus.Archived else SessionStatus.Active
        sessionList = if (status !in currentState.filters.effectiveStatuses) {
            sessionList.filterNot { it.id in ids }
        } else {
            sessionList.map { if (it.id in ids) it.copy(archivedAt = if (archived) clock() else null) else it }
        }
        updateState { it.copy(groups = group(sessionList)) }
        retainVisibleSelection()
        viewModelScope.launch {
            val permits = Semaphore(BULK_PARALLEL)
            val failed = selected.map { session ->
                async { session.takeIf { permits.withPermit { sessions.setArchived(session.id, archived).isFailure } } }
            }.awaitAll().filterNotNull()
            if (failed.isNotEmpty()) {
                restore(previous, failed)
                retainVisibleSelection()
                sendEffect(SessionsEffect.ShowMessage(UiText.Resource(Res.string.sessions_bulk_failed)))
            }
        }
    }

    private fun markSelectedRead() {
        val selected = currentState.selectedSessions.filter(currentState::isUnread)
        if (selected.isEmpty()) return
        markRead(selected)
    }

    private fun markSelectedUnread() {
        if (currentState.unreadSessions == UnreadSessions.Off) return
        val selected = currentState.selectedSessions.filterNot(currentState::isUnread)
        if (selected.isEmpty()) return
        selected.forEach { unreadStore.setUnread(it.id, true) }
        val marks = unreadStore.unread()
        updateState {
            it.copy(
                manualUnread = marks,
                groups = group(sessionList, it.filters, it.waiting, marks),
            )
        }
        retainVisibleSelection()
        sendEffect(SessionsEffect.ShowMessage(UiText.Resource(Res.string.sessions_mark_unread_local)))
    }

    private fun deleteSelected() {
        val selected = currentState.selectedSessions
        updateState { it.copy(bulkDeleteCount = null) }
        if (selected.isEmpty()) return
        val previous = sessionList
        val ids = selected.mapTo(HashSet()) { it.id }
        sessionList = sessionList.filterNot { it.id in ids }
        updateState { it.copy(groups = group(sessionList)) }
        retainVisibleSelection()
        viewModelScope.launch {
            val permits = Semaphore(BULK_PARALLEL)
            val results = selected.map { session ->
                async { session to permits.withPermit { sessions.delete(session.id) } }
            }.awaitAll()
            results.forEach { (session, result) ->
                if (result.isSuccess) {
                    pins.setPinned(session.id, false)
                    mutes.setMuted(session.id, false)
                    unreadStore.setUnread(session.id, false)
                }
            }
            val failed = results.mapNotNull { (session, result) -> session.takeIf { result.isFailure } }
            if (failed.isNotEmpty()) {
                restore(previous, failed)
                retainVisibleSelection()
                updateState { it.copy(deleteFailures = failed) }
            }
        }
    }

    /** Drops selected ids that an action removed from the visible list, keeping the rest. */
    private fun retainVisibleSelection() {
        updateState { state ->
            val visible = state.groups.flatMapTo(HashSet()) { group -> group.sessions.map { it.id } }
            state.copy(selection = state.selection.filterTo(HashSet()) { it in visible })
        }
    }

    /** Puts the failed sessions back as they were, keeping every successful change. */
    private fun restore(previous: List<Session>, failed: List<Session>) {
        val failedIds = failed.mapTo(HashSet()) { it.id }
        sessionList = (sessionList.filterNot { it.id in failedIds } + previous.filter { it.id in failedIds })
            .sortedByDescending { it.updatedAt }
        updateState { it.copy(groups = group(sessionList)) }
    }

    /** A deleted session leaves no pin behind. */
    private fun forgetPin(sessionId: String) {
        pins.setPinned(sessionId, false)
        showPins()
    }

    /**
     * Reads the pins again (changed here or in a chat) and moves the rows between the groups. A
     * session pinned while it is not listed is loaded; one only listed for its pin leaves with it.
     */
    private fun showPins() {
        val added = pins.pinned() - pinnedIds
        pinnedIds = pins.pinned()
        sessionList = sessionList.filterNot { it.id in listedForPin && it.id !in pinnedIds }
        updateState { it.copy(pinned = pinnedIds, groups = group(sessionList)) }
        if (added.any { id -> sessionList.none { it.id == id } }) load(initial = false)
    }

    /**
     * Pinned sessions missing from [listed], which holds only the most recent ones, that the
     * project filter and the search still include. The pin of a session that no longer exists is
     * forgotten; one that cannot be read now stays as last shown.
     */
    private suspend fun pinnedBeyond(
        listed: List<Session>,
        search: String?,
        directory: String?,
        filters: SessionFilters,
    ): List<Session> {
        val missing = pinnedIds - listed.mapTo(HashSet()) { it.id }
        if (missing.isEmpty()) return emptyList()
        val shown = sessionList.associateBy { it.id }
        val read = coroutineScope { missing.map { id -> async { id to sessions.get(id) } }.awaitAll() }
        val today = Instant.fromEpochMilliseconds(clock()).toLocalDateTime(zone).date
        return read
            .mapNotNull { (id, result) ->
                if (result.exceptionOrNull() is OpenCodeError.NotFound) {
                    pins.setPinned(id, false)
                    null
                } else {
                    result.getOrNull() ?: shown[id]
                }
            }
            .filter { it.parentId == null && filters.matches(it, today, zone) && it.matches(search, directory) }
    }

    /** Loads one or both status lists; a single failed half of a two-list load keeps the other. */
    private suspend fun listSessions(
        filters: SessionFilters,
        search: String?,
        directory: String?,
    ): Result<List<Session>> {
        val statuses = filters.effectiveStatuses
        val limit = if (filters.date == SessionDateFilter.AnyTime) DEFAULT_LIST_LIMIT else FILTERED_LIST_LIMIT
        val today = Instant.fromEpochMilliseconds(clock()).toLocalDateTime(zone).date
        val notBefore = filters.date.lowerBound(today, zone)

        // A date range keeps reading older pages until its first day; other filters take one page.
        suspend fun listStatus(archived: Boolean): Result<List<Session>> =
            if (notBefore == null) {
                sessions.list(search, directory, limit, archived = archived)
            } else {
                sessions.listUntil(search, directory, limit, archived = archived, notBefore = notBefore)
            }
        val results = if (statuses.size > 1) {
            coroutineScope {
                val active = async { listStatus(false) }
                val archived = async { listStatus(true) }
                listOf(active.await(), archived.await())
            }
        } else {
            listOf(listStatus(statuses.single() == SessionStatus.Archived))
        }
        val successful = results.mapNotNull { it.getOrNull() }
        if (successful.isEmpty()) return results.first()
        return Result.success(successful.flatten().distinctBy { it.id }.sortedByDescending { it.updatedAt })
    }

    private fun rename(title: String) {
        val session = currentState.renaming ?: return
        if (title.isBlank() || title == session.title) {
            updateState { it.copy(renaming = null) }
            return
        }
        updateState { it.copy(renaming = null) }
        val previous = sessionList
        sessionList = sessionList.map { if (it.id == session.id) it.copy(title = title) else it }
        updateState { it.copy(groups = group(sessionList)) }
        viewModelScope.launch {
            sessions.rename(session.id, title).onFailure { error ->
                sessionList = previous
                updateState { it.copy(groups = group(sessionList)) }
                sendEffect(SessionsEffect.ShowMessage(error.toUiText()))
            }
        }
    }

    private fun delete() {
        val session = currentState.deleting ?: return
        updateState { it.copy(deleting = null, selection = emptySet()) }
        val previous = sessionList
        sessionList = sessionList.filterNot { it.id == session.id }
        updateState { it.copy(groups = group(sessionList)) }
        viewModelScope.launch {
            sessions.delete(session.id).onSuccess {
                forgetPin(session.id)
                mutes.setMuted(session.id, false)
                unreadStore.setUnread(session.id, false)
            }.onFailure { error ->
                sessionList = previous
                updateState { it.copy(groups = group(sessionList)) }
                sendEffect(SessionsEffect.ShowMessage(error.toUiText()))
            }
        }
    }

    private fun startNewSession(shared: SharedContent? = null) {
        browseJob?.cancel()
        newSessionDirectoryCleared = false
        val state = currentState
        val directory = defaultDirectory(state)
            ?: ""
        val recent = (recents.recent() + sessionList.recentModels()).distinctBy { it.key }.take(settings.settings.value.recentModels)
        val favorites = recents.favorites()
        updateState { it.copy(newSession = NewSessionState(directory = directory, recentModels = recent, favoriteModels = favorites, shared = shared)) }
        if (directory.isBlank()) fillServerDirectory()
        // Folders used since the last load are new projects: list them.
        loadProjects()
        readProjectUse()
        newSessionJob?.cancel()
        newSessionJob = viewModelScope.launch {
            val dir = directory.ifBlank { null }
            launch {
                val saved = catalog.savedModels(dir)
                updateNew { if (it.models.isEmpty()) it.copy(models = saved) else it }
            }
            // A config that cannot be read only skips its step.
            val configuredRequest = async { catalog.configuredModel(dir).getOrNull() }
            val agents = catalog.agents(dir).getOrDefault(emptyList()).selectablePrimary()
            val models = catalog.models(dir).getOrDefault(emptyList())
            val configured = configuredRequest.await()
            updateNew { new ->
                withModels(
                    new.copy(
                        agents = agents,
                        configuredModel = configured,
                        agent = new.agent ?: agents.newChatAgent()?.id,
                    ),
                    models,
                )
            }
        }
    }

    /**
     * Orders the sheet's projects by their use in the last week, counted on the loaded list of
     * every project. When that list may not reach back a week (a full page whose oldest session is
     * still in the window) or none is loaded (a project filter or search narrows it), the week is
     * read once, for this opening; a failure keeps the count of the loaded list.
     */
    private fun readProjectUse() {
        useJob?.cancel()
        val since = clock() - PROJECT_USE_WINDOW_MS
        val known = unfilteredSessions()
        updateNew { it.copy(projectUse = projectUse(known.orEmpty(), since)) }
        val complete = known != null && (known.size < DEFAULT_LIST_LIMIT || known.minOf { it.updatedAt } < since)
        if (complete || serverId == null) return
        val server = serverId
        useJob = viewModelScope.launch {
            sessions.listUntil(limit = USE_LIST_LIMIT, archived = false, notBefore = since).onSuccess { week ->
                if (serverId != server) return@onSuccess
                updateNew { it.copy(projectUse = projectUse(mergeSessions(week, unfilteredSessions().orEmpty()), since)) }
            }
        }
    }

    /** The sheet opened before any list arrived: the first one orders its projects. */
    private fun fillProjectUse() {
        val new = currentState.newSession ?: return
        if (new.projectUse.isNotEmpty() || useJob?.isActive == true) return
        val known = unfilteredSessions() ?: return
        updateNew { it.copy(projectUse = projectUse(known, clock() - PROJECT_USE_WINDOW_MS)) }
    }

    /** The loaded active sessions of every project; null while a project filter or search narrows the list and none was kept. */
    private fun unfilteredSessions(): List<Session>? {
        val state = currentState
        if (state.query.isBlank() && isUnfiltered(state.directoryFilter, state.filters)) return sessionList
        return allSessions?.takeIf { (statuses, _) -> SessionStatus.Active in statuses }?.second
    }

    private fun browseFolders() {
        val new = currentState.newSession ?: return
        val start = browseStart(new.directory.trim(), currentState)
        val recent = serverId?.let(folderPreferences::recentFolders).orEmpty().take(settings.settings.value.recentFolders)
        updateNew { it.copy(browser = FolderBrowserState(path = start.orEmpty(), recent = recent)) }
        loadFolders(start)
    }

    /**
     * The parent of the selected directory, else of the latest visible project's directory, so
     * siblings are one tap away; null (the server's folder) without an absolute one.
     */
    private fun browseStart(directory: String, state: SessionsState): String? {
        val near = directory.takeIf(ServerPaths::isAbsolute)
            ?: state.visibleProjects.firstOrNull { ServerPaths.isAbsolute(it.directory) }?.directory
            ?: return null
        return ServerPaths.parent(near) ?: ServerPaths.normalize(near)
    }

    /** Opens the folder browser of the Projects picker near the filtered folder or the latest project. */
    private fun chooseFilterFolder() {
        if (currentState.projectPicker == null) return
        val start = browseStart(currentState.directoryFilter.orEmpty(), currentState)
        val recent = serverId?.let(folderPreferences::recentFolders).orEmpty().take(settings.settings.value.recentFolders)
        updatePicker { it.copy(browser = FolderBrowserState(path = start.orEmpty(), recent = recent)) }
        loadFolders(start)
    }

    /** The open folder browser: the New session sheet's, else the Projects picker's. */
    private fun browser(): FolderBrowserState? = currentState.newSession?.browser ?: currentState.projectPicker?.browser

    /** Updates the open folder browser, see [browser]. */
    private fun updateBrowser(transform: (FolderBrowserState) -> FolderBrowserState?) = updateState { state ->
        val new = state.newSession
        val picker = state.projectPicker
        when {
            new?.browser != null -> state.copy(newSession = new.copy(browser = transform(new.browser)))
            picker?.browser != null -> state.copy(projectPicker = picker.copy(browser = transform(picker.browser)))
            else -> state
        }
    }

    /** Until the start folder is listed, loads fall back to the server's folder and set the start. */
    private fun loadFolders(path: String?) {
        val browser = browser() ?: return
        val starting = browser.start == null
        browseJob?.cancel()
        updateBrowser { it.copy(loading = true, error = null) }
        browseJob = viewModelScope.launch {
            var result = catalog.listFolders(path)
            ensureActive()
            if (result.isFailure && starting && path != null) result = catalog.listFolders(null)
            ensureActive()
            result.fold(
                onSuccess = { listing ->
                    updateBrowser { current ->
                        current.copy(
                            path = listing.path,
                            parent = listing.parent,
                            folders = listing.folders,
                            loading = false,
                            error = null,
                            start = current.start ?: listing.path,
                        )
                    }
                },
                onFailure = { error ->
                    updateBrowser { it.copy(loading = false, error = error.toUiText()) }
                },
            )
        }
    }

    /**
     * Picks [path], the browsed folder or a recent one, without browsing to it: for the new session,
     * or as the filter of the Projects picker (the project's own directory when the folder has one).
     */
    private fun pickFolder(path: String?) {
        val forNewSession = currentState.newSession?.browser != null
        if (!forNewSession && currentState.projectPicker?.browser == null) return
        if (path.isNullOrBlank()) return
        serverId?.let { folderPreferences.folderPicked(it, path) }
        browseJob?.cancel()
        if (forNewSession) {
            updateNew { it.copy(directory = path, customDirectory = true, error = null, browser = null) }
        } else {
            val project = currentState.projects.firstOrNull { directoryKey(it.directory) == directoryKey(path) }
            onEvent(SessionsEvent.FilterChanged(project?.directory ?: path))
        }
    }

    /**
     * The model the new chat gets when none is picked, like OpenCode Desktop: the agent's
     * configured one, the server's configured one, then the last one used; each only when available. "Server default" in
     * Settings leaves it to the server, and so do saved models the server has not confirmed.
     */
    private fun withDefaultModel(new: NewSessionState): NewSessionState {
        if (settings.settings.value.newChatModel == NewChatModel.ServerDefault) return new.copy(defaultModel = null)
        val agent = new.agents.firstOrNull { it.id == new.agent }
        val available = if (new.modelsConfirmed) new.models else emptyList()
        return new.copy(defaultModel = newChatModel(agent, new.configuredModel, available, new.recentModels))
    }

    /**
     * [new] with the [models] the server answered with. An empty answer (a failed read, a server
     * still starting) keeps those shown. A picked model that is gone is dropped, saying so, and
     * a chat about to start with it waits for another choice.
     */
    private fun withModels(new: NewSessionState, models: List<ModelInfo>): NewSessionState {
        if (models.isEmpty()) return withDefaultModel(new)
        val gone = new.model != null && models.none { it.ref.key == new.model.key }
        return withDefaultModel(
            new.copy(
                models = models,
                modelsConfirmed = true,
                model = new.model.takeUnless { gone },
                creating = new.creating && !gone,
                error = if (gone) UiText.Resource(UiRes.string.oc_models_gone) else new.error,
            ),
        )
    }

    /**
     * The server on this phone runs in a private folder of its app that nobody can know or type:
     * with no project yet, its new session starts there, where the server itself runs. Only while
     * nothing was picked, typed or cleared meanwhile; other servers keep an empty field.
     */
    private fun fillServerDirectory() {
        val server = serverId
        if (server != ThisDevice.SERVER_ID) return
        viewModelScope.launch {
            val directory = catalog.serverDirectory().getOrNull() ?: return@launch
            if (serverId != server || newSessionDirectoryCleared) return@launch
            updateNew { new -> if (new.directory.isNotBlank() || new.customDirectory) new else new.copy(directory = directory) }
        }
    }

    /**
     * The sheet can open before anything is loaded (the widget's button at a cold start): once
     * sessions or projects arrive, it gets the directory it would have started with.
     */
    private fun fillNewSessionDirectory() {
        val new = currentState.newSession ?: return
        if (new.directory.isNotBlank() || new.customDirectory || newSessionDirectoryCleared) return
        val directory = defaultDirectory(currentState) ?: return
        updateNew { it.copy(directory = directory) }
    }

    /** The filtered project, else the latest session's or the latest project's directory; never a hidden one. */
    private fun defaultDirectory(state: SessionsState): String? = state.directoryFilter
        ?: sessionList.firstOrNull { !isHidden(it, state) }?.directory
        ?: state.visibleProjects.firstOrNull()?.directory

    /**
     * A session counts as hidden when its own directory is hidden or when its project's directory
     * is: a session in a subfolder of a hidden project (`/same/sub` of `/same`) is hidden too.
     */
    private fun isHidden(session: Session, state: SessionsState): Boolean =
        session.directory in state.hiddenDirectories ||
            state.projects.any { it.id == session.projectId && it.directory in state.hiddenDirectories }

    private fun setProjectHidden(directory: String, hidden: Boolean) {
        val id = serverId ?: return
        folderPreferences.setDirectoryHidden(id, directory, hidden)
        updateState { it.copy(hiddenDirectories = folderPreferences.hiddenDirectories(id)) }
        if (!hidden) return
        val new = currentState.newSession
        if (new != null && !new.customDirectory && new.directory == directory) {
            newSessionDirectoryCleared = true
            updateNew { it.copy(directory = "") }
        }
        if (currentState.directoryFilter == directory) onEvent(SessionsEvent.FilterChanged(null))
    }

    private fun create() {
        if (currentState.newSession?.canCreate != true) return
        updateNew { it.copy(creating = true, error = null) }
        viewModelScope.launch {
            // Until the models are read the default one is unknown, and the server would pick its own.
            newSessionJob?.join()
            confirmPickedModel()
            val new = currentState.newSession?.takeIf { it.creating } ?: return@launch
            sessions.create(new.directory.trim(), new.agent, new.effectiveModel).fold(
                onSuccess = { session ->
                    if (new.shared != null) {
                        assignedShare = shares.pending.value?.id
                        shares.assign(session.id, serverId)
                    }
                    browseJob?.cancel()
                    updateState { it.copy(newSession = null, sharing = null) }
                    sendEffect(SessionsEffect.OpenChat(session.id))
                    showRow(session)
                    loadProjects()
                },
                onFailure = { error -> updateNew { it.copy(creating = false, error = error.toUiText()) } },
            )
        }
    }

    /**
     * A model picked from the saved ones is checked with the server before a chat starts with it:
     * when it is gone, or cannot be checked, creating stops and the sheet says why.
     */
    private suspend fun confirmPickedModel() {
        val new = currentState.newSession ?: return
        if (new.model == null || new.modelsConfirmed) return
        catalog.models(new.directory.trim().ifBlank { null }).fold(
            onSuccess = { models -> updateNew { withModels(it, models) } },
            onFailure = { error -> updateNew { it.copy(creating = false, error = error.toUiText()) } },
        )
    }

    private fun updateNew(transform: (NewSessionState) -> NewSessionState) =
        updateState { state -> state.newSession?.let { state.copy(newSession = transform(it)) } ?: state }

    private fun updatePicker(transform: (ProjectPickerState) -> ProjectPickerState) =
        updateState { state -> state.projectPicker?.let { state.copy(projectPicker = transform(it)) } ?: state }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
        const val EVENT_DEBOUNCE_MS = 600L

        /** The default page; a date filter may need sessions older than it. */
        const val DEFAULT_LIST_LIMIT = 100
        const val FILTERED_LIST_LIMIT = 500

        /** Root sessions read at most to count a week of project use. */
        const val USE_LIST_LIMIT = 500

        /** While visible: directories with something at work are scanned at each tick. */
        const val RUNNING_POLL_MS = 15_000L

        /** Every directory is scanned again after this many ticks, for what no event told. */
        const val SWEEP_TICKS = 4
        const val RUNNING_EVENT_DEBOUNCE_MS = 1_000L
        const val BULK_PARALLEL = 4
        const val WAITING_DEBOUNCE_MS = 300L
        const val GLOBAL_PROJECT_ID = "global"

        /** How long a list read at start or on return waits for the stream, to be read once. */
        const val STREAM_GRACE_MS = 1_000L

        /** The first wait before a list that failed is asked again; it doubles each time. */
        const val LIST_RETRY_MS = 2_000L
        const val MAX_LIST_RETRIES = 5
        const val SESSION_READ_DEBOUNCE_MS = 300L

        /** More changed rows than this are read as one list. */
        const val MAX_SESSION_READS = 8
        const val LIST_STORE_DEBOUNCE_MS = 500L
        const val MAX_REPLAYED_EVENTS = 64
        const val MAX_SUBAGENTS = 512

        /** How long what runs stays unconfirmed on screen before it is dimmed. */
        const val PROVISIONAL_GRACE_MS = 2_000L

        /** How long a read marked in the review waits on this device, where Undo can still drop it. */
        const val REVIEW_UNDO_MS = 4_000L

        /** Stored messages read for a review card: enough for the last prompt and its answer. */
        const val REVIEW_PREVIEW_MESSAGES = 8
    }
}

/**
 * A list load. Until it asks the server ([reading]) its answer includes every event received; from
 * then on an event may be newer than the answer, so it is applied again after it. [live] and [drops] tell whether it asked under the stream connection that is announced later.
 */
private class LoadRun {
    var reading = false
    var live = false
    var drops = 0

    /** Received before the server was asked: the answer includes them. */
    val early = mutableListOf<ServerEvent.SessionScoped>()

    /** Received while the server was answering. */
    val events = mutableListOf<ServerEvent.SessionScoped>()
    var overflow = false
}

/** A read marked in the review, sent after [job]'s wait; [wasMarked] is the unread mark Undo restores. */
private class PendingRead(val idle: Long, val wasMarked: Boolean, val job: Job)

/** The search and server-side filters a list was read for. */
private data class ListView(
    val search: String?,
    val directory: String?,
    val statuses: Set<SessionStatus>,
    val date: SessionDateFilter,
)

/**
 * A scan of running work: every directory ([sweep]) or only [directories]; [active] holds the
 * running sessions when the list load has just read them.
 */
private data class WorkScan(
    val sweep: Boolean = false,
    val directories: Set<String> = emptySet(),
    val active: Set<String>? = null,
) {
    // One of the merged requests may be newer than the running sessions read: they are read again.
    operator fun plus(other: WorkScan) = WorkScan(sweep || other.sweep, directories + other.directories)
}

/** Whose pending requests to read: [roots], or every running listed session when null. */
private data class WaitingScan(val roots: Set<String>?) {
    operator fun plus(other: WaitingScan) =
        WaitingScan(if (roots == null || other.roots == null) null else roots + other.roots)
}
