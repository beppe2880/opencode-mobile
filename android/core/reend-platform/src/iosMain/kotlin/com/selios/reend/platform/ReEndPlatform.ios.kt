package com.selios.reend.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackTypeError
import platform.UIKit.UINotificationFeedbackTypeSuccess
import platform.UIKit.UINotificationFeedbackTypeWarning
import platform.UIKit.UIPasteboard
import platform.UIKit.UISelectionFeedbackGenerator

private class IosReEndHaptics : ReEndHaptics {
    override fun selection() {
        UISelectionFeedbackGenerator().selectionChanged()
    }

    override fun confirm() {
        UINotificationFeedbackGenerator().notificationOccurred(UINotificationFeedbackTypeSuccess)
    }

    override fun reject() {
        UINotificationFeedbackGenerator().notificationOccurred(UINotificationFeedbackTypeError)
    }

    override fun longPress() {
        UINotificationFeedbackGenerator().notificationOccurred(UINotificationFeedbackTypeWarning)
    }
}

@Composable
actual fun rememberReEndHaptics(): ReEndHaptics = remember { IosReEndHaptics() }

private object IosReEndClipboard : ReEndClipboardService {
    override fun copy(label: String, text: String) {
        UIPasteboard.generalPasteboard.string = text
    }
}

@Composable
actual fun rememberReEndClipboard(): ReEndClipboardService = IosReEndClipboard

@Composable
actual fun ReEndBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Navigation-level back handling is owned by the app shell on iOS.
}

actual fun reEndSupportsBackdropBlur(): Boolean = true
