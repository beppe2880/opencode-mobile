package com.selios.reend.components.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Cobertura de la resolución de click opcional compartida por `ReEndCard`,
 * `ReEndListItem` y `ReEndTimelineItem`.
 */
class ReEndInteractionTest {

    @Test
    fun `without onClick the item stays static`() {
        assertNull(reEndClickHandler(enabled = true, onClick = null))
    }

    @Test
    fun `enabled item exposes the provided onClick`() {
        val callback: () -> Unit = {}
        assertSame(callback, reEndClickHandler(enabled = true, onClick = callback))
    }

    @Test
    fun `disabled card suppresses its onClick`() {
        assertNull(reEndClickHandler(enabled = false, onClick = {}))
    }

    @Test
    fun `resolved handler invokes the consumer callback once`() {
        var clicks = 0
        val handler = reEndClickHandler(enabled = true, onClick = { clicks++ })

        handler?.invoke()

        assertEquals(1, clicks)
    }

    @Test
    fun `disabled handler is not invocable`() {
        var clicks = 0
        val handler = reEndClickHandler(enabled = false, onClick = { clicks++ })

        handler?.invoke()

        assertEquals(0, clicks)
    }
}
