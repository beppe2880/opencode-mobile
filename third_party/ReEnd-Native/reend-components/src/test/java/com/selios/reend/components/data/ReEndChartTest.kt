package com.selios.reend.components.data

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndChartTest {

    // ── Escalas y ticks ─────────────────────────────────────────────────────

    @Test
    fun niceTicksCoverRangeWithNiceStep() {
        val ticks = niceChartTicks(0f, 6f, targetCount = 4)

        assertEquals(listOf(0f, 2f, 4f, 6f), ticks)
        assertTrue(ticks.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun niceTicksIncludeNegativeValues() {
        val ticks = niceChartTicks(-3f, 7f, targetCount = 4)

        assertEquals(-5f, ticks.first(), 0.0001f)
        assertEquals(7.5f, ticks.last(), 0.0001f)
        assertTrue(ticks.any { it == 0f })
    }

    @Test
    fun niceTicksExpandFlatRange() {
        val ticks = niceChartTicks(5f, 5f, targetCount = 4)

        assertTrue(ticks.size >= 2)
        assertTrue(ticks.first() < 5f)
        assertTrue(ticks.last() > 5f)
    }

    @Test
    fun niceTicksFallbackForNonFiniteInput() {
        assertEquals(listOf(0f, 1f), niceChartTicks(Float.NaN, 1f))
        assertEquals(listOf(0f, 1f), niceChartTicks(0f, Float.POSITIVE_INFINITY))
    }

    @Test
    fun valueToYAndBackRoundTrip() {
        val y = chartValueToY(value = 25f, min = 0f, max = 100f, top = 10f, bottom = 110f)
        assertEquals(85f, y, 0.0001f)
        assertEquals(25f, chartYToValue(y, 0f, 100f, 10f, 110f), 0.0001f)
    }

    @Test
    fun flatDomainPinsToBottomLikeLegacyLineChart() {
        assertEquals(100f, chartValueToY(5f, min = 5f, max = 5f, top = 0f, bottom = 100f))
    }

    // ── Hit-testing cartesiano ──────────────────────────────────────────────

    @Test
    fun nearestIndexClampsToEdges() {
        assertEquals(0, chartNearestIndex(-20f, count = 5, left = 0f, right = 100f))
        assertEquals(2, chartNearestIndex(50f, count = 5, left = 0f, right = 100f))
        assertEquals(4, chartNearestIndex(500f, count = 5, left = 0f, right = 100f))
        assertNull(chartNearestIndex(50f, count = 0, left = 0f, right = 100f))
    }

    @Test
    fun barIndexUsesSlots() {
        assertEquals(0, chartSlotIndex(5f, count = 4, left = 0f, right = 100f))
        assertEquals(1, chartSlotIndex(30f, count = 4, left = 0f, right = 100f))
        assertEquals(3, chartSlotIndex(99f, count = 4, left = 0f, right = 100f))
        assertEquals(0, chartSlotIndex(-99f, count = 4, left = 0f, right = 100f))
    }

    @Test
    fun pointAndSlotPositionsMatchLayout() {
        assertEquals(50f, chartPointX(1, count = 3, left = 0f, right = 100f), 0.0001f)
        assertEquals(37.5f, chartSlotCenterX(1, count = 4, left = 0f, right = 100f), 0.0001f)
    }

    @Test
    fun labelStrideAvoidsOverlap() {
        assertEquals(1, chartLabelStride(maxLabelWidthPx = 10f, slotWidthPx = 40f))
        assertEquals(3, chartLabelStride(maxLabelWidthPx = 20f, slotWidthPx = 10f))
        assertEquals(1, chartLabelStride(maxLabelWidthPx = 20f, slotWidthPx = 0f))
    }

    // ── Tooltip ─────────────────────────────────────────────────────────────

    @Test
    fun tooltipOffsetPrefersAboveAnchor() {
        val offset = clampChartTooltipOffset(
            anchorX = 100f,
            anchorY = 100f,
            tooltipWidth = 80f,
            tooltipHeight = 40f,
            chartWidth = 200f,
            chartHeight = 200f,
        )

        assertEquals(60f, offset.x, 0.0001f)
        assertEquals(52f, offset.y, 0.0001f)
    }

    @Test
    fun tooltipOffsetFlipsBelowNearTop() {
        val offset = clampChartTooltipOffset(
            anchorX = 100f,
            anchorY = 10f,
            tooltipWidth = 80f,
            tooltipHeight = 40f,
            chartWidth = 200f,
            chartHeight = 200f,
        )

        assertEquals(18f, offset.y, 0.0001f)
    }

    @Test
    fun tooltipOffsetClampsToChartBounds() {
        val offset = clampChartTooltipOffset(
            anchorX = 2f,
            anchorY = 100f,
            tooltipWidth = 80f,
            tooltipHeight = 40f,
            chartWidth = 200f,
            chartHeight = 120f,
            margin = 4f,
        )

        assertEquals(4f, offset.x, 0.0001f)
        assertTrue(offset.y >= 4f)
        assertTrue(offset.y + 40f <= 116f)
    }

    @Test
    fun tooltipStateMovesWithinBounds() {
        val state = ReEndChartTooltipState()

        state.moveBy(1, itemCount = 3)
        assertEquals(0, state.selectedIndex)
        state.moveBy(1, itemCount = 3)
        assertEquals(1, state.selectedIndex)
        state.moveBy(-1, itemCount = 3)
        assertEquals(0, state.selectedIndex)
        state.moveBy(-1, itemCount = 3)
        assertEquals(0, state.selectedIndex)
        state.select(2)
        assertEquals(2, state.selectedIndex)
        state.select(-1)
        assertNull(state.selectedIndex)
        state.moveBy(-1, itemCount = 3)
        assertEquals(2, state.selectedIndex)
        state.clear()
        assertNull(state.selectedIndex)
        state.moveBy(1, itemCount = 0)
        assertNull(state.selectedIndex)
    }

    // ── Formato ─────────────────────────────────────────────────────────────

    @Test
    fun numberFormattingMatchesChartConventions() {
        assertEquals("6", formatChartNumber(6f))
        assertEquals("128", formatChartNumber(128f))
        assertEquals("128.5", formatChartNumber(128.5f))
        assertEquals("1.5K", formatChartNumber(1500f))
        assertEquals("2M", formatChartNumber(2_000_000f))
        assertEquals("\u2014", formatChartNumber(Float.NaN))
    }

    @Test
    fun percentFormattingUsesFractions() {
        assertEquals("0%", formatChartPercent(0f))
        assertEquals("26%", formatChartPercent(0.259f))
        assertEquals("8.3%", formatChartPercent(0.083f, decimals = 1))
    }

    // ── Pie / donut ─────────────────────────────────────────────────────────

    @Test
    fun pieSlicesSumFullCircleFromTop() {
        val slices = pieChartSlices(listOf(1f, 1f, 2f), startAngle = -90f)

        assertEquals(3, slices.size)
        assertEquals(-90f, slices[0].startAngle, 0.0001f)
        assertEquals(90f, slices[0].sweepAngle, 0.0001f)
        assertEquals(0f, slices[1].startAngle, 0.0001f)
        assertEquals(90f, slices[2].startAngle, 0.0001f)
        assertEquals(180f, slices[2].sweepAngle, 0.0001f)
        assertEquals(360f, slices.sumOf { it.sweepAngle.toDouble() }.toFloat(), 0.0001f)
        assertEquals(0.5f, slices[2].fraction, 0.0001f)
    }

    @Test
    fun pieSlicesIgnoreNonPositiveValues() {
        assertTrue(pieChartSlices(listOf(0f, -1f, Float.NaN)).isEmpty())

        val slices = pieChartSlices(listOf(2f, 0f, -3f, 2f))
        assertEquals(4, slices.size)
        assertEquals(0f, slices[1].sweepAngle, 0.0001f)
        assertEquals(0f, slices[2].sweepAngle, 0.0001f)
        assertEquals(180f, slices[0].sweepAngle, 0.0001f)
    }

    @Test
    fun pieHitTestResolvesSectorByAngle() {
        val slices = pieChartSlices(listOf(1f, 1f, 2f), startAngle = -90f)

        assertEquals(0, pieChartIndexAt(100f, 20f, 100f, 100f, 100f, 0f, slices))
        assertEquals(1, pieChartIndexAt(180f, 100f, 100f, 100f, 100f, 0f, slices))
        assertEquals(2, pieChartIndexAt(20f, 100f, 100f, 100f, 100f, 0f, slices))
        assertNull(pieChartIndexAt(100f, 100f, 100f, 100f, 0f, 0f, slices))
        assertNull(pieChartIndexAt(205f, 100f, 100f, 100f, 100f, 0f, slices))
    }

    @Test
    fun donutHitTestRejectsHoleAndOuterRing() {
        val slices = pieChartSlices(listOf(1f, 1f))

        assertNull(pieChartIndexAt(100f, 60f, 100f, 100f, 100f, 50f, slices))
        assertNull(pieChartIndexAt(100f, 75f, 100f, 100f, 100f, 50f, slices))
        assertNotNull(pieChartIndexAt(100f, 25f, 100f, 100f, 100f, 50f, slices))
        assertNull(pieChartIndexAt(100f, -1f, 100f, 100f, 100f, 50f, slices))
    }

    @Test
    fun donutAnchorSitsBetweenInnerAndOuterRadius() {
        val slices = pieChartSlices(listOf(1f, 1f, 1f, 1f))
        val anchor = pieChartSliceAnchor(slices[0], 100f, 100f, 100f, 50f)
        val distance = kotlin.math.hypot(anchor.x - 100f, anchor.y - 100f)

        assertTrue(distance in 50f..100f)
        assertTrue(anchor.y < 100f)
    }

    @Test
    fun angleNormalizationHandlesNegatives() {
        assertEquals(270f, normalizeChartAngle(-90f), 0.0001f)
        assertEquals(0f, normalizeChartAngle(360f), 0.0001f)
        assertEquals(180f, normalizeChartAngle(540f), 0.0001f)
    }

    // ── Accesibilidad ───────────────────────────────────────────────────────

    @Test
    fun summaryFallsBackToIndicesAndTruncates() {
        val summary = chartSummary(
            chartType = "Bar chart",
            labels = emptyList(),
            values = List(10) { it.toFloat() },
            limit = 3,
        )

        assertTrue(summary.contains("#1 0"))
        assertTrue(summary.contains("#3 2"))
        assertTrue(summary.contains("and 7 more"))
    }

    @Test
    fun summaryMentionsSeriesWhenProvided() {
        val summary = chartSummary(
            chartType = "Line chart",
            labels = listOf("Q1", "Q2"),
            values = listOf(1f, 2f),
            seriesLabel = "Revenue",
        )

        assertTrue(summary.startsWith("Line chart. Revenue."))
        assertTrue(summary.contains("Q2 2"))
    }

    @Test
    fun legendItemDefaultsToThemeColorSentinel() {
        val item = ReEndChartLegendItem("SERIES A")
        assertEquals("SERIES A", item.label)
        assertEquals(androidx.compose.ui.graphics.Color.Unspecified, item.color)
        assertNull(item.value)
    }

    @Test
    fun axisDefaultsOnlyEnableYGrid() {
        val axes = ReEndChartAxes()

        assertEquals(4, axes.tickCount)
        assertTrue(axes.y.showGridLines)
        assertTrue(!axes.x.showGridLines)
        assertEquals(0.4f, axes.gridAlpha, 0.0001f)
        assertEquals("2", ReEndChartValueFormatter.Integer.format(2.7f))
    }

    @Test
    fun tooltipDataDefaults() {
        val data = ReEndChartTooltipData(label = "Q1", value = "6")
        assertNull(data.series)
        assertEquals(androidx.compose.ui.graphics.Color.Unspecified, data.color)
        val anchor = Offset(1f, 2f)
        assertEquals(1f, anchor.x, 0.0001f)
    }
}
