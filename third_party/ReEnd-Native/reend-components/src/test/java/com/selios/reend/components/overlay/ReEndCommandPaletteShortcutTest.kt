package com.selios.reend.components.overlay

import android.view.KeyEvent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndCommandPaletteShortcutTest {

    @Test
    fun shortcut_matchesCtrlK() {
        assertTrue(isReEndCommandPaletteShortcut(KeyEvent.KEYCODE_K, ctrlPressed = true, metaPressed = false))
    }

    @Test
    fun shortcut_matchesMetaK() {
        assertTrue(isReEndCommandPaletteShortcut(KeyEvent.KEYCODE_K, ctrlPressed = false, metaPressed = true))
    }

    @Test
    fun shortcut_requiresModifier() {
        assertFalse(isReEndCommandPaletteShortcut(KeyEvent.KEYCODE_K, ctrlPressed = false, metaPressed = false))
    }

    @Test
    fun shortcut_requiresK() {
        assertFalse(isReEndCommandPaletteShortcut(KeyEvent.KEYCODE_J, ctrlPressed = true, metaPressed = false))
        assertFalse(isReEndCommandPaletteShortcut(KeyEvent.KEYCODE_P, ctrlPressed = false, metaPressed = true))
    }
}
