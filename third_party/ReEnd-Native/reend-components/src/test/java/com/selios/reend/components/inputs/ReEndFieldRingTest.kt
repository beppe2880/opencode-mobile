package com.selios.reend.components.inputs

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndFieldRingTest {

    @Test
    fun strokeGrowsLinearlyFromZeroToFourDp() {
        val density = Density(density = 2f)
        assertEquals(0f, reEndFieldRingStrokePx(4.dp, progress = 0f, density = density), 0.001f)
        assertEquals(4f, reEndFieldRingStrokePx(4.dp, progress = 0.5f, density = density), 0.001f)
        assertEquals(8f, reEndFieldRingStrokePx(4.dp, progress = 1f, density = density), 0.001f)
        // El progreso se acota: nunca supera el grosor nominal.
        assertEquals(8f, reEndFieldRingStrokePx(4.dp, progress = 4f, density = density), 0.001f)
    }

    @Test
    fun onlyRisingEdgesFlash() {
        // Sin transición no hay destello: evita el flash al entrar en pantalla.
        assertFalse(reEndFieldShouldFlash(previous = true, current = true))
        assertFalse(reEndFieldShouldFlash(previous = false, current = false))
        assertFalse(reEndFieldShouldFlash(previous = true, current = false))
        assertTrue(reEndFieldShouldFlash(previous = false, current = true))
    }

    @Test
    fun flashStartsAndEndsInvisible() {
        val peak = ReEndFieldFlashPeakAlpha
        assertEquals(0f, reEndFieldFlashAlpha(peakAlpha = peak, flash = 0f), 0.001f)
        assertEquals(peak, reEndFieldFlashAlpha(peakAlpha = peak, flash = 1f), 0.001f)
        assertEquals(peak / 2f, reEndFieldFlashAlpha(peakAlpha = peak, flash = 0.5f), 0.001f)
        // El destello vuelve a 0: no deja un anillo permanente.
        assertEquals(0f, reEndFieldFlashAlpha(peakAlpha = peak, flash = 0f), 0.001f)
    }
}
