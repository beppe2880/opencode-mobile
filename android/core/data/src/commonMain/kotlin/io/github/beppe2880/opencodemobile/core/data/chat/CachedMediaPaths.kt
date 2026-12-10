package io.github.beppe2880.opencodemobile.core.data.chat

import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.Part

/** Names of the media cache files [this] refers to. */
internal fun Message.cachedMediaNames(): List<String> = when (this) {
    is Message.User -> images.mapNotNull { image -> image.dataUri?.takeIf(CachedMedia::isCached)?.let(CachedMedia::location) }
    is Message.Assistant -> parts.flatMap { part ->
        (part as? Part.Tool)?.files.orEmpty().filter { it.isCached }.map { CachedMedia.location(it.uri) }
    }
    else -> emptyList()
}

/**
 * Points the cached media of [this] at their files ([paths], by name). Media no longer cached
 * become what a stored message without payload holds, so they are fetched again on demand.
 */
internal fun Message.withMediaPaths(paths: Map<String, String>): Message = when (this) {
    is Message.User -> if (images.none { CachedMedia.isCached(it.dataUri) }) this else copy(
        images = images.map { image ->
            val uri = image.dataUri?.takeIf(CachedMedia::isCached) ?: return@map image
            image.copy(dataUri = paths[CachedMedia.location(uri)]?.let { CachedMedia.uri(image.mime, it) })
        },
    )
    is Message.Assistant -> if (parts.none { part -> part is Part.Tool && part.files.any { it.isCached } }) this else copy(
        parts = parts.map { part ->
            if (part !is Part.Tool || part.files.none { it.isCached }) return@map part
            part.copy(
                files = part.files.map { file ->
                    if (!file.isCached) return@map file
                    val mime = CachedMedia.mime(file.uri).ifEmpty { file.baseMime }
                    val path = paths[CachedMedia.location(file.uri)]
                    file.copy(uri = if (path != null) CachedMedia.uri(mime, path) else "data:$mime;base64,")
                },
            )
        },
    )
    else -> this
}
