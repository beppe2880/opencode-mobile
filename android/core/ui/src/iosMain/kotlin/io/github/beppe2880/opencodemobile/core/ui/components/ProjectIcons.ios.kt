package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Data
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.jetbrains.skia.svg.SVGDOM
import kotlin.math.roundToInt

internal actual fun decodeRasterIcon(bytes: ByteArray, side: Int): ImageBitmap? = runCatching {
    val image = Image.makeFromEncoded(bytes)
    val largest = maxOf(image.width, image.height)
    if (largest > MAX_ICON_SIDE) return null
    val scale = side.toFloat() / largest
    if (scale >= 1f) return image.toComposeImageBitmap()
    val width = (image.width * scale).roundToInt().coerceAtLeast(1)
    val height = (image.height * scale).roundToInt().coerceAtLeast(1)
    val surface = Surface.makeRasterN32Premul(width, height)
    surface.canvas.drawImageRect(
        image,
        Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
        Rect.makeWH(width.toFloat(), height.toFloat()),
        FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR),
        null,
        true,
    )
    surface.makeImageSnapshot().toComposeImageBitmap()
}.getOrNull()

internal actual fun drawSvgIcon(svg: String, side: Int): ImageBitmap? {
    // Skia leaves out images inside an SVG: the project's letter says more than what is left of the icon.
    if ("<image" in svg) return null
    return runCatching {
        val surface = Surface.makeRasterN32Premul(side, side)
        val dom = SVGDOM(Data.makeFromBytes(svg.encodeToByteArray()))
        dom.setContainerSize(side.toFloat(), side.toFloat())
        dom.render(surface.canvas)
        surface.makeImageSnapshot().toComposeImageBitmap()
    }.getOrNull()
}
