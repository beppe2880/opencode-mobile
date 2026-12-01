package io.github.beppe2880.opencodemobile.core.domain

/** A saved worktree of a project. */
data class Worktree(val directory: String, val strategy: String?)

/** Project, worktree and VCS operations the CLI exposes under `worktree`, `vcs` and `project`. */
interface WorkspaceAdminRepository {
    suspend fun projects(): Result<List<Project>>

    suspend fun worktrees(projectId: String): Result<List<Worktree>>

    suspend fun createWorktree(
        projectId: String,
        name: String? = null,
        branch: String? = null,
        directory: String? = null,
        from: String? = null,
    ): Result<Worktree>

    suspend fun removeWorktree(projectId: String, directory: String): Result<Unit>

    suspend fun refreshWorktrees(projectId: String): Result<Unit>

    /** Pretty-printed `VcsStatus200Response`. */
    suspend fun vcsStatus(directory: String): Result<String>

    /** Pretty-printed branch list. */
    suspend fun vcsBranches(directory: String, search: String? = null): Result<String>

    /** Pretty-printed diff for [mode] (`working`, `branch`, `committed`). */
    suspend fun vcsDiff(directory: String, mode: String = "working", base: String? = null): Result<String>

    suspend fun vcsInit(directory: String): Result<Unit>

    /** Pretty-printed review base. */
    suspend fun vcsBase(directory: String): Result<String>
}
