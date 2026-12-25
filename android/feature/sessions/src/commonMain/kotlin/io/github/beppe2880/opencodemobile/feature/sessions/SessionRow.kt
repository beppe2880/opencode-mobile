package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcPulsingDot
import io.github.beppe2880.opencodemobile.core.ui.text.relativeTime
import io.github.beppe2880.opencodemobile.core.ui.text.runningSummary
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.isLargeText
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_delete
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_draft
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_draft_preview
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_failed
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_interrupted
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_muted
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_pin
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_pinned
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_running_a11y
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_select
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_unpin
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_unread
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_untitled
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_waiting_answer
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_waiting_permission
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
    /** The unsent message typed in the chat, shown as a "Draft:" line under the session. */
    draft: String? = null,
    /** What runs and waits is as last known, not confirmed: its markers are dimmed. */
    provisional: Boolean = false,
    /** The session's project, also when it works in a worktree; null when it is not known. */
    project: Project? = null,
    /** Off when the setting hides the icons: the avatar is a plain initial. */
    showIcon: Boolean = true,
) {
    // With large text the time and the badges leave the title and the project name no room beside them.
    val largeText = isLargeText()
    val liveAlpha = if (provisional) PROVISIONAL_ALPHA else 1f
    val c = OcTheme.colors
    val currentOnDelete by rememberUpdatedState(onSwipeDelete)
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
    val draftLabel = stringResource(Res.string.sessions_draft)
    val draftLine = draft?.let { draftPreview(it) }?.takeIf { it.isNotEmpty() }
    val showsWork = workLabel.isNotEmpty()
    // A running session shows its activity dot instead, like the desktop app.
    val unread = showUnread && (session.isUnread || markedUnread) && !running
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        gesturesEnabled = swipeToDelete && !selectionMode,
        modifier = modifier,
        onDismiss = {
            currentOnDelete()
            scope.launch { dismissState.reset() }
        },
        backgroundContent = {
            Box(
                modifier = Modifier.fillMaxSize().background(c.danger.bg).padding(horizontal = OcSpacing.xl),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = c.danger.fg)
            }
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if ((checked && selectionMode) || (selected && !selectionMode)) c.layer02 else c.bgBase)
                .then(
                    if (selectionMode) {
                        Modifier.selectable(selected = checked, role = Role.Checkbox, onClick = onClick)
                    } else {
                        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = selectLabel)
                    },
                )
                .semantics {
                    val states = buildList {
                        if (running || showsWork) add(runningLabel)
                        if (unread) add(unreadLabel)
                        if (draftLine != null) add(draftLabel)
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
                OcProjectAvatar(project?.displayName ?: session.directoryName, icon = project?.icon?.takeIf { showIcon })
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    if (muted) Icon(
                        Icons.Outlined.NotificationsOff, contentDescription = stringResource(Res.string.sessions_muted), tint = c.textFaint,
                        modifier = Modifier.size(16.dp).testTag("session_row_muted_${session.id}"),
                    )
                    if (pinned) {
                        val titleStyle = MaterialTheme.typography.bodyMedium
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
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (session.title.isBlank()) c.textMuted else c.textBase,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val projectName = @Composable { nameModifier: Modifier ->
                    Text(
                        text = if (compact && !largeText) session.directoryName + " · " + relativeTime(session.updatedAt, now) else session.directoryName,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = nameModifier,
                    )
                }
                val badges = @Composable {
                    OutcomeBadge(session.outcome, running)
                    if (running && waitingLabel != null) {
                        OcBadge(waitingLabel, c.warning, Modifier.alpha(liveAlpha).testTag("session_waiting_${session.id}"))
                    }
                }
                if (largeText) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(OcSpacing.xxs)) {
                        projectName(Modifier)
                        Text(
                            text = relativeTime(session.updatedAt, now),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textFaint,
                            maxLines = 1,
                        )
                        badges()
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        projectName(Modifier.weight(1f, fill = false))
                        badges()
                    }
                }
                if (draftLine != null) DraftLine(draftLine, Modifier.testTag("session_row_draft_${session.id}"))
                if (showsWork) {
                    Text(
                        workLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.info.fg,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alpha(liveAlpha).testTag("session_work_${session.id}"),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!compact && !largeText) {
                    Text(
                        text = relativeTime(session.updatedAt, now),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textFaint,
                        maxLines = 1,
                    )
                }
                // One marker under the time, in the same place: a ring while running, a dot when
                // unread. The shapes read apart without motion or color; the unread dot follows
                // once the work ends.
                Box(Modifier.size(MarkerSize), contentAlignment = Alignment.Center) {
                    if (running) {
                        OcPulsingDot(
                            if (waiting != null) c.warning.fg else c.info.fg,
                            Modifier.alpha(liveAlpha).testTag("session_running_${session.id}"),
                            size = MarkerSize,
                            ring = true,
                        )
                    } else if (unread) {
                        UnreadDot(session.id)
                    }
                }
            }
        }
    }
}

/** How much of the running markers shows while they are only as last known. */
private const val PROVISIONAL_ALPHA = 0.5f

/** Stands in for the text in sessions_draft_preview, so the "Draft:" part can be styled. */
private const val DRAFT_SLOT = "\u0000"

/** "Draft: " in bold, then the start of the unsent message, all in the warning color: apart from the blue of running work. */
@Composable
private fun DraftLine(text: String, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val (before, after) = stringResource(Res.string.sessions_draft_preview, DRAFT_SLOT).split(DRAFT_SLOT, limit = 2)
        .let { it.first() to it.getOrElse(1) { "" } }
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(before) }
            append(text)
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(after) }
        },
        style = MaterialTheme.typography.bodySmall,
        color = c.warning.fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** The draft on one line: line breaks and runs of spaces become single spaces. */
internal fun draftPreview(draft: String): String = draft.trim().split(Regex("\\s+")).joinToString(" ")

private val MarkerSize = 10.dp

/** The unread marker at the row's trailing edge, under the time. */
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
