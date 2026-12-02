package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.data.ReEndAreaChart
import com.selios.reend.components.data.ReEndStat
import com.selios.reend.components.data.ReEndTrend
import com.selios.reend.components.signature.ReEndCoordinateTag
import com.selios.reend.components.signature.ReEndDataStream
import com.selios.reend.components.signature.ReEndDataStreamMessage
import com.selios.reend.components.signature.ReEndDataStreamMessageType
import com.selios.reend.components.signature.ReEndMissionCard
import com.selios.reend.components.signature.ReEndMissionPriority
import com.selios.reend.components.signature.ReEndMissionStatus
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndScanDivider
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.components.signature.ReEndTacticalBadgeVariant
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import io.github.beppe2880.opencodemobile.core.ui.text.formatCost
import io.github.beppe2880.opencodemobile.core.ui.text.formatTokens
import io.github.beppe2880.opencodemobile.core.ui.text.relativeTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/**
 * Command Deck — the tactical dashboard of the harness: uplink, telemetry, active
 * operations, resource pressure and the live event stream.
 */
@Composable
fun CommandDeckScreen(
    state: CommandDeckState,
    onEvent: (CommandDeckEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val now = if (state.loadedAt > 0L) state.loadedAt else Clock.System.now().toEpochMilliseconds()

    TacticalBackdrop(modifier = modifier.fillMaxSize(), interactive = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CommandHeader(state, onEvent)
            CommandTelemetry(state)
            CommandStats(state, now)
            CommandUsage(state)
            CommandOperations(state, now, onEvent)
            CommandFeed(state)
            CommandActions(onEvent)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CommandHeader(state: CommandDeckState, onEvent: (CommandDeckEvent) -> Unit) {
    val colors = ReEndTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = stringResource(CommandStrings.commandDeckOverline),
                    color = colors.primary,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.18.em,
                    ),
                )
                Text(
                    text = stringResource(CommandStrings.commandDeckTitle),
                    color = colors.foreground,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = Orbitron,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        letterSpacing = 0.05.em,
                    ),
                )
            }
            ReEndButton(
                onClick = { onEvent(CommandDeckEvent.Refresh) },
                variant = ReEndButtonVariant.Secondary,
                size = ReEndButtonSize.Sm,
                loading = state.refreshing,
            ) {
                Text(stringResource(CommandStrings.commandSync), style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReEndCoordinateTag(label = stringResource(CommandStrings.commandUplink), value = state.serverName.uppercase().take(18))
            ReEndTacticalBadge(
                variant = if (state.error == null) ReEndTacticalBadgeVariant.Success else ReEndTacticalBadgeVariant.Warning,
            ) {
                Text(stringResource(if (state.error == null) CommandStrings.commandLinkStable else CommandStrings.commandDegraded))
            }
            ReEndTacticalBadge(variant = ReEndTacticalBadgeVariant.Info) {
                Text(stringResource(CommandStrings.commandActiveCount, state.activeCount))
            }
        }
    }
}

@Composable
private fun CommandTelemetry(state: CommandDeckState) {
    val colors = ReEndTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ReEndScanDivider(label = stringResource(CommandStrings.commandTelemetry))
        Text(
            text = if (state.connection.isBlank()) stringResource(CommandStrings.commandNoUplink) else state.connection,
            color = colors.mutedForeground,
            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
        )
    }
}

@Composable
private fun CommandStats(state: CommandDeckState, now: Long) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReEndStat(
            modifier = Modifier.weight(1f),
            value = state.activeCount.toString().padStart(2, '0'),
            label = stringResource(CommandStrings.commandActiveOps),
            trend = if (state.activeCount > 0) ReEndTrend.Up else ReEndTrend.Neutral,
        )
        ReEndStat(
            modifier = Modifier.weight(1f),
            value = state.totalSessions.toString(),
            label = stringResource(CommandStrings.commandTracked),
            trend = ReEndTrend.Neutral,
        )
        ReEndStat(
            modifier = Modifier.weight(1f),
            value = state.usage?.let { formatCost(it.cost) } ?: "—",
            label = stringResource(CommandStrings.commandCost7d),
            trend = ReEndTrend.Neutral,
        )
    }
}

@Composable
private fun CommandUsage(state: CommandDeckState) {
    val colors = ReEndTheme.colors
    val activity = state.usage?.activity.orEmpty()
    ReEndTacticalPanel(
        title = stringResource(CommandStrings.commandResourceFlow),
        status = if (state.error == null) ReEndPanelStatus.Online else ReEndPanelStatus.Warning,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (activity.isEmpty()) {
                Text(
                    text = stringResource(CommandStrings.commandAwaitingUsage),
                    color = colors.mutedForeground,
                    style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                )
            } else {
                ReEndAreaChart(
                    values = activity.map { it.steps.toFloat() },
                    labels = activity.map { it.date.takeLast(5) },
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    showPoints = true,
                    gridLines = 4,
                    seriesLabel = stringResource(CommandStrings.commandSteps),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = stringResource(CommandStrings.commandTokens, state.usage?.let { formatTokens(it.tokens.total) } ?: "—"),
                    color = colors.mutedForeground,
                    style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                )
                Text(
                    text = stringResource(CommandStrings.commandPrompts, state.usage?.prompts?.toString() ?: "—"),
                    color = colors.mutedForeground,
                    style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                )
            }
        }
    }
}

@Composable
private fun CommandOperations(
    state: CommandDeckState,
    now: Long,
    onEvent: (CommandDeckEvent) -> Unit,
) {
    val colors = ReEndTheme.colors
    val running = state.sessions.filter { it.id in state.runningIds }
    val recent = state.sessions.filterNot { it.id in state.runningIds }.take(4)
    ReEndTacticalPanel(
        title = stringResource(CommandStrings.commandActiveOperations),
        status = if (running.isEmpty()) ReEndPanelStatus.Online else ReEndPanelStatus.Scanning,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (running.isEmpty() && recent.isEmpty()) {
                Text(
                    text = stringResource(CommandStrings.commandNoOperations),
                    color = colors.mutedForeground,
                    style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                )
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
    val status = when {
        running -> ReEndMissionStatus.Active
        session.outcome?.name == "Failed" -> ReEndMissionStatus.Failed
        session.outcome?.name == "Interrupted" -> ReEndMissionStatus.Pending
        else -> ReEndMissionStatus.Completed
    }
    ReEndMissionCard(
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

@Composable
private fun CommandFeed(state: CommandDeckState) {
    ReEndTacticalPanel(title = stringResource(CommandStrings.commandEventStream), status = ReEndPanelStatus.Scanning) {
        if (state.feed.isEmpty()) {
            ReEndDataStream(
                modifier = Modifier.fillMaxWidth().height(110.dp),
                speed = 4,
                loop = false,
            )
        } else {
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
}

@Composable
private fun CommandActions(onEvent: (CommandDeckEvent) -> Unit) {
    val colors = ReEndTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReEndScanDivider(label = stringResource(CommandStrings.commandLinks))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReEndButton(
                onClick = { onEvent(CommandDeckEvent.OpenHarness) },
                variant = ReEndButtonVariant.Primary,
                size = ReEndButtonSize.Md,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(CommandStrings.commandHarness))
            }
            ReEndButton(
                onClick = { onEvent(CommandDeckEvent.OpenUsage) },
                variant = ReEndButtonVariant.Secondary,
                size = ReEndButtonSize.Md,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(CommandStrings.commandUsage))
            }
        }
        ReEndButton(
            onClick = { onEvent(CommandDeckEvent.OpenApprovals) },
            variant = ReEndButtonVariant.Secondary,
            size = ReEndButtonSize.Md,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(CommandStrings.commandApprovals))
        }
        ReEndButton(
            onClick = { onEvent(CommandDeckEvent.OpenWorkspace) },
            variant = ReEndButtonVariant.Secondary,
            size = ReEndButtonSize.Md,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("WORKSPACE")
        }
        ReEndButton(
            onClick = { onEvent(CommandDeckEvent.OpenOps) },
            variant = ReEndButtonVariant.Secondary,
            size = ReEndButtonSize.Md,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("AUTOMATIONS · JOBS")
        }
        ReEndButton(
            onClick = { onEvent(CommandDeckEvent.OpenStudio) },
            variant = ReEndButtonVariant.Secondary,
            size = ReEndButtonSize.Md,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("STUDIO · GENERATE")
        }
        ReEndButton(
            onClick = { onEvent(CommandDeckEvent.OpenDiagnostics) },
            variant = ReEndButtonVariant.Ghost,
            size = ReEndButtonSize.Md,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("DIAGNOSTICS", color = colors.mutedForeground)
        }
        ReEndButton(
            onClick = { onEvent(CommandDeckEvent.OpenSessions) },
            variant = ReEndButtonVariant.Ghost,
            size = ReEndButtonSize.Md,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(CommandStrings.commandOpsBoard), color = colors.mutedForeground)
        }
    }
}
