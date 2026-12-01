package com.selios.reend.components.content

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndBlogLayoutTest {

    @Test
    fun `word count ignores repeated whitespace`() {
        assertEquals(0, reEndWordCount(""))
        assertEquals(0, reEndWordCount("   \n\t  "))
        assertEquals(1, reEndWordCount("hello"))
        assertEquals(3, reEndWordCount("hello   world\nagain"))
        assertEquals(4, reEndWordCount("  one two\tthree\nfour  "))
    }

    @Test
    fun `reading time rounds up at 220 words per minute`() {
        assertEquals(0, reEndReadingTimeMinutes(""))
        assertEquals(1, reEndReadingTimeMinutes("one"))
        assertEquals(1, reEndReadingTimeMinutes(wordSequence(220)))
        assertEquals(2, reEndReadingTimeMinutes(wordSequence(221)))
        assertEquals(2, reEndReadingTimeMinutes(wordSequence(440)))
        assertEquals(3, reEndReadingTimeMinutes(wordSequence(441)))
    }

    @Test
    fun `reading time honors a custom words per minute`() {
        assertEquals(1, reEndReadingTimeMinutes(wordSequence(100), wordsPerMinute = 100))
        assertEquals(2, reEndReadingTimeMinutes(wordSequence(101), wordsPerMinute = 100))
        assertEquals(5, reEndReadingTimeMinutes(wordSequence(401), wordsPerMinute = 100))
    }

    @Test
    fun `reading time is zero for a non-positive speed`() {
        assertEquals(0, reEndReadingTimeMinutes(wordSequence(10), wordsPerMinute = 0))
        assertEquals(0, reEndReadingTimeMinutes(wordSequence(10), wordsPerMinute = -1))
    }

    @Test
    fun `reading time label is human readable`() {
        assertEquals("1 min read", reEndReadingTimeLabel(wordSequence(10)))
        assertEquals("2 min read", reEndReadingTimeLabel(wordSequence(300)))
        assertEquals("0 min read", reEndReadingTimeLabel(""))
    }

    @Test
    fun `blog grid is single column below the laptop breakpoint`() {
        assertEquals(1, reEndBlogColumnCount(0.dp))
        assertEquals(1, reEndBlogColumnCount(767.dp))
        assertEquals(1, reEndBlogColumnCount(1023.dp))
        assertEquals(2, reEndBlogColumnCount(1024.dp))
        assertEquals(2, reEndBlogColumnCount(1400.dp))
    }

    @Test
    fun `blog grid clamps the requested column count`() {
        assertEquals(1, reEndBlogColumnCount(1400.dp, maxColumns = 0))
        assertEquals(1, reEndBlogColumnCount(1400.dp, maxColumns = 1))
        assertEquals(3, reEndBlogColumnCount(1400.dp, maxColumns = 3))
        assertEquals(4, reEndBlogColumnCount(1400.dp, maxColumns = 9))
    }

    private fun wordSequence(count: Int): String =
        (1..count).joinToString(separator = " ") { "word$it" }
}
