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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcSheetHeader
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_camera
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_model_change
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_model_no_images
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_recent
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_recent_image
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach_file
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach_paste
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach_photo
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
            OcSheetHeader(stringResource(Res.string.chat_attach))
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

/** The selected model does not read images: says so and, with [onChange], offers to pick another one. */
@Composable
internal fun ImagesUnsupportedNotice(model: String, onChange: (() -> Unit)? = null, modifier: Modifier = Modifier) {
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
        if (onChange != null) {
            OcButton(
                stringResource(Res.string.attach_model_change),
                onChange,
                Modifier.testTag("chat_images_change_model"),
                variant = OcButtonVariant.Secondary,
                compact = true,
            )
        }
    }
}
