package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Difference
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayDisabled
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.domain.FilePreview
import io.github.beppe2880.opencodemobile.core.domain.FileProgress
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcErrorState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegmentedControl
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLine
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLineRow
import io.github.beppe2880.opencodemobile.core.ui.diff.diffLineColumns
import io.github.beppe2880.opencodemobile.core.ui.diff.numberWidth
import io.github.beppe2880.opencodemobile.core.ui.markdown.highlightCode
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFileAction
import io.github.beppe2880.opencodemobile.core.ui.platform.OcBackHandler
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_cancel
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_more
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_save
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_share
import io.github.beppe2880.opencodemobile.core.ui.selection.OcSelectionContainer
import io.github.beppe2880.opencodemobile.core.ui.text.clipUnwrapped
import io.github.beppe2880.opencodemobile.core.ui.text.formatFileSize
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.files.player.PlayerPane
import io.github.beppe2880.opencodemobile.feature.files.player.PlayerPosition
import io.github.beppe2880.opencodemobile.feature.files.player.PlayerStatus
import io.github.beppe2880.opencodemobile.feature.files.preview.ArchivePane
import io.github.beppe2880.opencodemobile.feature.files.preview.FileActionsPane
import io.github.beppe2880.opencodemobile.feature.files.preview.TablePane
import io.github.beppe2880.opencodemobile.feature.files.resources.Res
import io.github.beppe2880.opencodemobile.feature.files.resources.file_binary_title
import io.github.beppe2880.opencodemobile.feature.files.resources.file_copy
import io.github.beppe2880.opencodemobile.feature.files.resources.file_damaged_message
import io.github.beppe2880.opencodemobile.feature.files.resources.file_damaged_title
import io.github.beppe2880.opencodemobile.feature.files.resources.file_diff_error_title
import io.github.beppe2880.opencodemobile.feature.files.resources.file_diff_failed
import io.github.beppe2880.opencodemobile.feature.files.resources.file_diff_no_change
import io.github.beppe2880.opencodemobile.feature.files.resources.file_diff_no_lines
import io.github.beppe2880.opencodemobile.feature.files.resources.file_diff_too_large
import io.github.beppe2880.opencodemobile.feature.files.resources.file_download_progress
import io.github.beppe2880.opencodemobile.feature.files.resources.file_downloading
import io.github.beppe2880.opencodemobile.feature.files.resources.file_empty
import io.github.beppe2880.opencodemobile.feature.files.resources.file_error_title
import io.github.beppe2880.opencodemobile.feature.files.resources.file_no_preview_message
import io.github.beppe2880.opencodemobile.feature.files.resources.file_reload
import io.github.beppe2880.opencodemobile.feature.files.resources.file_too_large_message
import io.github.beppe2880.opencodemobile.feature.files.resources.file_too_large_title
import io.github.beppe2880.opencodemobile.feature.files.resources.file_truncated
import io.github.beppe2880.opencodemobile.feature.files.resources.file_unplayable_message
import io.github.beppe2880.opencodemobile.feature.files.resources.file_unplayable_title
import io.github.beppe2880.opencodemobile.feature.files.resources.file_view_diff
import io.github.beppe2880.opencodemobile.feature.files.resources.file_view_full
import io.github.beppe2880.opencodemobile.feature.files.resources.file_view_table
import io.github.beppe2880.opencodemobile.feature.files.resources.file_view_text
import io.github.beppe2880.opencodemobile.feature.files.resources.file_wrap_lines
import io.github.beppe2880.opencodemobile.feature.files.resources.file_wrap_off
import io.github.beppe2880.opencodemobile.feature.files.resources.file_wrap_on
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** The previews that the system player shows. */
private val PLAYED = setOf(FilePreview.Video, FilePreview.Audio)

@Composable
fun FileViewerScreen(
    state: FileViewerState,
    onEvent: (FileViewerEvent) -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val c = OcTheme.colors
    val content = state.content.takeIf { state.view == FileView.Full }
    // Each view keeps its scroll position while the other one shows.
    val positions = rememberSaveableStateHolder()
    val playerPosition = rememberSaveable(saver = PlayerPosition.Saver) { PlayerPosition() }
    var fullscreenPicked by rememberSaveable { mutableStateOf(false) }
    val playing = state.view == FileView.Full && state.reader != null && state.preview in PLAYED && state.player != PlayerStatus.Unplayable
    val fullscreen = fullscreenPicked && playing
    OcBackHandler(enabled = fullscreen) { fullscreenPicked = false }
    Scaffold(
        modifier = modifier,
        containerColor = c.bgBase,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (!fullscreen) Column {
                OcTopBar(
                    title = state.name,
                    subtitle = listOfNotNull(state.displayPath.takeIf { it != state.name }, state.reader?.let { fileSize(it.size) })
                        .joinToString(" · ").ifEmpty { null },
                    leading = {
                        OcIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(UiRes.string.oc_back),
                            onClick = { onEvent(FileViewerEvent.Back) },
                            modifier = Modifier.testTag("file_back_button"),
                        )
                    },
                    titleAccessory = {
                        state.diff?.takeIf { state.view == FileView.Diff }?.let { ChangeMark(it.change) }
                        if (state.loading && (state.loaded || state.diff != null)) OcSpinner(Modifier.testTag("file_reloading"))
                    },
                    actions = {
                        if (content is FileContent.Text && content.text.isNotEmpty()) {
                            val wrapLabel = stringResource(Res.string.file_wrap_lines)
                            val stateLabel = stringResource(if (state.wrap) Res.string.file_wrap_on else Res.string.file_wrap_off)
                            if (state.table == null || !state.asTable) {
                                OcIconButton(
                                    icon = Icons.AutoMirrored.Outlined.WrapText,
                                    contentDescription = wrapLabel,
                                    onClick = { onEvent(FileViewerEvent.ToggleWrap) },
                                    tint = if (state.wrap) c.textAccent else c.iconBase,
                                    modifier = Modifier
                                        .semantics {
                                            role = Role.Switch
                                            stateDescription = stateLabel
                                        }
                                        .testTag("file_wrap_button"),
                                )
                            }
                            OcIconButton(
                                icon = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(Res.string.file_copy),
                                onClick = { onCopy(content.text) },
                                modifier = Modifier.testTag("file_copy_button"),
                            )
                        }
                        if (state.canExport) {
                            OcIconButton(
                                icon = Icons.Outlined.Share,
                                contentDescription = stringResource(UiRes.string.oc_file_share),
                                onClick = { onEvent(FileViewerEvent.Export(MediaFileAction.Share)) },
                                enabled = state.export == null,
                                modifier = Modifier.testTag("file_share_button"),
                            )
                        }
                        FileMenu(state, onEvent)
                    },
                )
                if (state.views.size > 1) FileViewSwitch(state.views, state.view, onSelect = { onEvent(FileViewerEvent.ViewSelected(it)) })
                if (state.view == FileView.Full && state.table != null) {
                    OcSegmentedControl(
                        segments = listOf(
                            OcSegment(true, stringResource(Res.string.file_view_table), "file_view_table"),
                            OcSegment(false, stringResource(Res.string.file_view_text), "file_view_text"),
                        ),
                        selected = state.asTable,
                        onSelect = { onEvent(FileViewerEvent.ShowTable(it)) },
                        modifier = Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
                    )
                    OcDivider()
                }
                state.export?.let { ExportBar(it, onCancel = { onEvent(FileViewerEvent.CancelExport) }) }
                // Why the file shows instead of its diff.
                if (state.view == FileView.Full && state.loaded) state.diffProblem?.let { DiffNotice(it.message()) }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(Modifier.fillMaxSize().padding(padding)) {
            positions.SaveableStateProvider(state.view) {
                if (state.view == FileView.Diff) {
                    DiffPane(state, bottom, onRetry = { onEvent(FileViewerEvent.Reload) }, Modifier.align(Alignment.Center))
                } else if (state.tooLarge != null) {
                    OcEmptyState(
                        icon = Icons.Outlined.InsertDriveFile,
                        title = stringResource(Res.string.file_too_large_title),
                        message = stringResource(Res.string.file_too_large_message, fileSize(state.tooLarge), fileSize(FileRepository.MAX_PREVIEW_BYTES)),
                        modifier = Modifier.align(Alignment.Center).testTag("file_too_large"),
                    )
                } else if (state.damaged) {
                    NothingToShow(
                        state,
                        onEvent,
                        Icons.Outlined.BrokenImage,
                        stringResource(Res.string.file_damaged_title),
                        stringResource(Res.string.file_damaged_message),
                        Modifier.align(Alignment.Center).testTag("file_damaged"),
                    )
                } else if (state.local != null) {
                    LocalFilePreview(state.preview, state.local, bottom, onFailed = { onEvent(FileViewerEvent.PreviewFailed) })
                } else if (state.archive != null) {
                    ArchivePane(state.archive, bottom, Modifier.align(Alignment.Center))
                } else if (state.reader != null && state.preview == FilePreview.Document) {
                    NoPreview(state, onEvent, Modifier.align(Alignment.Center))
                } else if (state.reader != null && !playing) {
                    NothingToShow(
                        state,
                        onEvent,
                        Icons.Outlined.PlayDisabled,
                        stringResource(Res.string.file_unplayable_title),
                        stringResource(Res.string.file_unplayable_message),
                        Modifier.align(Alignment.Center).testTag("file_unplayable"),
                    )
                } else if (state.reader != null) {
                    PlayerPane(
                        reader = state.reader,
                        name = state.name,
                        audioOnly = state.preview == FilePreview.Audio,
                        status = state.player,
                        position = playerPosition,
                        fullscreen = fullscreen,
                        onFullscreen = { fullscreenPicked = it },
                        onStatus = { onEvent(FileViewerEvent.PlayerChanged(it)) },
                        bottomPadding = bottom,
                    )
                } else when (content) {
                    null -> if (state.error != null) {
                        OcErrorState(
                            title = stringResource(Res.string.file_error_title),
                            message = state.error.resolve(),
                            onRetry = { onEvent(FileViewerEvent.Reload) },
                            retryTestTag = "file_retry_button",
                            modifier = Modifier.align(Alignment.Center),
                        )
                    } else {
                        FileLoading(state.progress, Modifier.align(Alignment.Center))
                    }

                    is FileContent.Text -> if (content.text.isEmpty()) {
                        OcEmptyState(
                            icon = Icons.Outlined.Description,
                            title = stringResource(Res.string.file_empty),
                            modifier = Modifier.align(Alignment.Center).testTag("file_empty"),
                        )
                    } else if (state.table != null && state.asTable) {
                        val shown = remember(content) { content.text.encodeToByteArray().size.toLong() }
                        val cut = if (content.truncated) stringResource(Res.string.file_truncated, fileSize(shown), fileSize(content.size)) else null
                        TablePane(state.table, bottom, cut)
                    } else {
                        CodeView(content, state.name, state.wrap, bottom)
                    }

                    is FileContent.Image -> ImageView(content, state.name, Modifier.padding(bottom = bottom)) { NoPreview(state, onEvent, Modifier) }

                    is FileContent.Binary -> NoPreview(state, onEvent, Modifier.align(Alignment.Center))
                }
            }
        }
    }
}

/** Why the file has nothing to show here, with what can be done with it instead. */
@Composable
private fun NothingToShow(state: FileViewerState, onEvent: (FileViewerEvent) -> Unit, icon: ImageVector, title: String, message: String, modifier: Modifier) {
    val binary = state.content as? FileContent.Binary
    val size = state.reader?.size ?: state.content?.size
    // "DOCX" says more than its media type, which is left for names without an extension.
    val type = state.name.substringAfterLast('.', "").takeIf { it.length in 1..5 }?.uppercase()
        ?: FilePreview.typeOf(state.name, binary?.mime ?: state.local?.mime ?: state.reader?.mime.orEmpty())
    FileActionsPane(
        icon = icon,
        title = title,
        message = message,
        details = listOfNotNull(type.takeIf { it.isNotEmpty() }, size?.let { fileSize(it) }).joinToString(" · "),
        actionsEnabled = state.export == null,
        onAction = { onEvent(FileViewerEvent.Export(it)) },
        modifier = modifier,
    )
}

@Composable
private fun NoPreview(state: FileViewerState, onEvent: (FileViewerEvent) -> Unit, modifier: Modifier) = NothingToShow(
    state,
    onEvent,
    Icons.Outlined.InsertDriveFile,
    stringResource(Res.string.file_binary_title),
    stringResource(Res.string.file_no_preview_message),
    modifier.testTag("file_binary"),
)

/** What is done less often with the file: saving a copy and reading it again. */
@Composable
private fun FileMenu(state: FileViewerState, onEvent: (FileViewerEvent) -> Unit) {
    val c = OcTheme.colors
    var open by remember { mutableStateOf(false) }
    val item = @Composable { icon: ImageVector, label: String, tag: String, enabled: Boolean, event: FileViewerEvent ->
        DropdownMenuItem(
            text = { Text(label, style = MaterialTheme.typography.bodyMedium) },
            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
            onClick = {
                open = false
                onEvent(event)
            },
            enabled = enabled,
            modifier = Modifier.testTag(tag),
        )
    }
    Box {
        OcIconButton(
            icon = Icons.Outlined.MoreVert,
            contentDescription = stringResource(UiRes.string.oc_file_more),
            onClick = { open = true },
            modifier = Modifier.testTag("file_more_button"),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = c.bgBase, modifier = Modifier.exposeTestTags()) {
            if (state.canExport) {
                item(
                    Icons.Outlined.Download,
                    stringResource(UiRes.string.oc_file_save),
                    "file_save_button",
                    state.export == null,
                    FileViewerEvent.Export(MediaFileAction.Save),
                )
            }
            item(Icons.Outlined.Refresh, stringResource(Res.string.file_reload), "file_reload_button", !state.loading, FileViewerEvent.Reload)
        }
    }
}

/** The download of a file being shared or saved, which can be stopped. */
@Composable
private fun ExportBar(export: FileExportProgress, onCancel: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = OcSpacing.lg, end = OcSpacing.sm).testTag("file_export_progress"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        OcSpinner(size = 16.dp)
        Text(
            downloadLabel(export.progress),
            style = MaterialTheme.typography.bodySmall,
            color = OcTheme.colors.textBase,
            modifier = Modifier.weight(1f),
        )
        OcButton(stringResource(UiRes.string.oc_cancel), onCancel, Modifier.testTag("file_export_cancel"), OcButtonVariant.Ghost, compact = true)
    }
    OcDivider()
}

/** A spinner, with the bytes received once a download takes long enough to report them. */
@Composable
private fun FileLoading(progress: FileProgress?, modifier: Modifier = Modifier) {
    Column(
        modifier.testTag("file_loading"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        OcSpinner(size = 20.dp)
        if (progress != null) Text(downloadLabel(progress), style = MaterialTheme.typography.bodySmall, color = OcTheme.colors.textMuted)
    }
}

@Composable
private fun downloadLabel(progress: FileProgress?): String {
    val total = progress?.total ?: return stringResource(Res.string.file_downloading)
    return stringResource(Res.string.file_download_progress, fileSize(progress.received), fileSize(total))
}

/** Switches between the [views] of the file. */
@Composable
private fun FileViewSwitch(views: List<FileView>, selected: FileView, onSelect: (FileView) -> Unit) {
    OcSegmentedControl(
        segments = views.map { view ->
            when (view) {
                FileView.Diff -> OcSegment(view, stringResource(Res.string.file_view_diff), "file_view_diff")
                FileView.Full -> OcSegment(view, stringResource(Res.string.file_view_full), "file_view_full")
            }
        },
        selected = selected,
        onSelect = onSelect,
        modifier = Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
    )
    OcDivider()
}

@Composable
private fun DiffNotice(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = OcTheme.colors.textBase,
        modifier = Modifier
            .fillMaxWidth()
            .background(OcTheme.colors.warning.bg)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("file_diff_notice"),
    )
}

@Composable
private fun DiffProblem.message(): String = when (this) {
    DiffProblem.NoLines -> stringResource(Res.string.file_diff_no_lines)
    DiffProblem.TooLarge -> stringResource(Res.string.file_diff_too_large)
    DiffProblem.NoChange -> stringResource(Res.string.file_diff_no_change)
    is DiffProblem.Failed -> stringResource(Res.string.file_diff_failed, message.resolve())
}

/** The diff, or why a deleted file has none: there is no file to show in its place. */
@Composable
private fun DiffPane(state: FileViewerState, bottomPadding: Dp, onRetry: () -> Unit, centered: Modifier) {
    val problem = state.diffProblem
    when {
        state.diff != null -> DiffLines(state.diff.lines, bottomPadding)
        state.diffLoading || problem == null -> OcSpinner(centered.testTag("file_diff_loading"), size = 20.dp)
        problem is DiffProblem.Failed -> OcErrorState(
            title = stringResource(Res.string.file_diff_error_title),
            message = problem.message.resolve(),
            onRetry = onRetry,
            retryTestTag = "file_diff_retry_button",
            modifier = centered,
        )
        else -> OcEmptyState(
            icon = Icons.Outlined.Difference,
            title = problem.message(),
            modifier = centered.testTag("file_diff_empty"),
        )
    }
}

/** The rows of the changes sheet in a lazy list, so a long diff opens at once; all lines scroll sideways together. */
@Composable
private fun DiffLines(lines: List<DiffLine>, bottomPadding: Dp) {
    val c = OcTheme.colors
    val style = OcTheme.code.codeSmall
    val numberWidth = remember(lines) { lines.numberWidth() }
    val columns = remember(lines) { lines.maxOfOrNull { diffLineColumns(it, numberWidth) } ?: 0 }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val charWidth = remember(style, density) { with(density) { measurer.measure("0", style).size.width.toDp() } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxOf(maxWidth, charWidth * (columns + 1) + OcSpacing.sm * 2)
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            OcSelectionContainer {
                LazyColumn(
                    modifier = Modifier.width(width).fillMaxHeight().testTag("file_diff_lines"),
                    contentPadding = PaddingValues(bottom = OcSpacing.lg + bottomPadding),
                ) {
                    items(lines.size, key = { it }) { index -> DiffLineRow(lines[index], numberWidth, c) }
                }
            }
        }
    }
}

/** Numbered, highlighted lines; without wrapping, the whole file scrolls sideways together. */
@Composable
private fun CodeView(content: FileContent.Text, name: String, wrap: Boolean, bottomPadding: Dp) {
    val c = OcTheme.colors
    val style = OcTheme.code.code
    val dark = c.isDark
    val syntax = c.syntax
    val lines by produceState<List<AnnotatedString>?>(null, content, dark, syntax) {
        value = withContext(Dispatchers.Default) { splitLines(highlightCode(content.text, name, dark, syntax)) }
    }
    val all = lines ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { OcSpinner(size = 20.dp) }
        return
    }
    // Unwrapped, the list is as wide as its longest line: cut lines Compose could not measure.
    val clipped = remember(all) { all.map { it.clipUnwrapped() } }
    val shown = if (wrap) all else clipped
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val charWidth = remember(style, density) { with(density) { measurer.measure("0", style).size.width.toDp() } }
    val digits = shown.size.toString().length
    val gutter = charWidth * digits + OcSpacing.md
    val longest = remember(shown) { shown.maxOf { it.length } }
    val readBytes = remember(content) { content.text.encodeToByteArray().size.toLong() }
    val padding = PaddingValues(start = OcSpacing.sm, end = OcSpacing.md, top = OcSpacing.sm, bottom = OcSpacing.lg + bottomPadding)
    val list = @Composable { listModifier: Modifier ->
        OcSelectionContainer {
            LazyColumn(modifier = listModifier.testTag("file_lines"), contentPadding = padding) {
                items(shown.size, key = { it }) { index ->
                    Row {
                        Text(
                            text = (index + 1).toString().padStart(digits),
                            style = style,
                            color = c.textFaint,
                            softWrap = false,
                            modifier = Modifier.width(gutter),
                        )
                        Text(
                            text = shown[index],
                            style = style,
                            color = c.textBase,
                            softWrap = wrap,
                            modifier = if (wrap) Modifier.weight(1f) else Modifier,
                        )
                    }
                }
                if (content.truncated) {
                    item(key = "truncated") {
                        Text(
                            text = stringResource(Res.string.file_truncated, fileSize(readBytes), fileSize(content.size)),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted,
                            modifier = Modifier.padding(start = gutter, top = OcSpacing.md).testTag("file_truncated"),
                        )
                    }
                }
            }
        }
    }
    if (wrap) {
        list(Modifier.fillMaxSize())
    } else {
        val width = OcSpacing.sm + gutter + charWidth * (longest + 1) + OcSpacing.md
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            list(Modifier.width(width).fillMaxHeight())
        }
    }
}

@Composable
private fun ImageView(content: FileContent.Image, name: String, modifier: Modifier = Modifier, noPreview: @Composable () -> Unit) {
    val decoded by produceState<DecodedPreview?>(null, content) {
        value = withContext(Dispatchers.Default) {
            val image = try {
                decodeImagePreview(content.bytes)
            } catch (_: Exception) {
                null
            }
            DecodedPreview(image)
        }
    }
    Box(modifier.fillMaxSize().background(OcTheme.colors.bgDeep), contentAlignment = Alignment.Center) {
        val image = decoded?.bitmap
        if (decoded != null && image == null) {
            noPreview()
        } else if (image != null) {
            Image(
                bitmap = image,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().padding(OcSpacing.lg).testTag("file_image"),
            )
        } else {
            OcSpinner(size = 20.dp)
        }
    }
}

private data class DecodedPreview(val bitmap: ImageBitmap?)

@Composable
private fun fileSize(bytes: Long): String = formatFileSize(bytes)

/** One entry per line, without the line breaks; a final newline adds no empty line. */
internal fun splitLines(text: AnnotatedString): List<AnnotatedString> {
    val raw = text.text
    val lines = ArrayList<AnnotatedString>()
    var start = 0
    while (start <= raw.length) {
        val newline = raw.indexOf('\n', start)
        val end = if (newline < 0) raw.length else newline
        if (newline < 0 && start == raw.length && lines.isNotEmpty()) break
        val cut = if (end > start && raw[end - 1] == '\r') end - 1 else end
        lines += text.subSequence(start, cut)
        if (newline < 0) break
        start = newline + 1
    }
    return lines
}
