package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler

/**
 * A long press on a link copies it. Compose gives a link a tap and nothing else: a long press
 * neither selects its text nor reaches the link. The tap still comes when the finger lifts, so
 * [watchLongPress] notes that the press was long, and the [UriHandler] of
 * [rememberLinkUriHandler] turns that tap into a copy instead of opening the link.
 */
internal class LinkLongPress {
    var held: Boolean = false
}

/** Notes in [press] a press held in place past the long-press timeout, without consuming anything. */
internal fun Modifier.watchLongPress(press: LinkLongPress): Modifier = pointerInput(press) {
    awaitEachGesture {
        // The Initial pass sees the press before the link's tap handler, which consumes it.
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        press.held = false
        val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            }
        }
        if (released != null) return@awaitEachGesture
        press.held = true
        // The link's tap comes in the Main pass of the release: forget the press after it, so a
        // link opened later without a touch (a keyboard, TalkBack) is not copied.
        do {
            val event = awaitPointerEvent(PointerEventPass.Final)
        } while (event.changes.any { it.pressed })
        press.held = false
    }
}

/** Opens links like the screen's own handler, except after a long press, which hands them to [onLongPress]. */
@Composable
internal fun rememberLinkUriHandler(press: LinkLongPress, onLongPress: (String) -> Unit): UriHandler {
    val outer = LocalUriHandler.current
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(onLongPress)
    return remember(outer, press, haptics) {
        object : UriHandler {
            override fun openUri(uri: String) {
                if (press.held) {
                    press.held = false
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    current(uri)
                } else {
                    outer.openUri(uri)
                }
            }
        }
    }
}
