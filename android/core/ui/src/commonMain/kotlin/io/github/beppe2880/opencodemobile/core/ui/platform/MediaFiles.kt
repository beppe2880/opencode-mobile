package io.github.beppe2880.opencodemobile.core.ui.platform

import androidx.compose.runtime.Composable
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaIndex
import kotlin.io.encoding.Base64

/** How a file is handed to the system. */
enum class MediaFileAction { Open, Share, Save }

/** A file read onto the device ([uri]: a `data:` or cached media URI), ready to give to another app. */
data class MediaFile(val name: String, val mime: String, val uri: String)

/**
 * Hands media files to other apps: [MediaFileAction.Open] in the app that shows the type,
 * [MediaFileAction.Share] through the share sheet, [MediaFileAction.Save] to a place the user
 * picks. [onSaved] and [onFailed] report the outcome; a cancelled picker reports nothing.
 */
@Composable
expect fun rememberMediaFiles(onSaved: () -> Unit, onFailed: () -> Unit): (MediaFile, MediaFileAction) -> Unit

/** The file of the media cache [uri] refers to; null for inline content. */
fun cachedMediaPath(uri: String): String? = if (CachedMedia.isCached(uri)) CachedMedia.location(uri) else null

/** The bytes of an inline `data:` URI, base64 or not; fails when malformed or larger than [maxBytes]. */
internal fun inlineMediaBytes(uri: String, maxBytes: Long = MAX_INLINE_FILE_BYTES): ByteArray {
    val comma = uri.indexOf(',')
    require(uri.startsWith("data:", ignoreCase = true) && comma > 0)
    val header = uri.substring(0, comma)
    val payload = uri.substring(comma + 1)
    val bytes = if (header.endsWith(";base64", ignoreCase = true)) {
        require(payload.length / 4 * 3 <= maxBytes + 3)
        Base64.Default.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(payload.filterNot { it.isWhitespace() })
    } else {
        payload.encodeToByteArray()
    }
    require(bytes.size <= maxBytes)
    return bytes
}

/**
 * A file name for [name] safe on every system: its last path segment without characters file
 * systems reject, with an extension for [mime] when it has none.
 */
internal fun mediaFileName(name: String, mime: String): String {
    val leaf = name.substringAfterLast('/').substringAfterLast('\\')
    val safe = leaf.map { if (it.isLetterOrDigit() || it in "._- ()") it else '_' }.joinToString("").trim().trim('.').take(96)
    val stem = safe.ifBlank { "file" }
    if (stem.contains('.') && SessionMediaIndex.mimeOf(stem).isNotEmpty()) return stem
    val extension = extensionFor(mime) ?: return stem
    return if (stem.endsWith(".$extension", ignoreCase = true)) stem else "$stem.$extension"
}

private fun extensionFor(mime: String): String? {
    val base = mime.substringBefore(';').trim().lowercase()
    return when (base) {
        "image/jpeg", "image/jpg" -> "jpg"
        "image/svg+xml" -> "svg"
        "audio/mpeg" -> "mp3"
        "video/quicktime" -> "mov"
        "application/msword" -> "doc"
        "application/epub+zip" -> "epub"
        "" -> null
        else -> base.substringAfter('/').substringAfterLast('.').substringAfterLast('-').takeIf { ext ->
            ext.length in 2..5 && ext.all { it.isLetterOrDigit() }
        }
    }
}

/** Inline content larger than this is not decoded in memory (cached files are copied as files). */
internal const val MAX_INLINE_FILE_BYTES = 40L * 1024 * 1024
