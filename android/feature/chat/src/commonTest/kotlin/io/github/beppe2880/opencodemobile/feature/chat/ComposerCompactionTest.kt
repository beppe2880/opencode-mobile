package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.QueuedPrompt
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ComposerCompactionTest {
    private val empty = ChatState(compactComposerOnScroll = true)

    @Test
    fun anEmptyBoxMayCompactOnlyWithTheSettingOn() {
        assertTrue(empty.composerMayCompact(keyboardOpen = false, voiceBusy = false))
        assertFalse(ChatState().composerMayCompact(keyboardOpen = false, voiceBusy = false))
    }

    @Test
    fun whatTheBoxHoldsKeepsItFull() {
        val holding = listOf(
            empty.copy(draft = "fix the build"),
            empty.copy(draft = " "),
            empty.copy(attachments = listOf(PromptAttachment(uri = "content://shot", name = "shot.png", mime = "image/png"))),
            empty.copy(queued = listOf(QueuedPrompt("q1", "next", PromptDelivery.Queue, 0L))),
        )
        holding.forEach { assertFalse(it.composerMayCompact(keyboardOpen = false, voiceBusy = false), it.toString()) }
    }

    @Test
    fun openPickersKeepItFull() {
        val picking = listOf(
            empty.copy(suggestions = listOf(Suggestion.File("src/Main.kt"))),
            empty.copy(mentionMenu = MentionMenu()),
            empty.copy(attachMenu = AttachMenu()),
            empty.copy(modelSheetOpen = true),
        )
        picking.forEach { assertFalse(it.composerMayCompact(keyboardOpen = false, voiceBusy = false), it.toString()) }
    }

    @Test
    fun theKeyboardAndARecordingKeepItFull() {
        assertFalse(empty.composerMayCompact(keyboardOpen = true, voiceBusy = false))
        assertFalse(empty.composerMayCompact(keyboardOpen = false, voiceBusy = true))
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

    @Test
    fun aScrollPastTheThresholdCollapsesInEitherDirection() {
        val up = ScrollCollapse(thresholdPx = 50f)
        up.onUserScroll(20f, allowed = true)
        assertFalse(up.collapsed)
        up.onUserScroll(30f, allowed = true)
        assertTrue(up.collapsed)

        val down = ScrollCollapse(thresholdPx = 50f)
        down.onUserScroll(-60f, allowed = true)
        assertTrue(down.collapsed)
    }

    @Test
    fun itStaysCollapsedWhateverTheScrollDoesUntilExpanded() {
        val collapse = ScrollCollapse(thresholdPx = 10f)
        collapse.onUserScroll(20f, allowed = true)
        // Back towards the latest content, and more: still compact.
        collapse.onUserScroll(-500f, allowed = true)
        collapse.onUserScroll(300f, allowed = true)
        assertTrue(collapse.collapsed)

        collapse.expand()
        assertFalse(collapse.collapsed)
        // The distance starts over after a tap.
        collapse.onUserScroll(5f, allowed = true)
        assertFalse(collapse.collapsed)
        collapse.onUserScroll(5f, allowed = true)
        assertTrue(collapse.collapsed)
    }

    @Test
    fun aScrollWhileTheBoxMustStayFullExpandsAndForgetsTheDistance() {
        val collapse = ScrollCollapse(thresholdPx = 10f)
        collapse.onUserScroll(20f, allowed = true)
        collapse.onUserScroll(20f, allowed = false)
        assertFalse(collapse.collapsed)
        collapse.onUserScroll(8f, allowed = true)
        assertFalse(collapse.collapsed)
    }
}
