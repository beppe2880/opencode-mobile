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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.content.ReEndCodeBlock
import com.selios.reend.components.content.ReEndCodeBlockVariant
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.data.ReEndList
import com.selios.reend.components.data.ReEndListItem
import com.selios.reend.components.field.ReEndPairTitle
import com.selios.reend.components.inputs.ReEndInput
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndScanDivider
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.components.signature.ReEndWarningBanner
import com.selios.reend.components.signature.ReEndWarningLevel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import org.jetbrains.compose.resources.stringResource

@Composable
fun WorkspaceScreen(
    state: WorkspaceState,
    onEvent: (WorkspaceEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val acted = rememberActedKey()
    TacticalBackdrop(modifier = modifier.fillMaxSize(), interactive = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PowerIn(0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReEndPairTitle(
                        eyebrow = stringResource(CommandStrings.workspaceEyebrow),
                        title = stringResource(CommandStrings.workspaceTitle),
                        modifier = Modifier.weight(1f),
                    )
                    ReEndButton(
                        onClick = { onEvent(WorkspaceEvent.Back) },
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        modifier = Modifier.testTag("workspace_back"),
                    ) { Text(stringResource(CommandStrings.commandBack)) }
                }
            }
            state.error?.let {
                ReEndWarningBanner(level = ReEndWarningLevel.Alert) { Text(it.resolve()) }
            }
            PowerIn(1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReEndScanDivider(label = "PROJECT")
                    if (state.projects.isEmpty()) {
                        Text(
                            text = if (state.loading) "Loading projects…" else "No projects on this server.",
                            color = colors.mutedForeground,
                        )
                    }
                    Column(modifier = Modifier.testTag("workspace_projects_list")) {
                        state.projects.forEach { project ->
                            ReEndButton(
                                onClick = { onEvent(WorkspaceEvent.SelectProject(project.id)) },
                                variant = if (project.id == state.selectedProjectId) ReEndButtonVariant.Primary else ReEndButtonVariant.Ghost,
                                size = ReEndButtonSize.Sm,
                                modifier = Modifier.fillMaxWidth().testTag("workspace_project_" + project.id),
                            ) {
                                Text(project.displayName.uppercase())
                            }
                        }
                    }
                }
            }
            PowerIn(2) {
                Row(modifier = Modifier.fillMaxWidth().testTag("workspace_tabs"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WorkspaceTab.entries.forEach { tab ->
                        ReEndButton(
                            onClick = { onEvent(WorkspaceEvent.SelectTab(tab)) },
                            variant = if (state.tab == tab) ReEndButtonVariant.Primary else ReEndButtonVariant.Ghost,
                            size = ReEndButtonSize.Sm,
                            modifier = Modifier.testTag("workspace_tab_" + tab.name.lowercase()),
                        ) {
                            Text(tab.name.uppercase(), style = sairaTabStyle())
                        }
                    }
                }
            }
            PowerIn(3) {
                when (state.tab) {
                    WorkspaceTab.Worktrees -> Worktrees(state, acted, onEvent)
                    WorkspaceTab.Vcs -> Vcs(state, onEvent)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Worktrees(state: WorkspaceState, acted: ActedKey, onEvent: (WorkspaceEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReEndTacticalPanel(title = "WORKTREES", status = ReEndPanelStatus.Online, modifier = Modifier.testTag("workspace_worktrees_list")) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.worktrees.isEmpty()) {
                    Text("No worktrees.", color = ReEndTheme.colors.mutedForeground)
                }
                state.worktrees.forEach { worktree ->
                    DoneFlash(
                        busy = state.busy && acted.value == "wt:${worktree.directory}",
                        failed = state.error != null,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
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
                                onClick = {
                                    acted.value = "wt:${worktree.directory}"
                                    onEvent(WorkspaceEvent.RemoveWorktree(worktree.directory))
                                },
                                variant = ReEndButtonVariant.Danger,
                                size = ReEndButtonSize.Sm,
                                modifier = Modifier.testTag("workspace_remove_worktree"),
                            ) { Text("REMOVE") }
                        }
                    }
                }
                ReEndButton(
                    onClick = { onEvent(WorkspaceEvent.RefreshWorktrees) },
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Sm,
                    modifier = Modifier.testTag("workspace_refresh_worktrees"),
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
                ReEndButton(
                    onClick = { onEvent(WorkspaceEvent.CreateWorktree) },
                    size = ReEndButtonSize.Sm,
                    modifier = Modifier.testTag("workspace_create_worktree"),
                ) {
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
                        modifier = Modifier.testTag("workspace_vcs_status"),
                    ) { Text("STATUS") }
                    ReEndButton(
                        onClick = { onEvent(WorkspaceEvent.Branches(directory)) },
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        enabled = directory.isNotEmpty(),
                        modifier = Modifier.testTag("workspace_vcs_branches"),
                    ) { Text("BRANCHES") }
                    ReEndButton(
                        onClick = { onEvent(WorkspaceEvent.Diff(directory)) },
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                        enabled = directory.isNotEmpty(),
                        modifier = Modifier.testTag("workspace_vcs_diff"),
                    ) { Text("DIFF") }
                    ReEndButton(
                        onClick = { onEvent(WorkspaceEvent.Init(directory)) },
                        variant = ReEndButtonVariant.Ghost,
                        size = ReEndButtonSize.Sm,
                        enabled = directory.isNotEmpty(),
                        modifier = Modifier.testTag("workspace_vcs_init"),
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
