package io.github.beppe2880.opencodemobile.core.data.files

import io.github.beppe2880.opencodemobile.api.models.FileSystemEntry
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.cache.FileMediaCache
import io.github.beppe2880.opencodemobile.core.data.cache.FolderListingCache
import io.github.beppe2880.opencodemobile.core.data.media.download
import io.github.beppe2880.opencodemobile.core.data.media.uriOf
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.data.shell.ShellCommands
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.domain.FileProgress
import io.github.beppe2880.opencodemobile.core.domain.FileReader
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.IgnoredPaths
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.SavedListing
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import io.github.beppe2880.opencodemobile.core.network.FileBytes
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.io.files.Path

internal class RemoteFileRepository(
    private val clients: OpenCodeClients,
    private val media: FileMediaCache,
    private val saved: FolderListingCache = FolderListingCache.None,
    pollMillis: Long = 40,
) : FileRepository {

    private data class Place(val serverId: String, val directory: String, val folder: String)

    private val commands = ShellCommands(clients, pollMillis)

    /** The answers of [ignored], for as long as the app runs. */
    private val ignoredPaths = MutableStateFlow<Map<Place, IgnoredPaths>>(emptyMap())

    override suspend fun list(directory: String, folder: String): Result<List<WorkspaceEntry>> = children(directory, folder, save = true)

    override suspend fun peek(directory: String, folder: String): Result<List<WorkspaceEntry>> = children(directory, folder, save = false)

    private suspend fun children(directory: String, folder: String, save: Boolean): Result<List<WorkspaceEntry>> = resultOf {
        require(directory.isNotBlank())
        require(folder.isEmpty() || workspacePath(folder, windows = false) == folder)
        val call = clients.activeCall()
        val response = awaitBody {
            call.client.files.fsList(locationDirectory = directory, path = folder.ifEmpty { "." })
        }
        val location = response.location?.directory
        if (location == null || !sameWorkspaceDirectory(location, directory)) {
            throw OpenCodeError.NotFound("The session directory is unavailable")
        }
        workspaceChildren(folder, response.data, ServerPaths.isWindows(directory)).also { entries ->
            // A server removed or paired again meanwhile keeps nothing of this answer.
            if (save && clients.isCurrent(call)) saved.write(call.serverId, directory, folder, entries)
        }
    }

    override suspend fun savedList(directory: String, folder: String): SavedListing? {
        val serverId = clients.activeIdOrNull() ?: return null
        return saved.read(serverId, directory, folder)
    }

    override suspend fun ignored(directory: String, folder: String): Result<IgnoredPaths> = resultOf {
        require(folder.isEmpty() || workspacePath(folder, windows = false) == folder)
        val call = clients.activeCall()
        val done = commands.run(LIST_IGNORED, IGNORED_MILLIS, directory = if (folder.isEmpty()) directory else "${directory.trimEnd('/')}/$folder")
        val answer = when {
            done.exit == 0 -> ignoredPaths(folder, done.output)
            // Git fails deep inside an ignored folder: what was found from above it still holds.
            folder.isNotEmpty() -> known(call.serverId, directory, folder.substringBeforeLast('/', ""))
            else -> IgnoredPaths()
        }
        if (clients.isCurrent(call)) {
            ignoredPaths.update { all -> (if (all.size < MAX_IGNORED_ANSWERS) all else emptyMap()) + (Place(call.serverId, directory, folder) to answer) }
        }
        answer
    }

    override fun knownIgnored(directory: String, folder: String): IgnoredPaths =
        clients.activeIdOrNull()?.let { known(it, directory, folder) } ?: IgnoredPaths()

    private fun known(serverId: String, directory: String, folder: String): IgnoredPaths {
        val all = ignoredPaths.value
        var current = folder
        while (true) {
            all[Place(serverId, directory, current)]?.let { return it }
            if (current.isEmpty()) return IgnoredPaths()
            current = current.substringBeforeLast('/', "")
        }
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

    override suspend fun localCopy(
        directory: String,
        path: String,
        content: String?,
        maxBytes: Long,
        onProgress: (FileProgress) -> Unit,
    ): Result<String> = resultOf {
        cachedCopy(content)
            ?: path.takeIf { it.isNotBlank() }?.let { media.download(clients.active(), directory, it, mime = "", maxBytes, onProgress) }
            ?: throw OpenCodeError.NotFound("The file is no longer on this device")
    }

    override suspend fun open(directory: String, path: String, content: String?): Result<FileReader> = resultOf {
        val cached = cachedCopy(content)
        when {
            cached != null -> LocalFileReader(Path(CachedMedia.location(cached)), CachedMedia.mime(cached))
            path.isBlank() -> throw OpenCodeError.NotFound("The file is no longer on this device")
            else -> {
                val (location, relative) = fileLocation(directory, path)
                RemoteFileReader.open { position, maxBytes -> clients.active().readFileRange(location, relative, position, maxBytes) }
            }
        }
    }

    /** The cached file [content] names, by its name: the cache folder can move between runs, as an iOS app's container does. */
    private suspend fun cachedCopy(content: String?): String? = content?.takeIf(CachedMedia::isCached)
        ?.let { media.uriOf(CachedMedia.location(it).substringAfterLast('/'), CachedMedia.mime(it)) }

    internal companion object {
        const val MAX_TEXT_BYTES = 512 * 1024
        const val MAX_IMAGE_BYTES = 8L * 1024 * 1024

        /** Read-only. The file API does not tell ignored entries; Git names an ignored folder once, not what it holds. */
        const val LIST_IGNORED = "git ls-files --others --ignored --exclude-standard --directory -z"
        const val IGNORED_MILLIS = 10_000L
        const val MAX_IGNORED_ANSWERS = 64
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

/** The NUL-separated [output] of Git run in [folder], where "./" is the folder itself. */
internal fun ignoredPaths(folder: String, output: String): IgnoredPaths = IgnoredPaths(
    output.split('\u0000').mapNotNullTo(HashSet()) { line ->
        // Whatever the shell printed before Git is on lines of its own.
        val path = line.substringAfterLast('\n').trimEnd('/')
        when {
            path.isEmpty() -> null
            path == "." -> folder.ifEmpty { null }
            folder.isEmpty() -> path
            else -> "$folder/$path"
        }
    },
)

internal fun workspaceChildren(folder: String, entries: List<FileSystemEntry>, windows: Boolean): List<WorkspaceEntry> =
    entries.mapNotNull { entry ->
        val isDirectory = entry.type == FileSystemEntry.Type.DIRECTORY
        val path = workspacePath(entry.path, windows, isDirectory) ?: return@mapNotNull null
        if (path.substringBeforeLast('/', "") != folder || path == ".git") return@mapNotNull null
        WorkspaceEntry(path, isDirectory)
    }.distinctBy { it.path }
        .sortedWith(compareBy<WorkspaceEntry> { !it.isDirectory }.thenComparator { a, b -> compareFileNames(a.name, b.name) })

/** Compare digit runs by magnitude without converting them to a bounded integer. */
private fun compareFileNames(first: String, second: String): Int {
    var left = 0
    var right = 0
    while (left < first.length && right < second.length) {
        if (first[left] in '0'..'9' && second[right] in '0'..'9') {
            val leftEnd = first.endOfDigits(left)
            val rightEnd = second.endOfDigits(right)
            while (left < leftEnd && first[left] == '0') left++
            while (right < rightEnd && second[right] == '0') right++
            val byLength = (leftEnd - left).compareTo(rightEnd - right)
            if (byLength != 0) return byLength
            while (left < leftEnd) {
                val byDigit = first[left++].compareTo(second[right++])
                if (byDigit != 0) return byDigit
            }
        } else {
            val byLetter = first[left++].lowercaseChar().compareTo(second[right++].lowercaseChar())
            if (byLetter != 0) return byLetter
        }
    }
    val byRemainingLength = (first.length - left).compareTo(second.length - right)
    if (byRemainingLength != 0) return byRemainingLength
    return first.compareTo(second, ignoreCase = true).takeIf { it != 0 } ?: first.compareTo(second)
}

private fun String.endOfDigits(start: Int): Int {
    var end = start
    while (end < length && this[end] in '0'..'9') end++
    return end
}

internal fun sameWorkspaceDirectory(location: String, directory: String): Boolean {
    val actual = ServerPaths.normalize(location)
    val expected = ServerPaths.normalize(directory)
    // Drive letters are case-insensitive, but individual Windows folders can be case-sensitive.
    if (actual == expected) return true
    if (expected.getOrNull(1) != ':' || !ServerPaths.isAbsolute(expected)) return false
    return actual.regionMatches(0, expected, 0, 1, ignoreCase = true) && actual.drop(1) == expected.drop(1)
}

internal fun workspacePath(path: String, windows: Boolean, isDirectory: Boolean = false): String? {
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
