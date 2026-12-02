package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.selios.reend.components.field.ReEndDialSegment
import com.selios.reend.components.field.ReEndFieldRow
import com.selios.reend.components.field.ReEndLedger
import com.selios.reend.components.field.ReEndLedgerEntry
import com.selios.reend.components.field.ReEndNotice
import com.selios.reend.components.field.ReEndPageHeader
import com.selios.reend.components.field.ReEndSegmentedDial
import com.selios.reend.components.field.ReEndSegmentedProgress
import com.selios.reend.components.field.ReEndWorkBoard
import com.selios.reend.components.signature.ReEndDataStream
import com.selios.reend.components.signature.ReEndDataStreamMessage
import com.selios.reend.components.signature.ReEndDataStreamMessageType
import com.selios.reend.components.signature.ReEndMissionCard
import com.selios.reend.components.signature.ReEndMissionPriority
import com.selios.reend.components.signature.ReEndMissionStatus
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndTacticalPanel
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
 * Command Deck — the skill's console: dark command bar on top, then a real console
 * arrangement on wide screens (boards | segmented dial | boards), the 3:2 work board
 * underneath and a stacked console below 992 dp. The dial segments are the deck's own
 * sessions by state and by agent, never decorative.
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
                .verticalScroll(rememberScrollState()),
        ) {
            DeckCommandBar(onEvent)
            DeckHeader(state, onEvent)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                state.error?.let { error ->
                    ReEndNotice(text = error.resolve())
                }
                if (state.loading) {
                    ReEndSegmentedProgress(progress = null, label = stringResource(CommandStrings.commandSyncing))
                    ReEndSkeletonCard(lines = 2)
                    ReEndSkeletonText(lines = 3)
                } else {
                    PowerIn(0) { DeckStats(state) }
                    PowerIn(1) { DeckConsole(state, now, onEvent) }
                    PowerIn(2) { DeckWorkBoards(state, now) }
                }
                Spacer(Modifier.height(24.dp))
            }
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
private fun DeckHeader(state: CommandDeckState, onEvent: (CommandDeckEvent) -> Unit) {
    ReEndPageHeader(
        eyebrow = stringResource(CommandStrings.commandDeckEyebrow),
        title = stringResource(CommandStrings.commandDeckPairTitle),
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
        actions = {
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
        },
    )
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

/**
 * Console body. On ≥ 992 dp it is boards | dial | boards with leader lines toward the
 * dial; below that the dial sits above the stacked boards. Tapping a dial segment
 * selects the board it belongs to (session state → operations, agent → topology).
 */
@Composable
private fun DeckConsole(
    state: CommandDeckState,
    now: Long,
    onEvent: (CommandDeckEvent) -> Unit,
) {
    val running = state.sessions.filter { it.id in state.runningIds }
    val recent = state.sessions.filterNot { it.id in state.runningIds }
    val segments = deckDialSegments(running, recent)
    var selectedId by remember { mutableStateOf<String?>(null) }
    val currentId = selectedId?.takeIf { id -> segments.any { it.id == id } } ?: segments.firstOrNull()?.id.orEmpty()
    val operationsSelected = currentId == DECK_SEGMENT_RUNNING || currentId == DECK_SEGMENT_RECENT
    val topologySelected = currentId.startsWith(DECK_SEGMENT_AGENT_PREFIX)
    val hasTopology = running.isNotEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 992.dp
        if (wide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DeckUsageBoard(state, leader = true)
                    DeckFeedBoard(
                        state = state,
                        height = 130.dp,
                        tag = "deck_feed_compact",
                        leader = CommandBoardEdge.End,
                    )
                }
                Column(
                    modifier = Modifier.width(260.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (segments.isNotEmpty()) {
                        ReEndSegmentedDial(
                            segments = segments,
                            selectedId = currentId,
                            onSelect = { selectedId = it.id },
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DeckOperationsBoard(
                        state = state,
                        running = running,
                        recent = recent,
                        now = now,
                        onEvent = onEvent,
                        leader = CommandBoardEdge.Start,
                        highlighted = operationsSelected,
                    )
                    if (hasTopology) {
                        DeckTopology(
                            running = running,
                            leader = CommandBoardEdge.Start,
                            highlighted = topologySelected,
                        )
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (segments.isNotEmpty()) {
                    ReEndSegmentedDial(
                        segments = segments,
                        selectedId = currentId,
                        onSelect = { selectedId = it.id },
                        size = 220.dp,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
                DeckUsageBoard(state, leader = false)
                DeckOperationsBoard(
                    state = state,
                    running = running,
                    recent = recent,
                    now = now,
                    onEvent = onEvent,
                    leader = null,
                    highlighted = operationsSelected,
                )
                if (hasTopology) {
                    DeckTopology(running = running, leader = null, highlighted = topologySelected)
                }
                DeckFeedBoard(
                    state = state,
                    height = 130.dp,
                    tag = "deck_feed_compact",
                    leader = null,
                )
            }
        }
    }
}

private const val DECK_SEGMENT_RUNNING = "running"
private const val DECK_SEGMENT_RECENT = "recent"
private const val DECK_SEGMENT_AGENT_PREFIX = "agent:"

/** Real dial segments: sessions by state, then the running sessions grouped by agent. */
@Composable
private fun deckDialSegments(
    running: List<Session>,
    recent: List<Session>,
): List<ReEndDialSegment> {
    val unit = stringResource(CommandStrings.commandLinkSessions)
    val agentGroups = running
        .mapNotNull { it.agent?.trim()?.uppercase()?.takeIf(String::isNotEmpty) }
        .groupingBy { it }
        .eachCount()
        .toList()
        .sortedByDescending { it.second }
        .take(4)
    return buildList {
        if (running.isNotEmpty()) {
            add(
                ReEndDialSegment(
                    id = DECK_SEGMENT_RUNNING,
                    label = stringResource(CommandStrings.commandActiveOps),
                    value = running.size.toString(),
                    unit = unit,
                ),
            )
        }
        if (recent.isNotEmpty()) {
            add(
                ReEndDialSegment(
                    id = DECK_SEGMENT_RECENT,
                    label = stringResource(CommandStrings.commandTracked),
                    value = recent.size.toString(),
                    unit = unit,
                ),
            )
        }
        agentGroups.forEach { (agent, count) ->
            add(
                ReEndDialSegment(
                    id = DECK_SEGMENT_AGENT_PREFIX + agent,
                    label = agent.take(18),
                    value = count.toString(),
                    unit = unit,
                ),
            )
        }
    }
}

@Composable
private fun DeckUsageBoard(
    state: CommandDeckState,
    leader: Boolean,
) {
    val activity = state.usage?.activity.orEmpty()
    CommandConsoleBoard(
        edge = CommandBoardEdge.End,
        leader = leader,
        highlighted = false,
        modifier = Modifier.testTag("deck_chart"),
    ) {
        ReEndTacticalPanel(
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(CommandStrings.commandResourceFlow),
            status = if (state.error == null) ReEndPanelStatus.Online else ReEndPanelStatus.Warning,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (activity.isEmpty()) {
                    CommandHatchEmpty(stringResource(CommandStrings.commandAwaitingUsage))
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
}

@Composable
private fun DeckOperationsBoard(
    state: CommandDeckState,
    running: List<Session>,
    recent: List<Session>,
    now: Long,
    onEvent: (CommandDeckEvent) -> Unit,
    leader: CommandBoardEdge?,
    highlighted: Boolean,
) {
    CommandConsoleBoard(
        edge = leader ?: CommandBoardEdge.Start,
        leader = leader != null,
        highlighted = highlighted,
        modifier = Modifier.testTag("deck_operations"),
    ) {
        ReEndTacticalPanel(
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(CommandStrings.commandActiveOperations),
            status = if (running.isEmpty()) ReEndPanelStatus.Online else ReEndPanelStatus.Scanning,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (running.isEmpty() && recent.isEmpty()) {
                    CommandHatchEmpty(stringResource(CommandStrings.commandNoOperations))
                }
                (running + recent.take(4)).forEach { session ->
                    OperationCard(session, session.id in state.runningIds, now) {
                        onEvent(CommandDeckEvent.OpenSession(session.id))
                    }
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
private fun DeckTopology(
    running: List<Session>,
    leader: CommandBoardEdge?,
    highlighted: Boolean,
) {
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
    CommandConsoleBoard(
        edge = leader ?: CommandBoardEdge.Start,
        leader = leader != null,
        highlighted = highlighted,
        modifier = Modifier.testTag("deck_topology"),
    ) {
        ReEndTacticalPanel(
            modifier = Modifier.fillMaxWidth(),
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
}

@Composable
private fun DeckFeedBoard(
    state: CommandDeckState,
    height: androidx.compose.ui.unit.Dp,
    tag: String,
    leader: CommandBoardEdge?,
) {
    CommandConsoleBoard(
        edge = leader ?: CommandBoardEdge.End,
        leader = leader != null,
        highlighted = false,
        modifier = Modifier.testTag(tag),
    ) {
        ReEndTacticalPanel(
            modifier = Modifier.fillMaxWidth(),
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
                modifier = Modifier.fillMaxWidth().height(height),
                speed = 4,
                loop = false,
            )
        }
    }
}

/** Bottom 3:2 work board: the expanded feed stream and the real sync/info ledger. */
@Composable
private fun DeckWorkBoards(state: CommandDeckState, now: Long) {
    ReEndWorkBoard(
        modifier = Modifier.fillMaxWidth(),
        primary = {
            DeckFeedBoard(
                state = state,
                height = 190.dp,
                tag = "deck_feed",
                leader = null,
            )
        },
        secondary = { DeckLedgerBoard(state, now) },
    )
}

@Composable
private fun DeckLedgerBoard(state: CommandDeckState, now: Long) {
    ReEndTacticalPanel(
        modifier = Modifier.fillMaxWidth().testTag("deck_ledger"),
        title = stringResource(CommandStrings.commandTelemetry),
        status = if (state.error == null) ReEndPanelStatus.Online else ReEndPanelStatus.Warning,
    ) {
        ReEndLedger(
            title = stringResource(CommandStrings.commandSync),
            entries = listOf(
                ReEndLedgerEntry(
                    label = stringResource(CommandStrings.commandSync),
                    value = if (state.loadedAt > 0L) relativeTime(state.loadedAt, now) else "—",
                    attention = state.error != null,
                ),
                ReEndLedgerEntry(
                    label = stringResource(CommandStrings.harnessVersion),
                    value = state.serverVersion.ifBlank { "—" },
                ),
                ReEndLedgerEntry(
                    label = stringResource(CommandStrings.commandUplink),
                    value = state.connection.ifBlank { stringResource(CommandStrings.commandNoUplink) }.take(30),
                ),
                ReEndLedgerEntry(
                    label = stringResource(CommandStrings.commandActiveOps),
                    value = state.activeCount.toString(),
                ),
                ReEndLedgerEntry(
                    label = stringResource(CommandStrings.commandTracked),
                    value = state.totalSessions.toString(),
                ),
                ReEndLedgerEntry(
                    label = stringResource(CommandStrings.commandCost7d),
                    value = state.usage?.let { formatCost(it.cost) } ?: "—",
                ),
            ),
        )
    }
}
