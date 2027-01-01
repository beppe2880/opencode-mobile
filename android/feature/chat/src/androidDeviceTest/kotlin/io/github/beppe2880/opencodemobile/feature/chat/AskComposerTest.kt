package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import io.github.beppe2880.opencodemobile.core.domain.ComposerReading
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AskComposerTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun draftSupportsAttachmentsVoiceAndStop() {
        var draft by mutableStateOf("")
        var busy by mutableStateOf(false)
        var attached = false
        var dictated = false
        val picker = object : AttachmentPicker {
            override fun pickPhotos() = Unit
            override fun pickFiles() = Unit
            override val canTakePhoto = false
            override fun takePhoto() = Unit
        }
        compose.setContent {
            OcTheme {
                DraftArea(
                    state = ChatState(draft = draft, running = busy, sending = busy, composerReading = ComposerReading.TwoRows),
                    label = "Request",
                    placeholders = listOf("First", "Second"),
                    onEvent = {
                        when (it) {
                            is ChatEvent.DraftChanged -> draft = it.text
                            is ChatEvent.AttachMenuOpen -> attached = it.open
                            ChatEvent.Send -> {
                                busy = true
                                draft = ""
                            }
                            ChatEvent.Stop -> busy = false
                            else -> Unit
                        }
                    },
                    inputs = ComposerInputs(picker, {}, null, VoiceInput(false, 0f), { dictated = true }, {}, {}),
                )
            }
        }
        val field = compose.onNodeWithTag("assistant_field")
        val send = compose.onNodeWithTag("assistant_send_button")
        compose.onNodeWithTag("chat_agent_selector").assertDoesNotExist()
        compose.onNodeWithTag("chat_attach_button").performClick()
        compose.onNodeWithTag("chat_mic_button").performClick()
        compose.runOnIdle {
            assertEquals(true, attached)
            assertEquals(true, dictated)
        }
        send.assertIsNotEnabled()
        field.performTextInput("Change theme")
        send.assertIsEnabled().performClick()
        field.performTextInput("Next")
        send.assertIsNotEnabled()
        // Nothing runs yet that a second message could steer.
        compose.onNodeWithTag("chat_delivery_steer").assertDoesNotExist()
        compose.onNodeWithTag("assistant_stop_button").performClick()
        send.assertIsEnabled()
        compose.runOnIdle { assertEquals("Next", draft) }
    }

    @Test
    fun examplesRotateOnlyWhileEmptyAndMotionIsAllowed() {
        var empty by mutableStateOf(true)
        var still by mutableStateOf(false)
        var example: String? = null
        compose.mainClock.autoAdvance = false
        compose.setContent { example = rotatingExample(listOf("First", "Second"), still, empty) }
        compose.mainClock.advanceTimeBy(3500)
        assertEquals("Second", example)
        empty = false
        compose.mainClock.advanceTimeBy(3500)
        assertEquals("First", example)
        empty = true
        still = true
        compose.mainClock.advanceTimeBy(3500)
        assertEquals("First", example)
    }
}
