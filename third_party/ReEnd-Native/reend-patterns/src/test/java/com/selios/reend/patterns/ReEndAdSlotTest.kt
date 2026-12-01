package com.selios.reend.patterns

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndAdSlotTest {

    @Test
    fun leaderboardDesktopMatchesCss() {
        val m = reEndAdSlotMetrics(ReEndAdSlotVariant.Leaderboard, compact = false)
        assertNull(m.width)
        assertEquals(728.dp, m.maxWidth)
        assertEquals(90.dp, m.minHeight)
    }

    @Test
    fun leaderboardCompactKeepsReservedHeight() {
        val m = reEndAdSlotMetrics(ReEndAdSlotVariant.Leaderboard, compact = true)
        assertEquals(320.dp, m.maxWidth)
        assertEquals(100.dp, m.minHeight)
    }

    @Test
    fun sidebarIsFixedAndHiddenOnCompact() {
        val m = reEndAdSlotMetrics(ReEndAdSlotVariant.Sidebar, compact = false)
        assertEquals(300.dp, m.width)
        assertEquals(250.dp, m.minHeight)
        assertTrue(reEndAdSlotVisible(ReEndAdSlotVariant.Sidebar, compact = false))
        assertFalse(reEndAdSlotVisible(ReEndAdSlotVariant.Sidebar, compact = true))
    }

    @Test
    fun inArticleIsFluidWithVerticalMargin() {
        val m = reEndAdSlotMetrics(ReEndAdSlotVariant.InArticle, compact = true)
        assertNull(m.width)
        assertNull(m.maxWidth)
        assertEquals(250.dp, m.minHeight)
        assertEquals(32.dp, m.verticalPadding)
        assertTrue(reEndAdSlotVisible(ReEndAdSlotVariant.InArticle, compact = true))
    }
}
