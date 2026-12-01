package com.selios.reend.components.content

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndHeroTest {

    @Test
    fun `hero is compact below the tablet breakpoint`() {
        assertTrue(reEndHeroIsCompact(0.dp))
        assertTrue(reEndHeroIsCompact(360.dp))
        assertTrue(reEndHeroIsCompact(767.dp))
        assertFalse(reEndHeroIsCompact(768.dp))
        assertFalse(reEndHeroIsCompact(1024.dp))
    }

    @Test
    fun `title size follows the responsive contract`() {
        assertEquals(36f, reEndHeroTitleSize(compact = true).value, 0f)
        assertEquals(56f, reEndHeroTitleSize(compact = false).value, 0f)
    }
}
