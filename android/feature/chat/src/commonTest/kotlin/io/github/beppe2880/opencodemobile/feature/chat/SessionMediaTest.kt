package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaItem
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaOrigin
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaRef
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaType
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionMediaTest {

    private fun tool(callId: String) = Part.Tool(callId, "read", ToolStatus.Completed, "{}")

    private val items = ChatItemsBuilder.build(
        listOf(
            Message.User("msg_1", 1, "look"),
            Message.Assistant("msg_2", 2, "build", ModelRef("m", "p"), listOf(tool("call_1"), Part.Text(0, "done"), tool("call_2")), completedAt = 3),
            Message.Assistant("msg_3", 4, "build", ModelRef("m", "p"), listOf(tool("call_1")), completedAt = 5),
        ),
        running = false,
        showReasoning = true,
        modelLabel = { ModelLabel("m", "p") },
    )

    @Test
    fun showInChatFindsThePromptTheToolGroupOfTheCallOrTheFirstRowOfTheMessage() {
        assertEquals("msg_1", sourceRow(items, "msg_1", null))
        assertEquals("tools-msg_2/call_2", sourceRow(items, "msg_2", "call_2"))
        // Call ids repeat across messages: the group holding the asked message's (it spans both steps).
        assertEquals("tools-msg_2/call_2", sourceRow(items, "msg_3", "call_1"))
        assertEquals("msg_2/text-0", sourceRow(items, "msg_2", null))
        assertNull(sourceRow(items, "msg_9", null))
    }

    @Test
    fun showInChatFindsAToolGroupInsideAnActivityRow() {
        val grouped = ChatItemsBuilder.build(
            listOf(
                Message.User("msg_1", 1, "look"),
                Message.Assistant(
                    "msg_2", 2, "build", ModelRef("m", "p"),
                    listOf(tool("call_1"), Part.Reasoning(0, "hmm"), tool("call_2")),
                    completedAt = 3,
                ),
            ),
            running = false,
            showReasoning = true,
            modelLabel = { ModelLabel("m", "p") },
            groupActivity = true,
        )
        val activity = grouped.single { it is ChatItem.Activity }
        assertEquals(activity.key, sourceRow(grouped, "msg_2", "call_2"))
    }

    @Test
    fun exportedNamesAreSafeAndKeepOrGainAnExtension() {
        assertEquals("report.pdf", mediaFileName("/srv/docs/report.pdf", "application/pdf"))
        assertEquals("clip.mp4", mediaFileName("clip", "video/mp4"))
        assertEquals("photo.jpg", mediaFileName("photo", "image/jpeg"))
        assertEquals("a_b_c.png", mediaFileName("a:b*c.png", "image/png"))
        assertEquals("file", mediaFileName("///", ""))
    }

    @Test
    fun inlineContentDecodesBase64AndPlainPayloads() {
        assertContentEquals(byteArrayOf(1, 2, 3), inlineMediaBytes("data:application/octet-stream;base64,AQID"))
        assertContentEquals("hi".encodeToByteArray(), inlineMediaBytes("data:text/plain,hi"))
    }

    @Test
    fun actionsFollowTheKindOfItem() {
        fun item(type: SessionMediaType, mime: String, ref: SessionMediaRef?) =
            SessionMediaItem("i", "m", type, SessionMediaOrigin.Tool, mime, "n", "k", 1, ref)

        assertEquals(
            listOf(MediaAction.View, MediaAction.Share, MediaAction.Save, MediaAction.Copy, MediaAction.ShowInChat),
            availableActions(item(SessionMediaType.Image, "image/png", SessionMediaRef.Prompt(0)), canCopyImage = true),
        )
        // An image the viewer cannot draw opens in another app.
        assertEquals(MediaAction.Open, availableActions(item(SessionMediaType.Image, "image/svg+xml", SessionMediaRef.ServerFile("/a.svg")), true).first())
        assertEquals(
            listOf(MediaAction.Open, MediaAction.CopyLink, MediaAction.Share, MediaAction.ShowInChat),
            availableActions(item(SessionMediaType.Link, "", SessionMediaRef.Web("https://x.example")), true),
        )
        // Nothing to read: only the way back to the message.
        assertEquals(listOf(MediaAction.ShowInChat), availableActions(item(SessionMediaType.Video, "video/mp4", null), true))
    }
}
