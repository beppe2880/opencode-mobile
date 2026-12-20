package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

internal actual fun decodeMarkdownImage(bytes: ByteArray, maxSide: Int): ImageBitmap? {
    val image = runCatching { Image.makeFromEncoded(bytes) }.getOrNull() ?: return null
    val sample = markdownImageSampleSize(image.width, image.height, maxSide) ?: return null
    if (sample == 1) return image.toComposeImageBitmap()
    val width = image.width / sample
    val height = image.height / sample
    val surface = Surface.makeRasterN32Premul(width, height)
    surface.canvas.drawImageRect(image, Rect.makeWH(width.toFloat(), height.toFloat()))
    return surface.makeImageSnapshot().toComposeImageBitmap()
}
