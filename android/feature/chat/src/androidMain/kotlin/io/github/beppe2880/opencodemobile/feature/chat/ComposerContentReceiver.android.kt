package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.content.MediaType
import androidx.compose.foundation.content.consume
import androidx.compose.foundation.content.contentReceiver
import androidx.compose.foundation.content.hasMediaType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal actual fun rememberComposerContentReceiver(onRead: (AttachmentReadResult) -> Unit): Modifier {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val currentOnRead by rememberUpdatedState(onRead)
    return remember(resolver, scope) {
        Modifier.contentReceiver { content ->
            // Text and anything else keep their default handling: a text paste still lands as text.
            if (!content.hasMediaType(MediaType.Image)) return@contentReceiver content
            val received = mutableListOf<AttachmentReader.Received>()
            var failed = false
            val remaining = content.consume { item ->
                val uri = item.uri ?: return@consume false
                // The sending app decides its own type; a provider that throws loses only its item.
                val type = runCatching { resolver.getType(uri) }.getOrNull()
                if (type?.lowercase()?.startsWith("image/") != true) return@consume false
                // A pasted image is readable only while this callback runs: copy the bytes now,
                // downsample and encode after it returns. A failed read is reported, never dropped.
                val file = runCatching { AttachmentReader.snapshot(resolver, uri, type) }.getOrNull()
                if (file == null) failed = true else received += file
                true
            }
            if (received.isNotEmpty() || failed) {
                scope.launch {
                    val attachments = withContext(Dispatchers.IO) { received.map { AttachmentReader.encode(it) } }
                    currentOnRead(if (failed) (attachments + null).toReadResult() else attachments.toReadResult())
                }
            }
            remaining
        }
    }
}
