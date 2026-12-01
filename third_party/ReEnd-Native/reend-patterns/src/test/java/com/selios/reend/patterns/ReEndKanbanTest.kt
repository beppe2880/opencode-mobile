package com.selios.reend.patterns

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.selios.reend.foundation.theme.ReEndColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Contrato puro del tablero: movimientos inmutables, columnas vecinas y drop target. */
class ReEndKanbanTest {

    private fun card(id: String, text: String = id) = ReEndKanbanCard(id = id, text = text)

    private fun columns() = listOf(
        ReEndKanbanColumn(
            id = "backlog",
            label = "Backlog",
            cards = listOf(card("k1"), card("k2")),
            tone = ReEndKanbanTone.Default,
        ),
        ReEndKanbanColumn(
            id = "progress",
            label = "In progress",
            cards = listOf(card("k3"), card("k4")),
            tone = ReEndKanbanTone.Primary,
        ),
        ReEndKanbanColumn(
            id = "done",
            label = "Done",
            cards = listOf(card("k5")),
            tone = ReEndKanbanTone.Success,
        ),
    )

    @Test
    fun `move across columns appends to the target`() {
        val result = reEndKanbanMoveCard(columns(), "k1", "progress")

        assertEquals(listOf("k2"), result.first().cards.map { it.id })
        assertEquals(listOf("k3", "k4", "k1"), result[1].cards.map { it.id })
    }

    @Test
    fun `move across columns inserts at the requested index`() {
        val result = reEndKanbanMoveCard(columns(), "k5", "backlog", targetIndex = 1)

        assertEquals(listOf("k1", "k5", "k2"), result.first().cards.map { it.id })
        assertEquals(emptyList<String>(), result.last().cards.map { it.id })
    }

    @Test
    fun `target index is clamped to the target size`() {
        val result = reEndKanbanMoveCard(columns(), "k1", "done", targetIndex = 99)
        assertEquals(listOf("k5", "k1"), result.last().cards.map { it.id })

        val negative = reEndKanbanMoveCard(columns(), "k1", "done", targetIndex = -5)
        assertEquals(listOf("k1", "k5"), negative.last().cards.map { it.id })
    }

    @Test
    fun `reordering inside the same column removes before inserting`() {
        val result = reEndKanbanMoveCard(columns(), "k1", "backlog", targetIndex = 1)
        assertEquals(listOf("k2", "k1"), result.first().cards.map { it.id })
    }

    @Test
    fun `same column without an index is a no-op`() {
        val source = columns()
        assertSame(source, reEndKanbanMoveCard(source, "k1", "backlog"))
    }

    @Test
    fun `unknown card or column keeps the original list`() {
        val source = columns()
        assertSame(source, reEndKanbanMoveCard(source, "missing", "done"))
        assertSame(source, reEndKanbanMoveCard(source, "k1", "missing"))
    }

    @Test
    fun `the source list is never mutated`() {
        val source = columns()
        reEndKanbanMoveCard(source, "k1", "done")

        assertEquals(listOf("k1", "k2"), source.first().cards.map { it.id })
        assertEquals(listOf("k5"), source.last().cards.map { it.id })
    }

    @Test
    fun `adjacent column ids clamp at both ends`() {
        val source = columns()
        assertEquals(
            "progress",
            reEndKanbanAdjacentColumnId(source, "backlog", ReEndKanbanDirection.Next),
        )
        assertEquals(
            "progress",
            reEndKanbanAdjacentColumnId(source, "done", ReEndKanbanDirection.Previous),
        )
        assertNull(reEndKanbanAdjacentColumnId(source, "backlog", ReEndKanbanDirection.Previous))
        assertNull(reEndKanbanAdjacentColumnId(source, "done", ReEndKanbanDirection.Next))
        assertNull(reEndKanbanAdjacentColumnId(source, "missing", ReEndKanbanDirection.Next))
    }

    @Test
    fun `keyboard move uses the adjacent column`() {
        val next = reEndKanbanMoveCardToAdjacentColumn(
            columns = columns(),
            cardId = "k1",
            fromColumnId = "backlog",
            direction = ReEndKanbanDirection.Next,
        )
        assertEquals(listOf("k2"), next.first().cards.map { it.id })
        assertEquals(listOf("k3", "k4", "k1"), next[1].cards.map { it.id })

        val source = columns()
        assertSame(
            source,
            reEndKanbanMoveCardToAdjacentColumn(
                source,
                "k1",
                "backlog",
                ReEndKanbanDirection.Previous,
            ),
        )
    }

    @Test
    fun `drop target resolves the column containing the pointer`() {
        val bounds = mapOf(
            "backlog" to Rect(0f, 0f, 200f, 400f),
            "progress" to Rect(216f, 0f, 416f, 400f),
        )
        assertEquals("backlog", reEndKanbanColumnAt(bounds, Offset(10f, 20f)))
        assertEquals("progress", reEndKanbanColumnAt(bounds, Offset(300f, 200f)))
        assertNull(reEndKanbanColumnAt(bounds, Offset(205f, 200f)))
    }

    @Test
    fun `column description follows the web aria label`() {
        assertEquals("BACKLOG column, 2 cards", reEndKanbanColumnDescription("Backlog", 2))
        assertEquals("DONE column, 1 card", reEndKanbanColumnDescription("done", 1))
        assertEquals("EMPTY column, 0 cards", reEndKanbanColumnDescription("empty", -3))
    }

    @Test
    fun `tone maps to semantic tokens`() {
        val colors = ReEndColors.Dark
        assertEquals(colors.mutedForeground, reEndKanbanToneColor(colors, ReEndKanbanTone.Default))
        assertEquals(colors.primary, reEndKanbanToneColor(colors, ReEndKanbanTone.Primary))
        assertEquals(colors.orange, reEndKanbanToneColor(colors, ReEndKanbanTone.Warning))
        assertEquals(colors.green, reEndKanbanToneColor(colors, ReEndKanbanTone.Success))
    }
}
