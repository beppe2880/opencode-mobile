package io.github.beppe2880.opencodemobile.feature.chat.imageeditor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.max

internal actual fun decodeEditableImage(bytes: ByteArray, maxSide: Int): ImageBitmap? = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        // ImageDecoder applies the EXIF rotation of camera photos. Software pixels, so the editor can draw them into its own bitmap.
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val side = max(info.size.width, info.size.height)
            if (side > maxSide) {
                val scale = maxSide.toFloat() / side
                decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
            }
        }.asImageBitmap()
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }
} catch (e: IOException) {
    null
} catch (e: RuntimeException) {
    null
}

internal actual fun encodeEditedImage(bitmap: ImageBitmap, pngBudget: Int, jpegQuality: Int): EncodedImage? {
    val pixels = bitmap.asAndroidBitmap()
    if (pngBudget > 0) {
        val png = compress(pixels, Bitmap.CompressFormat.PNG, 100) ?: return null
        if (png.size <= pngBudget) return EncodedImage(png, "image/png", "png")
    }
    val jpeg = compress(pixels, Bitmap.CompressFormat.JPEG, jpegQuality) ?: return null
    return EncodedImage(jpeg, "image/jpeg", "jpg")
}

private fun compress(bitmap: Bitmap, format: Bitmap.CompressFormat, quality: Int): ByteArray? =
    ByteArrayOutputStream().use { out -> if (bitmap.compress(format, quality, out)) out.toByteArray() else null }
