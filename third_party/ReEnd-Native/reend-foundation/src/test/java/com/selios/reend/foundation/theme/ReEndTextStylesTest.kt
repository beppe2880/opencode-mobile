package com.selios.reend.foundation.theme

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReEndTextStylesTest {

    @Test
    fun `display matches ef-display`() {
        val style = ReEndTextStyles.display()

        // .ef-display { font-family: Orbitron; line-height: .95; letter-spacing: .08em; font-weight: 700 }
        assertEquals(Orbitron, style.fontFamily)
        assertEquals(ReEndType.displayXl, style.fontSize)
        assertEquals(72f * 0.95f, style.lineHeight.value, 0.01f)
        assertEquals(FontWeight.Bold, style.fontWeight)
        assertEquals(0.08f, style.letterSpacing.value, 0.0001f)
        assertEquals(0.08f, ReEndTextStyles.displayTrackingEm, 0.0001f)
    }

    @Test
    fun `heading matches ef-heading`() {
        val style = ReEndTextStyles.heading()

        // .ef-heading { font-family: Orbitron; line-height: 1; letter-spacing: .05em }
        assertEquals(Orbitron, style.fontFamily)
        assertEquals(ReEndType.h3, style.fontSize)
        assertEquals(style.fontSize.value, style.lineHeight.value, 0.01f)
        assertEquals(0.05f, style.letterSpacing.value, 0.0001f)
        assertEquals(0.05f, ReEndTextStyles.headingTrackingEm, 0.0001f)
        // El CSS no fija peso: se hereda.
        assertNull(style.fontWeight)
    }

    @Test
    fun `overline matches ef-overline`() {
        val style = ReEndTextStyles.overline()

        // .ef-overline { font-family: JetBrains Mono; font-size: 11px; letter-spacing: .12em }
        assertEquals(JetBrainsMono, style.fontFamily)
        assertEquals(11.sp, style.fontSize)
        assertEquals(11f * ReEndType.lhCaption, style.lineHeight.value, 0.01f)
        assertEquals(0.12f, style.letterSpacing.value, 0.0001f)
        assertEquals(0.12f, ReEndTextStyles.overlineTrackingEm, 0.0001f)
        assertNull(style.fontWeight)
    }

    @Test
    fun `custom sizes keep the tracking and line-height ratios`() {
        val display = ReEndTextStyles.display(fontSize = ReEndType.h1)
        val heading = ReEndTextStyles.heading(fontSize = ReEndType.h1)

        assertEquals(48.sp, display.fontSize)
        assertEquals(48f * 0.95f, display.lineHeight.value, 0.01f)
        assertEquals(0.08f, display.letterSpacing.value, 0.0001f)

        assertEquals(48.sp, heading.fontSize)
        assertEquals(48f, heading.lineHeight.value, 0.01f)
        assertEquals(0.05f, heading.letterSpacing.value, 0.0001f)
    }
}
