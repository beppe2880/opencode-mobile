package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_cancel
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_copied
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_actions
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_copy
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_export_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_loading
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_selection_count
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_share
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

internal fun ImagePreview.selectionPages(anchor: Int): List<Int> {
    val messageId = images.getOrNull(anchor)?.messageId ?: return emptyList()
    return images.indices.filter { images[it].messageId == messageId }
}

@Composable
internal fun ChatImagePreview(
    preview: ImagePreview,
    onEvent: (ChatEvent) -> Unit,
    onExportImages: suspend (List<PreviewImage>, ImageExportMode) -> Unit,
) {
    var menuIndex by remember { mutableStateOf<Int?>(null) }
    val initialSelection = preview.index.takeIf { preview.startSelecting && preview.images.getOrNull(it)?.messageId != null }
    var selectionAnchor by remember { mutableStateOf(initialSelection) }
    var selected by remember { mutableStateOf(initialSelection?.let(::setOf).orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var exportFailed by remember { mutableStateOf(false) }
    val viewerSnackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copied = stringResource(UiRes.string.oc_copied)
    val failed = stringResource(Res.string.chat_image_export_failed)

    fun dismissMenu() {
        menuIndex = null
        exportFailed = false
    }

    fun endSelection() {
        selectionAnchor = null
        selected = emptySet()
        exportFailed = false
    }

    fun leaveViewer() {
        if (selectionAnchor != null) {
            endSelection()
        } else {
            onEvent(ChatEvent.ClosePreview)
        }
    }

    fun startSelection(index: Int) {
        if (busy || preview.selectionPages(index).isEmpty()) return
        dismissMenu()
        selectionAnchor = index
        selected = setOf(index)
        onEvent(ChatEvent.LoadPreviewImage(index))
    }

    fun openMenu(index: Int) {
        if (selectionAnchor != null || preview.images.getOrNull(index)?.messageId == null) return
        exportFailed = false
        menuIndex = index
        onEvent(ChatEvent.LoadPreviewImage(index))
    }

    fun runExport(indices: List<Int>, mode: ImageExportMode) {
        if (busy) return
        val images = indices.distinct().sorted().mapNotNull(preview.images::getOrNull)
        if (images.isEmpty() || images.any { it.dataUri == null || it.failed }) return
        busy = true
        exportFailed = false
        scope.launch {
            try {
                onExportImages(images, mode)
                if (mode == ImageExportMode.Copy) {
                    dismissMenu()
                    endSelection()
                    launch { viewerSnackbar.showSnackbar(copied) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                exportFailed = true
            } finally {
                busy = false
            }
        }
    }

    val pages = selectionAnchor?.let(preview::selectionPages).orEmpty()
    val exportable = selected.isNotEmpty() && selected.all { preview.images[it].dataUri != null && !preview.images[it].failed }
    ImagePreviewDialog(
        preview = preview,
        onPage = { onEvent(ChatEvent.PreviewPage(it)) },
        onDismiss = { if (!busy) leaveViewer() },
        onImageLongPress = if (selectionAnchor == null) ::startSelection else null,
    ) { page ->
        if (selectionAnchor == null && preview.images[page].messageId != null) {
            val c = OcTheme.colors
            OcIconButton(
                icon = Icons.Outlined.MoreVert,
                contentDescription = stringResource(Res.string.chat_image_actions),
                onClick = { openMenu(page) },
                tint = c.textBase,
                modifier = Modifier.align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = OcSpacing.md, end = 64.dp)
                    .clip(RoundedCornerShape(OcRadius.lg))
                    .background(c.bgBase)
                    .testTag("chat_image_actions_button"),
            )
        }
        if (selectionAnchor != null) {
            ImageSelectionBar(
                preview = preview,
                pages = pages,
                selected = selected,
                ready = exportable && !busy,
                status = when {
                    exportFailed -> failed
                    selected.any { preview.images[it].failed } -> stringResource(Res.string.chat_image_failed)
                    selected.any { preview.images[it].dataUri == null } -> stringResource(Res.string.chat_image_loading)
                    else -> null
                },
                onToggle = { index ->
                    if (index in selected) {
                        selected = selected - index
                    } else {
                        selected = selected + index
                        onEvent(ChatEvent.LoadPreviewImage(index))
                    }
                    exportFailed = false
                },
                onCancel = ::leaveViewer,
                onCopy = { runExport(selected.toList(), ImageExportMode.Copy) },
                onShare = { runExport(selected.toList(), ImageExportMode.Share) },
                modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing),
                busy = busy,
            )
        }
        SnackbarHost(viewerSnackbar, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing))
    }
    val menuPage = menuIndex
    if (menuPage != null) {
        val image = preview.images[menuPage]
        val ready = !busy && !image.failed && image.dataUri != null
        OcBottomSheet(onDismiss = { if (!busy) dismissMenu() }, testTag = "chat_image_actions_sheet") {
            Column(Modifier.fillMaxWidth().padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.md)) {
                Text(stringResource(Res.string.chat_image_actions), style = MaterialTheme.typography.titleMedium)
                val status = when {
                    exportFailed -> failed
                    image.failed -> stringResource(Res.string.chat_image_failed)
                    image.dataUri == null -> stringResource(Res.string.chat_image_loading)
                    else -> null
                }
                if (status != null) Text(status, style = MaterialTheme.typography.bodySmall, color = OcTheme.colors.textMuted)
                ImageActionButton(Res.string.chat_image_copy, "chat_image_copy", ready) { runExport(listOf(menuPage), ImageExportMode.Copy) }
                ImageActionButton(Res.string.chat_running_share, "chat_image_share", ready) { runExport(listOf(menuPage), ImageExportMode.Share) }
            }
        }
    }
}

@Composable
private fun ImageActionButton(
    text: org.jetbrains.compose.resources.StringResource,
    tag: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    TextButton(onClick, Modifier.fillMaxWidth().testTag(tag), enabled = enabled) {
        Text(stringResource(text), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ImageSelectionBar(
    preview: ImagePreview,
    pages: List<Int>,
    selected: Set<Int>,
    ready: Boolean,
    status: String?,
    onToggle: (Int) -> Unit,
    onCancel: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier,
    busy: Boolean,
) {
    val c = OcTheme.colors
    Column(modifier.fillMaxWidth().background(c.bgBase).padding(OcSpacing.md)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            items(pages, key = { it }) { page ->
                val image = preview.images[page]
                val label = image.name ?: (page + 1).toString()
                val bitmap = image.dataUri?.let { rememberCachedDataImage(it, 144) } as? Decoded.Ready
                Box(
                    Modifier.size(60.dp)
                        .clip(RoundedCornerShape(OcRadius.md))
                        .background(c.layer02)
                        .selectable(page in selected, enabled = !busy, role = Role.Checkbox) { onToggle(page) }
                        .semantics { contentDescription = label }
                        .testTag("chat_image_select_page_$page"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bitmap == null) Icon(Icons.Outlined.Image, contentDescription = null, tint = c.iconMuted)
                    else Image(bitmap.bitmap, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    if (page in selected) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = c.textAccent,
                            modifier = Modifier.align(Alignment.BottomEnd).background(c.bgBase, RoundedCornerShape(OcRadius.sm)),
                        )
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.chat_image_selection_count, selected.size),
                modifier = Modifier.weight(1f).testTag("chat_image_selection_count"),
                color = c.textBase,
            )
            OcIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = stringResource(UiRes.string.oc_cancel),
                onClick = onCancel,
                enabled = !busy,
                modifier = Modifier.testTag("chat_image_selection_cancel"),
            )
            if (selected.size == 1) {
                OcIconButton(
                    icon = Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(Res.string.chat_image_copy),
                    onClick = onCopy,
                    enabled = ready,
                    modifier = Modifier.testTag("chat_image_copy_selected"),
                )
            }
            OcIconButton(
                icon = Icons.Outlined.Share,
                contentDescription = stringResource(Res.string.chat_running_share),
                onClick = onShare,
                enabled = ready,
                modifier = Modifier.testTag("chat_image_share_selected"),
            )
        }
        if (status != null) Text(status, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
    }
}
