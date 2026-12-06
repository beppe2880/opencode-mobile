package io.github.beppe2880.opencodemobile.feature.chat

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ProjectWorktrees
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.domain.WorktreeRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_remove_blocked
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch

data class WorktreePickerState(
    val projectId: String? = null,
    val currentDirectory: String = "",
    val inventory: ProjectWorktrees? = null,
    val operation: WorktreeOperation? = null,
    val creating: Boolean = false,
    val removing: String? = null,
    val forceCandidate: String? = null,
    val confirmingForce: Boolean = false,
    val destination: String? = null,
    val error: UiText? = null,
    /** The branch checked out in each worktree, once known. */
    val branches: Map<String, String> = emptyMap(),
) {
    val choices: List<String>
        get() = (listOfNotNull(inventory?.root) + inventory?.directories.orEmpty()).distinctBy(::worktreePath)

    val currentWorktree: String?
        get() = choices.filter { directory -> inside(currentDirectory, directory) }.maxByOrNull { it.length }

    fun canMoveTo(directory: String): Boolean = directory in choices && directory != currentWorktree

    fun canRemove(directory: String): Boolean {
        val root = inventory?.root ?: return false
        return directory in inventory.directories &&
            worktreePath(directory) != worktreePath(root) &&
            !inside(currentDirectory, directory)
    }
}

internal fun String.worktreeName(): String =
    trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\').ifEmpty { this }

internal fun List<String>.matchingWorktrees(query: String, branches: Map<String, String> = emptyMap()): List<IndexedValue<String>> {
    val name = query.trim()
    return withIndex().filter {
        it.value.worktreeName().contains(name, ignoreCase = true) || branches[it.value]?.contains(name, ignoreCase = true) == true
    }
}

private fun worktreePath(directory: String): String = directory.replace('\\', '/').trimEnd('/')

private fun inside(path: String, directory: String): Boolean {
    val parent = worktreePath(directory)
    val child = worktreePath(path)
    return child == parent || child.startsWith("$parent/")
}

enum class WorktreeOperation { Loading, Refreshing, Creating, Removing, Opening }

sealed interface WorktreePickerEvent {
    data class Open(val projectId: String, val currentDirectory: String) : WorktreePickerEvent
    data object Dismiss : WorktreePickerEvent
    data object Reload : WorktreePickerEvent
    data object Refresh : WorktreePickerEvent
    data object RequestCreate : WorktreePickerEvent
    data class Create(val name: String) : WorktreePickerEvent
    data class RequestRemove(val directory: String) : WorktreePickerEvent
    data object Remove : WorktreePickerEvent
    data object RequestForceRemove : WorktreePickerEvent
    data class ForceRemove(val typedName: String) : WorktreePickerEvent
    data object DismissDialog : WorktreePickerEvent
    data class Choose(val directory: String) : WorktreePickerEvent
    data object StartSession : WorktreePickerEvent
    data object MoveSession : WorktreePickerEvent
}

sealed interface WorktreePickerEffect {
    data class OpenSession(val sessionId: String) : WorktreePickerEffect
    data class MoveSession(val directory: String) : WorktreePickerEffect
}

class WorktreePickerViewModel(
    private val worktrees: WorktreeRepository,
    private val sessions: SessionRepository,
    private val vcs: VcsRepository,
    private val serverId: String,
) : BaseViewModel<WorktreePickerState, WorktreePickerEvent, WorktreePickerEffect>(WorktreePickerState()) {
    override fun onEvent(event: WorktreePickerEvent) {
        if (currentState.operation != null) return
        val project = (event as? WorktreePickerEvent.Open)?.projectId ?: currentState.projectId ?: return
        when (event) {
            is WorktreePickerEvent.Open -> {
                updateState { WorktreePickerState(projectId = project, currentDirectory = event.currentDirectory) }
                load(project)
            }
            WorktreePickerEvent.Dismiss -> updateState { WorktreePickerState() }
            WorktreePickerEvent.Reload -> load(project)
            WorktreePickerEvent.Refresh -> run(WorktreeOperation.Refreshing) {
                worktrees.refresh(project).getOrThrow()
                read(project)
            }
            WorktreePickerEvent.RequestCreate -> updateState { it.copy(creating = true, forceCandidate = null, error = null) }
            is WorktreePickerEvent.Create -> {
                val name = event.name.trim()
                if (!currentState.creating || name.isEmpty()) return
                run(WorktreeOperation.Creating) {
                    val directory = worktrees.create(project, name).getOrThrow()
                    updateState {
                        val inventory = it.inventory ?: ProjectWorktrees(null, emptyList())
                        it.copy(inventory = inventory.copy(directories = inventory.directories + directory), destination = directory)
                    }
                    loadBranches(listOf(directory))
                }
            }
            is WorktreePickerEvent.RequestRemove -> if (currentState.canRemove(event.directory)) {
                updateState { it.copy(removing = event.directory, forceCandidate = null, error = null) }
            }
            WorktreePickerEvent.Remove -> {
                val directory = currentState.removing?.takeIf(currentState::canRemove) ?: return
                remove(project, directory, force = false)
            }
            WorktreePickerEvent.RequestForceRemove -> {
                if (currentState.forceCandidate?.let(currentState::canRemove) != true) return
                updateState { it.copy(confirmingForce = true) }
            }
            is WorktreePickerEvent.ForceRemove -> {
                val directory = currentState.forceCandidate?.takeIf(currentState::canRemove) ?: return
                if (!currentState.confirmingForce || event.typedName != directory.worktreeName()) return
                remove(project, directory, force = true)
            }
            WorktreePickerEvent.DismissDialog -> updateState {
                it.copy(creating = false, removing = null, confirmingForce = false, destination = null)
            }
            is WorktreePickerEvent.Choose -> if (event.directory in currentState.choices) {
                updateState { it.copy(destination = event.directory, forceCandidate = null, error = null) }
            }
            WorktreePickerEvent.StartSession -> {
                val destination = currentState.destination?.takeIf { it in currentState.choices } ?: return
                run(WorktreeOperation.Opening) { startSession(destination) }
            }
            WorktreePickerEvent.MoveSession -> {
                val destination = currentState.destination?.takeIf(currentState::canMoveTo) ?: return
                updateState { WorktreePickerState() }
                sendEffect(WorktreePickerEffect.MoveSession(destination))
            }
        }
    }

    private fun remove(project: String, directory: String, force: Boolean) = run(WorktreeOperation.Removing) {
        worktrees.remove(serverId, project, directory, force).onFailure { error ->
            // Permission to offer force applies only to the exact checkout that Git refused.
            if (!force && error is OpenCodeError.WorktreeRemovalBlocked && currentState.canRemove(directory)) {
                updateState { it.copy(forceCandidate = directory) }
            }
        }.getOrThrow()
        updateState { state ->
            state.copy(inventory = state.inventory?.let { it.copy(directories = it.directories - directory) })
        }
    }

    private fun load(project: String) = run(WorktreeOperation.Loading) { read(project) }

    private suspend fun read(project: String) {
        val inventory = worktrees.list(project).getOrThrow()
        updateState { it.copy(inventory = inventory) }
        loadBranches(currentState.choices)
    }

    /** Branches are a detail: the list shows without them and a failure leaves the folder name alone. */
    private fun loadBranches(directories: List<String>) = viewModelScope.launch {
        val found = directories.map { directory ->
            async { vcs.branch(directory).getOrNull()?.current?.let { directory to it } }
        }.awaitAll().filterNotNull()
        if (found.isNotEmpty()) updateState { it.copy(branches = it.branches + found) }
    }

    private suspend fun startSession(directory: String) {
        val session = sessions.create(directory).getOrThrow()
        updateState { WorktreePickerState() }
        sendEffect(WorktreePickerEffect.OpenSession(session.id))
    }

    private fun run(operation: WorktreeOperation, action: suspend () -> Unit) {
        updateState {
            it.copy(
                operation = operation,
                error = null,
                creating = false,
                removing = null,
                forceCandidate = null,
                confirmingForce = false,
                destination = null,
            )
        }
        viewModelScope.launch {
            try {
                action()
            } catch (error: OpenCodeError) {
                val message = if (error is OpenCodeError.WorktreeRemovalBlocked) {
                    UiText.Resource(Res.string.chat_worktrees_remove_blocked)
                } else {
                    error.toUiText()
                }
                updateState { it.copy(error = message) }
            } finally {
                updateState { it.copy(operation = null) }
            }
        }
    }
}
