package com.selios.reend.components.core

import com.selios.reend.foundation.theme.ReEndColors
import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndAvatarTest {

    @Test
    fun `size metrics match the six variants`() {
        assertEquals(24f, reEndAvatarMetrics(ReEndAvatarSize.Xs).size.value, 0f)
        assertEquals(32f, reEndAvatarMetrics(ReEndAvatarSize.Sm).size.value, 0f)
        assertEquals(40f, reEndAvatarMetrics(ReEndAvatarSize.Md).size.value, 0f)
        assertEquals(56f, reEndAvatarMetrics(ReEndAvatarSize.Lg).size.value, 0f)
        assertEquals(80f, reEndAvatarMetrics(ReEndAvatarSize.Xl).size.value, 0f)
        assertEquals(120f, reEndAvatarMetrics(ReEndAvatarSize.Xxl).size.value, 0f)
    }

    @Test
    fun `fallback font size scales with the avatar`() {
        assertEquals(10f, reEndAvatarMetrics(ReEndAvatarSize.Xs).fontSize.value, 0f)
        assertEquals(14f, reEndAvatarMetrics(ReEndAvatarSize.Md).fontSize.value, 0f)
        assertEquals(36f, reEndAvatarMetrics(ReEndAvatarSize.Xxl).fontSize.value, 0f)
    }

    @Test
    fun `status colors map to semantic tokens`() {
        val colors = ReEndColors.Dark
        assertEquals(colors.green, reEndAvatarStatusColor(colors, ReEndAvatarStatus.Online))
        assertEquals(colors.destructive, reEndAvatarStatusColor(colors, ReEndAvatarStatus.Busy))
        assertEquals(colors.orange, reEndAvatarStatusColor(colors, ReEndAvatarStatus.Away))
        assertEquals(
            colors.mutedForeground.copy(alpha = 0.5f),
            reEndAvatarStatusColor(colors, ReEndAvatarStatus.Offline),
        )
    }

    @Test
    fun `status labels are lowercased for accessibility`() {
        assertEquals("online", ReEndAvatarStatus.Online.label)
        assertEquals("offline", ReEndAvatarStatus.Offline.label)
        assertEquals("busy", ReEndAvatarStatus.Busy.label)
        assertEquals("away", ReEndAvatarStatus.Away.label)
    }

    @Test
    fun `initials are derived from the first letters of up to two words`() {
        assertEquals("JD", reEndAvatarInitials("John Doe"))
        assertEquals("JD", reEndAvatarInitials("john doe"))
        assertEquals("A", reEndAvatarInitials("Alice"))
        assertEquals("JR", reEndAvatarInitials("John Ronald Reuel Tolkien"))
        assertEquals("JD", reEndAvatarInitials("  John   Doe  "))
    }

    @Test
    fun `initials skip punctuation and empty names`() {
        assertEquals("JD", reEndAvatarInitials("@john #doe"))
        assertEquals("", reEndAvatarInitials("   "))
        assertEquals("A", reEndAvatarInitials("--- Alice"))
    }
}
