package io.github.beppe2880.opencodemobile.feature.chat.imageeditor

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import io.github.beppe2880.opencodemobile.feature.chat.decodeImage
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

// Skia applies the EXIF rotation when it decodes.
internal actual fun decodeEditableImage(bytes: ByteArray, maxSide: Int): ImageBitmap? = decodeImage(bytes, maxSide)

internal actual fun encodeEditedImage(bitmap: ImageBitmap, pngBudget: Int, jpegQuality: Int): EncodedImage? {
    val image = runCatching { Image.makeFromBitmap(bitmap.asSkiaBitmap()) }.getOrNull() ?: return null
    try {
        if (pngBudget > 0) {
            val png = image.encodeToData(EncodedImageFormat.PNG)?.bytes ?: return null
            if (png.size <= pngBudget) return EncodedImage(png, "image/png", "png")
        }
        val jpeg = image.encodeToData(EncodedImageFormat.JPEG, jpegQuality)?.bytes ?: return null
        return EncodedImage(jpeg, "image/jpeg", "jpg")
    } finally {
        image.close()
    }
}
