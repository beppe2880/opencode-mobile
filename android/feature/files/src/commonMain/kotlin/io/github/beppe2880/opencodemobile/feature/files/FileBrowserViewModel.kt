package io.github.beppe2880.opencodemobile.feature.files

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Clock

data class FileBrowserTarget(val directory: String, val folder: String)

data class FileSearch(
    val query: String = "",
    val local: List<WorkspaceEntry>? = null,
    val matches: List<WorkspaceEntry> = emptyList(),
    val reachedLimit: Int? = null,
    val loading: Boolean = false,
    val error: UiText? = null,
) {
    val noMatches: Boolean get() = local != null && local.isEmpty() && matches.isEmpty() && !loading && error == null
}

data class FileBrowserState(
    val entries: List<WorkspaceEntry>? = null,
    val loading: Boolean = true,
    val error: UiText? = null,
    /** The server answered the last refresh with a gateway error; [entries] are kept. */
    val refreshFailed: Boolean = false,
    /**
     * The server could not be reached: [entries] are the last listing known ([savedAt]), or null when this
     * device never saved one for the folder.
     */
    val offline: Boolean = false,
    /** When [entries] were read from the server, epoch milliseconds; null while they are fresh. */
    val savedAt: Long? = null,
    /** Git's marks for this folder; none outside a repository, before they load or when they fail. */
    val changes: FolderChanges = FolderChanges.None,
    /** Deleted files of this folder, which the listing no longer has: shown after it. */
    val deleted: List<FileChange> = emptyList(),
    val search: FileSearch? = null,
)

sealed interface FileBrowserEvent {
    data object Reload : FileBrowserEvent
    data object Back : FileBrowserEvent
    data object StartSearch : FileBrowserEvent
    data class QueryChanged(val query: String) : FileBrowserEvent
    data object RetrySearch : FileBrowserEvent
    data class Open(val entry: WorkspaceEntry) : FileBrowserEvent
    data class VisibilityChanged(val visible: Boolean) : FileBrowserEvent
}

sealed interface FileBrowserEffect {
    data object NavigateBack : FileBrowserEffect

    /** [change] is how Git marks the file, null when it is unchanged or its status is not known. */
    data class Open(val entry: WorkspaceEntry, val change: FileChangeKind? = null) : FileBrowserEffect
}

class FileBrowserViewModel(
    private val target: FileBrowserTarget,
    private val files: FileRepository,
    private val events: EventRepository,
    private val catalog: CatalogRepository,
    private val vcs: VcsRepository,
    /** Where searches run and Git's changes are sorted into this folder's marks, off the main thread. */
    private val compute: CoroutineDispatcher = Dispatchers.Default,
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : BaseViewModel<FileBrowserState, FileBrowserEvent, FileBrowserEffect>(FileBrowserState()) {

    private var visible = false
    private var connections = 0L
    private var retryAfterConnection: Long? = null
    private var retryWithStreamConnected = false
    private var delayedRetry: Job? = null
    private var changesJob: Job? = null
    private var searchJob: Job? = null

    /** When the fresh listing shown was read, for the offline label after a refresh fails. */
    private var loadedAt: Long? = null

    /** A watched file of this folder came or went while the browser was hidden. */
    private var changedWhileHidden = false

    init {
        viewModelScope.launch {
            events.events.collect { event ->
                when {
                    event == ServerEvent.Connected -> {
                        connections++
                        recoverRefresh()
                    }
                    event is ServerEvent.FileChanged && changesListing(event, target) -> when {
                        visible && !currentState.loading -> load()
                        else -> changedWhileHidden = true
                    }
                }
            }
        }
        load()
    }

    override fun onEvent(event: FileBrowserEvent) {
        when (event) {
            FileBrowserEvent.Reload -> if (!currentState.loading) load()
            FileBrowserEvent.StartSearch -> updateState { it.copy(search = FileSearch()) }
            is FileBrowserEvent.QueryChanged -> search(event.query)
            FileBrowserEvent.RetrySearch -> currentState.search?.let { runSearch(it.query, retry = true) }
            FileBrowserEvent.Back -> if (currentState.search != null) {
                searchJob?.cancel()
                updateState { it.copy(search = null) }
            } else {
                sendEffect(FileBrowserEffect.NavigateBack)
            }
            is FileBrowserEvent.Open -> sendEffect(FileBrowserEffect.Open(event.entry, changeOf(event.entry)))
            is FileBrowserEvent.VisibilityChanged -> {
                visible = event.visible
                when {
                    !visible -> cancelDelayedRetry()
                    changedWhileHidden && !currentState.loading -> load()
                    else -> recoverRefresh()
                }
            }
        }
    }

    private fun changeOf(entry: WorkspaceEntry): FileChangeKind? {
        val kind = currentState.changes.all[entry.path]?.kind
        // Deleted in Git but written again since: there is a file to read.
        val exists = kind == FileChangeKind.Deleted && currentState.deleted.none { it.path == entry.path }
        return if (exists) FileChangeKind.Modified else kind
    }

    private fun search(query: String) {
        val previous = currentState.search ?: return
        if (previous.query.trim() == query.trim()) {
            updateState { it.copy(search = previous.copy(query = query)) }
            return
        }
        runSearch(query)
    }

    private fun runSearch(query: String, retry: Boolean = false) {
        searchJob?.cancel()
        val term = query.trim()
        val entries = currentState.entries
        val cachedLocal = if (retry) currentState.search?.local else null
        // Clear previous matches so users cannot open stale results
        // while the new query is being processed.
        updateState { it.copy(search = FileSearch(query, local = cachedLocal, loading = term.isNotEmpty())) }
        if (term.isEmpty() || entries == null) return
        searchJob = viewModelScope.launch {
            val remote = async(compute) {
                if (!retry) delay(300)
                catalog.findFiles(target.directory, term, limit = 50)
            }
            val local = cachedLocal ?: withContext(compute) {
                entries.filter {
                    ensureActive()
                    // Search only the filename without copying it out of each path on every keystroke.
                    it.path.indexOf(term, startIndex = it.path.lastIndexOf('/') + 1, ignoreCase = true) >= 0
                }
            }
            // A retry already has local rows. If the server won the race, publish both sections together.
            if (cachedLocal == null && !remote.isCompleted) {
                updateState { it.copy(search = it.search?.copy(local = local)) }
            }
            val result = remote.await()
            val (other, reachedLimit) = withContext(compute) {
                // Local search matches filenames only. Worktree search also matches
                // relative paths, but excludes fuzzy hits without a literal match.
                // Index only the small server response, never the entire folder.
                val response = result.getOrNull()
                val paths = linkedSetOf<String>()
                var limit = response?.reachedLimit
                // fs.find ranks literal hits first, so any fuzzy hit means none were cut off.
                for (path in response?.paths.orEmpty()) {
                    if (path.contains(term, ignoreCase = true)) paths.add(path) else limit = null
                }
                for (entry in local) {
                    if (paths.isEmpty()) break
                    ensureActive()
                    paths.remove(entry.path)
                }
                paths.map { WorkspaceEntry(it, isDirectory = false) } to limit
            }
            updateState { state ->
                state.copy(
                    search = state.search?.copy(
                        local = local,
                        loading = false,
                        matches = other,
                        reachedLimit = reachedLimit,
                        error = result.exceptionOrNull()?.toUiText(),
                    ),
                )
            }
        }
    }

    private fun recoverRefresh() {
        val failedOn = retryAfterConnection ?: return
        if (!visible || currentState.loading) return
        if (connections > failedOn) {
            load()
            return
        }
        if (!retryWithStreamConnected || delayedRetry != null || events.connection.value != ConnectionState.Connected) return
        // The file request can fail without interrupting the shared event stream.
        delayedRetry = viewModelScope.launch {
            delay(REFRESH_RETRY_DELAY_MS)
            delayedRetry = null
            if (events.connection.value == ConnectionState.Connected) load(allowDelayedRetry = false)
        }
    }

    private fun cancelDelayedRetry() {
        delayedRetry?.cancel()
        delayedRetry = null
    }

    private fun load(allowDelayedRetry: Boolean = true) {
        cancelDelayedRetry()
        // A reconnect may arrive while the HTTP request is still in flight.
        val connectionAtStart = connections
        retryAfterConnection = null
        retryWithStreamConnected = false
        changedWhileHidden = false
        updateState { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            // The listing saved on this device shows while the server is asked, unless the server answers first.
            val saved = if (currentState.entries == null) launch { showSaved() } else null
            val result = files.list(target.directory, target.folder)
            // Without the server's listing, the saved one is what the folder shows.
            if (result.isSuccess) saved?.cancel() else saved?.join()
            result.fold(
                onSuccess = { entries ->
                    loadedAt = clock()
                    // A refresh can change matches elsewhere in the worktree
                    // even when the current folder's contents are unchanged.
                    val changed = currentState.entries !== entries
                    updateState {
                        it.copy(entries = entries, loading = false, refreshFailed = false, offline = false, savedAt = null).withMarks(it.changes)
                    }
                    if (changed) currentState.search?.query?.takeIf { it.isNotBlank() }?.let { runSearch(it) }
                },
                onFailure = { error ->
                    val offline = error is OpenCodeError.Unreachable
                    if (offline || (error.isTemporaryRefreshFailure() && currentState.entries != null)) {
                        retryAfterConnection = connectionAtStart
                        retryWithStreamConnected = allowDelayedRetry
                        updateState { state ->
                            state.copy(
                                loading = false,
                                refreshFailed = !offline,
                                offline = offline,
                                savedAt = state.entries?.let { state.savedAt ?: loadedAt },
                            )
                        }
                    } else {
                        searchJob?.cancel()
                        loadedAt = null
                        updateState { FileBrowserState(loading = false, error = error.toUiText(), search = it.search) }
                    }
                },
            )
            recoverRefresh()
        }
        loadChanges()
    }

    private suspend fun showSaved() {
        val saved = files.savedList(target.directory, target.folder) ?: return
        val connection = events.connection.value
        updateState { state ->
            if (state.entries != null) return@updateState state
            state.copy(
                entries = saved.entries,
                savedAt = saved.savedAt,
                // Labelled at once while the stream is known to be down; otherwise when the request fails.
                offline = connection == ConnectionState.Disconnected || connection == ConnectionState.Reconnecting,
            ).withMarks(state.changes)
        }
    }

    /**
     * Git's marks load beside the listing. The old ones stay while they load; when they fail (or
     * outside a repository) the folder shows none rather than marks that may no longer be true.
     */
    private fun loadChanges() {
        changesJob?.cancel()
        changesJob = viewModelScope.launch {
            val marks = vcs.fileChanges(target.directory).fold(
                onSuccess = { changes -> withContext(compute) { FolderChanges.of(target.folder, changes) } },
                onFailure = { FolderChanges.None },
            )
            updateState { it.withMarks(marks) }
        }
    }
}

/** This state with [changes] as its marks, and the deleted files they add after the listing. */
private fun FileBrowserState.withMarks(changes: FolderChanges): FileBrowserState =
    copy(changes = changes, deleted = entries?.let(changes::deleted).orEmpty())

private fun Throwable.isTemporaryRefreshFailure(): Boolean =
    this is OpenCodeError.Unreachable || (this is OpenCodeError.Server && status in 502..504)

internal const val REFRESH_RETRY_DELAY_MS = 2_000L
