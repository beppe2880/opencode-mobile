package com.selios.reend.foundation.theme

import androidx.compose.ui.text.font.FontFamily

// The iOS target keeps the platform families until the bundled ReEnd fonts are wired
// through Compose Resources. The Android app is the reference implementation.
// Saira falls back to the system sans with the requested weight; the variable `wdth`
// axis is ignored on iOS (documented limitation, see docs/reend-tactical.md).
actual val Orbitron: FontFamily = FontFamily.SansSerif

actual val JetBrainsMono: FontFamily = FontFamily.Monospace

actual val Inter: FontFamily = FontFamily.SansSerif

actual val NotoSansSC: FontFamily = FontFamily.SansSerif

actual fun saira(weight: Int, width: Float): FontFamily = FontFamily.SansSerif
