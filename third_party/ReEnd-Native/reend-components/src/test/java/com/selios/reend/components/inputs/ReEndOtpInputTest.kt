package com.selios.reend.components.inputs

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndEasing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndOtpInputTest {

    private val colors = ReEndColors.Dark

    // ── Valor posicional ──────────────────────────────────────────────────────

    @Test
    fun cellsKeepPositionsAndTreatSpacesAsEmpty() {
        assertEquals(
            listOf("0", "4", "", "2", "", ""),
            OtpCode.cells("04 2", length = 6),
        )
        assertEquals(
            listOf("", "", "", "", "", ""),
            OtpCode.cells("", length = 6),
        )
    }

    @Test
    fun withDigitPadsAndOverwritesOnlyTheTargetCell() {
        assertEquals("123   ", OtpCode.withDigit("12", length = 6, index = 2, digit = "3"))
        assertEquals(" 2    ", OtpCode.withDigit("12", length = 6, index = 0, digit = ""))
        assertEquals("     3", OtpCode.withDigit("", length = 6, index = 5, digit = "3"))
        assertEquals("  7   ", OtpCode.withDigit("", length = 6, index = 2, digit = "7"))
    }

    @Test
    fun fromPasteFiltersTruncatesAndPads() {
        assertEquals("123456", OtpCode.fromPaste("1a2 3-45678", length = 6))
        assertEquals("12    ", OtpCode.fromPaste("12", length = 6))
        assertEquals("      ", OtpCode.fromPaste("abc", length = 6))
    }

    @Test
    fun isCompleteRequiresADigitInEveryCell() {
        assertTrue(OtpCode.isComplete("042026", length = 6))
        assertFalse(OtpCode.isComplete("04202", length = 6))
        assertFalse(OtpCode.isComplete("04202a", length = 6))
        assertFalse(OtpCode.isComplete("042 26", length = 6))
        assertFalse(OtpCode.isComplete("042026", length = 0))
    }

    // ── Interpretación de ediciones ───────────────────────────────────────────

    @Test
    fun insertedDigitsUnderstandsAppendInsertAndPaste() {
        assertEquals("5", otpInsertedDigits(rawText = "05", currentDigit = "0"))
        assertEquals("1", otpInsertedDigits(rawText = "10", currentDigit = "0"))
        assertEquals("123", otpInsertedDigits(rawText = "0123", currentDigit = "0"))
        assertEquals("123", otpInsertedDigits(rawText = "1230", currentDigit = "0"))
        assertEquals("", otpInsertedDigits(rawText = "0a", currentDigit = "0"))
    }

    @Test
    fun secondTypedDigitIsRejectedButMultiDigitPasteIsAccepted() {
        assertEquals(
            OtpEdit.Reject,
            resolveOtpEdit(rawText = "07", currentDigit = "0", selectionCoversAll = false),
        )
        assertEquals(
            OtpEdit.Reject,
            resolveOtpEdit(rawText = "56", currentDigit = "5", selectionCoversAll = false),
        )
        assertEquals(
            OtpEdit.Paste("123"),
            resolveOtpEdit(rawText = "123", currentDigit = "", selectionCoversAll = false),
        )
        assertEquals(
            OtpEdit.Paste("123"),
            resolveOtpEdit(rawText = "0123", currentDigit = "0", selectionCoversAll = false),
        )
        assertEquals(
            OtpEdit.Paste("123"),
            resolveOtpEdit(rawText = "123", currentDigit = "0", selectionCoversAll = true),
        )
    }

    @Test
    fun typingReplacesTheDigitWhenEverythingIsSelected() {
        assertEquals(
            OtpEdit.Type("7"),
            resolveOtpEdit(rawText = "7", currentDigit = "0", selectionCoversAll = true),
        )
        assertEquals(
            OtpEdit.Type(""),
            resolveOtpEdit(rawText = "", currentDigit = "0", selectionCoversAll = true),
        )
    }

    @Test
    fun lettersDoNotClearAFilledCell() {
        assertEquals(
            OtpEdit.Reject,
            resolveOtpEdit(rawText = "0a", currentDigit = "0", selectionCoversAll = false),
        )
        assertEquals(
            OtpEdit.Type(""),
            resolveOtpEdit(rawText = "a", currentDigit = "0", selectionCoversAll = true),
        )
    }

    // ── Estilos derivados del className ───────────────────────────────────────

    @Test
    fun focusWinsBorderRingAndBackground() {
        val style = otpCellStyle(
            colors = colors,
            focused = true,
            filled = true,
            success = true,
            error = true,
            enabled = true,
        )
        assertEquals(colors.primary, style.border)
        assertEquals(colors.primary.copy(alpha = 0.1f), style.ring)
        assertEquals(colors.surfaceHover, style.background)
        assertEquals(colors.textSuccess, style.text)
    }

    @Test
    fun successWinsTheBorderOverErrorButErrorKeepsTheRing() {
        val style = otpCellStyle(
            colors = colors,
            focused = false,
            filled = true,
            success = true,
            error = true,
            enabled = true,
        )
        assertEquals(colors.green, style.border)
        assertEquals(colors.destructive.copy(alpha = 0.1f), style.ring)
        assertEquals(colors.textSuccess, style.text)
    }

    @Test
    fun filledUsesTheWhiteBorderAndPrimaryText() {
        val style = otpCellStyle(
            colors = colors,
            focused = false,
            filled = true,
            success = false,
            error = false,
            enabled = true,
        )
        assertEquals(colors.white.copy(alpha = 0.2f), style.border)
        assertEquals(colors.primary, style.text)
        assertEquals(Color.Transparent, style.ring)
        assertEquals(colors.surface1, style.background)
    }

    @Test
    fun errorUsesDestructiveBorderAndRing() {
        val style = otpCellStyle(
            colors = colors,
            focused = false,
            filled = true,
            success = false,
            error = true,
            enabled = true,
        )
        assertEquals(colors.destructive, style.border)
        assertEquals(colors.destructive.copy(alpha = 0.1f), style.ring)
        assertEquals(colors.foreground, style.text)
    }

    @Test
    fun disabledWinsBackgroundAndTextButNotTheBorder() {
        val style = otpCellStyle(
            colors = colors,
            focused = false,
            filled = true,
            success = true,
            error = false,
            enabled = false,
        )
        assertEquals(colors.surfaceCanvas, style.background)
        assertEquals(colors.textDisabled, style.text)
        assertEquals(colors.green, style.border)
    }

    @Test
    fun defaultStyleMatchesTheBaseClasses() {
        val style = otpCellStyle(
            colors = colors,
            focused = false,
            filled = false,
            success = false,
            error = false,
            enabled = true,
        )
        assertEquals(colors.border, style.border)
        assertEquals(Color.Transparent, style.ring)
        assertEquals(colors.surface1, style.background)
        assertEquals(colors.foreground, style.text)
    }

    // ── Animación ─────────────────────────────────────────────────────────────

    @Test
    fun cellTransitionMatchesWebTransitionAll() {
        val spec = otpCellTransitionSpec()
        assertEquals(200, spec.durationMillis)
        assertEquals(ReEndEasing.sharp, spec.easing)
    }

    @Test
    fun ringsKeepTheirSemanticColors() {
        val focused = otpCellStyle(
            colors = colors,
            focused = true,
            filled = false,
            success = false,
            error = false,
            enabled = true,
        )
        val error = otpCellStyle(
            colors = colors,
            focused = false,
            filled = true,
            success = false,
            error = true,
            enabled = true,
        )
        assertEquals(colors.primary.copy(alpha = 0.1f), focused.ring)
        assertEquals(colors.destructive.copy(alpha = 0.1f), error.ring)
        assertEquals(
            Color.Transparent,
            otpCellStyle(
                colors = colors,
                focused = false,
                filled = true,
                success = true,
                error = false,
                enabled = true,
            ).ring,
        )
        assertEquals(Color.Transparent, otpCellStyle(
            colors = colors,
            focused = false,
            filled = false,
            success = false,
            error = false,
            enabled = true,
        ).ring)
    }

    @Test
    fun shakeAmplitudeIsConvertedFromDpToPixels() {
        assertEquals(4f, otpShakePixels(Density(density = 1f)), 0.001f)
        assertEquals(8f, otpShakePixels(Density(density = 2f)), 0.001f)
        assertEquals(12f, otpShakePixels(Density(density = 3f)), 0.001f)
    }
}
