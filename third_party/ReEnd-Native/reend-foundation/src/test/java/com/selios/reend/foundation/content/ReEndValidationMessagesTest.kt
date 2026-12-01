package com.selios.reend.foundation.content

import org.junit.Assert.assertEquals
import org.junit.Test

class ReEndValidationMessagesTest {

    @Test
    fun `required interpolates the field without concatenating translations`() {
        assertEquals(
            "EMAIL is required.",
            ReEndValidationMessages.required("EMAIL"),
        )
        assertEquals(
            "EMAIL wajib diisi.",
            ReEndValidationMessages.required("EMAIL", ReEndCopy.Indonesian),
        )
    }

    @Test
    fun `canonical inline messages are resolved from the catalog`() {
        assertEquals(
            "Enter a valid email address.",
            ReEndValidationMessages.message(ReEndValidationError.InvalidEmail),
        )
        assertEquals(
            "Password must be at least 8 characters.",
            ReEndValidationMessages.passwordTooShort(),
        )
        assertEquals(
            "Connection lost. Check your network status.",
            ReEndValidationMessages.networkError(),
        )
        assertEquals(
            "System malfunction. Our team has been notified.",
            ReEndValidationMessages.serverError(),
        )
        assertEquals(
            "Access restricted. Insufficient clearance level.",
            ReEndValidationMessages.permissionDenied(),
        )
        assertEquals(
            "Target not located. Verify the ID and try again.",
            ReEndValidationMessages.notFound(),
        )
        assertEquals(
            "Confirmation does not match. Re-enter to verify.",
            ReEndValidationMessages.mismatch(),
        )
    }

    @Test
    fun `rate limit message includes the real wait time`() {
        assertEquals(
            "Too many requests. Try again in 45 seconds.",
            ReEndValidationMessages.message(ReEndValidationError.RateLimited(45)),
        )
        assertEquals(
            "Terlalu banyak permintaan. Coba lagi dalam 45 detik.",
            ReEndValidationMessages.message(
                ReEndValidationError.RateLimited(45),
                ReEndCopy.Indonesian,
            ),
        )
    }

    @Test
    fun `file size limit uses the locale decimal separator`() {
        assertEquals(
            "File exceeds the 12.4 MB limit. Compress or choose a smaller file.",
            ReEndValidationMessages.fileTooLarge(12.4),
        )
        assertEquals(
            "File melebihi batas 12,4 MB. Kompres atau pilih file lebih kecil.",
            ReEndValidationMessages.message(
                ReEndValidationError.FileTooLarge(12.4),
                ReEndCopy.Indonesian,
            ),
        )
    }

    @Test
    fun `typed errors map to the full catalog`() {
        val en = ReEndCopy.English
        assertEquals(
            en.errors.passwordTooShort,
            ReEndValidationMessages.message(ReEndValidationError.PasswordTooShort),
        )
        assertEquals(
            en.errors.mismatch,
            ReEndValidationMessages.message(ReEndValidationError.Mismatch),
        )
    }
}
