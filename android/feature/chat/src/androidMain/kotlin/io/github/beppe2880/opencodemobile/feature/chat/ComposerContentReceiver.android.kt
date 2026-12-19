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
                val file = AttachmentReader.snapshot(resolver, uri, type)
                if (file == null) failed = true else received += file
                true
            }
            if (received.isNotEmpty() || failed) {
                scope.launch {
                    // Each copy is let go once prepared, so a batch never holds every file twice.
                    val picked = withContext(Dispatchers.IO) { buildList { while (received.isNotEmpty()) add(AttachmentReader.pick(received.removeAt(0))) } }
                    currentOnRead(if (failed) (picked + null).toPickResult() else picked.toPickResult())
                }
            }
            remaining
        }
    }
}
