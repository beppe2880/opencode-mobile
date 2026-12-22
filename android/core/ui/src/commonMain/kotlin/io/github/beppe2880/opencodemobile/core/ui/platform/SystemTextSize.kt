package io.github.beppe2880.opencodemobile.core.ui.platform

import androidx.compose.runtime.Composable

/**
 * Draws [content] at the text size chosen in the system settings and follows its changes while
 * the app runs. Android already does it. On iOS Compose reads the size only when a window is
 * created: the app root needs this, and so does the content of dialogs and sheets, which are
 * windows of their own and do not inherit the density around them.
 */
@Composable
expect fun FollowSystemTextSize(content: @Composable () -> Unit)
