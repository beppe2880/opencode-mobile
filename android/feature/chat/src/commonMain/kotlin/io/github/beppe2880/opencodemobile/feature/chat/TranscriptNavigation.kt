package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowDown
import androidx.compose.material.icons.outlined.MoveDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcRoundIconButton
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_background_action
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_background_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_jump_latest
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_index
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_index_attachments
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_next
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_previous
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_nav_reached
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_new_messages
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * What the toolbar can do from where the transcript is: go back ([canPrevious], looking before the
 * row [beforeRow]) and forward to the prompt [next], none after the last one. [position] is the
 * number of the prompt being read among the [total] of the chat; both are null while older history
 * is not loaded, as counting only the loaded prompts would show wrong numbers.
 */
@Immutable
internal data class PromptNav(
    val canPrevious: Boolean,
    val beforeRow: String?,
    val next: String?,
    val position: Int? = null,
    val total: Int? = null,
)

/**
 * What the prompt toolbar shows, from the settings and where the transcript is: the [index]
 * button (on the end side, by the arrows, with [indexEnd]) and its [position] count, the arrows
 * and the index while not [idle], and the [jump] to the latest content. [atLatest]: the transcript
 * is at the latest content, where that jump has nothing to do.
 */
@Immutable
internal data class ToolbarLook(
    val index: Boolean = true,
    val position: Boolean = true,
    val indexEnd: Boolean = true,
    val jump: Boolean = true,
    val idle: Boolean = false,
    val atLatest: Boolean = false,
    /** The arrows, the index and the jump: off at the latest content when they should stay away from there (setting). */
    val arrows: Boolean = true,
)

/** The buttons at the end of the row above the message box. */
@Immutable
internal data class RailButtons(val index: Boolean, val arrows: Boolean, val jump: Boolean) {
    val any: Boolean get() = arrows || jump
}

/**
 * Which buttons show: the arrows and the list as the settings ask, the way back down while the user
 * is [reading] above the latest content. New messages are always pointed out, whatever the settings
 * and while the buttons rest; a search, or the prompt toolbar turned off, keep the way back alone.
 */
internal fun railButtons(look: ToolbarLook, toolbar: Boolean, reading: Boolean, searching: Boolean, hasNew: Boolean): RailButtons {
    val arrows = toolbar && !searching && !look.idle && look.arrows
    return RailButtons(
        index = arrows && look.index,
        arrows = arrows,
        jump = hasNew || (reading && (searching || !toolbar || (look.jump && !look.idle))),
    )
}

/** The look the [state]'s settings ask for; [idle] and [atLatest] come from the transcript. */
internal fun ChatState.toolbarLook(idle: Boolean, atLatest: Boolean): ToolbarLook = ToolbarLook(
    index = promptIndexButton,
    position = promptPosition,
    indexEnd = promptIndexEnd,
    jump = promptJumpLatest,
    idle = idle,
    atLatest = atLatest,
    arrows = promptArrowsAtBottom || !atLatest,
)

/**
 * Whether the prompt index button has room for its [label] beside the [chips] and [buttons]
 * toolbar buttons within [width]; measured with the text styles and size in use, so large text
 * drops the label first and keeps the counts.
 */
@Composable
internal fun labelFits(label: String, chips: List<RunningChip>, width: Dp, buttons: Int): Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = MaterialTheme.typography.labelLarge
    val chipStyle = MaterialTheme.typography.labelMedium
    return with(density) {
        fun textWidth(text: String, style: TextStyle) = measurer.measure(text, style, maxLines = 1).size.width.toDp()
        // Icon, gaps and padding as drawn by RunningChipView; at least a touch target wide.
        val chipsWidth = chips.fold(0.dp) { sum, chip ->
            sum + maxOf(COMPACT_CHIP_WIDTH, textWidth(formatInteger(chip.count.toLong()), chipStyle) + 16.dp + OcSpacing.xs * 3) + OcSpacing.xs
        }
        val index = INDEX_ICON + OcSpacing.sm * 3 + textWidth(label, labelStyle)
        index + chipsWidth + TOOLBAR_HEIGHT * buttons <= width
    }
}

/**
 * The prompt index button: its icon and the number of the prompt being read ([count], drawn when
 * [showLabel]); screen readers hear its name and the count. It also announces the prompt a move reached.
 */
@Composable
internal fun PromptPosition(index: String, count: String?, showLabel: Boolean, reached: ChatItem.User?, onIndex: () -> Unit) {
    val c = OcTheme.colors
    val announcement = reached?.let { stringResource(Res.string.chat_nav_reached, promptLabel(it.text, it.attachments)) }
    Row(
        Modifier
            .testTag("chat_prompt_index_button")
            .heightIn(min = TOOLBAR_HEIGHT)
            .widthIn(min = TOOLBAR_HEIGHT)
            .clip(RoundedCornerShape(OcRadius.md))
            .clickable(onClick = onIndex)
            .padding(horizontal = OcSpacing.sm)
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(index, count, announcement).joinToString(", ")
                role = Role.Button
                // Only a move is announced, not each change of the count while scrolling.
                if (announcement != null) liveRegion = LiveRegionMode.Polite
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.CenterHorizontally),
    ) {
        Icon(Icons.AutoMirrored.Outlined.List, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(INDEX_ICON))
        if (showLabel && count != null) {
            Text(
                count,
                style = MaterialTheme.typography.labelLarge,
                color = c.textBase,
                maxLines = 1,
                // Read in the button's description, not twice.
                modifier = Modifier.testTag("chat_prompt_position").clearAndSetSemantics { },
            )
        }
    }
}

private val INDEX_ICON = 20.dp

@Composable
internal fun ToolbarButton(icon: ImageVector, description: String, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = OcTheme.colors
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(TOOLBAR_HEIGHT).testTag(tag),
        colors = IconButtonDefaults.iconButtonColors(contentColor = c.iconBase, disabledContentColor = c.textFaint),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(24.dp))
    }
}

/**
 * Straight to the latest content; a dot and the accent color say new messages arrived meanwhile.
 * Disabled at the latest content, where it has nothing to do, so the row keeps its layout.
 */
@Composable
internal fun LatestButton(hasNew: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = OcTheme.colors
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(TOOLBAR_HEIGHT).testTag(if (hasNew) "chat_new_messages_button" else "chat_jump_latest_button"),
        colors = IconButtonDefaults.iconButtonColors(contentColor = if (hasNew) c.textAccent else c.iconBase, disabledContentColor = c.textFaint),
    ) {
        Box {
            Icon(
                Icons.Outlined.KeyboardDoubleArrowDown,
                contentDescription = stringResource(if (hasNew) Res.string.chat_new_messages else Res.string.chat_jump_latest),
                modifier = Modifier.size(24.dp),
            )
            if (hasNew) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(8.dp)
                        .background(c.bgAccent, CircleShape)
                        .border(1.dp, c.bgBase, CircleShape)
                        .testTag("chat_new_messages_badge"),
                )
            }
        }
    }
}

internal val TOOLBAR_HEIGHT = 48.dp

/** The start of a prompt's [text] on one line; for a prompt with only [attachments], words saying so. */
@Composable
internal fun promptLabel(text: String, attachments: Int): String =
    promptPreview(text).ifEmpty { if (attachments > 0) stringResource(Res.string.chat_nav_index_attachments) else "" }

/** The prompt the transcript just moved to, in the toolbar for a moment; announced by the index button or the row. */
@Composable
internal fun ReachedPrompt(item: ChatItem.User, modifier: Modifier = Modifier) {
    Text(
        promptLabel(item.text, item.attachments),
        style = MaterialTheme.typography.bodySmall,
        color = OcTheme.colors.textMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .padding(horizontal = OcSpacing.xs)
            .testTag("chat_reached_prompt")
            .clearAndSetSemantics { },
    )
}

/**
 * A handle on the edge of the transcript, shown while it scrolls and for a moment after: dragging
 * it moves through the whole chat, with the prompt at that point shown beside it. Rows have very
 * different heights and those off screen are not measured, so the handle counts rows, not pixels;
 * at the top the older history loads as usual ([Transcript]) and the handle keeps to the top while
 * it arrives. [onDragging] tells the transcript to stop following new content during a drag.
 */
@Composable
internal fun TranscriptFastScroller(
    listState: LazyListState,
    items: List<ChatItem>,
    prompts: IntArray,
    onDragging: (Boolean) -> Unit,
    /** How long the handle stays once the scroll ends. */
    hideMs: Long,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var dragVisible by remember { mutableIntStateOf(1) }
    var shown by remember { mutableStateOf(false) }
    val currentItems by rememberUpdatedState(items)
    LaunchedEffect(listState, hideMs) {
        snapshotFlow { listState.isScrollInProgress || dragging }.collectLatest { active ->
            if (active) {
                shown = true
            } else {
                delay(hideMs)
                shown = false
            }
        }
    }
    val scrollable by remember(listState) { derivedStateOf { listState.canScrollBackward || listState.canScrollForward } }
    val fraction by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val first = listState.firstVisibleItemIndex
            when {
                !listState.canScrollForward -> 1f
                !listState.canScrollBackward -> 0f
                else -> scrollFraction(
                    firstIndex = first,
                    firstOffset = listState.firstVisibleItemScrollOffset,
                    firstSize = info.visibleItemsInfo.firstOrNull { it.index == first }?.size ?: 0,
                    visible = info.visibleItemsInfo.size,
                    total = info.totalItemsCount,
                )
            }
        }
    }
    val visible = (shown && scrollable) || dragging
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(if (visible) 120 else 300), label = "fastScrollAlpha")
    if (alpha == 0f && !visible) return

    fun jump(to: Float) {
        val total = listState.layoutInfo.totalItemsCount
        if (total <= 0) return
        if (to >= 1f) {
            listState.requestScrollToItem(total - 1, Int.MAX_VALUE)
            return
        }
        val (index, part) = scrollTarget(to, dragVisible, total)
        val sizes = listState.layoutInfo.visibleItemsInfo
        val average = if (sizes.isEmpty()) 0 else sizes.sumOf { it.size } / sizes.size
        listState.requestScrollToItem(index, (part * average).roundToInt())
    }
    // A page of older history arriving while the handle is held at the top: stay at the top, so
    // the next page is asked for and the start of the chat is one drag away.
    LaunchedEffect(items.size) { if (dragging && dragFraction == 0f) listState.requestScrollToItem(0) }

    BoxWithConstraints(modifier.fillMaxSize().alpha(alpha)) {
        val density = LocalDensity.current
        val thumbHeight = with(density) { THUMB_TOUCH_HEIGHT.toPx() }
        val range = (constraints.maxHeight - thumbHeight).coerceAtLeast(1f)
        val at = if (dragging) dragFraction else fraction
        val top = (at * range).roundToInt()
        val draggable = rememberDraggableState { delta ->
            dragFraction = (dragFraction + delta / range).coerceIn(0f, 1f)
            jump(dragFraction)
        }
        if (dragging) {
            val target = scrollTarget(dragFraction, dragVisible, currentItems.size).first
            val prompt = promptRowAt(prompts, target)?.let { currentItems.getOrNull(it) as? ChatItem.User }
            if (prompt != null) {
                val label = promptLabel(prompt.text, prompt.attachments)
                if (label.isNotEmpty()) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textBase,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset { IntOffset(-(THUMB_TOUCH_WIDTH + OcSpacing.xs).roundToPx(), top) }
                            .widthIn(max = 240.dp)
                            .shadow(3.dp, RoundedCornerShape(OcRadius.lg))
                            .background(c.bgBase, RoundedCornerShape(OcRadius.lg))
                            .border(1.dp, c.borderMuted, RoundedCornerShape(OcRadius.lg))
                            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm)
                            .testTag("chat_fast_scroll_label")
                            .clearAndSetSemantics {},
                    )
                }
            }
        }
        val pillWidth by animateDpAsState(if (dragging) 10.dp else 6.dp, label = "fastScrollWidth")
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, top) }
                .size(THUMB_TOUCH_WIDTH, THUMB_TOUCH_HEIGHT)
                // While it fades out it no longer takes touches, which go to the transcript.
                .then(
                    if (!visible) {
                        Modifier
                    } else {
                        Modifier.keepSystemEdgeGestures().draggable(
                            state = draggable,
                            orientation = Orientation.Vertical,
                            startDragImmediately = true,
                            onDragStarted = {
                                dragFraction = fraction
                                dragVisible = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
                                dragging = true
                                onDragging(true)
                            },
                            onDragStopped = {
                                dragging = false
                                onDragging(false)
                            },
                        )
                    },
                )
                // The prompt index and the prompt buttons offer the same moves to screen readers.
                .testTag("chat_fast_scroll_thumb")
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(pillWidth, THUMB_PILL_HEIGHT)
                    .background(if (dragging) c.bgAccent else c.iconMuted.copy(alpha = 0.7f), CircleShape),
            )
        }
    }
}

private val THUMB_TOUCH_WIDTH = 32.dp
private val THUMB_TOUCH_HEIGHT = 56.dp
private val THUMB_PILL_HEIGHT = 44.dp
