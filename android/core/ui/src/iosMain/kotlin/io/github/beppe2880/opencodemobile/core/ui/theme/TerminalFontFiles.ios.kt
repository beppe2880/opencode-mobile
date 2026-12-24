package io.github.beppe2880.opencodemobile.core.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import org.jetbrains.skia.Data
import org.jetbrains.skia.FontMgr

actual fun loadFontFamily(bytes: ByteArray): FontFamily? {
    // Compose throws while drawing a font Skia cannot read: ask Skia first.
    FontMgr.default.makeFromData(Data.makeFromBytes(bytes)) ?: return null
    return FontFamily(Font(identity = "imported-${bytes.size}-${bytes.contentHashCode()}", data = bytes))
}
