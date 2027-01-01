package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.ImageQuality
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import kotlin.io.encoding.Base64

/** One encoding of a picked image: exactly the bytes that would be uploaded. */
class ImageVariant(val bytes: ByteArray, val mime: String, val name: String, val width: Int, val height: Int) {
    val size: Long get() = bytes.size.toLong()
}

/**
 * A picked image with every quality prepared up front, so their real sizes can be compared.
 * [ImageQuality.Optimized] is always there; the others are missing when they cannot be made
 * within the upload limit.
 */
class PickedImage(val variants: Map<ImageQuality, ImageVariant>) {
    init {
        require(ImageQuality.Optimized in variants)
    }

    /** The encoding of [quality], or the optimized one when [quality] is not available. */
    fun variant(quality: ImageQuality): ImageVariant = variants[quality] ?: variants.getValue(ImageQuality.Optimized)

    /** The attachment the composer gets for [quality]; its other encodings stay with the image. */
    fun attachment(quality: ImageQuality, caption: String? = null): PromptAttachment {
        val chosen = variant(quality)
        return PromptAttachment(
            uri = "data:${chosen.mime};base64," + Base64.Default.encode(chosen.bytes),
            name = chosen.name,
            mime = chosen.mime,
            caption = caption,
        )
    }
}

/** A file read from a picker, the camera, the clipboard or the keyboard. */
sealed interface PickedFile {
    /** A file that goes to the composer as it is; [pageOnlyOf] is the web archive it is the page of. */
    data class Ready(val attachment: PromptAttachment, val pageOnlyOf: String? = null) : PickedFile

    /** A file the server would keep without showing it to the model, so it is not attached. */
    data class Unsupported(val name: String) : PickedFile

    /** An image prepared in every quality; it opens full screen, optimized, before joining the composer. */
    class Image(val image: PickedImage) : PickedFile
}

/** Folds one entry per offered file, null for one that could not be read, into a result. */
fun List<PickedFile?>.toPickResult(): AttachmentReadResult {
    val read = filterNotNull()
    val skipped = size - read.size
    if (read.isEmpty()) return AttachmentReadResult.Failed
    return AttachmentReadResult.Success(
        attachments = read.filterIsInstance<PickedFile.Ready>().map { it.attachment },
        skipped = skipped,
        images = read.filterIsInstance<PickedFile.Image>().map { it.image },
        unsupported = read.filterIsInstance<PickedFile.Unsupported>().map { it.name },
        pagesOnly = read.filterIsInstance<PickedFile.Ready>().mapNotNull { it.pageOnlyOf },
    )
}

/**
 * A picked image, being picked or in the composer, with every encoding kept so its quality can
 * still change; its attachment carries the encoding of [quality].
 */
data class ComposerImage(
    val image: PickedImage,
    val quality: ImageQuality = ImageQuality.Optimized,
    /** Numbered markers already drawn into it by the editor. */
    val markers: Int = 0,
) {
    fun available(quality: ImageQuality): Boolean = quality in image.variants
}

internal val PromptAttachment.isImage: Boolean get() = mime?.startsWith("image/") == true

/** Bytes of a base64 `data:` URI once decoded; null for any other URI. */
internal fun dataUriSize(uri: String): Long? {
    if (!uri.startsWith("data:")) return null
    val payload = uri.substringAfter(";base64,", "").takeIf { it.isNotEmpty() } ?: return null
    return payload.length / 4L * 3 - payload.takeLast(2).count { it == '=' }
}

/** An image of this chat's earlier prompts, offered again by the attachment menu. */
data class RecentImage(val messageId: String, val index: Int, val name: String, val mime: String, val uri: String) {
    val key: String get() = "$messageId/$index"
}

/** The attachment menu, open with the recent images of this chat. */
data class AttachMenu(val recents: List<RecentImage> = emptyList())

/**
 * The prompt text the model reads: [text] followed by one line per captioned upload, numbered in
 * the order the files are sent. Images reach the model without their description, so the captions
 * travel in the text. Built at every send from the unchanged draft, so a retry never repeats them.
 */
internal fun promptWithCaptions(text: String, attachments: List<PromptAttachment>): String {
    val lines = attachments.filter { it.mention == null }.mapIndexedNotNull { i, attachment ->
        val caption = attachment.caption?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
        val kind = if (attachment.mime?.startsWith("image/") == true) "Image" else "File"
        "[$kind ${i + 1}: ${attachment.name}] $caption"
    }
    if (lines.isEmpty()) return text
    return listOf(text, lines.joinToString("\n")).filter { it.isNotEmpty() }.joinToString("\n\n")
}

/** Moves the upload [uri] [by] places among the uploads; mentions keep their place. */
internal fun List<PromptAttachment>.moveUpload(uri: String, by: Int): List<PromptAttachment> {
    val uploads = filter { it.mention == null }
    val from = uploads.indexOfFirst { it.uri == uri }
    val to = from + by
    if (from < 0 || to !in uploads.indices) return this
    val reordered = uploads.moved(from, to).iterator()
    return map { if (it.mention == null) reordered.next() else it }
}

/** Moves [from] to [to] in this list; unchanged when either is out of range. */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
