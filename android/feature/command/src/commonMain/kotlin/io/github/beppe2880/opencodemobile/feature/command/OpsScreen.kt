package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.inputs.ReEndInput
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndScanDivider
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.components.signature.ReEndTacticalBadgeVariant
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.components.signature.ReEndWarningBanner
import com.selios.reend.components.signature.ReEndWarningLevel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import io.github.beppe2880.opencodemobile.core.ui.text.relativeTime
import kotlin.time.Clock

@Composable
fun OpsScreen(
    state: OpsState,
    onEvent: (OpsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val now = Clock.System.now().toEpochMilliseconds()
    TacticalBackdrop(modifier = modifier.fillMaxSize(), interactive = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "OPENCODE // OPERATIONS",
                        color = colors.primary,
                        style = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.18.sp,
                        ),
                    )
                    Text(
                        text = "AUTOMATIONS · JOBS · ARTIFACTS",
                        color = colors.foreground,
                        style = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = 22.sp),
                    )
                }
                ReEndButton(
                    onClick = { onEvent(OpsEvent.Back) },
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Sm,
                ) { Text("BACK") }
            }
            state.error?.let {
                ReEndWarningBanner(level = ReEndWarningLevel.Alert) { Text(it.resolve()) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OpsTab.entries.forEach { tab ->
                    ReEndButton(
                        onClick = { onEvent(OpsEvent.SelectTab(tab)) },
                        variant = if (state.tab == tab) ReEndButtonVariant.Primary else ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = tab.name.uppercase(),
                            color = if (state.tab == tab) colors.background else colors.foreground,
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
                        )
                    }
                }
            }
            when (state.tab) {
                OpsTab.Automations -> Automations(state, now, onEvent)
                OpsTab.Jobs -> Jobs(state, onEvent)
                OpsTab.Artifacts -> Artifacts(state, onEvent)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Automations(state: OpsState, now: Long, onEvent: (OpsEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReEndTacticalPanel(title = "AUTOMATIONS / ${state.automations.size}", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.automations.isEmpty()) {
                    Text("No automations on this server.", color = ReEndTheme.colors.mutedForeground)
                }
                state.automations.forEach { automation ->
                    Column(
                        modifier = Modifier.fillMaxWidth().background(ReEndTheme.colors.surface1).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = automation.name.uppercase(),
                                    color = ReEndTheme.colors.foreground,
                                    style = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                )
                                Text(
                                    text = "${automation.status} · runs ${automation.runCount}" +
                                        (automation.nextDueAt?.let { " · next ${relativeTime(it, now)}" } ?: ""),
                                    color = ReEndTheme.colors.mutedForeground,
                                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                                )
                            }
                            ReEndTacticalBadge(
                                variant = if (automation.status == "paused") ReEndTacticalBadgeVariant.Warning else ReEndTacticalBadgeVariant.Success,
                            ) { Text(automation.status.uppercase()) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ReEndButton(
                                onClick = { onEvent(OpsEvent.ToggleAutomation(automation.id, automation.status != "paused")) },
                                variant = ReEndButtonVariant.Secondary,
                                size = ReEndButtonSize.Sm,
                                enabled = "auto:${automation.id}" !in state.busy,
                            ) { Text(if (automation.status == "paused") "RESUME" else "PAUSE") }
                            ReEndButton(
                                onClick = { onEvent(OpsEvent.DeleteAutomation(automation.id)) },
                                variant = ReEndButtonVariant.Danger,
                                size = ReEndButtonSize.Sm,
                                enabled = "auto:${automation.id}" !in state.busy,
                            ) { Text("DELETE") }
                        }
                    }
                }
            }
        }
        ReEndScanDivider(label = "NEW AUTOMATION")
        ReEndTacticalPanel(title = "TRIGGER + ACTION", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ReEndInput(
                    value = state.newAutomationName,
                    onValueChange = { onEvent(OpsEvent.AutomationNameChanged(it)) },
                    placeholder = "name",
                )
                ReEndInput(
                    value = state.newAutomationTrigger,
                    onValueChange = { onEvent(OpsEvent.AutomationTriggerChanged(it)) },
                    placeholder = "trigger JSON",
                )
                ReEndInput(
                    value = state.newAutomationAction,
                    onValueChange = { onEvent(OpsEvent.AutomationActionChanged(it)) },
                    placeholder = "action JSON",
                )
                ReEndButton(
                    onClick = { onEvent(OpsEvent.CreateAutomation) },
                    size = ReEndButtonSize.Sm,
                    enabled = "auto:new" !in state.busy,
                ) { Text("CREATE AUTOMATION") }
            }
        }
    }
}

@Composable
private fun Jobs(state: OpsState, onEvent: (OpsEvent) -> Unit) {
    ReEndTacticalPanel(title = "JOBS / ${state.jobs.size}", status = ReEndPanelStatus.Online) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.jobs.isEmpty()) {
                Text("No jobs. Generation and background work appear here.", color = ReEndTheme.colors.mutedForeground)
            }
            state.jobs.forEach { job ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = job.kind.uppercase(),
                            color = ReEndTheme.colors.foreground,
                            style = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        )
                        Text(
                            text = "${job.status} · ${job.title ?: job.id}",
                            color = ReEndTheme.colors.mutedForeground,
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                        )
                    }
                    if (job.status == "running") {
                        ReEndButton(
                            onClick = { onEvent(OpsEvent.CancelJob(job.id)) },
                            variant = ReEndButtonVariant.Danger,
                            size = ReEndButtonSize.Sm,
                            enabled = "job:${job.id}" !in state.busy,
                        ) { Text("CANCEL") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Artifacts(state: OpsState, onEvent: (OpsEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReEndTacticalPanel(title = "ARTIFACTS / ${state.artifacts.size}", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.artifacts.isEmpty()) {
                    Text("No published artifacts.", color = ReEndTheme.colors.mutedForeground)
                }
                state.artifacts.forEach { artifact ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = artifact.title.uppercase(),
                                color = ReEndTheme.colors.foreground,
                                style = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = 13.sp),
                            )
                            Text(
                                text = "${artifact.provider} · ${artifact.url}",
                                color = ReEndTheme.colors.mutedForeground,
                                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                            )
                        }
                        ReEndButton(
                            onClick = { onEvent(OpsEvent.DeleteArtifact(artifact.id)) },
                            variant = ReEndButtonVariant.Danger,
                            size = ReEndButtonSize.Sm,
                            enabled = "artifact:${artifact.id}" !in state.busy,
                        ) { Text("DELETE") }
                    }
                }
            }
        }
        ReEndTacticalPanel(title = "PUBLISH ARTIFACT", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ReEndInput(
                    value = state.newArtifactTitle,
                    onValueChange = { onEvent(OpsEvent.ArtifactTitleChanged(it)) },
                    placeholder = "title",
                )
                ReEndInput(
                    value = state.newArtifactFile,
                    onValueChange = { onEvent(OpsEvent.ArtifactFileChanged(it)) },
                    placeholder = "file name",
                )
                ReEndInput(
                    value = state.newArtifactContent,
                    onValueChange = { onEvent(OpsEvent.ArtifactContentChanged(it)) },
                    placeholder = "file content (HTML/Markdown)",
                )
                ReEndButton(
                    onClick = { onEvent(OpsEvent.CreateArtifact) },
                    size = ReEndButtonSize.Sm,
                    enabled = "artifact:new" !in state.busy,
                ) { Text("PUBLISH") }
            }
        }
    }
}
