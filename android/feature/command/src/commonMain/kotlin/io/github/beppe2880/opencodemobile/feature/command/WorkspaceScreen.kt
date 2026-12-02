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
import com.selios.reend.components.field.ReEndPageHeader
import com.selios.reend.components.field.ReEndWorkBoard
import com.selios.reend.components.inputs.ReEndInput
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.components.signature.ReEndWarningBanner
import com.selios.reend.components.signature.ReEndWarningLevel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import org.jetbrains.compose.resources.stringResource

/**
 * Workspace — console subpage: merged header with the selected project and worktree
 * count, underline tabs, the project board and 3:2 work boards with form ledgers.
 */
@Composable
fun WorkspaceScreen(
    state: WorkspaceState,
    onEvent: (WorkspaceEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val acted = rememberActedKey()
    val selectedProject = state.projects.firstOrNull { it.id == state.selectedProjectId }
    TacticalBackdrop(modifier = modifier.fillMaxSize(), interactive = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()),
        ) {
            ReEndPageHeader(
                eyebrow = stringResource(CommandStrings.workspaceEyebrow),
                title = stringResource(CommandStrings.workspaceTitle),
                fields = listOf(
                    selectedProject?.displayName ?: "—",
                    state.worktrees.size.toString(),
                ),
                back = { onEvent(WorkspaceEvent.Back) },
                backTestTag = "workspace_back",
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.error?.let {
                    ReEndWarningBanner(level = ReEndWarningLevel.Alert) { Text(it.resolve()) }
                }
                PowerIn(0) { WorkspaceProjects(state, onEvent) }
                PowerIn(1) { WorkspaceTabs(state, onEvent) }
                PowerIn(2) {
                    when (state.tab) {
                        WorkspaceTab.Worktrees -> Worktrees(state, acted, onEvent)
                        WorkspaceTab.Vcs -> Vcs(state, onEvent)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun WorkspaceProjects(state: WorkspaceState, onEvent: (WorkspaceEvent) -> Unit) {
    val colors = ReEndTheme.colors
    ReEndTacticalPanel(title = "PROJECT", status = ReEndPanelStatus.Online) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
}

@Composable
private fun WorkspaceTabs(state: WorkspaceState, onEvent: (WorkspaceEvent) -> Unit) {
    CommandUnderlineTabs(
        options = WorkspaceTab.entries.map { tab -> CommandTabOption(tab.name.lowercase(), tab.name.uppercase()) },
        selectedId = state.tab.name.lowercase(),
        onSelect = { option ->
            WorkspaceTab.entries.firstOrNull { it.name.lowercase() == option.id }?.let { onEvent(WorkspaceEvent.SelectTab(it)) }
        },
        tagPrefix = "workspace",
    )
}

@Composable
private fun Worktrees(state: WorkspaceState, acted: ActedKey, onEvent: (WorkspaceEvent) -> Unit) {
    ReEndWorkBoard(
        primary = {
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
        },
        secondary = {
            ReEndTacticalPanel(title = "NEW WORKTREE", status = ReEndPanelStatus.Online) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CommandFormLedger(
                        rows = listOf(
                            CommandFormRow(stringResource(CommandStrings.fieldName)) {
                                ReEndInput(
                                    value = state.newName,
                                    onValueChange = { onEvent(WorkspaceEvent.NameChanged(it)) },
                                    placeholder = stringResource(CommandStrings.fieldName),
                                )
                            },
                            CommandFormRow(stringResource(CommandStrings.fieldBranch)) {
                                ReEndInput(
                                    value = state.newBranch,
                                    onValueChange = { onEvent(WorkspaceEvent.BranchChanged(it)) },
                                    placeholder = stringResource(CommandStrings.fieldBranch),
                                )
                            },
                        ),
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
        },
    )
}

@Composable
private fun Vcs(state: WorkspaceState, onEvent: (WorkspaceEvent) -> Unit) {
    val directory = state.projects.firstOrNull { it.id == state.selectedProjectId }?.directory.orEmpty()
    if (state.diff.isEmpty()) {
        VcsControl(directory, state.status, onEvent)
    } else {
        ReEndWorkBoard(
            primary = { VcsControl(directory, state.status, onEvent) },
            secondary = {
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
            },
        )
    }
}

@Composable
private fun VcsControl(directory: String, status: String, onEvent: (WorkspaceEvent) -> Unit) {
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
        if (status.isNotEmpty()) {
            ReEndTacticalPanel(title = "VCS STATUS", status = ReEndPanelStatus.Online) {
                ReEndCodeBlock(
                    code = status,
                    language = "json",
                    title = "status.json",
                    showLineNumbers = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
