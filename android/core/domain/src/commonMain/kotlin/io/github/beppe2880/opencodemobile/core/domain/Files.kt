package io.github.beppe2880.opencodemobile.core.domain

/** A folder on the server's machine with its child folders, for picking a new session's directory. */
data class FolderListing(val path: String, val parent: String?, val folders: List<String>)

/** A direct child in a session's workspace. [path] is relative to the workspace root. */
data class WorkspaceEntry(val path: String, val isDirectory: Boolean) {
    val name: String get() = path.substringAfterLast('/')
}

/** A file read from the server, as much of it as the viewer shows. */
sealed interface FileContent {
    /** Total size of the file in bytes. */
    val size: Long

    /** [truncated]: only the start of the file was read. */
    data class Text(val text: String, override val size: Long, val truncated: Boolean) : FileContent

    class Image(val bytes: ByteArray, val mime: String, override val size: Long) : FileContent

    /** Not text and not an image the viewer can show. */
    data class Binary(val mime: String, override val size: Long) : FileContent
}

/** Bytes [received] of a file being downloaded, out of [total] when the server told it. */
data class FileProgress(val received: Long, val total: Long?)

/** A folder listing saved on this device by an earlier [FileRepository.list], [savedAt] in epoch milliseconds. */
data class SavedListing(val entries: List<WorkspaceEntry>, val savedAt: Long)

/** What Git ignores, relative to the workspace root; an ignored folder stands for all it holds. */
data class IgnoredPaths(val paths: Set<String> = emptySet()) {
    operator fun contains(path: String): Boolean {
        if (paths.isEmpty()) return false
        var current = path
        while (current.isNotEmpty()) {
            if (current in paths) return true
            current = current.substringBeforeLast('/', "")
        }
        return false
    }
}

interface FileRepository {
    /**
     * Lists a workspace folder identified by its root-relative [folder], or an empty string for the root.
     * A listing read from the server is saved for [savedList].
     */
    suspend fun list(directory: String, folder: String): Result<List<WorkspaceEntry>>

    /**
     * The listing of [folder] last read from the active server, kept on this device so the folder opens
     * at once and while the server is unreachable; null when none was saved.
     */
    suspend fun savedList(directory: String, folder: String): SavedListing? = null

    /** The children of [folder] like [list], without saving them: for looking into a folder that is not opened. */
    suspend fun peek(directory: String, folder: String): Result<List<WorkspaceEntry>> = list(directory, folder)

    /**
     * What the project's own Git rules ignore in [folder] and below; nothing outside a repository or
     * on a server without Git.
     */
    suspend fun ignored(directory: String, folder: String): Result<IgnoredPaths> = Result.success(IgnoredPaths())

    /** The last answer of [ignored] for [folder] or the closest folder above it, known without asking. */
    fun knownIgnored(directory: String, folder: String): IgnoredPaths = IgnoredPaths()

    /**
     * Reads [path] (absolute, or relative to [directory]) from the server, up to a few hundred
     * kilobytes. Fails with [OpenCodeError.NotFound] when the file does not exist.
     */
    suspend fun read(directory: String, path: String): Result<FileContent>

    /**
     * The whole of [path] on this device, for a preview, a player or another app: a [CachedMedia] URI,
     * or a `data:` one in the demo. It is streamed to the media cache, never held in memory, and
     * [onProgress] follows it from a background thread; cancelling the call stops the download.
     *
     * [content] is a [CachedMedia] URI of the file read earlier: used without the server while it is
     * still cached, and the only source when [path] is blank. Fails with [OpenCodeError.TooLarge]
     * above [maxBytes].
     */
    suspend fun localCopy(
        directory: String,
        path: String,
        content: String? = null,
        maxBytes: Long = MAX_PREVIEW_BYTES,
        onProgress: (FileProgress) -> Unit = {},
    ): Result<String>

    /**
     * Opens [path] to be read in pieces, without downloading it: for a video or an audio file.
     * [content] is a [CachedMedia] URI of the file read earlier: used while it is still cached, and
     * the only source when [path] is blank.
     */
    suspend fun open(directory: String, path: String, content: String? = null): Result<FileReader> =
        Result.failure(OpenCodeError.NotFound("The file cannot be read in pieces"))

    companion object {
        /** Files up to this size are downloaded to be previewed. */
        const val MAX_PREVIEW_BYTES = 200L * 1024 * 1024

        /** Files up to this size are downloaded to be shared or saved; the media cache holds little more. */
        const val MAX_SHARE_BYTES = 450L * 1024 * 1024
    }
}
