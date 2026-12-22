package io.github.beppe2880.opencodemobile.core.ui.theme

import io.github.beppe2880.opencodemobile.core.domain.fonts.FontCell
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontException
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontFile
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontProblem
import io.github.beppe2880.opencodemobile.core.domain.fonts.SymbolsFont
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Font
import java.awt.font.FontRenderContext
import java.awt.geom.Rectangle2D
import java.io.File
import java.security.MessageDigest

/** The bundled fonts and the downloaded symbols, read with the JVM's own font engine to check what the app makes of them. */
class SymbolsFontFileTest {
    private val resources = File("src/commonMain/composeResources")

    /** The file the app downloads, kept here for the tests only. */
    private val symbols = File("src/androidHostTest/resources/SymbolsNerdFontMono-Regular.ttf").readBytes()
    private fun bundled(name: String) = File(resources, "font/$name.ttf").readBytes()

    @Test
    fun `the symbols are the file of the pinned release`() {
        val digest = MessageDigest.getInstance("SHA-256").digest(symbols).joinToString("") { "%02x".format(it) }
        assertEquals("fe471e538392f51910faab985fa8e192a39dd3426125edd15b71b3680df0e749", digest)
    }

    @Test
    fun `bundled fonts are measured`() {
        val plex = FontFile.inspect(bundled("plex_mono_regular")).getOrThrow()
        assertEquals("IBM Plex Mono", plex.name)
        assertTrue(plex.monospaced)
        assertEquals(FontCell(0.6f, 1.025f, 0.275f), plex.cell)
        assertEquals(FontCell(0.6f, 1.02f, 0.3f), FontFile.inspect(bundled("jetbrains_mono_regular")).getOrThrow().cell)
        assertTrue(!FontFile.inspect(bundled("inter_regular")).getOrThrow().monospaced)
    }

    @Test
    fun `a font of symbols only is not a terminal font`() {
        assertEquals(FontProblem.NoLetters, (FontFile.inspect(symbols).exceptionOrNull() as FontException).problem)
    }

    @Test
    fun `every symbol is one cell wide and icons stay inside it`() {
        val cell = FontCell(0.6f, 1.025f, 0.275f)
        val font = Font.createFont(Font.TRUETYPE_FONT, SymbolsFont.fit(symbols, cell).inputStream()).deriveFont(1000f)
        listOf(0xF07B, 0xE718, 0xE73C, 0xF115, 0x276F, 0xF0A9E, 0xE0A0).forEach { char ->
            val (advance, box) = font.measure(char)
            assertEquals("advance of ${char.toString(16)}", 600.0, advance, 1.0)
            assertTrue("${char.toString(16)} $box", box.minX >= -1 && box.maxX <= 601 && -box.maxY >= -276 && -box.minY <= 1026)
        }
    }

    @Test
    fun `powerline separators fill the cell`() {
        val cell = FontCell(0.6f, 1.025f, 0.275f)
        val font = Font.createFont(Font.TRUETYPE_FONT, SymbolsFont.fit(symbols, cell).inputStream()).deriveFont(1000f)
        (0xE0B0..0xE0BF).forEach { char ->
            val (advance, box) = font.measure(char)
            assertEquals(600.0, advance, 1.0)
            assertTrue("${char.toString(16)} $box", box.minX <= 1 && box.maxX >= 599 && -box.maxY <= -274 && -box.minY >= 1024)
            assertTrue("${char.toString(16)} $box", box.minX >= -80 && box.maxX <= 680 && box.height < 1300 * 1.08)
        }
    }

    private fun Font.measure(char: Int): Pair<Double, Rectangle2D> {
        val glyphs = createGlyphVector(FontRenderContext(null, true, true), String(Character.toChars(char)))
        return glyphs.getGlyphMetrics(0).advanceX.toDouble() to glyphs.outline.bounds2D
    }
}
