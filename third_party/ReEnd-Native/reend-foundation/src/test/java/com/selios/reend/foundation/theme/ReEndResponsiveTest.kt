package com.selios.reend.foundation.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndResponsiveTest {

    @Test
    fun `breakpoint classes follow the native tokens`() {
        assertEquals(ReEndBreakpointClass.Mobile, reEndBreakpointFor(320.dp))
        assertEquals(ReEndBreakpointClass.Mobile, reEndBreakpointFor(479.dp))
        assertEquals(ReEndBreakpointClass.Tablet, reEndBreakpointFor(480.dp))
        assertEquals(ReEndBreakpointClass.Tablet, reEndBreakpointFor(767.dp))
        assertEquals(ReEndBreakpointClass.Laptop, reEndBreakpointFor(768.dp))
        assertEquals(ReEndBreakpointClass.Laptop, reEndBreakpointFor(1023.dp))
        assertEquals(ReEndBreakpointClass.Desktop, reEndBreakpointFor(1024.dp))
        assertEquals(ReEndBreakpointClass.Desktop, reEndBreakpointFor(1279.dp))
        assertEquals(ReEndBreakpointClass.Wide, reEndBreakpointFor(1280.dp))
        assertEquals(ReEndBreakpointClass.Wide, reEndBreakpointFor(1536.dp))
    }

    @Test
    fun `negative width behaves as mobile`() {
        assertEquals(ReEndBreakpointClass.Mobile, reEndBreakpointFor((-1).dp))
    }

    @Test
    fun `compact helper uses the sidebar breakpoint by default`() {
        assertTrue(reEndIsCompact(width = 767.dp))
        assertFalse(reEndIsCompact(width = 768.dp))
        assertTrue(reEndIsCompact(width = 479.dp, breakpoint = ReEndBreakpoint.mobile))
        assertFalse(reEndIsCompact(width = 480.dp, breakpoint = ReEndBreakpoint.mobile))
    }
}
