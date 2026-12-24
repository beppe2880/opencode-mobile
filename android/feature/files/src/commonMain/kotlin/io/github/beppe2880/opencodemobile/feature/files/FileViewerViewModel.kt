package io.github.beppe2880.opencodemobile.feature.files

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.ChangedFileView
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.diff.UnifiedDiff
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Read-only view of one file of the server: its text or image, and the diff of a changed one. */
class FileViewerViewModel(
    target: FileTarget,
    private val files: FileRepository,
    private val vcs: VcsRepository,
    settings: SettingsRepository,
    private val compute: CoroutineDispatcher = Dispatchers.Default,
) : BaseViewModel<FileViewerState, FileViewerEvent, FileViewerEffect>(
    FileViewerState(
        directory = target.directory,
        path = target.path,
        change = target.change,
        picked = when (settings.settings.value.changedFileView) {
            ChangedFileView.Diff -> FileView.Diff
            ChangedFileView.FullFile -> FileView.Full
        },
        wrap = settings.settings.value.wrapFileLines,
    ),
) {

    private var contentJob: Job? = null
    private var diffJob: Job? = null

    init {
        loadShown()
    }

    override fun onEvent(event: FileViewerEvent) {
        when (event) {
            FileViewerEvent.Reload -> reload()
            FileViewerEvent.ToggleWrap -> updateState { it.copy(wrap = !it.wrap) }
            is FileViewerEvent.ViewSelected -> {
                updateState { it.copy(picked = event.view) }
                loadShown()
            }
            FileViewerEvent.Back -> sendEffect(FileViewerEffect.NavigateBack)
        }
    }

    /** Reads the view on screen unless it is there already or on its way. */
    private fun loadShown() {
        val state = currentState
        when (state.view) {
            FileView.Diff -> if (state.diff == null && !state.diffLoading) loadDiff()
            FileView.Full -> if (state.content == null && !state.contentLoading) loadContent()
        }
    }

    private fun reload() {
        val state = currentState
        when (state.view) {
            FileView.Diff -> {
                // The file may have changed too: it is read again when it is shown.
                contentJob?.cancel()
                updateState { it.copy(content = null, contentLoading = false, error = null) }
                loadDiff()
            }
            FileView.Full -> {
                diffJob?.cancel()
                updateState { it.copy(diff = null, diffLoading = false) }
                loadContent()
                // Without a diff there was no switch: it comes back if there is one now.
                if (state.diffProblem != null) loadDiff()
            }
        }
    }

    private fun loadContent() {
        contentJob?.cancel()
        // A reload keeps the file on screen until the new copy arrives.
        updateState { it.copy(contentLoading = true, error = null) }
        contentJob = viewModelScope.launch {
            val state = currentState
            files.read(state.directory, state.path).fold(
                onSuccess = { content -> updateState { it.copy(contentLoading = false, content = content, error = null) } },
                onFailure = { error ->
                    updateState { it.copy(contentLoading = false, error = error.toUiText().takeIf { _ -> it.content == null }) }
                    if (currentState.content != null) sendEffect(FileViewerEffect.ShowMessage(error.toUiText()))
                },
            )
        }
    }

    private fun loadDiff() {
        diffJob?.cancel()
        updateState { it.copy(diffLoading = true) }
        diffJob = viewModelScope.launch {
            val state = currentState
            vcs.fileDiff(state.directory, state.path).fold(
                onSuccess = { diff ->
                    val problem = problemOf(diff)
                    val content = if (diff == null || problem != null) null else withContext(compute) { diffContent(diff) }
                    updateState { it.copy(diffLoading = false, diff = content, diffProblem = problem) }
                },
                onFailure = { error ->
                    if (currentState.diff != null) {
                        updateState { it.copy(diffLoading = false) }
                        sendEffect(FileViewerEffect.ShowMessage(error.toUiText()))
                    } else {
                        updateState { it.copy(diffLoading = false, diffProblem = DiffProblem.Failed(error.toUiText())) }
                    }
                },
            )
            // Without a diff the file itself is what is left to show.
            if (currentState.view == FileView.Full) loadShown()
        }
    }

    private fun diffContent(diff: FileDiff): DiffContent {
        val kind = when (diff.status) {
            "added" -> FileChangeKind.Added
            "deleted" -> FileChangeKind.Deleted
            else -> FileChangeKind.Modified
        }
        return DiffContent(FileChange(diff.path, kind, diff.additions, diff.deletions), UnifiedDiff.parse(diff.patch))
    }

    private fun problemOf(diff: FileDiff?): DiffProblem? = when {
        diff == null -> DiffProblem.NoChange
        diff.hasLines -> null
        diff.additions + diff.deletions > 0 -> DiffProblem.TooLarge
        else -> DiffProblem.NoLines
    }
}

/** The file to show: [path] is absolute or relative to [directory]. With a [change], relative, its diff can be shown too. */
data class FileTarget(val directory: String, val path: String, val change: FileChangeKind? = null)
