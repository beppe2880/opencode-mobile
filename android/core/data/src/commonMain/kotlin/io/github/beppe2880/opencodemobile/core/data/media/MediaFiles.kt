package io.github.beppe2880.opencodemobile.core.data.media

import io.github.beppe2880.opencodemobile.core.data.cache.FileMediaCache
import io.github.beppe2880.opencodemobile.core.data.files.fileLocation
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.FilePreview
import io.github.beppe2880.opencodemobile.core.domain.FileProgress
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlin.io.encoding.Base64

/** Streams the file [path] of the server into this cache; its [CachedMedia] URI, null when it was evicted at once. */
internal suspend fun FileMediaCache.download(
    client: OpenCodeClient,
    directory: String,
    path: String,
    mime: String,
    maxBytes: Long,
    onProgress: (FileProgress) -> Unit = {},
): String? {
    val (location, relative) = fileLocation(directory, path)
    val (name, type) = client.downloadFile(location, relative, this, maxBytes) { received, total -> onProgress(FileProgress(received, total)) }
    return uriOf(name, mime.ifBlank { FilePreview.typeOf(path, type.orEmpty()) })
}

/** Moves the content of a base64 `data:` URI into this cache; null when it is malformed. */
internal suspend fun FileMediaCache.keep(dataUri: String): String? {
    val header = dataUri.substringBefore(',')
    if (!header.endsWith(";base64", ignoreCase = true)) return null
    val name = withContext(Dispatchers.IO) {
        val bytes = try {
            Base64.Default.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(dataUri, header.length + 1)
        } catch (_: IllegalArgumentException) {
            return@withContext null
        }
        val sink = begin()
        try {
            sink.write(bytes, 0, bytes.size)
            sink.commit()
        } catch (e: Throwable) {
            sink.discard()
            throw e
        }
    } ?: return null
    return uriOf(name, header.substringAfter(':').substringBefore(';'))
}

/** The cache file [name] as a [CachedMedia] URI with its absolute path, recorded so it is kept and evicted like the others. */
internal suspend fun FileMediaCache.uriOf(name: String, mime: String): String? {
    settle()
    val path = resolve(listOf(name))[name] ?: return null
    return CachedMedia.uri(mime, path)
}
