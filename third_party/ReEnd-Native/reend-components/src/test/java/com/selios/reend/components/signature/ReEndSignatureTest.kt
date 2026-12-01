package com.selios.reend.components.signature

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndSignatureTest {

    @Test
    fun dataStreamIntervalMapsExpectedValues() {
        assertEquals(2000, dataStreamIntervalMs(1))
        assertEquals(1500, dataStreamIntervalMs(2))
        assertEquals(1000, dataStreamIntervalMs(3))
        assertEquals(600, dataStreamIntervalMs(4))
        assertEquals(300, dataStreamIntervalMs(5))
        // out of range clamps to default speed 3
        assertEquals(1000, dataStreamIntervalMs(0))
        assertEquals(1000, dataStreamIntervalMs(99))
        assertEquals(1000, dataStreamIntervalMs(-1))
    }

    @Test
    fun dataStreamColorOverridesWin() {
        val c = ReEndColors.Dark
        val msg = ReEndDataStreamMessage("plain")
        assertEquals(c.mutedForeground, resolveDataStreamColor(msg, ReEndDataStreamColorMode.Mono, c))
        assertEquals(c.primary, resolveDataStreamColor(msg, ReEndDataStreamColorMode.Classified, c))
        assertEquals(c.cyan, resolveDataStreamColor(msg, ReEndDataStreamColorMode.Transmission, c))
    }

    @Test
    fun dataStreamColorResolvesByTypeAndPrefix() {
        val c = ReEndColors.Dark
        assertEquals(c.cyan, resolveDataStreamColor(ReEndDataStreamMessage("x", ReEndDataStreamMessageType.Data), null, c))
        assertEquals(c.orange, resolveDataStreamColor(ReEndDataStreamMessage("x", ReEndDataStreamMessageType.Warning), null, c))
        assertEquals(c.green, resolveDataStreamColor(ReEndDataStreamMessage("[SEC] ok"), null, c))
        assertEquals(c.blue, resolveDataStreamColor(ReEndDataStreamMessage("[NET] ok"), null, c))
        assertEquals(c.cyan, resolveDataStreamColor(ReEndDataStreamMessage("[DAT] ok"), null, c))
        assertEquals(c.purple, resolveDataStreamColor(ReEndDataStreamMessage("[GPU] ok"), null, c))
        assertEquals(c.mutedForeground, resolveDataStreamColor(ReEndDataStreamMessage("plain"), null, c))
    }

    @Test
    fun radarNormalizationClampsToUnitRange() {
        assertEquals(0.5f, normalizeRadarValue(50f, 0f, 100f), 0.0001f)
        assertEquals(0f, normalizeRadarValue(-10f, 0f, 100f), 0.0001f)
        assertEquals(1f, normalizeRadarValue(150f, 0f, 100f), 0.0001f)
        assertEquals(0.25f, normalizeRadarValue(30f, 20f, 60f), 0.0001f)
        // degenerate range (max == min) → 0
        assertEquals(0f, normalizeRadarValue(5f, 10f, 10f), 0.0001f)
    }

    @Test
    fun radarPointIndexZeroPointsUp() {
        // angleStep = π/2 → index 0 = (cx + r*sin0, cy - r*cos0) = (cx, cy - r)
        val p = radarPoint(100f, 100f, 50f, (Math.PI / 2).toFloat(), 0)
        assertEquals(100f, p.x, 0.0001f)
        assertEquals(50f, p.y, 0.0001f)
    }

    @Test
    fun hudNoiseIsDeterministicPerAreaAndSeed() {
        val a = hudNoiseSeed(320f, 180f)
        val b = hudNoiseSeed(320f, 180f)
        assertEquals(a, b)
        // Un área distinta produce un patrón distinto.
        assertNotEquals(a, hudNoiseSeed(640f, 180f))
        // La semilla explícita altera el patrón sin perder determinismo.
        assertEquals(hudNoiseSeed(320f, 180f, seed = 7), hudNoiseSeed(320f, 180f, seed = 7))
        assertNotEquals(a, hudNoiseSeed(320f, 180f, seed = 7))
        // El fotograma desplaza la secuencia cuando el grano está animado.
        assertNotEquals(a, hudNoiseSeed(320f, 180f, frame = 1))
    }

    @Test
    fun hudNoiseValuesStayInUnitRangeAndVary() {
        val seed = hudNoiseSeed(200f, 200f, seed = 42)
        val values = (0 until 64).map { hudNoiseValue(seed, it) }
        assertTrue(values.all { it in 0f..1f })
        assertTrue(values.distinct().size > 32)
        // Mismo índice → mismo valor (sin estado mutable compartido).
        assertEquals(values[0], hudNoiseValue(seed, 0), 0f)
    }

    @Test
    fun enumsExposeExpectedEntries() {
        assertEquals(3, ReEndGlitchIntensity.entries.size)
        assertEquals(3, ReEndDiamondLoaderSize.entries.size)
        assertEquals(3, ReEndDataStreamColorMode.entries.size)
        assertEquals(4, ReEndDataStreamMessageType.entries.size)
        assertEquals(4, ReEndPanelStatus.entries.size)
        assertEquals(5, ReEndTacticalBadgeVariant.entries.size)
        assertEquals(3, ReEndWarningLevel.entries.size)
        assertEquals(3, ReEndBracketSize.entries.size)
        assertEquals(2, ReEndRadarColor.entries.size)
    }

    @Test
    fun holoCardWithoutOnClickStaysDecorative() {
        assertNull(holoCardRole(null))
        // Sin handler no se publica pressed: la escala se mantiene neutra.
        assertEquals(
            1f,
            holoCardPressedScale(pressed = true, interactive = false, reduceMotion = false),
            0f,
        )
    }

    @Test
    fun holoCardWithOnClickExposesButtonRole() {
        assertEquals(Role.Button, holoCardRole {})
    }

    @Test
    fun holoCardPressedScaleIsSubtleAndReduceMotionAware() {
        assertEquals(
            0.99f,
            holoCardPressedScale(pressed = true, interactive = true, reduceMotion = false),
            0f,
        )
        assertEquals(
            1f,
            holoCardPressedScale(pressed = false, interactive = true, reduceMotion = false),
            0f,
        )
        assertEquals(
            1f,
            holoCardPressedScale(pressed = true, interactive = true, reduceMotion = true),
            0f,
        )
    }

    @Test
    fun holoCardBorderPrefersPressedOverHover() {
        val colors = ReEndColors.Dark
        assertEquals(
            colors.primary.copy(alpha = 0.5f),
            holoCardBorderColor(hovered = true, pressed = true, interactive = true, colors = colors),
        )
        assertEquals(
            colors.primary.copy(alpha = 0.3f),
            holoCardBorderColor(hovered = true, pressed = false, interactive = true, colors = colors),
        )
        assertEquals(
            colors.border,
            holoCardBorderColor(hovered = false, pressed = false, interactive = false, colors = colors),
        )
        // La tarjeta decorativa no adopta el borde de pressed aunque el estado llegue activo.
        assertEquals(
            colors.border,
            holoCardBorderColor(hovered = false, pressed = true, interactive = false, colors = colors),
        )
    }

    @Test
    fun statusAndWarningLabels() {
        assertEquals("ONLINE", panelStatusLabel(ReEndPanelStatus.Online))
        assertEquals("CAUTION", panelStatusLabel(ReEndPanelStatus.Warning))
        assertEquals("OFFLINE", panelStatusLabel(ReEndPanelStatus.Offline))
        assertEquals("SCANNING", panelStatusLabel(ReEndPanelStatus.Scanning))
        assertEquals("CAUTION", warningLevelLabel(ReEndWarningLevel.Caution))
        assertEquals("ALERT", warningLevelLabel(ReEndWarningLevel.Alert))
        assertEquals("CRITICAL", warningLevelLabel(ReEndWarningLevel.Critical))
    }

    @Test
    fun emptyTacticalTableStillReportsViewportWidth() {
        val resolved = resolveReEndTacticalColumnWidths(
            requestedWidths = emptyList(),
            measuredAutoWidths = emptyList(),
            viewportWidth = 320.dp,
        )
        assertEquals(0, resolved.widths.size)
        assertEquals(320.dp, resolved.tableWidth)
    }

    @Test
    fun automaticColumnsExpandEquallyToFillViewport() {
        val resolved = resolveReEndTacticalColumnWidths(
            requestedWidths = listOf(null, null, null),
            measuredAutoWidths = listOf(80.dp, 80.dp, 80.dp),
            viewportWidth = 300.dp,
        )
        assertEquals(3, resolved.widths.size)
        resolved.widths.forEach { width ->
            assertEquals(100f, width.value, 0.01f)
        }
        assertEquals(300.dp, resolved.tableWidth)
    }

    @Test
    fun automaticWidthUsesMinimumWhenContentIsNarrow() {
        val resolved = resolveReEndTacticalColumnWidths(
            requestedWidths = listOf(null),
            measuredAutoWidths = listOf(10.dp),
            viewportWidth = 200.dp,
            minAutoWidth = 96.dp,
        )
        assertEquals(200.dp, resolved.widths.single())
        assertEquals(200.dp, resolved.tableWidth)
    }

    @Test
    fun automaticWidthIsCappedByMax() {
        val resolved = resolveReEndTacticalColumnWidths(
            requestedWidths = listOf(null, null),
            measuredAutoWidths = listOf(1000.dp, 40.dp),
            viewportWidth = 100.dp,
            minAutoWidth = 48.dp,
            maxAutoWidth = 360.dp,
        )
        assertEquals(360.dp, resolved.widths[0])
        assertEquals(48.dp, resolved.widths[1])
        assertEquals(408.dp, resolved.tableWidth)
    }

    @Test
    fun fixedWidthsArePreservedAndAutoColumnsAbsorbExtra() {
        val resolved = resolveReEndTacticalColumnWidths(
            requestedWidths = listOf(120.dp, null),
            measuredAutoWidths = listOf(0.dp, 100.dp),
            viewportWidth = 300.dp,
            minAutoWidth = 96.dp,
        )
        assertEquals(120.dp, resolved.widths[0])
        // 120 + 96 = 216; sobran 84 para la única columna automática.
        assertEquals(180.dp, resolved.widths[1])
        assertEquals(300.dp, resolved.tableWidth)
    }

    @Test
    fun allFixedColumnsExpandToFillViewport() {
        val resolved = resolveReEndTacticalColumnWidths(
            requestedWidths = listOf(100.dp, 100.dp),
            measuredAutoWidths = listOf(0.dp, 0.dp),
            viewportWidth = 300.dp,
        )
        assertEquals(150.dp, resolved.widths[0])
        assertEquals(150.dp, resolved.widths[1])
        assertEquals(300.dp, resolved.tableWidth)
    }

    @Test
    fun overflowingColumnsEnableHorizontalScroll() {
        val resolved = resolveReEndTacticalColumnWidths(
            requestedWidths = listOf(200.dp, 200.dp, 200.dp),
            measuredAutoWidths = listOf(0.dp, 0.dp, 0.dp),
            viewportWidth = 320.dp,
        )
        assertEquals(600.dp, resolved.tableWidth)
        resolved.widths.forEach { width -> assertEquals(200.dp, width) }
    }

    @Test
    fun radarAxisIndexSelectsNearestVertex() {
        val step = (Math.PI / 2).toFloat()
        assertEquals(0, radarAxisIndexAt(100f, 50f, 100f, 100f, step, 4, 50f))
        assertEquals(1, radarAxisIndexAt(150f, 100f, 100f, 100f, step, 4, 50f))
        assertEquals(2, radarAxisIndexAt(100f, 150f, 100f, 100f, step, 4, 50f))
        assertEquals(3, radarAxisIndexAt(50f, 100f, 100f, 100f, step, 4, 50f))
        assertNull(radarAxisIndexAt(100f, 100f, 100f, 100f, step, 4, 50f))
        assertNull(radarAxisIndexAt(400f, 400f, 100f, 100f, step, 4, 50f))
        assertNull(radarAxisIndexAt(100f, 50f, 100f, 100f, 0f, 4, 50f))
    }

    @Test
    fun radarSummaryListsAxesAndValues() {
        val summary = radarSummary(
            axes = listOf(ReEndRadarAxis("ASSAULT"), ReEndRadarAxis("TECH")),
            datasets = listOf(ReEndRadarDataset(values = listOf(72f, 91f), label = "ALPHA")),
        )
        assertTrue(summary.contains("ASSAULT"))
        assertTrue(summary.contains("TECH"))
        assertTrue(summary.contains("ALPHA"))
        assertTrue(summary.contains("72"))
        assertTrue(summary.contains("91"))
    }

}
