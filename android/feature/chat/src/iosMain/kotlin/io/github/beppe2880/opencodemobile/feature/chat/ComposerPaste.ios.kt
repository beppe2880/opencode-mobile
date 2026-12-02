package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIPasteboard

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
 * A missing, unsupported or unreadable image becomes a null entry, so the composer reports it.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun rememberPasteImageAction(onRead: (AttachmentReadResult) -> Unit): (() -> Unit)? {
    val scope = rememberCoroutineScope()
    val currentOnRead by rememberUpdatedState(onRead)
    val mutex = remember { Mutex() }

    return remember(scope, mutex) {
        {
            scope.launch {
                if (!mutex.tryLock()) return@launch
                try {
                    val pasteboard = UIPasteboard.generalPasteboard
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
                    // Nothing to paste: report it instead of leaving the tap without an answer.
                    currentOnRead(read.toReadResult())
                } finally {
                    mutex.unlock()
                }
            }
        }
    }
}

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
