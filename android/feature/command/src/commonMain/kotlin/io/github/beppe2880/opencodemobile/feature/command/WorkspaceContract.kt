package io.github.beppe2880.opencodemobile.feature.command

import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.Worktree
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

enum class WorkspaceTab { Worktrees, Vcs }

data class WorkspaceState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: UiText? = null,
    val projects: List<Project> = emptyList(),
    val selectedProjectId: String? = null,
    val worktrees: List<Worktree> = emptyList(),
    val status: String = "",
    val branches: String = "",
    val diff: String = "",
    val tab: WorkspaceTab = WorkspaceTab.Worktrees,
    val newName: String = "",
    val newBranch: String = "",
    val busy: Boolean = false,
)

sealed interface WorkspaceEvent {
    data object Back : WorkspaceEvent
    data object Refresh : WorkspaceEvent
    data class SelectProject(val id: String) : WorkspaceEvent
    data class SelectTab(val tab: WorkspaceTab) : WorkspaceEvent
    data class NameChanged(val value: String) : WorkspaceEvent
    data class BranchChanged(val value: String) : WorkspaceEvent
    data object CreateWorktree : WorkspaceEvent
    data class RemoveWorktree(val directory: String) : WorkspaceEvent
    data object RefreshWorktrees : WorkspaceEvent
    data class Status(val directory: String) : WorkspaceEvent
    data class Branches(val directory: String) : WorkspaceEvent
    data class Diff(val directory: String) : WorkspaceEvent
    data class Init(val directory: String) : WorkspaceEvent
}

sealed interface WorkspaceEffect {
    data object NavigateBack : WorkspaceEffect
}
