package io.github.beppe2880.opencodemobile.feature.chat.imageeditor

import androidx.compose.ui.graphics.ImageBitmap
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.feature.chat.AttachmentLimits
import io.github.beppe2880.opencodemobile.feature.chat.MAX_INLINE_MEDIA_BYTES
import io.github.beppe2880.opencodemobile.feature.chat.decodeImageDataUri
import io.github.beppe2880.opencodemobile.feature.chat.readFileHead
import kotlin.io.encoding.Base64

/** An image encoded for upload. */
internal class EncodedImage(val bytes: ByteArray, val mime: String, val extension: String)

/**
 * Decodes an image to edit, upright (camera rotation applied) and with its longer side at most
 * about [maxSide]; null when it cannot be decoded. Blocking.
 */
internal expect fun decodeEditableImage(bytes: ByteArray, maxSide: Int): ImageBitmap?

/**
 * PNG, which keeps text and lines sharp, or JPEG at [jpegQuality] when the PNG would pass
 * [pngBudget] bytes. Only pixels are written: no metadata. Null when encoding fails. Blocking.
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

/** Decodes the composer image at [uri] for the editor. Blocking. */
internal fun loadEditableImage(uri: String): ImageBitmap? = editableImageBytes(uri)?.let { decodeEditableImage(it, AttachmentLimits.MAX_IMAGE_SIDE) }

/** The edited image as the attachment that replaces [original]. Blocking. */
internal fun editedAttachment(original: PromptAttachment, edited: ImageBitmap): PromptAttachment? {
    val encoded = encodeEditedImage(edited, AttachmentLimits.KEEP_IMAGE_BYTES, AttachmentLimits.JPEG_QUALITY) ?: return null
    if (encoded.bytes.size > AttachmentLimits.MAX_BYTES) return null
    return PromptAttachment(
        uri = "data:${encoded.mime};base64," + Base64.encode(encoded.bytes),
        name = editedImageName(original.name, encoded.extension),
        mime = encoded.mime,
    )
}
