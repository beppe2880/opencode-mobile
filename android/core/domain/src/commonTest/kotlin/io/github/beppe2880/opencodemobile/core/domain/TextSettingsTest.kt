package io.github.beppe2880.opencodemobile.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TextSettingsTest {

    @Test
    fun eachRoleChangesAlone() {
        TextRole.entries.forEach { role ->
            val changed = AppSettings().withTextScale(role, 1.2f)
            assertEquals(1.2f, changed.textScale(role))
            (TextRole.entries - role).forEach { assertEquals(1f, changed.textScale(it), "$role changed $it") }
            assertNull(changed.commonTextScale)
            assertTrue(changed.textCustomized)
        }
    }

    @Test
    fun theQuickSizeSetsEveryRole() {
        TEXT_SCALE_CHOICES.forEach { size ->
            assertEquals(size, AppSettings().withTextScale(TextRole.Code, 0.7f).withTextScale(size).commonTextScale)
        }
    }

    @Test
    fun sizesStayOnTheStepsOfTheirRange() {
        assertEquals(1.15f, TextRole.Chat.scale(1.1612f))
        assertEquals(1.5f, TextRole.Terminal.scale(9f))
        assertEquals(0.7f, TextRole.Code.scale(0f))
        assertEquals(1.3f, TextRole.Interface.scale(1.5f))
        assertEquals(1f, TextRole.Chat.scale(Float.NaN))
        assertEquals(17, TextRole.Chat.choices)
        assertEquals(10, TextRole.Interface.choices)
    }

    @Test
    fun resetRestoresTextAndNothingElse() {
        val settings = AppSettings(theme = ThemeMode.Dark, codeFont = MonoFont.System, terminalFont = MonoFont.JetBrainsMono).withTextScale(1.3f)
        assertEquals(AppSettings(theme = ThemeMode.Dark), settings.resetText())
        assertFalse(settings.resetText().textCustomized)
    }
}
