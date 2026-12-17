package io.github.beppe2880.opencodemobile.feature.chat.imageeditor

import androidx.compose.ui.graphics.ImageBitmap
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.feature.chat.AttachmentLimits
import io.github.beppe2880.opencodemobile.feature.chat.ImageEditorRequest
import io.github.beppe2880.opencodemobile.feature.chat.ImageVariant
import io.github.beppe2880.opencodemobile.feature.chat.MAX_INLINE_MEDIA_BYTES
import io.github.beppe2880.opencodemobile.feature.chat.PickedImage
import io.github.beppe2880.opencodemobile.feature.chat.decodeImageDataUri
import io.github.beppe2880.opencodemobile.feature.chat.pickedImageOf
import io.github.beppe2880.opencodemobile.feature.chat.readFileHead

/** An image encoded for upload. */
internal class EncodedImage(val bytes: ByteArray, val mime: String, val extension: String)

/**
 * Decodes an image to edit, upright (camera rotation applied) and with its longer side at most
 * about [maxSide]; null when it cannot be decoded. Blocking.
 */
internal expect fun decodeEditableImage(bytes: ByteArray, maxSide: Int): ImageBitmap?

/**
 * PNG, which keeps text and lines sharp, or JPEG at [jpegQuality] when the PNG would pass
 * [pngBudget] bytes; a budget of 0 goes straight to JPEG. Only pixels are written: no metadata.
 * Null when encoding fails. Blocking.
 */
internal expect fun encodeEditedImage(bitmap: ImageBitmap, pngBudget: Int, jpegQuality: Int): EncodedImage?

/** The bytes of a composer image, a `data:` URI or a cached file; null when unreadable. */
internal fun editableImageBytes(uri: String): ByteArray? = try {
    if (CachedMedia.isCached(uri)) {
        readFileHead(CachedMedia.location(uri), MAX_INLINE_MEDIA_BYTES.toInt())?.takeIf { it.isNotEmpty() }
    } else {
        decodeImageDataUri(uri)
    }
} catch (e: IllegalArgumentException) {
    null
}

/** Decodes the image of [request] for the editor, from its best encoding. Blocking. */
internal fun loadEditableImage(request: ImageEditorRequest): ImageBitmap? =
    (request.source?.bytes ?: editableImageBytes(request.attachment.uri))?.let { decodeEditableImage(it, AttachmentLimits.MAX_IMAGE_SIDE) }

/**
 * The edited image in every quality, as a picked one: Original lossless at the editor's
 * resolution, Optimized as the JPEG of a picked image (see [optimizedEdit]), and Compressed from
 * the smaller [compressed] copy. Null when the optimized one cannot be made. Blocking.
 */
internal fun editedImage(originalName: String, full: ImageBitmap, compressed: ImageBitmap): PickedImage? {
    fun encode(bitmap: ImageBitmap, pngBudget: Int, jpegQuality: Int) = encodeEditedImage(bitmap, pngBudget, jpegQuality)?.let {
        ImageVariant(it.bytes, it.mime, editedImageName(originalName, it.extension), bitmap.width, bitmap.height)
    }
    val lossless = encode(full, Int.MAX_VALUE, AttachmentLimits.JPEG_QUALITY)
    val optimized = optimizedEdit(encode(full, 0, AttachmentLimits.JPEG_QUALITY), lossless)
    return pickedImageOf(lossless, optimized, encode(compressed, 0, AttachmentLimits.COMPRESSED_JPEG_QUALITY))
}

/** The optimized quality of an edit: its [jpeg], as for a picked image, or its [lossless] PNG only when that is smaller. */
internal fun optimizedEdit(jpeg: ImageVariant?, lossless: ImageVariant?): ImageVariant? = listOfNotNull(jpeg, lossless).minByOrNull { it.size }
