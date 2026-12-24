package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.FilePreview
import io.github.beppe2880.opencodemobile.core.domain.MediaFilter
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaItem
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaType
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFile
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFileAction
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

/** What can be done with one item; each is offered only where it applies ([availableActions]). */
enum class MediaAction { View, Open, Share, Save, Copy, CopyLink, ShowInChat }

@Immutable
data class SessionMediaState(
    /** Each file and link once, newest first. */
    val items: List<SessionMediaItem> = emptyList(),
    val filter: MediaFilter = MediaFilter.All,
    /** Nothing is shown yet. */
    val loading: Boolean = true,
    /** Older history is still being read for links (and, without the server's index, for media). */
    val scanning: Boolean = false,
    /** Nothing could be read; null otherwise, also when only part of the history could be. */
    val error: UiText? = null,
    /** The server indexed the media; otherwise they come from the transcript. */
    val fromServer: Boolean = false,
    /** Content read from the server on demand, by item id. */
    val content: Map<String, String> = emptyMap(),
    /** Items whose content could not be read. */
    val failed: Set<String> = emptySet(),
    /** Items whose content is being read for a thumbnail or an action. */
    val reading: Set<String> = emptySet(),
    /** The images open full screen, by item id, and the one on screen. */
    val viewer: MediaViewer? = null,
    /** The item whose actions are open; null when none. */
    val actions: String? = null,
) {
    val shown: List<SessionMediaItem>
        get() = filter.type?.let { type -> items.filter { it.type == type } } ?: items

    fun count(filter: MediaFilter): Int = filter.type?.let { type -> items.count { it.type == type } } ?: items.size

    fun item(id: String): SessionMediaItem? = items.firstOrNull { it.id == id }

    /** The content of [item] on the device, when it is there. */
    fun contentOf(item: SessionMediaItem): String? = content[item.id] ?: item.uri.takeIf { item.isLocal }
}

/** Images of the gallery full screen: [ids] in gallery order, opened at [index]. */
data class MediaViewer(val ids: List<String>, val index: Int)

sealed interface SessionMediaEvent {
    /** The gallery is on screen for a session in [directory]: reads the media, again when shown again. */
    data class Open(val directory: String) : SessionMediaEvent
    data object Retry : SessionMediaEvent
    data class Filter(val filter: MediaFilter) : SessionMediaEvent

    /** A tile needs the content of [id] for its thumbnail. */
    data class Load(val id: String) : SessionMediaEvent
    data class Tap(val id: String) : SessionMediaEvent
    data class ShowActions(val id: String) : SessionMediaEvent
    data object DismissActions : SessionMediaEvent
    data class Act(val id: String, val action: MediaAction) : SessionMediaEvent
    data class ViewerPage(val index: Int) : SessionMediaEvent
    data object CloseViewer : SessionMediaEvent

    /** The system took (or could not take) what an effect handed over. */
    data class Handed(val ok: Boolean) : SessionMediaEvent
}

sealed interface SessionMediaEffect {
    /** Close the gallery and show the message the item came from. */
    data class ShowInChat(val messageId: String, val callId: String?) : SessionMediaEffect
    data class OpenUrl(val url: String) : SessionMediaEffect
    data class CopyText(val text: String) : SessionMediaEffect
    data class ShareText(val text: String) : SessionMediaEffect
    data class ExportImage(val image: PreviewImage, val mode: ImageExportMode) : SessionMediaEffect
    data class OpenFile(val file: ViewedFile) : SessionMediaEffect
    data class HandFile(val file: MediaFile, val action: MediaFileAction) : SessionMediaEffect
    data class ShowMessage(val message: UiText) : SessionMediaEffect
}

/** Shown by the file viewer: its type has a preview of the whole file. */
internal fun hasFilePreview(item: SessionMediaItem): Boolean =
    item.type != SessionMediaType.Link && FilePreview.of(item.name, item.mime.ifBlank { item.uri?.let(::uriMime).orEmpty() }) != FilePreview.Content

/** The actions [item] offers, in the order the sheet lists them. */
internal fun availableActions(item: SessionMediaItem, canCopyImage: Boolean): List<MediaAction> = when (item.type) {
    SessionMediaType.Link -> listOf(MediaAction.Open, MediaAction.CopyLink, MediaAction.Share, MediaAction.ShowInChat)
    SessionMediaType.Image -> buildList {
        if (isViewableImage(item)) add(MediaAction.View) else add(MediaAction.Open)
        add(MediaAction.Share)
        add(MediaAction.Save)
        if (canCopyImage && isViewableImage(item)) add(MediaAction.Copy)
        add(MediaAction.ShowInChat)
    }
    else -> listOfNotNull(MediaAction.View.takeIf { hasFilePreview(item) }, MediaAction.Open, MediaAction.Share, MediaAction.Save, MediaAction.ShowInChat)
}.let { actions -> if (item.ref == null && !item.isLocal) actions.filter { it == MediaAction.ShowInChat || it == MediaAction.CopyLink } else actions }

/** Raster images the viewer decodes; others (SVG, HEIC, ...) are opened by another app. */
internal fun isViewableImage(item: SessionMediaItem): Boolean {
    if (item.type != SessionMediaType.Image) return false
    val mime = item.mime.ifBlank { item.uri?.let(::uriMime).orEmpty() }
    // A prompt's picture without a type is one the composer accepted: a raster image.
    return mime.isBlank() || mime.substringBefore(';').trim().lowercase() in VIEWABLE_IMAGES
}

/** The media type a `data:` or cached media URI names; empty when none. */
internal fun uriMime(uri: String): String = when {
    CachedMedia.isCached(uri) -> CachedMedia.mime(uri)
    uri.startsWith("data:", ignoreCase = true) -> uri.substring(5).substringBefore(',').substringBefore(';')
    else -> ""
}

private val VIEWABLE_IMAGES = setOf("image/png", "image/jpeg", "image/jpg", "image/gif", "image/webp", "image/bmp")
