package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.components.field.ReEndEyebrow
import com.selios.reend.components.field.ReEndSegmentedProgress
import com.selios.reend.components.field.ReEndTriStrip
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndHatch
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcErrorState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.markdown.highlightCode
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.text.formatFileSize
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.files.resources.Res
import io.github.beppe2880.opencodemobile.feature.files.resources.file_binary_message
import io.github.beppe2880.opencodemobile.feature.files.resources.file_binary_title
import io.github.beppe2880.opencodemobile.feature.files.resources.file_cancel_edit
import io.github.beppe2880.opencodemobile.feature.files.resources.file_copy
import io.github.beppe2880.opencodemobile.feature.files.resources.file_edit
import io.github.beppe2880.opencodemobile.feature.files.resources.file_empty
import io.github.beppe2880.opencodemobile.feature.files.resources.file_error_title
import io.github.beppe2880.opencodemobile.feature.files.resources.file_reload
import io.github.beppe2880.opencodemobile.feature.files.resources.file_save
import io.github.beppe2880.opencodemobile.feature.files.resources.file_truncated
import io.github.beppe2880.opencodemobile.feature.files.resources.file_wrap_lines
import io.github.beppe2880.opencodemobile.feature.files.resources.file_wrap_off
import io.github.beppe2880.opencodemobile.feature.files.resources.file_wrap_on
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap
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
    val content = state.content
    Scaffold(
        modifier = modifier,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            val path = state.displayPath.takeIf { it != state.name }
            // Consola Ice: tira tricolor bajo la barra, como en Chat y Sessions.
            Column {
                OcTopBar(
                    title = state.name,
                    subtitleContent = if (path == null) {
                        null
                    } else {
                        {
                            // Field-row grammar under the title; the path itself stays monospace.
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ReEndEyebrow("PATH")
                                Text(
                                    text = path,
                                    style = OcTheme.mono.codeSmall,
                                    color = c.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                (content as? FileContent.Text)?.text?.takeIf { it.isNotEmpty() }?.let { text ->
                                    ReEndEyebrow("LINES")
                                    Text(
                                        text = (text.count { it == '\n' } + 1).toString(),
                                        style = OcTheme.mono.codeSmall,
                                        color = c.textMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    },
                    leading = {
                        OcIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(UiRes.string.oc_back),
                            onClick = { onEvent(FileViewerEvent.Back) },
                            modifier = Modifier.testTag("file_back_button"),
                        )
                    },
                    titleAccessory = { if (state.loading && content != null) OcSpinner(Modifier.testTag("file_reloading")) },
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
                            OcIconButton(
                                icon = Icons.Outlined.Edit,
                                contentDescription = stringResource(Res.string.file_edit),
                                onClick = { onEvent(FileViewerEvent.Edit) },
                                modifier = Modifier.testTag("file_edit_button"),
                            )
                        }
                        if (state.editing) {
                            OcIconButton(
                                icon = Icons.Outlined.Close,
                                contentDescription = stringResource(Res.string.file_cancel_edit),
                                onClick = { onEvent(FileViewerEvent.CancelEdit) },
                                modifier = Modifier.testTag("file_cancel_edit_button"),
                            )
                            OcIconButton(
                                icon = Icons.Outlined.Check,
                                contentDescription = stringResource(Res.string.file_save),
                                onClick = { onEvent(FileViewerEvent.Save) },
                                enabled = !state.saving,
                                modifier = Modifier.testTag("file_save_button"),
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
                ReEndTriStrip()
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (content) {
                null -> if (state.error != null) {
                    OcErrorState(
                        title = stringResource(Res.string.file_error_title),
                        message = state.error.resolve(),
                        onRetry = { onEvent(FileViewerEvent.Reload) },
                        retryTestTag = "file_retry_button",
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    // Field-bloom loading: a wandering accent block instead of a spinner.
                    ReEndSegmentedProgress(
                        progress = null,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = OcSpacing.gutter)
                            .testTag("file_loading"),
                    )
                }

                is FileContent.Text -> if (state.editing) {
                    Editor(
                        draft = state.draft,
                        onDraft = { onEvent(FileViewerEvent.DraftChanged(it)) },
                        modifier = Modifier.fillMaxSize().padding(bottom = bottom),
                    )
                } else if (content.text.isEmpty()) {
                    OcEmptyState(
                        icon = Icons.Outlined.Description,
                        title = stringResource(Res.string.file_empty),
                        modifier = Modifier.align(Alignment.Center).testTag("file_empty"),
                    )
                } else {
                    CodeView(content, state.name, state.wrap, bottom)
                }

                is FileContent.Image -> ImageView(content, state.name, Modifier.padding(bottom = bottom))

                is FileContent.Binary -> HatchedFrame(
                    modifier = Modifier.align(Alignment.Center).widthIn(max = 360.dp),
                ) {
                    OcEmptyState(
                        icon = Icons.Outlined.InsertDriveFile,
                        title = stringResource(Res.string.file_binary_title),
                        message = stringResource(Res.string.file_binary_message, content.mime, fileSize(content.size)),
                        modifier = Modifier.testTag("file_binary"),
                    )
                }
            }
        }
    }
}

/** Monospace editor for the whole file; the wrap toggle applies to the preview. */
@Composable
private fun Editor(draft: String, onDraft: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val trace = ReEndTheme.colors.trace
    val scroll = rememberScrollState()
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .onFocusChanged { focused = it.hasFocus }
            .drawBehind {
                // Field-bloom focus: a 2 dp trace line under the editor container.
                if (focused) {
                    drawRect(
                        trace,
                        topLeft = Offset(0f, size.height - 2.dp.toPx()),
                        size = Size(size.width, 2.dp.toPx()),
                    )
                }
            },
    ) {
        androidx.compose.foundation.text.BasicTextField(
            value = draft,
            onValueChange = onDraft,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .verticalScroll(scroll)
                .testTag("file_editor"),
            textStyle = OcTheme.mono.codeSmall.copy(color = c.textBase),
        )
    }
}

/** Empty card over a hatched frame band; the paper block carries the message. */
@Composable
private fun HatchedFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = OcTheme.colors
    Box(
        modifier = modifier
            .reEndHatch(c.textBase)
            .border(1.dp, c.borderBase)
            .padding(OcSpacing.lg),
    ) {
        Box(Modifier.background(c.bgBase).padding(vertical = OcSpacing.md)) {
            content()
        }
    }
}

/** Numbered, highlighted lines; without wrapping, the whole file scrolls sideways together. */
@Composable
private fun CodeView(content: FileContent.Text, name: String, wrap: Boolean, bottomPadding: Dp) {
    val c = OcTheme.colors
    val style = OcTheme.mono.code
    val dark = c.isDark
    val syntax = c.syntax
    val lines by produceState<List<AnnotatedString>?>(null, content, dark, syntax) {
        value = withContext(Dispatchers.Default) { splitLines(highlightCode(content.text, name, dark, syntax)) }
    }
    val shown = lines ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { OcSpinner(size = 20.dp) }
        return
    }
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
    // Null while decoding; a decoded null bitmap is a file the platform cannot read.
    val decoded by produceState<Pair<ImageBitmap?, Boolean>?>(null, content) {
        value = withContext(Dispatchers.Default) {
            val image = try {
                content.bytes.decodeToImageBitmap()
            } catch (_: Exception) {
                null
            }
            image to true
        }
    }
    Box(modifier.fillMaxSize().background(OcTheme.colors.bgDeep), contentAlignment = Alignment.Center) {
        val image = decoded?.first
        if (decoded != null && image == null) {
            HatchedFrame(modifier = Modifier.widthIn(max = 360.dp)) {
                OcEmptyState(
                    icon = Icons.Outlined.InsertDriveFile,
                    title = stringResource(Res.string.file_binary_title),
                    message = stringResource(Res.string.file_binary_message, content.mime, fileSize(content.size)),
                    modifier = Modifier.testTag("file_binary"),
                )
            }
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
