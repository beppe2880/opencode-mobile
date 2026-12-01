package com.selios.reend.components.core

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndInViewTest {

    @Test
    fun fullyVisibleNodeCoversWholeWindow() {
        assertEquals(
            1f,
            reEndVisibleFraction(
                left = 10f,
                top = 10f,
                right = 110f,
                bottom = 60f,
                windowWidth = 200f,
                windowHeight = 200f,
            ),
            0.0001f,
        )
    }

    @Test
    fun clippedNodeReportsVisibleFraction() {
        // La mitad superior queda fuera de la ventana.
        assertEquals(
            0.5f,
            reEndVisibleFraction(
                left = 0f,
                top = -50f,
                right = 100f,
                bottom = 50f,
                windowWidth = 200f,
                windowHeight = 200f,
            ),
            0.0001f,
        )
        // Parcialmente fuera por la derecha: 25 % visible.
        assertEquals(
            0.25f,
            reEndVisibleFraction(
                left = 150f,
                top = 0f,
                right = 350f,
                bottom = 100f,
                windowWidth = 200f,
                windowHeight = 200f,
            ),
            0.0001f,
        )
    }

    @Test
    fun offscreenOrDegenerateBoundsAreZero() {
        assertEquals(0f, reEndVisibleFraction(200f, 0f, 300f, 100f, 200f, 200f), 0.0001f)
        assertEquals(0f, reEndVisibleFraction(0f, 0f, 0f, 0f, 200f, 200f), 0.0001f)
        assertEquals(0f, reEndVisibleFraction(0f, 0f, 100f, 100f, 0f, 0f), 0.0001f)
    }

    @Test
    fun thresholdIsClampedAndComparedInclusively() {
        assertTrue(reEndIsInView(fraction = 0.1f, threshold = 0.1f))
        assertFalse(reEndIsInView(fraction = 0.09f, threshold = 0.1f))
        // Umbrales fuera de rango se saturan.
        assertTrue(reEndIsInView(fraction = 0.5f, threshold = -1f))
        assertFalse(reEndIsInView(fraction = 0.5f, threshold = 2f))
    }

    @Test
    fun stateHonoursOnceSemantics() {
        val once = ReEndInViewState(initiallyInView = false, threshold = 0.1f, once = true)
        once.update(Rect(0f, 0f, 100f, 100f), windowWidth = 200, windowHeight = 200)
        assertTrue(once.isInView)
        once.update(Rect(0f, 300f, 100f, 400f), windowWidth = 200, windowHeight = 200)
        assertTrue(once.isInView)

        val repeat = ReEndInViewState(initiallyInView = false, threshold = 0.1f, once = false)
        repeat.update(Rect(0f, 0f, 100f, 100f), windowWidth = 200, windowHeight = 200)
        assertTrue(repeat.isInView)
        repeat.update(Rect(0f, 300f, 100f, 400f), windowWidth = 200, windowHeight = 200)
        assertFalse(repeat.isInView)
    }

    @Test
    fun unknownWindowSizeFailsOpen() {
        val state = ReEndInViewState(initiallyInView = false, threshold = 0.1f, once = true)
        state.update(Rect(0f, 0f, 100f, 100f), windowWidth = 0, windowHeight = 0)
        assertTrue(state.isInView)
    }
}
