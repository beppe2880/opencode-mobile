package com.selios.reend.foundation.content

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class ReEndTruncateTest {
    @Test
    fun endKeepsCodePointLimit() {
        assertEquals("DEPLOYM\u2026", ReEndTruncate.end("DEPLOYMENT LOG", 8))
        assertEquals("ab", ReEndTruncate.end("abc", 2).replace("\u2026", "b"))
    }

    @Test
    fun middleKeepsBothEnds() {
        assertEquals("ABCDE\u2026WXYZ", ReEndTruncate.middle("ABCDEFGHIJKLMNOPQRSTUVWXYZ", 10))
    }

    @Test
    fun surrogatesAreNotSplit() {
        assertEquals("\uD83D\uDE00\u2026", ReEndTruncate.end("\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00", 2))
    }

    @Test
    fun linesAndWordsClamp() {
        assertEquals("one\ntwo\u2026", ReEndTruncate.lines("one\ntwo\nthree", 2))
        assertEquals("deploy the\u2026", ReEndTruncate.words("deploy the package now", 2))
    }
}

class ReEndFormatTest {
    @Test
    fun englishDatesAndNumbers() {
        val format = ReEndFormat.English
        assertEquals("15 Feb 2026", format.dateFull(LocalDate(2026, 2, 15)))
        assertEquals("2026.02.15", format.dateCompact(LocalDate(2026, 2, 15)))
        assertEquals("1,247", format.numberCount(1247))
        assertEquals("12.4 MB", format.numberFileSize(13_002_342))
    }

    @Test
    fun indonesianSeparators() {
        val format = ReEndFormat.Indonesian
        assertEquals("1.247", format.numberCount(1247))
        assertEquals("12,4 MB", format.numberFileSize(13_002_342))
    }
}

class ReEndAccentTest {
    @Test
    fun limeReplacesTheBrandAccent() {
        val colors = com.selios.reend.foundation.theme.reEndThemeColors(
            darkTheme = true,
            accentMode = com.selios.reend.foundation.theme.ReEndAccentMode.Lime,
        )
        assertEquals(colors.lime, colors.primary)
        assertEquals(colors.lime, colors.ring)
        assertEquals(colors.lime, colors.textAccent)
    }
}
