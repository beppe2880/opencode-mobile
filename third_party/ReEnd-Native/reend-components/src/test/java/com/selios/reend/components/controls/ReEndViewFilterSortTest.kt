package com.selios.reend.components.controls

import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndViewFilterSortTest {

    @Test
    fun `sort direction cycles asc to desc to none`() {
        assertEquals(ReEndSortDirection.Desc, cycleSortDirection(ReEndSortDirection.Asc))
        assertEquals(ReEndSortDirection.None, cycleSortDirection(ReEndSortDirection.Desc))
        assertEquals(ReEndSortDirection.Asc, cycleSortDirection(ReEndSortDirection.None))
    }

    @Test
    fun `view modes cover grid and list like the web toggle`() {
        assertEquals(2, ReEndViewMode.entries.size)
        assertEquals(ReEndViewMode.Grid, ReEndViewMode.entries.first())
        assertEquals(ReEndViewMode.List, ReEndViewMode.entries.last())
    }

    @Test
    fun `sort actions follow the three state direction contract`() {
        assertEquals(3, ReEndSortDirection.entries.size)
    }
}
