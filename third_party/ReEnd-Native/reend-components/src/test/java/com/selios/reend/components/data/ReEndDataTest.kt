package com.selios.reend.components.data

import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReEndDataTest {
    @Test
    fun chartPaletteHasEightDistinctColors() {
        val palette = ReEndColors.Dark.chartColors
        assertEquals(8, palette.size)
        assertEquals(8, palette.distinct().size)
    }

    @Test
    fun emptyStatePresetsResolveExpectedCopy() {
        assertEquals("NO RESULTS FOUND", ReEndEmptyStatePreset.Search.copyText().title)
        assertEquals("NO ITEMS YET", ReEndEmptyStatePreset.EmptyList.copyText().title)
        assertEquals("INBOX ZERO", ReEndEmptyStatePreset.InboxZero.copyText().title)
        assertEquals("NO CONNECTION", ReEndEmptyStatePreset.NoConnection.copyText().title)
        assertEquals("FAILED TO LOAD", ReEndEmptyStatePreset.Error.copyText().title)
        assertEquals("ACCESS RESTRICTED", ReEndEmptyStatePreset.Permission.copyText().title)
        assertEquals("", ReEndEmptyStatePreset.Default.copyText().title)
    }

    @Test
    fun statNumberFormatsLikeJavaScript() {
        assertEquals("128", formatStatNumber(128))
        assertEquals("128", formatStatNumber(128.0))
        assertEquals("128.5", formatStatNumber(128.5))
    }

    @Test
    fun trendIndicatorMatchesDirection() {
        assertEquals("\u25B2", ReEndTrend.Up.indicator)
        assertEquals("\u25BC", ReEndTrend.Down.indicator)
        assertNull(ReEndTrend.Neutral.indicator)
    }

    @Test
    fun timelineMarkerMatchesStatus() {
        assertEquals("\u25C6", ReEndTimelineStatus.Complete.marker)
        assertEquals("\u25C6", ReEndTimelineStatus.Current.marker)
        assertEquals("\u25C7", ReEndTimelineStatus.Upcoming.marker)
    }

    @Test
    fun timelineSpecWithoutHandlerIsNotClickable() {
        assertNull(ReEndTimelineItemSpec(title = "DEPLOYMENT").onClick)
    }

    @Test
    fun timelineSpecKeepsOptionalOnClick() {
        var clicks = 0
        val spec = ReEndTimelineItemSpec(
            title = "DEPLOYMENT",
            onClick = { clicks++ },
        )

        spec.onClick?.invoke()

        assertEquals(1, clicks)
        // `copy` mantiene el handler salvo que se sustituya explícitamente.
        val copied = spec.copy(title = "RECON")
        copied.onClick?.invoke()
        assertEquals(2, clicks)
        assertNull(spec.copy(onClick = null).onClick)
    }

    @Test
    fun skeletonWidthFractions() {
        assertEquals(1f, ReEndSkeletonWidth.Full.fraction, 0.0001f)
        assertEquals(0.75f, ReEndSkeletonWidth.ThreeQuarters.fraction, 0.0001f)
        assertEquals(0.5f, ReEndSkeletonWidth.Half.fraction, 0.0001f)
        assertEquals(0.25f, ReEndSkeletonWidth.Quarter.fraction, 0.0001f)
    }

    @Test
    fun sortIndicatorMatchesDirection() {
        assertEquals("\u25B2", ReEndSortDirection.Ascending.indicator)
        assertEquals("\u25BC", ReEndSortDirection.Descending.indicator)
        assertEquals("\u25B2\u25BC", ReEndSortDirection.None.indicator)
    }

    @Test
    fun tableWidthFallsBackToViewportWithoutDeclaredColumns() {
        assertEquals(320.dp, resolveReEndTableWidth(320.dp, emptyList()))
    }

    @Test
    fun tableWidthKeepsViewportWhenColumnsFit() {
        assertEquals(320.dp, resolveReEndTableWidth(320.dp, listOf(100.dp, 120.dp)))
    }

    @Test
    fun tableWidthGrowsWithDeclaredColumnsForHorizontalScroll() {
        assertEquals(600.dp, resolveReEndTableWidth(320.dp, listOf(200.dp, 200.dp, 200.dp)))
    }

    @Test
    fun tableWidthIgnoresNegativeColumnWidths() {
        assertEquals(320.dp, resolveReEndTableWidth(320.dp, listOf(-100.dp, 50.dp, 0.dp)))
    }

    @Test
    fun colSpanNormalizationNeverDropsBelowOne() {
        assertNull(normalizeReEndColSpan(null))
        assertEquals(1, normalizeReEndColSpan(0) ?: -1)
        assertEquals(1, normalizeReEndColSpan(-3) ?: -1)
        assertEquals(4, normalizeReEndColSpan(4) ?: -1)
    }

    @Test
    fun tableCellColSpanMultipliesWeightOfUniformColumns() {
        // Caso DataDisplaySection: dos celdas de 2 columnas dentro de una tabla de 4.
        assertEquals(2f, reEndTableCellSpanWeight(1f, 2), 0.0001f)
        assertEquals(6f, reEndTableCellSpanWeight(3f, 2), 0.0001f)
        assertEquals(1f, reEndTableCellSpanWeight(1f, 1), 0.0001f)
        assertEquals(1f, reEndTableCellSpanWeight(1f, 0), 0.0001f)
    }

    @Test
    fun tableCellColSpanMultipliesDeclaredWidth() {
        assertEquals(200.dp, reEndTableCellSpanWidth(100.dp, 2))
        assertEquals(100.dp, reEndTableCellSpanWidth(100.dp, 1))
        assertEquals(100.dp, reEndTableCellSpanWidth(100.dp, -2))
    }

    @Test
    fun tableCellColSpanKeepsFragmentColumnWidths() {
        // Variante documentada para columnas no uniformes: el llamador suma los
        // anchos y deja colSpan = 1.
        val first = 120.dp
        val second = 80.dp
        assertEquals(200.dp, reEndTableCellSpanWidth(first + second, 1))
    }
}
