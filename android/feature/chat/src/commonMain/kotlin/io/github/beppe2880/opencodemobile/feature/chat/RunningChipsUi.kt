package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.ui.components.LocalEditMode
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcConfirmDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcErrorState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.editable
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_close
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_running
import io.github.beppe2880.opencodemobile.core.ui.selection.OcSelectionContainer
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_agent_untitled
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_agent_waiting
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_chip_agents
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_chip_agents_description
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_chip_shells
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_chip_shells_description
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_copy_command
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_empty
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_error
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_list_agents
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_list_shells
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_no_output
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_open
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_open_agent_description
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_open_session
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_open_shell_description
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_open_subagent
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_refresh
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_share
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_status_ended
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_status_exited
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_status_finished
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_status_running
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_agent_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_agent_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_agents_label
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_all
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_all_agents_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_all_agents_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_all_commands_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_all_commands_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_everything_description
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_everything_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_everything_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_shell
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_shells_label
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_short_agents
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_short_all
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_short_shells
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_subagent
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_unassigned
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_unassigned_count
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_unassigned_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_stop
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/*
 * Running work above the composer (setting): one chip per kind that runs, its list in a popover
 * anchored above the composer, and one item in a sheet with its live output and Stop.
 * With chips disabled, the header opens the same list in a sheet.
 */

/** How much of the chips shows while what runs is only as last known. */
private const val PROVISIONAL_ALPHA = 0.5f

/** The chips, left aligned; the popover of the open list is anchored above them. */
@Composable
internal fun RunningChipsBar(state: ChatState, onEvent: (ChatEvent) -> Unit, modifier: Modifier = Modifier) {
    val chips = state.runningChipList
    if (chips.isEmpty()) return
    var anchorWidth by remember { mutableIntStateOf(0) }
    Box(
        modifier
            .fillMaxWidth()
            .alpha(if (state.workProvisional) PROVISIONAL_ALPHA else 1f)
            .editable(SettingsPart.PendingCards, LocalEditMode.current)
            .onSizeChanged { anchorWidth = it.width },
    ) {
        FittingChipRow(chips, compact = state.compactRunningChips, onClick = runningListOpener(onEvent))
        RunningListPopup(state, onEvent, anchorWidth)
    }
}

/**
 * The chips in the transcript toolbar, in the room the toolbar leaves them: compact or worded as the
 * setting asks, worded ones all turning compact together when they do not fit, each with a full
 * touch target. Their list opens in the same popover, which the toolbar anchors above its whole
 * width with [RunningListPopup].
 */
@Composable
internal fun RunningChipsInToolbar(
    state: ChatState,
    onEvent: (ChatEvent) -> Unit,
    modifier: Modifier = Modifier,
    reserve: Dp = 0.dp,
    rowWidth: Dp? = null,
) {
    val chips = state.runningChipList
    if (chips.isEmpty()) return
    Box(modifier.alpha(if (state.workProvisional) PROVISIONAL_ALPHA else 1f)) {
        FittingChipRow(
            chips,
            compact = state.compactRunningChips,
            touchTarget = true,
            reserve = reserve,
            rowWidth = rowWidth,
            onClick = runningListOpener(onEvent),
        )
    }
}

/**
 * The chips on one row, compact or with words as [chipsWorded] decides from the setting ([compact])
 * and the room left once [reserve] (what may show beside them in another state) is taken: a narrow
 * window or large text never wraps them onto a second row, and they keep one look while scrolling.
 * Compact ones that still do not fit (very large text) scroll rather than being cut.
 */
@Composable
private fun FittingChipRow(
    chips: List<RunningChip>,
    compact: Boolean,
    touchTarget: Boolean = false,
    reserve: Dp = 0.dp,
    /** The whole row the chips sit in; null when they have it all. */
    rowWidth: Dp? = null,
    onClick: (RunningGroup) -> Unit,
) {
    val compactRow: @Composable () -> Unit = {
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            RunningChipRow(chips, compact = true, touchTarget = touchTarget, onClick = onClick)
        }
    }
    // Measure the labels, not a second row of buttons that remains in the accessibility tree.
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium
    val labels = chips.map { runningChipLabel(it) }
    BoxWithConstraints {
        val needed = with(LocalDensity.current) {
            val gap = OcSpacing.sm.roundToPx()
            val chrome = OcSpacing.md.roundToPx() * 2 + gap + 8.dp.roundToPx() // padding, gap and RunningDots
            labels.sumOf { measurer.measure(it, style, maxLines = 1).size.width + chrome } + gap * (labels.size - 1)
        }
        if (chipsWorded(compact, rowWidth ?: maxWidth, maxWidth, with(LocalDensity.current) { needed.toDp() }, reserve)) {
            RunningChipRow(chips, touchTarget = touchTarget, onClick = onClick)
        } else {
            compactRow()
        }
    }
}

@Composable
private fun runningChipLabel(chip: RunningChip): String {
    val resource = when {
        chip.unassigned -> Res.plurals.chat_running_unassigned_count
        chip.group == RunningGroup.Commands -> Res.plurals.chat_running_chip_shells
        else -> Res.plurals.chat_running_chip_agents
    }
    return pluralStringResource(resource, chip.count, chip.count)
}

/** The chips that show with the settings: none when the setting is off or nothing runs. */
internal val ChatState.runningChipList: List<RunningChip> get() = displayCounts.chips(runningChips)

@Composable
private fun runningListOpener(onEvent: (ChatEvent) -> Unit): (RunningGroup) -> Unit {
    val focus = LocalFocusManager.current
    return { group ->
        // The keyboard would cover the list (and on iOS fight the sheet): it closes first.
        focus.clearFocus()
        onEvent(ChatEvent.ShowRunningList(group))
    }
}

/**
 * The list of a chip, open in a popover above the layout this is placed in, as wide as it
 * ([anchorWidth] pixels): the chips' row, or the whole transcript toolbar.
 */
@Composable
internal fun RunningListPopup(state: ChatState, onEvent: (ChatEvent) -> Unit, anchorWidth: Int) {
    val panel = state.runningPanel
    if (panel == null || panel.item != null) return
    val gap = with(LocalDensity.current) { OcSpacing.xs.roundToPx() }
    // A Stop's confirmation shows over the list: touching it must not close the list.
    val confirming = state.confirmingStop != null || state.confirmingStopAgent != null || state.confirmingStopAll != null
    Popup(
        popupPositionProvider = remember(gap) { AboveAnchor(gap) },
        onDismissRequest = { onEvent(ChatEvent.ShowRunningList(null)) },
        properties = PopupProperties(focusable = !confirming, dismissOnBackPress = !confirming, dismissOnClickOutside = !confirming),
    ) {
        RunningListPopover(
            state = state,
            group = panel.group,
            width = with(LocalDensity.current) { anchorWidth.toDp() },
            onEvent = onEvent,
        )
    }
}

/**
 * The chips alone, also drawn by the Settings preview. [compact] ones show an icon and the count,
 * all as wide as each other at the height of the worded ones; [touchTarget] gives each a full touch
 * target where the row is that tall anyway (the transcript toolbar).
 */
@Composable
internal fun RunningChipRow(chips: List<RunningChip>, compact: Boolean = false, touchTarget: Boolean = false, onClick: (RunningGroup) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(if (compact) OcSpacing.xs else OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEach { chip -> RunningChipView(chip, compact, touchTarget, onClick = { onClick(chip.group) }) }
    }
}

/** The width of every compact chip, so a shell and an agent chip look alike whatever their counts. */
internal val COMPACT_CHIP_WIDTH = 48.dp

@Composable
private fun RunningChipView(chip: RunningChip, compact: Boolean, touchTarget: Boolean, onClick: () -> Unit) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(percent = 50)
    val label = runningChipLabel(chip)
    val (description, tag) = when {
        chip.unassigned -> label to "running_chip_unassigned"
        chip.group == RunningGroup.Commands ->
            pluralStringResource(Res.plurals.chat_running_chip_shells_description, chip.count, chip.count) to "running_chip_shells"
        else -> pluralStringResource(Res.plurals.chat_running_chip_agents_description, chip.count, chip.count) to "running_chip_agents"
    }
    Row(
        modifier = Modifier
            // A full touch target within the toolbar's height.
            .then(if (touchTarget) Modifier.minimumInteractiveComponentSize() else Modifier)
            .then(if (compact) Modifier.widthIn(min = COMPACT_CHIP_WIDTH) else Modifier)
            .heightIn(min = 32.dp)
            .clip(shape)
            .background(c.layer01, shape)
            .border(BorderStroke(1.dp, c.borderBase), shape)
            .testTag(tag)
            .semantics { contentDescription = description }
            .clickable(
                onClickLabel = stringResource(if (chip.unassigned) Res.string.chat_running_unassigned else chip.group.listTitle),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = if (compact) OcSpacing.xs else OcSpacing.md, vertical = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (compact) Arrangement.spacedBy(OcSpacing.xs, Alignment.CenterHorizontally) else Arrangement.spacedBy(OcSpacing.sm),
    ) {
        if (compact) {
            // The icons of the header's counts: a robot for subagents, a terminal for shells.
            Icon(
                if (chip.group == RunningGroup.Agents) Icons.Outlined.SmartToy else Icons.Outlined.Terminal,
                contentDescription = null,
                tint = c.iconBase,
                modifier = Modifier.size(16.dp),
            )
            Text(
                formatInteger(chip.count.toLong()),
                style = MaterialTheme.typography.labelMedium,
                color = c.textBase,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics { },
            )
        } else {
            RunningDots(c.textMuted)
            // Read as the description above, not twice.
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.textBase, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}

private val RunningGroup.listTitle: StringResource
    get() = when (this) {
        RunningGroup.Commands -> Res.string.chat_running_list_shells
        RunningGroup.Agents -> Res.string.chat_running_list_agents
    }

private val RunningGroup.tagName: String
    get() = when (this) {
        RunningGroup.Commands -> "shells"
        RunningGroup.Agents -> "agents"
    }

/** Above the anchor (the chips), at its start edge, kept inside the window. */
private class AboveAnchor(private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.left else anchorBounds.right - popupContentSize.width
        val y = anchorBounds.top - popupContentSize.height - gap
        return IntOffset(
            x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            y.coerceAtLeast(0),
        )
    }
}

/**
 * Everything that runs in separate sections (Agents, Shells: own heading and rows, a divider
 * between them), the tapped [group] first; each row opens its
 * item's sheet, its Open the subagent's session (or the shell's sheet); the Stops at the end.
 */
@Composable
private fun RunningListPopover(state: ChatState, group: RunningGroup, width: Dp, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.xl)
    Column(
        Modifier
            .then(if (width > 0.dp) Modifier.width(width) else Modifier.fillMaxWidth())
            .clip(shape)
            .background(c.bgBase, shape)
            .border(BorderStroke(1.dp, c.borderBase), shape)
            .exposeTestTags()
            .testTag("running_popover_${group.tagName}")
            .padding(vertical = OcSpacing.sm),
    ) {
        RunningList(state, group, onEvent, listModifier = Modifier.heightIn(max = 320.dp))
    }
}

@Composable
internal fun RunningListSheet(state: ChatState, onEvent: (ChatEvent) -> Unit) {
    OcBottomSheet(onDismiss = { onEvent(ChatEvent.RunningSheet(false)) }, testTag = "chat_running_sheet") {
        RunningList(
            state,
            RunningGroup.Agents,
            onEvent,
            listModifier = Modifier.heightIn(max = 400.dp),
            modifier = Modifier.padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            showHeader = true,
        )
    }
}

/** The sections scroll; the Stops stay pinned below them, Unassigned commands included. */
@Composable
private fun RunningList(
    state: ChatState,
    group: RunningGroup,
    onEvent: (ChatEvent) -> Unit,
    listModifier: Modifier,
    modifier: Modifier = Modifier,
    showHeader: Boolean = false,
) {
    Column(modifier.fillMaxWidth()) {
        RunningSections(state, group, onEvent, listModifier, showHeader)
        RunningStops(state, onEvent)
    }
}

@Composable
private fun RunningSections(
    state: ChatState,
    group: RunningGroup,
    onEvent: (ChatEvent) -> Unit,
    modifier: Modifier,
    showHeader: Boolean,
) {
    val c = OcTheme.colors
    val now = rememberNow()
    val groups = state.work.listGroups(group)
    LazyColumn(modifier.fillMaxWidth()) {
        if (showHeader) item(key = "header") {
            Row(Modifier.padding(horizontal = OcSpacing.lg), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(UiRes.string.oc_running), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (state.workLoading) OcSpinner()
                OcIconButton(
                    Icons.Outlined.Refresh,
                    contentDescription = stringResource(Res.string.chat_running_refresh),
                    onClick = { onEvent(ChatEvent.RefreshRunning) },
                    modifier = Modifier.testTag("chat_running_refresh"),
                )
            }
        }
        state.workError?.let { error ->
            item(key = "error") {
                Box(Modifier.padding(OcSpacing.lg)) {
                    OcErrorState(
                        title = stringResource(Res.string.chat_running_error),
                        message = error.resolve(),
                        onRetry = { onEvent(ChatEvent.RefreshRunning) },
                        retryTestTag = "chat_running_retry",
                    )
                }
            }
        }
        if (!state.workLoading && state.workError == null && groups.isEmpty() && state.unassignedCommands.isEmpty()) {
            item(key = "empty") {
                Text(stringResource(Res.string.chat_running_empty), color = c.textMuted, modifier = Modifier.padding(OcSpacing.lg))
            }
        }
        groups.forEachIndexed { index, section ->
            item(key = "section:${section.name}") {
                RunningSectionTitle(section.listTitle, section.tagName, divider = index > 0)
            }
            items(state.work.entries(section), key = { "${section.name}:${it.id}" }) { entry ->
                RunningListRow(entry, state, now, onEvent)
            }
        }
        if (state.unassignedCommands.isNotEmpty()) {
            item(key = "section:unassigned") {
                RunningSectionTitle(Res.string.chat_running_unassigned, "unassigned", divider = groups.isNotEmpty())
                Text(
                    stringResource(Res.string.chat_running_unassigned_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    modifier = Modifier.padding(horizontal = OcSpacing.lg),
                )
            }
            items(state.unassignedCommands.shellEntries(), key = { "unassigned:${it.id}" }) { entry ->
                RunningListRow(entry, state, now, onEvent)
            }
        }
    }
}

@Composable
private fun RunningSectionTitle(title: StringResource, tag: String, divider: Boolean) {
    Column(Modifier.testTag("running_section_$tag")) {
        if (divider) OcDivider(Modifier.padding(vertical = OcSpacing.xs))
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = OcTheme.colors.textBase,
            modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs).semantics { heading() },
        )
    }
}

@Composable
private fun RunningListRow(entry: RunningEntry, state: ChatState, now: Long, onEvent: (ChatEvent) -> Unit) {
    val showItem = { onEvent(ChatEvent.ShowRunningItem(entry.group, entry.id)) }
    RunningRow(
        entry,
        state,
        now,
        onClick = showItem,
        onOpen = if (entry.group == RunningGroup.Agents) ({ onEvent(ChatEvent.OpenSession(entry.id)) }) else showItem,
    )
}

@Composable
private fun RunningRow(entry: RunningEntry, state: ChatState, now: Long, onClick: () -> Unit, onOpen: () -> Unit) {
    val c = OcTheme.colors
    val shell = entry.group == RunningGroup.Commands
    val label = entryLabel(entry)
    val openDescription = stringResource(
        if (shell) Res.string.chat_running_open_shell_description else Res.string.chat_running_open_agent_description,
        label,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("running_row_${entry.id}")
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        RunningDots(c.textMuted)
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = if (shell) OcTheme.mono.code else MaterialTheme.typography.bodyMedium,
                color = c.textBase,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            val waiting = if (entry.waiting) stringResource(Res.string.chat_running_agent_waiting) else null
            listOfNotNull(entry.agent, waiting).takeIf { it.isNotEmpty() }?.let {
                Text(
                    it.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        runningElapsedMs(entry, null, now, state.clockOffsetMs)?.let {
            Text(formatElapsedClock(it), style = OcTheme.mono.label, color = c.textMuted, maxLines = 1)
        }
        OcButton(
            text = stringResource(Res.string.chat_running_open),
            onClick = onOpen,
            variant = OcButtonVariant.Ghost,
            compact = true,
            modifier = Modifier.testTag("running_open_${entry.id}").semantics { contentDescription = openDescription },
        )
    }
}

/**
 * The footer's Stops ([runningStops]) on one row, pinned below the list. Alone, a Stop keeps its
 * full label at the end; Stop all and the groups' Stops share the row equally with short labels,
 * each still read in full by TalkBack. The pressed one shows a spinner while it stops.
 */
@Composable
private fun RunningStops(state: ChatState, onEvent: (ChatEvent) -> Unit) {
    val stops = runningStops(state.work)
    if (stops.isEmpty()) return
    // Without it, Stop all stopping everything would also spin the groups' Stops.
    var pressed by remember { mutableStateOf<String?>(null) }
    val shared = stops.size > 1
    OcDivider(Modifier.padding(top = OcSpacing.xs))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        stops.forEach { stop ->
            val tag = when (stop) {
                is RunningStop.One -> "running_stop"
                RunningStop.All -> "running_stop_all"
                is RunningStop.Group -> when (stop.group) {
                    RunningGroup.Agents -> "running_stop_agents"
                    RunningGroup.Commands -> "running_stop_shells"
                }
            }
            val full = when (stop) {
                is RunningStop.One -> stringResource(Res.string.chat_stop)
                RunningStop.All -> stringResource(Res.string.chat_running_stop_all)
                is RunningStop.Group -> stringResource(
                    when (stop.group) {
                        RunningGroup.Agents -> if (stop.count == 1) Res.string.chat_running_stop_subagent else Res.string.chat_running_stop_agents_label
                        RunningGroup.Commands -> if (stop.count == 1) Res.string.chat_running_stop_shell else Res.string.chat_running_stop_shells_label
                    },
                )
            }
            val short = when (stop) {
                is RunningStop.One -> full
                RunningStop.All -> stringResource(Res.string.chat_running_stop_short_all)
                is RunningStop.Group -> stringResource(
                    when (stop.group) {
                        RunningGroup.Agents -> Res.string.chat_running_stop_short_agents
                        RunningGroup.Commands -> Res.string.chat_running_stop_short_shells
                    },
                )
            }
            val description = if (stop == RunningStop.All) stringResource(Res.string.chat_running_stop_everything_description) else full
            val stopping = stop.stopping(state)
            RunningStopButton(
                text = if (shared) short else full,
                description = description,
                stopping = stopping,
                spinner = stopping && (pressed == null || pressed == tag),
                onClick = {
                    pressed = tag
                    onEvent(stop.event)
                },
                modifier = Modifier.testTag(tag).then(if (shared) Modifier.weight(1f) else Modifier),
            )
        }
    }
}

/**
 * A compact destructive pill: stop icon and label on a light danger fill, disabled while
 * [stopping]; [spinner] replaces its content. TalkBack reads [description].
 */
@Composable
private fun RunningStopButton(
    text: String,
    stopping: Boolean,
    spinner: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String = text,
) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(percent = 50)
    val color = if (stopping) c.textFaint else c.danger.fg
    Row(
        modifier = modifier
            .heightIn(min = 32.dp)
            .clip(shape)
            .background(if (stopping) c.layer02 else c.danger.bg, shape)
            .semantics { contentDescription = description }
            .clickable(enabled = !stopping, role = Role.Button, onClick = onClick)
            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (spinner) {
            OcSpinner(color = c.danger.fg)
        } else {
            Icon(Icons.Outlined.StopCircle, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

@Composable
private fun entryLabel(entry: RunningEntry): String =
    entry.label.ifBlank { entry.agent ?: stringResource(Res.string.chat_running_agent_untitled) }

/**
 * One running item: the command (copy, share, open the subagent that started it) or subagent (open its session) in the header, the
 * live output that follows the end while scrolled there, and how long it runs with its Stop.
 */
@Composable
internal fun RunningItemSheet(
    state: ChatState,
    panel: RunningPanel,
    item: RunningEntry,
    onEvent: (ChatEvent) -> Unit,
    onCopy: (String) -> Unit,
    onShare: ((String) -> Unit)?,
) {
    val c = OcTheme.colors
    val now = rememberNow()
    val shell = item.group == RunningGroup.Commands
    val label = entryLabel(item)
    OcBottomSheet(onDismiss = { onEvent(ChatEvent.CloseRunningItem) }, testTag = "running_item_sheet") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // As tall as its content, up to 85% of the screen: the footer always shows.
                .layout { measurable, constraints ->
                    val max = if (constraints.hasBoundedHeight) (constraints.maxHeight * 0.85f).toInt() else constraints.maxHeight
                    val placeable = measurable.measure(constraints.copy(maxHeight = max.coerceAtLeast(constraints.minHeight)))
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }
                .padding(
                    PaddingValues(
                        start = OcSpacing.sm,
                        end = OcSpacing.sm,
                        bottom = OcSpacing.md + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    ),
                ),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OcIconButton(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(UiRes.string.oc_close),
                    onClick = { onEvent(ChatEvent.CloseRunningItem) },
                    modifier = Modifier.testTag("running_item_close"),
                )
                Text(
                    label,
                    style = if (shell) OcTheme.mono.code else MaterialTheme.typography.titleSmall,
                    color = c.textBase,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (shell) {
                    item.subagent?.let { subagent ->
                        OcIconButton(
                            Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = stringResource(Res.string.chat_running_open_subagent),
                            onClick = { onEvent(ChatEvent.OpenSession(subagent)) },
                            modifier = Modifier.testTag("running_item_open_subagent"),
                        )
                    }
                    OcIconButton(
                        Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(Res.string.chat_running_copy_command),
                        onClick = { onCopy(item.label) },
                        modifier = Modifier.testTag("running_item_copy"),
                    )
                    if (onShare != null) {
                        OcIconButton(
                            Icons.Outlined.Share,
                            contentDescription = stringResource(Res.string.chat_running_share),
                            onClick = { onShare(item.label) },
                            modifier = Modifier.testTag("running_item_share"),
                        )
                    }
                } else {
                    OcIconButton(
                        Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = stringResource(Res.string.chat_running_open_session),
                        onClick = { onEvent(ChatEvent.OpenSession(item.id)) },
                        modifier = Modifier.testTag("running_item_open"),
                    )
                }
            }
            Box(Modifier.weight(1f, fill = false).padding(horizontal = OcSpacing.sm)) {
                if (shell) {
                    ShellOutput(state.workOutput[item.id], state.workOutputErrors[item.id]?.resolve())
                } else {
                    AgentActivity(item, onOpen = { onEvent(ChatEvent.OpenSession(item.id)) })
                }
            }
            ItemFooter(state, panel, item, now, onEvent)
        }
    }
}

/** Monospace and selectable; follows new output while scrolled to the end. */
@Composable
private fun ShellOutput(output: String?, error: String?) {
    val c = OcTheme.colors
    val scroll = rememberScrollState()
    var follow by remember { mutableStateOf(true) }
    val slop = with(LocalDensity.current) { 8.dp.roundToPx() }
    LaunchedEffect(scroll) {
        // Only the user's scrolling decides; scrolling to the end by code keeps following.
        snapshotFlow { Triple(scroll.isScrollInProgress, scroll.value, scroll.maxValue) }.collect { (moving, value, max) ->
            if (moving) follow = value >= max - slop
        }
    }
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.maxValue }.collect { if (follow) scroll.scrollTo(it) }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp)
            .clip(RoundedCornerShape(OcRadius.lg))
            .background(c.layer01)
            .verticalScroll(scroll)
            .padding(OcSpacing.md)
            .testTag("running_item_output"),
    ) {
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.danger.fg) }
        val text = output?.takeIf { it.isNotEmpty() }
        if (text == null) {
            Text(stringResource(Res.string.chat_running_no_output), style = OcTheme.code.codeSmall, color = c.textMuted)
        } else {
            OcSelectionContainer { Text(text, style = OcTheme.code.codeSmall, color = c.textBase) }
        }
    }
}

/** What the running list knows of a subagent: its task and agent, and its session to follow it. */
@Composable
private fun AgentActivity(item: RunningEntry, onOpen: () -> Unit) {
    val c = OcTheme.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        Text(entryLabel(item), style = MaterialTheme.typography.bodyMedium, color = c.textBase)
        item.agent?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = c.textMuted) }
        if (item.waiting) {
            Text(
                stringResource(Res.string.chat_running_agent_waiting),
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.testTag("running_item_waiting"),
            )
        }
        OcButton(
            text = stringResource(Res.string.chat_running_open_session),
            onClick = onOpen,
            variant = OcButtonVariant.Secondary,
            compact = true,
            modifier = Modifier.testTag("running_item_open_session"),
        )
    }
}

/** "Running · 5:59" and Stop; once ended "Exited · 6:12" (shells) or "Finished · 6:12" (subagents). */
@Composable
private fun ItemFooter(state: ChatState, panel: RunningPanel, item: RunningEntry, now: Long, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    val shell = item.group == RunningGroup.Commands
    val ended = panel.endedAt != null
    val elapsed = runningElapsedMs(item, panel.endedAt, now, state.clockOffsetMs)?.let(::formatElapsedClock)
    val status = when {
        !ended -> elapsed?.let { stringResource(Res.string.chat_running_status_running, it) } ?: stringResource(UiRes.string.oc_running)
        elapsed == null -> stringResource(Res.string.chat_running_status_ended)
        shell -> stringResource(Res.string.chat_running_status_exited, elapsed)
        else -> stringResource(Res.string.chat_running_status_finished, elapsed)
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        if (!ended) RunningDots(c.textMuted)
        Text(status, style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.testTag("running_item_status"))
        Spacer(Modifier.weight(1f))
        if (!ended) {
            val stopping = if (shell) item.id in state.stoppingCommands else item.id in state.stoppingAgents
            RunningStopButton(
                text = stringResource(if (shell) Res.string.chat_running_stop_shell else Res.string.chat_running_stop_subagent),
                stopping = stopping,
                spinner = stopping,
                onClick = { onEvent(if (shell) ChatEvent.StopCommand(item.id) else ChatEvent.StopAgent(item.id)) },
                modifier = Modifier.testTag("running_item_stop"),
            )
        }
    }
}

/**
 * Six dots of a braille cell lighting up in turn around its edge, like the TUI's spinner; still
 * when the system asks for less motion. Decorative: the text beside it says what runs.
 */
@Composable
internal fun RunningDots(color: Color, modifier: Modifier = Modifier, height: Dp = 12.dp) {
    val reduced = rememberReducedMotion()
    val frame: State<Float> = if (reduced) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "runningDots").animateFloat(
            initialValue = 0f,
            targetValue = DOT_ORDER.size.toFloat(),
            animationSpec = infiniteRepeatable(tween(DOTS_CYCLE_MS, easing = LinearEasing)),
            label = "runningDotsFrame",
        )
    }
    Canvas(modifier.size(width = height * 2 / 3, height = height).clearAndSetSemantics { }) {
        val cellW = size.width / 2
        val cellH = size.height / 3
        val radius = minOf(cellW, cellH) * 0.34f
        val head = frame.value.toInt() % DOT_ORDER.size
        DOT_ORDER.forEachIndexed { i, (col, row) ->
            val alpha = if (reduced) {
                0.8f
            } else {
                when ((head - i + DOT_ORDER.size) % DOT_ORDER.size) {
                    0 -> 1f
                    1 -> 0.7f
                    2 -> 0.45f
                    else -> 0.2f
                }
            }
            drawCircle(color, radius, Offset(cellW * (col + 0.5f), cellH * (row + 0.5f)), alpha = alpha)
        }
    }
}

/** Column and row of each dot, clockwise from the top left. */
private val DOT_ORDER = listOf(0 to 0, 1 to 0, 1 to 1, 1 to 2, 0 to 2, 0 to 1)
private const val DOTS_CYCLE_MS = 900

/** The device clock, ticking every second for live elapsed times. */
@Composable
internal fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = Clock.System.now().toEpochMilliseconds()
        }
    }
    return now
}

/** The confirmations of every Stop of running work. */
@Composable
internal fun RunningStopDialogs(state: ChatState, onEvent: (ChatEvent) -> Unit) {
    state.confirmingStop?.let { id ->
        val command = (state.work.commands + state.unassignedCommands).firstOrNull { it.id == id }?.command.orEmpty()
        OcConfirmDialog(
            title = stringResource(Res.string.chat_running_stop_title),
            text = stringResource(Res.string.chat_running_stop_message, command),
            confirmLabel = stringResource(Res.string.chat_stop),
            onConfirm = { onEvent(ChatEvent.ConfirmStopCommand) },
            onDismiss = { onEvent(ChatEvent.DismissStopCommand) },
            destructive = true,
            testTagPrefix = "running_stop",
        )
    }
    state.confirmingStopAgent?.let { id ->
        val title = state.work.agents.firstOrNull { it.session.id == id }?.session?.title.orEmpty()
        OcConfirmDialog(
            title = stringResource(Res.string.chat_running_stop_agent_title),
            text = stringResource(Res.string.chat_running_stop_agent_message, title),
            confirmLabel = stringResource(Res.string.chat_stop),
            onConfirm = { onEvent(ChatEvent.ConfirmStopAgent) },
            onDismiss = { onEvent(ChatEvent.DismissStopAgent) },
            destructive = true,
            testTagPrefix = "running_stop_agent",
        )
    }
    state.confirmingStopAll?.let { target ->
        val (title, message, tagPrefix) = when (target) {
            StopAllTarget.Everything -> Triple(
                stringResource(Res.string.chat_running_stop_everything_title),
                stringResource(Res.string.chat_running_stop_everything_message),
                "running_stop_everything",
            )
            is StopAllTarget.Group -> when (target.group) {
                RunningGroup.Agents -> Triple(
                    pluralStringResource(Res.plurals.chat_running_stop_all_agents_title, state.work.agents.size, state.work.agents.size),
                    stringResource(Res.string.chat_running_stop_all_agents_message),
                    "running_stop_all_agents",
                )
                RunningGroup.Commands -> Triple(
                    pluralStringResource(Res.plurals.chat_running_stop_all_commands_title, state.work.commands.size, state.work.commands.size),
                    stringResource(Res.string.chat_running_stop_all_commands_message),
                    "running_stop_all_commands",
                )
            }
        }
        OcConfirmDialog(
            title = title,
            text = message,
            confirmLabel = stringResource(Res.string.chat_running_stop_all),
            onConfirm = { onEvent(ChatEvent.ConfirmStopAll) },
            onDismiss = { onEvent(ChatEvent.DismissStopAll) },
            destructive = true,
            testTagPrefix = tagPrefix,
        )
    }
}
