package com.selios.reend.platform

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView

/** Feedback háptico (usado por PullToRefresh, SwipeableItem, Rating…). */
class ReEndHaptics(private val view: View) {
    fun selection() = view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    fun confirm() = view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    fun reject() = view.performHapticFeedback(HapticFeedbackConstants.REJECT)
    fun longPress() = view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
}

val LocalReEndHaptics = staticCompositionLocalOf<ReEndHaptics?> { null }

@Composable
fun rememberReEndHaptics(): ReEndHaptics {
    val view = LocalView.current
    return remember { ReEndHaptics(view) }
}
