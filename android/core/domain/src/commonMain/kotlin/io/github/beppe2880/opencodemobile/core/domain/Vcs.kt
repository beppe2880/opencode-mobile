package io.github.beppe2880.opencodemobile.core.domain

/** The branch a project is on; [current] is null on a detached HEAD. */
data class VcsBranch(val current: String?, val default: String?)

/** How a file differs from the last commit; a new untracked file counts as [Added]. */
enum class FileChangeKind { Added, Deleted, Modified }

/** An uncommitted change of one file: [path], the lines added and the lines removed. */
data class FileChange(val path: String, val kind: FileChangeKind, val additions: Int, val deletions: Int)

interface VcsRepository {
    /** The branch of [directory]; null when it is not in a repository. */
    suspend fun branch(directory: String): Result<VcsBranch?>

    /** Files with uncommitted changes in [directory]'s working copy; empty without a repository. */
    suspend fun changedFiles(directory: String): Result<List<String>>

    /** The uncommitted changes of [directory] with unified diffs, like [changedFiles]; empty without a repository. */
    suspend fun workingChanges(directory: String): Result<List<FileDiff>>

    /**
     * The uncommitted changes inside [directory], with paths relative to it like the file browser's
     * (the server reports them from the repository root); empty when it is not in a repository.
     */
    suspend fun fileChanges(directory: String): Result<List<FileChange>>

    /**
     * The uncommitted change of one file with its unified diff; [path] is relative to [directory], as in
     * [fileChanges]. Null when the file has none or [directory] is not in a repository.
     */
    suspend fun fileDiff(directory: String, path: String): Result<FileDiff?> = Result.success(null)
}
