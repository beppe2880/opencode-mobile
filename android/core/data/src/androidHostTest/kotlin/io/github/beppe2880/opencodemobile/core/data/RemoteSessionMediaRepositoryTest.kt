package io.github.beppe2880.opencodemobile.core.data

import io.github.beppe2880.opencodemobile.core.data.cache.FileMediaCache
import io.github.beppe2880.opencodemobile.core.data.cache.InMemoryMediaIndex
import io.github.beppe2880.opencodemobile.core.data.cache.testMediaCache
import io.github.beppe2880.opencodemobile.core.data.files.RemoteFileRepository
import io.github.beppe2880.opencodemobile.core.data.media.RemoteSessionMediaRepository
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.FileProgress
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
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaType
import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class RemoteSessionMediaRepositoryTest {

    private val server = MockWebServer()
    private val directory: File = Files.createTempDirectory("session-media").toFile()
    private lateinit var repository: RemoteSessionMediaRepository

    @Before
    fun setUp() {
        server.start()
        val media = FileMediaCache(Path(directory.path), InMemoryMediaIndex(), FileMediaCache.DEFAULT_MAX_BYTES) { 1 }
        repository = RemoteSessionMediaRepository(TestGraph.activeOn(server).clients, NoChat, media)
    }

    @After
    fun tearDown() {
        server.shutdown()
        directory.deleteRecursively()
    }

    private fun asset(id: String, extra: String = "") =
        """{"id":"$id","sessionID":"ses_1","messageID":"msg_$id","source":"tool","type":"image","mime":"image/png",""" +
            """"key":"sha256:$id","time":{"created":10,"updated":11}$extra}"""

    @Test
    fun `the server's index is read page by page, oldest first`() = runBlocking {
        val first = asset("a", ""","blobID":"blb_a","name":"a.png","size":{"width":4,"height":3}""")
        server.enqueue(MockResponse().setBody("""{"data":[$first],"cursor":{"next":"1.2"}}"""))
        server.enqueue(MockResponse().setBody("""{"data":[${asset("b", ""","path":"/srv/out/b.png","environmentID":"local"""")}],"cursor":{}}"""))

        val items = repository.serverMedia("ses_1").getOrThrow()!!

        assertEquals(listOf("a", "b"), items.map { it.id })
        assertEquals(SessionMediaRef.Blob("blb_a", null), items[0].ref)
        assertEquals(4, items[0].width)
        assertEquals(SessionMediaRef.ServerFile("/srv/out/b.png"), items[1].ref)
        assertEquals("b.png", items[1].name)
        assertEquals(SessionMediaOrigin.Tool, items[1].origin)
        val request = server.takeRequest().requestUrl!!
        assertEquals("/api/experimental/session/ses_1/asset", request.encodedPath)
        assertEquals("asc", request.queryParameter("order"))
        assertNull(request.queryParameter("cursor"))
        assertEquals("1.2", server.takeRequest().requestUrl!!.queryParameter("cursor"))
    }

    @Test
    fun `a server without the index, or with it turned off, leaves the media to the transcript`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"_tag":"NotFound","message":"Not found"}"""))
        assertNull(repository.serverMedia("ses_1").getOrThrow())
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"_tag":"ServiceUnavailableError","message":"off"}"""))
        assertNull(repository.serverMedia("ses_1").getOrThrow())
        // An answer that is not the index (a web page served for an unknown path).
        server.enqueue(MockResponse().setBody("<!doctype html>").setHeader("Content-Type", "text/html"))
        assertNull(repository.serverMedia("ses_1").getOrThrow())
    }

    @Test
    fun `an index that cannot be read to its end leaves the media to the transcript`() = runBlocking {
        // A later page fails: the media of the pages not read would be missing.
        server.enqueue(MockResponse().setBody("""{"data":[${asset("a")}],"cursor":{"next":"1.1"}}"""))
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"_tag":"UnknownError","message":"boom"}"""))
        assertNull(repository.serverMedia("ses_1").getOrThrow())

        // More pages than are read.
        repeat(25) { page -> server.enqueue(MockResponse().setBody("""{"data":[${asset("p$page")}],"cursor":{"next":"$page.1"}}""")) }
        assertNull(repository.serverMedia("ses_1").getOrThrow())
        assertEquals(27, server.requestCount)
    }

    @Test
    fun `rejected credentials are a failure, not a missing index`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"_tag":"UnauthorizedError","message":"no"}"""))
        assertTrue(repository.serverMedia("ses_1").exceptionOrNull() is OpenCodeError.Unauthorized)
    }

    @Test
    fun `a blob is downloaded into the media cache once and read from there`() = runBlocking {
        val bytes = ByteArray(5_000) { (it * 7).toByte() }
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)).setHeader("Content-Type", "video/mp4"))
        val item = item(SessionMediaRef.Blob("blb_1", null), type = SessionMediaType.Video, mime = "video/mp4")

        val uri = repository.content("ses_1", "/srv", item).getOrThrow()!!

        assertTrue(CachedMedia.isCached(uri))
        assertEquals("video/mp4", CachedMedia.mime(uri))
        assertArrayEquals(bytes, File(CachedMedia.location(uri)).readBytes())
        assertEquals("/api/experimental/blob/blb_1/content", server.takeRequest().requestUrl!!.encodedPath)
    }

    @Test
    fun `a file on the server is read through the file API relative to the session folder`() = runBlocking {
        val bytes = "%PDF-1.7 report".encodeToByteArray()
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)).setHeader("Content-Type", "application/pdf"))
        val item = item(SessionMediaRef.ServerFile("/srv/app/docs/report.pdf"), type = SessionMediaType.Document, mime = "")

        val uri = repository.content("ses_1", "/srv/app", item).getOrThrow()!!

        assertEquals("application/pdf", CachedMedia.mime(uri))
        assertArrayEquals(bytes, File(CachedMedia.location(uri)).readBytes())
        val request = server.takeRequest().requestUrl!!
        assertEquals("/api/fs/read/docs/report.pdf", request.encodedPath)
        assertEquals("/srv/app", request.queryParameter("location[directory]"))
    }

    @Test
    fun `a local copy is streamed once, reused while cached and refused above the limit`() = runBlocking {
        val media = testMediaCache()
        val files = RemoteFileRepository(TestGraph.activeOn(server).clients, media)
        val bytes = ByteArray(200_000) { (it * 7).toByte() }
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)).setHeader("Content-Type", "application/octet-stream"))
        var last: FileProgress? = null

        val uri = files.localCopy("/srv/app", "docs/report.pdf") { last = it }.getOrThrow()

        assertEquals("application/pdf", CachedMedia.mime(uri))
        assertArrayEquals(bytes, File(CachedMedia.location(uri)).readBytes())
        assertEquals(FileProgress(200_000, 200_000), last)
        assertEquals(uri, files.localCopy("/srv/app", "", content = uri).getOrThrow())
        assertEquals(1, server.requestCount)

        // Evicted meanwhile: read again.
        File(CachedMedia.location(uri)).delete()
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)))
        assertEquals(uri, files.localCopy("/srv/app", "docs/report.pdf", content = uri).getOrThrow())

        server.enqueue(MockResponse().setBody(Buffer().write(bytes)))
        val refused = files.localCopy("/srv/app", "docs/report.pdf", maxBytes = 1_000).exceptionOrNull() as OpenCodeError.TooLarge
        assertEquals(200_000L, refused.size)
    }

    @Test
    fun `a gone blob falls back to the file it was read from`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"_tag":"BlobNotFoundError","message":"gone"}"""))
        server.enqueue(MockResponse().setBody(Buffer().write(byteArrayOf(1, 2, 3))).setHeader("Content-Type", "image/png"))
        val item = item(SessionMediaRef.Blob("blb_2", "/srv/shot.png"))

        val uri = repository.content("ses_1", "/srv", item).getOrThrow()!!

        assertArrayEquals(byteArrayOf(1, 2, 3), File(CachedMedia.location(uri)).readBytes())
    }

    @Test
    fun `content already on the device is returned without the server`() = runBlocking {
        val item = item(SessionMediaRef.Prompt(0)).copy(uri = "data:image/png;base64,AAAA")
        assertEquals("data:image/png;base64,AAAA", repository.content("ses_1", "/srv", item).getOrThrow())
        assertEquals(0, server.requestCount)
    }

    private fun item(ref: SessionMediaRef, type: SessionMediaType = SessionMediaType.Image, mime: String = "image/png") = SessionMediaItem(
        id = "i",
        messageId = "msg_1",
        type = type,
        origin = SessionMediaOrigin.Tool,
        mime = mime,
        name = "file",
        key = "k",
        createdAt = 1,
        ref = ref,
    )

    private object NoChat : ChatRepository {
        override suspend fun messages(sessionId: String, updatedAt: Long?, running: Boolean?): Result<List<Message>> = Result.success(emptyList())
        override suspend fun prompt(sessionId: String, text: String, delivery: PromptDelivery, attachments: List<PromptAttachment>) = Result.success(Unit)
        override suspend fun interrupt(sessionId: String) = Result.success(Unit)
        override suspend fun switchAgent(sessionId: String, agent: String) = Result.success(Unit)
        override suspend fun switchModel(sessionId: String, model: ModelRef) = Result.success(Unit)
        override suspend fun permissions(sessionId: String): Result<List<PermissionRequest>> = Result.success(emptyList())
        override suspend fun replyPermission(sessionId: String, requestId: String, decision: PermissionDecision, message: String?) = Result.success(Unit)
    }
}
