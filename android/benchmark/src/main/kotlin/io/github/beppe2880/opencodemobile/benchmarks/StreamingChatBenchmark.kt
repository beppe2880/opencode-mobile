package io.github.beppe2880.opencodemobile.benchmarks

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * An answer streamed into a chat: [PIECES] pieces of eight characters, one every 16 ms, after
 * a conversation of closed turns (the demo's `demo:long`, see `LongChatDemo` in `:shared`). The
 * long chat has 166 turns, 998 messages; the short one is the control, where the length of the
 * conversation cannot matter.
 *
 * The stream is the same amount of work every time, so the sums of [StreamingWorkMetric]
 * compare between builds on one device; frame timings are relative, as on any emulator.
 */
@OptIn(ExperimentalMetricApi::class)
@RunWith(AndroidJUnit4::class)
class StreamingChatBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun streamIntoLongChat() = stream(turns = 166)

    @Test
    fun streamIntoShortChat() = stream(turns = 0)

    private fun stream(turns: Int) = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric(), StreamingWorkMetric()),
        // Compiled ahead: the stream is too short for the JIT to settle within one run.
        compilationMode = CompilationMode.Full(),
        iterations = 5,
        setupBlock = {
            restartDemo()
            openIdleChat()
            sendPrompt("demo:long $turns $PIECES")
            // The history loads and settles; the answer starts 8 s after the prompt.
            Thread.sleep(HISTORY_MS)
        },
    ) {
        // Covers the whole answer with room to spare: a still chat adds nothing to the sums.
        Thread.sleep(STREAM_MS)
    }

    private companion object {
        const val PIECES = 600
        const val HISTORY_MS = 2_500L
        const val STREAM_MS = 24_000L
    }
}
