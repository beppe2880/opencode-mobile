package io.github.beppe2880.opencodemobile.core.domain

/** A folder on the server's machine with its child folders, for picking a new session's directory. */
data class FolderListing(val path: String, val parent: String?, val folders: List<String>)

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

/** A file the server found under a directory. */
data class FoundFile(val path: String, val type: String, val size: Long?)

interface FileRepository {
    /**
     * Reads [path] (absolute, or relative to [directory]) from the server, up to a few hundred
     * kilobytes. Fails with [OpenCodeError.NotFound] when the file does not exist.
     */
    suspend fun read(directory: String, path: String): Result<FileContent>

    /** Overwrites or creates [path] with [text]; the server writes it on its own machine. */
    suspend fun write(directory: String, path: String, text: String): Result<Unit> =
        Result.failure(OpenCodeError.NotFound("Writing files is not available"))

    /** Case-insensitive substring search for files and folders below [directory]. */
    suspend fun find(directory: String, query: String, limit: Int = 100): Result<List<FoundFile>> =
        Result.success(emptyList())

    /** Subscribes [path] to change events; pair with [unwatch] when the viewer closes. */
    suspend fun watch(directory: String, path: String): Result<Unit> = Result.success(Unit)

    suspend fun unwatch(directory: String, path: String): Result<Unit> = Result.success(Unit)
}
