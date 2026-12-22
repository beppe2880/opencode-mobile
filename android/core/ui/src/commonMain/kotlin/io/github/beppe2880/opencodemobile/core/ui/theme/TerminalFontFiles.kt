package io.github.beppe2880.opencodemobile.core.ui.theme

import androidx.compose.ui.text.font.FontFamily
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.TerminalFont
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontCell
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontFile
import io.github.beppe2880.opencodemobile.core.domain.fonts.SymbolsFont
import io.github.beppe2880.opencodemobile.core.ui.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The file of a terminal font; null for the system one, which the app cannot read. */
suspend fun TerminalFont.bytes(): ByteArray? = when (this) {
    is TerminalFont.Imported -> bytes
    is TerminalFont.Bundled -> when (font) {
        MonoFont.PlexMono -> Res.readBytes("font/plex_mono_regular.ttf")
        MonoFont.JetBrainsMono -> Res.readBytes("font/jetbrains_mono_regular.ttf")
        MonoFont.System -> null
    }
}

/** The Nerd Fonts icons (see docs/licenses/NerdFonts.md) as wide and high as the characters of [font], the file of a terminal font. */
suspend fun terminalSymbols(font: ByteArray?): ByteArray = withContext(Dispatchers.Default) {
    val cell = font?.let { FontFile.inspect(it).getOrNull()?.cell } ?: FontCell.Default
    SymbolsFont.fit(Res.readBytes("files/nerdfonts/SymbolsNerdFontMono-Regular.ttf"), cell)
}

/** A font file as a family; null when the system cannot draw it. Reads the whole font: call it off the main thread. */
expect fun loadFontFamily(bytes: ByteArray): FontFamily?
