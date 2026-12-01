package com.selios.reend.foundation.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndSidebarTokensTest {

    @Test
    fun `default tokens preserve the existing sidebar metrics`() {
        val tokens = ReEndSidebarTokens.Default

        assertEquals(ReEndLayout.sidebarWidth, tokens.width)
        assertEquals(ReEndSpace.s4, tokens.padding)
        assertEquals(ReEndSpace.s1, tokens.itemGap)
        assertEquals(ReEndSpace.s2, tokens.sectionGap)
        assertEquals(ReEndSpace.s2, tokens.sectionPaddingHorizontal)
        assertEquals(ReEndSpace.s1, tokens.sectionPaddingVertical)
        assertEquals(44.dp, tokens.itemHeight)
        assertEquals(ReEndSpace.s3, tokens.itemPaddingHorizontal)
        assertEquals(ReEndSpace.s2, tokens.itemPaddingVertical)
        assertEquals(2.dp, tokens.activeIndicatorWidth)
        assertEquals(ReEndIcon.xs, tokens.iconSize)
        assertEquals(ReEndIcon.sm, tokens.triggerIconSize)
        assertEquals(48.dp, tokens.triggerHeight)
        assertEquals(ReEndSpace.s4, tokens.triggerPaddingHorizontal)
        assertEquals(ReEndSpace.s2, tokens.triggerPaddingVertical)
        assertEquals(56.dp, tokens.drawerHeaderHeight)
    }

    @Test
    fun `side bar follows the 44 dp touch target`() {
        val tokens = ReEndSidebarTokens.Default
        assertTrue(tokens.itemHeight >= 44.dp)
        assertTrue(tokens.triggerHeight >= 44.dp)
    }
}
