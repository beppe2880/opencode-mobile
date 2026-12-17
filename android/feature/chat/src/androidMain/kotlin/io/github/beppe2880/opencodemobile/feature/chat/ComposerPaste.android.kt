package io.github.beppe2880.opencodemobile.feature.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentResolver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Pastes the clipboard's images: the attachment menu reads the clipboard only when asked to. */
@Composable
internal actual fun rememberPasteImageAction(onRead: (AttachmentReadResult) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnRead by rememberUpdatedState(onRead)
    return remember(context, scope) {
        {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            val clip = runCatching { clipboard?.primaryClip }.getOrNull()
            scope.launch { currentOnRead(withContext(Dispatchers.IO) { readClipImages(context.contentResolver, clip) }) }
        }
    }
}

@Composable
internal actual fun rememberClipboardImageOffer(onRead: (AttachmentReadResult) -> Unit): ClipboardImageOffer {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnRead by rememberUpdatedState(onRead)
    val offer = remember(context, scope) {
        AndroidClipboardImageOffer(
            clipboard = context.getSystemService(ClipboardManager::class.java),
            resolver = context.contentResolver,
            scope = scope,
            onRead = { currentOnRead(it) },
        )
    }
    DisposableEffect(offer) {
        val listener = ClipboardManager.OnPrimaryClipChangedListener { offer.refresh() }
        offer.clipboard.addPrimaryClipChangedListener(listener)
        onDispose { offer.clipboard.removePrimaryClipChangedListener(listener) }
    }
    // Android shows the clipboard to an app only while its window has focus.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(offer, focused) { if (focused) offer.refresh() }
    LaunchedEffect(offer, offer.copiedAt) {
        val copiedAt = offer.copiedAt ?: return@LaunchedEffect
        delay(copiedAt + ClipboardImageOffer.RECENT_MS - System.currentTimeMillis())
        offer.refresh()
    }
    return offer
}

private class AndroidClipboardImageOffer(
    val clipboard: ClipboardManager,
    private val resolver: ContentResolver,
    private val scope: CoroutineScope,
    private val onRead: (AttachmentReadResult) -> Unit,
) : ClipboardImageOffer {
    /** When the offered image was copied, in [System.currentTimeMillis] time. */
    var copiedAt by mutableStateOf<Long?>(null)
        private set

    override val available: Boolean get() = copiedAt != null

    /** Reads only the clip's description: unlike its content, that shows no "pasted" notice. */
    fun refresh() {
        val description = runCatching { clipboard.primaryClipDescription }.getOrNull()
        val stamp = description?.timestamp ?: 0L
        val age = System.currentTimeMillis() - stamp
        val image = description?.hasMimeType("image/*") == true
        copiedAt = stamp.takeIf { image && age in 0..ClipboardImageOffer.RECENT_MS && it != handledStamp }
    }

    override fun dismiss() {
        val stamp = copiedAt ?: runCatching { clipboard.primaryClipDescription?.timestamp }.getOrNull() ?: return
        handledStamp = stamp
        copiedAt = null
    }

    override fun paste() {
        val clip = runCatching { clipboard.primaryClip }.getOrNull()
        dismiss()
        scope.launch { onRead(withContext(Dispatchers.IO) { readClipImages(resolver, clip) }) }
    }

    private companion object {
        /** The copy last pasted or dismissed: it stays hidden in every chat. */
        var handledStamp = 0L
    }
}

/** The images of [clip], each prepared in every quality. Blocking. */
private fun readClipImages(resolver: ContentResolver, clip: ClipData?): AttachmentReadResult {
    val uris = clip?.let { (0 until it.itemCount).mapNotNull { index -> it.getItemAt(index).uri } }.orEmpty()
    val images = uris.mapNotNull { uri ->
        val type = runCatching { resolver.getType(uri) }.getOrNull()
        if (type?.lowercase()?.startsWith("image/") == true) uri to type else null
    }
    if (images.isEmpty()) return AttachmentReadResult.NoImage
    return images.map { (uri, type) -> AttachmentReader.pick(resolver, uri, type) }.toPickResult()
}
