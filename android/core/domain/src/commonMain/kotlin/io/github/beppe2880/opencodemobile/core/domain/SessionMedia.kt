package io.github.beppe2880.opencodemobile.core.domain

/** The kinds of media a session shows, in the order the gallery lists them. */
enum class SessionMediaType { Image, Video, Audio, Document, Link }

/**
 * Where a media item came from: a prompt attachment, a tool's result, an image or video
 * generation, a file a finished reply names, a file the write tool wrote, or a link in the text.
 */
enum class SessionMediaOrigin { Prompt, Tool, Generated, Reply, Written, Text }

/** How the content of a [SessionMediaItem] is read when it is not on the device yet. */
sealed interface SessionMediaRef {
    /** The [index]th image attached to the prompt. */
    data class Prompt(val index: Int) : SessionMediaRef

    /** The [index]th file the tool call [callId] returned. */
    data class Tool(val callId: String, val index: Int) : SessionMediaRef

    /** A file on the server's disk: absolute, or relative to the session folder. */
    data class ServerFile(val path: String) : SessionMediaRef

    /** A blob of the server's store; [path] is the file it was read from, when it is on the server's own disk. */
    data class Blob(val blobId: String, val path: String?) : SessionMediaRef

    /** A web address, opened in the browser. */
    data class Web(val url: String) : SessionMediaRef
}

/**
 * One image, video, audio file, document or link of a session, as the gallery shows it.
 *
 * [key] is the same for every appearance of one file (or link), so repeats are shown once
 * ([occurrences] counts them); [messageId] and [callId] are those of the appearance shown, the
 * newest one. [uri] is content already on the device: a `data:` URI or a [CachedMedia] URI, or
 * the address of a link. [ref] reads it otherwise; null when it cannot be read.
 */
data class SessionMediaItem(
    val id: String,
    val messageId: String,
    val type: SessionMediaType,
    val origin: SessionMediaOrigin,
    val mime: String,
    val name: String,
    val key: String,
    val createdAt: Long,
    val ref: SessionMediaRef?,
    val callId: String? = null,
    val uri: String? = null,
    val path: String? = null,
    val bytes: Long? = null,
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    /** How a link was written (its Markdown label), when not the address itself. */
    val title: String? = null,
    val occurrences: Int = 1,
) {
    /** Content that can be shown or handed over without reading the server. */
    val isLocal: Boolean
        get() = uri != null && (CachedMedia.isCached(uri) || (uri.startsWith("data:", ignoreCase = true) && uri.indexOf(',') in 0 until uri.length - 1))
}

interface SessionMediaRepository {
    /**
     * The media the server indexed for the session (images, videos, audio files and documents,
     * without links), oldest first; null when the server does not index media (an older server,
     * or the index turned off), so the caller reads them from the transcript instead.
     */
    suspend fun serverMedia(sessionId: String): Result<List<SessionMediaItem>?>

    /**
     * The content of [item] on the device: a `data:` or [CachedMedia] URI, read through the media
     * cache when it has to come from the server. Null when it cannot be read (too large, gone, or
     * not a file); fails when the server cannot be reached.
     */
    suspend fun content(sessionId: String, directory: String, item: SessionMediaItem): Result<String?>
}

/** Gathers the media of a session from its transcript and merges them with the server's index. */
object SessionMediaIndex {

    /**
     * Every media item [messages] show, in transcript order, links included. [directory] is the
     * session folder, so relative paths name the same file as absolute ones.
     */
    fun fromTranscript(messages: List<Message>, directory: String): List<SessionMediaItem> {
        val out = ArrayList<SessionMediaItem>()
        for (message in messages) {
            when (message) {
                is Message.User -> {
                    message.images.forEachIndexed { index, image ->
                        val type = typeOf(image.mime, image.name) ?: SessionMediaType.Image
                        out += SessionMediaItem(
                            id = "${message.id}:prompt:$index",
                            messageId = message.id,
                            type = type,
                            origin = SessionMediaOrigin.Prompt,
                            mime = image.mime,
                            name = displayName(image.name, null, image.mime),
                            key = contentKey(image.dataUri) ?: "${message.id}:prompt:$index",
                            createdAt = message.createdAt,
                            ref = SessionMediaRef.Prompt(index),
                            uri = image.dataUri,
                            bytes = image.dataUri?.let(::payloadBytes),
                        )
                    }
                    message.files.forEachIndexed { index, path ->
                        val type = typeOf("", path) ?: return@forEachIndexed
                        out += fileItem("${message.id}:file:$index", message, null, type, SessionMediaOrigin.Prompt, path, directory)
                    }
                    links(message.text, message.id, message.createdAt, SessionMediaOrigin.Prompt, out)
                }
                is Message.Assistant -> message.parts.forEach { part ->
                    when (part) {
                        is Part.Text -> if (!part.streaming) links(part.text, message.id, message.createdAt, SessionMediaOrigin.Text, out, "${part.ordinal}")
                        is Part.Tool -> toolMedia(message, part, directory, out)
                        is Part.Reasoning -> Unit
                    }
                }
                else -> Unit
            }
        }
        return out
    }

    /**
     * What the gallery shows: the server's index ([server]) with the links of the transcript, or
     * the transcript alone when the server does not index media; each file and link once, newest
     * first, counting how often it appears.
     */
    fun combine(server: List<SessionMediaItem>?, transcript: List<SessionMediaItem>): List<SessionMediaItem> {
        val all = if (server == null) transcript else server + transcript.filter { it.type == SessionMediaType.Link }
        return distinct(all)
    }

    /** One item per [SessionMediaItem.key], the newest appearance, newest first. */
    fun distinct(items: List<SessionMediaItem>): List<SessionMediaItem> {
        val byKey = LinkedHashMap<String, MutableList<SessionMediaItem>>()
        for (item in items) byKey.getOrPut(item.key) { ArrayList() } += item
        return byKey.values
            .map { appearances ->
                // The newest appearance, with what an older one knew and it does not (content, size).
                val newest = appearances.withIndex().maxWith(compareBy({ it.value.createdAt }, { it.index })).value
                val local = newest.takeIf { it.isLocal } ?: appearances.firstOrNull { it.isLocal }
                newest.copy(
                    uri = newest.uri.takeIf { newest.isLocal } ?: local?.uri ?: newest.uri,
                    bytes = newest.bytes ?: appearances.firstNotNullOfOrNull { it.bytes },
                    width = newest.width ?: appearances.firstNotNullOfOrNull { it.width },
                    height = newest.height ?: appearances.firstNotNullOfOrNull { it.height },
                    durationMs = newest.durationMs ?: appearances.firstNotNullOfOrNull { it.durationMs },
                    title = newest.title ?: appearances.firstNotNullOfOrNull { it.title },
                    occurrences = appearances.size,
                )
            }
            .withIndex()
            .sortedWith(compareByDescending<IndexedValue<SessionMediaItem>> { it.value.createdAt }.thenByDescending { it.index })
            .map { it.value }
    }

    /**
     * The kind of a file from its media type, or from the extension of [name] when the type says
     * nothing; null for text, code and other files that are not media.
     */
    fun typeOf(mime: String, name: String?): SessionMediaType? {
        val base = mime.substringBefore(';').trim().lowercase()
        when {
            base.startsWith("image/") -> return SessionMediaType.Image
            base.startsWith("video/") -> return SessionMediaType.Video
            base.startsWith("audio/") -> return SessionMediaType.Audio
            isDocument(base) -> return SessionMediaType.Document
        }
        val extension = name?.substringAfterLast('/')?.substringAfterLast('\\')?.substringAfterLast('.', "")?.lowercase().orEmpty()
        return when (extension) {
            in IMAGE_EXTENSIONS -> SessionMediaType.Image
            in VIDEO_EXTENSIONS -> SessionMediaType.Video
            in AUDIO_EXTENSIONS -> SessionMediaType.Audio
            in DOCUMENT_EXTENSIONS -> SessionMediaType.Document
            else -> null
        }
    }

    /** Whether [type], a lower case media type without parameters, is a document rather than text or code. */
    internal fun isDocument(type: String): Boolean = type in DOCUMENT_MIMES || type in TABLE_MIMES || DOCUMENT_MIME_PREFIXES.any(type::startsWith)

    /** The media type of a file named [name], from its extension; empty when not known. */
    fun mimeOf(name: String): String = EXTENSION_MIMES[name.substringAfterLast('.', "").lowercase()].orEmpty()

    /** The web addresses in [text] with their Markdown labels, in reading order; each once. */
    fun linksIn(text: String): List<Pair<String, String?>> {
        if ("://" !in text) return emptyList()
        val found = LinkedHashMap<String, String?>()
        val positions = HashMap<String, Int>()
        fun add(url: String, label: String?, at: Int) {
            if (found[url] == null) found[url] = label
            positions[url] = minOf(at, positions[url] ?: at)
        }
        val labelled = MARKDOWN_LINK.findAll(text).toList()
        for (match in labelled) {
            val url = cleanUrl(match.groupValues[2]) ?: continue
            add(url, match.groupValues[1].trim().takeIf { it.isNotEmpty() && it != url }, match.range.first)
        }
        var next = 0
        for (match in BARE_URL.findAll(text)) {
            while (next < labelled.size && labelled[next].range.last < match.range.first) next++
            // The address of a link with a label is already in.
            if (next < labelled.size && match.range.first in labelled[next].range) continue
            add(cleanUrl(match.value) ?: continue, null, match.range.first)
        }
        return found.entries.sortedBy { positions.getValue(it.key) }.map { it.key to it.value }
    }

    private fun toolMedia(message: Message.Assistant, tool: Part.Tool, directory: String, out: MutableList<SessionMediaItem>) {
        val origin = if (GENERATING_TOOL.containsMatchIn(tool.name)) SessionMediaOrigin.Generated else SessionMediaOrigin.Tool
        tool.files.forEachIndexed { index, file ->
            val id = "${message.id}:tool:${tool.callId}:$index"
            if (file.isWebUrl) {
                out += linkItem(id, message.id, message.createdAt, SessionMediaOrigin.Tool, file.uri, file.name?.takeIf { it != file.uri }, tool.callId)
                return@forEachIndexed
            }
            val type = typeOf(file.mime, file.name ?: file.serverPath) ?: return@forEachIndexed
            val path = file.serverPath
            val absolute = path?.let { absolute(it, directory) }
            val content = file.uri.takeIf { file.isCached || file.hasInlinePayload }
            out += SessionMediaItem(
                id = id,
                messageId = message.id,
                callId = tool.callId,
                type = type,
                origin = origin,
                mime = file.baseMime,
                name = displayName(file.name, path, file.baseMime),
                key = contentKey(content) ?: absolute?.let { "file:$it" } ?: id,
                createdAt = message.createdAt,
                ref = SessionMediaRef.Tool(tool.callId, index),
                uri = content,
                path = absolute,
                bytes = file.inlineBytes,
            )
        }
        for (diff in tool.diffs) {
            if (diff.status != FileDiff.WRITTEN) continue
            val type = typeOf("", diff.path) ?: continue
            out += fileItem("${message.id}:written:${tool.callId}:${diff.path}", message, tool.callId, type, SessionMediaOrigin.Written, diff.path, directory)
        }
        if (tool.name.lowercase() in FETCH_TOOLS) {
            ToolInput.url(tool.input)?.let { url ->
                out += linkItem("${message.id}:fetch:${tool.callId}", message.id, message.createdAt, SessionMediaOrigin.Tool, url, null, tool.callId)
            }
        }
    }

    private fun fileItem(
        id: String,
        message: Message,
        callId: String?,
        type: SessionMediaType,
        origin: SessionMediaOrigin,
        path: String,
        directory: String,
    ): SessionMediaItem {
        val absolute = absolute(path, directory)
        return SessionMediaItem(
            id = id,
            messageId = message.id,
            callId = callId,
            type = type,
            origin = origin,
            mime = mimeOf(path),
            name = displayName(null, path, ""),
            key = "file:$absolute",
            createdAt = message.createdAt,
            ref = SessionMediaRef.ServerFile(absolute),
            path = absolute,
        )
    }

    private fun links(
        text: String,
        messageId: String,
        createdAt: Long,
        origin: SessionMediaOrigin,
        out: MutableList<SessionMediaItem>,
        part: String = "0",
    ) {
        linksIn(text).forEachIndexed { index, (url, label) ->
            out += linkItem("$messageId:link:$part:$index", messageId, createdAt, origin, url, label)
        }
    }

    private fun linkItem(
        id: String,
        messageId: String,
        createdAt: Long,
        origin: SessionMediaOrigin,
        url: String,
        title: String?,
        callId: String? = null,
    ) = SessionMediaItem(
        id = id,
        messageId = messageId,
        callId = callId,
        type = SessionMediaType.Link,
        origin = origin,
        mime = "",
        name = url,
        key = "url:${url.trimEnd('/')}",
        createdAt = createdAt,
        ref = SessionMediaRef.Web(url),
        uri = url,
        title = title,
    )

    /**
     * Identifies inline or cached content by itself, so the same picture attached twice counts
     * once: a cached file is named by its content, an inline payload is fingerprinted.
     */
    private fun contentKey(uri: String?): String? = when {
        uri == null -> null
        CachedMedia.isCached(uri) -> "media:" + CachedMedia.location(uri).substringAfterLast('/')
        uri.startsWith("data:", ignoreCase = true) && uri.indexOf(',') in 0 until uri.length - 1 -> {
            val payload = uri.substringAfter(',')
            "inline:${payload.length}:${payload.hashCode()}"
        }
        else -> null
    }

    private fun payloadBytes(uri: String): Long? = if (CachedMedia.isCached(uri)) CachedMedia.size(uri) else null

    private fun displayName(name: String?, path: String?, mime: String): String =
        (name?.takeIf { it.isNotBlank() } ?: path)?.trimEnd('/', '\\')?.substringAfterLast('/')?.substringAfterLast('\\')
            ?.takeIf { it.isNotBlank() } ?: mime

    private fun absolute(path: String, directory: String): String =
        if (ServerPaths.isAbsolute(path) || directory.isBlank()) path else ServerPaths.resolve(directory, path)

    private fun cleanUrl(raw: String): String? {
        var url = raw.trim().removePrefix("<").removeSuffix(">")
        // Punctuation that ends the sentence, and closing brackets the address did not open.
        while (url.isNotEmpty()) {
            val last = url.last()
            url = when {
                last in TRAILING -> url.dropLast(1)
                last == ')' && url.count { it == '(' } < url.count { it == ')' } -> url.dropLast(1)
                last == ']' && url.count { it == '[' } < url.count { it == ']' } -> url.dropLast(1)
                else -> break
            }
        }
        val host = url.substringAfter("://", "").substringBefore('/').substringBefore('?').substringBefore('#')
        return url.takeIf { host.isNotEmpty() && (url.startsWith("http://", true) || url.startsWith("https://", true)) }
    }

    private val MARKDOWN_LINK = Regex("""\[([^\]\n]{0,200})]\((https?://[^\s)]+(?:\([^\s)]*\)[^\s)]*)*)\)""", RegexOption.IGNORE_CASE)
    private val BARE_URL = Regex("""https?://[^\s<>"'`\]\[{}|\\^]+""", RegexOption.IGNORE_CASE)
    private const val TRAILING = ".,;:!?*_~'\""
    private val GENERATING_TOOL = Regex("generat", RegexOption.IGNORE_CASE)
    private val FETCH_TOOLS = setOf("webfetch", "fetch", "web_fetch")

    private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "svg", "heic", "heif", "avif", "tif", "tiff", "ico")
    private val VIDEO_EXTENSIONS = setOf("mp4", "m4v", "mov", "webm", "mkv", "avi", "3gp", "mpeg", "mpg")
    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "m4a", "aac", "ogg", "oga", "opus", "flac", "aiff", "aif", "weba")
    private val DOCUMENT_EXTENSIONS = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "epub", "rtf", "zip", "pages", "numbers", "key",
        "csv", "tsv",
    )
    private val DOCUMENT_MIMES = setOf(
        "application/pdf", "application/msword", "application/rtf", "text/rtf", "application/zip", "application/epub+zip",
        "application/x-iwork-pages-sffpages", "application/x-iwork-numbers-sffnumbers", "application/x-iwork-keynote-sffkey",
        "application/vnd.apple.pages", "application/vnd.apple.numbers", "application/vnd.apple.keynote",
    )
    internal val TABLE_MIMES = setOf("text/csv", "application/csv", "text/tab-separated-values")
    private val DOCUMENT_MIME_PREFIXES = listOf(
        "application/vnd.openxmlformats-officedocument.", "application/vnd.ms-", "application/vnd.oasis.opendocument.",
    )
    private val EXTENSION_MIMES = mapOf(
        "png" to "image/png", "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "gif" to "image/gif", "webp" to "image/webp",
        "bmp" to "image/bmp", "svg" to "image/svg+xml", "heic" to "image/heic", "heif" to "image/heif", "avif" to "image/avif",
        "tif" to "image/tiff", "tiff" to "image/tiff", "ico" to "image/x-icon",
        "mp4" to "video/mp4", "m4v" to "video/mp4", "mov" to "video/quicktime", "webm" to "video/webm", "mkv" to "video/x-matroska",
        "avi" to "video/x-msvideo", "3gp" to "video/3gpp", "mpeg" to "video/mpeg", "mpg" to "video/mpeg",
        "mp3" to "audio/mpeg", "wav" to "audio/wav", "m4a" to "audio/mp4", "aac" to "audio/aac", "ogg" to "audio/ogg",
        "oga" to "audio/ogg", "opus" to "audio/opus", "flac" to "audio/flac", "aiff" to "audio/aiff", "aif" to "audio/aiff",
        "weba" to "audio/webm",
        "pdf" to "application/pdf", "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel", "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint", "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "odt" to "application/vnd.oasis.opendocument.text", "ods" to "application/vnd.oasis.opendocument.spreadsheet",
        "odp" to "application/vnd.oasis.opendocument.presentation", "epub" to "application/epub+zip", "rtf" to "application/rtf",
        "csv" to "text/csv", "tsv" to "text/tab-separated-values",
        "zip" to "application/zip", "pages" to "application/vnd.apple.pages", "numbers" to "application/vnd.apple.numbers",
        "key" to "application/vnd.apple.keynote",
    )
}

/** Reads one field of a tool's raw JSON input without a full parse (the domain has no JSON library). */
private object ToolInput {
    private val URL_FIELD = Regex(""""url"\s*:\s*"(https?://[^"\\\s]+)"""", RegexOption.IGNORE_CASE)

    fun url(input: String): String? = URL_FIELD.find(input)?.groupValues?.get(1)
}
