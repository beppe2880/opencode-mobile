package com.selios.reend.components.gesture

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato puro de la primitiva drag & drop: hit-testing, estado y alternativa accesible.
 * No necesita Compose UI ni emulador.
 */
class ReEndDragAndDropTest {

    private data class Item(val id: String, val label: String = id)

    private fun state(vararg ids: String): ReEndDragAndDropState<Item> =
        ReEndDragAndDropState(
            initialItems = ids.map { Item(it) },
            idOf = { it.id },
        )

    private fun bounds(vararg entries: Pair<String, Rect>) =
        entries.map { (id, rect) -> ReEndTargetBounds(id, rect) }

    @Test
    fun `hit testing picks the target containing the point`() {
        val targets = bounds(
            "left" to Rect(0f, 0f, 100f, 100f),
            "right" to Rect(120f, 0f, 220f, 100f),
        )

        assertEquals("left", reEndTargetAt(targets, Offset(50f, 50f)))
        assertEquals("right", reEndTargetAt(targets, Offset(150f, 50f)))
    }

    @Test
    fun `hit testing returns null outside every target`() {
        val targets = bounds("left" to Rect(0f, 0f, 100f, 100f))
        assertNull(reEndTargetAt(targets, Offset(101f, 50f)))
        assertNull(reEndTargetAt(emptyList(), Offset(0f, 0f)))
    }

    @Test
    fun `hit testing gives priority to the last registered target`() {
        val targets = bounds(
            "container" to Rect(0f, 0f, 200f, 200f),
            "nested" to Rect(50f, 50f, 100f, 100f),
        )
        assertEquals("nested", reEndTargetAt(targets, Offset(60f, 60f)))
        assertEquals("container", reEndTargetAt(targets, Offset(10f, 10f)))
    }

    @Test
    fun `state targetAt uses registered bounds`() {
        val dnd = state("a")
        dnd.registerTarget(ReEndDropTarget("done", "Done")) { _, _ -> }
        dnd.updateTargetBounds("done", Rect(10f, 10f, 50f, 50f))

        assertEquals("done", dnd.targetAt(Offset(20f, 20f)))
        assertNull(dnd.targetAt(Offset(80f, 80f)))
    }

    @Test
    fun `startDrag only accepts existing items`() {
        val dnd = state("a")

        assertFalse(dnd.startDrag("missing"))
        assertFalse(dnd.isDragging)

        assertTrue(dnd.startDrag("a"))
        assertTrue(dnd.isDragging)
        assertEquals("a", dnd.draggingId)
        assertEquals(Item("a"), dnd.draggedItem)
    }

    @Test
    fun `updateTarget needs a drag and a registered target`() {
        val dnd = state("a")
        dnd.registerTarget(ReEndDropTarget("done", "Done")) { _, _ -> }

        assertFalse(dnd.updateTarget("done"))
        assertNull(dnd.hoveredTargetId)

        dnd.startDrag("a")
        assertTrue(dnd.updateTarget("done"))
        assertEquals("done", dnd.hoveredTargetId)
        assertFalse(dnd.updateTarget("done"))

        assertTrue(dnd.updateTarget("missing"))
        assertNull(dnd.hoveredTargetId)
        assertEquals(null, dnd.hoveredTargetId)
    }

    @Test
    fun `drop returns the result and invokes the target handler`() {
        val dnd = state("a", "b")
        var handled: Pair<Item, String>? = null
        dnd.registerTarget(ReEndDropTarget("done", "Done")) { item, targetId ->
            handled = item to targetId
        }

        dnd.startDrag("a")
        dnd.updateTarget("done")
        val result = dnd.drop()

        assertEquals(ReEndDropResult(Item("a"), "a", "done"), result)
        assertEquals(Item("a") to "done", handled)
        assertFalse(dnd.isDragging)
        assertNull(dnd.hoveredTargetId)
    }

    @Test
    fun `drop outside a target cancels the session`() {
        val dnd = state("a")
        dnd.registerTarget(ReEndDropTarget("done", "Done")) { _, _ -> }

        dnd.startDrag("a")
        assertNull(dnd.drop())
        assertFalse(dnd.isDragging)
    }

    @Test
    fun `cancel clears drag and hover`() {
        val dnd = state("a")
        dnd.registerTarget(ReEndDropTarget("done", "Done")) { _, _ -> }

        dnd.startDrag("a")
        dnd.updateTarget("done")
        dnd.cancel()

        assertFalse(dnd.isDragging)
        assertNull(dnd.hoveredTargetId)
    }

    @Test
    fun `accessible moveTo invokes the handler without a gesture`() {
        val dnd = state("a")
        var handled: Pair<String, String>? = null
        dnd.registerTarget(ReEndDropTarget("done", "Done")) { item, targetId ->
            handled = item.id to targetId
        }

        assertTrue(dnd.moveTo("a", "done"))
        assertEquals("a" to "done", handled)
        assertFalse(dnd.moveTo("a", "missing"))
        assertFalse(dnd.moveTo("missing", "done"))
    }

    @Test
    fun `moveTo without a mounted target handler reports failure`() {
        val dnd = state("a")
        dnd.registerTarget(ReEndDropTarget("done", "Done")) { _, _ -> }
        dnd.unregisterTarget("done")

        assertFalse(dnd.moveTo("a", "done"))
    }

    @Test
    fun `adjacentTarget clamps at both ends and starts from either end`() {
        val targets = listOf(
            ReEndDropTarget("a", "A"),
            ReEndDropTarget("b", "B"),
            ReEndDropTarget("c", "C"),
        )

        assertEquals("a", reEndAdjacentTarget(targets, null, ReEndDragDirection.Next)?.id)
        assertEquals("c", reEndAdjacentTarget(targets, null, ReEndDragDirection.Previous)?.id)
        assertEquals("b", reEndAdjacentTarget(targets, "a", ReEndDragDirection.Next)?.id)
        assertEquals("a", reEndAdjacentTarget(targets, "b", ReEndDragDirection.Previous)?.id)
        assertNull(reEndAdjacentTarget(targets, "a", ReEndDragDirection.Previous))
        assertNull(reEndAdjacentTarget(targets, "c", ReEndDragDirection.Next))
        assertNull(reEndAdjacentTarget(emptyList(), null, ReEndDragDirection.Next))
    }

    @Test
    fun `registered targets follow the logical order`() {
        val dnd = state("a")
        dnd.registerTarget(ReEndDropTarget("c", "C", order = 3)) { _, _ -> }
        dnd.registerTarget(ReEndDropTarget("a", "A", order = 1)) { _, _ -> }
        dnd.registerTarget(ReEndDropTarget("b", "B", order = 2)) { _, _ -> }

        assertEquals(listOf("a", "b", "c"), dnd.targets.map { it.id })
    }

    @Test
    fun `updating items keeps a live drag but cancels a removed item`() {
        val dnd = state("a", "b")
        dnd.registerTarget(ReEndDropTarget("done", "Done")) { _, _ -> }

        dnd.startDrag("a")
        dnd.updateTarget("done")
        dnd.updateItems(listOf(Item("a"), Item("c")))
        assertTrue(dnd.isDragging)
        assertEquals("done", dnd.hoveredTargetId)

        dnd.updateItems(listOf(Item("b"), Item("c")))
        assertFalse(dnd.isDragging)
        assertNull(dnd.hoveredTargetId)
    }

    @Test
    fun `unregistering a target clears its bounds and highlight`() {
        val dnd = state("a")
        dnd.registerTarget(ReEndDropTarget("done", "Done")) { _, _ -> }
        dnd.updateTargetBounds("done", Rect(0f, 0f, 10f, 10f))
        dnd.startDrag("a")
        dnd.updateTarget("done")

        dnd.unregisterTarget("done")

        assertTrue(dnd.targets.isEmpty())
        assertNull(dnd.hoveredTargetId)
        assertNull(dnd.targetAt(Offset(5f, 5f)))
    }
}
