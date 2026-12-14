package io.github.beppe2880.opencodemobile.core.network.mapping

import io.github.beppe2880.opencodemobile.api.models.SessionMessagesResponse
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import io.github.beppe2880.opencodemobile.core.domain.TranscriptReducer
import io.github.beppe2880.opencodemobile.core.network.Fixtures
import io.github.beppe2880.opencodemobile.core.network.decodeEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventMappingTest {

    private val sessionId = "ses_ec9cb5c70ffe3M22jWcPWdSAIF"
    private val answer = "Read `a.txt` (it contains \"hello\") and ran `echo probe-ok`, which printed `probe-ok`."

    @Test
    fun `every recorded event decodes`() {
        assertEquals(94, Fixtures.ssePayloads().size)
        assertEquals(94, Fixtures.events().size)
    }

    @Test
    fun `unknown event types are skipped`() {
        assertNull(decodeEvent("""{"id":"evt_1","created":1,"type":"future.thing","data":{}}"""))
        assertNull(decodeEvent("[]"))
    }

    @Test
    fun `a branch switch carries its project directory`() {
        val payload = """{"id":"evt_3","created":1,"type":"vcs.branch.updated","location":{"directory":"/repo"},"data":{"branch":"feat"}}"""
        assertEquals(ServerEvent.BranchChanged("/repo", "feat"), decodeEvent(payload)?.toDomain())
    }

    @Test
    fun `a fork announces the new session`() {
        val payload = """{"id":"evt_2","created":1,"type":"session.forked","durable":{"aggregateID":"ses_new","seq":0,"version":2},""" +
            """"data":{"sessionID":"ses_new","parentID":"ses_old","boundary":{"type":"through","messageID":"msg_1"}}}"""
        assertEquals(
            ServerEvent.SessionChanged("ses_new", change = ServerEvent.SessionChange.Forked, at = 1),
            decodeEvent(payload)?.toDomain(),
        )
    }

    @Test
    fun `session events say what changed so a list can update its row`() {
        val durable = """"durable":{"aggregateID":"ses_1","seq":1,"version":1}"""
        fun event(type: String, data: String) = decodeEvent("""{"id":"evt_9","created":1700,"type":"$type",$durable,"data":$data}""")?.toDomain()
        val location = """"slug":"s","version":"2","projectID":"p","location":{"directory":"/repo"}"""

        assertEquals(
            ServerEvent.SessionChanged("ses_1", change = ServerEvent.SessionChange.Created(parentId = "ses_0"), at = 1700),
            event("session.created", """{"sessionID":"ses_1","parentID":"ses_0",$location}"""),
        )
        assertEquals(
            ServerEvent.SessionChanged("ses_1", change = ServerEvent.SessionChange.Created(parentId = null), at = 1700),
            event("session.created", """{"sessionID":"ses_1",$location}"""),
        )
        assertEquals(
            ServerEvent.SessionChanged("ses_1", change = ServerEvent.SessionChange.Renamed("New title"), at = 1700),
            event("session.renamed", """{"sessionID":"ses_1","title":"New title"}"""),
        )
        assertEquals(
            ServerEvent.SessionChanged("ses_1", change = ServerEvent.SessionChange.Archived, at = 1700),
            event("session.archived", """{"sessionID":"ses_1"}"""),
        )
        assertEquals(
            ServerEvent.SessionChanged("ses_1", change = ServerEvent.SessionChange.Unarchived, at = 1700),
            event("session.unarchived", """{"sessionID":"ses_1"}"""),
        )
        assertEquals(
            ServerEvent.SessionChanged("ses_1", change = ServerEvent.SessionChange.Metadata, at = 1700),
            event("session.metadata.updated", """{"sessionID":"ses_1","metadata":{"k":"v"}}"""),
        )
        val deleted = """{"id":"evt_9","created":1700,"type":"session.deleted","durable":{"aggregateID":"ses_1","seq":6,"version":2},""" +
            """"data":{"sessionID":"ses_1"}}"""
        assertEquals(ServerEvent.SessionChanged("ses_1", deleted = true), decodeEvent(deleted)?.toDomain())
    }

    @Test
    fun `shell events carry the project directory and nothing about ownership`() {
        fun event(type: String, data: String, location: String = ""","location":{"directory":"/repo"}""") =
            decodeEvent("""{"id":"evt_9","created":1,"type":"$type"$location,"data":$data}""")?.toDomain()
        val info = """{"id":"sh_1","status":"running","command":"sleep 1","cwd":"/repo/sub","shell":"/bin/sh","file":"/tmp/o",""" +
            """"metadata":{"sessionID":"ses_1"},"time":{"started":1}}"""

        assertEquals(ServerEvent.ShellsChanged("/repo"), event("shell.created", """{"info":$info}"""))
        assertEquals(ServerEvent.ShellsChanged("/repo"), event("shell.exited", """{"id":"sh_1","status":"exited","exit":0}"""))
        assertEquals(ServerEvent.ShellsChanged("/repo"), event("shell.deleted", """{"id":"sh_1"}"""))
        assertEquals(ServerEvent.ShellsChanged(null), event("shell.deleted", """{"id":"sh_1"}""", location = ""))
    }

    @Test
    fun `a move announces the same session and its new checkout`() {
        val payload = """{"id":"evt_3","created":1,"type":"session.moved","durable":{"aggregateID":"ses_1","seq":1,"version":1},""" +
            """"data":{"sessionID":"ses_1","location":{"directory":"/trees/feature"},"projectID":"project"}}"""
        assertEquals(
            ServerEvent.SessionChanged("ses_1", relocation = ServerEvent.SessionLocation("/trees/feature", "project"), at = 1),
            decodeEvent(payload)?.toDomain(),
        )
    }

    @Test
    fun `a viewed event carries the idle transition a client reported`() {
        val payload = """{"id":"evt_4","created":1,"type":"session.viewed","durable":{"aggregateID":"ses_1","seq":0,"version":1},""" +
            """"data":{"sessionID":"ses_1","idle":1791910789786}}"""
        assertEquals(ServerEvent.Viewed("ses_1", 1791910789786), decodeEvent(payload)?.toDomain())
    }

    @Test
    fun `maps the session subset and drops the rest`() {
        val events = Fixtures.events().mapNotNull { it.toDomain() }

        assertEquals(ServerEvent.Connected, events.first())
        assertEquals(
            ServerEvent.SessionChanged(sessionId, change = ServerEvent.SessionChange.Created(parentId = null), at = 1791910781843),
            events[1],
        )
        // The stored idle message reuses the event id (evt_ -> msg_).
        assertEquals(
            ServerEvent.ExecutionEnded(sessionId, SessionOutcome.Succeeded, "msg_13634c29a001sUSC1CxpcTg4ER", 1791910789786),
            events.last(),
        )
        assertTrue(events.contains(ServerEvent.McpsChanged))
        // The commands the tools ran name their project; everything else is about the session.
        assertEquals(setOf(ServerEvent.ShellsChanged("/home/user/project")), events.filterIsInstance<ServerEvent.ShellsChanged>().toSet())
        assertTrue(
            events.drop(1).filterNot { it == ServerEvent.McpsChanged || it is ServerEvent.ShellsChanged }
                .all { it is ServerEvent.SessionScoped && it.sessionId == sessionId },
        )

        val enqueued = events.filterIsInstance<ServerEvent.InboxEnqueued>().single()
        assertEquals("msg_13634b644001FZJ7cqjGjVVWUe", enqueued.inboxId)
        assertTrue(enqueued.text.startsWith("Read the file a.txt"))

        val called = events.filterIsInstance<ServerEvent.ToolCalled>().map { it.input }
        assertEquals(listOf("""{"path":"a.txt"}""", """{"command":"echo probe-ok"}"""), called)

        val ended = events.filterIsInstance<ServerEvent.StepEnded>().last()
        assertEquals("stop", ended.finish)
        assertEquals(1791910789784, ended.at)
        assertEquals(152L, ended.tokens.output)
        assertEquals(1791910789782, events.filterIsInstance<ServerEvent.StepStreamed>().last().at)
    }

    @Test
    fun `replaying the stream rebuilds the stored transcript`() {
        val live = Fixtures.events()
            .mapNotNull { it.toDomain() as? ServerEvent.SessionScoped }
            .fold(emptyList<Message>(), TranscriptReducer::reduce)
        val stored = Fixtures.decode<SessionMessagesResponse>("session_messages.json").data.mapNotNull { it.toDomain() }

        assertEquals(stored.map { it.id }, live.map { it.id })
        val user = live[0] as Message.User
        assertFalse(user.pending)
        assertEquals((stored[0] as Message.User).text, user.text)

        // The live idle marker matches the stored one, so turn boundaries agree.
        assertEquals(stored.last(), live.last())

        val steps = live.filterIsInstance<Message.Assistant>()
        assertTrue(steps.none { it.isStreaming })
        assertEquals(
            stored.filterIsInstance<Message.Assistant>().map { it.parts.map(Part::key) },
            steps.map { it.parts.map(Part::key) },
        )

        val parts = steps.flatMap { it.parts }
        assertEquals(
            listOf("reasoning", "tool:read", "tool:shell", "reasoning", "text"),
            parts.map { if (it is Part.Tool) "tool:${it.name}" else it.key.substringBefore('-') },
        )
        assertTrue(parts.none { (it is Part.Reasoning && it.streaming) || (it is Part.Text && it.streaming) })

        val tools = parts.filterIsInstance<Part.Tool>()
        assertTrue(tools.all { it.status == ToolStatus.Completed })
        assertEquals(listOf("Read file a.txt, lines 1-1\n1: hello", "probe-ok\n"), tools.map { it.output })
        assertEquals("sh_13634bce7001rRCsnxY0W7OlZ9", tools[1].metadata["shellID"])

        assertEquals(answer, (parts.last() as Part.Text).text)
        assertEquals("stop", steps.last().finish)
    }
}
