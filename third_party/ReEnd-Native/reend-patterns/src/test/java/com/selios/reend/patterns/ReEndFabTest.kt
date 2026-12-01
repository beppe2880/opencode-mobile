package com.selios.reend.patterns

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contrato puro del FAB: dimensiones, modo extendido, escala y etiqueta accesible. */
class ReEndFabTest {

    @Test
    fun `the icon fab is a 56 dp square`() {
        assertEquals(56.dp, reEndFabHeight())
        assertEquals(56.dp, reEndFabMinWidth(extended = false))
        assertEquals(0.dp, reEndFabMinWidth(extended = true))
    }

    @Test
    fun `extended requires both the flag and a visible label`() {
        assertTrue(reEndFabIsExtended(extended = true, label = "CHAT"))
        assertFalse(reEndFabIsExtended(extended = true, label = "   "))
        assertFalse(reEndFabIsExtended(extended = true, label = null))
        assertFalse(reEndFabIsExtended(extended = false, label = "CHAT"))
    }

    @Test
    fun `scale reflects hover and press unless motion is reduced`() {
        assertEquals(1f, reEndFabScaleTarget(hovered = false, pressed = false, reduceMotion = false))
        assertEquals(1.05f, reEndFabScaleTarget(hovered = true, pressed = false, reduceMotion = false))
        assertEquals(0.97f, reEndFabScaleTarget(hovered = true, pressed = true, reduceMotion = false))
        assertEquals(1f, reEndFabScaleTarget(hovered = true, pressed = true, reduceMotion = true))
    }

    @Test
    fun `the visible label wins in extended mode`() {
        assertEquals(
            "CHAT",
            reEndFabAccessibleLabel(extended = true, label = "CHAT", contentDescription = "Open chat"),
        )
        assertEquals(
            "Open chat",
            reEndFabAccessibleLabel(extended = false, label = "CHAT", contentDescription = "Open chat"),
        )
        assertEquals(
            "Open chat",
            reEndFabAccessibleLabel(extended = true, label = "  ", contentDescription = "Open chat"),
        )
    }
}
