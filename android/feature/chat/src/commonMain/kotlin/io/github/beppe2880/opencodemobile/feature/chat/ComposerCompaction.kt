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
 * What scrolling the transcript collapses to make room for reading (setting): the message box and
 * the chat's header. Scrolls of the app itself (following a streaming reply, jumps) never reach
 * [onUserScroll]; only drags and flings of the user do.
 *
 * - The message box shrinks after the user scrolls [thresholdPx] in either direction and stays
 *   compact, whatever the list does next, until [expand]: a tap on it, the keyboard opening, or
 *   something going into the box.
 * - The header slides away while the user keeps scrolling one way, in either direction: after
 *   [thresholdPx], or [hideAgainPx] once a turn brought it back. A change of direction brings it
 *   back at once, like a browser's address bar.
 */
@Stable
internal class ScrollCollapse(private val thresholdPx: Float, private val hideAgainPx: Float = thresholdPx * 4) {
    var collapsed by mutableStateOf(false)
        private set

    var headerHidden by mutableStateOf(false)
        private set

    /** Distance scrolled by the user since the last expansion, in either direction. */
    private var travel = 0f

    /** The direction of the last scroll (-1 or 1), 0 before the first. */
    private var direction = 0

    /** Distance scrolled in [direction] since it last changed. */
    private var headerTravel = 0f

    /** A change of direction brought the header back: it waits longer before hiding again. */
    private var revealed = false

    /**
     * The user moved the transcript by [deltaPx]; [allowed] is false while the box must stay full,
     * [headerAllowed] while the header must stay (the keyboard is open, a search or a selection).
     */
    fun onUserScroll(deltaPx: Float, allowed: Boolean, headerAllowed: Boolean = false) {
        if (deltaPx == 0f) return
        scrollHeader(deltaPx, headerAllowed)
        if (!allowed) {
            expand()
            return
        }
        if (collapsed) return
        travel += abs(deltaPx)
        if (travel >= thresholdPx) collapsed = true
    }

    private fun scrollHeader(deltaPx: Float, allowed: Boolean) {
        if (!allowed) {
            showHeader()
            return
        }
        val now = if (deltaPx > 0f) 1 else -1
        if (direction != 0 && now != direction) {
            if (headerHidden) revealed = true
            headerHidden = false
            headerTravel = 0f
        }
        direction = now
        headerTravel += abs(deltaPx)
        if (!headerHidden && headerTravel >= if (revealed) hideAgainPx else thresholdPx) {
            headerHidden = true
            revealed = false
        }
    }

    /** The full message box comes back; the header keeps doing what the scroll says. */
    fun expand() {
        travel = 0f
        collapsed = false
    }

    /** The header comes back; the next scroll starts counting afresh. */
    fun showHeader() {
        headerHidden = false
        headerTravel = 0f
        direction = 0
        revealed = false
    }
}
