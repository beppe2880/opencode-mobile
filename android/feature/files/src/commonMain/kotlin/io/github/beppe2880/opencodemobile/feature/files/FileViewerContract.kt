package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLine
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

/** A way to show a file. The switch offers the ones in [FileViewerState.views] when there are several. */
enum class FileView { Diff, Full }

/** Why a changed file has no diff to show. */
sealed interface DiffProblem {
    /** Nothing Git compares by line: a binary or empty file, or only its permissions changed. */
    data object NoLines : DiffProblem

    /** The server left the lines out because there are too many. */
    data object TooLarge : DiffProblem

    /** The file was committed or restored since the browser marked it. */
    data object NoChange : DiffProblem

    data class Failed(val message: UiText) : DiffProblem
}

/** The parsed diff of the file and what [change] it adds up to. */
@Immutable
data class DiffContent(val change: FileChange, val lines: List<DiffLine>)

@Immutable
data class FileViewerState(
    /** Folder of the session the file was opened from. */
    val directory: String,
    /** Absolute, or relative to [directory]. */
    val path: String,
    /** How Git marks the file; null when it opens as an unchanged one, without a diff. */
    val change: FileChangeKind? = null,
    /** The view picked, shown while it is one of [views]. */
    val picked: FileView = FileView.Full,
    val contentLoading: Boolean = false,
    val content: FileContent? = null,
    /** Reading failed and nothing is shown. */
    val error: UiText? = null,
    val diffLoading: Boolean = false,
    val diff: DiffContent? = null,
    val diffProblem: DiffProblem? = null,
    val wrap: Boolean = true,
) {
    val name: String get() = path.trimEnd('/').substringAfterLast('/')

    /** The path as the session sees it: relative inside its folder, absolute outside. */
    val displayPath: String
        get() = directory.trimEnd('/').takeIf { it.isNotEmpty() && path.startsWith("$it/") }
            ?.let { path.removePrefix("$it/") }
            ?: path

    /** The views this file has: a deleted one has nothing else to read, and without a diff only the file is left. */
    val views: List<FileView>
        get() = when {
            change == FileChangeKind.Deleted -> listOf(FileView.Diff)
            change == null || diffProblem != null -> listOf(FileView.Full)
            else -> listOf(FileView.Diff, FileView.Full)
        }

    val view: FileView get() = picked.takeIf { it in views } ?: views.first()

    /** The view on screen is being read. */
    val loading: Boolean get() = if (view == FileView.Diff) diffLoading else contentLoading
}

sealed interface FileViewerEvent {
    data object Reload : FileViewerEvent
    data object ToggleWrap : FileViewerEvent
    data class ViewSelected(val view: FileView) : FileViewerEvent
    data object Back : FileViewerEvent
}

sealed interface FileViewerEffect {
    data object NavigateBack : FileViewerEffect

    /** A reload failed while the earlier copy stays on screen. */
    data class ShowMessage(val message: UiText) : FileViewerEffect
}
