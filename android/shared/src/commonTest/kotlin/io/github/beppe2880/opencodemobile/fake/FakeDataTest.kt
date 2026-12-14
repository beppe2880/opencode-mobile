package io.github.beppe2880.opencodemobile.fake

import io.github.beppe2880.opencodemobile.core.domain.IntegrationRepository
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FakeDataTest {
    @Test
    fun `a new demo restores sample data without retaining edits`() = runTest {
        val first = FakeSessions(FakeStore(), FakeEvents())
        val sample = first.list(null, null, 100).getOrThrow().first()
        first.rename(sample.id, "Changed in demo").getOrThrow()
        first.delete(sample.id).getOrThrow()

        val fresh = FakeSessions(FakeStore(), FakeEvents())
        assertEquals(sample.title, fresh.get(sample.id).getOrThrow().title)
    }

    @Test
    fun `a prompt produces a scripted transcript without a server`() = runTest {
        val store = FakeStore()
        val events = FakeEvents()
        val sessions = FakeSessions(store, events)
        val chat = FakeChat(store, events, backgroundScope)
        val session = sessions.create("/demo", "build", null).getOrThrow()
        chat.prompt(session.id, "Hello demo", PromptDelivery.Steer, emptyList()).getOrThrow()
        // Reading after virtual time advances also verifies the completed reply was stored.
        testScheduler.advanceTimeBy(15_000)
        val messages = chat.messages(session.id).getOrThrow()
        assertTrue(messages.any { it is Message.User && it.text == "Hello demo" })
        val reply = messages.filterIsInstance<Message.Assistant>().flatMap { it.parts }.filterIsInstance<Part.Text>().joinToString { it.text }
        assertTrue("This is the demo" in reply)
        assertFalse("fake" in reply.lowercase())
        assertFalse(session.id in store.running)
    }

    @Test
    fun `the long chat of the demo gets its history and then a streamed answer of the size asked`() = runTest {
        val store = FakeStore()
        val events = FakeEvents()
        val chat = FakeChat(store, events, backgroundScope)
        val session = FakeSessions(store, events).create("/demo", "build", null).getOrThrow()

        chat.prompt(session.id, "demo:long 3 40", PromptDelivery.Steer, emptyList()).getOrThrow()

        // The history is there at once: three turns of a prompt, four steps and an idle marker.
        val history = chat.messages(session.id).getOrThrow()
        assertEquals(3 * 6 + 1, history.size)
        assertEquals(3, history.count { it is Message.Idle })
        assertTrue(session.id in store.running)

        testScheduler.advanceTimeBy(LongChatDemo.START_DELAY_MS + 40 * LongChatDemo.PIECE_MS + 1_000)
        val answer = (chat.messages(session.id).getOrThrow().last() as Message.Assistant).parts.single() as Part.Text
        assertEquals(40 * 8, answer.text.length)
        assertFalse(answer.streaming)
        assertFalse(session.id in store.running)
        // Ordinary prompts are not scripts.
        assertEquals(null, LongChatDemo.parse("demo:long many"))
        assertEquals(null, LongChatDemo.parse("tell me about demo:long 3 40"))
    }

    @Test
    fun `every chat resolves the provider integrations of the demo`() = runTest {
        val koin = koinApplication { modules(fakeDataModule) }.koin
        assertTrue(koin.get<IntegrationRepository>().listKeys("demo", "/demo").getOrThrow().isEmpty())
    }
}
