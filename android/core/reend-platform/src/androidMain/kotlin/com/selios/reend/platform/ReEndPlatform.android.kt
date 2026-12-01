package com.selios.reend.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

private class AndroidReEndHaptics(private val view: View) : ReEndHaptics {
    override fun selection() {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    override fun confirm() {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    override fun reject() {
        view.performHapticFeedback(HapticFeedbackConstants.REJECT)
    }

    override fun longPress() {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}

@Composable
actual fun rememberReEndHaptics(): ReEndHaptics {
    val view = LocalView.current
    return remember(view) { AndroidReEndHaptics(view) }
}

private class AndroidReEndClipboard(private val context: Context) : ReEndClipboardService {
    override fun copy(label: String, text: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}

@Composable
actual fun rememberReEndClipboard(): ReEndClipboardService {
    val context = LocalContext.current
    return remember(context) { AndroidReEndClipboard(context) }
}

@Composable
actual fun ReEndBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

actual fun reEndSupportsBackdropBlur(): Boolean = Build.VERSION.SDK_INT >= 31
