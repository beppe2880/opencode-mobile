package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import kotlin.io.encoding.Base64

/**
 * A picked file in a form that reaches the model. The server passes on UTF-8 text, images, PDFs,
 * audio and video; it stores anything else without telling the model or the user. So text in
 * another encoding becomes UTF-8, a saved web page (`.mht`) becomes its page, and the rest is
 * [PickedFile.Unsupported].
 */
internal fun readableFile(bytes: ByteArray, mime: String, name: String): PickedFile {
    if (isModelMedia(bytes, mime, name)) return ready(bytes, mime, name)
    webArchivePage(bytes)?.let { page ->
        return ready(page.encodeToByteArray(), "text/html", name.substringBeforeLast('.') + ".html", pageOnlyOf = name)
    }
    if (isPlainUtf8(bytes)) return ready(bytes, mime, name)
    val text = decodeText(bytes) ?: return PickedFile.Unsupported(name)
    return ready(text.encodeToByteArray(), mime, name)
}

private fun ready(bytes: ByteArray, mime: String, name: String, pageOnlyOf: String? = null): PickedFile {
    val attachment = PromptAttachment(uri = "data:$mime;base64," + Base64.Default.encode(bytes), name = name, mime = mime)
    return PickedFile.Ready(attachment, pageOnlyOf)
}

/** Types the server hands to the model as media, or tells the model it cannot open. */
private fun isModelMedia(bytes: ByteArray, mime: String, name: String): Boolean {
    val head = bytes.latin1(0, minOf(bytes.size, 12))
    return head.startsWith("\u0089PNG") || head.startsWith("\u00FF\u00D8\u00FF") || head.startsWith("GIF8") || head.startsWith("%PDF-") ||
        (head.startsWith("RIFF") && head.endsWith("WEBP")) ||
        mime.substringBefore(';').trim().lowercase() in AUDIO_VIDEO_TYPES ||
        (name.substringAfterLast('.', "").lowercase() in AUDIO_VIDEO_EXTENSIONS && 0 in bytes)
}

private val AUDIO_VIDEO_TYPES = setOf(
    "audio/wav", "audio/mpeg", "audio/aiff", "audio/aac", "audio/ogg", "audio/flac", "audio/mp4",
    "video/mp4", "video/mpeg", "video/quicktime", "video/x-msvideo", "video/x-flv", "video/webm", "video/x-ms-wmv", "video/3gpp",
)
private val AUDIO_VIDEO_EXTENSIONS =
    setOf("wav", "mp3", "aif", "aiff", "aac", "ogg", "flac", "m4a", "mp4", "mpeg", "mpg", "mov", "avi", "flv", "webm", "wmv", "3gp")

/** The server's own rule for text: UTF-8, no null bytes and few control characters. */
private fun isPlainUtf8(bytes: ByteArray): Boolean {
    val controls = bytes.count { it in 0..8 || it in 14..31 }
    return 0 !in bytes && controls * 10L <= bytes.size * 3L && strictUtf8(bytes) != null
}

private fun strictUtf8(bytes: ByteArray): String? = try {
    bytes.decodeToString(throwOnInvalidSequence = true)
} catch (_: CharacterCodingException) {
    null
}

/** Control characters that text does not use; terminal escapes are allowed, for logs. */
private fun looksBinary(bytes: ByteArray): Boolean = bytes.any { it in 0..8 || it in 14..26 || it in 28..31 }

/**
 * [bytes] as text: UTF-8, the encoding of a byte order mark, [declared] or the one the document
 * names, or Windows-1252 when nothing is named and only a few characters need it. Null when it is
 * not text, or when a guess would show the wrong letters.
 */
internal fun decodeText(bytes: ByteArray, declared: String? = null): String? {
    utf16Mark(bytes)?.let { charset -> return decodeCharset(bytes.copyOfRange(2, bytes.size), charset)?.takeUnless { '\u0000' in it } }
    if (looksBinary(bytes)) return null
    strictUtf8(bytes)?.let { return it }
    val charset = (declared ?: namedCharset(bytes))?.lowercase()
    if (charset != null && charset != "utf-8" && charset != "utf8") {
        // Browsers read Latin-1 as Windows-1252, which adds the quotes and dashes pages really use.
        decodeCharset(bytes, if (charset in LATIN1_NAMES) WINDOWS_1252 else charset)?.let { return it }
    }
    val high = bytes.count { it < 0 }
    val lossy = bytes.decodeToString()
    val broken = lossy.count { it == '\uFFFD' }
    val valid = lossy.count { it > '\u007F' } - broken
    return when {
        // UTF-8 with a few damaged characters.
        broken * 4 <= valid -> lossy
        high * 4 <= bytes.size -> decodeCharset(bytes, WINDOWS_1252)
        else -> null
    }
}

private fun utf16Mark(bytes: ByteArray): String? = when (bytes.latin1(0, minOf(bytes.size, 2))) {
    "\u00FF\u00FE" -> "utf-16le"
    "\u00FE\u00FF" -> "utf-16be"
    else -> null
}

/** The encoding named by the head of an HTML or XML document. */
private fun namedCharset(bytes: ByteArray): String? {
    val head = bytes.latin1(0, minOf(bytes.size, 4096))
    if (!head.trimStart().startsWith('<')) return null
    return NAMED_CHARSET.find(head)?.groupValues?.get(1)
}

private val NAMED_CHARSET = Regex("""(?:charset|encoding)\s*=\s*["']?\s*([A-Za-z0-9_:.-]+)""", RegexOption.IGNORE_CASE)
private val LATIN1_NAMES = setOf("iso-8859-1", "iso8859-1", "latin1", "us-ascii", "ascii")
private const val WINDOWS_1252 = "windows-1252"

/** One character per byte, to look for ASCII markers in bytes of any encoding. */
internal fun ByteArray.latin1(from: Int = 0, to: Int = size): String =
    CharArray((to - from).coerceAtLeast(0)) { (this[from + it].toInt() and 0xFF).toChar() }.concatToString()

/** [bytes] read in [charset], an IANA name; null when the platform does not know it or the bytes do not fit it. */
internal expect fun decodeCharset(bytes: ByteArray, charset: String): String?
