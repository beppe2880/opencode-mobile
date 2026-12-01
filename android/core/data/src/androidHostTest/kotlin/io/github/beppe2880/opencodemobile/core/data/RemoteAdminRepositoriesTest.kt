package io.github.beppe2880.opencodemobile.core.data

import io.github.beppe2880.opencodemobile.core.data.approval.RemoteApprovalAdminRepository
import io.github.beppe2880.opencodemobile.core.data.services.RemoteCredentialRepository
import io.github.beppe2880.opencodemobile.core.data.services.RemoteDiagnosticsRepository
import io.github.beppe2880.opencodemobile.core.data.services.RemoteSkillRepository
import io.github.beppe2880.opencodemobile.core.data.session.RemoteSessionInsightRepository
import io.github.beppe2880.opencodemobile.core.data.workspace.RemoteWorkspaceAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.CredentialSummary
import io.github.beppe2880.opencodemobile.core.domain.SessionInstruction
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** New admin repositories added for CLI parity: request shape and mapping. */
class RemoteAdminRepositoriesTest {
    private val server = MockWebServer()
    private lateinit var clients: io.github.beppe2880.opencodemobile.core.data.OpenCodeClients

    @Before
    fun setUp() {
        server.start()
        clients = TestGraph.activeOn(server).clients
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `session insights map context log and instructions`() = runBlocking {
        val insights = RemoteSessionInsightRepository(clients)
        server.enqueue(MockResponse().setBody("""{"data":[]}"""))
        server.enqueue(MockResponse().setBody("""{"data":"[SYS] ready"}"""))
        server.enqueue(MockResponse().setBody("""{"data":[{"key":"verbosity","value":"high"}]}"""))
        assertEquals("[]", insights.context("ses_1").getOrThrow())
        assertEquals("[SYS] ready", insights.log("ses_1").getOrThrow())
        assertEquals(listOf(SessionInstruction("verbosity", "\"high\"")), insights.instructions("ses_1").getOrThrow())
    }

    @Test
    fun `instruction put sends the key path and a json value`() = runBlocking {
        val insights = RemoteSessionInsightRepository(clients)
        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(insights.putInstruction("ses_1", "verbosity", "high").isSuccess)
        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/api/experimental/session/ses_1/instructions/entries/verbosity", request.requestUrl!!.encodedPath)
        assertTrue(request.body.readUtf8().contains("\"high\""))
    }

    @Test
    fun `credentials are mapped with their union kind`() = runBlocking {
        val credentials = RemoteCredentialRepository(clients)
        server.enqueue(
            MockResponse().setBody(
                """{"data":[{"id":"c1","integrationID":"openrouter","label":"Work","active":true,
                    "value":{"type":"key","key":"secret"}}]}""",
            ),
        )
        assertEquals(
            listOf(CredentialSummary("c1", "openrouter", "Work", true, "key")),
            credentials.list().getOrThrow(),
        )
    }

    @Test
    fun `worktrees and vcs calls target the project location`() = runBlocking {
        val workspace = RemoteWorkspaceAdminRepository(clients)
        server.enqueue(
            MockResponse().setBody(
                """[{"directory":"/repo/wt","strategy":"checkout"}]""",
            ),
        )
        server.enqueue(MockResponse().setResponseCode(204))
        assertEquals("checkout", workspace.worktrees("proj_1").getOrThrow().single().strategy)
        val list = server.takeRequest()
        assertEquals("proj_1", list.requestUrl!!.queryParameter("projectID"))
        assertTrue(workspace.removeWorktree("proj_1", "/repo/wt").isSuccess)
        val remove = server.takeRequest()
        assertEquals("DELETE", remove.method)
        assertEquals("/api/worktree", remove.requestUrl!!.encodedPath)
    }

    @Test
    fun `pending approvals and saved rules are read from the global endpoints`() = runBlocking {
        val approvals = RemoteApprovalAdminRepository(clients)
        server.enqueue(
            MockResponse().setBody(
                """{"location":null,"data":[{"id":"req_1","sessionID":"ses_1","action":"bash",
                    "resources":["rm -rf build"],"save":["always"],"message":"Remove build"}]}""",
            ),
        )
        server.enqueue(
            MockResponse().setBody(
                """{"data":[{"id":"perm_1","projectID":"proj_1","action":"read","resource":"/repo/**",
                    "time":{"created":1000.0,"updated":1000.0}}]}""",
            ),
        )
        val pending = approvals.pending().getOrThrow().single()
        assertEquals("ses_1", pending.sessionId)
        assertTrue(pending.request.canSave)
        val saved = approvals.saved("proj_1").getOrThrow().single()
        assertEquals("/repo/**", saved.resource)
        assertEquals(1000L, saved.createdAt)
        assertEquals("/api/permission/request", server.takeRequest().requestUrl!!.encodedPath)
        assertEquals("/api/permission/saved", server.takeRequest().requestUrl!!.encodedPath)
    }

    @Test
    fun `heap dump compacts the memory report`() = runBlocking {
        val diagnostics = RemoteDiagnosticsRepository(clients)
        server.enqueue(
            MockResponse().setBody(
                """{"path":"/tmp/heap.hprof","pid":42,
                    "memory":{"rss":1,"heapTotal":256,"heapUsed":128,"external":2,"arrayBuffers":3}}""",
            ),
        )
        val dump = diagnostics.heapDump().getOrThrow()
        assertEquals("/tmp/heap.dump".replace("dump", "hprof"), dump.path)
        assertEquals(42L, dump.pid)
        assertEquals(128L, dump.usedBytes)
        assertEquals(256L, dump.totalBytes)
    }

    @Test
    fun `skills keep their content and autoinvoke flag`() = runBlocking {
        val skills = RemoteSkillRepository(clients)
        server.enqueue(
            MockResponse().setBody(
                """{"location":null,"data":[{"id":"s1","name":"commit","path":"/skills/commit/SKILL.md",
                    "content":"# Commit","description":"Write a commit","autoinvoke":true}]}""",
            ),
        )
        val skill = skills.list().getOrThrow().single()
        assertEquals("commit", skill.name)
        assertTrue(skill.autoinvoke)
        assertEquals("# Commit", skill.content)
    }
}
