package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable

/**
 * Platform-specific paste action for images.
 * On Android, this is a no-op (contentReceiver handles paste automatically).
 * On iOS, this reads from the system pasteboard when the user taps Paste.
 * Returns null on Android, the paste action lambda on iOS.
 */
@Composable
internal expect fun rememberPasteImageAction(onRead: (AttachmentReadResult) -> Unit): (() -> Unit)?
