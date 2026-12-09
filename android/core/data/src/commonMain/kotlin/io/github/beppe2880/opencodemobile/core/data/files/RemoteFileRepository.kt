package io.github.beppe2880.opencodemobile.core.data.files

import io.github.beppe2880.opencodemobile.api.models.FileSystemEntry
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import io.github.beppe2880.opencodemobile.core.network.FileBytes
import io.github.beppe2880.opencodemobile.core.network.awaitBody

internal class RemoteFileRepository(private val clients: OpenCodeClients) : FileRepository {

    override suspend fun list(directory: String, folder: String): Result<List<WorkspaceEntry>> = resultOf {
        require(directory.isNotBlank())
        require(folder.isEmpty() || workspacePath(folder, windows = false) == folder)
        val response = awaitBody {
            clients.active().files.fsList(locationDirectory = directory, path = folder.ifEmpty { "." })
        }
        val location = response.location?.directory
        if (location == null || ServerPaths.normalize(location) != ServerPaths.normalize(directory)) {
            throw OpenCodeError.NotFound("The session directory is unavailable")
        }
        workspaceChildren(folder, response.data, ServerPaths.isWindows(directory))
    }

    override suspend fun read(directory: String, path: String): Result<FileContent> = resultOf {
        val client = clients.active()
        val (location, relative) = fileLocation(directory, path)
        val read = client.readFile(location, relative, MAX_TEXT_BYTES)
        val image = read.mime?.let(::imageMime)
        if (image != null && read.size > read.bytes.size && read.size <= MAX_IMAGE_BYTES) {
            // A partial image cannot be decoded: read the whole of it.
            fileContent(client.readFile(location, relative, MAX_IMAGE_BYTES.toInt()))
        } else {
            fileContent(read)
        }
    }

    internal companion object {
        const val MAX_TEXT_BYTES = 512 * 1024
        const val MAX_IMAGE_BYTES = 8L * 1024 * 1024
    }
}

/**
 * The server reads paths relative to a location directory. Tools report absolute paths, which may
 * also point outside the session folder: those are read from their own folder.
 */
internal fun fileLocation(directory: String, path: String): Pair<String, String> {
    val trimmed = directory.trimEnd('/')
    val base = trimmed.ifEmpty { directory }
    val prefix = "$trimmed/"
    return when {
        !path.startsWith("/") -> base to path.removePrefix("./")
        base.isNotEmpty() && path.startsWith(prefix) -> base to path.removePrefix(prefix)
        else -> path.substringBeforeLast('/').ifEmpty { "/" } to path.substringAfterLast('/')
    }
}

internal fun workspaceChildren(folder: String, entries: List<FileSystemEntry>, windows: Boolean): List<WorkspaceEntry> =
    entries.mapNotNull { entry ->
        val isDirectory = entry.type == FileSystemEntry.Type.DIRECTORY
        val path = workspacePath(entry.path, windows, isDirectory) ?: return@mapNotNull null
        if (path.substringBeforeLast('/', "") != folder || path == ".git") return@mapNotNull null
        WorkspaceEntry(path, isDirectory)
    }.distinctBy { it.path }
        .sortedWith(compareBy<WorkspaceEntry> { !it.isDirectory }.thenBy { it.name.lowercase() }.thenBy { it.name })

private fun workspacePath(path: String, windows: Boolean, isDirectory: Boolean = false): String? {
    val normalized = if (windows) path.replace('\\', '/') else path
    val relative = (if (isDirectory) normalized.trimEnd('/') else normalized).removePrefix("./")
    if (windows && ServerPaths.isAbsolute(relative)) return null
    return relative.takeIf { it.split('/').none { part -> part.isEmpty() || part == "." || part == ".." } }
}

internal fun fileContent(read: FileBytes): FileContent {
    val bytes = read.bytes
    val truncated = read.size > bytes.size
    val image = read.mime?.let(::imageMime)
    if (image != null) {
        return if (truncated) FileContent.Binary(image, read.size) else FileContent.Image(bytes, image, read.size)
    }
    // Text files have no NUL bytes; nearly every binary format has some near the start.
    val sniffed = minOf(bytes.size, SNIFF_BYTES)
    if ((0 until sniffed).any { bytes[it] == 0.toByte() }) {
        return FileContent.Binary(read.mime ?: "application/octet-stream", read.size)
    }
    val text = bytes.decodeToString()
    // A cut read can end inside a multi-byte character.
    return FileContent.Text(if (truncated) text.removeSuffix("\uFFFD") else text, read.size, truncated)
}

/** Raster images Android decodes; SVG is shown as its source text. */
private fun imageMime(mime: String): String? = mime.lowercase().takeIf { it in IMAGE_MIMES }

private val IMAGE_MIMES = setOf("image/png", "image/jpeg", "image/gif", "image/webp", "image/bmp", "image/x-icon", "image/vnd.microsoft.icon")

private const val SNIFF_BYTES = 8 * 1024
