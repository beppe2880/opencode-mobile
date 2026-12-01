package com.selios.reend.components.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndCardTest {

    @Test
    fun `rarity glyphs combine filled and empty diamonds`() {
        assertEquals("◆◆◆◆◆◆", rarityGlyphs(6))
        assertEquals("◆◆◆◆◆◇", rarityGlyphs(5))
        assertEquals("◆◇◇◇◇◇", rarityGlyphs(1))
    }

    @Test
    fun `rarity glyphs are clamped to 1 dot 6`() {
        assertEquals("◆◆◆◆◆◆", rarityGlyphs(9))
        assertEquals("◆◇◇◇◇◇", rarityGlyphs(0))
        assertEquals("◆◇◇◇◇◇", rarityGlyphs(-2))
    }

    @Test
    fun `rarity glyphs always have six diamonds`() {
        for (r in 1..6) {
            assertEquals(6, rarityGlyphs(r).length)
        }
    }

    @Test
    fun `link card without href delegates to onClick`() {
        var clicks = 0
        var opened: Pair<String, Boolean>? = null

        reEndLinkCardClick(
            href = null,
            external = false,
            onOpenLink = { url, external -> opened = url to external },
            onClick = { clicks++ },
        )

        assertEquals(1, clicks)
        assertEquals(null, opened)
    }

    @Test
    fun `link card with href delegates to onOpenLink and not onClick`() {
        var clicks = 0
        var opened: Pair<String, Boolean>? = null

        reEndLinkCardClick(
            href = "https://example.com",
            external = true,
            onOpenLink = { url, external -> opened = url to external },
            onClick = { clicks++ },
        )

        assertEquals(0, clicks)
        assertEquals("https://example.com" to true, opened)
    }

    @Test
    fun `link card with href and no host handler is a no-op`() {
        var clicks = 0

        reEndLinkCardClick(
            href = "https://example.com",
            external = false,
            onOpenLink = null,
            onClick = { clicks++ },
        )

        assertEquals(0, clicks)
    }
}
