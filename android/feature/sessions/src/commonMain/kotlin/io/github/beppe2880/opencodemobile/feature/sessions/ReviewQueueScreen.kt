package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.FormField
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcPulsingDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcSkeleton
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.markdown.OcMarkdown
import io.github.beppe2880.opencodemobile.core.ui.markdown.rememberMarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.platform.OcBackHandler
import io.github.beppe2880.opencodemobile.core.ui.text.relativeTime
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcStateColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_again
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_answer
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_back
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_close
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_done_later
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_done_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_done_opened
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_done_read
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_done_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_later
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_mark_read
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_more_requests
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_no_preview
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_open
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_permission_hint
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_permission_label
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_progress
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_prompt_label
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_question_hint
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_reason_unread
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_remaining
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_reply_label
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_swipe_hint
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_swipe_hint_waiting
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_undo
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_failed
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_interrupted
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_running_a11y
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_waiting_answer
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_waiting_permission
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * The quick review over the session list: one card per session that needs the user, the next one
 * peeking under it. A swipe or a button marks the card read or leaves it for later; a card waiting
 * for a permission or an answer can only be left for later or opened, so nothing is ever approved,
 * rejected or dismissed from here.
 */
@Composable
internal fun ReviewQueueScreen(
    review: ReviewState,
    state: SessionsState,
    onEvent: (SessionsEvent) -> Unit,
    now: Long,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    OcBackHandler { onEvent(SessionsEvent.CloseReview) }
    Box(modifier.fillMaxSize().background(c.bgBase).testTag("review_queue")) {
        ReviewQueueContent(review, state, onEvent, now)
        // The list's messages (a read that failed) show here while the review covers the list.
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars))
    }
}

@Composable
private fun ReviewQueueContent(review: ReviewState, state: SessionsState, onEvent: (SessionsEvent) -> Unit, now: Long) {
    val c = OcTheme.colors
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars)) {
        OcTopBar(
            title = stringResource(Res.string.review_queue_title),
            subtitle = if (review.done) null else pluralStringResource(Res.plurals.review_queue_remaining, review.remaining, review.remaining),
            leading = {
                OcIconButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(Res.string.review_queue_close),
                    onClick = { onEvent(SessionsEvent.CloseReview) },
                    modifier = Modifier.testTag("review_close"),
                )
            },
            actions = {
                OcIconButton(
                    icon = Icons.AutoMirrored.Outlined.Undo,
                    contentDescription = stringResource(Res.string.review_queue_undo),
                    onClick = { onEvent(SessionsEvent.ReviewUndo) },
                    enabled = review.canUndo,
                    modifier = Modifier.testTag("review_undo"),
                )
            },
        )
        val progress by animateFloatAsState(review.progress)
        val reviewed = review.queue.size - review.remaining
        val progressLabel = stringResource(Res.string.review_queue_progress, reviewed, review.queue.size)
        LinearProgressIndicator(
            progress = { progress },
            color = c.textAccent,
            trackColor = c.layer02,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OcSpacing.gutter)
                .semantics {
                    contentDescription = progressLabel
                    progressBarRangeInfo = ProgressBarRangeInfo(reviewed.toFloat(), 0f..review.queue.size.coerceAtLeast(1).toFloat())
                    liveRegion = LiveRegionMode.Polite
                }
                .testTag("review_progress"),
        )
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val current = review.current
            if (current == null) {
                ReviewDone(review, onEvent)
            } else {
                CardStack(review, current, state, onEvent, now)
            }
        }
    }
}

/** Which way a card leaves: toward the end of the line (mark read) or its start (later). */
private enum class Exit { End, Start }

@Composable
private fun CardStack(
    review: ReviewState,
    current: String,
    state: SessionsState,
    onEvent: (SessionsEvent) -> Unit,
    now: Long,
) {
    val reason = review.reasons[current] ?: AttentionReason.Unread
    val waiting = reason != AttentionReason.Unread
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    // A new card starts centered; the one that left is gone with its key.
    val offset = remember(current) { Animatable(0f) }
    var leaving by remember(current) { mutableStateOf(false) }
    var widthPx by remember { mutableIntStateOf(1) }
    val endward = if (rtl) -offset.value else offset.value

    fun act(exit: Exit) {
        if (leaving) return
        leaving = true
        val event = when {
            exit == Exit.End && !waiting -> SessionsEvent.ReviewMarkRead(current)
            else -> SessionsEvent.ReviewLater(current)
        }
        // Physical direction: the end is on the left in right-to-left layouts.
        val toward = (if (exit == Exit.End) 1f else -1f) * (if (rtl) -1f else 1f)
        scope.launch {
            offset.animateTo(toward * widthPx * 1.2f, tween(EXIT_MS))
            onEvent(event)
        }
    }

    val settleSpec = OcTheme.motion.settleSpec
    val open = { if (!leaving) onEvent(SessionsEvent.ReviewOpen(current)) }
    val onExit by rememberUpdatedState<(Exit) -> Unit> { act(it) }
    Column(
        Modifier
            .widthIn(max = OcSpacing.contentMaxWidth)
            .fillMaxSize()
            .padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
                // Before the card's content: a code block that scrolls sideways must not take the swipe.
                .pointerInput(current) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val velocity = VelocityTracker()
                        var dragging = false
                        var slop = Offset.Zero
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val delta = change.positionChange()
                            velocity.addPosition(change.uptimeMillis, change.position)
                            if (!dragging) {
                                slop += delta
                                val touchSlop = viewConfiguration.touchSlop
                                when {
                                    abs(slop.x) > touchSlop && abs(slop.x) > abs(slop.y) -> dragging = !leaving
                                    abs(slop.y) > touchSlop -> break
                                }
                                if (!dragging) continue
                            }
                            change.consume()
                            scope.launch { offset.snapTo(offset.value + delta.x) }
                        }
                        if (dragging) {
                            val moved = offset.value
                            val fling = velocity.calculateVelocity().x
                            val flung = abs(fling) > FLING_VELOCITY && sign(fling) == sign(moved)
                            if (abs(moved) > widthPx * SWIPE_SHARE || flung) {
                                onExit(if ((moved > 0) != rtl) Exit.End else Exit.Start)
                            } else {
                                scope.launch { offset.animateTo(0f, settleSpec) }
                            }
                        }
                    }
                },
        ) {
            review.next?.let { next ->
                review.sessions[next]?.let { session ->
                    // The next card peeks under the current one and comes forward as it leaves.
                    val lift = (abs(offset.value) / widthPx).coerceIn(0f, 1f)
                    key(next) {
                        ReviewCard(
                            session = session,
                            reason = review.reasons[next] ?: AttentionReason.Unread,
                            detail = review.details[next],
                            state = state,
                            now = now,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val scale = 0.94f + 0.06f * lift
                                    scaleX = scale
                                    scaleY = scale
                                    translationY = (1f - lift) * 14.dp.toPx()
                                    alpha = 0.6f + 0.4f * lift
                                },
                            hidden = true,
                        )
                    }
                }
            }
            review.sessions[current]?.let { session ->
                val markRead = stringResource(Res.string.review_queue_mark_read)
                val later = stringResource(Res.string.review_queue_later)
                val openLabel = stringResource(if (waiting) Res.string.review_queue_answer else Res.string.review_queue_open)
                key(current) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .absoluteOffset { IntOffset(offset.value.roundToInt(), 0) }
                            .graphicsLayer { rotationZ = (offset.value / widthPx) * MAX_TILT }
                            .semantics {
                                customActions = listOfNotNull(
                                    CustomAccessibilityAction(markRead) { act(Exit.End); true }.takeIf { !waiting },
                                    CustomAccessibilityAction(later) { act(Exit.Start); true },
                                    CustomAccessibilityAction(openLabel) { open(); true },
                                )
                            }
                            .testTag("review_card_$current"),
                    ) {
                        ReviewCard(
                            session = session,
                            reason = reason,
                            detail = review.details[current],
                            state = state,
                            now = now,
                            modifier = Modifier.fillMaxSize(),
                        )
                        SwipeHint(endward / widthPx, waiting)
                    }
                }
            }
        }
        Text(
            stringResource(if (waiting) Res.string.review_queue_swipe_hint_waiting else Res.string.review_queue_swipe_hint),
            style = MaterialTheme.typography.labelSmall,
            color = OcTheme.colors.textFaint,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        ReviewActions(waiting = waiting, enabled = !leaving, onLater = { act(Exit.Start) }, onOpen = open, onMarkRead = { act(Exit.End) })
    }
}

/** What letting go would do, over the card while it is dragged, on the side still in view. */
@Composable
private fun SwipeHint(towardEnd: Float, waiting: Boolean) {
    val c = OcTheme.colors
    val shown = abs(towardEnd).coerceIn(0f, 1f)
    if (shown < 0.02f) return
    val end = towardEnd > 0
    val read = end && !waiting
    Box(
        Modifier
            .fillMaxSize()
            .alpha((shown / SWIPE_SHARE).coerceAtMost(1f))
            .clip(RoundedCornerShape(OcRadius.xl))
            .background((if (read) c.info.bg else c.layer02).copy(alpha = 0.92f))
            .padding(horizontal = OcSpacing.xl),
        contentAlignment = if (end) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            Icon(
                if (read) Icons.Outlined.Drafts else Icons.Outlined.Schedule,
                contentDescription = null,
                tint = if (read) c.info.fg else c.iconBase,
                modifier = Modifier.size(28.dp),
            )
            Text(
                stringResource(if (read) Res.string.review_queue_mark_read else Res.string.review_queue_later),
                style = MaterialTheme.typography.labelLarge,
                color = if (read) c.info.fg else c.textBase,
            )
        }
    }
}

/** Later and the card's main action side by side; Open chat under them for unread cards, so no label is cut. */
@Composable
private fun ReviewActions(waiting: Boolean, enabled: Boolean, onLater: () -> Unit, onOpen: () -> Unit, onMarkRead: () -> Unit) {
    val openLabel = stringResource(if (waiting) Res.string.review_queue_answer else Res.string.review_queue_open)
    val later = @Composable { modifier: Modifier ->
        OcButton(
            text = stringResource(Res.string.review_queue_later),
            onClick = onLater,
            enabled = enabled,
            variant = OcButtonVariant.Secondary,
            leadingIcon = Icons.Outlined.Schedule,
            modifier = modifier.testTag("review_later"),
        )
    }
    val main = @Composable { modifier: Modifier ->
        if (waiting) {
            OcButton(
                text = openLabel,
                onClick = onOpen,
                enabled = enabled,
                leadingIcon = Icons.Outlined.ChatBubbleOutline,
                modifier = modifier.testTag("review_open"),
            )
        } else {
            OcButton(
                text = stringResource(Res.string.review_queue_mark_read),
                onClick = onMarkRead,
                enabled = enabled,
                leadingIcon = Icons.Outlined.Drafts,
                modifier = modifier.testTag("review_mark_read"),
            )
        }
    }
    BoxWithConstraints {
        // Side by side on a phone; one under the other where the list is narrow or the text large.
        val narrow = maxWidth / LocalDensity.current.fontScale < NarrowActions
        Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            if (narrow) {
                main(Modifier.fillMaxWidth())
                later(Modifier.fillMaxWidth())
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                    later(Modifier.weight(1f))
                    main(Modifier.weight(1f))
                }
            }
            if (!waiting) {
                OcButton(
                    text = openLabel,
                    onClick = onOpen,
                    enabled = enabled,
                    variant = OcButtonVariant.Ghost,
                    compact = true,
                    leadingIcon = Icons.Outlined.ChatBubbleOutline,
                    modifier = Modifier.fillMaxWidth().testTag("review_open"),
                )
            }
        }
    }
}

/** Below this width (at the default text size) the review buttons stack. */
private val NarrowActions = 340.dp

@Composable
private fun ReviewCard(
    session: Session,
    reason: AttentionReason,
    detail: ReviewDetail?,
    state: SessionsState,
    now: Long,
    modifier: Modifier = Modifier,
    /** Under the current card: not read out, since only the current card can be acted on. */
    hidden: Boolean = false,
) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.xl)
    val running = session.id in state.running
    Column(
        modifier
            .clip(shape)
            .background(c.layer01)
            .border(1.dp, if (reason == AttentionReason.Unread) c.borderBase else c.warning.border, shape)
            .then(if (hidden) Modifier.clearAndSetSemantics { } else Modifier)
            .verticalScroll(rememberScrollState(), enabled = !hidden)
            .padding(OcSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            ReasonBadge(reason)
            Spacer(Modifier.weight(1f))
            Text(relativeTime(session.updatedAt, now), style = MaterialTheme.typography.labelSmall, color = c.textFaint)
        }
        Text(
            session.displayTitle(),
            style = MaterialTheme.typography.titleMedium,
            color = c.textBase,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            val project = state.projectsById[session.projectId]
            OcProjectAvatar(project?.displayName ?: session.directoryName, icon = state.iconOf(project))
            Text(
                session.directoryName,
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            when {
                running -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    OcPulsingDot(if (reason == AttentionReason.Unread) c.info.fg else c.warning.fg, ring = true)
                    Text(stringResource(Res.string.sessions_running_a11y), style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                }
                session.outcome == SessionOutcome.Failed -> OcBadge(stringResource(Res.string.sessions_failed), c.danger)
                session.outcome == SessionOutcome.Interrupted -> OcBadge(stringResource(Res.string.sessions_interrupted), c.warning)
            }
        }
        when {
            detail == null || detail.loading -> DetailSkeleton()
            else -> {
                detail.permission?.let { PermissionSummary(it, detail.requests) }
                if (detail.permission == null) detail.question?.let { QuestionSummary(it, detail.requests) }
                detail.prompt?.let { prompt ->
                    Labeled(stringResource(Res.string.review_queue_prompt_label)) {
                        Text(prompt, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
                val reply = detail.reply
                if (reply != null) {
                    Labeled(stringResource(Res.string.review_queue_reply_label)) {
                        val cache = rememberMarkdownCache()
                        OcMarkdown(id = "review-${session.id}", content = reply, cache = cache)
                    }
                } else if (detail.prompt == null && detail.permission == null && detail.question == null) {
                    Text(stringResource(Res.string.review_queue_no_preview), style = MaterialTheme.typography.bodySmall, color = c.textFaint)
                }
            }
        }
    }
}

@Composable
private fun ReasonBadge(reason: AttentionReason) {
    val c = OcTheme.colors
    val (label, colors) = when (reason) {
        AttentionReason.Permission -> stringResource(Res.string.sessions_waiting_permission) to c.warning
        AttentionReason.Answer -> stringResource(Res.string.sessions_waiting_answer) to c.warning
        AttentionReason.Unread -> stringResource(Res.string.review_queue_reason_unread) to c.info
    }
    OcBadge(label, colors, Modifier.testTag("review_reason"))
}

@Composable
private fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = OcTheme.colors.textFaint)
        content()
    }
}

/** The request in words, read only: the chat is where it is allowed or rejected. */
@Composable
private fun PermissionSummary(request: PermissionRequest, requests: Int) {
    val c = OcTheme.colors
    RequestBox(Icons.Outlined.Shield, c.warning, stringResource(Res.string.review_queue_permission_label, request.action)) {
        request.resources.take(MAX_RESOURCES).forEach { resource ->
            Text(
                resource,
                style = OcTheme.mono.codeSmall,
                color = c.textBase,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        request.message?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        RequestFooter(stringResource(Res.string.review_queue_permission_hint), requests)
    }
}

/** The question and its choices, read only: answering happens in the chat. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionSummary(form: Form, requests: Int) {
    val c = OcTheme.colors
    val field = form.fields.firstOrNull { it !is FormField.External }
    RequestBox(Icons.AutoMirrored.Outlined.HelpOutline, c.warning, form.title) {
        field?.title?.takeIf { it.isNotBlank() && it != form.title }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.textBase, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        field?.description?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        val options = when (field) {
            is FormField.Text -> field.options
            is FormField.MultiSelect -> field.options
            else -> emptyList()
        }
        if (options.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                options.take(MAX_OPTIONS).forEach { option ->
                    Text(
                        option.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(OcRadius.sm))
                            .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.sm))
                            .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xxs),
                    )
                }
            }
        }
        RequestFooter(stringResource(Res.string.review_queue_question_hint), requests)
    }
}

@Composable
private fun RequestBox(
    icon: ImageVector,
    colors: OcStateColors,
    title: String,
    content: @Composable () -> Unit,
) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.lg)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (c.isDark) c.layer02 else colors.bg)
            .border(1.dp, colors.border, shape)
            .padding(OcSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Icon(icon, contentDescription = null, tint = colors.fg, modifier = Modifier.size(18.dp))
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = c.textBase,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        content()
    }
}

@Composable
private fun RequestFooter(hint: String, requests: Int) {
    val c = OcTheme.colors
    Text(hint, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
    if (requests > 1) {
        Text(
            pluralStringResource(Res.plurals.review_queue_more_requests, requests - 1, requests - 1),
            style = MaterialTheme.typography.labelSmall,
            color = c.textFaint,
        )
    }
}

@Composable
private fun DetailSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        OcSkeleton(Modifier.fillMaxWidth(0.4f).height(10.dp))
        OcSkeleton(Modifier.fillMaxWidth().height(12.dp))
        OcSkeleton(Modifier.fillMaxWidth(0.85f).height(12.dp))
        OcSkeleton(Modifier.fillMaxWidth(0.6f).height(12.dp))
    }
}

/** The end of the review: what was done, the way back to the list and to the cards left for later. */
@Composable
private fun ReviewDone(review: ReviewState, onEvent: (SessionsEvent) -> Unit) {
    val c = OcTheme.colors
    val read = review.count(ReviewAction.Read)
    val later = review.count(ReviewAction.Later)
    val opened = review.count(ReviewAction.Opened)
    Column(
        Modifier
            .fillMaxWidth()
            .widthIn(max = 480.dp)
            .padding(horizontal = OcSpacing.xl, vertical = OcSpacing.xxl)
            .semantics(mergeDescendants = false) { liveRegion = LiveRegionMode.Polite }
            .testTag("review_done"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(OcRadius.lg)).background(c.success.bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.TaskAlt, contentDescription = null, tint = c.success.fg, modifier = Modifier.size(28.dp))
        }
        Text(stringResource(Res.string.review_queue_done_title), style = MaterialTheme.typography.titleMedium, color = c.textBase)
        Text(stringResource(Res.string.review_queue_done_message), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        val summary = listOfNotNull(
            pluralStringResource(Res.plurals.review_queue_done_read, read, read).takeIf { read > 0 },
            pluralStringResource(Res.plurals.review_queue_done_opened, opened, opened).takeIf { opened > 0 },
            pluralStringResource(Res.plurals.review_queue_done_later, later, later).takeIf { later > 0 },
        )
        if (summary.isNotEmpty()) {
            Text(summary.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = c.textMuted, modifier = Modifier.testTag("review_summary"))
        }
        OcButton(
            text = stringResource(Res.string.review_queue_back),
            onClick = { onEvent(SessionsEvent.CloseReview) },
            modifier = Modifier.fillMaxWidth().testTag("review_back"),
        )
        if (later > 0) {
            OcButton(
                text = pluralStringResource(Res.plurals.review_queue_again, later, later),
                onClick = { onEvent(SessionsEvent.ReviewAgain) },
                variant = OcButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth().testTag("review_again"),
            )
        }
    }
}

private const val EXIT_MS = 220
private const val SWIPE_SHARE = 0.3f
private const val FLING_VELOCITY = 1_500f
private const val MAX_TILT = 6f
private const val MAX_RESOURCES = 3
private const val MAX_OPTIONS = 6
