package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSheetHeader
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_copied
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_copy
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_close_preview
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_actions
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_copy
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_deselect_all
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_export_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_loading
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_position
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_select_all
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_selected_count
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_share
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/**
 * The full-screen viewer of the chat: its ⋮ button opens Copy and Share for the image on screen
 * (images of the transcript only). Selecting several images happens in the transcript.
 */
@Composable
internal fun ChatImagePreview(
    preview: ImagePreview,
    onEvent: (ChatEvent) -> Unit,
    onExportImages: suspend (List<PreviewImage>, ImageExportMode) -> Unit,
    /** The chat's image selection, shared with the viewer when it was opened from it. */
    selection: Set<ChatImageRef>? = null,
    exporting: Boolean = false,
    /** The chat's messages (copied, failures), shown over the viewer too. */
    chatSnackbar: SnackbarHostState? = null,
) {
    var menuIndex by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    var exportFailed by remember { mutableStateOf(false) }
    val viewerSnackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copied = stringResource(UiRes.string.oc_copied)

    fun dismissMenu() {
        menuIndex = null
        exportFailed = false
    }

    fun runExport(index: Int, mode: ImageExportMode) {
        val image = preview.images.getOrNull(index) ?: return
        if (busy || image.dataUri == null || image.failed) return
        busy = true
        exportFailed = false
        scope.launch {
            try {
                onExportImages(listOf(image), mode)
                dismissMenu()
                if (mode == ImageExportMode.Copy) launch { viewerSnackbar.showSnackbar(copied) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                exportFailed = true
            } finally {
                busy = false
            }
        }
    }

    ImagePreviewDialog(
        preview = preview,
        onPage = { onEvent(ChatEvent.PreviewPage(it)) },
        onDismiss = { if (!busy) onEvent(ChatEvent.ClosePreview) },
        onActions = { page ->
            exportFailed = false
            menuIndex = page
        },
        chrome = preview.selectable?.takeIf { selection != null }?.let { refs ->
            { page, showPage -> ViewerSelectionChrome(preview, refs, selection.orEmpty(), exporting, page, showPage, onEvent) }
        },
    ) {
        SnackbarHost(viewerSnackbar, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing))
        if (chatSnackbar != null) SnackbarHost(chatSnackbar, Modifier.align(Alignment.Center))
    }
    val menuPage = menuIndex
    if (menuPage != null) {
        val image = preview.images[menuPage]
        val ready = !busy && !image.failed && image.dataUri != null
        OcBottomSheet(onDismiss = { if (!busy) dismissMenu() }, testTag = "chat_image_actions_sheet") {
            Column(Modifier.fillMaxWidth().padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.md)) {
                OcSheetHeader(stringResource(Res.string.chat_image_actions))
                val status = when {
                    exportFailed -> stringResource(Res.string.chat_image_export_failed)
                    image.failed -> stringResource(Res.string.chat_image_failed)
                    image.dataUri == null -> stringResource(Res.string.chat_image_loading)
                    else -> null
                }
                if (status != null) Text(status, style = MaterialTheme.typography.bodySmall, color = OcTheme.colors.textMuted)
                ImageActionButton(Res.string.chat_image_copy, "chat_image_copy", ready) { runExport(menuPage, ImageExportMode.Copy) }
                ImageActionButton(Res.string.chat_running_share, "chat_image_share", ready) { runExport(menuPage, ImageExportMode.Share) }
            }
        }
    }
}

@Composable
private fun ImageActionButton(text: StringResource, tag: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick, Modifier.fillMaxWidth().testTag(tag), enabled = enabled) {
        Text(stringResource(text), modifier = Modifier.fillMaxWidth())
    }
}

/**
 * The viewer opened from the chat's image selection: one X back to the chat (still selecting),
 * the count and position, select all or none; at the bottom every selectable image of the chat
 * to toggle (which also shows it), Copy for one image and Share.
 */
@Composable
private fun BoxScope.ViewerSelectionChrome(
    preview: ImagePreview,
    refs: List<ChatImageRef>,
    selection: Set<ChatImageRef>,
    exporting: Boolean,
    page: Int,
    showPage: (Int) -> Unit,
    onEvent: (ChatEvent) -> Unit,
) {
    val c = OcTheme.colors
    val count = refs.count { it in selection }
    val allSelected = refs.isNotEmpty() && count == refs.size
    OcTopBar(
        title = pluralStringResource(Res.plurals.chat_image_selected_count, count, count),
        subtitle = if (refs.size > 1) "${page + 1} / ${refs.size}" else null,
        modifier = Modifier.align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .testTag("chat_image_viewer_selection_bar"),
        leading = {
            OcIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = stringResource(Res.string.chat_close_preview),
                onClick = { onEvent(ChatEvent.ClosePreview) },
                modifier = Modifier.testTag("chat_image_viewer_close"),
            )
        },
        actions = {
            OcButton(
                text = if (allSelected) {
                    stringResource(Res.string.chat_image_deselect_all)
                } else {
                    "${stringResource(Res.string.chat_image_select_all)} (${refs.size})"
                },
                onClick = { onEvent(ChatEvent.SelectAllImages(!allSelected)) },
                variant = OcButtonVariant.Ghost,
                enabled = !exporting,
                compact = true,
                modifier = Modifier.padding(end = OcSpacing.xs).testTag("chat_image_viewer_select_all"),
            )
        },
    )
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(c.bgBase)) {
        OcDivider()
        Column(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(vertical = OcSpacing.md),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            val strip = rememberLazyListState(initialFirstVisibleItemIndex = (page - 2).coerceAtLeast(0))
            LaunchedEffect(page) { strip.animateScrollToItem((page - 2).coerceAtLeast(0)) }
            LazyRow(
                state = strip,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                contentPadding = PaddingValues(horizontal = OcSpacing.gutter),
                modifier = Modifier.testTag("chat_image_selection_thumbnails"),
            ) {
                itemsIndexed(refs, key = { _, ref -> ref.toString() }) { index, ref ->
                    val image = preview.images[index]
                    SelectionThumbnail(
                        image = image,
                        label = image.name?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.chat_image_position, index + 1, refs.size),
                        checked = ref in selection,
                        current = index == page,
                        enabled = !exporting,
                        onClick = {
                            onEvent(ChatEvent.ToggleImage(ref))
                            showPage(index)
                        },
                        modifier = Modifier.testTag("chat_image_select_page_$index"),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = OcSpacing.gutter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                Text(
                    if (exporting) stringResource(Res.string.chat_image_loading) else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    maxLines = 2,
                    modifier = Modifier.weight(1f).testTag("chat_image_selection_status"),
                )
                if (count == 1) {
                    OcButton(
                        text = stringResource(UiRes.string.oc_copy),
                        onClick = { onEvent(ChatEvent.ExportSelectedImages(ImageExportMode.Copy)) },
                        variant = OcButtonVariant.Secondary,
                        enabled = !exporting,
                        leadingIcon = Icons.Outlined.ContentCopy,
                        compact = true,
                        modifier = Modifier.testTag("chat_image_viewer_copy"),
                    )
                }
                OcButton(
                    text = stringResource(Res.string.chat_running_share),
                    onClick = { onEvent(ChatEvent.ExportSelectedImages(ImageExportMode.Share)) },
                    enabled = !exporting && count > 0,
                    loading = exporting,
                    leadingIcon = Icons.Outlined.Share,
                    compact = true,
                    modifier = Modifier.testTag("chat_image_viewer_share"),
                )
            }
        }
    }
}

/** A thumbnail with the check of the chat's image selection; [current] is underlined. */
@Composable
private fun SelectionThumbnail(
    image: PreviewImage,
    label: String,
    checked: Boolean,
    current: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    val bitmap = image.dataUri?.let { rememberCachedDataImage(it, 144) } as? Decoded.Ready
    val shape = RoundedCornerShape(OcRadius.md)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        Box(
            modifier
                .size(64.dp)
                .clip(shape)
                .background(c.layer02)
                .border(if (checked) 2.dp else 1.dp, if (checked) c.textAccent else c.borderMuted, shape)
                .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap == null) {
                Icon(Icons.Outlined.Image, contentDescription = null, tint = c.iconMuted)
            } else {
                Image(bitmap.bitmap, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            }
            Icon(
                imageVector = if (checked) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                contentDescription = null,
                tint = if (checked) c.textAccent else c.textBase,
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(OcSpacing.xs)
                    .size(20.dp)
                    .background(c.scrim, CircleShape),
            )
        }
        Box(
            Modifier.size(width = 16.dp, height = 3.dp)
                .clip(CircleShape)
                .background(if (current) c.textBase else Color.Transparent),
        )
    }
}
