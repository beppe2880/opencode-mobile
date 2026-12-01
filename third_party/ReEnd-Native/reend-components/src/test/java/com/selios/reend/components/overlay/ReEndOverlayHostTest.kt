package com.selios.reend.components.overlay

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndOverlayHostTest {

    @Test
    fun `backdrop blur is supported from api 31`() {
        assertFalse(reEndSupportsBackdropBlur(30))
        assertTrue(reEndSupportsBackdropBlur(31))
        assertTrue(reEndSupportsBackdropBlur(36))
    }

    @Test
    fun `default blur radius matches web backdrop blur`() {
        assertEquals(4.dp, ReEndBackdropBlurRadius)
    }

    @Test
    fun `host state tracks nested overlays`() {
        val state = ReEndOverlayHostState()
        val first = Any()
        val second = Any()

        assertFalse(state.isOverlayOpen)
        assertEquals(0, state.overlayCount)
        assertNull(state.requestedBlurRadius)

        state.onOverlayEnter(first, 4.dp)
        assertTrue(state.isOverlayOpen)
        assertEquals(1, state.overlayCount)
        assertEquals(4.dp, state.requestedBlurRadius)

        state.onOverlayEnter(second, 8.dp)
        assertEquals(2, state.overlayCount)
        assertEquals(8.dp, state.requestedBlurRadius)

        state.onOverlayExit(second)
        assertEquals(1, state.overlayCount)
        assertEquals(4.dp, state.requestedBlurRadius)

        state.onOverlayExit(first)
        assertFalse(state.isOverlayOpen)
        assertNull(state.requestedBlurRadius)
    }

    @Test
    fun `host state clamps negative radius and ignores unknown releases`() {
        val state = ReEndOverlayHostState()
        val token = Any()

        state.onOverlayEnter(token, (-2).dp)
        assertEquals(0.dp, state.requestedBlurRadius)

        state.onOverlayExit(Any())
        assertEquals(1, state.overlayCount)

        state.onOverlayExit(token)
        assertFalse(state.isOverlayOpen)
    }

    @Test
    fun `manual show and hide control overlay visibility`() {
        val state = ReEndOverlayHostState()

        state.show(6.dp)
        assertTrue(state.isOverlayOpen)
        assertEquals(1, state.overlayCount)
        assertEquals(6.dp, state.requestedBlurRadius)

        state.hide()
        assertFalse(state.isOverlayOpen)
        assertNull(state.requestedBlurRadius)
    }
}
