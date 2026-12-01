package com.selios.reend.patterns

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cubre el contrato puro del mega menú: estado controlado/interno, hover y
 * resolución de teclado. No requiere composición ni Android runtime.
 */
class ReEndMegaMenuTest {

    private val groups = listOf(
        ReEndMegaMenuGroup(
            title = "OPERATORS",
            items = listOf(
                ReEndMegaMenuItem("5★ Operators"),
                ReEndMegaMenuItem("6★ Operators"),
            ),
        ),
        ReEndMegaMenuGroup(
            title = "RESOURCES",
            items = listOf(
                ReEndMegaMenuItem("Originium Source"),
                ReEndMegaMenuItem("LMD Farming"),
                ReEndMegaMenuItem("Skill Materials"),
            ),
        ),
    )
    private val sizes = groups.map { it.items.size }

    // ── Estado controlado / interno ─────────────────────────────────────────

    @Test
    fun `controlled value wins over internal state`() {
        assertTrue(reEndMegaMenuExpanded(expanded = true, internalExpanded = false))
        assertFalse(reEndMegaMenuExpanded(expanded = false, internalExpanded = true))
    }

    @Test
    fun `uncontrolled state uses internal value`() {
        assertTrue(reEndMegaMenuExpanded(expanded = null, internalExpanded = true))
        assertFalse(reEndMegaMenuExpanded(expanded = null, internalExpanded = false))
    }

    @Test
    fun `trigger toggles between open and closed`() {
        assertTrue(reEndMegaMenuToggle(currentExpanded = false))
        assertFalse(reEndMegaMenuToggle(currentExpanded = true))
    }

    @Test
    fun `hover opens only when enabled and closed`() {
        assertTrue(reEndMegaMenuShouldHoverOpen(hoverOpen = true, expanded = false))
        assertFalse(reEndMegaMenuShouldHoverOpen(hoverOpen = true, expanded = true))
        assertFalse(reEndMegaMenuShouldHoverOpen(hoverOpen = false, expanded = false))
    }

    @Test
    fun `reduce motion collapses the enter duration`() {
        assertEquals(150, reEndMegaMenuMotionDuration(reduceMotion = false, 150))
        assertEquals(0, reEndMegaMenuMotionDuration(reduceMotion = true, 150))
    }

    // ── Navegación de foco ──────────────────────────────────────────────────

    @Test
    fun `down and up move through the flat item list`() {
        assertEquals(1, reEndMegaMenuMoveFocus(0, sizes, ReEndMegaMenuDirection.Down))
        assertEquals(2, reEndMegaMenuMoveFocus(1, sizes, ReEndMegaMenuDirection.Down))
        assertEquals(1, reEndMegaMenuMoveFocus(2, sizes, ReEndMegaMenuDirection.Up))
    }

    @Test
    fun `down and up clamp at the ends`() {
        assertEquals(4, reEndMegaMenuMoveFocus(4, sizes, ReEndMegaMenuDirection.Down))
        assertEquals(0, reEndMegaMenuMoveFocus(0, sizes, ReEndMegaMenuDirection.Up))
    }

    @Test
    fun `right and left move between groups preserving the row`() {
        // group 0 [0,1] · group 1 [2,3,4]
        assertEquals(3, reEndMegaMenuMoveFocus(1, sizes, ReEndMegaMenuDirection.Right))
        assertEquals(0, reEndMegaMenuMoveFocus(2, sizes, ReEndMegaMenuDirection.Left))
        // El offset 2 se recorta al último ítem del grupo destino.
        assertEquals(1, reEndMegaMenuMoveFocus(4, sizes, ReEndMegaMenuDirection.Left))
    }

    @Test
    fun `right and left return null at the outer columns`() {
        assertNull(reEndMegaMenuMoveFocus(0, sizes, ReEndMegaMenuDirection.Left))
        assertNull(reEndMegaMenuMoveFocus(4, sizes, ReEndMegaMenuDirection.Right))
    }

    @Test
    fun `home and end jump to the boundaries`() {
        assertEquals(0, reEndMegaMenuMoveFocus(3, sizes, ReEndMegaMenuDirection.First))
        assertEquals(4, reEndMegaMenuMoveFocus(1, sizes, ReEndMegaMenuDirection.Last))
    }

    @Test
    fun `empty groups have no focus target`() {
        assertNull(reEndMegaMenuMoveFocus(0, listOf(0, 0), ReEndMegaMenuDirection.Down))
        assertNull(reEndMegaMenuMoveFocus(0, emptyList(), ReEndMegaMenuDirection.First))
    }

    @Test
    fun `right skips empty groups`() {
        assertEquals(1, reEndMegaMenuMoveFocus(0, listOf(1, 0, 1), ReEndMegaMenuDirection.Right))
    }

    // ── Teclado cerrado ─────────────────────────────────────────────────────

    @Test
    fun `enter opens the menu on the first item`() {
        val result = reEndMegaMenuHandleKey(
            key = ReEndMegaMenuKey.Enter,
            expanded = false,
            focusedIndex = -1,
            groupSizes = sizes,
        )
        assertTrue(result.handled)
        assertTrue(result.openMenu)
        assertEquals(0, result.focusIndex)
    }

    @Test
    fun `arrow up opens the menu on the last item`() {
        val result = reEndMegaMenuHandleKey(
            key = ReEndMegaMenuKey.ArrowUp,
            expanded = false,
            focusedIndex = -1,
            groupSizes = sizes,
        )
        assertTrue(result.openMenu)
        assertEquals(4, result.focusIndex)
    }

    @Test
    fun `escape does nothing when the menu is already closed`() {
        val result = reEndMegaMenuHandleKey(
            key = ReEndMegaMenuKey.Escape,
            expanded = false,
            focusedIndex = -1,
            groupSizes = sizes,
        )
        assertFalse(result.handled)
        assertFalse(result.closeMenu)
    }

    @Test
    fun `opening with empty groups has no focus target`() {
        val result = reEndMegaMenuHandleKey(
            key = ReEndMegaMenuKey.ArrowDown,
            expanded = false,
            focusedIndex = 0,
            groupSizes = emptyList(),
        )
        assertTrue(result.handled)
        assertTrue(result.openMenu)
        assertNull(result.focusIndex)
    }

    // ── Teclado abierto ─────────────────────────────────────────────────────

    @Test
    fun `escape closes and restores trigger focus`() {
        val result = reEndMegaMenuHandleKey(
            key = ReEndMegaMenuKey.Escape,
            expanded = true,
            focusedIndex = 2,
            groupSizes = sizes,
        )
        assertTrue(result.handled)
        assertTrue(result.closeMenu)
        assertTrue(result.restoreTriggerFocus)
        assertNull(result.focusIndex)
    }

    @Test
    fun `enter activates the focused item and closes`() {
        val result = reEndMegaMenuHandleKey(
            key = ReEndMegaMenuKey.Enter,
            expanded = true,
            focusedIndex = 3,
            groupSizes = sizes,
        )
        assertTrue(result.closeMenu)
        assertEquals(3, result.activateIndex)
    }

    @Test
    fun `enter without a focused item just closes`() {
        val result = reEndMegaMenuHandleKey(
            key = ReEndMegaMenuKey.Enter,
            expanded = true,
            focusedIndex = -1,
            groupSizes = sizes,
        )
        assertTrue(result.closeMenu)
        assertNull(result.activateIndex)
    }

    @Test
    fun `arrow down moves focus inside the open panel`() {
        val result = reEndMegaMenuHandleKey(
            key = ReEndMegaMenuKey.ArrowDown,
            expanded = true,
            focusedIndex = 1,
            groupSizes = sizes,
        )
        assertTrue(result.handled)
        assertEquals(2, result.focusIndex)
        assertFalse(result.closeMenu)
    }

    @Test
    fun `arrow right changes column inside the open panel`() {
        val result = reEndMegaMenuHandleKey(
            key = ReEndMegaMenuKey.ArrowRight,
            expanded = true,
            focusedIndex = 1,
            groupSizes = sizes,
        )
        assertEquals(3, result.focusIndex)
    }

    @Test
    fun `home and end work inside the open panel`() {
        val home = reEndMegaMenuHandleKey(
            key = ReEndMegaMenuKey.Home,
            expanded = true,
            focusedIndex = 3,
            groupSizes = sizes,
        )
        val end = reEndMegaMenuHandleKey(
            key = ReEndMegaMenuKey.End,
            expanded = true,
            focusedIndex = 0,
            groupSizes = sizes,
        )
        assertEquals(0, home.focusIndex)
        assertEquals(4, end.focusIndex)
    }

    // ── Modelo ──────────────────────────────────────────────────────────────

    @Test
    fun `item keeps its metadata and callback`() {
        var clicks = 0
        val item = ReEndMegaMenuItem(
            title = "Compare Stats",
            description = "Side-by-side",
            onClick = { clicks++ },
        )
        assertEquals("Compare Stats", item.title)
        assertEquals("Side-by-side", item.description)
        assertNull(item.icon)
        item.onClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `group exposes its items in order`() {
        assertEquals(2, groups.size)
        assertEquals("OPERATORS", groups.first().title)
        assertEquals("Originium Source", groups.last().items.first().title)
    }
}
