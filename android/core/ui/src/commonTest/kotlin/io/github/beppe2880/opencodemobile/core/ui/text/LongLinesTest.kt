package io.github.beppe2880.opencodemobile.core.ui.text

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class LongLinesTest {
    @Test
    fun aLineUpToTheLimitStaysAsItIs() {
        val line = "x".repeat(MAX_UNWRAPPED_LINE_CHARS)
        assertSame(line, line.clipUnwrapped())
    }

    @Test
    fun aLongerLineIsCutAndMarked() {
        val clipped = "<svg>".repeat(70_000).clipUnwrapped()

        assertEquals(MAX_UNWRAPPED_LINE_CHARS + LINE_CUT_MARK.length, clipped.length)
        assertEquals(LINE_CUT_MARK, clipped.takeLast(LINE_CUT_MARK.length))
    }

    @Test
    fun wideCharactersTakeTwoCellsOfTheLimit() {
        val clipped = "漢".repeat(35_000).clipUnwrapped()

        assertEquals("漢".repeat(MAX_UNWRAPPED_LINE_CHARS / 2) + LINE_CUT_MARK, clipped)
    }

    @Test
    fun theCutNeverSplitsASurrogatePair() {
        assertEquals("ab$LINE_CUT_MARK", "ab\uD83D\uDE00cd".clipUnwrapped(max = 3))
        assertEquals("ab$LINE_CUT_MARK", "ab\uD83D\uDE00cd".clipUnwrapped(max = 5))
    }

    @Test
    fun aStyledLineKeepsTheStylesOfWhatStays() {
        val style = SpanStyle(color = Color.Red)
        val line = buildAnnotatedString {
            withStyle(style) { append("val x = ") }
            append("1".repeat(10))
        }

        val clipped = line.clipUnwrapped(max = 12)

        assertEquals("val x = 1111$LINE_CUT_MARK", clipped.text)
        assertEquals(0 until 8, clipped.spanStyles.single().let { it.start until it.end })
    }
}
