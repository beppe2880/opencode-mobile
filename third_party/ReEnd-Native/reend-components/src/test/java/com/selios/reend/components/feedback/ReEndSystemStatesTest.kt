package com.selios.reend.components.feedback

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.ReEndColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReEndSystemStatesTest {

    // ── ErrorState ──────────────────────────────────────────────────────────

    @Test
    fun `error presets keep the documented copy and references`() {
        val expected = mapOf(
            ReEndErrorCode.NotFound to ReEndErrorCopy(
                status = "404",
                title = "SIGNAL LOST",
                message = "Page not found.",
                reference = "EF-404-3B2C",
                primaryActionLabel = "GO HOME",
                secondaryActionLabel = "BACK",
            ),
            ReEndErrorCode.Forbidden to ReEndErrorCopy(
                status = "403",
                title = "ACCESS DENIED",
                message = "You do not have permission.",
                reference = "EF-403-3B2C",
                primaryActionLabel = "REQUEST ACCESS",
                secondaryActionLabel = "GO HOME",
            ),
            ReEndErrorCode.ServerError to ReEndErrorCopy(
                status = "500",
                title = "SYSTEM MALFUNCTION",
                message = "Server error.",
                reference = "EF-500-3B2C",
                primaryActionLabel = "RETRY",
                secondaryActionLabel = "CONTACT SUPPORT",
            ),
            ReEndErrorCode.Unavailable to ReEndErrorCopy(
                status = "503",
                title = "MAINTENANCE MODE",
                message = "System under maintenance.",
                reference = "EF-503-3B2C",
                primaryActionLabel = "RETRY",
                secondaryActionLabel = "GO HOME",
            ),
        )

        assertEquals(expected.size, ReEndErrorCode.entries.size)
        expected.forEach { (code, copy) ->
            assertEquals(copy, code.copyText())
        }
    }

    @Test
    fun `error reference is derived from the http status`() {
        assertEquals("EF-404-3B2C", reEndErrorReference("404"))
        assertEquals("EF-500-3B2C", reEndErrorReference("500"))
    }

    @Test
    fun `error accents follow the documented tone`() {
        val colors = ReEndColors.Dark
        assertEquals(colors.primary, reEndErrorAccent(colors, ReEndErrorCode.NotFound))
        assertEquals(colors.red, reEndErrorAccent(colors, ReEndErrorCode.Forbidden))
        assertEquals(colors.orange, reEndErrorAccent(colors, ReEndErrorCode.ServerError))
        assertEquals(colors.blue, reEndErrorAccent(colors, ReEndErrorCode.Unavailable))
    }

    @Test
    fun `error code scales from card to full page`() {
        assertEquals(60.sp, reEndErrorCodeFontSize(ReEndErrorStateSize.Compact))
        assertEquals(120.sp, reEndErrorCodeFontSize(ReEndErrorStateSize.FullPage))
    }

    // ── ConnectivityState ───────────────────────────────────────────────────

    @Test
    fun `connectivity presets keep the documented messages`() {
        assertEquals("LINK RESTORED", ReEndConnectivity.Online.copyText().title)
        assertEquals(
            "System link restored. All operations nominal.",
            ReEndConnectivity.Online.copyText().message,
        )
        assertNull(ReEndConnectivity.Online.copyText().retryLabel)

        assertEquals("CONNECTION LOST", ReEndConnectivity.Offline.copyText().title)
        assertEquals(
            "You are currently offline. Some features may not be available.",
            ReEndConnectivity.Offline.copyText().message,
        )
        assertEquals("RETRY", ReEndConnectivity.Offline.copyText().retryLabel)

        assertEquals("DEGRADED LINK", ReEndConnectivity.Slow.copyText().title)
        assertEquals(
            "Connection is slow. Some actions may take longer than usual.",
            ReEndConnectivity.Slow.copyText().message,
        )
        assertEquals("RETRY", ReEndConnectivity.Slow.copyText().retryLabel)
    }

    @Test
    fun `connectivity indicator labels match the legend`() {
        assertEquals("ONLINE", reEndConnectivityLabel(ReEndConnectivity.Online))
        assertEquals("OFFLINE", reEndConnectivityLabel(ReEndConnectivity.Offline))
        assertEquals("SLOW", reEndConnectivityLabel(ReEndConnectivity.Slow))
    }

    @Test
    fun `connectivity classifier separates offline slow and online`() {
        assertEquals(
            ReEndConnectivity.Offline,
            reEndConnectivityOf(isOnline = false, latencyMillis = 10L),
        )
        assertEquals(
            ReEndConnectivity.Online,
            reEndConnectivityOf(isOnline = true, latencyMillis = null),
        )
        assertEquals(
            ReEndConnectivity.Online,
            reEndConnectivityOf(isOnline = true, latencyMillis = 2_000L),
        )
        assertEquals(
            ReEndConnectivity.Slow,
            reEndConnectivityOf(isOnline = true, latencyMillis = 2_001L),
        )
    }

    @Test
    fun `connectivity classifier honours a custom slow threshold`() {
        assertEquals(
            ReEndConnectivity.Slow,
            reEndConnectivityOf(
                isOnline = true,
                latencyMillis = 800L,
                slowThresholdMillis = 500L,
            ),
        )
        assertEquals(
            ReEndConnectivity.Online,
            reEndConnectivityOf(
                isOnline = true,
                latencyMillis = 400L,
                slowThresholdMillis = 500L,
            ),
        )
    }

    @Test
    fun `connectivity banner and dot colours match the state table`() {
        val colors = ReEndColors.Dark
        assertEquals(colors.green, reEndConnectivityAccent(colors, ReEndConnectivity.Online))
        assertEquals(colors.orange, reEndConnectivityAccent(colors, ReEndConnectivity.Offline))
        assertEquals(colors.orange, reEndConnectivityAccent(colors, ReEndConnectivity.Slow))

        assertEquals(colors.green, reEndConnectivityDotColor(colors, ReEndConnectivity.Online))
        assertEquals(colors.red, reEndConnectivityDotColor(colors, ReEndConnectivity.Offline))
        assertEquals(colors.orange, reEndConnectivityDotColor(colors, ReEndConnectivity.Slow))
    }

    // ── Loading ─────────────────────────────────────────────────────────────

    @Test
    fun `loading dots scale uses the 3 4 6 dp steps`() {
        assertEquals(3.dp, reEndLoadingDotSize(ReEndLoadingDotsSize.Sm))
        assertEquals(4.dp, reEndLoadingDotSize(ReEndLoadingDotsSize.Md))
        assertEquals(6.dp, reEndLoadingDotSize(ReEndLoadingDotsSize.Lg))
    }

    @Test
    fun `loading dots stagger delays start at zero`() {
        assertEquals(listOf(0, 200, 400), reEndLoadingDotsDelays(3))
        assertEquals(listOf(0, 150, 300), reEndLoadingDotsDelays(3, stepMillis = 150))
        assertEquals(emptyList<Int>(), reEndLoadingDotsDelays(0))
    }
}
