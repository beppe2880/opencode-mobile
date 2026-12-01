package com.selios.reend.foundation.content

import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndTruncateTest {

    @Test
    fun `ellipsis is the typographic character`() {
        assertEquals("\u2026", ReEndTruncate.Ellipsis)
        assertEquals(1, ReEndTruncate.Ellipsis.length)
    }

    @Test
    fun `end truncates at the character limit`() {
        val result = ReEndTruncate.end("DEPLOYMENT LOG", 8)

        assertEquals("DEPLOYM\u2026", result)
        assertEquals(8, result.codePointCount(0, result.length))
        assertEquals("short", ReEndTruncate.end("short", 10))
        assertEquals("\u2026", ReEndTruncate.end("abcdef", 1))
        assertEquals("", ReEndTruncate.end("abcdef", 0))
    }

    @Test
    fun `end never splits surrogate pairs`() {
        val result = ReEndTruncate.end("a\uD83D\uDE00bcdef", 4)

        assertEquals("a\uD83D\uDE00b\u2026", result)
        assertEquals(4, result.codePointCount(0, result.length))
    }

    @Test
    fun `middle keeps both ends`() {
        assertEquals(
            "ABCDE\u2026WXYZ",
            ReEndTruncate.middle("ABCDEFGHIJKLMNOPQRSTUVWXYZ", 10),
        )
        assertEquals(
            "a\uD83D\uDE00\u2026ef",
            ReEndTruncate.middle("a\uD83D\uDE00bcdef", 5),
        )
        assertEquals("short", ReEndTruncate.middle("short", 10))
        assertEquals("\u2026", ReEndTruncate.middle("abcdef", 1))
    }

    @Test
    fun `lines clamps real line breaks`() {
        assertEquals(
            "one\ntwo\u2026",
            ReEndTruncate.lines("one\ntwo\nthree\nfour", 2),
        )
        assertEquals("one\ntwo", ReEndTruncate.lines("one\ntwo", 2))
        assertEquals("one\u2026", ReEndTruncate.lines("one\u2026\ntwo", 1))
        assertEquals("", ReEndTruncate.lines("   \n\n", 2))
    }

    @Test
    fun `lines normalizes line endings and trailing spaces`() {
        assertEquals(
            "one\ntwo",
            ReEndTruncate.lines("one \r\ntwo\r\n\r\n", 3),
        )
    }

    @Test
    fun `words clamps on word boundaries after normalization`() {
        assertEquals(
            "deploy the\u2026",
            ReEndTruncate.words("  deploy   the package now  ", 2),
        )
        assertEquals(
            "deploy the package",
            ReEndTruncate.words("deploy the package", 5),
        )
        assertEquals("deploy\u2026", ReEndTruncate.words("deploy the package", 1))
        assertEquals("", ReEndTruncate.words("   ", 2))
    }

    @Test
    fun `normalization collapses whitespace and preserves line structure`() {
        assertEquals(
            "alpha beta gamma",
            ReEndTruncate.normalizeSingleLine("  alpha \n\t beta   gamma "),
        )
        assertEquals(
            " a\n b",
            ReEndTruncate.normalizeLines(" a  \r\n b \r\n\r\n"),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative limit is rejected`() {
        ReEndTruncate.end("text", -1)
    }
}
