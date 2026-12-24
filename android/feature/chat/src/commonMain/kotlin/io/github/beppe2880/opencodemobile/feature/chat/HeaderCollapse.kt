package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.abs

/** Short and snappy, settling in about 200 ms with no visible bounce: the message box and the header share it. */
internal val COLLAPSE_SPRING = spring<Float>(dampingRatio = 0.9f, stiffness = 500f)

/** 0 while [collapsed] is false, 1 once true, moving with [COLLAPSE_SPRING]; instant with [reducedMotion]. */
@Composable
internal fun rememberCollapseProgress(collapsed: Boolean, reducedMotion: Boolean): State<Float> {
    val progress = remember { Animatable(if (collapsed) 1f else 0f) }
    LaunchedEffect(collapsed, reducedMotion) {
        val target = if (collapsed) 1f else 0f
        if (reducedMotion) progress.snapTo(target) else progress.animateTo(target, COLLAPSE_SPRING)
    }
    return progress.asState()
}

/**
 * Whether scrolling the transcript has hidden the chat's header (setting). Scrolls of the app itself
 * (following a streaming reply, jumps) never reach [onUserScroll]; only drags and flings of the user do.
 *
 * The header slides away while the user keeps scrolling one way, in either direction: after
 * [thresholdPx], or [hideAgainPx] once a turn brought it back. A change of direction brings it back
 * at once, like a browser's address bar.
 */
@Stable
internal class HeaderCollapse(private val thresholdPx: Float, private val hideAgainPx: Float = thresholdPx * 4) {
    var hidden by mutableStateOf(false)
        private set

    /** The direction of the last scroll (-1 or 1), 0 before the first. */
    private var direction = 0

    /** Distance scrolled in [direction] since it last changed. */
    private var travel = 0f

    /** A change of direction brought the header back: it waits longer before hiding again. */
    private var revealed = false

    /** The user moved the transcript by [deltaPx]; [allowed] is false while the header must stay (the keyboard is open, a search or a selection). */
    fun onUserScroll(deltaPx: Float, allowed: Boolean) {
        if (deltaPx == 0f) return
        if (!allowed) {
            show()
            return
        }
        val now = if (deltaPx > 0f) 1 else -1
        if (direction != 0 && now != direction) {
            if (hidden) revealed = true
            hidden = false
            travel = 0f
        }
        direction = now
        travel += abs(deltaPx)
        if (!hidden && travel >= if (revealed) hideAgainPx else thresholdPx) {
            hidden = true
            revealed = false
        }
    }

    /** The header comes back; the next scroll starts counting afresh. */
    fun show() {
        hidden = false
        travel = 0f
        direction = 0
        revealed = false
    }
}
