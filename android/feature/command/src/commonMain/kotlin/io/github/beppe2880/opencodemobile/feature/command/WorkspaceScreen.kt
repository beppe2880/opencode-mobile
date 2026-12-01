package io.github.beppe2880.opencodemobile.feature.command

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
import com.selios.reend.components.content.ReEndCodeBlock
import com.selios.reend.components.content.ReEndCodeBlockVariant
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.inputs.ReEndInput
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndScanDivider
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.components.signature.ReEndWarningBanner
import com.selios.reend.components.signature.ReEndWarningLevel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop

@Composable
fun WorkspaceScreen(
    state: WorkspaceState,
    onEvent: (WorkspaceEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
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
                        text = "OPENCODE // WORKSPACE",
                        color = colors.primary,
                        style = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.18.sp,
                        ),
                    )
                    Text(
                        text = "PROJECTS + WORKTREES",
                        color = colors.foreground,
                        style = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = 24.sp),
                    )
                }
                ReEndButton(
                    onClick = { onEvent(WorkspaceEvent.Back) },
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Sm,
                ) { Text("BACK") }
            }
            state.error?.let {
                ReEndWarningBanner(level = ReEndWarningLevel.Alert) { Text(it.resolve()) }
            }
            ReEndScanDivider(label = "PROJECT")
            if (state.projects.isEmpty()) {
                Text(
                    text = if (state.loading) "Loading projects…" else "No projects on this server.",
                    color = colors.mutedForeground,
                )
            }
            state.projects.forEach { project ->
                ReEndButton(
                    onClick = { onEvent(WorkspaceEvent.SelectProject(project.id)) },
                    variant = if (project.id == state.selectedProjectId) ReEndButtonVariant.Primary else ReEndButtonVariant.Ghost,
                    size = ReEndButtonSize.Sm,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(project.displayName.uppercase())
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WorkspaceTab.entries.forEach { tab ->
                    ReEndButton(
                        onClick = { onEvent(WorkspaceEvent.SelectTab(tab)) },
                        variant = if (state.tab == tab) ReEndButtonVariant.Primary else ReEndButtonVariant.Ghost,
                        size = ReEndButtonSize.Sm,
                    ) {
                        Text(tab.name.uppercase(), style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp))
                    }
                }
            }
            when (state.tab) {
                WorkspaceTab.Worktrees -> Worktrees(state, onEvent)
                WorkspaceTab.Vcs -> Vcs(state, onEvent)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Worktrees(state: WorkspaceState, onEvent: (WorkspaceEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReEndTacticalPanel(title = "WORKTREES", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.worktrees.isEmpty()) {
                    Text("No worktrees.", color = ReEndTheme.colors.mutedForeground)
                }
                state.worktrees.forEach { worktree ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                worktree.directory.substringAfterLast('/').ifEmpty { worktree.directory },
                                color = ReEndTheme.colors.foreground,
                                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                            )
                            Text(
                                worktree.directory,
                                color = ReEndTheme.colors.mutedForeground,
                                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
                            )
                        }
                        ReEndButton(
                            onClick = { onEvent(WorkspaceEvent.RemoveWorktree(worktree.directory)) },
                            variant = ReEndButtonVariant.Danger,
                            size = ReEndButtonSize.Sm,
                        ) { Text("REMOVE") }
                    }
                }
                ReEndButton(
                    onClick = { onEvent(WorkspaceEvent.RefreshWorktrees) },
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Sm,
                ) { Text("REFRESH LIST") }
            }
        }
        ReEndTacticalPanel(title = "NEW WORKTREE", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ReEndInput(
                    value = state.newName,
                    onValueChange = { onEvent(WorkspaceEvent.NameChanged(it)) },
                    placeholder = "name",
                )
                ReEndInput(
                    value = state.newBranch,
                    onValueChange = { onEvent(WorkspaceEvent.BranchChanged(it)) },
                    placeholder = "branch (optional)",
                )
                ReEndButton(onClick = { onEvent(WorkspaceEvent.CreateWorktree) }, size = ReEndButtonSize.Sm) {
                    Text("CREATE")
                }
            }
        }
    }
}

@Composable
private fun Vcs(state: WorkspaceState, onEvent: (WorkspaceEvent) -> Unit) {
    val directory = state.projects.firstOrNull { it.id == state.selectedProjectId }?.directory.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReEndTacticalPanel(title = "VCS CONTROL", status = ReEndPanelStatus.Online) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    directory.ifEmpty { "Select a project" },
                    color = ReEndTheme.colors.mutedForeground,
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReEndButton(
                        onClick = { onEvent(WorkspaceEvent.Status(directory)) },
                        size = ReEndButtonSize.Sm,
                        enabled = directory.isNotEmpty(),
                    ) { Text("STATUS") }
                    ReEndButton(
                        onClick = { onEvent(WorkspaceEvent.Branches(directory)) },
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        enabled = directory.isNotEmpty(),
                    ) { Text("BRANCHES") }
                    ReEndButton(
                        onClick = { onEvent(WorkspaceEvent.Diff(directory)) },
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        enabled = directory.isNotEmpty(),
                    ) { Text("DIFF") }
                    ReEndButton(
                        onClick = { onEvent(WorkspaceEvent.Init(directory)) },
                        variant = ReEndButtonVariant.Ghost,
                        size = ReEndButtonSize.Sm,
                        enabled = directory.isNotEmpty(),
                    ) { Text("INIT") }
                }
            }
        }
        if (state.status.isNotEmpty()) {
            ReEndTacticalPanel(title = "VCS STATUS", status = ReEndPanelStatus.Online) {
                ReEndCodeBlock(
                    code = state.status,
                    language = "json",
                    title = "status.json",
                    showLineNumbers = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (state.diff.isNotEmpty()) {
            ReEndTacticalPanel(title = "VCS OUTPUT", status = ReEndPanelStatus.Online) {
                ReEndCodeBlock(
                    code = state.diff,
                    language = "diff",
                    title = "vcs.txt",
                    variant = ReEndCodeBlockVariant.Terminal,
                    showLineNumbers = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
