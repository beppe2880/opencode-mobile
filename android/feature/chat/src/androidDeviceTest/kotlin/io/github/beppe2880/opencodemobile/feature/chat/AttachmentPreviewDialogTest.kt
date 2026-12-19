package io.github.beppe2880.opencodemobile.feature.chat

import android.view.KeyEvent
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Back while writing a caption puts the keyboard away first; only the next one discards the picked images. */
class AttachmentPreviewDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun backWhileWritingACaptionKeepsTheImages() {
        var closes = 0
        val images = listOf(RED, GREEN).mapIndexed { i, png -> PromptAttachment("data:image/png;base64,$png", "image$i.png", "image/png") }
        compose.setContent {
            OcTheme {
                AttachmentPreviewDialog(
                    images,
                    encodings = emptyMap(),
                    opened = null,
                    unsupportedModel = null,
                    onEvent = {},
                    onClose = { closes++ },
                    closeLabel = "Cancel",
                    onAdd = {},
                )
            }
        }
        val field = hasSetTextAction() and (hasTestTag("chat_attachment_caption") or hasAnyAncestor(hasTestTag("chat_attachment_caption")))
        compose.onNode(field).performClick()
        compose.onNode(field).performTextInput("The error")
        compose.onNode(field).assertIsFocused()

        pressBack()
        compose.waitForIdle()
        assertEquals(0, closes)
        compose.onNodeWithTag("chat_attachment_preview").assertExists()
        compose.onNode(field).assertIsNotFocused()

        pressBack()
        compose.waitForIdle()
        assertEquals(1, closes)
    }

    private fun pressBack() = InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)

    private companion object {
        const val RED = "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAGCAIAAABxZ0isAAAAEklEQVR4nGP4z8CAFWEXpZMEADMoL9HswQX5AAAAAElFTkSuQmCC"
        const val GREEN = "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAGCAIAAABxZ0isAAAAEElEQVR4nGNgaGDAjgZSAgAI/xgBDmQN5QAAAABJRU5ErkJggg=="
    }
}
