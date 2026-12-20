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

/** A folder listing saved on this device by an earlier [FileRepository.list], [savedAt] in epoch milliseconds. */
data class SavedListing(val entries: List<WorkspaceEntry>, val savedAt: Long)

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

    /**
     * Reads [path] (absolute, or relative to [directory]) from the server, up to a few hundred
     * kilobytes. Fails with [OpenCodeError.NotFound] when the file does not exist.
     */
    suspend fun read(directory: String, path: String): Result<FileContent>
}
