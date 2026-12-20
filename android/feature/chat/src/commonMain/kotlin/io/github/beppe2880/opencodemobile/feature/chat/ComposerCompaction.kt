package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

/**
 * Whether the message box may shrink into its compact pill (setting): only while it holds nothing
 * and nothing is being picked or typed. Typed text (an edited queued prompt comes back as text),
 * attachments, `@` references, queued prompts, a recording or dictation ([voiceBusy]), an open
 * completion, `@` menu, attachment menu, image preparation or model picker, and an open keyboard
 * all keep it full.
 */
internal fun ChatState.composerMayCompact(keyboardOpen: Boolean, voiceBusy: Boolean): Boolean =
    compactComposerOnScroll &&
        !keyboardOpen &&
        !voiceBusy &&
        draft.isEmpty() &&
        attachments.isEmpty() &&
        references.isEmpty() &&
        queued.isEmpty() &&
        suggestions.isEmpty() &&
        mentionMenu == null &&
        attachMenu == null &&
        imagePrep == null &&
        imageEditor == null &&
        !modelSheetOpen

/** Dictation listens, or a cloud recording records, transcribes or shows its failure. */
internal val VoiceInput?.busy: Boolean
    get() = this != null && (listening || (cloud != null && cloud != CloudVoicePhase.Idle))

/**
 * What scrolling the transcript collapses to make room for reading. A scroll by the user of at
 * least [thresholdPx] collapses it; it stays collapsed, whatever the list does next, until
 * [expand]: a tap on the compact message box, the keyboard opening, or something going into the
 * box. Scrolls of the app itself (following a streaming reply, jumps) never reach [onUserScroll].
 *
 * One per chat screen, so other parts of the chat (the header) can follow the same state later.
 */
@Stable
internal class ScrollCollapse(private val thresholdPx: Float) {
    var collapsed by mutableStateOf(false)
        private set

    /** Distance scrolled by the user since the last expansion, in either direction. */
    private var travel = 0f

    /** The user moved the transcript by [deltaPx]; [allowed] is false while it must stay expanded. */
    fun onUserScroll(deltaPx: Float, allowed: Boolean) {
        if (!allowed) {
            expand()
            return
        }
        if (collapsed) return
        travel += abs(deltaPx)
        if (travel >= thresholdPx) collapsed = true
    }

    fun expand() {
        travel = 0f
        collapsed = false
    }
}
