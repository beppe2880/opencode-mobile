package com.selios.reend.components.feedback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndTooltipProviderTest {

    @Test
    fun openDelay_withoutPreviousClose_usesBaseDelay() {
        assertEquals(
            700L,
            reEndTooltipOpenDelay(
                delayMillis = 700L,
                skipDelayMillis = 300L,
                lastClosedUptimeMillis = REEND_TOOLTIP_NEVER_CLOSED,
                nowUptimeMillis = 10_000L,
            ),
        )
    }

    @Test
    fun openDelay_insideSkipWindow_opensImmediately() {
        assertEquals(
            0L,
            reEndTooltipOpenDelay(
                delayMillis = 700L,
                skipDelayMillis = 300L,
                lastClosedUptimeMillis = 1_000L,
                nowUptimeMillis = 1_200L,
            ),
        )
        // Justo en el límite de la ventana también se considera skip.
        assertEquals(
            0L,
            reEndTooltipOpenDelay(700L, 300L, 1_000L, 1_300L),
        )
    }

    @Test
    fun openDelay_afterSkipWindow_restoresBaseDelay() {
        assertEquals(
            700L,
            reEndTooltipOpenDelay(700L, 300L, 1_000L, 1_301L),
        )
    }

    @Test
    fun openDelay_skipDisabled_alwaysUsesBaseDelay() {
        assertEquals(
            450L,
            reEndTooltipOpenDelay(450L, 0L, 1_000L, 1_050L),
        )
    }

    @Test
    fun openDelay_nonPositiveBase_neverWaits() {
        assertEquals(0L, reEndTooltipOpenDelay(0L, 300L, 1_000L, 1_100L))
        assertEquals(0L, reEndTooltipOpenDelay(-10L, 300L, REEND_TOOLTIP_NEVER_CLOSED, 1_100L))
    }

    @Test
    fun providerState_markClosedEnablesSkipAndExplicitDelayStillUsesIt() {
        val state = ReEndTooltipProviderState(delayMillis = 700L, skipDelayMillis = 300L)
        assertEquals(700L, state.openDelay(baseDelayMillis = 700L, nowUptimeMillis = 2_000L))

        state.markClosed(nowUptimeMillis = 2_000L)
        assertEquals(0L, state.openDelay(baseDelayMillis = 900L, nowUptimeMillis = 2_100L))
        assertEquals(900L, state.openDelay(baseDelayMillis = 900L, nowUptimeMillis = 2_500L))
    }

    @Test
    fun touchRevealIsEnabledByDefaultLongPress() {
        // Valores por defecto documentados de `ReEndTooltip`.
        assertTrue(reEndTooltipTouchEnabled(showOnLongPress = true, showOnTap = false))
    }

    @Test
    fun touchRevealCanBeTapOnlyOrDisabledEntirely() {
        assertTrue(reEndTooltipTouchEnabled(showOnLongPress = false, showOnTap = true))
        assertTrue(reEndTooltipTouchEnabled(showOnLongPress = true, showOnTap = true))
        assertFalse(reEndTooltipTouchEnabled(showOnLongPress = false, showOnTap = false))
    }

    @Test
    fun touchRevealAutoHidesAfterTwoAndAHalfSeconds() {
        assertEquals(2_500L, REEND_TOOLTIP_TOUCH_HIDE_MS)
    }
}
