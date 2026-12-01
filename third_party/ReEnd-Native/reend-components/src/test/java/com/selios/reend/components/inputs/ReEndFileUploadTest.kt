package com.selios.reend.components.inputs

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndFileUploadTest {

    @Test
    fun activationKeys_coverEnterSpaceAndDpadCenter() {
        assertTrue(isReEndFileUploadActivationKey(Key.Enter))
        assertTrue(isReEndFileUploadActivationKey(Key.NumPadEnter))
        assertTrue(isReEndFileUploadActivationKey(Key.Spacebar))
        assertTrue(isReEndFileUploadActivationKey(Key.DirectionCenter))
    }

    @Test
    fun activationKeys_ignoreNavigationAndLetters() {
        assertFalse(isReEndFileUploadActivationKey(Key.DirectionLeft))
        assertFalse(isReEndFileUploadActivationKey(Key.Tab))
        assertFalse(isReEndFileUploadActivationKey(Key.A))
    }

    @Test
    fun uploadFile_optionalUriKeepsOldConstructorShape() {
        // El nuevo parámetro tiene valor por defecto: la API existente sigue compilando.
        val file = ReEndUploadFile(name = "report.pdf", sizeBytes = 1024L)
        assertTrue(file.uri == null)
    }
}
