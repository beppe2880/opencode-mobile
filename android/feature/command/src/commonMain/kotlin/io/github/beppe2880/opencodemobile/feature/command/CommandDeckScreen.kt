package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.data.ReEndAreaChart
import com.selios.reend.components.data.ReEndSkeletonCard
import com.selios.reend.components.data.ReEndSkeletonText
import com.selios.reend.components.data.ReEndStat
import com.selios.reend.components.field.ReEndCommandBar
import com.selios.reend.components.field.ReEndFieldRow
import com.selios.reend.components.field.ReEndHatchBand
import com.selios.reend.components.field.ReEndNotice
import com.selios.reend.components.field.ReEndPairTitle
import com.selios.reend.components.field.ReEndSegmentedProgress
import com.selios.reend.components.signature.ReEndDataStream
import com.selios.reend.components.signature.ReEndDataStreamMessage
import com.selios.reend.components.signature.ReEndDataStreamMessageType
import com.selios.reend.components.signature.ReEndMissionCard
import com.selios.reend.components.signature.ReEndMissionPriority
import com.selios.reend.components.signature.ReEndMissionStatus
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import io.github.beppe2880.opencodemobile.core.ui.text.formatCost
import io.github.beppe2880.opencodemobile.core.ui.text.formatTokens
import io.github.beppe2880.opencodemobile.core.ui.text.relativeTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/** A compact text link inside the dark command bar's trailing area. */
private data class DeckLink(
    val name: String,
    val label: String,
    val event: CommandDeckEvent,
)

/**
 * Command Deck — field-bloom console: dark command bar on top, board layout below
 * (stats row, usage chart + operations boards, live data stream).
 */
@Composable
fun CommandDeckScreen(
    state: CommandDeckState,
    onEvent: (CommandDeckEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = if (state.loadedAt > 0L) state.loadedAt else Clock.System.now().toEpochMilliseconds()

    TacticalBackdrop(modifier = modifier.fillMaxSize(), interactive = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DeckCommandBar(onEvent)
            DeckTitleBlock(state, onEvent)
            state.error?.let { error ->
                ReEndNotice(text = error.resolve())
            }
            if (state.loading) {
                ReEndSegmentedProgress(progress = null, label = stringResource(CommandStrings.commandSyncing))
                ReEndSkeletonCard(lines = 2)
                ReEndSkeletonText(lines = 3)
            } else {
                PowerIn(0) { DeckStats(state) }
                PowerIn(1) { DeckUpperBoards(state, now, onEvent) }
                PowerIn(2) { DeckTopology(state) }
                PowerIn(3) { DeckFeed(state) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DeckCommandBar(onEvent: (CommandDeckEvent) -> Unit) {
    val colors = ReEndTheme.colors
    val links = deckBarLinks()
    ReEndCommandBar(
        brand = "OpenCode",
        sections = emptyList(),
        selectedId = "deck",
        onSelect = {},
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            links.forEach { link ->
                Text(
                    text = link.label.uppercase(),
                    style = TextStyle(
                        fontFamily = saira(600),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.08.em,
                    ),
                    color = colors.popoverForeground,
                    modifier = Modifier
                        .clip(CutCornerShape(bottomEnd = 4.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onEvent(link.event) },
                        )
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("deck_links_" + link.name),
                )
            }
        }
    }
}

@Composable
private fun deckBarLinks(): List<DeckLink> = listOf(
    DeckLink("harness", stringResource(CommandStrings.commandHarness), CommandDeckEvent.OpenHarness),
    DeckLink("usage", stringResource(CommandStrings.commandUsage), CommandDeckEvent.OpenUsage),
    DeckLink("workspace", stringResource(CommandStrings.commandLinkWorkspace), CommandDeckEvent.OpenWorkspace),
    DeckLink("ops", stringResource(CommandStrings.commandLinkOps), CommandDeckEvent.OpenOps),
    DeckLink("studio", stringResource(CommandStrings.commandLinkStudio), CommandDeckEvent.OpenStudio),
    DeckLink("diagnostics", stringResource(CommandStrings.commandLinkDiagnostics), CommandDeckEvent.OpenDiagnostics),
    DeckLink("sessions", stringResource(CommandStrings.commandLinkSessions), CommandDeckEvent.OpenSessions),
)

@Composable
private fun DeckTitleBlock(state: CommandDeckState, onEvent: (CommandDeckEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReEndPairTitle(
                eyebrow = stringResource(CommandStrings.commandDeckEyebrow),
                title = stringResource(CommandStrings.commandDeckPairTitle),
                modifier = Modifier.weight(1f),
            )
            ButtonBusy(busy = state.refreshing) {
                ReEndButton(
                    onClick = { onEvent(CommandDeckEvent.Refresh) },
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Sm,
                    loading = state.refreshing,
                    modifier = Modifier.testTag("deck_refresh"),
                ) {
                    Text(stringResource(CommandStrings.commandSync))
                }
            }
        }
        ReEndFieldRow(
            fields = buildList {
                add(stringResource(CommandStrings.commandUplink) + " " + state.serverName.uppercase().take(18))
                add(
                    if (state.connection.isBlank()) {
                        stringResource(CommandStrings.commandNoUplink)
                    } else {
                        state.connection.take(44)
                    },
                )
            },
        )
    }
}

@Composable
private fun DeckStats(state: CommandDeckState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReEndStat(
            modifier = Modifier
                .weight(1f)
                .testTag("deck_stat_active"),
            value = state.activeCount.toString(),
            label = stringResource(CommandStrings.commandActiveOps),
            animateValue = true,
            // Signal fill only marks attention: a degraded sync, not activity.
            alert = state.error != null,
        )
        ReEndStat(
            modifier = Modifier
                .weight(1f)
                .testTag("deck_stat_tracked"),
            value = state.totalSessions.toString(),
            label = stringResource(CommandStrings.commandTracked),
            animateValue = true,
        )
        ReEndStat(
            modifier = Modifier
                .weight(1f)
                .testTag("deck_stat_cost"),
            value = state.usage?.let { formatCost(it.cost) } ?: "—",
            label = stringResource(CommandStrings.commandCost7d),
            animateValue = true,
        )
    }
}

@Composable
private fun DeckUpperBoards(
    state: CommandDeckState,
    now: Long,
    onEvent: (CommandDeckEvent) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth >= 600.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                DeckUsageBoard(state, modifier = Modifier.weight(2f).testTag("deck_chart"))
                DeckOperationsBoard(state, now, onEvent, modifier = Modifier.weight(3f).testTag("deck_operations"))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                DeckUsageBoard(state, modifier = Modifier.testTag("deck_chart"))
                DeckOperationsBoard(state, now, onEvent, modifier = Modifier.testTag("deck_operations"))
            }
        }
    }
}

@Composable
private fun DeckUsageBoard(
    state: CommandDeckState,
    modifier: Modifier = Modifier,
) {
    val activity = state.usage?.activity.orEmpty()
    ReEndTacticalPanel(
        modifier = modifier,
        title = stringResource(CommandStrings.commandResourceFlow),
        status = if (state.error == null) ReEndPanelStatus.Online else ReEndPanelStatus.Warning,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (activity.isEmpty()) {
                HatchEmpty(stringResource(CommandStrings.commandAwaitingUsage))
            } else {
                ReEndAreaChart(
                    values = activity.map { it.steps.toFloat() },
                    labels = activity.map { it.date.takeLast(5) },
                    modifier = Modifier.fillMaxWidth().height(140.dp),
                    showPoints = true,
                    gridLines = 4,
                    seriesLabel = stringResource(CommandStrings.commandSteps),
                )
            }
            ReEndFieldRow(
                fields = listOf(
                    stringResource(CommandStrings.commandTokens, state.usage?.let { formatTokens(it.tokens.total) } ?: "—"),
                    stringResource(CommandStrings.commandPrompts, state.usage?.prompts?.toString() ?: "—"),
                ),
            )
        }
    }
}

@Composable
private fun DeckOperationsBoard(
    state: CommandDeckState,
    now: Long,
    onEvent: (CommandDeckEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val running = state.sessions.filter { it.id in state.runningIds }
    val recent = state.sessions.filterNot { it.id in state.runningIds }.take(4)
    ReEndTacticalPanel(
        modifier = modifier,
        title = stringResource(CommandStrings.commandActiveOperations),
        status = if (running.isEmpty()) ReEndPanelStatus.Online else ReEndPanelStatus.Scanning,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (running.isEmpty() && recent.isEmpty()) {
                HatchEmpty(stringResource(CommandStrings.commandNoOperations))
            }
            (running + recent).forEach { session ->
                OperationCard(session, session.id in state.runningIds, now) {
                    onEvent(CommandDeckEvent.OpenSession(session.id))
                }
            }
        }
    }
}

@Composable
private fun OperationCard(session: Session, running: Boolean, now: Long, onClick: () -> Unit) {
    // Red stays reserved for delete/revoke: failed runs read as pending attention.
    val status = when {
        running -> ReEndMissionStatus.Active
        session.outcome?.name == "Failed" || session.outcome?.name == "Interrupted" -> ReEndMissionStatus.Pending
        else -> ReEndMissionStatus.Completed
    }
    ReEndMissionCard(
        modifier = Modifier.testTag("deck_session_" + session.id),
        title = session.title.ifBlank { stringResource(CommandStrings.commandUntitled) },
        missionId = session.id.take(10).uppercase(),
        description = session.directoryName,
        status = status,
        priority = if (running) ReEndMissionPriority.High else ReEndMissionPriority.Low,
        date = relativeTime(session.updatedAt, now),
        tags = listOfNotNull(session.agent?.uppercase(), session.model?.id?.substringAfterLast('/')?.uppercase()),
        onClick = onClick,
    )
}

/**
 * Topology board: running sessions grouped by agent tag with per-group counts, or by
 * project directory when no agent tag is present. Real data only; hidden when empty.
 */
@Composable
private fun DeckTopology(state: CommandDeckState) {
    val running = state.sessions.filter { it.id in state.runningIds }
    if (running.isEmpty()) return
    val groups: List<Pair<String, Int>> = running
        .groupBy { it.agent?.trim()?.uppercase().orEmpty() }
        .let { byAgent ->
            if (byAgent.keys.any { it.isNotEmpty() }) {
                byAgent.map { (agent, sessions) ->
                    (agent.ifEmpty { stringResource(CommandStrings.commandUntitled).uppercase() }) to sessions.size
                }
            } else {
                running.groupBy { it.directoryName }.map { (directory, sessions) -> directory to sessions.size }
            }
        }
    ReEndTacticalPanel(
        modifier = Modifier.testTag("deck_topology"),
        title = stringResource(CommandStrings.deckTopology),
        status = ReEndPanelStatus.Online,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            groups.sortedByDescending { it.second }.forEach { (tag, count) ->
                ReEndFieldRow(fields = listOf(tag.take(24), "× $count"))
            }
        }
    }
}

@Composable
private fun DeckFeed(state: CommandDeckState) {
    ReEndTacticalPanel(
        modifier = Modifier.testTag("deck_feed"),
        title = stringResource(CommandStrings.commandEventStream),
        status = ReEndPanelStatus.Scanning,
    ) {
        ReEndDataStream(
            messages = state.feed.map {
                ReEndDataStreamMessage(
                    text = it.text,
                    type = when (it.tone) {
                        CommandFeedTone.System -> ReEndDataStreamMessageType.System
                        CommandFeedTone.Data -> ReEndDataStreamMessageType.Data
                        CommandFeedTone.Warning -> ReEndDataStreamMessageType.Warning
                        CommandFeedTone.Classified -> ReEndDataStreamMessageType.Classified
                    },
                )
            },
            modifier = Modifier.fillMaxWidth().height(130.dp),
            speed = 4,
            loop = false,
        )
    }
}

/** Empty state: hatched band with the sentence set on an opaque paper chip. */
@Composable
private fun HatchEmpty(text: String, modifier: Modifier = Modifier) {
    val colors = ReEndTheme.colors
    Box(modifier = modifier.fillMaxWidth()) {
        ReEndHatchBand(modifier = Modifier.matchParentSize(), height = 56.dp)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .background(colors.surface1)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = text,
                color = colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 13.sp * 1.5f),
            )
        }
    }
}
