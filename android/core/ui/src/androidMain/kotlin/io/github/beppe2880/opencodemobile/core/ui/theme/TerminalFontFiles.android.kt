package io.github.beppe2880.opencodemobile.core.ui.theme

import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import java.io.File
import java.io.IOException

actual fun loadFontFamily(bytes: ByteArray): FontFamily? {
    // Before Android 10 a font can only be read from a file; once loaded the file is not needed.
    val file = try {
        File.createTempFile("font", null)
    } catch (_: IOException) {
        return null
    }
    return try {
        file.writeBytes(bytes)
        Typeface.Builder(file).build()?.let { FontFamily(it) }
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        // How some versions report a font they cannot read.
        null
    } finally {
        file.delete()
    }
}
