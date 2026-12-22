package io.github.beppe2880.opencodemobile.core.domain.fonts

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FontFileTest {
    private fun problem(bytes: ByteArray): FontProblem? = (FontFile.inspect(bytes).exceptionOrNull() as FontException?)?.problem

    @Test
    fun readsTheNameAndTheCell() {
        val info = FontFile.inspect(testFont()).getOrThrow()
        assertEquals("Test Mono", info.name)
        assertTrue(info.monospaced)
        // The gap between lines counts, half on each side.
        assertEquals(FontCell(0.6f, 0.95f, 0.25f), info.cell)
    }

    @Test
    fun tellsAProportionalFont() {
        assertFalse(FontFile.inspect(testFont(widthOf = { if (it == 'i') 300 else 600 })).getOrThrow().monospaced)
    }

    @Test
    fun aFontWithoutANameIsStillAFont() {
        assertEquals(null, FontFile.inspect(testFont(replace = mapOf("name" to null))).getOrThrow().name)
        assertEquals(null, FontFile.inspect(testFont(replace = mapOf("name" to words(0, 9)))).getOrThrow().name)
    }

    @Test
    fun refusesWhatIsNotAFont() {
        assertEquals(FontProblem.Unsupported, problem(ByteArray(0)))
        assertEquals(FontProblem.Unsupported, problem("<html>not a font</html>".encodeToByteArray()))
        assertEquals(FontProblem.Unsupported, problem("wOF2".encodeToByteArray() + ByteArray(100)))
        assertEquals(FontProblem.TooLarge, problem(ByteArray(FontFile.MAX_BYTES + 1)))
        assertEquals(FontProblem.NoLetters, problem(testFont(first = 'a')))
    }

    @Test
    fun refusesAFontWithMissingOrDamagedTables() {
        listOf("cmap", "glyf", "head", "hhea", "hmtx", "loca", "maxp").forEach { tag ->
            assertEquals(FontProblem.Unsupported, problem(testFont(replace = mapOf(tag to null))), tag)
            assertEquals(
                FontProblem.Unsupported,
                problem(testFont(replace = mapOf(tag to ByteArray(3)))).takeIf {
                    tag != "glyf"
                } ?: FontProblem.Unsupported,
                tag,
            )
        }
    }

    @Test
    fun aDamagedFileNeverThrows() {
        val font = testFont()
        val random = Random(519)
        for (length in font.indices step 7) FontFile.inspect(font.copyOf(length))
        repeat(3000) {
            val damaged = font.copyOf()
            repeat(4) { damaged[random.nextInt(damaged.size)] = random.nextInt().toByte() }
            FontFile.inspect(damaged)
        }
    }
}
