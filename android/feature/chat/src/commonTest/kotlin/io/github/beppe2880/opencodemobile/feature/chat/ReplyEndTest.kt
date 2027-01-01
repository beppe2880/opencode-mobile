package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import kotlin.test.Test
import kotlin.test.assertEquals

/** When room is kept for the sources of a reply, and which sources it ends with. */
class ReplyEndTest {
    private val links = "See [the guide](https://kotlinlang.org/docs/home.html)."
    private val prompt = Message.User("u1", 0, "Look it up")
    private val steered = Message.User("u2", 5_000, "Now run the tests")
    private val idle = Message.Idle("i1", 9_000, SessionOutcome.Succeeded)

    /** Without any idle marker every prompt would start a turn, as on older servers. */
    private val earlier = Message.Idle("i0", 0, SessionOutcome.Succeeded)
    private val command = Part.Tool("c1", "shell", ToolStatus.Running, """{"command":"test"}""")

    private fun reply(id: String, vararg parts: Part, completed: Long? = 4_000) =
        Message.Assistant(id, 1_000, "build", ModelRef("haiku", "anthropic"), parts.toList(), completedAt = completed)

    private fun chat(vararg messages: Message, running: Boolean = true) = ChatState(
        running = running,
        items = ChatItemsBuilder.build(listOf(earlier) + messages, running, showReasoning = true, modelLabel = { ModelLabel(it.id, it.providerId) }),
    )

    private fun sources(state: ChatState) = (state.items.last { it is ChatItem.Footer } as ChatItem.Footer).sources.map { it.site }

    @Test
    fun aReplyWithLinksBeingWrittenKeepsRoom() =
        assertEquals(ReplyEnd.Writing, chat(prompt, reply("a1", Part.Text(0, links, streaming = true), completed = null)).replyEnd())

    @Test
    fun toolsAfterATextWithLinksKeepNoRoom() {
        assertEquals(ReplyEnd.Other, chat(prompt, reply("a1", Part.Text(0, links), command, completed = null)).replyEnd())
        val done = command.copy(status = ToolStatus.Completed)
        assertEquals(ReplyEnd.Other, chat(prompt, reply("a1", Part.Text(0, links), done)).replyEnd())
    }

    @Test
    fun aPromptSentMeanwhileKeepsNoRoomForTheLinksBeforeIt() {
        val before = reply("a1", Part.Text(0, links))
        assertEquals(ReplyEnd.Other, chat(prompt, before, steered).replyEnd())
        assertEquals(ReplyEnd.Other, chat(prompt, before, steered, reply("a2", command, completed = null)).replyEnd())
        assertEquals(
            ReplyEnd.Other,
            chat(prompt, before, steered, reply("a2", Part.Text(0, "Running them.", streaming = true), completed = null)).replyEnd(),
        )
        // Still waiting under the reply being written.
        val writing = reply("a1", Part.Text(0, links, streaming = true), completed = null)
        assertEquals(ReplyEnd.Other, chat(prompt, writing, steered.copy(pending = true)).replyEnd())
    }

    @Test
    fun theEndOfAReplyHandsTheRoomToItsFooter() {
        val written = reply("a1", Part.Text(0, links))
        assertEquals(ReplyEnd.Written, chat(prompt, written).replyEnd())
        assertEquals(ReplyEnd.Closed, chat(prompt, written, idle, running = false).replyEnd())
        // The next prompt leaves the footer as it is.
        assertEquals(ReplyEnd.Closed, chat(prompt, written, idle, steered).replyEnd())
    }

    @Test
    fun withoutLinksOrWithTheListOffNoRoomIsKept() {
        assertEquals(ReplyEnd.Other, chat(prompt, reply("a1", Part.Text(0, "No links.", streaming = true), completed = null)).replyEnd())
        val writing = chat(prompt, reply("a1", Part.Text(0, links, streaming = true), completed = null))
        assertEquals(ReplyEnd.Other, writing.copy(sourcesHere = false).replyEnd())
    }

    @Test
    fun theSourcesAreThoseWrittenAfterTheLastPrompt() {
        val before = reply("a1", Part.Text(0, links))
        val other = reply("a2", Part.Text(0, "Passed, see https://ktor.io/docs/"))
        assertEquals(listOf("ktor.io"), sources(chat(prompt, before, steered, other, idle, running = false)))
        assertEquals(emptyList(), sources(chat(prompt, before, steered, reply("a2", Part.Text(0, "Passed.")), idle, running = false)))
        // Without a prompt in between, the whole turn counts.
        assertEquals(listOf("kotlinlang.org", "ktor.io"), sources(chat(prompt, before, other, idle, running = false)))
        // A prompt nothing answered yet takes no sources away.
        assertEquals(listOf("kotlinlang.org"), sources(chat(prompt, before, steered.copy(pending = true), idle, running = false)))
    }
}
