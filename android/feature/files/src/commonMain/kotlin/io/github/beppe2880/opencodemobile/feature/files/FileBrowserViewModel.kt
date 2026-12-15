package io.github.beppe2880.opencodemobile.feature.files

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FileChange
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FileBrowserTarget(val directory: String, val folder: String)

data class FileBrowserState(
    val entries: List<WorkspaceEntry>? = null,
    val loading: Boolean = true,
    val error: UiText? = null,
    val refreshFailed: Boolean = false,
    /** Git's marks for this folder; none outside a repository, before they load or when they fail. */
    val changes: FolderChanges = FolderChanges.None,
    /** Deleted files of this folder, which the listing no longer has: shown after it. */
    val deleted: List<FileChange> = emptyList(),
)

sealed interface FileBrowserEvent {
    data object Reload : FileBrowserEvent
    data object Back : FileBrowserEvent
    data class Open(val entry: WorkspaceEntry) : FileBrowserEvent
    data class VisibilityChanged(val visible: Boolean) : FileBrowserEvent
}

sealed interface FileBrowserEffect {
    data object NavigateBack : FileBrowserEffect
    data class Open(val entry: WorkspaceEntry) : FileBrowserEffect
}

class FileBrowserViewModel(
    private val target: FileBrowserTarget,
    private val files: FileRepository,
    private val events: EventRepository,
    private val vcs: VcsRepository,
    /** Where Git's changes are sorted into this folder's marks, off the main thread. */
    private val compute: CoroutineDispatcher = Dispatchers.Default,
) : BaseViewModel<FileBrowserState, FileBrowserEvent, FileBrowserEffect>(FileBrowserState()) {

    private var visible = false
    private var connections = 0L
    private var retryAfterConnection: Long? = null
    private var retryWithStreamConnected = false
    private var delayedRetry: Job? = null
    private var changesJob: Job? = null

    init {
        viewModelScope.launch {
            events.events.collect { event ->
                if (event == ServerEvent.Connected) {
                    connections++
                    recoverRefresh()
                }
            }
        }
        load()
    }

    override fun onEvent(event: FileBrowserEvent) {
        when (event) {
            FileBrowserEvent.Reload -> if (!currentState.loading) load()
            FileBrowserEvent.Back -> sendEffect(FileBrowserEffect.NavigateBack)
            is FileBrowserEvent.Open -> sendEffect(FileBrowserEffect.Open(event.entry))
            is FileBrowserEvent.VisibilityChanged -> {
                visible = event.visible
                if (visible) recoverRefresh() else cancelDelayedRetry()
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
        updateState { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            files.list(target.directory, target.folder).fold(
                onSuccess = { entries -> updateState { FileBrowserState(entries = entries, loading = false).withMarks(it.changes) } },
                onFailure = { error ->
                    if (error.isTemporaryRefreshFailure() && currentState.entries != null) {
                        retryAfterConnection = connectionAtStart
                        retryWithStreamConnected = allowDelayedRetry
                        updateState { it.copy(loading = false, refreshFailed = true) }
                    } else {
                        updateState { FileBrowserState(loading = false, error = error.toUiText()) }
                    }
                },
            )
            recoverRefresh()
        }
        loadChanges()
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
