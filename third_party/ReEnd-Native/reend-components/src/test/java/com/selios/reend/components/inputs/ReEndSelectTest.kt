package com.selios.reend.components.inputs

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Cobertura de la lógica pura de navegación y typeahead de [ReEndSelect]; no
 * requiere composición ni dispositivo.
 */
class ReEndSelectTest {

    private val labels = listOf("Operations", "Engineering", "Research")
    private val allEnabled = listOf(true, true, true)

    // ── Buffer de typeahead ───────────────────────────────────────────────────

    @Test
    fun `consecutive characters accumulate inside the timeout window`() {
        var buffer = reEndSelectTypeaheadAppend(
            buffer = ReEndSelectTypeaheadBuffer(),
            character = 'e',
            nowMillis = 1_000L,
        )
        buffer = reEndSelectTypeaheadAppend(buffer, 'n', nowMillis = 1_300L)

        assertEquals("en", buffer.text)
        assertEquals(1_300L, buffer.lastInputMillis)
    }

    @Test
    fun `expired buffer restarts with the new character`() {
        var buffer = reEndSelectTypeaheadAppend(
            buffer = ReEndSelectTypeaheadBuffer(),
            character = 'e',
            nowMillis = 1_000L,
        )
        buffer = reEndSelectTypeaheadAppend(buffer, 'n', nowMillis = 1_600L)

        assertEquals("n", buffer.text)
    }

    @Test
    fun `timeout boundary still appends`() {
        var buffer = reEndSelectTypeaheadAppend(
            buffer = ReEndSelectTypeaheadBuffer(),
            character = 'o',
            nowMillis = 1_000L,
        )
        buffer = reEndSelectTypeaheadAppend(buffer, 'p', nowMillis = 1_500L)

        assertEquals("op", buffer.text)
    }

    @Test
    fun `empty buffer ignores the elapsed time`() {
        val buffer = reEndSelectTypeaheadAppend(
            buffer = ReEndSelectTypeaheadBuffer(),
            character = 'r',
            nowMillis = 9_999L,
        )

        assertEquals("r", buffer.text)
    }

    // ── Índice de typeahead ───────────────────────────────────────────────────

    @Test
    fun `typeahead matches a case-insensitive prefix after the current item`() {
        assertEquals(
            1,
            reEndSelectTypeaheadIndex(labels, allEnabled, query = "e", fromIndex = 0),
        )
        assertEquals(
            2,
            reEndSelectTypeaheadIndex(labels, allEnabled, query = "RE", fromIndex = 0),
        )
        assertEquals(
            1,
            reEndSelectTypeaheadIndex(labels, allEnabled, query = "eng", fromIndex = 0),
        )
    }

    @Test
    fun `typeahead wraps around the list`() {
        assertEquals(
            0,
            reEndSelectTypeaheadIndex(labels, allEnabled, query = "o", fromIndex = 2),
        )
    }

    @Test
    fun `typeahead skips disabled items`() {
        assertEquals(
            -1,
            reEndSelectTypeaheadIndex(
                labels,
                enabled = listOf(true, false, false),
                query = "e",
                fromIndex = 0,
            ),
        )
        assertEquals(
            2,
            reEndSelectTypeaheadIndex(
                labels,
                enabled = listOf(true, false, true),
                query = "r",
                fromIndex = 0,
            ),
        )
    }

    @Test
    fun `empty query never moves the focus`() {
        assertEquals(-1, reEndSelectTypeaheadIndex(labels, allEnabled, query = "", fromIndex = 1))
        assertEquals(-1, reEndSelectTypeaheadIndex(labels, allEnabled, query = "  ", fromIndex = 1))
        assertEquals(-1, reEndSelectTypeaheadIndex(emptyList(), emptyList(), query = "a", fromIndex = 0))
    }

    // ── Índice de navegación (↑/↓, Home/End) ─────────────────────────────────

    @Test
    fun `next and previous wrap and skip disabled items`() {
        val enabled = listOf(true, false, true, true)

        assertEquals(2, reEndSelectTargetIndex(0, enabled, ReEndSelectMove.Next))
        assertEquals(3, reEndSelectTargetIndex(0, enabled, ReEndSelectMove.Previous))
        assertEquals(0, reEndSelectTargetIndex(3, enabled, ReEndSelectMove.Next))
        assertEquals(0, reEndSelectTargetIndex(2, enabled, ReEndSelectMove.Previous))
        assertEquals(2, reEndSelectTargetIndex(3, enabled, ReEndSelectMove.Previous))
    }

    @Test
    fun `home and end select the first and last enabled items`() {
        val enabled = listOf(false, true, true, false)

        assertEquals(1, reEndSelectTargetIndex(2, enabled, ReEndSelectMove.First))
        assertEquals(2, reEndSelectTargetIndex(1, enabled, ReEndSelectMove.Last))
    }

    @Test
    fun `navigation starts from the first and last item without focus`() {
        val enabled = listOf(true, true, true)

        assertEquals(0, reEndSelectTargetIndex(-1, enabled, ReEndSelectMove.Next))
        assertEquals(2, reEndSelectTargetIndex(-1, enabled, ReEndSelectMove.Previous))
    }

    @Test
    fun `navigation without enabled items returns no target`() {
        assertEquals(
            -1,
            reEndSelectTargetIndex(0, listOf(false, false), ReEndSelectMove.Next),
        )
        assertEquals(-1, reEndSelectTargetIndex(0, emptyList(), ReEndSelectMove.First))
    }
}
