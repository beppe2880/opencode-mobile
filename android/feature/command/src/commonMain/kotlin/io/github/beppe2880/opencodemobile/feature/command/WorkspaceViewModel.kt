package io.github.beppe2880.opencodemobile.feature.command

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceAdminRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.launch

class WorkspaceViewModel(
    private val workspace: WorkspaceAdminRepository,
) : BaseViewModel<WorkspaceState, WorkspaceEvent, WorkspaceEffect>(WorkspaceState()) {

    init {
        load()
    }

    override fun onEvent(event: WorkspaceEvent) {
        when (event) {
            WorkspaceEvent.Back -> sendEffect(WorkspaceEffect.NavigateBack)
            WorkspaceEvent.Refresh -> load()
            is WorkspaceEvent.SelectProject -> selectProject(event.id)
            is WorkspaceEvent.SelectTab -> updateState { it.copy(tab = event.tab) }
            is WorkspaceEvent.NameChanged -> updateState { it.copy(newName = event.value) }
            is WorkspaceEvent.BranchChanged -> updateState { it.copy(newBranch = event.value) }
            WorkspaceEvent.CreateWorktree -> createWorktree()
            is WorkspaceEvent.RemoveWorktree -> runBusy { workspace.removeWorktree(currentProject(), event.directory) }
            WorkspaceEvent.RefreshWorktrees -> runBusy { workspace.refreshWorktrees(currentProject()) }
            is WorkspaceEvent.Status -> runVcs { workspace.vcsStatus(event.directory) }
            is WorkspaceEvent.Branches -> runVcs { workspace.vcsBranches(event.directory) }
            is WorkspaceEvent.Diff -> runVcs { workspace.vcsDiff(event.directory) }
            is WorkspaceEvent.Init -> runBusy { workspace.vcsInit(event.directory) }
        }
    }

    private fun currentProject(): String = currentState.selectedProjectId.orEmpty()

    private fun selectProject(id: String) {
        updateState { it.copy(selectedProjectId = id, worktrees = emptyList()) }
        loadWorktrees(id)
    }

    private fun createWorktree() {
        val projectId = currentProject()
        if (projectId.isEmpty()) return
        val name = currentState.newName.trim().takeIf { it.isNotEmpty() }
        val branch = currentState.newBranch.trim().takeIf { it.isNotEmpty() }
        if (name == null && branch == null) return
        viewModelScope.launch {
            updateState { it.copy(busy = true, error = null) }
            val result = workspace.createWorktree(projectId = projectId, name = name, branch = branch)
            updateState {
                it.copy(
                    busy = false,
                    newName = "",
                    newBranch = "",
                    error = result.exceptionOrNull()?.toUiText(),
                )
            }
            loadWorktrees(projectId)
        }
    }

    private fun runBusy(action: suspend () -> Result<*>) {
        if (currentState.busy) return
        viewModelScope.launch {
            updateState { it.copy(busy = true, error = null) }
            val result = action()
            updateState { it.copy(busy = false, error = result.exceptionOrNull()?.toUiText()) }
            loadWorktrees(currentProject())
        }
    }

    private fun runVcs(action: suspend () -> Result<String>) {
        viewModelScope.launch {
            updateState { it.copy(busy = true, error = null) }
            val result = action()
            updateState {
                val error = result.exceptionOrNull()?.toUiText()
                val text = result.getOrElse { it.message ?: "Unavailable" }
                when (it.tab) {
                    WorkspaceTab.Vcs -> it.copy(busy = false, error = error, diff = text)
                    WorkspaceTab.Worktrees -> it.copy(busy = false, error = error, status = text)
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            updateState { it.copy(refreshing = !it.loading, error = null) }
            val result = workspace.projects()
            val projects = result.getOrElse { emptyList() }
            val selected = currentState.selectedProjectId?.takeIf { id -> projects.any { it.id == id } }
                ?: projects.firstOrNull()?.id
            updateState {
                it.copy(
                    loading = false,
                    refreshing = false,
                    projects = projects,
                    selectedProjectId = selected,
                    error = result.exceptionOrNull()?.toUiText(),
                )
            }
            selected?.let { loadWorktrees(it) }
        }
    }

    private fun loadWorktrees(projectId: String) {
        if (projectId.isEmpty()) return
        viewModelScope.launch {
            val result = workspace.worktrees(projectId)
            updateState {
                it.copy(
                    worktrees = result.getOrElse { emptyList() },
                    error = result.exceptionOrNull()?.toUiText() ?: it.error,
                )
            }
        }
    }
}
