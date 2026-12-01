package com.selios.reend.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Haptic feedback used by ReEnd gesture and selection components. */
interface ReEndHaptics {
    fun selection()
    fun confirm()
    fun reject()
    fun longPress()
}

val LocalReEndHaptics = staticCompositionLocalOf<ReEndHaptics?> { null }

@Composable
expect fun rememberReEndHaptics(): ReEndHaptics

/** Clipboard access without leaking platform types into commonMain. */
interface ReEndClipboardService {
    fun copy(label: String, text: String)
}

val LocalReEndClipboard = staticCompositionLocalOf<ReEndClipboardService?> { null }

@Composable
expect fun rememberReEndClipboard(): ReEndClipboardService

/** Back handling for ReEnd dialogs and command palettes. */
@Composable
expect fun ReEndBackHandler(enabled: Boolean, onBack: () -> Unit)

/** Whether the platform can render a real backdrop blur; callers fall back to a scrim. */
expect fun reEndSupportsBackdropBlur(): Boolean
