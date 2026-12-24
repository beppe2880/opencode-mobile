package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoveDown
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.QueuedPrompt
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_background_action
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_background_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_index
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_next
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_previous
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_reached
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queue_edit
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queue_remove
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queue_steer
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queue_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What runs (start side) and the way through the prompts (end side), floating right above the
 * message box on its margins, over the transcript. Each side is there only while it has something
 * to say. On the start side, with nothing running, the prompt just reached is named for a moment.
 */
@Composable
internal fun ComposerRail(
    state: ChatState,
    nav: PromptNav,
    look: ToolbarLook,
    /** The user reads above the latest message (or a search match): there is a way back down. */
    reading: Boolean,
    hasNew: Boolean,
    searching: Boolean,
    reached: ChatItem.User?,
    onEvent: (ChatEvent) -> Unit,
    onPrevious: () -> Unit,
    onNext: (String) -> Unit,
    onLatest: () -> Unit,
    onIndex: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttons = railButtons(look, state.promptToolbar, reading, searching, hasNew)
    val offer = rememberBackgroundOffer(state.backgroundable) && !searching
    val chips = state.runningChipList
    val index = stringResource(Res.string.chat_nav_index)
    val count = if (nav.position != null && nav.total != null) "${formatInteger(nav.position.toLong())} / ${formatInteger(nav.total.toLong())}" else null
    val rowAnnouncement = reached?.takeIf { !buttons.index && !searching }?.let {
        stringResource(Res.string.chat_nav_reached, promptLabel(it.text, it.attachments))
    }
    var anchorWidth by remember { mutableIntStateOf(0) }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .onSizeChanged { anchorWidth = it.width }
            // The prompt a move reached is announced by the index button; without it, by the row.
            .semantics {
                if (rowAnnouncement != null) {
                    contentDescription = rowAnnouncement
                    liveRegion = LiveRegionMode.Polite
                }
            },
    ) {
        val room = maxWidth
        val shown = (if (buttons.arrows) 2 else 0) + (if (buttons.jump) 1 else 0) + (if (offer) 1 else 0)
        val showLabel = buttons.index && look.position && count != null && labelFits(count, chips, room, shown)
        // What may show while reading takes its room from the chips already, so they keep one look while scrolling.
        val taken = (if (buttons.arrows) 2 else 0) + (if (buttons.jump) 1 else 0) + (if (buttons.index) 1 else 0)
        val reserve = TOOLBAR_HEIGHT * ((if (look.index) 4 else 3) - taken).coerceAtLeast(0)
        val indexButton: @Composable () -> Unit = { PromptPosition(index, count, showLabel, reached, onIndex) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            if (!look.indexEnd) RailCapsule(buttons.index) { indexButton() }
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                RunningChipsInToolbar(state, onEvent, reserve = reserve, rowWidth = room)
                // Beside the arrows only its icon fits.
                BackgroundChip(offer, worded = !buttons.arrows, onClick = { onEvent(ChatEvent.MoveToBackground) })
                if (chips.isEmpty() && !offer && !searching) {
                    // Kept while it fades out.
                    val last = remember { arrayOfNulls<ChatItem.User>(1) }
                    reached?.let { last[0] = it }
                    RailCapsule(reached != null) { last[0]?.let { ReachedPrompt(it, Modifier.padding(horizontal = OcSpacing.sm)) } }
                }
            }
            RailCapsule(buttons.any, Modifier.testTag("chat_prompt_nav")) {
                if (buttons.index && look.indexEnd) indexButton()
                if (buttons.arrows) {
                    ToolbarButton(
                        Icons.Outlined.KeyboardArrowUp,
                        stringResource(Res.string.chat_nav_previous),
                        "chat_previous_prompt_button",
                        enabled = nav.canPrevious,
                        onClick = onPrevious,
                    )
                    ToolbarButton(
                        Icons.Outlined.KeyboardArrowDown,
                        stringResource(Res.string.chat_nav_next),
                        "chat_next_prompt_button",
                        enabled = nav.next != null,
                    ) { nav.next?.let(onNext) }
                }
                if (buttons.jump) LatestButton(hasNew, enabled = true, onClick = onLatest)
            }
        }
        // Above the whole row, as wide as the box, not as one chip.
        if (chips.isNotEmpty()) RunningListPopup(state, onEvent, anchorWidth)
    }
}

/** A floating surface like the message box, a little lower than the touch targets it holds. */
@Composable
private fun RailCapsule(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(percent = 50)
    AnimatedVisibility(visible, enter = OcTheme.motion.popIn(initialScale = 0.9f), exit = OcTheme.motion.popOut(targetScale = 0.9f)) {
        Box(modifier) {
            Box(
                Modifier
                    .matchParentSize()
                    .padding(vertical = OcSpacing.xs)
                    .shadow(3.dp, shape)
                    .background(floatingContainer, shape)
                    .border(1.dp, OcTheme.colors.borderBase, shape),
            )
            Row(Modifier.heightIn(min = TOOLBAR_HEIGHT), verticalAlignment = Alignment.CenterVertically) { content() }
        }
    }
}

/**
 * Moves the long running shell or subagent to the background, like the TUI's ctrl+b: a chip by the
 * ones of what runs. Screen readers also hear that the command is still running.
 */
@Composable
private fun BackgroundChip(visible: Boolean, worded: Boolean, onClick: () -> Unit) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(percent = 50)
    val hint = stringResource(Res.string.chat_background_hint)
    val action = stringResource(Res.string.chat_background_action)
    AnimatedVisibility(visible, enter = OcTheme.motion.popIn(initialScale = 0.8f), exit = OcTheme.motion.fadeOut) {
        Row(
            Modifier
                .heightIn(min = TOOLBAR_HEIGHT)
                .widthIn(min = TOOLBAR_HEIGHT)
                .clip(shape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) {
                    contentDescription = action
                    stateDescription = hint
                }
                .testTag("chat_background_button")
                .padding(vertical = OcSpacing.sm)
                .background(c.layer01, shape)
                .border(1.dp, c.borderBase, shape)
                .heightIn(min = 32.dp)
                .padding(horizontal = OcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Outlined.MoveDown, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(16.dp))
            if (worded) {
                Text(
                    action,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textBase,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 6.dp, end = OcSpacing.xs).clearAndSetSemantics { },
                )
            }
        }
    }
}

/** How far the queue goes under the box: past its round corners, which then show the tray and not a gap. */
private val TRAY_OVERLAP = 26.dp

/** The queue as a tray the box rests on: the next prompt on one line, all of them once opened. */
@Composable
internal fun QueueTray(queued: List<QueuedPrompt>, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    var open by remember { mutableStateOf(false) }
    val shown = if (open) queued else queued.take(1)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height - TRAY_OVERLAP.roundToPx()) { placeable.place(0, 0) }
            }
            .clip(shape)
            .background(if (c.isDark) c.layer02 else c.layer01)
            .border(1.dp, c.borderBase, shape)
            .heightIn(max = 220.dp)
            .padding(bottom = TRAY_OVERLAP)
            .verticalScroll(rememberScrollState())
            .testTag("chat_queue"),
    ) {
        shown.forEachIndexed { index, prompt ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onEvent(ChatEvent.QueuedActionsFor(prompt.id)) }
                    .padding(start = OcSpacing.md)
                    .testTag("chat_queued_${prompt.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xxs),
            ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(14.dp))
                Text(
                    prompt.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = OcSpacing.xs),
                )
                if (index == 0 && queued.size > 1) {
                    val title = pluralStringResource(Res.plurals.chat_queue_title, queued.size, queued.size)
                    Box(
                        Modifier
                            .testTag("chat_queue_toggle")
                            .size(TOOLBAR_HEIGHT)
                            .clip(RoundedCornerShape(percent = 50))
                            .clickable(role = Role.Button) { open = !open }
                            .clearAndSetSemantics {
                                contentDescription = title
                                role = Role.Button
                                if (open) collapse { open = false; true } else expand { open = true; true }
                                onClick { open = !open; true }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (open) formatInteger(queued.size.toLong()) else "+${formatInteger(queued.size - 1L)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.textBase,
                        )
                    }
                }
                OcIconButton(
                    Icons.AutoMirrored.Outlined.Send,
                    stringResource(Res.string.chat_queue_steer),
                    onClick = { onEvent(ChatEvent.SteerQueued(prompt.id)) },
                    iconSize = 16.dp,
                    modifier = Modifier.testTag("chat_queued_steer_${prompt.id}"),
                )
                if (open) {
                    OcIconButton(Icons.Outlined.Edit, stringResource(Res.string.chat_queue_edit), onClick = {
                        onEvent(ChatEvent.EditQueued(prompt.id))
                    }, iconSize = 16.dp)
                    OcIconButton(Icons.Outlined.Close, stringResource(Res.string.chat_queue_remove), onClick = {
                        onEvent(ChatEvent.RemoveQueued(prompt.id))
                    }, iconSize = 16.dp)
                }
            }
        }
    }
}
