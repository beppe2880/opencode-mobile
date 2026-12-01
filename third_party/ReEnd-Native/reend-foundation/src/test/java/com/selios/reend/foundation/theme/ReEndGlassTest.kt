package com.selios.reend.foundation.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndGlassTest {

    @Test
    fun `palettes report their mode`() {
        assertTrue(ReEndColors.Dark.isDark)
        assertFalse(ReEndColors.Light.isDark)
    }

    @Test
    fun `standard glass mirrors panel-glass in dark`() {
        val style = reEndGlassStyle(ReEndGlassVariant.Standard, ReEndColors.Dark)

        assertEquals(rgb(20, 20, 20, 0.55f), style.background)
        assertEquals(rgb(255, 255, 255, 0.1f), style.borderColor)
        assertEquals(1.dp, style.borderWidth)
        assertEquals(16.dp, style.blurRadius)
        assertEquals(ReEndColors.Dark.foreground, style.contentColor)
        assertEquals(4.dp, style.shadow?.offsetY)
        assertEquals(24.dp, style.shadow?.blur)
        assertEquals(0.4f, style.shadow?.color?.alpha ?: 0f, 0.005f)
        assertTrue(style.hasBackdropBlur)
        assertFalse(style.reducedTransparency)
    }

    @Test
    fun `standard glass mirrors light overrides`() {
        val style = reEndGlassStyle(ReEndGlassVariant.Standard, ReEndColors.Light)

        assertEquals(rgb(255, 255, 255, 0.75f), style.background)
        assertEquals(rgb(0, 0, 0, 0.08f), style.borderColor)
        assertEquals(16.dp, style.blurRadius)
        assertEquals(ReEndColors.Light.foreground, style.contentColor)
        // `.light .panel-glass { box-shadow: 0 4px 24px rgba(0,0,0,0.08) }`
        assertEquals(0.08f, style.shadow?.color?.alpha ?: 0f, 0.005f)
        assertEquals(24.dp, style.shadow?.blur)
    }

    @Test
    fun `strong glass stays dark in both modes`() {
        val dark = reEndGlassStyle(ReEndGlassVariant.Strong, ReEndColors.Dark)
        val light = reEndGlassStyle(ReEndGlassVariant.Strong, ReEndColors.Light)

        assertEquals(rgb(10, 10, 10, 0.65f), dark.background)
        assertEquals(rgb(10, 10, 10, 0.65f), light.background)
        assertEquals(rgb(255, 255, 255, 0.08f), dark.borderColor)
        assertEquals(rgb(255, 255, 255, 0.08f), light.borderColor)
        assertEquals(12.dp, dark.blurRadius)
        assertEquals(12.dp, light.blurRadius)
        // `color: #f0f0f0` en `.panel-glass-dark`.
        assertEquals(rgb(240, 240, 240), dark.contentColor)
        assertEquals(rgb(240, 240, 240), light.contentColor)
        assertNull(dark.shadow)
        assertNull(light.shadow)
    }

    @Test
    fun `subtle glass uses panel-glass-light values`() {
        val dark = reEndGlassStyle(ReEndGlassVariant.Subtle, ReEndColors.Dark)
        val light = reEndGlassStyle(ReEndGlassVariant.Subtle, ReEndColors.Light)

        assertEquals(rgb(20, 20, 20, 0.35f), dark.background)
        assertEquals(rgb(255, 255, 255, 0.55f), light.background)
        assertEquals(rgb(255, 255, 255, 0.08f), dark.borderColor)
        assertEquals(rgb(0, 0, 0, 0.06f), light.borderColor)
        assertEquals(12.dp, dark.blurRadius)
        assertEquals(12.dp, light.blurRadius)
        assertNull(dark.shadow)
        assertNull(light.shadow)
    }

    @Test
    fun `reduced transparency falls back to surface-2 without blur`() {
        val style = reEndGlassStyle(
            variant = ReEndGlassVariant.Standard,
            colors = ReEndColors.Dark,
            reducedTransparency = true,
        )

        assertEquals(ReEndColors.Dark.surface2, style.background)
        assertEquals(0.dp, style.blurRadius)
        assertFalse(style.hasBackdropBlur)
        assertTrue(style.reducedTransparency)
        // El media query solo cambia fondo y backdrop-filter: borde y sombra permanecen.
        assertEquals(rgb(255, 255, 255, 0.1f), style.borderColor)
        assertEquals(24.dp, style.shadow?.blur)
    }

    @Test
    fun `reduced transparency keeps strong panel readable in light mode`() {
        val style = reEndGlassStyle(
            variant = ReEndGlassVariant.Strong,
            colors = ReEndColors.Light,
            reducedTransparency = true,
        )

        assertEquals(ReEndColors.Light.surface2, style.background)
        // La web deja #f0f0f0 sobre surface-2 claro; nativo corrige el contraste.
        assertEquals(ReEndColors.Light.foreground, style.contentColor)
        assertEquals(0.dp, style.blurRadius)
        assertNull(style.shadow)
    }
}
