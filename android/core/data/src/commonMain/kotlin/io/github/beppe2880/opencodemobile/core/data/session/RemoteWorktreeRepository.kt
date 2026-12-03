package io.github.beppe2880.opencodemobile.core.data.session

import io.github.beppe2880.opencodemobile.api.models.WorktreeCreateInput
import io.github.beppe2880.opencodemobile.api.models.WorktreeRefreshRequest
import io.github.beppe2880.opencodemobile.api.models.WorktreeRemoveInput
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.ProjectWorktrees
import io.github.beppe2880.opencodemobile.core.domain.WorktreeRepository
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

internal class RemoteWorktreeRepository(private val clients: OpenCodeClients) : WorktreeRepository {
    override suspend fun list(projectId: String): Result<ProjectWorktrees> = resultOf {
        val client = clients.active()
        coroutineScope {
            val root = async { awaitBody { client.projects.projectList() }.firstOrNull { it.id == projectId }?.canonical }
            val saved = awaitBody { client.worktrees.worktreeList(projectId) }
            ProjectWorktrees(root.await(), saved.map { it.directory })
        }
    }

    override suspend fun refresh(projectId: String): Result<Unit> = resultOf {
        awaitSuccess { clients.active().worktrees.worktreeRefresh(WorktreeRefreshRequest(projectId)) }
    }

    override suspend fun create(projectId: String, name: String): Result<String> = resultOf {
        awaitBody { clients.active().worktrees.worktreeCreate(WorktreeCreateInput(projectId, name = name)) }.directory
    }

    override suspend fun remove(serverId: String, projectId: String, directory: String, force: Boolean): Result<Unit> = resultOf {
        // A forced retry must use the same server as the original chat and ordinary removal.
        val client = clients.forServer(serverId)
        awaitSuccess { client.worktrees.worktreeRemove(WorktreeRemoveInput(projectId, directory, force)) }
    }
}
