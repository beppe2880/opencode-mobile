package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.data.ReEndStat
import com.selios.reend.components.data.ReEndTrend
import com.selios.reend.components.signature.ReEndHoloCard
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndScanDivider
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.components.signature.ReEndTacticalBadgeVariant
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.ReEndTopographicBackground
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.McpServer
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import org.jetbrains.compose.resources.stringResource

@Composable
fun HarnessScreen(
    state: HarnessState,
    onEvent: (HarnessEvent) -> Unit,
    onOpenDesignLab: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    ReEndTopographicBackground(
        modifier = modifier.fillMaxSize(),
        color = colors.primary.copy(alpha = 0.14f),
        bands = 12,
        centers = 3,
        animate = !reduceMotion,
        interactive = true,
    ) {
        Box(Modifier.fillMaxSize().background(colors.background.copy(alpha = 0.76f)))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            HarnessHeader(state, onEvent)
            HarnessTabs(state, onEvent)
            HarnessStats(state)
            HarnessBody(state, onOpenDesignLab, onEvent)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun HarnessHeader(state: HarnessState, onEvent: (HarnessEvent) -> Unit) {
    val colors = ReEndTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = stringResource(CommandStrings.harnessOverline),
                    color = colors.primary,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.18.sp,
                    ),
                )
                Text(
                    text = stringResource(CommandStrings.harnessTitle),
                    color = colors.foreground,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = Orbitron,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        letterSpacing = 0.05.sp,
                    ),
                )
            }
            ReEndButton(
                onClick = { onEvent(HarnessEvent.Refresh) },
                variant = ReEndButtonVariant.Secondary,
                size = ReEndButtonSize.Sm,
                loading = state.refreshing,
            ) {
                Text(stringResource(CommandStrings.harnessScan), style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp))
            }
        }
        Text(
            text = state.directory.ifBlank { stringResource(CommandStrings.harnessNoLocation) },
            color = colors.mutedForeground,
            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
            maxLines = 1,
        )
        ReEndScanDivider(label = stringResource(CommandStrings.harnessRegistry))
    }
}

@Composable
private fun HarnessTabs(state: HarnessState, onEvent: (HarnessEvent) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        HarnessTab.entries.forEach { tab ->
            ReEndButton(
                onClick = { onEvent(HarnessEvent.SelectTab(tab)) },
                variant = if (state.tab == tab) ReEndButtonVariant.Primary else ReEndButtonVariant.Ghost,
                size = ReEndButtonSize.Sm,
            ) {
                Text(stringResource(tab.label), style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp))
            }
        }
    }
}

@Composable
private fun HarnessStats(state: HarnessState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReEndStat(Modifier.weight(1f), state.agents.size.toString(), stringResource(CommandStrings.harnessStatAgents), trend = ReEndTrend.Neutral)
        ReEndStat(Modifier.weight(1f), state.models.size.toString(), stringResource(CommandStrings.harnessStatModels), trend = ReEndTrend.Neutral)
        ReEndStat(Modifier.weight(1f), state.mcps.size.toString(), stringResource(CommandStrings.harnessStatMcp), trend = ReEndTrend.Neutral)
    }
}

@Composable
private fun HarnessBody(state: HarnessState, onOpenDesignLab: () -> Unit, onEvent: (HarnessEvent) -> Unit) {
    when (state.tab) {
        HarnessTab.Agents -> ReEndTacticalPanel(title = stringResource(CommandStrings.harnessAgentsPanel), status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.agents.forEach { agent -> AgentCard(agent) }
            }
        }
        HarnessTab.Models -> ReEndTacticalPanel(title = stringResource(CommandStrings.harnessModelsPanel), status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.models.take(40).forEach { model -> ModelRow(model) }
            }
        }
        HarnessTab.Commands -> ReEndTacticalPanel(title = stringResource(CommandStrings.harnessCommandsPanel), status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.commands.forEach { command -> CommandRow(command) }
            }
        }
        HarnessTab.Mcp -> ReEndTacticalPanel(title = stringResource(CommandStrings.harnessMcpPanel), status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.mcps.forEach { mcp ->
                    McpRow(mcp) { onEvent(HarnessEvent.ToggleMcp(mcp.name, mcp.status != io.github.beppe2880.opencodemobile.core.domain.McpStatus.Connected)) }
                }
            }
        }
        HarnessTab.System -> HarnessSystem(state, onOpenDesignLab, onEvent)
    }
}

@Composable
private fun HarnessSystem(state: HarnessState, onOpenDesignLab: () -> Unit, onEvent: (HarnessEvent) -> Unit) {
    val colors = ReEndTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReEndButton(
            onClick = onOpenDesignLab,
            variant = ReEndButtonVariant.Primary,
            size = ReEndButtonSize.Md,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(CommandStrings.harnessOpenLab))
        }
        ReEndTacticalPanel(title = stringResource(CommandStrings.harnessServer), status = ReEndPanelStatus.Online) {
            val info = state.serverInfo
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SystemLine(stringResource(CommandStrings.harnessVersion), info?.version ?: "unknown")
                SystemLine(stringResource(CommandStrings.harnessHostname), info?.hostname ?: "—")
                SystemLine(stringResource(CommandStrings.harnessPid), info?.pid?.toString() ?: "—")
                SystemLine(stringResource(CommandStrings.harnessPersistentPty), info?.persistentPty?.toString() ?: "—")
                info?.urls?.forEach { SystemLine(stringResource(CommandStrings.harnessUrl), it) }
            }
        }
        ReEndTacticalPanel(title = stringResource(CommandStrings.harnessPlugins, state.plugins.size), status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (state.plugins.isEmpty()) {
                    Text(
                        text = stringResource(CommandStrings.harnessNoPlugins),
                        color = colors.mutedForeground,
                        style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                    )
                }
                state.plugins.forEach { plugin ->
                    SystemLine(plugin.id.take(22), "${plugin.state}  srv=${plugin.server ?: "—"} gui=${plugin.gui ?: "—"}")
                }
            }
        }
        ReEndTacticalPanel(
            title = stringResource(CommandStrings.harnessUsageLimits),
            status = if (state.limits == null) ReEndPanelStatus.Warning else ReEndPanelStatus.Online,
        ) {
            val limits = state.limits
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (limits == null) {
                    Text(
                        text = stringResource(CommandStrings.harnessLimitsUnavailable),
                        color = colors.mutedForeground,
                        style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                    )
                } else {
                    SystemLine(stringResource(CommandStrings.harnessWorkspace), limits.workspaceName ?: "—")
                    limits.rolling?.let { SystemLine(stringResource(CommandStrings.harnessRolling), "${it.percent.toInt()}%  limited=${it.limited}") }
                    limits.weekly?.let { SystemLine(stringResource(CommandStrings.harnessWeekly), "${it.percent.toInt()}%  limited=${it.limited}") }
                    limits.monthly?.let { SystemLine(stringResource(CommandStrings.harnessMonthly), "${it.percent.toInt()}%  limited=${it.limited}") }
                    limits.budgets.take(6).forEach { budget ->
                        SystemLine(
                            stringResource(CommandStrings.harnessBudget),
                            "$" + (budget.spentUsd * 100).toInt() / 100.0 + " / $" + (budget.limitUsd * 100).toInt() / 100.0,
                        )
                    }
                }
            }
        }
        ReEndTacticalPanel(title = stringResource(CommandStrings.harnessAutomations, state.automations.size), status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.automations.take(10).forEach { automation ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            SystemLine(automation.name.take(22), "${automation.status}  runs=${automation.runCount}")
                        }
                        ReEndButton(
                            onClick = { onEvent(HarnessEvent.ToggleAutomation(automation.id, automation.status != "paused")) },
                            variant = ReEndButtonVariant.Ghost,
                            size = ReEndButtonSize.Sm,
                        ) {
                            Text(stringResource(if (automation.status == "paused") CommandStrings.harnessResume else CommandStrings.harnessPause))
                        }
                    }
                }
            }
        }
        ReEndTacticalPanel(title = stringResource(CommandStrings.harnessJobs, state.jobs.size), status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.jobs.take(10).forEach { job ->
                    SystemLine(job.kind.uppercase(), "${job.status}  ${job.title?.take(28) ?: job.id.take(12)}")
                }
            }
        }
        ReEndTacticalPanel(title = stringResource(CommandStrings.harnessArtifacts, state.artifacts.size), status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.artifacts.take(10).forEach { artifact ->
                    SystemLine(artifact.provider.uppercase(), artifact.title.take(32))
                }
            }
        }
    }
}

@Composable
private fun SystemLine(label: String, value: String) {
    val colors = ReEndTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = colors.mutedForeground,
            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp, letterSpacing = 0.08.sp),
            modifier = Modifier.width(140.dp),
        )
        Text(
            text = value,
            color = colors.foreground,
            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
        )
    }
}

@Composable
private fun AgentCard(agent: Agent) {
    ReEndHoloCard(
        title = agent.name,
        subtitle = buildString {
            append(agent.mode.name.uppercase())
            if (agent.hidden) append(" // HIDDEN")
            agent.model?.let { append(" // ").append(it.key) }
        },
        value = agent.description?.take(90),
    )
}

@Composable
private fun ModelRow(model: ModelInfo) {
    val colors = ReEndTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = model.name,
            color = colors.foreground,
            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            modifier = Modifier.weight(1f),
        )
        ReEndTacticalBadge(variant = ReEndTacticalBadgeVariant.Default) {
            Text(model.providerName.uppercase().take(12))
        }
        Text(
            text = "${(model.contextLimit / 1000)}K",
            color = colors.mutedForeground,
            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
        )
    }
}

@Composable
private fun CommandRow(command: Command) {
    val colors = ReEndTheme.colors
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            text = "/${command.name}",
            color = colors.primary,
            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        )
        command.description?.takeIf { it.isNotBlank() }?.let {
            Text(text = it, color = colors.mutedForeground, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp))
        }
    }
}

@Composable
private fun McpRow(mcp: McpServer, onToggle: () -> Unit) {
    val colors = ReEndTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .size(6.dp)
                .background(
                    if (mcp.status == io.github.beppe2880.opencodemobile.core.domain.McpStatus.Connected) colors.green else colors.orange,
                    CircleShape,
                ),
        )
        Text(
            text = mcp.name,
            color = colors.foreground,
            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp),
            modifier = Modifier.weight(1f),
        )
        ReEndTacticalBadge(
            variant = if (mcp.status == io.github.beppe2880.opencodemobile.core.domain.McpStatus.Connected) {
                ReEndTacticalBadgeVariant.Success
            } else {
                ReEndTacticalBadgeVariant.Warning
            },
        ) {
            Text(mcp.status.name.uppercase())
        }
        ReEndButton(onClick = onToggle, variant = ReEndButtonVariant.Ghost, size = ReEndButtonSize.Sm) {
            Text(
                stringResource(
                    if (mcp.status == io.github.beppe2880.opencodemobile.core.domain.McpStatus.Connected) {
                        CommandStrings.harnessDisconnect
                    } else {
                        CommandStrings.harnessConnect
                    },
                ),
            )
        }
    }
}

private val HarnessTab.label: org.jetbrains.compose.resources.StringResource
    get() = when (this) {
        HarnessTab.Agents -> CommandStrings.harnessTabAgents
        HarnessTab.Models -> CommandStrings.harnessTabModels
        HarnessTab.Commands -> CommandStrings.harnessTabCommands
        HarnessTab.Mcp -> CommandStrings.harnessTabMcp
        HarnessTab.System -> CommandStrings.harnessTabSystem
    }
