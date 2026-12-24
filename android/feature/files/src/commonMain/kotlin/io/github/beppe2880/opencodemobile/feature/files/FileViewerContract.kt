package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.domain.FilePreview
import io.github.beppe2880.opencodemobile.core.domain.FileProgress
import io.github.beppe2880.opencodemobile.core.domain.FileReader
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLine
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFile
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFileAction
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.feature.files.player.PlayerStatus
import io.github.beppe2880.opencodemobile.feature.files.preview.CsvTable
import io.github.beppe2880.opencodemobile.feature.files.preview.ZipListing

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

/** The whole file on this device: [uri] as [io.github.beppe2880.opencodemobile.core.domain.FileRepository.localCopy] returns it. */
@Immutable
data class LocalFile(val name: String, val mime: String, val uri: String)

/** A file being downloaded to be handed to the system with [action]. */
@Immutable
data class FileExportProgress(val action: MediaFileAction, val progress: FileProgress? = null)

@Immutable
data class FileViewerState(
    /** Folder of the session the file was opened from. */
    val directory: String,
    /** Absolute, or relative to [directory]; blank when the file is only on this device. */
    val path: String,
    /** Read earlier onto this device: used instead of the server while it is there. */
    val cached: String? = null,
    /** The name to show when [path] does not tell it. */
    val title: String? = null,
    /** How Git marks the file; null when it opens as an unchanged one, without a diff. */
    val change: FileChangeKind? = null,
    /** The view picked, shown while it is one of [views]. */
    val picked: FileView = FileView.Full,
    val contentLoading: Boolean = false,
    val content: FileContent? = null,
    /** How the file is shown, from its type. */
    val preview: FilePreview = FilePreview.Content,
    /** The whole file, for a [preview] that needs it. */
    val local: LocalFile? = null,
    /** The open file, for a [preview] that is played, and how far its player got. */
    val reader: FileReader? = null,
    val player: PlayerStatus = PlayerStatus.Loading,
    /** The rows of a CSV file, shown instead of its text while [asTable]. */
    val table: CsvTable? = null,
    val asTable: Boolean = true,
    /** What a ZIP archive holds. */
    val archive: ZipListing? = null,
    /** The file arrived and cannot be shown: damaged, protected or in a format the system does not know. */
    val damaged: Boolean = false,
    /** How much of [local] arrived while it is being downloaded. */
    val progress: FileProgress? = null,
    /** The size of a file above what is downloaded for a preview. */
    val tooLarge: Long? = null,
    /** Reading failed and nothing is shown. */
    val error: UiText? = null,
    val diffLoading: Boolean = false,
    val diff: DiffContent? = null,
    val diffProblem: DiffProblem? = null,
    val wrap: Boolean = true,
    /** A download started by Share or Save; null when none. */
    val export: FileExportProgress? = null,
) {
    val name: String get() = title ?: path.trimEnd('/').substringAfterLast('/')

    /** The path as the session sees it: relative inside its folder, absolute outside. */
    val displayPath: String
        get() = directory.trimEnd('/').takeIf { it.isNotEmpty() && path.startsWith("$it/") }
            ?.let { path.removePrefix("$it/") }
            ?: path.ifBlank { name }

    /**
     * The views this file has: a deleted one has nothing else to read, and only the
     * file is left without a diff or when a [preview] draws it: the lines of a PDF say nothing.
     */
    val views: List<FileView>
        get() = when {
            change == FileChangeKind.Deleted -> listOf(FileView.Diff)
            change == null || diffProblem != null || (preview != FilePreview.Content && preview != FilePreview.Table) -> listOf(FileView.Full)
            else -> listOf(FileView.Diff, FileView.Full)
        }

    val view: FileView get() = picked.takeIf { it in views } ?: views.first()

    /** The file itself is on screen, or why it is not. */
    val loaded: Boolean get() = content != null || local != null || reader != null || tooLarge != null

    /** A deleted file has nothing to share. */
    val canExport: Boolean get() = change != FileChangeKind.Deleted

    /** The view on screen is being read. */
    val loading: Boolean get() = if (view == FileView.Diff) diffLoading else contentLoading
}

sealed interface FileViewerEvent {
    data object Reload : FileViewerEvent
    data object ToggleWrap : FileViewerEvent
    data class ShowTable(val table: Boolean) : FileViewerEvent

    /** The system's viewer could not show the document. */
    data object PreviewFailed : FileViewerEvent
    data class ViewSelected(val view: FileView) : FileViewerEvent
    data object Back : FileViewerEvent

    /** The player of the file got to [status]. */
    data class PlayerChanged(val status: PlayerStatus) : FileViewerEvent

    /** Shares the file, or saves it where the user picks. */
    data class Export(val action: MediaFileAction) : FileViewerEvent
    data object CancelExport : FileViewerEvent
}

sealed interface FileViewerEffect {
    data object NavigateBack : FileViewerEffect

    /** A reload failed while the earlier copy stays on screen. */
    data class ShowMessage(val message: UiText) : FileViewerEffect
    data class HandFile(val file: MediaFile, val action: MediaFileAction) : FileViewerEffect
}
