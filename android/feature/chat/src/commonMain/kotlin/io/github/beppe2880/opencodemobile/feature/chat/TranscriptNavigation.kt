package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcRoundIconButton
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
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
 * What the prompt buttons can do from where the transcript is: go back ([canPrevious], looking
 * before the row [beforeRow]) and forward to the prompt [next], or to the latest content when null.
 */
@Immutable
internal data class PromptNav(val canPrevious: Boolean, val beforeRow: String?, val next: String?)

/**
 * The controls above the message box while the user reads earlier messages: the chip of new
 * messages, and a capsule that steps to the previous or next prompt (to the latest content after
 * the last one), beside the button of the prompt index. While searching, only the way back down.
 */
@Composable
internal fun PromptNavigator(
    nav: PromptNav,
    hasNew: Boolean,
    showPrompts: Boolean,
    onPrevious: () -> Unit,
    onNext: (String) -> Unit,
    onLatest: () -> Unit,
    onIndex: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        if (hasNew) {
            OcChip(
                text = stringResource(Res.string.chat_new_messages),
                onClick = onLatest,
                selected = true,
                leadingIcon = Icons.Outlined.ArrowDownward,
                modifier = Modifier
                    .shadow(2.dp, RoundedCornerShape(OcRadius.md))
                    .testTag("chat_new_messages_button"),
            )
        }
        if (!showPrompts) {
            if (!hasNew) {
                OcRoundIconButton(
                    icon = Icons.Outlined.ArrowDownward,
                    contentDescription = stringResource(Res.string.chat_jump_latest),
                    onClick = onLatest,
                    container = c.bgBase,
                    content = c.iconBase,
                    modifier = Modifier
                        .background(c.bgBase, RoundedCornerShape(50))
                        .testTag("chat_jump_latest_button"),
                )
            }
            return@Column
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Surface(
                shape = CircleShape,
                color = c.layer02,
                shadowElevation = 2.dp,
                modifier = Modifier.border(1.dp, c.borderBase, CircleShape),
            ) {
                NavButton(Icons.AutoMirrored.Outlined.List, stringResource(Res.string.chat_nav_index), "chat_prompt_index_button", onClick = onIndex)
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = c.layer02,
                shadowElevation = 2.dp,
                modifier = Modifier.border(1.dp, c.borderBase, RoundedCornerShape(50)).testTag("chat_prompt_nav"),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NavButton(
                        Icons.Outlined.KeyboardArrowUp,
                        stringResource(Res.string.chat_nav_previous),
                        "chat_previous_prompt_button",
                        enabled = nav.canPrevious,
                        onClick = onPrevious,
                    )
                    Box(Modifier.width(20.dp).height(1.dp).background(c.borderMuted))
                    val next = nav.next
                    if (next != null) {
                        NavButton(Icons.Outlined.KeyboardArrowDown, stringResource(Res.string.chat_nav_next), "chat_next_prompt_button") { onNext(next) }
                    } else {
                        NavButton(Icons.Outlined.ArrowDownward, stringResource(Res.string.chat_jump_latest), "chat_jump_latest_button", onClick = onLatest)
                    }
                }
            }
            // As wide as the index button, so the arrows stay centered over the message box.
            Spacer(Modifier.size(NAV_BUTTON_SIZE))
        }
    }
}

@Composable
private fun NavButton(icon: ImageVector, description: String, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = OcTheme.colors
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(NAV_BUTTON_SIZE).testTag(tag),
        colors = IconButtonDefaults.iconButtonColors(contentColor = c.iconBase, disabledContentColor = c.textFaint),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(20.dp))
    }
}

private val NAV_BUTTON_SIZE = 40.dp

/** The start of a prompt's [text] on one line; for a prompt with only [attachments], words saying so. */
@Composable
internal fun promptLabel(text: String, attachments: Int): String =
    promptPreview(text).ifEmpty { if (attachments > 0) stringResource(Res.string.chat_nav_index_attachments) else "" }

/**
 * The prompt the transcript just moved to, for a moment above the controls: what the user
 * reached, and what screen readers announce.
 */
@Composable
internal fun ReachedPrompt(item: ChatItem.User, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val label = promptLabel(item.text, item.attachments)
    val announcement = stringResource(Res.string.chat_nav_reached, label)
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = c.textBase,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .widthIn(max = 280.dp)
            .shadow(2.dp, RoundedCornerShape(OcRadius.md))
            .background(c.bgBase, RoundedCornerShape(OcRadius.md))
            .border(1.dp, c.borderMuted, RoundedCornerShape(OcRadius.md))
            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs)
            .semantics {
                contentDescription = announcement
                liveRegion = LiveRegionMode.Polite
            }
            .testTag("chat_reached_prompt"),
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
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var dragVisible by remember { mutableIntStateOf(1) }
    var shown by remember { mutableStateOf(false) }
    val currentItems by rememberUpdatedState(items)
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress || dragging }.collectLatest { active ->
            if (active) {
                shown = true
            } else {
                delay(FAST_SCROLL_HIDE_MS)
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

private const val FAST_SCROLL_HIDE_MS = 1_500L
private val THUMB_TOUCH_WIDTH = 32.dp
private val THUMB_TOUCH_HEIGHT = 56.dp
private val THUMB_PILL_HEIGHT = 44.dp
