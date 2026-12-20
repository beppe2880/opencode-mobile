package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.ui.platform.ExportFile
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberFileExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.io.encoding.Base64

enum class ImageExportMode { Copy, Share }

internal data class ImageFileType(val mime: String, val extension: String, val uniformType: String)

internal fun imageFileType(dataUri: String): ImageFileType? = when (
    dataUri.substringBefore(',').substringBefore(';').lowercase().removePrefix("data:").removePrefix(CachedMedia.SCHEME)
) {
    "image/png" -> ImageFileType("image/png", "png", "public.png")
    "image/jpeg", "image/jpg" -> ImageFileType("image/jpeg", "jpg", "public.jpeg")
    "image/gif" -> ImageFileType("image/gif", "gif", "com.compuserve.gif")
    "image/webp" -> ImageFileType("image/webp", "webp", "org.webmproject.webp")
    "image/bmp" -> ImageFileType("image/bmp", "bmp", "com.microsoft.bmp")
    "image/heic" -> ImageFileType("image/heic", "heic", "public.heic")
    "image/heif" -> ImageFileType("image/heif", "heif", "public.heif")
    "image/avif" -> ImageFileType("image/avif", "avif", "public.avif")
    else -> null
}

/** Parse the same image payload for previews and for native export. Bound allocations before decoding. */
internal fun decodeImageDataUri(uri: String, maxBytes: Long = MAX_INLINE_MEDIA_BYTES): ByteArray {
    val comma = uri.indexOf(',')
    require(comma in 1..128 && uri.startsWith("data:image/", ignoreCase = true))
    require(uri.substring(0, comma).endsWith(";base64", ignoreCase = true))
    val end = uri.length
    val start = comma + 1
    val maxEncodedLength = (maxBytes + 2) / 3 * 4
    var payloadLength = 0
    for (index in start until end) {
        if (!uri[index].isWhitespace()) {
            payloadLength++
            require(payloadLength <= maxEncodedLength)
        }
    }
    require(payloadLength > 0)
    val decoder = Base64.Default.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)
    val bytes = if (payloadLength == end - start) {
        decoder.decode(uri, start, end)
    } else {
        decoder.decode(
            buildString(payloadLength) {
                for (index in start until end) if (!uri[index].isWhitespace()) append(uri[index])
            },
        )
    }
    require(bytes.isNotEmpty() && bytes.size <= maxBytes)
    return bytes
}

/** Export original bytes, not the viewer's downsampled bitmap. */
internal fun PreviewImage.originalImage(): Pair<ImageFileType, ByteArray> {
    val uri = requireNotNull(dataUri)
    val bytes = if (CachedMedia.isCached(uri)) {
        val read = requireNotNull(readFileHead(CachedMedia.location(uri), MAX_INLINE_MEDIA_BYTES.toInt() + 1))
        read.also { require(it.isNotEmpty() && it.size <= MAX_INLINE_MEDIA_BYTES) }
    } else {
        decodeImageDataUri(uri)
    }
    val type = requireNotNull(imageFileType(uri))
    return type to bytes
}

internal fun imageExportName(name: String?, index: Int, type: ImageFileType): String {
    val leaf = name.orEmpty().substringAfterLast('/').substringAfterLast('\\')
    val stem = leaf.substringBeforeLast('.', leaf)
        .filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == ' ' }
        .trim().take(48).ifBlank { "image" }
    return "${index + 1}-$stem.${type.extension}"
}

/** Hands the original bytes of images to the clipboard (one image) or the share sheet. */
@Composable
internal fun rememberImageExport(): suspend (List<PreviewImage>, ImageExportMode) -> Unit {
    val export = rememberFileExport()
    return remember(export) {
        { images, mode ->
            require(images.isNotEmpty() && (mode != ImageExportMode.Copy || images.size == 1))
            val files = withContext(Dispatchers.Default) {
                images.mapIndexed { index, image ->
                    val (type, bytes) = image.originalImage()
                    ExportFile(imageExportName(image.name, index, type), type.mime, type.uniformType, bytes)
                }
            }
            if (mode == ImageExportMode.Copy) export.copyImage(files.single()) else export.share(files)
        }
    }
}
