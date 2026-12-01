package com.selios.reend.components.utility

import androidx.compose.ui.graphics.Color
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.rgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndHighlightTextTest {

    @Test
    fun `finds every non overlapping match`() {
        val ranges = reEndFindHighlightRanges("Endfield and Endfield", "Endfield")
        assertEquals(listOf(0..7, 13..20), ranges)
    }

    @Test
    fun `matching is case insensitive by default`() {
        val ranges = reEndFindHighlightRanges("ENDFIELD · endfield", "endfield")
        assertEquals(listOf(0..7, 11..18), ranges)
    }

    @Test
    fun `can be case sensitive`() {
        val ranges = reEndFindHighlightRanges("ENDFIELD · endfield", "endfield", ignoreCase = false)
        assertEquals(listOf(11..18), ranges)
    }

    @Test
    fun `repeated characters never overlap`() {
        // Como un buscador real: "aa" en "aaaa" son dos coincidencias consecutivas.
        assertEquals(listOf(0..1, 2..3), reEndFindHighlightRanges("aaaa", "aa"))
    }

    @Test
    fun `blank query and empty text produce no ranges`() {
        assertTrue(reEndFindHighlightRanges("Arknights", "").isEmpty())
        assertTrue(reEndFindHighlightRanges("Arknights", "   ").isEmpty())
        assertTrue(reEndFindHighlightRanges("", "Arknights").isEmpty())
        assertTrue(reEndFindHighlightRanges("Arknights", "Talos").isEmpty())
    }

    @Test
    fun `query longer than text is safe`() {
        assertTrue(reEndFindHighlightRanges("ReEnd", "ReEnd Design").isEmpty())
    }

    @Test
    fun `merge clamps out of bounds ranges`() {
        val merged = reEndMergeHighlightRanges(
            ranges = listOf(-4..2, 8..99),
            textLength = 10,
        )
        assertEquals(listOf(0..2, 8..9), merged)
    }

    @Test
    fun `merge joins overlapping and adjacent ranges`() {
        val merged = reEndMergeHighlightRanges(
            ranges = listOf(4..6, 0..1, 2..3, 5..8),
            textLength = 20,
        )
        assertEquals(listOf(0..8), merged)
    }

    @Test
    fun `merge discards invalid and empty ranges`() {
        val merged = reEndMergeHighlightRanges(
            ranges = listOf(6..2, 12..14),
            textLength = 10,
        )
        assertTrue(merged.isEmpty())
    }

    @Test
    fun `merge with empty text returns empty list`() {
        assertTrue(reEndMergeHighlightRanges(listOf(0..0), textLength = 0).isEmpty())
    }

    @Test
    fun `build applies one span per merged range`() {
        val highlighted = buildReEndHighlightedText(
            text = "Arknights Endfield",
            ranges = listOf(10..17),
            highlightColor = Color.Red,
            highlightBackground = Color.Yellow,
        )

        assertEquals("Arknights Endfield", highlighted.text)
        assertEquals(1, highlighted.spanStyles.size)
        val span = highlighted.spanStyles.first()
        assertEquals(10, span.start)
        assertEquals(18, span.end)
        assertEquals(Color.Red, span.item.color)
        assertEquals(Color.Yellow, span.item.background)
    }

    @Test
    fun `build without ranges keeps plain text`() {
        val highlighted = buildReEndHighlightedText(
            text = "No matches",
            ranges = emptyList(),
            highlightColor = Color.Red,
            highlightBackground = Color.Yellow,
        )

        assertEquals("No matches", highlighted.text)
        assertTrue(highlighted.spanStyles.isEmpty())
    }

    @Test
    fun `highlight background follows the theme tokens`() {
        // mark { background: rgba(255,212,41,.2) } / .light mark { rgba(255,180,0,.15) }
        assertEquals(rgb(255, 212, 41, 0.2f), reEndHighlightBackgroundColor(ReEndColors.Dark))
        assertEquals(rgb(255, 180, 0, 0.15f), reEndHighlightBackgroundColor(ReEndColors.Light))
    }
}
