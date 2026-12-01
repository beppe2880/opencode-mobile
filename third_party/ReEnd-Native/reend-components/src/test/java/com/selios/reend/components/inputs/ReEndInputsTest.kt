package com.selios.reend.components.inputs

import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndColors
import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndInputsTest {

    private val colors = ReEndColors.Dark

    // ── ReEndFieldState / enums ────────────────────────────────────────────────

    @Test
    fun fieldStateCoversAllVariants() {
        assertEquals(4, ReEndFieldState.entries.size)
        assertEquals(3, ReEndInputSize.entries.size)
        assertEquals(4, ReEndHelperTextState.entries.size)
    }

    @Test
    fun inputSizeHeightsMatchSpec() {
        assertEquals(32.dp, inputHeight(ReEndInputSize.Sm))
        assertEquals(44.dp, inputHeight(ReEndInputSize.Md))
        assertEquals(52.dp, inputHeight(ReEndInputSize.Lg))
    }

    // ── Colores de borde / ayuda / contador ───────────────────────────────────

    @Test
    fun borderColorFollowsStateAndInteraction() {
        // default, sin foco ni hover -> color de input
        assertEquals(
            colors.input,
            fieldBorderColor(colors, ReEndFieldState.Default, focused = false, hovered = false),
        )
        // default + hover -> border-strong
        assertEquals(
            colors.borderStrong,
            fieldBorderColor(colors, ReEndFieldState.Default, focused = false, hovered = true),
        )
        // default + foco -> primary
        assertEquals(
            colors.primary,
            fieldBorderColor(colors, ReEndFieldState.Default, focused = true, hovered = false),
        )
        // error / success / warning
        assertEquals(
            colors.destructive,
            fieldBorderColor(colors, ReEndFieldState.Error, focused = false, hovered = false),
        )
        assertEquals(
            colors.textSuccess,
            fieldBorderColor(colors, ReEndFieldState.Success, focused = true, hovered = false),
        )
        assertEquals(
            colors.orange,
            fieldBorderColor(colors, ReEndFieldState.Warning, focused = false, hovered = false),
        )
    }

    @Test
    fun helperTextColorMapsState() {
        assertEquals(colors.mutedForeground, helperTextColor(colors, ReEndHelperTextState.Help))
        assertEquals(colors.destructive, helperTextColor(colors, ReEndHelperTextState.Error))
        assertEquals(colors.orange, helperTextColor(colors, ReEndHelperTextState.Warning))
        assertEquals(colors.textSuccess, helperTextColor(colors, ReEndHelperTextState.Success))
    }

    @Test
    fun counterColorEscalates() {
        assertEquals(colors.destructive, counterColor(colors, count = 5, maxLength = 4))
        assertEquals(colors.orange, counterColor(colors, count = 8, maxLength = 10))
        assertEquals(colors.mutedForeground, counterColor(colors, count = 7, maxLength = 10))
        assertEquals(colors.mutedForeground, counterColor(colors, count = 3, maxLength = null))
        assertEquals(colors.mutedForeground, counterColor(colors, count = 0, maxLength = 0))
    }

    // ── NumberInput helpers ────────────────────────────────────────────────────

    @Test
    fun clampRespectsMinMax() {
        assertEquals(5f, clampFloat(5f, 0f, 10f), 0f)
        assertEquals(0f, clampFloat(-1f, 0f, null), 0f)
        assertEquals(10f, clampFloat(20f, null, 10f), 0f)
        assertEquals(5f, clampFloat(5f, null, null), 0f)
    }

    @Test
    fun formatNumberTrimsTrailingDecimals() {
        assertEquals("1", formatNumber(1.0f))
        assertEquals("0", formatNumber(0f))
        assertEquals("-2", formatNumber(-2f))
        assertEquals("1.5", formatNumber(1.5f))
    }

    // ── Date picker helpers ────────────────────────────────────────────────────

    @Test
    fun isoDatesRoundTrip() {
        val date = parseReEndIsoDate("2026-11-22")
        assertEquals("2026-11-22", date?.let { toReEndIso(it) })
        assertEquals("2026.11.22", date?.let { formatReEndDisplay(it) })
        assertEquals(null, parseReEndIsoDate("22/11/2026"))
        assertEquals(null, parseReEndIsoDate(""))
    }

    @Test
    fun calendarGridIsMondayFirstAndAlwaysSixWeeks() {
        val grid = buildCalendarGrid(java.time.YearMonth.of(2026, 11))
        assertEquals(42, grid.size)
        // Nov 2026 empieza en domingo: la primera celda de la rejilla es el lunes 26 de octubre.
        assertEquals(java.time.LocalDate.of(2026, 10, 26), grid.first())
        assertEquals(java.time.DayOfWeek.MONDAY, grid.first().dayOfWeek)
    }
}
