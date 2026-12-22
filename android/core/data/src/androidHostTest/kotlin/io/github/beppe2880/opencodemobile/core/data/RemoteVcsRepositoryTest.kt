package io.github.beppe2880.opencodemobile.core.data

import io.github.beppe2880.opencodemobile.core.data.vcs.RemoteVcsRepository
import io.github.beppe2880.opencodemobile.core.data.vcs.pathInside
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.VcsBranch
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RemoteVcsRepositoryTest {
    private val server = MockWebServer()
    private lateinit var vcs: RemoteVcsRepository

    @Before
    fun setUp() {
        server.start()
        vcs = RemoteVcsRepository(TestGraph.activeOn(server).clients, warmUpRetries = 2, warmUpDelayMs = 0)
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `branch of the project is asked again while the server is still opening the repository`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"location":{"directory":"/repo"},"data":{"branch":{}}}"""))
        server.enqueue(
            MockResponse().setBody(
                """{"location":{"directory":"/repo"},"data":{"provider":"git","branch":{"current":"feat","default":"main"}}}""",
            ),
        )
        assertEquals(VcsBranch("feat", "main"), vcs.branch("/repo").getOrThrow())
        repeat(2) {
            val url = server.takeRequest().requestUrl!!
            assertEquals("/api/vcs", url.encodedPath)
            assertEquals("/repo", url.queryParameter("location[directory]"))
        }
    }

    @Test
    fun `a directory without a provider is not a repository`() = runBlocking {
        repeat(3) { server.enqueue(MockResponse().setBody("""{"location":{"directory":"/tmp"},"data":{"branch":{}}}""")) }
        assertNull(vcs.branch("/tmp").getOrThrow())
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `changed files come from the working copy status`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"location":{"directory":"/repo"},"data":[
                    {"file":"a.kt","additions":1,"deletions":0,"status":"added"},
                    {"file":"b.kt","additions":2,"deletions":3,"status":"modified"}
                ]}""",
            ),
        )
        assertEquals(listOf("a.kt", "b.kt"), vcs.changedFiles("/repo").getOrThrow())
        val url = server.takeRequest().requestUrl!!
        assertEquals("/api/vcs/status", url.encodedPath)
        assertEquals("/repo", url.queryParameter("location[directory]"))
    }

    @Test
    fun `working changes are the diff of the working copy`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"location":{"directory":"/repo"},"data":[
                    {"file":"a.kt","patch":"@@ -1 +1 @@\n-a\n+b","additions":1,"deletions":1,"status":"modified"}
                ]}""",
            ),
        )
        assertEquals(listOf(FileDiff("a.kt", "modified", 1, 1, "@@ -1 +1 @@\n-a\n+b")), vcs.workingChanges("/repo").getOrThrow())
        val url = server.takeRequest().requestUrl!!
        assertEquals("/api/vcs/diff", url.encodedPath)
        assertEquals("working", url.queryParameter("mode"))
        assertEquals("/repo", url.queryParameter("location[directory]"))
    }

    @Test
    fun `failures stay typed`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"_tag":"UnauthorizedError","message":"Authentication required"}"""))
        assertTrue(vcs.changedFiles("/repo").exceptionOrNull() is OpenCodeError.Unauthorized)
    }

    @Test
    fun `file changes are relative to the directory asked for, inside its repository`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"location":{"directory":"/repo/app"},"data":{"provider":"git","branch":{"current":"main"}}}"""))
        server.enqueue(
            MockResponse().setBody(
                """{"directory":"/repo/app","project":{"id":"p","directory":"/repo","canonical":"/repo"}}""",
            ),
        )
        repeat(2) {
            server.enqueue(
                MockResponse().setBody(
                    """{"location":{"directory":"/repo/app"},"data":[
                        {"file":"app/src/Main.kt","additions":2,"deletions":1,"status":"modified"},
                        {"file":"app/Old.kt","additions":0,"deletions":4,"status":"deleted"},
                        {"file":"apps/Other.kt","additions":1,"deletions":0,"status":"added"}
                    ]}""",
                ),
            )
        }
        val expected = listOf(
            FileChange("src/Main.kt", FileChangeKind.Modified, 2, 1),
            FileChange("Old.kt", FileChangeKind.Deleted, 0, 4),
        )
        assertEquals(expected, vcs.fileChanges("/repo/app").getOrThrow())
        assertEquals(listOf("/api/vcs", "/api/location", "/api/vcs/status"), List(3) { server.takeRequest().requestUrl!!.encodedPath })

        // The second folder of the same directory only asks for the status.
        assertEquals(expected, vcs.fileChanges("/repo/app").getOrThrow())
        assertEquals("/api/vcs/status", server.takeRequest().requestUrl!!.encodedPath)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun `a directory outside a repository has no file changes`() = runBlocking {
        repeat(3) { server.enqueue(MockResponse().setBody("""{"location":{"directory":"/tmp"},"data":{"branch":{}}}""")) }
        assertTrue(vcs.fileChanges("/tmp").getOrThrow().isEmpty())
        assertEquals(3, server.requestCount)
    }

    private fun enqueueRepository(directory: String) {
        server.enqueue(MockResponse().setBody("""{"location":{"directory":"$directory"},"data":{"provider":"git","branch":{"current":"main"}}}"""))
    }

    private fun enqueueDiff(vararg files: String) {
        server.enqueue(MockResponse().setBody("""{"location":{"directory":"/repo"},"data":[${files.joinToString(",")}]}"""))
    }

    @Test
    fun `the diff of a file is found by its path in the directory`() = runBlocking {
        enqueueRepository("/repo/app")
        server.enqueue(MockResponse().setBody("""{"directory":"/repo/app","project":{"id":"p","directory":"/repo","canonical":"/repo"}}"""))
        val main = """{"file":"app/src/Main.kt","patch":"@@ -1 +1 @@\n-a\n+b","additions":1,"deletions":1,"status":"modified"}"""
        val other = """{"file":"src/Main.kt","patch":"@@ -1 +1 @@\n-x\n+y","additions":1,"deletions":1,"status":"modified"}"""
        enqueueDiff(other, main)
        assertEquals(FileDiff("src/Main.kt", "modified", 1, 1, "@@ -1 +1 @@\n-a\n+b"), vcs.fileDiff("/repo/app", "src/Main.kt").getOrThrow())

        enqueueDiff(other, main)
        assertNull(vcs.fileDiff("/repo/app", "src/Same.kt").getOrThrow())
        assertEquals(4, server.requestCount)
    }

    @Test
    fun `a diff left out by the server's size limit is asked for in the file's own folder`() = runBlocking {
        val leftOut = """{"file":"src/ui/Button.kt","patch":"Index: src/ui/Button.kt\n","additions":1,"deletions":1,"status":"modified"}"""
        val whole = """{"file":"src/ui/Button.kt","patch":"@@ -1 +1 @@\n-a\n+b","additions":1,"deletions":1,"status":"modified"}"""
        enqueueRepository("/repo")
        server.enqueue(MockResponse().setBody("""{"directory":"/repo","project":{"id":"p","directory":"/repo","canonical":"/repo"}}"""))
        enqueueDiff(leftOut)
        enqueueRepository("/repo/src/ui")
        enqueueDiff(whole)
        assertTrue(vcs.fileDiff("/repo", "src/ui/Button.kt").getOrThrow()!!.hasLines)
        val asked = List(5) { server.takeRequest().requestUrl!!.queryParameter("location[directory]") }
        assertEquals(listOf("/repo", "/repo", "/repo", "/repo/src/ui", "/repo/src/ui"), asked)

        // Too large on its own as well, or its folder is gone: what is known about it stays.
        enqueueDiff(leftOut)
        server.enqueue(MockResponse().setResponseCode(404).setBody("{}"))
        val diff = vcs.fileDiff("/repo", "src/ui/Button.kt").getOrThrow()!!
        assertEquals(false, diff.hasLines)
        assertEquals(1, diff.additions)
    }

    @Test
    fun `a binary file is not asked for twice`() = runBlocking {
        enqueueRepository("/repo")
        server.enqueue(MockResponse().setBody("""{"directory":"/repo","project":{"id":"p","directory":"/repo","canonical":"/repo"}}"""))
        enqueueDiff("""{"file":"img/logo.png","patch":"Binary files differ\n","additions":0,"deletions":0,"status":"modified"}""")
        assertEquals(false, vcs.fileDiff("/repo", "img/logo.png").getOrThrow()!!.hasLines)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `the place inside the repository ignores trailing and Windows separators`() {
        assertEquals("", pathInside("/repo", "/repo/"))
        assertEquals("app/web", pathInside("/repo/", "/repo/app/web"))
        assertEquals("app", pathInside("C:\\work\\repo", "C:\\work\\repo\\app"))
        assertEquals("app", pathInside("C:/Repo", "c:/Repo/app"))
        assertEquals("", pathInside("/repo", "/repository"))
    }
}
