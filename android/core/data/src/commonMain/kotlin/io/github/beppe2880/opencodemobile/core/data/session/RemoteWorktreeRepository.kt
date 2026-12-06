package io.github.beppe2880.opencodemobile.core.data.session

import io.github.beppe2880.opencodemobile.api.models.WorktreeCreateInput
import io.github.beppe2880.opencodemobile.api.models.WorktreeRefreshRequest
import io.github.beppe2880.opencodemobile.api.models.WorktreeRemoveInput
import io.github.beppe2880.opencodemobile.core.data.ConcurrentMap
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.ProjectWorktrees
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.domain.WorktreeRepository
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Worktrees stay in memory per server and project, so the picker shows them at once and only
 * revalidates. The server has no batch call for branches: each is read once per directory and
 * kept until a refresh or a branch change.
 */
internal class RemoteWorktreeRepository(
    private val clients: OpenCodeClients,
    private val vcs: VcsRepository,
) : WorktreeRepository {
    private val inventories = ConcurrentMap<Pair<String, String>, ProjectWorktrees>()
    private val branches = ConcurrentMap<Pair<String, String>, String>()

    private fun server(): String = clients.activeIdOrNull().orEmpty()

    override fun cached(projectId: String): ProjectWorktrees? = inventories[server() to projectId]

    override suspend fun list(projectId: String): Result<ProjectWorktrees> = resultOf {
        val server = server()
        val client = clients.active()
        coroutineScope {
            // The main checkout of a project and its version control do not change: read them once.
            val known = inventories[server to projectId]?.takeIf { it.root != null }
            val project = if (known != null) {
                null
            } else {
                async { awaitBody { client.projects.projectList() }.firstOrNull { it.id == projectId } }
            }
            val saved = awaitBody { client.worktrees.worktreeList(projectId) }.map { it.directory }
            val info = project?.await()
            val inventory = ProjectWorktrees(known?.root ?: info?.canonical, saved, vcs = known?.vcs ?: info?.vcs)
            val directories = (listOfNotNull(inventory.root) + inventory.directories).distinct()
            // Outside a repository there is no branch to ask for.
            directories.filter { inventory.vcs != null && branches[server to it] == null }
                .map { directory -> async { vcs.branch(directory).getOrNull()?.current?.let { directory to it } } }
                .awaitAll()
                .filterNotNull()
                .forEach { (directory, branch) -> branches[server to directory] = branch }
            inventory.copy(branches = directories.mapNotNull { dir -> branches[server to dir]?.let { dir to it } }.toMap())
                .also { inventories[server to projectId] = it }
        }
    }

    override suspend fun refresh(projectId: String): Result<Unit> = resultOf {
        val server = server()
        awaitSuccess { clients.active().worktrees.worktreeRefresh(WorktreeRefreshRequest(projectId)) }
        // An explicit refresh also reads the branches again.
        inventories[server to projectId]?.let { known ->
            (listOfNotNull(known.root) + known.directories).forEach { branches.remove(server to it) }
        }
    }

    override suspend fun create(projectId: String, name: String): Result<String> = resultOf {
        awaitBody { clients.active().worktrees.worktreeCreate(WorktreeCreateInput(projectId, name = name)) }.directory
    }

    override suspend fun remove(serverId: String, projectId: String, directory: String, force: Boolean): Result<Unit> = resultOf {
        // A forced retry must use the same server as the original chat and ordinary removal.
        val client = clients.forServer(serverId)
        awaitSuccess { client.worktrees.worktreeRemove(WorktreeRemoveInput(projectId, directory, force)) }
        branches.remove(serverId to directory)
        inventories[serverId to projectId]?.let { known ->
            inventories[serverId to projectId] = known.copy(directories = known.directories - directory, branches = known.branches - directory)
        }
    }

    override fun branchChanged(directory: String, branch: String?) {
        val server = server()
        if (branch == null) branches.remove(server to directory) else branches[server to directory] = branch
    }
}
