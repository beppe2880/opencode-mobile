package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_copy
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_copy
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_deselect_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_full_screen
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_select_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_selected_count
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_selection_close
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_view_full_screen
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_more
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

/** Toggles every image in this message without changing other messages' selections. */
@Composable
internal fun ImageGroupToggle(messageId: String, allSelected: Boolean, enabled: Boolean, onSelect: (Boolean) -> Unit) {
    val label = stringResource(if (allSelected) Res.string.chat_image_deselect_message else Res.string.chat_image_select_message)
    Box(
        modifier = Modifier
            .testTag("chat_image_group_toggle_$messageId")
            .size(SelectionTouchTarget)
            .toggleable(value = allSelected, enabled = enabled, role = Role.Checkbox, onValueChange = onSelect)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        ImageSelectionIndicator(allSelected, enabled = enabled)
    }
}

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
    ImageSelectionIndicator(
        selected,
        Modifier.align(Alignment.TopEnd).padding(OcSpacing.xs).testTag(tag),
    )
}

@Composable
private fun ImageSelectionIndicator(selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = OcTheme.colors
    Icon(
        imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
        contentDescription = null,
        tint = if (!enabled) c.textFaint else if (selected) c.textAccent else c.textBase,
        modifier = modifier
            .size(24.dp)
            .background(c.bgBase.copy(alpha = 0.85f), CircleShape),
    )
}

/** An action of [ImageSelectionTopBar], in the bar or in its overflow menu. */
private class SelectionBarAction(
    val tag: String,
    val icon: ImageVector,
    val label: String,
    val description: String,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

/**
 * Replaces the chat's top bar while images are selected, like the bulk selection of the session
 * list: exit, count, full screen, Copy (one image) and Share. Group selection is in the transcript.
 */
@Composable
internal fun ImageSelectionTopBar(state: ChatState, onEvent: (ChatEvent) -> Unit, applyStatusBarInset: Boolean = true) {
    val c = OcTheme.colors
    val selection = state.imageSelection.orEmpty()
    val count = selection.size
    val hasImages = remember(state.items) { selectableImages(state.items).isNotEmpty() }
    val idle = !state.exportingImages
    val share = stringResource(Res.string.chat_running_share)
    val fullScreen = SelectionBarAction(
        "chat_image_full_screen",
        Icons.Outlined.OpenInFull,
        stringResource(Res.string.chat_image_full_screen),
        stringResource(Res.string.chat_image_view_full_screen),
        idle && hasImages,
    ) { onEvent(ChatEvent.ViewSelectedImages) }
    val copy = SelectionBarAction(
        "chat_image_copy_selected",
        Icons.Outlined.ContentCopy,
        stringResource(UiRes.string.oc_copy),
        stringResource(Res.string.chat_image_copy),
        idle,
    ) { onEvent(ChatEvent.ExportSelectedImages(ImageExportMode.Copy)) }
    val shareAction = SelectionBarAction("chat_image_share_selected", Icons.Outlined.Share, share, share, idle && count > 0) {
        onEvent(ChatEvent.ExportSelectedImages(ImageExportMode.Share))
    }
    val shown = listOfNotNull(fullScreen, copy.takeIf { count == 1 }, shareAction)
    val title = pluralStringResource(Res.plurals.chat_image_selected_count, count, count)
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall
    val titleStyle = MaterialTheme.typography.titleSmall
    val density = LocalDensity.current
    BoxWithConstraints {
        val widths = shown.associateWith { action ->
            with(density) { measurer.measure(action.label, labelStyle, maxLines = 1).size.width.toDp() + OcSpacing.md }
                .coerceIn(SelectionActionMinWidth, SelectionActionMaxWidth)
        }
        val titleWidth = with(density) { measurer.measure(title, titleStyle, maxLines = 1).size.width.toDp() }
        // OcTopBar's paddings, the close button, the title and the row's end padding.
        val free = maxWidth - SelectionTouchTarget - OcSpacing.xs * 4 - titleWidth - OcSpacing.md
        // Kept in the bar first: Share, Copy, then full screen.
        val inBar = if (widths.values.fold(0.dp) { sum, w -> sum + w } <= free) {
            shown
        } else {
            var left = free - SelectionTouchTarget
            val kept = shown.reversed().filter { action -> (left >= widths.getValue(action)).also { if (it) left -= widths.getValue(action) } }
            shown.filter { it in kept }
        }
        val overflow = shown - inBar.toSet()
        OcTopBar(
            title = title,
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
                    inBar.forEach { action ->
                        SelectionAction(
                            icon = action.icon,
                            label = action.label,
                            contentDescription = action.description,
                            enabled = action.enabled,
                            onClick = action.onClick,
                            modifier = Modifier.width(widths.getValue(action)).testTag(action.tag),
                        )
                    }
                    if (overflow.isNotEmpty()) {
                        var menuOpen by remember { mutableStateOf(false) }
                        Box {
                            OcIconButton(
                                icon = Icons.Outlined.MoreVert,
                                contentDescription = stringResource(Res.string.chat_more),
                                onClick = { menuOpen = true },
                                modifier = Modifier.testTag("chat_image_selection_more"),
                            )
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                containerColor = c.bgBase,
                                modifier = Modifier.exposeTestTags(),
                            ) {
                                overflow.forEach { action ->
                                    DropdownMenuItem(
                                        text = { Text(action.description, color = c.textBase) },
                                        leadingIcon = { Icon(action.icon, contentDescription = null, tint = c.iconBase) },
                                        enabled = action.enabled,
                                        onClick = {
                                            menuOpen = false
                                            action.onClick()
                                        },
                                        modifier = Modifier.testTag("${action.tag}_menu"),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            applyStatusBarInset = applyStatusBarInset,
        )
    }
}

private val SelectionTouchTarget = 48.dp
private val SelectionActionMinWidth = 56.dp
private val SelectionActionMaxWidth = 112.dp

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
