package io.github.beppe2880.opencodemobile.feature.chat

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaIndex
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaItem
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaRef
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaType
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFile
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFileAction
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_failed
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_unavailable
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/**
 * The media gallery of one session. Images, videos, audio files and documents come from the
 * server's index where it has one, otherwise from the transcript; links always come from the
 * transcript, read page by page from the newest, so the first ones show at once. Content is
 * read on demand into the media cache the transcripts share.
 */
class SessionMediaViewModel(
    private val sessionId: String,
    private val media: SessionMediaRepository,
    private val chat: ChatRepository,
    settings: SettingsRepository,
) : BaseViewModel<SessionMediaState, SessionMediaEvent, SessionMediaEffect>(SessionMediaState(filter = settings.settings.value.mediaFilter)) {

    private var directory: String = ""
    private var loadJob: Job? = null
    private val reads = HashMap<String, Job>()

    /** Thumbnails read a few at a time, so a long gallery does not queue dozens of downloads. */
    private val thumbnails = Semaphore(MAX_PARALLEL_READS)

    /** What an action waits for: it runs once the content of its item is read. */
    private var pendingAction: Pair<String, MediaAction>? = null

    override fun onEvent(event: SessionMediaEvent) {
        when (event) {
            is SessionMediaEvent.Open -> open(event.directory)
            SessionMediaEvent.Retry -> load()
            is SessionMediaEvent.Filter -> updateState { it.copy(filter = event.filter) }
            is SessionMediaEvent.Load -> read(event.id, thumbnail = true)
            is SessionMediaEvent.Tap -> tap(event.id)
            is SessionMediaEvent.ShowActions -> updateState { it.copy(actions = event.id) }
            SessionMediaEvent.DismissActions -> {
                pendingAction = null
                updateState { it.copy(actions = null) }
            }
            is SessionMediaEvent.Act -> act(event.id, event.action)
            is SessionMediaEvent.ViewerPage -> viewerPage(event.index)
            SessionMediaEvent.CloseViewer -> updateState { it.copy(viewer = null) }
            is SessionMediaEvent.Handed -> if (!event.ok) sendEffect(SessionMediaEffect.ShowMessage(UiText.Resource(UiRes.string.oc_file_failed)))
        }
    }

    private fun open(directory: String) {
        this.directory = directory
        // Shown again: read once more, keeping what is on screen meanwhile.
        if (loadJob?.isActive != true) load()
    }

    private fun load() {
        loadJob?.cancel()
        updateState { it.copy(loading = it.items.isEmpty(), error = null, scanning = true) }
        loadJob = viewModelScope.launch {
            val server = media.serverMedia(sessionId)
            val indexed = server.getOrNull()
            if (indexed != null) publish(indexed, emptyList())
            val pages = ArrayList<List<Message>>()
            var cursor: String? = null
            var failure: Throwable? = null
            for (page in 0 until MAX_HISTORY_PAGES) {
                val result = chat.historyPage(sessionId, cursor)
                val read = result.getOrNull()
                if (read == null) {
                    failure = result.exceptionOrNull()
                    break
                }
                pages += read.messages
                // Pages come newest first; each one is in transcript order.
                publish(indexed, pages.asReversed().flatten())
                cursor = read.next ?: break
            }
            val nothing = currentState.items.isEmpty()
            val error = (failure ?: server.exceptionOrNull())?.takeIf { nothing && (indexed == null || pages.isEmpty()) }
            updateState { it.copy(loading = false, scanning = false, error = error?.toUiText()) }
        }
    }

    private fun publish(server: List<SessionMediaItem>?, transcript: List<Message>) {
        val items = SessionMediaIndex.combine(server, SessionMediaIndex.fromTranscript(transcript, directory))
        updateState { state ->
            state.copy(
                items = items,
                fromServer = server != null,
                loading = false,
                // An item no longer listed has nothing to show.
                actions = state.actions?.takeIf { id -> items.any { it.id == id } },
            )
        }
    }

    private fun tap(id: String) {
        val item = currentState.item(id) ?: return
        when {
            item.type == SessionMediaType.Link -> item.uri?.let { sendEffect(SessionMediaEffect.OpenUrl(it)) }
            isViewableImage(item) && (item.ref != null || item.isLocal) -> view(item)
            hasFilePreview(item) && (item.ref != null || item.isLocal) -> preview(item)
            else -> updateState { it.copy(actions = id) }
        }
    }

    /** Opens [item] in the file viewer, which downloads a file of the server itself and shows its progress. */
    private fun preview(item: SessionMediaItem) {
        val content = currentState.contentOf(item)?.takeIf(CachedMedia::isCached)
        val path = (item.ref as? SessionMediaRef.ServerFile)?.path
        if (content == null && path == null) {
            pendingAction = item.id to MediaAction.View
            read(item.id, thumbnail = false)
            return
        }
        updateState { it.copy(actions = null) }
        sendEffect(SessionMediaEffect.OpenFile(ViewedFile(directory, path ?: item.path.orEmpty(), content, item.name)))
    }

    /** Every image the current filter shows, full screen, opened at [item]. */
    private fun view(item: SessionMediaItem) {
        val images = currentState.shown.filter { isViewableImage(it) && (it.ref != null || it.isLocal) }
        val index = images.indexOfFirst { it.id == item.id }.takeIf { it >= 0 } ?: return
        updateState { it.copy(viewer = MediaViewer(images.map { image -> image.id }, index), actions = null) }
        viewerPage(index)
    }

    private fun viewerPage(index: Int) {
        val viewer = currentState.viewer ?: return
        val id = viewer.ids.getOrNull(index) ?: return
        if (viewer.index != index) updateState { it.copy(viewer = it.viewer?.copy(index = index)) }
        read(id, thumbnail = false)
        // The next image is read ahead, so swiping shows it at once.
        viewer.ids.getOrNull(index + 1)?.let { read(it, thumbnail = true) }
    }

    private fun act(id: String, action: MediaAction) {
        val item = currentState.item(id) ?: return
        when (action) {
            MediaAction.ShowInChat -> {
                updateState { it.copy(actions = null, viewer = null) }
                sendEffect(SessionMediaEffect.ShowInChat(item.messageId, item.callId))
            }
            MediaAction.CopyLink -> {
                updateState { it.copy(actions = null) }
                sendEffect(SessionMediaEffect.CopyText(item.uri ?: item.name))
            }
            MediaAction.View -> if (hasFilePreview(item)) preview(item) else view(item)
            else -> if (item.type == SessionMediaType.Link) {
                updateState { it.copy(actions = null) }
                val url = item.uri ?: return
                sendEffect(if (action == MediaAction.Share) SessionMediaEffect.ShareText(url) else SessionMediaEffect.OpenUrl(url))
            } else {
                val content = currentState.contentOf(item)
                if (content != null) {
                    hand(item, content, action)
                } else {
                    pendingAction = id to action
                    read(id, thumbnail = false)
                }
            }
        }
    }

    private fun hand(item: SessionMediaItem, content: String, action: MediaAction) {
        updateState { it.copy(actions = null) }
        val mime = item.mime.ifBlank { uriMime(content) }
        val effect = when (action) {
            MediaAction.Copy -> SessionMediaEffect.ExportImage(PreviewImage(item.name, content, messageId = item.messageId), ImageExportMode.Copy)
            MediaAction.Share -> SessionMediaEffect.HandFile(MediaFile(item.name, mime, content), MediaFileAction.Share)
            MediaAction.Save -> SessionMediaEffect.HandFile(MediaFile(item.name, mime, content), MediaFileAction.Save)
            else -> SessionMediaEffect.HandFile(MediaFile(item.name, mime, content), MediaFileAction.Open)
        }
        sendEffect(effect)
    }

    /** Reads the content of [id] once; an action waiting for it runs when it is there. */
    private fun read(id: String, thumbnail: Boolean) {
        val state = currentState
        val item = state.item(id) ?: return
        if (state.contentOf(item) != null) {
            runPending(id)
            return
        }
        if (id in state.failed) {
            if (pendingAction?.first == id) {
                pendingAction = null
                sendEffect(SessionMediaEffect.ShowMessage(UiText.Resource(UiRes.string.oc_file_unavailable)))
            }
            return
        }
        if (reads[id]?.isActive == true) return
        updateState { it.copy(reading = it.reading + id) }
        reads[id] = viewModelScope.launch {
            val result = if (thumbnail) {
                thumbnails.withPermit { media.content(sessionId, directory, item) }
            } else {
                media.content(sessionId, directory, item)
            }
            val uri = result.getOrNull()
            updateState { s ->
                s.copy(
                    content = if (uri != null) s.content + (id to uri) else s.content,
                    failed = if (uri == null) s.failed + id else s.failed,
                    reading = s.reading - id,
                )
            }
            reads.remove(id)
            if (uri != null) {
                runPending(id)
            } else if (pendingAction?.first == id) {
                pendingAction = null
                val message = result.exceptionOrNull()?.toUiText() ?: UiText.Resource(UiRes.string.oc_file_unavailable)
                sendEffect(SessionMediaEffect.ShowMessage(message))
            }
        }
    }

    private fun runPending(id: String) {
        val (pendingId, action) = pendingAction ?: return
        if (pendingId != id) return
        pendingAction = null
        val item = currentState.item(id) ?: return
        val content = currentState.contentOf(item) ?: return
        if (action == MediaAction.View && CachedMedia.isCached(content)) {
            preview(item)
            return
        }
        hand(item, content, action)
    }

    private companion object {
        /** Enough for thousands of messages; a longer history lists the media of its newest part. */
        const val MAX_HISTORY_PAGES = 25
        const val MAX_PARALLEL_READS = 3
    }
}
