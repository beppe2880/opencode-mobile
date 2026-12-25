package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.ComposerReading
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.VoiceRecordingStyle
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The message box turns into the recorder and back with its height going one way only. */
class ComposerVoiceHeightTest {
    @get:Rule val compose = createComposeRule()

    private data class Case(val reading: ComposerReading, val draft: String, val style: VoiceRecordingStyle, val writing: Boolean)

    private lateinit var motion: ComposerMotion
    private var case by mutableStateOf(Case(ComposerReading.OneLine, "", VoiceRecordingStyle.Waveform, false))
    private var state by mutableStateOf(ChatState())
    private var voice by mutableStateOf(VoiceInput(listening = false, level = 0f))

    private val cases = ComposerReading.entries.flatMap { reading ->
        listOf("", "First line\nsecond\nthird").flatMap { draft ->
            VoiceRecordingStyle.entries.flatMap { style -> listOf(false, true).map { Case(reading, draft, style, it) } }
        }
    }

    @Test
    fun cloudRecordingMovesTheHeightOneWay() {
        show()
        cases.forEach { next ->
            start(next)
            // The compact style looks the same however the recording starts.
            listOf(false, true).filter { !it || next.style == VoiceRecordingStyle.Waveform }.forEach { held ->
                val recording = CloudVoicePhase.Recording(0, held)
                change("start held=$held") { cloud(recording) }
                change("cancel") { cloud(CloudVoicePhase.Idle) }
                change("start again") { cloud(recording) }
                change("transcribe") { cloud(CloudVoicePhase.Transcribing) }
                change("fail") { cloud(CloudVoicePhase.Failed(VoiceError.Network)) }
                change("retry") { cloud(CloudVoicePhase.Transcribing) }
                change("insert") {
                    cloud(CloudVoicePhase.Idle)
                    voice = voice.copy(transcript = PendingTranscript(1, LONG_TRANSCRIPT))
                }
                compose.runOnUiThread { state = state.copy(draft = next.draft) }
                frames(SETTLED)
                change("fail to record") { cloud(CloudVoicePhase.Failed(VoiceError.Microphone)) }
                change("discard") { cloud(CloudVoicePhase.Idle) }
            }
        }
    }

    @Test
    fun aRecordingStoppedHalfwayTurnsBackOnce() {
        show()
        cases.filter { it.style == VoiceRecordingStyle.Waveform }.forEach { next ->
            start(next)
            change("start", frames = 5) { cloud(CloudVoicePhase.Recording(0)) }
            change("cancel") { cloud(CloudVoicePhase.Idle) }
        }
    }

    @Test
    fun anEmptyBoxOnOneLineKeepsItsHeight() {
        show()
        start(Case(ComposerReading.OneLine, "", VoiceRecordingStyle.Waveform, writing = false))
        val rest = compose.runOnUiThread { motion.height }
        listOf(CloudVoicePhase.Recording(0), CloudVoicePhase.Transcribing, CloudVoicePhase.Idle).forEach { phase ->
            compose.runOnUiThread { cloud(phase) }
            val heights = frames(SETTLED)
            assertTrue("$phase: $rest, $heights", heights.all { it == rest })
        }
    }

    @Test
    fun dictationMovesTheHeightOneWay() {
        show()
        cases.filter { it.style == VoiceRecordingStyle.Waveform }.forEach { next ->
            start(next)
            voice = VoiceInput(listening = false, level = 0f)
            change("listen") { voice = voice.copy(listening = true) }
            change("stop") { voice = voice.copy(listening = false) }
        }
    }

    @Test
    fun theFieldKeepsTheFocusUnderTheRecorder() {
        show()
        listOf(false, true).forEach { held ->
            start(Case(ComposerReading.OneLine, "Fix the build", VoiceRecordingStyle.Waveform, writing = true))
            compose.onNodeWithTag("chat_composer_field").performClick()
            frames(10)
            change("start") { cloud(CloudVoicePhase.Recording(0, held)) }
            compose.onNodeWithTag("chat_composer_field").assertDoesNotExist()
            change("transcribe") { cloud(CloudVoicePhase.Transcribing) }
            change("cancel") { cloud(CloudVoicePhase.Idle) }
            compose.onNodeWithTag("chat_composer_field").assertIsFocused()
        }
    }

    private fun show() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            OcTheme {
                key(case) {
                    val chat = rememberChatComposerMotion(state, voice)
                    motion = if (case.writing) remember { ComposerMotion(case.reading) } else chat
                    Box(Modifier.width(360.dp).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                        Composer(
                            state = state,
                            onEvent = { if (it is ChatEvent.DraftChanged) state = state.copy(draft = it.text) },
                            onAttachPhoto = {},
                            onAttachFile = {},
                            voice = voice,
                            onVoice = { if (it is VoiceInputEvent.TranscriptInserted) voice = voice.copy(transcript = null) },
                            motion = motion,
                        )
                    }
                }
            }
        }
    }

    private fun start(next: Case) {
        compose.runOnUiThread {
            state = ChatState(
                draft = next.draft,
                composerReading = next.reading,
                model = MODEL.ref,
                models = listOf(MODEL),
            )
            voice = VoiceInput(listening = false, level = 0f, cloud = CloudVoicePhase.Idle, style = next.style)
            case = next
        }
        frames(SETTLED)
    }

    private fun cloud(phase: CloudVoicePhase) {
        voice = voice.copy(cloud = phase, listening = phase is CloudVoicePhase.Recording)
    }

    private fun frames(count: Int): List<Int> = List(count) {
        compose.mainClock.advanceTimeByFrame()
        compose.runOnUiThread { motion.height }
    }

    private fun change(name: String, frames: Int = SETTLED, change: () -> Unit) {
        val before = compose.runOnUiThread { motion.height.also { change() } }
        val heights = listOf(before) + frames(frames)
        // One pixel is the rounding of the parts the height is the sum of.
        val grows = heights.indices.all { heights[it] >= heights.take(it + 1).max() - 1 }
        val shrinks = heights.indices.all { heights[it] <= heights.take(it + 1).min() + 1 }
        assertTrue("$case, $name: $heights", grows || shrinks)
    }

    private companion object {
        /** Its selector leaves little room beside it, as on a phone. */
        val MODEL = ModelInfo(ModelRef("haiku", "anthropic"), "Claude Haiku 5.5", "anthropic", null, 200_000, true, emptyList(), 0, true, "active")

        /** Frames after which every animation of the box has ended. */
        const val SETTLED = 40
        const val LONG_TRANSCRIPT = "Add a dark mode toggle to the settings page and remember the choice, " +
            "then check that every screen follows it and that the widget does too"
    }
}
