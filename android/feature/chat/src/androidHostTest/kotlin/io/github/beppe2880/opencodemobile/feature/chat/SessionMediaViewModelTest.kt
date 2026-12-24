package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.HistoryPage
import io.github.beppe2880.opencodemobile.core.domain.ImageAttachment
import io.github.beppe2880.opencodemobile.core.domain.MediaFilter
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaItem
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaOrigin
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaRef
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaType
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFile
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFileAction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SessionMediaViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val png = "data:image/png;base64,iVBORw0KGgo="

    @Test
    fun `without the server's index the gallery reads every page of the transcript`() = runTest(main.testDispatcher) {
        val chat = PagedChat(
            listOf(
                listOf(Message.User("msg_3", 30, "see https://example.com/new")),
                listOf(Message.User("msg_1", 10, "first", images = listOf(ImageAttachment("a.png", "image/png", png)))),
            ),
        )
        val model = SessionMediaViewModel("ses_1", FakeMedia(server = null), chat, FakeSettings())

        model.onEvent(SessionMediaEvent.Open("/srv"))
        advanceUntilIdle()

        val state = model.state.value
        assertFalse(state.loading)
        assertFalse(state.scanning)
        assertFalse(state.fromServer)
        assertEquals(listOf(SessionMediaType.Link, SessionMediaType.Image), state.items.map { it.type })
        assertEquals(listOf(null, "1"), chat.cursors)
        assertEquals(1, state.count(MediaFilter.Images))
        model.onEvent(SessionMediaEvent.Filter(MediaFilter.Links))
        assertEquals(listOf("msg_3"), model.state.value.shown.map { it.messageId })
    }

    @Test
    fun `the server's index lists the files and the transcript adds its links`() = runTest(main.testDispatcher) {
        val indexed = item("msg_1:file:0", SessionMediaType.Video, SessionMediaRef.Blob("blb", null))
        val prompt = Message.User("msg_1", 10, "a clip and https://example.com", images = listOf(ImageAttachment("a.png", "image/png", png)))
        val chat = PagedChat(listOf(listOf(prompt)))
        val model = SessionMediaViewModel("ses_1", FakeMedia(server = listOf(indexed)), chat, FakeSettings())

        model.onEvent(SessionMediaEvent.Open("/srv"))
        advanceUntilIdle()

        val state = model.state.value
        assertTrue(state.fromServer)
        assertEquals(setOf(SessionMediaType.Video, SessionMediaType.Link), state.items.map { it.type }.toSet())
    }

    @Test
    fun `nothing readable shows the error, and retry reads again`() = runTest(main.testDispatcher) {
        val chat = PagedChat(emptyList(), failure = OpenCodeError.Unreachable("down"))
        val model = SessionMediaViewModel("ses_1", FakeMedia(server = null), chat, FakeSettings())

        model.onEvent(SessionMediaEvent.Open("/srv"))
        advanceUntilIdle()
        assertNotNull(model.state.value.error)

        chat.failure = null
        chat.pages = listOf(listOf(Message.User("msg_1", 10, "https://example.com")))
        model.onEvent(SessionMediaEvent.Retry)
        advanceUntilIdle()
        assertNull(model.state.value.error)
        assertEquals(1, model.state.value.items.size)
    }

    @Test
    fun `a tapped link opens, and show in chat leaves for its message`() = runTest(main.testDispatcher) {
        val chat = PagedChat(listOf(listOf(Message.User("msg_1", 10, "https://example.com/x"))))
        val model = SessionMediaViewModel("ses_1", FakeMedia(server = null), chat, FakeSettings())
        model.onEvent(SessionMediaEvent.Open("/srv"))
        advanceUntilIdle()
        val link = model.state.value.items.single()

        model.onEvent(SessionMediaEvent.Tap(link.id))
        assertEquals(SessionMediaEffect.OpenUrl("https://example.com/x"), model.effect.first())

        model.onEvent(SessionMediaEvent.Act(link.id, MediaAction.ShowInChat))
        assertEquals(SessionMediaEffect.ShowInChat("msg_1", null), model.effect.first())
    }

    @Test
    fun `an action waits for the content, then hands the file over`() = runTest(main.testDispatcher) {
        val document = item("doc", SessionMediaType.Document, SessionMediaRef.ServerFile("/srv/a.pdf"), mime = "application/pdf")
        val media = FakeMedia(server = listOf(document), content = mapOf("doc" to "ocmedia:application/pdf,/cache/x-1"))
        val model = SessionMediaViewModel("ses_1", media, PagedChat(listOf(emptyList())), FakeSettings())
        model.onEvent(SessionMediaEvent.Open("/srv"))
        advanceUntilIdle()

        model.onEvent(SessionMediaEvent.Act("doc", MediaAction.Share))
        advanceUntilIdle()

        assertEquals(
            SessionMediaEffect.HandFile(MediaFile("doc.bin", "application/pdf", "ocmedia:application/pdf,/cache/x-1"), MediaFileAction.Share),
            model.effect.first(),
        )
        assertEquals(listOf("doc"), media.reads)
    }

    @Test
    fun `a tapped PDF opens in the file viewer, read first when it is not a file of the server`() = runTest(main.testDispatcher) {
        val onServer = item("doc", SessionMediaType.Document, SessionMediaRef.ServerFile("/srv/a.pdf"), mime = "application/pdf")
        val returned = item("tool", SessionMediaType.Document, SessionMediaRef.Tool("call_1", 0), mime = "application/pdf")
        val media = FakeMedia(server = listOf(onServer, returned), content = mapOf("tool" to "ocmedia:application/pdf,/cache/x-1"))
        val model = SessionMediaViewModel("ses_1", media, PagedChat(listOf(emptyList())), FakeSettings())
        model.onEvent(SessionMediaEvent.Open("/srv"))
        advanceUntilIdle()

        model.onEvent(SessionMediaEvent.Tap("doc"))
        assertEquals(SessionMediaEffect.OpenFile(ViewedFile("/srv", "/srv/a.pdf", null, "doc.bin")), model.effect.first())
        assertTrue(media.reads.isEmpty())

        model.onEvent(SessionMediaEvent.Tap("tool"))
        advanceUntilIdle()
        assertEquals(SessionMediaEffect.OpenFile(ViewedFile("/srv", "", "ocmedia:application/pdf,/cache/x-1", "tool.bin")), model.effect.first())
    }

    @Test
    fun `a file that cannot be read says so instead of waiting`() = runTest(main.testDispatcher) {
        val document = item("doc", SessionMediaType.Document, SessionMediaRef.ServerFile("/srv/a.pdf"))
        val model = SessionMediaViewModel("ses_1", FakeMedia(server = listOf(document)), PagedChat(listOf(emptyList())), FakeSettings())
        model.onEvent(SessionMediaEvent.Open("/srv"))
        advanceUntilIdle()

        model.onEvent(SessionMediaEvent.Act("doc", MediaAction.Save))
        advanceUntilIdle()

        assertTrue(model.effect.first() is SessionMediaEffect.ShowMessage)
        assertTrue("doc" in model.state.value.failed)
    }

    @Test
    fun `tapping an image opens the viewer on the images of the filter`() = runTest(main.testDispatcher) {
        val images = listOf(
            item("a", SessionMediaType.Image, SessionMediaRef.Prompt(0), at = 20).copy(uri = png),
            item("b", SessionMediaType.Image, SessionMediaRef.Prompt(1), at = 10).copy(uri = png),
        )
        val model = SessionMediaViewModel("ses_1", FakeMedia(server = images), PagedChat(listOf(emptyList())), FakeSettings())
        model.onEvent(SessionMediaEvent.Open("/srv"))
        advanceUntilIdle()

        model.onEvent(SessionMediaEvent.Tap("b"))

        assertEquals(MediaViewer(listOf("a", "b"), 1), model.state.value.viewer)
    }

    private fun item(id: String, type: SessionMediaType, ref: SessionMediaRef?, mime: String = "", at: Long = 10) = SessionMediaItem(
        id = id,
        messageId = "msg_$id",
        type = type,
        origin = SessionMediaOrigin.Tool,
        mime = mime,
        name = "$id.bin",
        key = "key:$id",
        createdAt = at,
        ref = ref,
    )

    private class FakeMedia(
        private val server: List<SessionMediaItem>?,
        private val content: Map<String, String> = emptyMap(),
    ) : SessionMediaRepository {
        val reads = ArrayList<String>()

        override suspend fun serverMedia(sessionId: String): Result<List<SessionMediaItem>?> = Result.success(server)

        override suspend fun content(sessionId: String, directory: String, item: SessionMediaItem): Result<String?> {
            reads += item.id
            return Result.success(content[item.id])
        }
    }

    /** History pages, newest first; the cursor of a page is its index. */
    private class PagedChat(var pages: List<List<Message>>, var failure: Throwable? = null) : ChatRepository {
        val cursors = ArrayList<String?>()

        override suspend fun historyPage(sessionId: String, cursor: String?): Result<HistoryPage> {
            cursors += cursor
            failure?.let { return Result.failure(it) }
            val index = cursor?.toInt() ?: 0
            val next = (index + 1).takeIf { it < pages.size }?.toString()
            return Result.success(HistoryPage(pages.getOrElse(index) { emptyList() }, next))
        }

        override suspend fun messages(sessionId: String, updatedAt: Long?, running: Boolean?): Result<List<Message>> = Result.success(emptyList())
        override suspend fun prompt(sessionId: String, text: String, delivery: PromptDelivery, attachments: List<PromptAttachment>) = Result.success(Unit)
        override suspend fun interrupt(sessionId: String) = Result.success(Unit)
        override suspend fun switchAgent(sessionId: String, agent: String) = Result.success(Unit)
        override suspend fun switchModel(sessionId: String, model: ModelRef) = Result.success(Unit)
        override suspend fun permissions(sessionId: String): Result<List<PermissionRequest>> = Result.success(emptyList())
        override suspend fun replyPermission(sessionId: String, requestId: String, decision: PermissionDecision, message: String?) = Result.success(Unit)
    }
}
