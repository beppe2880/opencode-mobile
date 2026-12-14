package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.TranscriptReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The experiment of issue #382 on the desktop JVM: bytes allocated to build the rows for one
 * streamed delta of eight characters, after 10, 50 and 166 closed turns, with both groupings
 * on. Row construction only: the reducer, Compose and rendering are left out. Allocated bytes
 * compare between machines; every delta is also checked against the full build.
 */
class ChatItemsAllocationTest {
    private val label: (ModelRef) -> ModelLabel = { ModelLabel("Claude Haiku", "Anthropic") }

    /** Bytes the current thread allocated so far; read by reflection, as Android's class path has no `java.lang.management`. */
    private val allocated: () -> Long = run {
        val bean = Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null)
        val method = Class.forName("com.sun.management.ThreadMXBean").getMethod("getThreadAllocatedBytes", Long::class.javaPrimitiveType)
        val thread = Thread.currentThread().id
        return@run { method.invoke(bean, thread) as Long }
    }

    private fun median(values: List<Long>) = values.sorted()[values.size / 2]

    /** Median bytes per delta of the full build and of the memo, over [MEASURED] deltas after [WARM_UPS]. */
    private fun measure(turns: Int): Pair<Long, Long> {
        val message = TranscriptFixture.id(turns + 1, 1)
        var messages: List<Message> = TranscriptFixture.closedTurns(turns) + Message.User(TranscriptFixture.id(turns + 1, 0), 0, "go")
        messages = TranscriptReducer.reduce(messages, ServerEvent.StepStarted(TranscriptFixture.SESSION, message, "build", TranscriptFixture.model, 1))
        messages = TranscriptReducer.reduce(messages, ServerEvent.TextStarted(TranscriptFixture.SESSION, message, 0))
        val delta = ServerEvent.TextDelta(TranscriptFixture.SESSION, message, 0, "12345678")
        val memo = ChatItemsMemo()
        memo.build(messages, true, true, label, null, groupActivity = true, groupThoughts = true)
        val full = ArrayList<Long>()
        val kept = ArrayList<Long>()
        repeat(WARM_UPS + MEASURED) { index ->
            messages = TranscriptReducer.reduce(messages, delta)
            var before = allocated()
            val expected = ChatItemsBuilder.build(messages, true, true, label, groupActivity = true, groupThoughts = true)
            val fullBytes = allocated() - before
            before = allocated()
            val actual = memo.build(messages, true, true, label, null, groupActivity = true, groupThoughts = true)
            val keptBytes = allocated() - before
            assertEquals(expected, actual)
            assertEquals(turns * 6, memo.reusedMessages)
            if (index >= WARM_UPS) {
                full += fullBytes
                kept += keptBytes
            }
        }
        return median(full) to median(kept)
    }

    @Test
    fun `a delta allocates for the open turn and not for the whole conversation`() {
        println("row construction per streamed delta, median allocated bytes (desktop JVM, $WARM_UPS warm-ups, $MEASURED deltas)")
        println("  loaded messages | full row build | completed rows reused")
        val results = listOf(10, 50, 166).map { turns ->
            val (full, kept) = measure(turns)
            println("  ${(turns * 6 + 2).toString().padStart(15)} | ${"%,d B".format(full).padStart(14)} | ${"%,d B".format(kept).padStart(12)}")
            Triple(turns, full, kept)
        }
        // The full build grows with the conversation; keeping the closed turns costs a list of row references.
        val (_, fullLong, keptLong) = results.last()
        assertTrue("kept $keptLong B, full $fullLong B", keptLong * 20 < fullLong)
    }

    private companion object {
        const val WARM_UPS = 50
        const val MEASURED = 400
    }
}
