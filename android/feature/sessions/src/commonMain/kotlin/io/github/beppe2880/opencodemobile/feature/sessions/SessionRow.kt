package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndFieldMotion
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.ui.components.LocalTacticalHaptics
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcPulsingDot
import io.github.beppe2880.opencodemobile.core.ui.text.relativeTime
import io.github.beppe2880.opencodemobile.core.ui.text.runningSummary
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_delete
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_failed
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_interrupted
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_muted
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_pin
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_pinned
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_running_a11y
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_select
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_archive
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_short_unarchive
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_unpin
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_unread
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_untitled
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_waiting_answer
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_waiting_permission
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SessionRow(
    session: Session,
    running: Boolean,
    selected: Boolean,
    /** Selection mode: the row toggles its selection instead of opening the chat. */
    selectionMode: Boolean = false,
    /** Selected for a bulk action (only in selection mode). */
    checked: Boolean = false,
    now: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSwipeDelete: () -> Unit,
    /** Settled start-to-end swipe: archive or restore; null keeps that side inert. */
    onSwipeArchive: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** A narrow list (beside the chat): the time moves under the title so the title keeps the width. */
    compact: Boolean = false,
    /** What runs under the session; null when the setting hides running work (only the dot shows). */
    work: RunningWork? = RunningWork(),
    /** Off where the same swipe closes the list (the drawer over a chat); delete stays in the actions. */
    swipeToDelete: Boolean = true,
    /** Pinned to the top of the list: a pin marks the title. */
    pinned: Boolean = false,
    muted: Boolean = false,
    /** Pins or unpins the session, offered to accessibility services; the row actions have it for everyone. */
    onTogglePin: (() -> Unit)? = null,
    /** Running but blocked on the user: a badge replaces "Working" and the dot turns to a warning. */
    waiting: SessionWaiting? = null,
    /** Off when the setting hides unread state: no dot and no unread label. */
    showUnread: Boolean = true,
    /** Marked unread by hand on this device, on top of the server's unread state. */
    markedUnread: Boolean = false,
    /** One-shot entrance on the list's first appearance; the list stops offering it after its first batch. */
    entrance: Boolean = false,
    /** Stagger slot of this row within the entrance, in row steps. */
    entranceOrder: Int = 0,
    /** The row's number in the list; the current session draws it in accent fill. */
    listNumber: Int? = null,
) {
    val c = OcTheme.colors
    val haptics = LocalTacticalHaptics.current
    // Gentle entrance: the first visible batch fades in and rises, staggered by row; skipped
    // entirely under reduce motion.
    val entranceAllowed = entrance && !ReEndTheme.reduceMotion
    val enter = remember { Animatable(if (entranceAllowed) 0f else 1f) }
    LaunchedEffect(entrance) {
        if (enter.value < 1f) {
            delay(entranceOrder * ReEndFieldMotion.STAGGER_ROW.toLong())
            enter.animateTo(1f, tween(durationMillis = ReEndFieldMotion.COME, easing = ReEndEasing.snap))
        }
    }
    val currentOnDelete by rememberUpdatedState(onSwipeDelete)
    val currentOnArchive by rememberUpdatedState(onSwipeArchive)
    // Press hint: a trace bar falls on the leading edge and the row shifts 6dp (200 ms, snap);
    // entirely off under reduce motion.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressHint = pressed && !ReEndTheme.reduceMotion
    val pressTrace by animateFloatAsState(
        targetValue = if (pressHint) 1f else 0f,
        animationSpec = tween(durationMillis = if (ReEndTheme.reduceMotion) 0 else ReEndFieldMotion.ROW, easing = ReEndEasing.snap),
        label = "sessionRowPressTrace",
    )
    val pressShift by animateDpAsState(
        targetValue = if (pressHint) ReEndFieldMotion.ROW_SHIFT_DP.dp else 0.dp,
        animationSpec = tween(durationMillis = if (ReEndTheme.reduceMotion) 0 else ReEndFieldMotion.ROW, easing = ReEndEasing.snap),
        label = "sessionRowPressShift",
    )
    // Current-session trace: a 3dp bar of colors.trace on the leading edge and the row's number
    // tag in accent fill, both drawn behind the row so the layout never changes.
    val reendColors = ReEndTheme.colors
    val currentSession = selected && !selectionMode
    val tagStyle = TextStyle(
        fontFamily = saira(600, 112f),
        fontWeight = FontWeight.SemiBold,
        fontSize = 9.sp,
        fontFeatureSettings = "tnum",
    )
    val textMeasurer = rememberTextMeasurer()
    val tagText = if (currentSession) listNumber?.toString()?.padStart(2, '0') else null
    val tagResult = remember(tagText) { tagText?.let { textMeasurer.measure(AnnotatedString(it), tagStyle) } }
    // Only a settled swipe asks for confirmation (onDismiss reacts to the settled value, so a
    // drag crossing back does not cancel anything), then the row slides back: a cancelled
    // delete leaves it in place and swipeable again.
    val dismissState = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    val selectLabel = stringResource(Res.string.sessions_select)
    val deleteLabel = stringResource(Res.string.sessions_delete)
    val pinLabel = stringResource(if (pinned) Res.string.sessions_unpin else Res.string.sessions_pin)
    val waitingLabel = waiting?.let { stringResource(it.label()) }
    val workLabel = if (work == null) "" else runningSummary(work, running && waiting == null)
    val agentRunning = stringResource(Res.string.sessions_running_a11y)
    val runningLabel = listOfNotNull(
        waitingLabel,
        workLabel.ifEmpty { agentRunning.takeIf { waiting == null } },
    ).joinToString(" · ")
    val unreadLabel = stringResource(Res.string.sessions_unread)
    val showsWork = workLabel.isNotEmpty()
    // A running session shows its activity dot instead, like the desktop app.
    val unread = showUnread && (session.isUnread || markedUnread) && !running
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = onSwipeArchive != null,
        gesturesEnabled = (swipeToDelete || onSwipeArchive != null) && !selectionMode,
        modifier = modifier.graphicsLayer {
            alpha = enter.value
            translationY = (1f - enter.value) * 12.dp.toPx()
        },
        onDismiss = {
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                currentOnArchive?.invoke()
            } else {
                currentOnDelete()
            }
            scope.launch { dismissState.reset() }
        },
        backgroundContent = {
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                // Archive chip: cut corners, ink on chip; red stays reserved for delete.
                Box(
                    modifier = Modifier.fillMaxSize().background(c.bgBase),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CutCornerShape(bottomEnd = 10.dp))
                            .background(reendColors.surface3)
                            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                    ) {
                        val archived = session.archivedAt != null
                        Icon(
                            if (archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                            contentDescription = null,
                            tint = reendColors.foreground,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            stringResource(
                                if (archived) Res.string.sessions_short_unarchive else Res.string.sessions_short_archive,
                            ),
                            style = TextStyle(fontFamily = saira(600, 112f), fontSize = 12.sp, fontFeatureSettings = "tnum"),
                            color = reendColors.foreground,
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize().background(c.danger.bg).padding(horizontal = OcSpacing.xl),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = null, tint = c.danger.fg)
                }
            }
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if ((checked && selectionMode) || (selected && !selectionMode)) c.layer02 else c.bgBase)
                .drawBehind {
                    if (currentSession) {
                        drawRect(reendColors.trace, size = Size(3.dp.toPx(), size.height))
                    }
                    if (pressTrace > 0f) {
                        drawRect(
                            reendColors.trace,
                            size = Size(ReEndFieldMotion.ROW_TRACE_DP.dp.toPx(), size.height * pressTrace),
                        )
                    }
                    val result = tagResult
                    if (result != null) {
                        // The number tag, in accent fill with a cut bottom-end corner, sits inside
                        // the leading gutter; wider numbers may reach a little over the avatar.
                        val tagWidth = result.size.width + 6.dp.toPx()
                        val tagHeight = 15.dp.toPx()
                        val cut = 4.dp.toPx()
                        val left = 3.dp.toPx()
                        val top = (size.height - tagHeight) / 2f
                        val path = Path().apply {
                            moveTo(left, top)
                            lineTo(left + tagWidth, top)
                            lineTo(left + tagWidth, top + tagHeight - cut)
                            lineTo(left + tagWidth - cut, top + tagHeight)
                            lineTo(left, top + tagHeight)
                            close()
                        }
                        drawPath(path, reendColors.primary)
                        drawText(
                            result,
                            color = reendColors.primaryForeground,
                            topLeft = Offset(
                                left + (tagWidth - result.size.width) / 2f,
                                top + (tagHeight - result.size.height) / 2f,
                            ),
                        )
                    }
                }
                .graphicsLayer { translationX = pressShift.toPx() }
                .then(
                    if (selectionMode) {
                        Modifier.selectable(
                            selected = checked,
                            interactionSource = interaction,
                            role = Role.Checkbox,
                            onClick = {
                                haptics.selection()
                                onClick()
                            },
                        )
                    } else {
                        Modifier.combinedClickable(
                            interactionSource = interaction,
                            onClick = {
                                haptics.selection()
                                onClick()
                            },
                            onLongClick = {
                                haptics.longPress()
                                onLongClick()
                            },
                            onLongClickLabel = selectLabel,
                        )
                    },
                )
                .semantics {
                    val states = buildList {
                        if (running || showsWork) add(runningLabel)
                        if (unread) add(unreadLabel)
                    }
                    if (states.isNotEmpty()) stateDescription = states.joinToString(", ")
                    customActions = if (selectionMode) {
                        emptyList()
                    } else {
                        listOfNotNull(
                            onTogglePin?.let { toggle -> CustomAccessibilityAction(pinLabel) { toggle(); true } },
                            CustomAccessibilityAction(selectLabel) { onLongClick(); true },
                            CustomAccessibilityAction(deleteLabel) { onSwipeDelete(); true },
                        )
                    }
                }
                .heightIn(min = 56.dp)
                .padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm)
                .testTag("session_row_${session.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            if (selectionMode) {
                Icon(
                    imageVector = if (checked) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = null,
                    tint = if (checked) c.textAccent else c.iconMuted,
                    modifier = Modifier.size(20.dp).testTag("session_check_${session.id}"),
                )
            } else {
                OcProjectAvatar(session.directoryName)
            }
            Column(modifier = Modifier.weight(1f)) {
                // Record-row typography: the title in Saira 500, fields in tabular Saira.
                val titleStyle = TextStyle(
                    fontFamily = saira(500),
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    lineHeight = 16.sp * 1.5f,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    if (muted) Icon(
                        Icons.Outlined.NotificationsOff, contentDescription = stringResource(Res.string.sessions_muted), tint = c.textFaint,
                        modifier = Modifier.size(16.dp).testTag("session_row_muted_${session.id}"),
                    )
                    if (pinned) {
                        Icon(
                            Icons.Filled.PushPin,
                            contentDescription = stringResource(Res.string.sessions_pinned),
                            tint = c.textFaint,
                            // Follows the title size, font scale included.
                            modifier = Modifier
                                .size(with(LocalDensity.current) { titleStyle.fontSize.toDp() })
                                .testTag("session_row_pin_${session.id}"),
                        )
                    }
                    Text(
                        text = session.displayTitle(),
                        style = titleStyle,
                        color = if (session.title.isBlank()) c.textMuted else c.textBase,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (compact) session.directoryName + " · " + relativeTime(session.updatedAt, now) else session.directoryName,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    OutcomeBadge(session.outcome, running)
                    if (running && waitingLabel != null) {
                        OcBadge(waitingLabel, c.warning, Modifier.testTag("session_waiting_${session.id}"))
                    }
                }
                if (showsWork) {
                    Text(
                        workLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.info.fg,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("session_work_${session.id}"),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!compact) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                    ) {
                        Text(
                            text = relativeTime(session.updatedAt, now),
                            // The time is the row's 字段: tabular Saira.
                            style = TextStyle(
                                fontFamily = saira(400, 112f),
                                fontSize = 13.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = c.textFaint,
                            maxLines = 1,
                        )
                        if (unread) UnreadDot(session.id)
                    }
                } else if (unread) {
                    UnreadDot(session.id)
                }
                if (running) {
                    OcPulsingDot(if (waiting != null) c.warning.fg else c.info.fg, Modifier.testTag("session_running_${session.id}"))
                }
            }
        }
    }
}

/** The unread marker at the row's trailing edge, next to the time. */
@Composable
private fun UnreadDot(sessionId: String) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(OcTheme.colors.info.fg)
            .testTag("session_unread_$sessionId"),
    )
}

@Composable
private fun OutcomeBadge(outcome: SessionOutcome?, running: Boolean) {
    if (running) return
    val c = OcTheme.colors
    when (outcome) {
        SessionOutcome.Failed -> OcBadge(stringResource(Res.string.sessions_failed), c.danger)
        SessionOutcome.Interrupted -> OcBadge(stringResource(Res.string.sessions_interrupted), c.warning)
        else -> Unit
    }
}

private fun SessionWaiting.label(): StringResource = when (this) {
    SessionWaiting.Permission -> Res.string.sessions_waiting_permission
    SessionWaiting.Answer -> Res.string.sessions_waiting_answer
}

/** The session's title, or a placeholder while the server has not named it yet. */
@Composable
internal fun Session.displayTitle(): String = title.ifBlank { stringResource(Res.string.sessions_untitled) }
