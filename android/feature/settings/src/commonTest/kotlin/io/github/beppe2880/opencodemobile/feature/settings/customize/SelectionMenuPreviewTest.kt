package io.github.beppe2880.opencodemobile.feature.settings.customize

import kotlin.test.Test
import kotlin.test.assertEquals

class SelectionMenuPreviewTest {
    @Test
    fun theMoreButtonTakesRoomOnlyWhenItIsNeeded() {
        val widths = listOf(50f, 40f, 60f)
        assertEquals(3, fittingItems(widths, room = 150f, more = 30f))
        assertEquals(2, fittingItems(widths, room = 149f, more = 30f))
        assertEquals(2, fittingItems(widths, room = 150f, more = 30f, always = true))
        assertEquals(1, fittingItems(widths, room = 119f, more = 30f))
    }
}
