package io.github.beppe2880.opencodemobile.feature.chat

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.window.DialogProperties
import java.io.File
import java.io.FileInputStream
import java.io.IOException

internal actual fun decodeImage(bytes: ByteArray, maxSide: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds, maxSide) })
        ?.asImageBitmap()
}

// Streamed from the file by the platform decoder: the encoded image never enters the Java heap.
internal actual fun decodeImageFile(path: String, maxSide: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds, maxSide) })?.asImageBitmap()
}

private fun sampleSize(bounds: BitmapFactory.Options, maxSide: Int): Int {
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    return sample
}

internal actual fun readFileHead(path: String, maxBytes: Int): ByteArray? = try {
    val file = File(path)
    val buffer = ByteArray(minOf(file.length(), maxBytes.toLong()).toInt())
    FileInputStream(file).use { input ->
        var read = 0
        while (read < buffer.size) {
            val n = input.read(buffer, read, buffer.size - read)
            if (n < 0) break
            read += n
        }
        if (read == buffer.size) buffer else buffer.copyOf(read)
    }
} catch (e: IOException) {
    null
}

internal actual fun edgeToEdgeDialogProperties() = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
