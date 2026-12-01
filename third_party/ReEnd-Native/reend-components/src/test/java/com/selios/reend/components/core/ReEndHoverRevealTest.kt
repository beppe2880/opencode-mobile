package com.selios.reend.components.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndHoverRevealTest {

    @Test
    fun `hover reveals when enabled`() {
        assertTrue(
            reEndHoverRevealVisible(hovered = true, focusWithin = false),
        )
    }

    @Test
    fun `focus within reveals without hover`() {
        assertTrue(
            reEndHoverRevealVisible(hovered = false, focusWithin = true),
        )
    }

    @Test
    fun `hidden when neither hover nor focus`() {
        assertFalse(
            reEndHoverRevealVisible(hovered = false, focusWithin = false),
        )
    }

    @Test
    fun `disabled primitive never reveals`() {
        assertFalse(
            reEndHoverRevealVisible(
                hovered = true,
                focusWithin = true,
                enabled = false,
            ),
        )
    }

    @Test
    fun `slots can disable hover or focus independently`() {
        assertFalse(
            reEndHoverRevealVisible(
                hovered = true,
                focusWithin = false,
                revealOnHover = false,
            ),
        )
        assertTrue(
            reEndHoverRevealVisible(
                hovered = false,
                focusWithin = true,
                revealOnHover = false,
            ),
        )
        assertFalse(
            reEndHoverRevealVisible(
                hovered = false,
                focusWithin = true,
                revealOnFocus = false,
            ),
        )
        assertTrue(
            reEndHoverRevealVisible(
                hovered = true,
                focusWithin = false,
                revealOnFocus = false,
            ),
        )
    }

    @Test
    fun `tap reveals on touch devices`() {
        assertTrue(
            reEndHoverRevealVisible(
                hovered = false,
                focusWithin = false,
                tapped = true,
            ),
        )
        assertFalse(
            reEndHoverRevealVisible(
                hovered = false,
                focusWithin = false,
                tapped = false,
            ),
        )
    }

    @Test
    fun `tap counterpart can be disabled`() {
        assertFalse(
            reEndHoverRevealVisible(
                hovered = false,
                focusWithin = false,
                tapped = true,
                revealOnTap = false,
            ),
        )
    }

    @Test
    fun `duration matches the 200 ms web token`() {
        assertEquals(200, ReEndHoverRevealDurationMillis)
    }
}
