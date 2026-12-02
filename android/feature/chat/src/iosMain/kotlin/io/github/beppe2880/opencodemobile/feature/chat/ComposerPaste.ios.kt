package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIPasteboard
import platform.UIKit.UIPasteboardChangedNotification
import kotlin.time.Clock

/** Pasteboard types in the order tried: the original bytes win over an opaque fallback. */
private val IMAGE_TYPES = listOf(
    "public.png" to "image/png",
    "public.jpeg" to "image/jpeg",
    "org.webmproject.webp" to "image/webp",
    "com.compuserve.gif" to "image/gif",
    "public.heic" to "image/heic",
    "public.tiff" to "image/tiff",
)

/**
 * iOS-specific paste image implementation.
 * Reads the original image bytes from the system pasteboard and hands them to
 * [AttachmentEncoder], so a pasted PNG or WebP goes through the same pass-through and
 * downscale rules as the photo and file pickers instead of being re-encoded to JPEG first.
 */
@Composable
internal actual fun rememberPasteImageAction(onRead: (AttachmentReadResult) -> Unit): (() -> Unit)? {
    val scope = rememberCoroutineScope()
    val currentOnRead by rememberUpdatedState(onRead)
    return remember(scope) { { pastePasteboardImage(scope) { currentOnRead(it) } } }
}

@Composable
internal actual fun rememberClipboardImageOffer(onRead: (AttachmentReadResult) -> Unit): ClipboardImageOffer {
    val scope = rememberCoroutineScope()
    val currentOnRead by rememberUpdatedState(onRead)
    val offer = remember(scope) { IosClipboardImageOffer(scope) { currentOnRead(it) } }
    DisposableEffect(offer) {
        val center = NSNotificationCenter.defaultCenter
        // Copies made while the app is active, and the ones found when it comes back.
        val observers = listOf(UIPasteboardChangedNotification, UIApplicationDidBecomeActiveNotification).map { name ->
            center.addObserverForName(name, null, NSOperationQueue.mainQueue) { _ -> offer.refresh() }
        }
        offer.refresh()
        onDispose { observers.forEach { center.removeObserver(it) } }
    }
    LaunchedEffect(offer, offer.expiresAt) {
        val expiresAt = offer.expiresAt ?: return@LaunchedEffect
        delay(expiresAt - now())
        offer.refresh()
    }
    return offer
}

/**
 * iOS gives no copy time: a copy counts from when the app first notices it, while active or on
 * coming back. The pasteboard found at launch is never offered, it may be days old. Checking
 * [UIPasteboard.hasImages] does not show the paste prompt; only [paste] reads the image.
 */
private class IosClipboardImageOffer(
    private val scope: CoroutineScope,
    private val onRead: (AttachmentReadResult) -> Unit,
) : ClipboardImageOffer {
    var expiresAt by mutableStateOf<Long?>(null)
        private set

    override val available: Boolean get() = expiresAt != null

    fun refresh() {
        val pasteboard = UIPasteboard.generalPasteboard
        val count = pasteboard.changeCount
        if (count != PasteboardSeen.changeCount) {
            PasteboardSeen.noticedAt = if (PasteboardSeen.changeCount == null) null else now()
            PasteboardSeen.changeCount = count
        }
        val until = PasteboardSeen.noticedAt?.plus(ClipboardImageOffer.RECENT_MS)
        expiresAt = until?.takeIf { it > now() && count != PasteboardSeen.handled && pasteboard.hasImages }
    }

    override fun dismiss() {
        PasteboardSeen.handled = UIPasteboard.generalPasteboard.changeCount
        expiresAt = null
    }

    override fun paste() {
        dismiss()
        pastePasteboardImage(scope, onRead)
    }
}

/** What the app knows about the pasteboard, kept across chats. */
private object PasteboardSeen {
    var changeCount: Long? = null
    var noticedAt: Long? = null
    var handled: Long = -1
}

private val pasting = Mutex()

private fun pastePasteboardImage(scope: CoroutineScope, onRead: (AttachmentReadResult) -> Unit) {
    scope.launch {
        if (!pasting.tryLock()) return@launch
        try {
            onRead(readPasteboardImage())
        } finally {
            pasting.unlock()
        }
    }
}

/** The pasteboard's image, or [AttachmentReadResult.NoImage] when it holds none. */
@OptIn(ExperimentalForeignApi::class)
private suspend fun readPasteboardImage(): AttachmentReadResult {
    val pasteboard = UIPasteboard.generalPasteboard
    if (!pasteboard.hasImages) return AttachmentReadResult.NoImage
    val read: List<PromptAttachment?> = withContext(Dispatchers.IO) {
        val original = originalImage(pasteboard)
        if (original != null) {
            listOf(AttachmentEncoder.encode(original.first, original.second, pastedName(original.second)))
        } else {
            pasteboard.images
                ?.map { image ->
                    val png = (image as? UIImage)?.let { UIImagePNGRepresentation(it) }
                    png?.let { AttachmentEncoder.encode(it, "image/png", "pasted_image.png") }
                }
                .orEmpty()
        }
    }
    return if (read.isEmpty()) AttachmentReadResult.NoImage else read.toReadResult()
}

private fun now(): Long = Clock.System.now().toEpochMilliseconds()

/** Name with the matching extension; [AttachmentEncoder] swaps it for `.jpg` when it downscales. */
private fun pastedName(mime: String): String = "pasted_image." + when (mime) {
    "image/png" -> "png"
    "image/jpeg" -> "jpg"
    "image/webp" -> "webp"
    "image/gif" -> "gif"
    "image/heic" -> "heic"
    "image/tiff" -> "tiff"
    else -> "img"
}

/** The original bytes and MIME of the first image type on the pasteboard, if any. */
@OptIn(ExperimentalForeignApi::class)
private fun originalImage(pasteboard: UIPasteboard): Pair<NSData, String>? {
    for ((uti, mime) in IMAGE_TYPES) {
        pasteboard.dataForPasteboardType(uti)?.let { return it to mime }
    }
    return null
}
