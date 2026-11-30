package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Deselect
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_copy
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_copy
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_deselect_all
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_select_all
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_selected_count
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_selection_close
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_share
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** The files the tools of a row returned. */
internal fun ChatItem.toolMedia(): List<ToolMedia> = when (this) {
    is ChatItem.Tools -> media
    is ChatItem.Activity -> media
    else -> emptyList()
}

/** A tool file the viewer can show: an image with its content or one to fetch. */
internal fun ToolMedia.isViewableImage(): Boolean = kind == MediaKind.Image && (file.isDecodable() || file.needsFetch())

/** Every image of the loaded transcript that can be selected, in transcript order. */
internal fun selectableImages(items: List<ChatItem>): List<ChatImageRef> = items.flatMap { item ->
    when {
        item is ChatItem.User -> if (item.pending) emptyList() else item.images.indices.map { ChatImageRef.Prompt(item.key, it) }
        else -> item.toolMedia().filter { it.isViewableImage() }.map { ChatImageRef.Tool(it.messageId, it.callId, it.index) }
    }
}

internal val ToolMedia.ref: ChatImageRef get() = ChatImageRef.Tool(messageId, callId, index)

/**
 * While images are selected ([selected] not null), a tap toggles this image, exposed as a checkbox
 * named [label]; otherwise nothing changes and the caller's own click handling applies.
 */
@Composable
internal fun Modifier.imageSelectionToggle(selected: Boolean?, label: String?, onToggle: () -> Unit): Modifier =
    if (selected == null) {
        this
    } else {
        this.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { if (!label.isNullOrBlank()) contentDescription = label }
    }

/** The selection state of an image while selecting: an accent border and a check mark in its corner. */
@Composable
internal fun BoxScope.ImageSelectionMark(selected: Boolean?, shape: Shape, tag: String) {
    if (selected == null) return
    val c = OcTheme.colors
    if (selected) {
        Box(Modifier.matchParentSize().background(c.textAccent.copy(alpha = 0.18f), shape).border(BorderStroke(3.dp, c.textAccent), shape))
    }
    Icon(
        imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
        contentDescription = null,
        tint = if (selected) c.textAccent else c.textBase,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(OcSpacing.xs)
            .size(24.dp)
            .background(c.bgBase.copy(alpha = 0.85f), CircleShape)
            .testTag(tag),
    )
}

/**
 * Replaces the chat's top bar while images are selected, like the bulk selection of the session
 * list: exit on the start side, the count, then select all or none, Copy (one image) and Share.
 */
@Composable
internal fun ImageSelectionTopBar(state: ChatState, onEvent: (ChatEvent) -> Unit, applyStatusBarInset: Boolean = true) {
    val selection = state.imageSelection.orEmpty()
    val count = selection.size
    val all = remember(state.items) { selectableImages(state.items).toSet() }
    val allSelected = all.isNotEmpty() && selection.containsAll(all)
    val idle = !state.exportingImages
    OcTopBar(
        title = pluralStringResource(Res.plurals.chat_image_selected_count, count, count),
        leading = {
            OcIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = stringResource(Res.string.chat_image_selection_close),
                onClick = { onEvent(ChatEvent.ExitImageSelection) },
                modifier = Modifier.testTag("chat_image_selection_close"),
            )
        },
        actions = {
            Row(Modifier.padding(end = OcSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                val toggleAll = stringResource(if (allSelected) Res.string.chat_image_deselect_all else Res.string.chat_image_select_all)
                SelectionAction(
                    icon = if (allSelected) Icons.Outlined.Deselect else Icons.Outlined.SelectAll,
                    label = toggleAll,
                    contentDescription = toggleAll,
                    enabled = idle && all.isNotEmpty(),
                    onClick = { onEvent(ChatEvent.SelectAllImages(!allSelected)) },
                    modifier = Modifier.testTag("chat_image_select_all"),
                )
                if (count == 1) {
                    SelectionAction(
                        icon = Icons.Outlined.ContentCopy,
                        label = stringResource(UiRes.string.oc_copy),
                        contentDescription = stringResource(Res.string.chat_image_copy),
                        enabled = idle,
                        onClick = { onEvent(ChatEvent.ExportSelectedImages(ImageExportMode.Copy)) },
                        modifier = Modifier.testTag("chat_image_copy_selected"),
                    )
                }
                val share = stringResource(Res.string.chat_running_share)
                SelectionAction(
                    icon = Icons.Outlined.Share,
                    label = share,
                    contentDescription = share,
                    enabled = idle && count > 0,
                    onClick = { onEvent(ChatEvent.ExportSelectedImages(ImageExportMode.Share)) },
                    modifier = Modifier.testTag("chat_image_share_selected"),
                )
            }
        },
        applyStatusBarInset = applyStatusBarInset,
    )
}

/** An icon with a short label under it, as the actions of the session list's selection bar. */
@Composable
private fun SelectionAction(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    val tint = if (enabled) c.iconBase else c.textFaint
    Column(
        modifier
            .widthIn(min = 56.dp, max = 88.dp)
            .height(56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                this.contentDescription = contentDescription
                role = Role.Button
                if (!enabled) disabled()
            }
            .padding(horizontal = OcSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) c.textMuted else tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
