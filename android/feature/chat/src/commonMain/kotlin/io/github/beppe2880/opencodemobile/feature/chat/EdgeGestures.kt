package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.ui.Modifier

/**
 * Keeps the system's edge gestures (Android's back swipe) away from this element, so a drag that
 * starts on it near the screen edge reaches it. Nothing to do where the system has none.
 */
internal expect fun Modifier.keepSystemEdgeGestures(): Modifier
