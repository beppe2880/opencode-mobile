package io.github.beppe2880.opencodemobile.core.data.workspace

import io.github.beppe2880.opencodemobile.api.models.VcsBase200Response
import io.github.beppe2880.opencodemobile.api.models.VcsBranchList200Response
import io.github.beppe2880.opencodemobile.api.models.VcsDiff200Response
import io.github.beppe2880.opencodemobile.api.models.VcsMode
import io.github.beppe2880.opencodemobile.api.models.VcsStatus200Response
import io.github.beppe2880.opencodemobile.api.models.WorktreeCreateInput
import io.github.beppe2880.opencodemobile.api.models.WorktreeRefreshRequest
import io.github.beppe2880.opencodemobile.api.models.WorktreeRemoveInput
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.Worktree
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain
import kotlinx.serialization.json.Json

internal class RemoteWorkspaceAdminRepository(
    private val clients: OpenCodeClients,
) : WorkspaceAdminRepository {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
    }

    override suspend fun projects(): Result<List<Project>> = resultOf {
        awaitBody { clients.active().projects.projectList() }.map { it.toDomain() }
    }

    override suspend fun worktrees(projectId: String): Result<List<Worktree>> = resultOf {
        awaitBody { clients.active().worktrees.worktreeList(projectId) }
            .map { Worktree(it.directory.orEmpty(), it.strategy) }
    }

    override suspend fun createWorktree(
        projectId: String,
        name: String?,
        branch: String?,
        directory: String?,
        from: String?,
    ): Result<Worktree> = resultOf {
        val info = awaitBody {
            clients.active().worktrees.worktreeCreate(
                WorktreeCreateInput(projectID = projectId, from = from, branch = branch, directory = directory, name = name),
            )
        }
        Worktree(info.directory.orEmpty(), strategy = null)
    }

    override suspend fun removeWorktree(projectId: String, directory: String): Result<Unit> = resultOf {
        awaitSuccess {
            clients.active().worktrees.worktreeRemove(
                WorktreeRemoveInput(projectID = projectId, directory = directory, force = false),
            )
        }
    }

    override suspend fun refreshWorktrees(projectId: String): Result<Unit> = resultOf {
        awaitSuccess { clients.active().worktrees.worktreeRefresh(WorktreeRefreshRequest(projectID = projectId)) }
    }

    override suspend fun vcsStatus(directory: String): Result<String> = resultOf {
        val response = awaitBody { clients.active().vcs.vcsStatus(locationDirectory = directory) }
        json.encodeToString(VcsStatus200Response.serializer(), response)
    }

    override suspend fun vcsBranches(directory: String, search: String?): Result<String> = resultOf {
        val response = awaitBody {
            clients.active().vcs.vcsBranchList(locationDirectory = directory, search = search)
        }
        json.encodeToString(VcsBranchList200Response.serializer(), response)
    }

    override suspend fun vcsDiff(directory: String, mode: String, base: String?): Result<String> = resultOf {
        val vcsMode = VcsMode.entries.firstOrNull { it.value == mode } ?: VcsMode.WORKING
        val response = awaitBody {
            clients.active().vcs.vcsDiff(mode = vcsMode, locationDirectory = directory, base = base)
        }
        json.encodeToString(VcsDiff200Response.serializer(), response)
    }

    override suspend fun vcsInit(directory: String): Result<Unit> = resultOf {
        awaitSuccess { clients.active().vcs.vcsInit(locationDirectory = directory) }
    }

    override suspend fun vcsBase(directory: String): Result<String> = resultOf {
        val response = awaitBody { clients.active().vcs.vcsBase(locationDirectory = directory) }
        json.encodeToString(VcsBase200Response.serializer(), response)
    }
}
