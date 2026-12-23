package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.beppe2880.opencodemobile.core.domain.ImageQuality
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextField
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.platform.OcBackHandler
import io.github.beppe2880.opencodemobile.core.ui.text.formatFileSize
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_caption
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_caption_placeholder
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_image_details
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_move_earlier
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_move_later
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_position
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_prep_add
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality_compressed
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality_optimized
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality_original
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality_too_large
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_remove
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_title
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Images full screen, opened at [opened]: swipe between them, pinch to zoom. Below each one, its
 * size, the quality it is sent in (picked images only, see [ComposerImage]), its caption and a row
 * of actions. Images just picked (see [ChatState.pickedImages]) are added with [onAdd]; closing
 * discards them. Images of the composer stay there as changed.
 */
@Composable
internal fun AttachmentPreviewDialog(
    /** The list the images are in, with any other files: the images just picked or the composer's uploads. */
    attachments: List<PromptAttachment>,
    encodings: Map<String, ComposerImage>,
    opened: String?,
    /** The selected model, when it is known not to read images. */
    unsupportedModel: String?,
    onEvent: (ChatEvent) -> Unit,
    onClose: () -> Unit,
    closeLabel: String,
    /** Adds the images to the composer; null for images already there. */
    onAdd: (() -> Unit)? = null,
) {
    val images = attachments.filter { it.isImage }
    if (images.isEmpty()) return
    Dialog(onDismissRequest = onClose, properties = edgeToEdgeDialogProperties()) {
        // Photos are viewed on dark whatever the app theme.
        OcTheme(darkTheme = true) {
            val c = OcTheme.colors
            val pager = rememberPagerState(initialPage = images.indexOfFirst { it.uri == opened }.coerceAtLeast(0)) { images.size }
            val scope = rememberCoroutineScope()
            // Pages zoomed in: a drag pans the image instead of turning the page.
            var zoomed by remember { mutableStateOf(emptySet<Int>()) }
            val page = pager.currentPage.coerceIn(images.indices)
            val image = images[page]
            val focus = LocalFocusManager.current
            val keyboard = LocalSoftwareKeyboardController.current
            var captionFocused by remember { mutableStateOf(false) }
            // Back while writing a caption only puts the keyboard away; the next one closes.
            OcBackHandler(enabled = captionFocused) {
                keyboard?.hide()
                focus.clearFocus(force = true)
            }
            // A keyboard closed by its own back (on some devices) ends the writing as well.
            val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            LaunchedEffect(imeVisible) {
                if (!imeVisible && captionFocused) focus.clearFocus(force = true)
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .background(c.bgDeep)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .exposeTestTags()
                    .testTag("chat_attachment_preview"),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = OcSpacing.lg, end = OcSpacing.md, top = OcSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(image.name, style = MaterialTheme.typography.titleSmall, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (images.size > 1) {
                            Text(
                                stringResource(Res.string.attach_position, page + 1, images.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textMuted,
                                modifier = Modifier.testTag("chat_attachment_preview_position"),
                            )
                        }
                    }
                    ViewerButton(Icons.Outlined.Close, closeLabel, "chat_attachment_preview_close", onClose)
                }
                HorizontalPager(
                    state = pager,
                    userScrollEnabled = pager.currentPage !in zoomed,
                    key = { it },
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("chat_attachment_preview_pager"),
                ) { index ->
                    val shown = images.getOrNull(index) ?: return@HorizontalPager
                    PreviewPage(
                        image = PreviewImage(shown.name, shown.uri),
                        onZoomed = { zoomedIn -> zoomed = if (zoomedIn) zoomed + index else zoomed - index },
                    )
                }
                AttachmentPanel(image, encodings[image.uri], unsupportedModel, images.size, onEvent, onAdd, onCaptionFocus = { captionFocused = it }) {
                    // Swaps with the neighbouring image, past any file between them, and follows it.
                    fun move(to: Int) {
                        val by = attachments.indexOf(images[to]) - attachments.indexOf(image)
                        onEvent(ChatEvent.MoveAttachment(image.uri, by))
                        scope.launch { pager.animateScrollToPage(to) }
                    }
                    PreviewAction(Icons.Outlined.Edit, stringResource(Res.string.image_editor_title), "chat_attachment_edit") {
                        onEvent(ChatEvent.EditAttachment(image.uri))
                    }
                    if (images.size > 1) {
                        val earlier = stringResource(Res.string.attach_move_earlier)
                        val later = stringResource(Res.string.attach_move_later)
                        PreviewAction(Icons.AutoMirrored.Outlined.ArrowBack, earlier, "chat_attachment_move_earlier", enabled = page > 0) { move(page - 1) }
                        PreviewAction(Icons.AutoMirrored.Outlined.ArrowForward, later, "chat_attachment_move_later", enabled = page < images.lastIndex) {
                            move(page + 1)
                        }
                    }
                    PreviewAction(Icons.Outlined.Delete, stringResource(Res.string.attach_remove), "chat_attachment_remove") {
                        onEvent(ChatEvent.RemoveAttachment(image.uri))
                    }
                }
            }
        }
    }
}

/** The details, quality and caption of the image on screen, its [actions], then adding all [count] images. */
@Composable
private fun AttachmentPanel(
    attachment: PromptAttachment,
    picked: ComposerImage?,
    unsupportedModel: String?,
    count: Int,
    onEvent: (ChatEvent) -> Unit,
    onAdd: (() -> Unit)?,
    onCaptionFocus: (Boolean) -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val c = OcTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = OcRadius.xl, topEnd = OcRadius.xl))
            .background(c.bgBase)
            .padding(start = OcSpacing.lg, end = OcSpacing.lg, top = OcSpacing.md, bottom = OcSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        val variant = picked?.image?.variant(picked.quality)
        val details = when {
            variant != null -> stringResource(Res.string.attach_image_details, formatFileSize(variant.size), variant.width, variant.height)
            else -> dataUriSize(attachment.uri)?.let { formatFileSize(it) }
        }
        if (details != null) {
            Text(
                details,
                style = MaterialTheme.typography.labelMedium,
                color = c.textMuted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("chat_attachment_details"),
            )
        }
        if (picked != null) {
            QualitySelector(picked, onSelect = { onEvent(ChatEvent.AttachmentQuality(attachment.uri, it)) })
        }
        OcTextField(
            value = attachment.caption.orEmpty(),
            onValueChange = { onEvent(ChatEvent.CaptionAttachment(attachment.uri, it)) },
            label = stringResource(Res.string.attach_caption),
            placeholder = stringResource(Res.string.attach_caption_placeholder),
            singleLine = false,
            maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().onFocusChanged { onCaptionFocus(it.hasFocus) }.testTag("chat_attachment_caption"),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs), content = actions)
        if (unsupportedModel != null) ImagesUnsupportedNotice(unsupportedModel)
        if (onAdd != null) {
            OcButton(
                pluralStringResource(Res.plurals.attach_prep_add, count, count),
                onAdd,
                Modifier.fillMaxWidth().testTag("chat_attachment_add"),
            )
        }
    }
}

/** Original, Optimized and Compressed side by side with the size each sends; one too large is disabled. */
@Composable
private fun QualitySelector(picked: ComposerImage, onSelect: (ImageQuality) -> Unit) {
    val c = OcTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        Text(stringResource(Res.string.attach_quality), style = MaterialTheme.typography.labelMedium, color = c.textMuted)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            ImageQuality.entries.forEach { quality ->
                val selected = picked.quality == quality
                val available = picked.available(quality)
                val shape = RoundedCornerShape(OcRadius.md)
                val label = when (quality) {
                    ImageQuality.Original -> Res.string.attach_quality_original
                    ImageQuality.Optimized -> Res.string.attach_quality_optimized
                    ImageQuality.Compressed -> Res.string.attach_quality_compressed
                }
                Column(
                    Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(if (selected) c.layer02 else c.bgBase)
                        .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) c.borderFocus else c.borderBase), shape)
                        .selectable(selected = selected, enabled = available, role = Role.RadioButton, onClick = { onSelect(quality) })
                        .padding(horizontal = OcSpacing.xs, vertical = OcSpacing.sm)
                        .testTag("chat_attachment_quality_${quality.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val color = if (available) c.textBase else c.textFaint
                    Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (available) formatFileSize(picked.image.variant(quality).size) else stringResource(Res.string.attach_quality_too_large),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (available) c.textMuted else c.textFaint,
                        maxLines = 1,
                        modifier = Modifier.testTag("chat_attachment_size_${quality.name.lowercase()}"),
                    )
                }
            }
        }
    }
}

/** One action of the preview's row: an icon over its label, sharing the row's width with the others. */
@Composable
private fun RowScope.PreviewAction(icon: ImageVector, label: String, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = OcTheme.colors
    val tint = if (enabled) c.textBase else c.textFaint
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(OcRadius.md))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = OcSpacing.xs)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
