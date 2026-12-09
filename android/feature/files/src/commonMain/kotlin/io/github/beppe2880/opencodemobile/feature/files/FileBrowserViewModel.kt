package io.github.beppe2880.opencodemobile.feature.files

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.launch

data class FileBrowserTarget(val directory: String, val folder: String)

data class FileBrowserState(
    val entries: List<WorkspaceEntry> = emptyList(),
    val loading: Boolean = true,
    val error: UiText? = null,
)

sealed interface FileBrowserEvent {
    data object Reload : FileBrowserEvent
    data object Back : FileBrowserEvent
    data class Open(val entry: WorkspaceEntry) : FileBrowserEvent
}

sealed interface FileBrowserEffect {
    data object NavigateBack : FileBrowserEffect
    data class Open(val entry: WorkspaceEntry) : FileBrowserEffect
}

class FileBrowserViewModel(
    private val target: FileBrowserTarget,
    private val files: FileRepository,
) : BaseViewModel<FileBrowserState, FileBrowserEvent, FileBrowserEffect>(FileBrowserState()) {

    init {
        load()
    }

    override fun onEvent(event: FileBrowserEvent) {
        when (event) {
            FileBrowserEvent.Reload -> if (!currentState.loading) load()
            FileBrowserEvent.Back -> sendEffect(FileBrowserEffect.NavigateBack)
            is FileBrowserEvent.Open -> sendEffect(FileBrowserEffect.Open(event.entry))
        }
    }

    private fun load() {
        updateState { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            files.list(target.directory, target.folder).fold(
                onSuccess = { entries -> updateState { FileBrowserState(entries = entries, loading = false) } },
                onFailure = { error -> updateState { it.copy(loading = false, error = error.toUiText()) } },
            )
        }
    }
}
