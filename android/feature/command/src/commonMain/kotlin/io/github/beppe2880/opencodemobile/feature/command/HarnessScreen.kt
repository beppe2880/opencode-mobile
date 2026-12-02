package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.data.ReEndDescriptionList
import com.selios.reend.components.data.ReEndList
import com.selios.reend.components.data.ReEndListItem
import com.selios.reend.components.data.ReEndStat
import com.selios.reend.components.data.ReEndTrend
import com.selios.reend.components.field.ReEndPageHeader
import com.selios.reend.components.field.ReEndWorkBoard
import com.selios.reend.components.inputs.ReEndInput
import com.selios.reend.components.signature.ReEndHoloCard
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.components.signature.ReEndTacticalBadgeVariant
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.CredentialSummary
import io.github.beppe2880.opencodemobile.core.domain.HarnessPlugin
import io.github.beppe2880.opencodemobile.core.domain.McpServer
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.SkillSummary
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import org.jetbrains.compose.resources.stringResource

/**
 * Harness — console subpage: merged page header with the real registry counts, an
 * underline tab row, the stats row and boards grouped in 3:2 work boards.
 */
@Composable
fun HarnessScreen(
    state: HarnessState,
    onEvent: (HarnessEvent) -> Unit,
    onOpenDesignLab: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    TacticalBackdrop(modifier = modifier.fillMaxSize(), interactive = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()),
        ) {
            ReEndPageHeader(
                eyebrow = stringResource(CommandStrings.harnessEyebrow),
                title = stringResource(CommandStrings.harnessTitle),
                fields = listOf(
                    state.directory.ifBlank { stringResource(CommandStrings.harnessNoLocation) },
                    state.serverName.ifBlank { "OPENCODE" },
                ),
                back = { onEvent(HarnessEvent.Back) },
                backTestTag = "harness_back",
                actions = {
                    ButtonBusy(busy = state.refreshing) {
                        ReEndButton(
                            onClick = { onEvent(HarnessEvent.Refresh) },
                            variant = ReEndButtonVariant.Secondary,
                            size = ReEndButtonSize.Sm,
                            loading = state.refreshing,
                            modifier = Modifier.testTag("harness_scan"),
                        ) {
                            Text(stringResource(CommandStrings.harnessScan), style = sairaLabelStyle())
                        }
                    }
                },
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PowerIn(0) { HarnessTabs(state, onEvent) }
                PowerIn(1) { HarnessStats(state) }
                PowerIn(2) { HarnessBody(state, onOpenDesignLab, onEvent) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun HarnessTabs(state: HarnessState, onEvent: (HarnessEvent) -> Unit) {
    val options = HarnessTab.entries.map { tab ->
        CommandTabOption(tab.name.lowercase(), stringResource(tab.label))
    }
    CommandUnderlineTabs(
        options = options,
        selectedId = state.tab.name.lowercase(),
        onSelect = { option ->
            HarnessTab.entries.firstOrNull { it.name.lowercase() == option.id }?.let { onEvent(HarnessEvent.SelectTab(it)) }
        },
        tagPrefix = "harness",
    )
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
        HarnessTab.Agents -> ReEndTacticalPanel(
            title = stringResource(CommandStrings.harnessAgentsPanel),
            status = ReEndPanelStatus.Online,
            modifier = Modifier.testTag("harness_agents_list"),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.agents.forEach { agent -> AgentCard(agent) }
            }
        }
        HarnessTab.Models -> ReEndTacticalPanel(
            title = stringResource(CommandStrings.harnessModelsPanel),
            status = ReEndPanelStatus.Online,
            modifier = Modifier.testTag("harness_models_list"),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.models.take(40).forEach { model -> ModelRow(model) }
            }
        }
        HarnessTab.Commands -> ReEndTacticalPanel(
            title = stringResource(CommandStrings.harnessCommandsPanel),
            status = ReEndPanelStatus.Online,
            modifier = Modifier.testTag("harness_commands_list"),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.commands.forEach { command -> CommandRow(command) }
            }
        }
        HarnessTab.Mcp -> HarnessMcp(state, onEvent)
        HarnessTab.Skills -> HarnessSkills(state)
        HarnessTab.Credentials -> HarnessCredentials(state, onEvent)
        HarnessTab.Plugins -> HarnessPlugins(state, onEvent)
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
            modifier = Modifier.fillMaxWidth().testTag("harness_open_lab"),
        ) {
            Text(stringResource(CommandStrings.harnessOpenLab))
        }
        ReEndWorkBoard(
            primary = {
                ReEndTacticalPanel(title = stringResource(CommandStrings.harnessServer), status = ReEndPanelStatus.Online) {
                    val info = state.serverInfo
                    ReEndDescriptionList {
                        FieldTerm(stringResource(CommandStrings.harnessVersion), info?.version ?: "unknown")
                        FieldTerm(stringResource(CommandStrings.harnessHostname), info?.hostname ?: "—")
                        FieldTerm(stringResource(CommandStrings.harnessPid), info?.pid?.toString() ?: "—")
                        FieldTerm(stringResource(CommandStrings.harnessPersistentPty), info?.persistentPty?.toString() ?: "—")
                        info?.urls?.forEach { FieldTerm(stringResource(CommandStrings.harnessUrl), it) }
                    }
                }
            },
            secondary = {
                ReEndTacticalPanel(title = stringResource(CommandStrings.harnessPlugins, state.plugins.size), status = ReEndPanelStatus.Online) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (state.plugins.isEmpty()) {
                            Text(
                                text = stringResource(CommandStrings.harnessNoPlugins),
                                color = colors.mutedForeground,
                                style = TextStyle(fontSize = 11.sp),
                            )
                        }
                        state.plugins.forEach { plugin ->
                            FieldTerm(plugin.id.take(22), "${plugin.state}  srv=${plugin.server ?: "—"} gui=${plugin.gui ?: "—"}")
                        }
                    }
                }
            },
        )
        ReEndWorkBoard(
            primary = {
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
                                style = TextStyle(fontSize = 11.sp),
                            )
                        } else {
                            ReEndDescriptionList {
                                FieldTerm(stringResource(CommandStrings.harnessWorkspace), limits.workspaceName ?: "—")
                                limits.rolling?.let {
                                    FieldTerm(stringResource(CommandStrings.harnessRolling), "${it.percent.toInt()}%  limited=${it.limited}")
                                }
                                limits.weekly?.let { FieldTerm(stringResource(CommandStrings.harnessWeekly), "${it.percent.toInt()}%  limited=${it.limited}") }
                                limits.monthly?.let {
                                    FieldTerm(stringResource(CommandStrings.harnessMonthly), "${it.percent.toInt()}%  limited=${it.limited}")
                                }
                                limits.budgets.take(6).forEach { budget ->
                                    FieldTerm(
                                        stringResource(CommandStrings.harnessBudget),
                                        "$" + (budget.spentUsd * 100).toInt() / 100.0 + " / $" + (budget.limitUsd * 100).toInt() / 100.0,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            secondary = {
                ReEndTacticalPanel(title = stringResource(CommandStrings.harnessAutomations, state.automations.size), status = ReEndPanelStatus.Online) {
                    ReEndList(modifier = Modifier.testTag("harness_automations_list"), count = state.automations.size) {
                        state.automations.take(10).forEach { automation ->
                            ReEndListItem {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(automation.name.take(22), style = sairaEntityStyle(), color = colors.textPrimary)
                                        Text(
                                            "${automation.status}  runs=${automation.runCount}",
                                            color = colors.mutedForeground,
                                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                                        )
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
                }
            },
        )
        ReEndWorkBoard(
            primary = {
                ReEndTacticalPanel(title = stringResource(CommandStrings.harnessJobs, state.jobs.size), status = ReEndPanelStatus.Online) {
                    ReEndDescriptionList(modifier = Modifier.testTag("harness_jobs_list")) {
                        state.jobs.take(10).forEach { job ->
                            FieldTerm(job.kind.uppercase(), "${job.status}  ${job.title?.take(28) ?: job.id.take(12)}")
                        }
                    }
                }
            },
            secondary = {
                ReEndTacticalPanel(title = stringResource(CommandStrings.harnessArtifacts, state.artifacts.size), status = ReEndPanelStatus.Online) {
                    ReEndDescriptionList(modifier = Modifier.testTag("harness_artifacts_list")) {
                        state.artifacts.take(10).forEach { artifact ->
                            FieldTerm(artifact.provider.uppercase(), artifact.title.take(32))
                        }
                    }
                }
            },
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
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = model.name,
            color = colors.foreground,
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            modifier = Modifier.weight(1f),
        )
        ReEndTacticalBadge(variant = ReEndTacticalBadgeVariant.Default) {
            Text(model.providerName.uppercase().take(12))
        }
        Text(
            text = "${(model.contextLimit / 1000)}K",
            color = colors.mutedForeground,
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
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
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        )
        command.description?.takeIf { it.isNotBlank() }?.let {
            Text(text = it, color = colors.mutedForeground, style = TextStyle(fontSize = 11.sp))
        }
    }
}

@Composable
private fun McpRow(mcp: McpServer, onToggle: () -> Unit) {
    val colors = ReEndTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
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
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp),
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

@Composable
private fun HarnessMcp(state: HarnessState, onEvent: (HarnessEvent) -> Unit) {
    ReEndWorkBoard(
        primary = {
            ReEndTacticalPanel(
                title = stringResource(CommandStrings.harnessMcpPanel),
                status = ReEndPanelStatus.Online,
                modifier = Modifier.testTag("harness_mcp_list"),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.mcps.isEmpty()) {
                        Text(
                            text = stringResource(CommandStrings.harnessLimitsUnavailable),
                            color = ReEndTheme.colors.mutedForeground,
                            style = TextStyle(fontSize = 11.sp),
                        )
                    }
                    state.mcps.forEach { mcp ->
                        val connected = mcp.status == io.github.beppe2880.opencodemobile.core.domain.McpStatus.Connected
                        DoneFlash(
                            busy = "mcp:${mcp.name}" in state.busy,
                            failed = state.error != null,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                McpRow(mcp) { onEvent(HarnessEvent.ToggleMcp(mcp.name, !connected)) }
                                ReEndButton(
                                    onClick = { onEvent(HarnessEvent.RemoveMcp(mcp.name)) },
                                    variant = ReEndButtonVariant.Ghost,
                                    size = ReEndButtonSize.Sm,
                                    enabled = "mcp:${mcp.name}" !in state.busy,
                                ) {
                                    Text(stringResource(CommandStrings.harnessRemove), color = ReEndTheme.colors.red)
                                }
                            }
                        }
                    }
                }
            }
        },
        secondary = {
            ReEndTacticalPanel(title = stringResource(CommandStrings.harnessAdd), status = ReEndPanelStatus.Online) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CommandFormLedger(
                        rows = listOf(
                            CommandFormRow(stringResource(CommandStrings.harnessMcpName)) {
                                ReEndInput(
                                    value = state.newMcpName,
                                    onValueChange = { onEvent(HarnessEvent.NewMcpNameChanged(it)) },
                                    placeholder = stringResource(CommandStrings.harnessMcpName),
                                )
                            },
                            CommandFormRow(stringResource(CommandStrings.harnessMcpCommand)) {
                                ReEndInput(
                                    value = state.newMcpValue,
                                    onValueChange = { onEvent(HarnessEvent.NewMcpValueChanged(it)) },
                                    placeholder = stringResource(CommandStrings.harnessMcpCommand),
                                )
                            },
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReEndButton(onClick = { onEvent(HarnessEvent.AddMcpLocal) }, size = ReEndButtonSize.Sm) {
                            Text(stringResource(CommandStrings.harnessMcpAddLocal))
                        }
                        ReEndButton(
                            onClick = { onEvent(HarnessEvent.AddMcpRemote) },
                            variant = ReEndButtonVariant.Secondary,
                            size = ReEndButtonSize.Sm,
                        ) {
                            Text(stringResource(CommandStrings.harnessMcpAddRemote))
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun HarnessSkills(state: HarnessState) {
    ReEndTacticalPanel(
        title = stringResource(CommandStrings.harnessSkillsPanel, state.skills.size),
        status = ReEndPanelStatus.Online,
        modifier = Modifier.testTag("harness_skills_list"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.skills.isEmpty()) {
                Text(
                    text = stringResource(CommandStrings.harnessNoSkills),
                    color = ReEndTheme.colors.mutedForeground,
                    style = TextStyle(fontSize = 11.sp),
                )
            }
            state.skills.forEach { skill -> SkillRow(skill) }
        }
    }
}

@Composable
private fun SkillRow(skill: SkillSummary) {
    Column(
        modifier = Modifier.fillMaxWidth().background(ReEndTheme.colors.surface1).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = skill.name.uppercase(),
                color = ReEndTheme.colors.textPrimary,
                style = sairaEntityStyle(),
            )
            if (skill.autoinvoke) {
                ReEndTacticalBadge(variant = ReEndTacticalBadgeVariant.Info) { Text("AUTO") }
            }
        }
        skill.description?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it.take(160),
                color = ReEndTheme.colors.mutedForeground,
                style = TextStyle(fontSize = 10.sp, lineHeight = 10.sp * 1.5f),
            )
        }
        skill.path?.let {
            Text(
                text = it,
                color = ReEndTheme.colors.textMuted,
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
            )
        }
    }
}

@Composable
private fun HarnessCredentials(state: HarnessState, onEvent: (HarnessEvent) -> Unit) {
    ReEndWorkBoard(
        primary = {
            ReEndTacticalPanel(
                title = stringResource(CommandStrings.harnessCredentialsPanel, state.credentials.size),
                status = ReEndPanelStatus.Online,
                modifier = Modifier.testTag("harness_credentials_list"),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.credentials.isEmpty()) {
                        Text(
                            text = stringResource(CommandStrings.harnessNoCredentials),
                            color = ReEndTheme.colors.mutedForeground,
                            style = TextStyle(fontSize = 11.sp),
                        )
                    }
                    state.credentials.forEach { credential -> CredentialRow(credential, state.busy, state.error != null, onEvent) }
                }
            }
        },
        secondary = {
            ReEndTacticalPanel(title = stringResource(CommandStrings.harnessCredentialCreate), status = ReEndPanelStatus.Online) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CommandFormLedger(
                        rows = listOf(
                            CommandFormRow(stringResource(CommandStrings.harnessCredentialIntegration)) {
                                ReEndInput(
                                    value = state.newCredentialIntegration,
                                    onValueChange = { onEvent(HarnessEvent.NewCredentialIntegrationChanged(it)) },
                                    placeholder = stringResource(CommandStrings.harnessCredentialIntegration),
                                )
                            },
                            CommandFormRow(stringResource(CommandStrings.harnessCredentialKey)) {
                                ReEndInput(
                                    value = state.newCredentialKey,
                                    onValueChange = { onEvent(HarnessEvent.NewCredentialKeyChanged(it)) },
                                    placeholder = stringResource(CommandStrings.harnessCredentialKey),
                                )
                            },
                            CommandFormRow(stringResource(CommandStrings.harnessCredentialLabel)) {
                                ReEndInput(
                                    value = state.newCredentialLabel,
                                    onValueChange = { onEvent(HarnessEvent.NewCredentialLabelChanged(it)) },
                                    placeholder = stringResource(CommandStrings.harnessCredentialLabel),
                                )
                            },
                        ),
                    )
                    ReEndButton(
                        onClick = { onEvent(HarnessEvent.CreateCredential) },
                        size = ReEndButtonSize.Sm,
                        enabled = "cred:new" !in state.busy,
                    ) { Text(stringResource(CommandStrings.harnessCredentialCreate)) }
                }
            }
        },
    )
}

@Composable
private fun CredentialRow(
    credential: CredentialSummary,
    busy: Set<String>,
    failed: Boolean,
    onEvent: (HarnessEvent) -> Unit,
) {
    DoneFlash(
        busy = "cred:${credential.id}" in busy,
        failed = failed,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = credential.label.uppercase(),
                    color = ReEndTheme.colors.textPrimary,
                    style = sairaEntityStyle(),
                )
                Text(
                    text = "${credential.integrationId.orEmpty()} · ${credential.kind.uppercase()}",
                    color = ReEndTheme.colors.mutedForeground,
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                )
            }
            if (credential.active) {
                ReEndTacticalBadge(variant = ReEndTacticalBadgeVariant.Success) { Text("ACTIVE") }
            } else {
                ReEndButton(
                    onClick = { onEvent(HarnessEvent.ActivateCredential(credential.id)) },
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Sm,
                    enabled = "cred:${credential.id}" !in busy,
                ) { Text(stringResource(CommandStrings.harnessActivate)) }
            }
            ReEndButton(
                onClick = { onEvent(HarnessEvent.RemoveCredential(credential.id)) },
                variant = ReEndButtonVariant.Ghost,
                size = ReEndButtonSize.Sm,
                enabled = "cred:${credential.id}" !in busy,
            ) { Text(stringResource(CommandStrings.harnessRemove), color = ReEndTheme.colors.red) }
        }
    }
}

@Composable
private fun HarnessPlugins(state: HarnessState, onEvent: (HarnessEvent) -> Unit) {
    ReEndTacticalPanel(
        title = stringResource(CommandStrings.harnessPluginsPanel, state.plugins.size),
        status = ReEndPanelStatus.Online,
        modifier = Modifier.testTag("harness_plugins_list"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ReEndButton(
                    onClick = { onEvent(HarnessEvent.CheckPlugin(null)) },
                    size = ReEndButtonSize.Sm,
                    enabled = "plugins" !in state.busy,
                ) { Text(stringResource(CommandStrings.harnessCheck)) }
            }
            if (state.plugins.isEmpty()) {
                Text(
                    text = stringResource(CommandStrings.harnessNoPlugins),
                    color = ReEndTheme.colors.mutedForeground,
                    style = TextStyle(fontSize = 11.sp),
                )
            }
            state.plugins.forEach { plugin -> PluginRow(plugin, state.busy, state.error != null, onEvent) }
        }
    }
}

@Composable
private fun PluginRow(plugin: HarnessPlugin, busy: Set<String>, failed: Boolean, onEvent: (HarnessEvent) -> Unit) {
    DoneFlash(
        busy = "plugin:${plugin.id}" in busy,
        failed = failed,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = plugin.id,
                    color = ReEndTheme.colors.foreground,
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                )
                Text(
                    text = "${plugin.state} · ${plugin.source}",
                    color = ReEndTheme.colors.mutedForeground,
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
                )
            }
            ReEndButton(
                onClick = { onEvent(HarnessEvent.CheckPlugin(plugin.id)) },
                variant = ReEndButtonVariant.Ghost,
                size = ReEndButtonSize.Sm,
                enabled = "plugins" !in busy,
            ) { Text(stringResource(CommandStrings.harnessCheck)) }
            ReEndButton(
                onClick = { onEvent(HarnessEvent.UpdatePlugin(plugin.id)) },
                variant = ReEndButtonVariant.Secondary,
                size = ReEndButtonSize.Sm,
                enabled = "plugin:${plugin.id}" !in busy,
            ) { Text(stringResource(CommandStrings.harnessUpdate)) }
        }
    }
}

private val HarnessTab.label: org.jetbrains.compose.resources.StringResource
    get() = when (this) {
        HarnessTab.Agents -> CommandStrings.harnessTabAgents
        HarnessTab.Models -> CommandStrings.harnessTabModels
        HarnessTab.Commands -> CommandStrings.harnessTabCommands
        HarnessTab.Mcp -> CommandStrings.harnessTabMcp
        HarnessTab.Skills -> CommandStrings.harnessTabSkills
        HarnessTab.Credentials -> CommandStrings.harnessTabCredentials
        HarnessTab.Plugins -> CommandStrings.harnessTabPlugins
        HarnessTab.System -> CommandStrings.harnessTabSystem
    }
