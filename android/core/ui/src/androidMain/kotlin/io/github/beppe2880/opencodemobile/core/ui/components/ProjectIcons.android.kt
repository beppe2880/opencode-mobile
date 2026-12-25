package io.github.beppe2880.opencodemobile.core.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.caverock.androidsvg.SVG
import kotlin.math.roundToInt

internal actual fun decodeRasterIcon(bytes: ByteArray, side: Int): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    val largest = maxOf(options.outWidth, options.outHeight)
    if (minOf(options.outWidth, options.outHeight) <= 0 || largest > MAX_ICON_SIDE) return null
    options.inJustDecodeBounds = false
    options.inSampleSize = 1
    while (largest / (options.inSampleSize * 2) >= side) options.inSampleSize *= 2
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
    val scale = side.toFloat() / maxOf(decoded.width, decoded.height)
    if (scale >= 1f) return decoded.asImageBitmap()
    val width = (decoded.width * scale).roundToInt().coerceAtLeast(1)
    val height = (decoded.height * scale).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(decoded, width, height, true).asImageBitmap()
}

// AndroidSVG throws unchecked exceptions on some malformed documents. Without a file resolver it reads nothing else.
@Suppress("TooGenericExceptionCaught")
internal actual fun drawSvgIcon(svg: String, side: Int): ImageBitmap? = try {
    val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    SVG.getFromString(svg).renderToCanvas(Canvas(bitmap))
    bitmap.asImageBitmap()
} catch (_: Exception) {
    null
} catch (_: StackOverflowError) {
    null
}
