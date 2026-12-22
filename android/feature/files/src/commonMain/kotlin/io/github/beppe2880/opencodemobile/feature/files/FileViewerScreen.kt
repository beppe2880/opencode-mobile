package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Difference
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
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
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcErrorState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegmentedControl
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLine
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLineRow
import io.github.beppe2880.opencodemobile.core.ui.diff.diffLineColumns
import io.github.beppe2880.opencodemobile.core.ui.diff.numberWidth
import io.github.beppe2880.opencodemobile.core.ui.markdown.highlightCode
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.text.clipUnwrapped
import io.github.beppe2880.opencodemobile.core.ui.text.formatFileSize
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.files.resources.Res
import io.github.beppe2880.opencodemobile.feature.files.resources.file_binary_message
import io.github.beppe2880.opencodemobile.feature.files.resources.file_binary_title
import io.github.beppe2880.opencodemobile.feature.files.resources.file_copy
import io.github.beppe2880.opencodemobile.feature.files.resources.file_diff_error_title
import io.github.beppe2880.opencodemobile.feature.files.resources.file_diff_failed
import io.github.beppe2880.opencodemobile.feature.files.resources.file_diff_no_change
import io.github.beppe2880.opencodemobile.feature.files.resources.file_diff_no_lines
import io.github.beppe2880.opencodemobile.feature.files.resources.file_diff_too_large
import io.github.beppe2880.opencodemobile.feature.files.resources.file_empty
import io.github.beppe2880.opencodemobile.feature.files.resources.file_error_title
import io.github.beppe2880.opencodemobile.feature.files.resources.file_reload
import io.github.beppe2880.opencodemobile.feature.files.resources.file_truncated
import io.github.beppe2880.opencodemobile.feature.files.resources.file_view_diff
import io.github.beppe2880.opencodemobile.feature.files.resources.file_view_full
import io.github.beppe2880.opencodemobile.feature.files.resources.file_wrap_lines
import io.github.beppe2880.opencodemobile.feature.files.resources.file_wrap_off
import io.github.beppe2880.opencodemobile.feature.files.resources.file_wrap_on
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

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
    Scaffold(
        modifier = modifier,
        containerColor = c.bgBase,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Column {
                OcTopBar(
                    title = state.name,
                    subtitle = state.displayPath.takeIf { it != state.name },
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
                        if (state.loading && (content != null || state.diff != null)) OcSpinner(Modifier.testTag("file_reloading"))
                    },
                    actions = {
                        if (content is FileContent.Text && content.text.isNotEmpty()) {
                            val wrapLabel = stringResource(Res.string.file_wrap_lines)
                            val stateLabel = stringResource(if (state.wrap) Res.string.file_wrap_on else Res.string.file_wrap_off)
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
                            OcIconButton(
                                icon = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(Res.string.file_copy),
                                onClick = { onCopy(content.text) },
                                modifier = Modifier.testTag("file_copy_button"),
                            )
                        }
                        OcIconButton(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = stringResource(Res.string.file_reload),
                            onClick = { onEvent(FileViewerEvent.Reload) },
                            enabled = !state.loading,
                            modifier = Modifier.testTag("file_reload_button"),
                        )
                    },
                )
                if (state.views.size > 1) FileViewSwitch(state.views, state.view, onSelect = { onEvent(FileViewerEvent.ViewSelected(it)) })
                // Why the file shows instead of its diff.
                if (content != null) state.diffProblem?.let { DiffNotice(it.message()) }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(Modifier.fillMaxSize().padding(padding)) {
            positions.SaveableStateProvider(state.view) {
                if (state.view == FileView.Diff) {
                    DiffPane(state, bottom, onRetry = { onEvent(FileViewerEvent.Reload) }, Modifier.align(Alignment.Center))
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
                        OcSpinner(Modifier.align(Alignment.Center).testTag("file_loading"), size = 20.dp)
                    }

                    is FileContent.Text -> if (content.text.isEmpty()) {
                        OcEmptyState(
                            icon = Icons.Outlined.Description,
                            title = stringResource(Res.string.file_empty),
                            modifier = Modifier.align(Alignment.Center).testTag("file_empty"),
                        )
                    } else {
                        CodeView(content, state.name, state.wrap, bottom)
                    }

                    is FileContent.Image -> ImageView(content, state.name, Modifier.padding(bottom = bottom))

                    is FileContent.Binary -> OcEmptyState(
                        icon = Icons.Outlined.InsertDriveFile,
                        title = stringResource(Res.string.file_binary_title),
                        message = stringResource(Res.string.file_binary_message, content.mime, fileSize(content.size)),
                        modifier = Modifier.align(Alignment.Center).testTag("file_binary"),
                    )
                }
            }
        }
    }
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
            SelectionContainer {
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
        SelectionContainer {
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
private fun ImageView(content: FileContent.Image, name: String, modifier: Modifier = Modifier) {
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
            OcEmptyState(
                icon = Icons.Outlined.InsertDriveFile,
                title = stringResource(Res.string.file_binary_title),
                message = stringResource(Res.string.file_binary_message, content.mime, fileSize(content.size)),
                modifier = Modifier.testTag("file_binary"),
            )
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
