package io.github.beppe2880.opencodemobile.feature.files

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.ChangedFileView
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.FilePreview
import io.github.beppe2880.opencodemobile.core.domain.FileProgress
import io.github.beppe2880.opencodemobile.core.domain.FileReader
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.diff.UnifiedDiff
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFile
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFileAction
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import io.github.beppe2880.opencodemobile.feature.files.player.PlayerStatus
import io.github.beppe2880.opencodemobile.feature.files.preview.DamagedZipException
import io.github.beppe2880.opencodemobile.feature.files.preview.parseCsv
import io.github.beppe2880.opencodemobile.feature.files.preview.readZipListing
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Read-only view of one file of the server: its content or preview ([FilePreview]), and the diff of a changed one. */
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
        cached = target.content,
        title = target.name,
        change = target.change,
        picked = when (settings.settings.value.changedFileView) {
            ChangedFileView.Diff -> FileView.Diff
            ChangedFileView.FullFile -> FileView.Full
        },
        wrap = settings.settings.value.wrapFileLines,
    ).let { it.copy(preview = FilePreview.of(it.name, target.content?.takeIf(CachedMedia::isCached)?.let(CachedMedia::mime).orEmpty())) },
) {

    private var contentJob: Job? = null
    private var diffJob: Job? = null
    private var exportJob: Job? = null

    init {
        loadShown()
    }

    override fun onEvent(event: FileViewerEvent) {
        when (event) {
            FileViewerEvent.Reload -> reload()
            is FileViewerEvent.ShowTable -> updateState { it.copy(asTable = event.table) }
            FileViewerEvent.PreviewFailed -> updateState { it.copy(damaged = true) }
            FileViewerEvent.ToggleWrap -> updateState { it.copy(wrap = !it.wrap) }
            is FileViewerEvent.ViewSelected -> {
                updateState { it.copy(picked = event.view) }
                loadShown()
            }
            FileViewerEvent.Back -> sendEffect(FileViewerEffect.NavigateBack)
            is FileViewerEvent.PlayerChanged -> playerChanged(event.status)
            is FileViewerEvent.Export -> export(event.action)
            FileViewerEvent.CancelExport -> {
                exportJob?.cancel()
                updateState { it.copy(export = null) }
            }
        }
    }

    /** Reads the view on screen unless it is there already or on its way. */
    private fun loadShown() {
        val state = currentState
        when (state.view) {
            FileView.Diff -> if (state.diff == null && !state.diffLoading) loadDiff()
            FileView.Full -> if (!state.loaded && !state.contentLoading) loadContent()
        }
    }

    private fun reload() {
        val state = currentState
        when (state.view) {
            FileView.Diff -> {
                // The file may have changed too: it is read again when it is shown.
                contentJob?.cancel()
                updateState {
                    it.copy(
                        content = null,
                        local = null,
                        reader = null,
                        table = null,
                        archive = null,
                        damaged = false,
                        tooLarge = null,
                        contentLoading = false,
                        error = null,
                    )
                }
                loadDiff()
            }
            FileView.Full -> {
                diffJob?.cancel()
                updateState { it.copy(diff = null, diffLoading = false) }
                loadContent(refresh = true)
                // Without a diff there was no switch: it comes back if there is one now.
                if (state.diffProblem != null) loadDiff()
            }
        }
    }

    /** [refresh] reads the server again, not the copy on this device. */
    private fun loadContent(refresh: Boolean = false) {
        contentJob?.cancel()
        // A reload keeps the file on screen until the new copy arrives.
        updateState { it.copy(contentLoading = true, progress = null, error = null) }
        contentJob = viewModelScope.launch {
            if (loadPreview(refresh)) return@launch
            val state = currentState
            files.read(state.directory, state.path).fold(
                onSuccess = { content ->
                    // The server may know the type of a file whose name does not tell it.
                    val preview = if (content is FileContent.Binary) FilePreview.of(state.name, content.mime) else state.preview
                    updateState { it.copy(preview = preview) }
                    if (!loadPreview(refresh)) updateState { it.copy(contentLoading = false, content = content, error = null) }
                },
                onFailure = ::contentFailed,
            )
        }
    }

    /** False for a preview shown from what [FileRepository.read] returns. */
    private suspend fun loadPreview(refresh: Boolean): Boolean {
        val preview = currentState.preview
        when {
            preview.wholeFile -> loadLocal(refresh)
            preview.streamed -> loadReader(refresh)
            else -> return false
        }
        return true
    }

    private suspend fun loadReader(refresh: Boolean) {
        val state = currentState
        files.open(state.directory, state.path, state.cached.takeUnless { refresh && state.path.isNotBlank() }).fold(
            onSuccess = { reader -> readerOpened(reader) },
            onFailure = ::contentFailed,
        )
    }

    private suspend fun readerOpened(reader: FileReader) {
        try {
            when (currentState.preview) {
                FilePreview.Table -> {
                    val text = readText(reader)
                    val tabs = FilePreview.typeOf(currentState.name, reader.mime) == "text/tab-separated-values"
                    val table = withContext(compute) { parseCsv(text.text, tabs, text.truncated) }
                    updateState { it.copy(contentLoading = false, content = text, table = table, error = null) }
                }
                FilePreview.Archive -> {
                    val listing = try {
                        readZipListing(reader)
                    } catch (_: DamagedZipException) {
                        null
                    }
                    updateState { it.copy(contentLoading = false, reader = reader, archive = listing, damaged = listing == null, error = null) }
                }
                else -> updateState { it.copy(contentLoading = false, reader = reader, player = PlayerStatus.Loading, error = null) }
            }
        } catch (e: OpenCodeError) {
            contentFailed(e)
        }
    }

    private suspend fun readText(reader: FileReader): FileContent.Text {
        val read = reader.read(0, MAX_TABLE_BYTES)
        val truncated = read.size < reader.size
        // A cut read can end inside a multi-byte character.
        val text = read.decodeToString().let { if (truncated) it.removeSuffix("\uFFFD") else it }
        return FileContent.Text(text, reader.size, truncated)
    }

    private fun playerChanged(status: PlayerStatus) {
        if (status == PlayerStatus.ReadFailed) {
            // Reading again asks the server what is wrong, and goes on from the same point.
            updateState { it.copy(reader = null, error = OpenCodeError.Unreachable("The file could not be read").toUiText()) }
        } else {
            updateState { it.copy(player = status) }
        }
    }

    private suspend fun loadLocal(refresh: Boolean) {
        localCopy(refresh, FileRepository.MAX_PREVIEW_BYTES) { progress -> updateState { it.copy(progress = progress) } }.fold(
            onSuccess = { file ->
                updateState { it.copy(contentLoading = false, progress = null, local = file, damaged = false, tooLarge = null, error = null) }
            },
            onFailure = { error ->
                val size = (error as? OpenCodeError.TooLarge)?.size
                if (size == null) contentFailed(error) else updateState { it.copy(contentLoading = false, local = null, tooLarge = size) }
            },
        )
    }

    private fun contentFailed(error: Throwable) {
        updateState { it.copy(contentLoading = false, progress = null, error = error.toUiText().takeIf { _ -> !it.loaded }) }
        if (currentState.loaded) sendEffect(FileViewerEffect.ShowMessage(error.toUiText()))
    }

    private suspend fun localCopy(refresh: Boolean, maxBytes: Long, onProgress: (FileProgress) -> Unit): Result<LocalFile> {
        val state = currentState
        var shown = 0L
        return files.localCopy(state.directory, state.path, state.cached.takeUnless { refresh && state.path.isNotBlank() }, maxBytes) { progress ->
            if (progress.received - shown >= PROGRESS_STEP) {
                shown = progress.received
                onProgress(progress)
            }
        }.map { uri ->
            val mime = if (CachedMedia.isCached(uri)) CachedMedia.mime(uri) else uri.substringAfter(':').substringBefore(',').substringBefore(';')
            LocalFile(state.name, FilePreview.typeOf(state.name, mime), uri)
        }
    }

    private fun export(action: MediaFileAction) {
        if (exportJob?.isActive == true) return
        currentState.local?.let {
            hand(it, action)
            return
        }
        updateState { it.copy(export = FileExportProgress(action)) }
        exportJob = viewModelScope.launch {
            val result = localCopy(refresh = false, FileRepository.MAX_SHARE_BYTES) { progress ->
                updateState { it.copy(export = it.export?.copy(progress = progress)) }
            }
            updateState { it.copy(export = null) }
            result.fold(onSuccess = { hand(it, action) }, onFailure = { sendEffect(FileViewerEffect.ShowMessage(it.toUiText())) })
        }
    }

    private fun hand(file: LocalFile, action: MediaFileAction) = sendEffect(FileViewerEffect.HandFile(MediaFile(file.name, file.mime, file.uri), action))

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

    private companion object {
        /** Bytes between two updates of a download on screen. */
        const val PROGRESS_STEP = 256 * 1024L

        /** A larger CSV file shows its first rows, like the text of any other file. */
        const val MAX_TABLE_BYTES = 512 * 1024
    }
}

/**
 * The file to show: [path] is absolute or relative to [directory]. With a [change], relative, its diff can
 * be shown too. [content] is a [CachedMedia] URI of the file when it was read already, for example by the
 * chat; [path] may then be blank, and [name] says how to call the file.
 */
data class FileTarget(
    val directory: String,
    val path: String,
    val change: FileChangeKind? = null,
    val content: String? = null,
    val name: String? = null,
)
