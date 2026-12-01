package com.selios.reend.components.core

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndShortcutsTest {

    @Test
    fun `identical strokes match`() {
        val stroke = ReEndKeyStroke(Key.K, ctrl = true)

        assertTrue(reEndKeyStrokeMatches(stroke, stroke))
    }

    @Test
    fun `every modifier must match exactly`() {
        val expected = ReEndKeyStroke(Key.K, ctrl = true)

        assertFalse(reEndKeyStrokeMatches(expected, ReEndKeyStroke(Key.K)))
        assertFalse(reEndKeyStrokeMatches(expected, ReEndKeyStroke(Key.K, meta = true)))
        assertFalse(
            reEndKeyStrokeMatches(
                expected,
                ReEndKeyStroke(Key.K, ctrl = true, shift = true),
            ),
        )
        assertFalse(
            reEndKeyStrokeMatches(
                expected,
                ReEndKeyStroke(Key.K, ctrl = true, alt = true),
            ),
        )
    }

    @Test
    fun `the key must match`() {
        assertFalse(
            reEndKeyStrokeMatches(
                ReEndKeyStroke(Key.K, ctrl = true),
                ReEndKeyStroke(Key.J, ctrl = true),
            ),
        )
    }

    @Test
    fun `modifier order is irrelevant`() {
        assertTrue(
            reEndKeyStrokeMatches(
                ReEndKeyStroke(Key.S, ctrl = true, shift = true),
                ReEndKeyStroke(Key.S, shift = true, ctrl = true),
            ),
        )
    }

    @Test
    fun `repeated key events never match`() {
        assertFalse(
            reEndKeyStrokeMatches(
                ReEndKeyStroke(Key.Escape),
                ReEndKeyStroke(Key.Escape, repeatCount = 1),
            ),
        )
    }

    @Test
    fun `shortcut respects enabled and delegates to its stroke`() {
        var triggered = 0
        val shortcut = ReEndShortcut(Key.S, ctrl = true) { triggered += 1 }

        assertEquals(ReEndKeyStroke(Key.S, ctrl = true), shortcut.stroke)
        assertTrue(shortcut.matches(ReEndKeyStroke(Key.S, ctrl = true)))
        assertFalse(shortcut.matches(ReEndKeyStroke(Key.S, meta = true)))

        val disabled = ReEndShortcut(Key.S, ctrl = true, enabled = false) { triggered += 1 }
        assertFalse(disabled.matches(ReEndKeyStroke(Key.S, ctrl = true)))

        shortcut.onTrigger()
        assertEquals(1, triggered)
    }

    @Test
    fun `ctrl and meta shortcuts are independent`() {
        val ctrl = ReEndShortcut(Key.P, ctrl = true) {}
        val meta = ReEndShortcut(Key.P, meta = true) {}

        assertTrue(reEndShortcutMatches(ctrl, ReEndKeyStroke(Key.P, ctrl = true)))
        assertFalse(reEndShortcutMatches(ctrl, ReEndKeyStroke(Key.P, meta = true)))
        assertTrue(reEndShortcutMatches(meta, ReEndKeyStroke(Key.P, meta = true)))
        assertFalse(reEndShortcutMatches(meta, ReEndKeyStroke(Key.P, ctrl = true)))
    }
}
