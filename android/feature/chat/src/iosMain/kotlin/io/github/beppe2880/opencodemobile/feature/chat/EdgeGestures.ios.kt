package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.ui.Modifier

/** iOS has no system gesture on the trailing edge; the back swipe starts on the leading one. */
internal actual fun Modifier.keepSystemEdgeGestures(): Modifier = this
