package io.github.beppe2880.opencodemobile.feature.files

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

internal sealed interface PdfOpening {
    class Ready(val document: PdfDocument) : PdfOpening
    class Failed(val problem: PdfProblem) : PdfOpening
}

/** A PDF read by the platform's [PdfRenderer], which opens one page at a time. */
internal class PdfDocument private constructor(private val renderer: PdfRenderer) {
    private val lock = Mutex()
    private var closed = false

    val pageCount: Int = renderer.pageCount

    /** Height over width of page [index]; null when it cannot be read. */
    suspend fun ratio(index: Int): Float? = page(index) { it.height.toFloat() / it.width }

    /** The [region] of page [index] as it looks when the whole page is [size] pixels; null when it cannot be drawn. */
    suspend fun render(index: Int, size: IntSize, region: IntRect): ImageBitmap? = page(index) { page ->
        val bitmap = Bitmap.createBitmap(region.width, region.height, Bitmap.Config.ARGB_8888)
        // Pages have no background of their own.
        bitmap.eraseColor(Color.WHITE)
        val matrix = Matrix().apply {
            setScale(size.width.toFloat() / page.width, size.height.toFloat() / page.height)
            postTranslate(-region.left.toFloat(), -region.top.toFloat())
        }
        page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        bitmap.asImageBitmap()
    }

    suspend fun close() = withContext(NonCancellable + Dispatchers.IO) {
        lock.withLock {
            closed = true
            renderer.close()
        }
    }

    private suspend fun <T> page(index: Int, use: (PdfRenderer.Page) -> T): T? = withContext(Dispatchers.IO) {
        lock.withLock {
            if (closed) return@withLock null
            try {
                renderer.openPage(index).use(use)
            } catch (_: RuntimeException) {
                null
            } catch (_: OutOfMemoryError) {
                null
            }
        }
    }

    companion object {
        suspend fun open(path: String): PdfOpening = withContext(Dispatchers.IO) {
            var file: ParcelFileDescriptor? = null
            try {
                file = ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(file)
                if (renderer.pageCount > 0) {
                    PdfOpening.Ready(PdfDocument(renderer))
                } else {
                    renderer.close()
                    PdfOpening.Failed(PdfProblem.Damaged)
                }
            } catch (_: SecurityException) {
                file?.closeQuietly()
                PdfOpening.Failed(PdfProblem.Protected)
            } catch (_: IOException) {
                file?.closeQuietly()
                PdfOpening.Failed(PdfProblem.Damaged)
            } catch (_: RuntimeException) {
                file?.closeQuietly()
                PdfOpening.Failed(PdfProblem.Damaged)
            }
        }

        private fun ParcelFileDescriptor.closeQuietly() {
            try {
                close()
            } catch (_: IOException) {
                // Closed already by the renderer.
            }
        }
    }
}
