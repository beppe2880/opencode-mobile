package com.selios.reend.foundation.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndEffectsTest {

    private val primary = Color(0xFFFFD429)

    @Test
    fun `shadow presets mirror the web tokens`() {
        // --shadow-sm: 0 1px 2px 0 rgb(0 0 0 / 0.3)
        assertEquals(1.dp, ReEndShadows.sm(primary).offsetY)
        assertEquals(2.dp, ReEndShadows.sm(primary).blur)
        assertEquals(0.dp, ReEndShadows.sm(primary).spread)

        // --shadow-lg: 0 10px 15px -3px … / 0 4px 6px -4px …
        assertEquals(15.dp, ReEndShadows.lg(primary).blur)
        assertEquals((-3).dp, ReEndShadows.lg(primary).spread)
        assertEquals(6.dp, ReEndShadows.lgSecondary(primary).blur)
        assertEquals((-4).dp, ReEndShadows.lgSecondary(primary).spread)
    }

    @Test
    fun `glow presets keep the css blur radius`() {
        // --shadow-glow: 0 0 20px hsl(var(--primary) / 0.2)
        assertEquals(20.dp, ReEndShadows.glow(primary).blur)
        // --shadow-accent: 0 0 16px hsl(var(--primary) / 0.35)
        assertEquals(16.dp, ReEndShadows.accent(primary).blur)
        // --shadow-glow-sm/md/lg: 6/12/24 px
        assertEquals(6.dp, ReEndShadows.glowSm(primary).blur)
        assertEquals(12.dp, ReEndShadows.glowMd(primary).blur)
        assertEquals(24.dp, ReEndShadows.glowLg(primary).blur)
    }

    @Test
    fun `deep shadow matches card and dropdown hover`() {
        // hover:shadow-[0_16px_48px_rgba(0,0,0,0.5)]
        val deep = ReEndShadows.deep(primary)
        assertEquals(16.dp, deep.offsetY)
        assertEquals(48.dp, deep.blur)
        assertEquals(0.dp, deep.offsetX)
        assertEquals(0.5f, deep.color.alpha, 0.01f)
    }


    @Test
    fun `noise overlay hash is deterministic and bounded`() {
        repeat(200) { index ->
            val a = reEndNoise01(seed = 7, index = index)
            assertTrue("value=$a", a in 0f..1f)
            assertEquals(a, reEndNoise01(seed = 7, index = index), 0f)
        }
        assertNotEquals(reEndNoise01(7, 3), reEndNoise01(8, 3))
    }

}
