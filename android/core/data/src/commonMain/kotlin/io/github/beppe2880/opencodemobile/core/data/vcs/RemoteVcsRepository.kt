package io.github.beppe2880.opencodemobile.core.data.vcs

import io.github.beppe2880.opencodemobile.api.models.VcsFileStatus
import io.github.beppe2880.opencodemobile.api.models.VcsMode
import io.github.beppe2880.opencodemobile.core.data.ConcurrentMap
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.VcsBranch
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain
import kotlinx.coroutines.delay

/**
 * The server starts watching a project's repository on the first request for it and answers
 * without a provider until then (under a second), so a missing provider is asked again
 * [warmUpRetries] times before the directory counts as not being a repository.
 */
internal class RemoteVcsRepository(
    private val clients: OpenCodeClients,
    private val warmUpRetries: Int = WARM_UP_RETRIES,
    private val warmUpDelayMs: Long = WARM_UP_DELAY_MS,
) : VcsRepository {

    /** Where each directory asked for is inside its repository, so a folder of the browser costs one request. */
    private val insideRoots = ConcurrentMap<String, String>()

    override suspend fun branch(directory: String): Result<VcsBranch?> = resultOf {
        var branch: VcsBranch? = null
        for (attempt in 0..warmUpRetries) {
            if (attempt > 0) delay(warmUpDelayMs)
            branch = awaitBody { clients.active().vcs.vcsGet(locationDirectory = directory) }.data.toDomain()
            if (branch != null) break
        }
        branch
    }

    override suspend fun changedFiles(directory: String): Result<List<String>> = resultOf {
        awaitBody { clients.active().vcs.vcsStatus(locationDirectory = directory) }.data.map { it.file }
    }

    override suspend fun workingChanges(directory: String): Result<List<FileDiff>> = resultOf {
        awaitBody { clients.active().vcs.vcsDiff(VcsMode.WORKING, locationDirectory = directory, context = DIFF_CONTEXT_LINES.toString()) }
            .data.map { it.toDomain() }
    }

    override suspend fun fileChanges(directory: String): Result<List<FileChange>> = resultOf {
        val inside = insideRepository(directory) ?: return@resultOf emptyList()
        awaitBody { clients.active().vcs.vcsStatus(locationDirectory = directory) }.data.mapNotNull { status ->
            val file = status.file.replace('\\', '/')
            val path = if (inside.isEmpty()) file else file.removePrefix("$inside/").takeIf { it != file } ?: return@mapNotNull null
            FileChange(path, status.status.toKind(), status.additions.toInt(), status.deletions.toInt())
        }
    }

    override suspend fun fileDiff(directory: String, path: String): Result<FileDiff?> = resultOf {
        val inside = insideRepository(directory) ?: return@resultOf null
        val file = if (inside.isEmpty()) path else "$inside/$path"
        val diff = workingDiff(directory, file)
        val folder = path.substringBeforeLast('/', "")
        val leftOut = diff != null && !diff.hasLines && diff.additions + diff.deletions > 0
        // The server stops adding patches past a total size, so one huge file leaves out the small ones
        // after it: the file's own folder has fewer. A deleted file's folder may be gone too.
        val narrower = if (leftOut && folder.isNotEmpty()) diffInFolder("${directory.trimEnd('/', '\\')}/$folder", file) else null
        (narrower?.takeIf { it.hasLines } ?: diff)?.copy(path = path)
    }

    private suspend fun diffInFolder(folder: String, file: String): FileDiff? = resultOf {
        if (branch(folder).getOrThrow() == null) null else workingDiff(folder, file)
    }.getOrNull()

    /** The change of [file], a path from the repository root, among those of [directory]. */
    private suspend fun workingDiff(directory: String, file: String): FileDiff? =
        workingChanges(directory).getOrThrow().firstOrNull { it.path.replace('\\', '/') == file }

    /** Where [directory] is inside its repository ([pathInside]); null outside one. */
    private suspend fun insideRepository(directory: String): String? {
        val api = clients.active()
        val key = "${api.baseUrl}\u0000$directory"
        insideRoots[key]?.let { return it }
        // The server reports no changes until it watches the repository, and the branch waits for that.
        if (branch(directory).getOrThrow() == null) return null
        val root = awaitBody { api.locations.locationGet(locationDirectory = directory) }.project.directory
        return pathInside(root, directory).also { insideRoots[key] = it }
    }

    private companion object {
        const val WARM_UP_RETRIES = 2
        const val WARM_UP_DELAY_MS = 1_000L
        const val DIFF_CONTEXT_LINES = 3
    }
}

/**
 * Where [directory] is inside the repository at [root], as a relative path ("" at the root): the
 * server reports changes from the root, the file browser lists from the session's directory.
 */
internal fun pathInside(root: String, directory: String): String {
    val base = comparablePath(root)
    val dir = comparablePath(directory)
    return if (base.isNotEmpty() && dir.startsWith("$base/")) dir.removePrefix("$base/") else ""
}

/** [path] with `/` separators, no trailing one, and a Windows drive letter in one case ("C:" and "c:" are the same drive). */
private fun comparablePath(path: String): String {
    val slashes = path.replace('\\', '/').trimEnd('/')
    val drive = slashes.length >= 2 && slashes[1] == ':' && slashes[0].isLetter()
    return if (drive) slashes[0].lowercaseChar() + slashes.substring(1) else slashes
}

private fun VcsFileStatus.Status.toKind(): FileChangeKind = when (this) {
    VcsFileStatus.Status.ADDED -> FileChangeKind.Added
    VcsFileStatus.Status.DELETED -> FileChangeKind.Deleted
    VcsFileStatus.Status.MODIFIED -> FileChangeKind.Modified
}
