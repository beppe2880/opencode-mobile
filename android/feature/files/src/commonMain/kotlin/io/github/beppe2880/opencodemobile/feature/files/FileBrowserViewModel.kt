package io.github.beppe2880.opencodemobile.feature.files

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

data class FileBrowserTarget(val directory: String, val folder: String)

data class FileSearch(
    val query: String = "",
    val matches: List<WorkspaceEntry> = emptyList(),
    val loading: Boolean = false,
    val error: UiText? = null,
) {
    fun filterFolder(entries: List<WorkspaceEntry>): List<WorkspaceEntry> {
        val term = query.trim()
        return entries.filter { it.name.contains(term, ignoreCase = true) }
    }
}

data class FileBrowserState(
    val entries: List<WorkspaceEntry>? = null,
    val loading: Boolean = true,
    val error: UiText? = null,
    val refreshFailed: Boolean = false,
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
    data class Open(val entry: WorkspaceEntry) : FileBrowserEffect
}

class FileBrowserViewModel(
    private val target: FileBrowserTarget,
    private val files: FileRepository,
    private val events: EventRepository,
    private val catalog: CatalogRepository,
) : BaseViewModel<FileBrowserState, FileBrowserEvent, FileBrowserEffect>(FileBrowserState()) {

    private var visible = false
    private var connections = 0L
    private var retryAfterConnection: Long? = null
    private var retryWithStreamConnected = false
    private var delayedRetry: Job? = null
    private var searchJob: Job? = null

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
            FileBrowserEvent.StartSearch -> updateState { it.copy(search = FileSearch()) }
            is FileBrowserEvent.QueryChanged -> search(event.query)
            FileBrowserEvent.RetrySearch -> currentState.search?.let { search(it.query, retry = true) }
            FileBrowserEvent.Back -> if (currentState.search != null) {
                searchJob?.cancel()
                updateState { it.copy(search = null) }
            } else {
                sendEffect(FileBrowserEffect.NavigateBack)
            }
            is FileBrowserEvent.Open -> sendEffect(FileBrowserEffect.Open(event.entry))
            is FileBrowserEvent.VisibilityChanged -> {
                visible = event.visible
                if (visible) recoverRefresh() else cancelDelayedRetry()
            }
        }
    }

    private fun search(query: String, retry: Boolean = false) {
        val previous = currentState.search ?: return
        val term = query.trim()
        if (!retry && previous.query.trim() == term) {
            updateState { it.copy(search = previous.copy(query = query)) }
            return
        }
        searchJob?.cancel()
        updateState { it.copy(search = FileSearch(query, loading = term.isNotEmpty())) }
        if (term.isEmpty()) return
        searchJob = viewModelScope.launch {
            if (!retry) delay(300)
            val result = catalog.findFiles(target.directory, term)
            ensureActive()
            updateState { state ->
                state.copy(
                    search = state.search?.copy(
                        loading = false,
                        // fs.find also suggests fuzzy matches. Use the same literal filter as the folder.
                        matches = result.getOrNull().orEmpty()
                            .filter { it.contains(term, ignoreCase = true) }
                            .map { WorkspaceEntry(it, isDirectory = false) },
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
        updateState { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            files.list(target.directory, target.folder).fold(
                onSuccess = { entries -> updateState { it.copy(entries = entries, loading = false, refreshFailed = false) } },
                onFailure = { error ->
                    if (error.isTemporaryRefreshFailure() && currentState.entries != null) {
                        retryAfterConnection = connectionAtStart
                        retryWithStreamConnected = allowDelayedRetry
                        updateState { it.copy(loading = false, refreshFailed = true) }
                    } else {
                        updateState { FileBrowserState(loading = false, error = error.toUiText(), search = it.search) }
                    }
                },
            )
            recoverRefresh()
        }
    }
}

private fun Throwable.isTemporaryRefreshFailure(): Boolean =
    this is OpenCodeError.Unreachable || (this is OpenCodeError.Server && status in 502..504)

internal const val REFRESH_RETRY_DELAY_MS = 2_000L
