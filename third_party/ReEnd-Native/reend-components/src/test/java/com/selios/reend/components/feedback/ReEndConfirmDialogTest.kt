package com.selios.reend.components.feedback

import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.foundation.theme.ReEndColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReEndConfirmDialogTest {

    @Test
    fun `default and warning use the primary button`() {
        assertEquals(
            ReEndButtonVariant.Primary,
            reEndConfirmButtonVariant(ReEndConfirmDialogSeverity.Default, destructive = false),
        )
        assertEquals(
            ReEndButtonVariant.Primary,
            reEndConfirmButtonVariant(ReEndConfirmDialogSeverity.Warning, destructive = false),
        )
    }

    @Test
    fun `danger and forced destructive use the danger button`() {
        assertEquals(
            ReEndButtonVariant.Danger,
            reEndConfirmButtonVariant(ReEndConfirmDialogSeverity.Danger, destructive = false),
        )
        assertEquals(
            ReEndButtonVariant.Danger,
            reEndConfirmButtonVariant(ReEndConfirmDialogSeverity.Warning, destructive = true),
        )
        assertEquals(
            ReEndButtonVariant.Danger,
            reEndConfirmButtonVariant(ReEndConfirmDialogSeverity.Default, destructive = true),
        )
    }

    @Test
    fun `severity accents use the theme tokens`() {
        val colors = ReEndColors.Dark

        assertEquals(colors.primary, reEndConfirmSeverityColor(colors, ReEndConfirmDialogSeverity.Default))
        assertEquals(colors.destructive, reEndConfirmSeverityColor(colors, ReEndConfirmDialogSeverity.Danger))
        assertEquals(colors.orange, reEndConfirmSeverityColor(colors, ReEndConfirmDialogSeverity.Warning))
    }

    @Test
    fun `destructive dialogs focus cancel by default`() {
        assertEquals(
            ReEndConfirmFocusTarget.Cancel,
            reEndConfirmFocusTarget(
                destructive = true,
                initialFocusOnCancel = null,
                hasCancel = true,
                confirmEnabled = true,
            ),
        )
    }

    @Test
    fun `non destructive dialogs focus confirm by default`() {
        assertEquals(
            ReEndConfirmFocusTarget.Confirm,
            reEndConfirmFocusTarget(
                destructive = false,
                initialFocusOnCancel = null,
                hasCancel = true,
                confirmEnabled = true,
            ),
        )
    }

    @Test
    fun `explicit initial focus wins over severity`() {
        assertEquals(
            ReEndConfirmFocusTarget.Confirm,
            reEndConfirmFocusTarget(
                destructive = true,
                initialFocusOnCancel = false,
                hasCancel = true,
                confirmEnabled = true,
            ),
        )
        assertEquals(
            ReEndConfirmFocusTarget.Cancel,
            reEndConfirmFocusTarget(
                destructive = false,
                initialFocusOnCancel = true,
                hasCancel = true,
                confirmEnabled = true,
            ),
        )
    }

    @Test
    fun `no cancel or disabled confirm falls back to a reachable target`() {
        assertEquals(
            ReEndConfirmFocusTarget.Confirm,
            reEndConfirmFocusTarget(
                destructive = true,
                initialFocusOnCancel = null,
                hasCancel = false,
                confirmEnabled = true,
            ),
        )
        assertEquals(
            ReEndConfirmFocusTarget.Cancel,
            reEndConfirmFocusTarget(
                destructive = false,
                initialFocusOnCancel = null,
                hasCancel = true,
                confirmEnabled = false,
            ),
        )
    }

    @Test
    fun `destructive state is announced and safe dialogs are not`() {
        assertEquals("Destructive action", reEndConfirmStateDescription(destructive = true))
        assertNull(reEndConfirmStateDescription(destructive = false))
    }
}
