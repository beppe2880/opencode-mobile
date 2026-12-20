package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.Modifier

internal actual fun Modifier.keepSystemEdgeGestures(): Modifier = systemGestureExclusion()
