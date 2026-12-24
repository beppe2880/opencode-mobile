package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.ComposerReading
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.QueuedPrompt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ComposerMotionTest {
    private val empty = ChatState()

    @Test
    fun whileReadingTheBoxTakesOneLineUnlessTheSettingKeepsTwoRows() {
        assertEquals(ComposerReading.OneLine, AppSettings().composerReading)
        assertEquals(ComposerReading.OneLine, empty.composerReading)
        assertEquals(ComposerReading.TwoRows, empty.withSettings(AppSettings(composerReading = ComposerReading.TwoRows)).composerReading)
    }

    @Test
    fun whatTheBoxHoldsKeepsItsOwnRow() {
        assertTrue(empty.composerEmpty(voiceBusy = false))
        val holding = listOf(
            empty.copy(draft = "fix the build"),
            empty.copy(draft = " "),
            empty.copy(attachments = listOf(PromptAttachment(uri = "content://shot", name = "shot.png", mime = "image/png"))),
        )
        holding.forEach { assertFalse(it.composerEmpty(voiceBusy = false), it.toString()) }
        assertFalse(empty.composerEmpty(voiceBusy = true))
    }

    @Test
    fun theQueueStandsOverTheBoxAndDoesNotKeepItOpen() {
        assertTrue(empty.copy(queued = listOf(QueuedPrompt("q1", "next", PromptDelivery.Queue, 0L))).composerEmpty(voiceBusy = false))
    }

    @Test
    fun theBoxFollowsTheKeyboardAndIsThereALittleBeforeIt() {
        assertEquals(0f, writingFraction(ime = 0, keyboard = 1000, reduced = false))
        assertEquals(0.5f, writingFraction(ime = 400, keyboard = 1000, reduced = false), 0.001f)
        assertEquals(1f, writingFraction(ime = 800, keyboard = 1000, reduced = false), 0.001f)
        assertEquals(1f, writingFraction(ime = 1200, keyboard = 1000, reduced = false))
    }

    @Test
    fun withReducedMotionTheBoxChangesInOneStep() {
        assertEquals(0f, writingFraction(ime = 0, keyboard = 1000, reduced = true))
        assertEquals(1f, writingFraction(ime = 1, keyboard = 1000, reduced = true))
    }

    @Test
    fun voiceIsBusyWhileListeningRecordingTranscribingOrFailed() {
        assertFalse((null as VoiceInput?).busy)
        assertFalse(VoiceInput(listening = false, level = 0f).busy)
        assertFalse(VoiceInput(listening = false, level = 0f, cloud = CloudVoicePhase.Idle).busy)
        assertTrue(VoiceInput(listening = true, level = 0f).busy)
        assertTrue(VoiceInput(listening = false, level = 0f, cloud = CloudVoicePhase.Recording(1_000)).busy)
        assertTrue(VoiceInput(listening = false, level = 0f, cloud = CloudVoicePhase.Transcribing).busy)
        assertTrue(VoiceInput(listening = false, level = 0f, cloud = CloudVoicePhase.Failed(VoiceError.Network)).busy)
    }
}
