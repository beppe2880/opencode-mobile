package io.github.beppe2880.opencodemobile.feature.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

internal class ChatImageFileProvider : FileProvider()

private const val IMAGE_EXPORT_CACHE = "chat-image-exports"
private const val IMAGE_EXPORT_LIFETIME_MS = 24 * 60 * 60 * 1000L

@Composable
internal actual fun rememberImageExport(): suspend (List<PreviewImage>, ImageExportMode) -> Unit {
    val context = LocalContext.current
    return remember(context) { { images, mode -> exportImages(context, images, mode) } }
}

private suspend fun exportImages(context: Context, images: List<PreviewImage>, mode: ImageExportMode) {
    require(images.isNotEmpty() && (mode != ImageExportMode.Copy || images.size == 1))
    val batch = File(File(context.cacheDir, IMAGE_EXPORT_CACHE), UUID.randomUUID().toString())
    var handedOff = false
    try {
        val files = withContext(Dispatchers.IO) {
            val cutoff = System.currentTimeMillis() - IMAGE_EXPORT_LIFETIME_MS
            batch.parentFile?.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
            check(batch.mkdirs())
            images.mapIndexed { index, image ->
                val (type, bytes) = image.originalImage()
                val file = File(batch, imageExportName(image.name, index, type)).apply { writeBytes(bytes) }
                FileProvider.getUriForFile(context, "${context.packageName}.chat-image-exports", file) to type.mime
            }
        }
        val uris = ArrayList(files.map { it.first })
        val clip = ClipData.newUri(context.contentResolver, "", uris.first()).apply {
            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
        if (mode == ImageExportMode.Copy) {
            checkNotNull(context.getSystemService(ClipboardManager::class.java)).setPrimaryClip(clip)
        } else {
            val target = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
                type = files.map { it.second }.distinct().singleOrNull() ?: "image/*"
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris.single())
                else putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
            context.startActivity(Intent.createChooser(target, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        handedOff = true
    } finally {
        // Recipients may still be reading after the sheet closes, or paste after the app exits.
        if (!handedOff) withContext(Dispatchers.IO + NonCancellable) { batch.deleteRecursively() }
    }
}
