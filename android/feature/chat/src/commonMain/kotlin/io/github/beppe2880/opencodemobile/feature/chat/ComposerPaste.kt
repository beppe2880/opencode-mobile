package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

/**
 * Platform-specific paste action for images.
 * On Android, this is a no-op (contentReceiver handles paste automatically).
 * On iOS, this reads from the system pasteboard when the user taps Paste.
 * Returns null on Android, the paste action lambda on iOS.
 */
@Composable
internal expect fun rememberPasteImageAction(onRead: (AttachmentReadResult) -> Unit): (() -> Unit)?

/**
 * An image copied a short while ago, offered above the message box until it is pasted,
 * dismissed or older than [RECENT_MS]. Noticing it only looks at the clipboard's type, so the
 * system shows no paste notice: only [paste] reads the image.
 */
@Stable
internal interface ClipboardImageOffer {
    val available: Boolean

    fun paste()

    /** Hides the offer for this copy; a new copy is offered again. */
    fun dismiss()

    companion object {
        const val RECENT_MS = 5 * 60 * 1000L
    }
}

@Composable
internal expect fun rememberClipboardImageOffer(onRead: (AttachmentReadResult) -> Unit): ClipboardImageOffer
