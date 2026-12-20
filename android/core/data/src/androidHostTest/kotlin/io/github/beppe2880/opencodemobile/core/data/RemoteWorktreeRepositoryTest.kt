package io.github.beppe2880.opencodemobile.core.data

import io.github.beppe2880.opencodemobile.core.data.session.RemoteWorktreeRepository
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ProjectWorktrees
import io.github.beppe2880.opencodemobile.core.domain.VcsBranch
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RemoteWorktreeRepositoryTest {
    private val server = MockWebServer()
    private lateinit var worktrees: RemoteWorktreeRepository
    private val branchReads = mutableListOf<String>()
    private val vcs = object : VcsRepository {
        override suspend fun branch(directory: String): Result<VcsBranch?> {
            synchronized(branchReads) { branchReads += directory }
            return Result.success(VcsBranch(directory.substringAfterLast('/'), "main"))
        }
        override suspend fun changedFiles(directory: String): Result<List<String>> = Result.success(emptyList())
        override suspend fun workingChanges(directory: String): Result<List<FileDiff>> = Result.success(emptyList())
        override suspend fun fileChanges(directory: String): Result<List<FileChange>> = Result.success(emptyList())
    }

    @Before
    fun setUp() {
        server.start()
        worktrees = RemoteWorktreeRepository(TestGraph.activeOn(server).clients, vcs)
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `inventory combines the matching project root with that project saved worktrees`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/api/project" -> MockResponse().setBody(
                    """[{"id":"other","canonical":"/other","time":{"created":1,"updated":1,"active":1},"sandboxes":[]},
                        {"id":"p","canonical":"/repo","vcs":"git","time":{"created":1,"updated":1,"active":1},"sandboxes":[]}]""",
                )
                "/api/worktree?projectID=p" -> MockResponse().setBody("""[{"directory":"/trees/feature","strategy":"git"}]""")
                else -> MockResponse().setResponseCode(404)
            }
        }

        val expected = ProjectWorktrees("/repo", listOf("/trees/feature"), mapOf("/repo" to "repo", "/trees/feature" to "feature"), vcs = "git")
        assertEquals(expected, worktrees.list("p").getOrThrow())
    }

    @Test
    fun `a second read reuses the root and branches and only lists the worktrees`() = runBlocking {
        val paths = mutableListOf<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                synchronized(paths) { paths += request.path.orEmpty() }
                return when (request.path) {
                    "/api/project" -> MockResponse().setBody(
                        """[{"id":"p","canonical":"/repo","vcs":"git","time":{"created":1,"updated":1,"active":1},"sandboxes":[]}]""",
                    )
                    "/api/worktree?projectID=p" -> MockResponse().setBody("""[{"directory":"/trees/feature","strategy":"git"}]""")
                    "/api/worktree/refresh" -> MockResponse().setResponseCode(204)
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        assertEquals(null, worktrees.cached("p"))
        val first = worktrees.list("p").getOrThrow()
        assertEquals(first, worktrees.cached("p"))
        worktrees.list("p").getOrThrow()
        assertEquals(listOf("/api/project", "/api/worktree?projectID=p", "/api/worktree?projectID=p"), paths.sorted())
        assertEquals(listOf("/repo", "/trees/feature"), branchReads.sorted())
        // An explicit refresh reads the branches again.
        worktrees.refresh("p").getOrThrow()
        worktrees.list("p").getOrThrow()
        assertEquals(4, branchReads.size)
    }

    @Test
    fun `outside a repository no branch is asked for`() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/api/project" -> MockResponse().setBody(
                    """[{"id":"p","canonical":"/plain","time":{"created":1,"updated":1,"active":1},"sandboxes":[]}]""",
                )
                "/api/worktree?projectID=p" -> MockResponse().setBody("[]")
                else -> MockResponse().setResponseCode(404)
            }
        }

        assertEquals(ProjectWorktrees("/plain", emptyList()), worktrees.list("p").getOrThrow())
        assertTrue(branchReads.isEmpty())
    }

    @Test
    fun `refresh and creation target the selected project`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(MockResponse().setBody("""{"directory":"/trees/docs"}"""))

        worktrees.refresh("p").getOrThrow()
        assertEquals("/trees/docs", worktrees.create("p", "docs").getOrThrow())
        val refresh = server.takeRequest()
        assertEquals("/api/worktree/refresh", refresh.path)
        assertEquals(Json.parseToJsonElement("""{"projectID":"p"}"""), Json.parseToJsonElement(refresh.body.readUtf8()))
        val create = server.takeRequest()
        assertEquals("/api/worktree", create.path)
        assertEquals(Json.parseToJsonElement("""{"projectID":"p","name":"docs"}"""), Json.parseToJsonElement(create.body.readUtf8()))
    }

    @Test
    fun `ordinary removal keeps the refusal typed and never automatically retries with force`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(400).setBody(
                """{"_tag":"WorktreeError","name":"WorktreeError","data":{"message":"dirty","forceRequired":true}}""",
            ),
        )

        assertTrue(worktrees.remove("s1", "p", "/trees/docs").exceptionOrNull() is OpenCodeError.WorktreeRemovalBlocked)
        val remove = server.takeRequest()
        assertEquals("DELETE", remove.method)
        assertEquals(
            Json.parseToJsonElement("""{"projectID":"p","directory":"/trees/docs","force":false}"""),
            Json.parseToJsonElement(remove.body.readUtf8()),
        )
        assertEquals(1, server.requestCount)
    }
}
