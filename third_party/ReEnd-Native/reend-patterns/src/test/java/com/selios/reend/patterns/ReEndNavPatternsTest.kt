package com.selios.reend.patterns

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.Dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato puro de los patrones de navegación: estado activo, filas visibles,
 * colapso de secciones, foco/teclado y reduce-motion. No requiere composición.
 */
class ReEndNavPatternsTest {

    private val items = listOf(
        ReEndNavItem(id = "home", label = "Home"),
        ReEndNavItem(id = "docs", label = "Docs", active = true),
        ReEndNavItem(id = "external", label = "External", external = true),
    )

    private val sections = listOf(
        ReEndNavSection(
            id = "start",
            title = "GETTING STARTED",
            items = listOf(
                ReEndNavItem(id = "installation", label = "Installation"),
                ReEndNavItem(id = "quick-start", label = "Quick Start", active = true),
                ReEndNavItem(id = "configuration", label = "Configuration"),
            ),
        ),
        ReEndNavSection(
            id = "components",
            title = "COMPONENTS",
            items = listOf(
                ReEndNavItem(id = "button", label = "Button"),
                ReEndNavItem(id = "card", label = "Card"),
            ),
            initiallyExpanded = false,
        ),
    )

    // ── Estado activo ───────────────────────────────────────────────────────

    @Test
    fun `activeId wins over the item flag`() {
        assertTrue(reEndNavItemIsActive(items[0], activeId = "home"))
        assertFalse(reEndNavItemIsActive(items[1], activeId = "home"))
    }

    @Test
    fun `item flag is used when activeId is null`() {
        assertFalse(reEndNavItemIsActive(items[0], activeId = null))
        assertTrue(reEndNavItemIsActive(items[1], activeId = null))
    }

    @Test
    fun `state description combines current page and external hints`() {
        assertEquals("Current page", reEndNavStateDescription(active = true, external = false))
        assertEquals(
            "Current page, opens in a new tab",
            reEndNavStateDescription(active = true, external = true),
        )
        assertEquals("Link", reEndNavStateDescription(active = false, external = false))
        assertEquals(
            "Link, opens in a new tab",
            reEndNavStateDescription(active = false, external = true),
        )
    }

    // ── Foco y teclado ──────────────────────────────────────────────────────

    @Test
    fun `next and previous clamp at the ends`() {
        assertEquals(1, reEndNavFocusTarget(0, 3, ReEndNavFocusDirection.Next))
        assertEquals(1, reEndNavFocusTarget(2, 3, ReEndNavFocusDirection.Previous))
        assertEquals(2, reEndNavFocusTarget(2, 3, ReEndNavFocusDirection.Next))
        assertEquals(0, reEndNavFocusTarget(0, 3, ReEndNavFocusDirection.Previous))
    }

    @Test
    fun `home and end jump to the boundaries`() {
        assertEquals(0, reEndNavFocusTarget(2, 3, ReEndNavFocusDirection.First))
        assertEquals(2, reEndNavFocusTarget(0, 3, ReEndNavFocusDirection.Last))
    }

    @Test
    fun `invalid current index enters by the coherent edge`() {
        assertEquals(0, reEndNavFocusTarget(-1, 3, ReEndNavFocusDirection.Next))
        assertEquals(2, reEndNavFocusTarget(-1, 3, ReEndNavFocusDirection.Previous))
        assertEquals(0, reEndNavFocusTarget(9, 3, ReEndNavFocusDirection.First))
        assertEquals(2, reEndNavFocusTarget(9, 3, ReEndNavFocusDirection.Last))
    }

    @Test
    fun `empty collections have no focus target`() {
        assertNull(reEndNavFocusTarget(0, 0, ReEndNavFocusDirection.Next))
        assertNull(reEndNavFocusTarget(-1, -2, ReEndNavFocusDirection.Last))
    }

    @Test
    fun `horizontal keys map to shared directions`() {
        assertEquals(
            ReEndNavFocusDirection.Next,
            reEndNavHorizontalKeyDirection(Key.DirectionRight),
        )
        assertEquals(
            ReEndNavFocusDirection.Previous,
            reEndNavHorizontalKeyDirection(Key.DirectionLeft),
        )
        assertEquals(
            ReEndNavFocusDirection.First,
            reEndNavHorizontalKeyDirection(Key.MoveHome),
        )
        assertEquals(
            ReEndNavFocusDirection.Last,
            reEndNavHorizontalKeyDirection(Key.MoveEnd),
        )
        assertNull(reEndNavHorizontalKeyDirection(Key.Enter))
    }

    @Test
    fun `vertical keys map to shared directions`() {
        assertEquals(
            ReEndNavFocusDirection.Next,
            reEndNavVerticalKeyDirection(Key.DirectionDown),
        )
        assertEquals(
            ReEndNavFocusDirection.Previous,
            reEndNavVerticalKeyDirection(Key.DirectionUp),
        )
        assertEquals(
            ReEndNavFocusDirection.First,
            reEndNavVerticalKeyDirection(Key.MoveHome),
        )
        assertEquals(
            ReEndNavFocusDirection.Last,
            reEndNavVerticalKeyDirection(Key.MoveEnd),
        )
        assertNull(reEndNavVerticalKeyDirection(Key.DirectionLeft))
    }

    // ── Responsive y motion ─────────────────────────────────────────────────

    @Test
    fun `compact threshold is strict`() {
        assertTrue(reEndNavIsCompact(Dp(639f), Dp(640f)))
        assertFalse(reEndNavIsCompact(Dp(640f), Dp(640f)))
        assertFalse(reEndNavIsCompact(Dp(900f), Dp(640f)))
    }

    @Test
    fun `reduce motion collapses durations`() {
        assertEquals(300, reEndNavMotionDuration(reduceMotion = false, 300))
        assertEquals(0, reEndNavMotionDuration(reduceMotion = true, 300))
    }

    // ── Sidebar: filas visibles ─────────────────────────────────────────────

    @Test
    fun `sidebar rows include headers and only expanded items`() {
        val rows = reEndNavSidebarRows(
            sections = sections,
            expanded = listOf(true, false),
        )
        // start header + 3 items + components header (collapsed).
        assertEquals(5, rows.size)
        assertEquals("section:start", rows[0].key)
        assertEquals("item:start:installation", rows[1].key)
        assertEquals("item:start:quick-start", rows[2].key)
        assertEquals("item:start:configuration", rows[3].key)
        assertEquals("section:components", rows[4].key)
    }

    @Test
    fun `sidebar rows fall back to initiallyExpanded`() {
        val rows = reEndNavSidebarRows(
            sections = sections,
            expanded = emptyList(),
        )
        // start expanded by default; components collapsed by default.
        assertEquals(5, rows.size)
        assertEquals("section:components", rows.last().key)
    }

    @Test
    fun `sidebar rows ignore collapse when collapsible is false`() {
        val rows = reEndNavSidebarRows(
            sections = sections,
            expanded = listOf(false, false),
            collapsible = false,
        )
        // 2 headers + 5 items.
        assertEquals(7, rows.size)
        assertTrue(rows.all { it is ReEndNavSidebarRow.Section || it is ReEndNavSidebarRow.Item })
        assertEquals("section:components", rows[4].key)
        assertEquals("item:components:card", rows.last().key)
    }

    @Test
    fun `row keys are unique`() {
        val rows = reEndNavSidebarRows(
            sections = sections,
            expanded = listOf(true, true),
        )
        assertEquals(rows.size, rows.map { it.key }.distinct().size)
    }

    @Test
    fun `section expanded resolves fallback`() {
        assertTrue(reEndNavSectionExpanded(listOf(true), 0, fallback = false))
        assertFalse(reEndNavSectionExpanded(listOf(false), 0, fallback = true))
        assertTrue(reEndNavSectionExpanded(emptyList(), 2, fallback = true))
    }

    // ── Sidebar: colapso y persistencia ─────────────────────────────────────

    @Test
    fun `toggle section flips only the target flag`() {
        val next = reEndNavSidebarToggleSection(listOf(true, false), 0)
        assertEquals(listOf(false, false), next)
        val again = reEndNavSidebarToggleSection(next, 1)
        assertEquals(listOf(false, true), again)
    }

    @Test
    fun `toggle section grows the list with the fallback`() {
        val next = reEndNavSidebarToggleSection(
            expanded = emptyList(),
            index = 1,
            fallback = true,
        )
        assertEquals(listOf(true, false), next)
    }

    @Test
    fun `toggle section ignores negative indexes`() {
        val current = listOf(true, false)
        assertEquals(current, reEndNavSidebarToggleSection(current, -1))
    }

    @Test
    fun `expanded code round trips and falls back per section`() {
        val code = reEndNavExpandedCode(listOf(true, false))
        assertEquals("10", code)
        assertEquals(listOf(true, false), reEndNavExpandedFlags(code, sections))
        // Un código corto usa initiallyExpanded de cada sección.
        assertEquals(listOf(true, false), reEndNavExpandedFlags("", sections))
    }

    // ── Modelo ──────────────────────────────────────────────────────────────

    @Test
    fun `item keeps metadata and callback`() {
        var clicks = 0
        val item = ReEndNavItem(
            id = "changelog",
            label = "Changelog",
            external = true,
            onClick = { clicks++ },
        )
        assertEquals("changelog", item.id)
        assertEquals("Changelog", item.label)
        assertTrue(item.external)
        item.onClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `section keeps order and initial state`() {
        assertEquals("start", sections.first().id)
        assertEquals("Quick Start", sections.first().items[1].label)
        assertFalse(sections.last().initiallyExpanded)
    }
}
