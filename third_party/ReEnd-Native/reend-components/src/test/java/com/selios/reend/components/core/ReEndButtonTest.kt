package com.selios.reend.components.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndButtonTest {

    @Test
    fun `button variants mirror the React cva variants`() {
        assertEquals(6, ReEndButtonVariant.entries.size)
        assertEquals(ReEndButtonVariant.Primary, ReEndButtonVariant.entries.first())
        assertEquals(ReEndButtonVariant.Icon, ReEndButtonVariant.entries.last())
    }

    @Test
    fun `button sizes mirror the React size scale`() {
        assertEquals(6, ReEndButtonSize.entries.size)
        assertEquals(
            listOf(
                ReEndButtonSize.Xs,
                ReEndButtonSize.Sm,
                ReEndButtonSize.Md,
                ReEndButtonSize.Lg,
                ReEndButtonSize.Xl,
                ReEndButtonSize.Icon,
            ),
            ReEndButtonSize.entries,
        )
    }
}
