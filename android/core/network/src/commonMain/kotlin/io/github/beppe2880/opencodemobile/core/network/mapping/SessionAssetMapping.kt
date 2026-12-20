package io.github.beppe2880.opencodemobile.core.network.mapping

import io.github.beppe2880.opencodemobile.api.models.SessionAssetInfo
import io.github.beppe2880.opencodemobile.api.models.SessionAssetSource
import io.github.beppe2880.opencodemobile.api.models.SessionAssetType
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaItem
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaOrigin
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaRef
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaType

/** Where a path of an asset is the server's own disk, the only one the file API reads. */
private const val LOCAL_ENVIRONMENT = "local"

/**
 * One row of the server's media index. Its bytes come from its blob when it has one (the file as
 * it was shown); otherwise from its path, when that is on the server's own disk.
 */
fun SessionAssetInfo.toDomain(): SessionMediaItem {
    val localPath = path?.takeIf { environmentID == null || environmentID == LOCAL_ENVIRONMENT }
    val blob = blobID
    return SessionMediaItem(
        id = id,
        messageId = messageID,
        callId = callID,
        type = when (type) {
            SessionAssetType.IMAGE -> SessionMediaType.Image
            SessionAssetType.VIDEO -> SessionMediaType.Video
            SessionAssetType.AUDIO -> SessionMediaType.Audio
            SessionAssetType.DOCUMENT -> SessionMediaType.Document
        },
        origin = when (source) {
            SessionAssetSource.USER -> SessionMediaOrigin.Prompt
            SessionAssetSource.TOOL -> SessionMediaOrigin.Tool
            SessionAssetSource.GENERATED -> SessionMediaOrigin.Generated
            SessionAssetSource.REPLY -> SessionMediaOrigin.Reply
            SessionAssetSource.WRITTEN -> SessionMediaOrigin.Written
        },
        mime = mime,
        name = name?.takeIf { it.isNotBlank() }
            ?: path?.trimEnd('/', '\\')?.substringAfterLast('/')?.substringAfterLast('\\')?.takeIf { it.isNotBlank() }
            ?: mime,
        key = key,
        createdAt = time.created.toLong(),
        ref = when {
            blob != null -> SessionMediaRef.Blob(blob, localPath)
            localPath != null -> SessionMediaRef.ServerFile(localPath)
            else -> null
        },
        path = path,
        bytes = bytes?.toLong(),
        durationMs = durationMs?.toLong(),
        width = propertySize?.width?.toInt(),
        height = propertySize?.height?.toInt(),
    )
}
