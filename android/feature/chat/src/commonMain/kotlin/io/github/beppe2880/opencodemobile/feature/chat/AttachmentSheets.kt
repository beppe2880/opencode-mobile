package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextField
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.text.formatFileSize
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_camera
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_cancel
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_caption
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_caption_add
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_caption_edit
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_caption_placeholder
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_caption_save
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_image_details
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_model_change
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_model_no_images
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_move_earlier
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_move_later
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_position
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_prep_add
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_prep_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality_compressed
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality_compressed_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality_optimized
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality_optimized_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality_original
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality_original_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_quality_too_large
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_recent
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_recent_image
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_remove
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach_file
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach_paste
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach_photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The attachment menu: camera, photos, files and paste, then the images already sent in this chat.
 * Each action closes the menu first; a missing action ([onCamera], [onPaste]) is not offered.
 */
@Composable
internal fun AttachMenuSheet(
    menu: AttachMenu,
    onDismiss: () -> Unit,
    onCamera: (() -> Unit)?,
    onPhotos: () -> Unit,
    onFiles: () -> Unit,
    onPaste: (() -> Unit)?,
    onRecent: (RecentImage) -> Unit,
) {
    val c = OcTheme.colors
    OcBottomSheet(onDismiss = onDismiss, testTag = "chat_attach_sheet") {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = OcSpacing.lg, end = OcSpacing.lg, bottom = OcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            Text(stringResource(Res.string.chat_attach), style = MaterialTheme.typography.titleMedium, color = c.textBase)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                fun then(action: () -> Unit): () -> Unit = {
                    onDismiss()
                    action()
                }
                if (onCamera != null) {
                    AttachTile(Icons.Outlined.PhotoCamera, stringResource(Res.string.attach_camera), "chat_attach_camera", then(onCamera), Modifier.weight(1f))
                }
                AttachTile(Icons.Outlined.Image, stringResource(Res.string.chat_attach_photo), "chat_attach_photo", then(onPhotos), Modifier.weight(1f))
                AttachTile(Icons.Outlined.AttachFile, stringResource(Res.string.chat_attach_file), "chat_attach_file", then(onFiles), Modifier.weight(1f))
                if (onPaste != null) {
                    val paste = stringResource(Res.string.chat_attach_paste)
                    AttachTile(Icons.Outlined.ContentPaste, paste, "chat_attach_paste", then(onPaste), Modifier.weight(1f))
                }
            }
            if (menu.recents.isNotEmpty()) {
                Text(stringResource(Res.string.attach_recent), style = MaterialTheme.typography.labelMedium, color = c.textMuted)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("chat_attach_recents"),
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    menu.recents.forEachIndexed { index, recent ->
                        RecentThumbnail(recent, onClick = { onRecent(recent) }, Modifier.testTag("chat_attach_recent_$index"))
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachTile(icon: ImageVector, label: String, tag: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(OcRadius.lg))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = OcSpacing.sm)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(OcRadius.lg)).background(c.layer02),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(24.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = c.textBase,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val RECENT_SIDE = 72.dp

@Composable
private fun RecentThumbnail(recent: RecentImage, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    val bitmap = (rememberCachedDataImage(recent.uri, THUMBNAIL_DECODE_SIDE) as? Decoded.Ready)?.bitmap
    val label = stringResource(Res.string.attach_recent_image, recent.name)
    Box(
        modifier = modifier
            .size(RECENT_SIDE)
            .clip(shape)
            .background(c.layer02)
            .border(BorderStroke(1.dp, c.borderBase), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Outlined.Image, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * Picked images before they join the composer: each one large with its real size, its order and
 * caption, and the quality that decides which bytes are uploaded. Only the chosen encoding is
 * attached, so later changes in the composer never fall back to the picked original.
 */
@Composable
internal fun ImagePrepSheet(prep: ImagePrep, unsupportedModel: String?, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    val focused = prep.images.getOrNull(prep.focused) ?: prep.images.firstOrNull() ?: return
    val variant = focused.image.variant(prep.quality)
    OcBottomSheet(onDismiss = { onEvent(ChatEvent.Prep.Cancel) }, testTag = "chat_prep_sheet") {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = OcSpacing.lg, end = OcSpacing.lg, bottom = OcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            Text(
                pluralStringResource(Res.plurals.attach_prep_title, prep.images.size, prep.images.size),
                style = MaterialTheme.typography.titleMedium,
                color = c.textBase,
            )
            PreparedPreview(variant, Modifier.fillMaxWidth().height(240.dp))
            if (prep.images.size > 1) {
                PrepStrip(prep, onEvent)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val index = prep.images.indexOf(focused)
                Text(
                    if (prep.images.size > 1) stringResource(Res.string.attach_position, index + 1, prep.images.size) else variant.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (prep.images.size > 1) {
                    OcIconButton(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        stringResource(Res.string.attach_move_earlier),
                        onClick = { onEvent(ChatEvent.Prep.Move(focused.id, -1)) },
                        enabled = index > 0,
                        modifier = Modifier.testTag("chat_prep_move_earlier"),
                    )
                    OcIconButton(
                        Icons.AutoMirrored.Outlined.ArrowForward,
                        stringResource(Res.string.attach_move_later),
                        onClick = { onEvent(ChatEvent.Prep.Move(focused.id, 1)) },
                        enabled = index < prep.images.lastIndex,
                        modifier = Modifier.testTag("chat_prep_move_later"),
                    )
                }
                OcIconButton(
                    Icons.Outlined.Delete,
                    stringResource(Res.string.attach_remove),
                    onClick = { onEvent(ChatEvent.Prep.Remove(focused.id)) },
                    modifier = Modifier.testTag("chat_prep_remove"),
                )
            }
            OcTextField(
                value = focused.caption,
                onValueChange = { onEvent(ChatEvent.Prep.Caption(focused.id, it)) },
                label = stringResource(Res.string.attach_caption),
                placeholder = stringResource(Res.string.attach_caption_placeholder),
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.testTag("chat_prep_caption"),
            )
            Text(stringResource(Res.string.attach_quality), style = MaterialTheme.typography.labelMedium, color = c.textMuted)
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                ImageQuality.entries.forEach { quality ->
                    QualityOption(
                        quality = quality,
                        selected = prep.quality == quality,
                        available = prep.available(quality),
                        size = prep.totalSize(quality),
                        onSelect = { onEvent(ChatEvent.Prep.Quality(quality)) },
                    )
                }
            }
            if (unsupportedModel != null) {
                ImagesUnsupportedNotice(unsupportedModel, onChange = { onEvent(ChatEvent.ModelSheet(true)) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                OcButton(
                    stringResource(Res.string.attach_cancel),
                    { onEvent(ChatEvent.Prep.Cancel) },
                    Modifier.weight(1f).testTag("chat_prep_cancel"),
                    variant = OcButtonVariant.Secondary,
                )
                OcButton(
                    pluralStringResource(Res.plurals.attach_prep_add, prep.images.size, prep.images.size),
                    { onEvent(ChatEvent.Prep.Confirm) },
                    Modifier.weight(1f).testTag("chat_prep_confirm"),
                )
            }
        }
    }
}

/** The encoding that would be uploaded, decoded from its own bytes so compression shows as it is. */
@Composable
private fun PreparedPreview(variant: ImageVariant, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.lg)
    val bitmap by produceState<ImageBitmap?>(null, variant) {
        value = withContext(Dispatchers.Default) { decodeImage(variant.bytes, PREVIEW_DECODE_SIDE) }
    }
    val details = stringResource(Res.string.attach_image_details, formatFileSize(variant.size), variant.width, variant.height)
    Box(
        modifier
            .clip(shape)
            .background(c.layer02)
            .border(BorderStroke(1.dp, c.borderBase), shape)
            .testTag("chat_prep_preview"),
        contentAlignment = Alignment.Center,
    ) {
        bitmap?.let { Image(it, contentDescription = variant.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
        Text(
            details,
            style = MaterialTheme.typography.labelSmall,
            color = c.textInverse,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(OcSpacing.sm)
                .clip(RoundedCornerShape(OcRadius.sm))
                .background(c.bgInverse.copy(alpha = 0.8f))
                .padding(horizontal = OcSpacing.sm, vertical = 2.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("chat_prep_details"),
        )
    }
}

/** Large enough for a sharp sheet preview, small enough to decode quickly. */
private const val PREVIEW_DECODE_SIDE = 1600

@Composable
private fun PrepStrip(prep: ImagePrep, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        prep.images.forEachIndexed { index, image ->
            val variant = image.image.variant(prep.quality)
            val bitmap by produceState<ImageBitmap?>(null, variant) {
                value = withContext(Dispatchers.Default) { decodeImage(variant.bytes, THUMBNAIL_DECODE_SIDE) }
            }
            val shape = RoundedCornerShape(OcRadius.md)
            val selected = index == prep.focused
            val position = stringResource(Res.string.attach_position, index + 1, prep.images.size)
            Box(
                Modifier
                    .size(56.dp)
                    .clip(shape)
                    .background(c.layer02)
                    .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) c.borderFocus else c.borderBase), shape)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onEvent(ChatEvent.Prep.Focus(index)) })
                    .semantics { contentDescription = position }
                    .testTag("chat_prep_image_$index"),
                contentAlignment = Alignment.Center,
            ) {
                bitmap?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
        }
    }
}

@Composable
private fun QualityOption(quality: ImageQuality, selected: Boolean, available: Boolean, size: Long, onSelect: () -> Unit) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    val (label, hint) = when (quality) {
        ImageQuality.Original -> stringResource(Res.string.attach_quality_original) to stringResource(Res.string.attach_quality_original_hint)
        ImageQuality.Optimized -> stringResource(Res.string.attach_quality_optimized) to
            stringResource(Res.string.attach_quality_optimized_hint, AttachmentLimits.MAX_IMAGE_SIDE)
        ImageQuality.Compressed -> stringResource(Res.string.attach_quality_compressed) to
            stringResource(Res.string.attach_quality_compressed_hint, AttachmentLimits.COMPRESSED_IMAGE_SIDE)
    }
    val sizeText = if (available) formatFileSize(size) else stringResource(Res.string.attach_quality_too_large)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) c.layer02 else c.bgBase)
            .border(BorderStroke(1.dp, if (selected) c.borderFocus else c.borderBase), shape)
            .selectable(selected = selected, enabled = available, role = Role.RadioButton, onClick = onSelect)
            .semantics { stateDescription = sizeText }
            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm)
            .testTag("chat_prep_quality_${quality.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Icon(
            if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) c.textAccent else c.iconMuted,
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = if (available) c.textBase else c.textFaint)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        Text(
            sizeText,
            style = MaterialTheme.typography.labelMedium,
            color = if (available) c.textBase else c.textFaint,
            modifier = Modifier.testTag("chat_prep_size_${quality.name.lowercase()}"),
        )
    }
}

/** The selected model does not read images: says so and offers to pick another one. */
@Composable
internal fun ImagesUnsupportedNotice(model: String, onChange: () -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OcRadius.md))
            .background(c.warning.bg)
            .border(BorderStroke(1.dp, c.warning.border), RoundedCornerShape(OcRadius.md))
            .padding(start = OcSpacing.sm, end = OcSpacing.xs, top = OcSpacing.xs, bottom = OcSpacing.xs)
            .semantics(mergeDescendants = false) { liveRegion = LiveRegionMode.Polite }
            .testTag("chat_images_unsupported"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Icon(Icons.Outlined.HideImage, contentDescription = null, tint = c.warning.fg, modifier = Modifier.size(16.dp))
        Text(
            stringResource(Res.string.attach_model_no_images, model),
            style = MaterialTheme.typography.labelMedium,
            color = c.warning.fg,
            modifier = Modifier.weight(1f),
        )
        OcButton(
            stringResource(Res.string.attach_model_change),
            onChange,
            Modifier.testTag("chat_images_change_model"),
            variant = OcButtonVariant.Secondary,
            compact = true,
        )
    }
}

/** Options of an image in the composer: its caption, its place among the uploads, removing it. */
@Composable
internal fun AttachmentOptionsMenu(
    expanded: Boolean,
    captioned: Boolean,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onCaption: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = OcTheme.colors
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = c.bgBase, modifier = Modifier.exposeTestTags()) {
        @Composable
        fun item(label: String, tag: String, action: () -> Unit) = DropdownMenuItem(
            text = { Text(label, color = c.textBase) },
            onClick = {
                onDismiss()
                action()
            },
            modifier = Modifier.testTag(tag),
        )
        item(stringResource(if (captioned) Res.string.attach_caption_edit else Res.string.attach_caption_add), "chat_attachment_caption", onCaption)
        if (canMoveEarlier) item(stringResource(Res.string.attach_move_earlier), "chat_attachment_move_earlier") { onMove(-1) }
        if (canMoveLater) item(stringResource(Res.string.attach_move_later), "chat_attachment_move_later") { onMove(1) }
        item(stringResource(Res.string.attach_remove), "chat_attachment_remove", onRemove)
    }
}

/** Edits the caption of an image in the composer; an empty caption removes it. */
@Composable
internal fun CaptionDialog(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val c = OcTheme.colors
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.exposeTestTags().testTag("chat_caption_dialog"),
        shape = RoundedCornerShape(OcRadius.xl),
        containerColor = c.bgBase,
        titleContentColor = c.textBase,
        title = { Text(stringResource(Res.string.attach_caption)) },
        text = {
            OcTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = stringResource(Res.string.attach_caption_placeholder),
                singleLine = false,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.heightIn(min = 56.dp).testTag("chat_caption_field"),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }, modifier = Modifier.testTag("chat_caption_save")) {
                Text(stringResource(Res.string.attach_caption_save), color = c.textAccent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("chat_caption_cancel")) {
                Text(stringResource(Res.string.attach_cancel), color = c.textBase)
            }
        },
    )
}
