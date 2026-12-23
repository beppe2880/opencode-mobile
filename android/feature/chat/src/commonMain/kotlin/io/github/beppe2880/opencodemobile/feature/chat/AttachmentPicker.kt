package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import io.github.beppe2880.opencodemobile.core.domain.ImageQuality

/**
 * The system photo and file pickers and the camera. Picked images are prepared in every quality
 * (see [PickedImage]); other files become `data:` URI attachments, which the server accepts
 * inline, capped in size.
 */
@Stable
internal interface AttachmentPicker {
    fun pickPhotos()

    fun pickFiles()

    /** The device has a camera to take a photo with. */
    val canTakePhoto: Boolean

    /** Takes a photo with the system camera, asking for its permission first when needed. */
    fun takePhoto()
}

/** [onRead] gets one result per read: the files it could take, and how many it could not. */
@Composable
internal expect fun rememberAttachmentPicker(onRead: (AttachmentReadResult) -> Unit): AttachmentPicker

internal object AttachmentLimits {
    const val MAX_BYTES = 10 * 1024 * 1024

    /** Larger images are read too: only the qualities over [MAX_BYTES] are left out. */
    const val MAX_IMAGE_READ_BYTES = 48 * 1024 * 1024
    const val MAX_IMAGE_SIDE = 2048
    const val KEEP_IMAGE_BYTES = 1536 * 1024
    const val JPEG_QUALITY = 85

    /** Full resolution, for originals in a format models rarely accept (HEIC). */
    const val ORIGINAL_JPEG_QUALITY = 92
    const val COMPRESSED_IMAGE_SIDE = 1280
    const val COMPRESSED_JPEG_QUALITY = 70
    const val MAX_PICKED = 5

    /** Largest image redrawn at full resolution (about 48 MB decoded); a larger one offers no original. */
    const val MAX_ORIGINAL_PIXELS = 12_000_000L

    /** An image of [width] × [height] can be decoded whole to make its original quality. */
    fun originalDecodable(width: Number, height: Number): Boolean {
        val w = width.toDouble()
        val h = height.toDouble()
        return w >= 1 && h >= 1 && w * h <= MAX_ORIGINAL_PIXELS
    }

    /** Image formats sent as they are when small enough; others are converted to JPEG. */
    val PASSTHROUGH_IMAGES = setOf("image/jpeg", "image/png", "image/webp")

    /** An image prepared in every quality; GIFs and vector images go as files. */
    fun prepared(mime: String): Boolean {
        val type = mime.lowercase()
        return type.startsWith("image/") && type != "image/gif" && !type.startsWith("image/svg")
    }
}

/**
 * The qualities of a picked image from its encodings, each null when it could not be made:
 * the optimized one is required, the compressed one is used only when it is smaller, and
 * anything over [AttachmentLimits.MAX_BYTES] is left out.
 */
internal fun pickedImageOf(original: ImageVariant?, optimized: ImageVariant?, compressed: ImageVariant?): PickedImage? {
    fun ImageVariant.fits() = size <= AttachmentLimits.MAX_BYTES
    val best = optimized?.takeIf { it.fits() } ?: return null
    return PickedImage(
        buildMap {
            original?.takeIf { it.fits() }?.let { put(ImageQuality.Original, it) }
            put(ImageQuality.Optimized, best)
            put(ImageQuality.Compressed, compressed?.takeIf { it.size < best.size } ?: best)
        },
    )
}
