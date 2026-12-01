package com.selios.reend.foundation.theme

import androidx.compose.ui.text.font.FontFamily

// The iOS target keeps the platform families until the bundled ReEnd fonts are wired
// through Compose Resources. The Android app is the reference implementation.
actual val Orbitron: FontFamily = FontFamily.SansSerif

actual val JetBrainsMono: FontFamily = FontFamily.Monospace

actual val Inter: FontFamily = FontFamily.SansSerif

actual val NotoSansSC: FontFamily = FontFamily.SansSerif
