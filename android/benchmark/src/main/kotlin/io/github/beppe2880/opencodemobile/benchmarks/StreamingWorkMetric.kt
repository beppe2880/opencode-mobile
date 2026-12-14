package io.github.beppe2880.opencodemobile.benchmarks

import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.TraceMetric
import androidx.benchmark.traceprocessor.TraceProcessor

/**
 * What a streamed answer costs the app over the measured window: CPU time of the main thread
 * and of all threads, frames produced, and the garbage collections it caused. The stream has a
 * fixed number of pieces, so these are sums over a fixed amount of work: divide by the pieces
 * for the cost of one. The collections stand for the memory allocated, which a trace of a
 * non-debuggable app does not count directly.
 */
@OptIn(ExperimentalMetricApi::class)
class StreamingWorkMetric : TraceMetric() {
    override fun getMeasurements(captureInfo: CaptureInfo, traceSession: TraceProcessor.Session): List<Measurement> {
        val process = captureInfo.targetPackageName
        val mainNs = traceSession.query(
            """
            SELECT IFNULL(SUM(sched.dur), 0) AS ns FROM sched
            JOIN thread USING (utid)
            JOIN process USING (upid)
            WHERE process.name = '$process' AND thread.is_main_thread = 1
            """.trimIndent(),
        ).first().long("ns")
        val cpuNs = traceSession.query(
            """
            SELECT IFNULL(SUM(sched.dur), 0) AS ns FROM sched
            JOIN thread USING (utid)
            JOIN process USING (upid)
            WHERE process.name = '$process'
            """.trimIndent(),
        ).first().long("ns")
        val frames = traceSession.query(
            """
            SELECT COUNT(*) AS n FROM slice
            JOIN thread_track ON slice.track_id = thread_track.id
            JOIN thread USING (utid)
            JOIN process USING (upid)
            WHERE process.name = '$process' AND slice.name LIKE 'Choreographer#doFrame%'
            """.trimIndent(),
        ).first().long("n")
        // The collector's own thread: one top-level slice per collection.
        val gc = traceSession.query(
            """
            SELECT COUNT(*) AS n, IFNULL(SUM(slice.dur), 0) AS ns FROM slice
            JOIN thread_track ON slice.track_id = thread_track.id
            JOIN thread USING (utid)
            JOIN process USING (upid)
            WHERE process.name = '$process' AND thread.name = 'HeapTaskDaemon' AND slice.depth = 0
            """.trimIndent(),
        ).first()
        return listOf(
            Measurement("streamMainThreadCpuMs", mainNs / 1_000_000.0),
            Measurement("streamCpuMs", cpuNs / 1_000_000.0),
            Measurement("streamFrameCount", frames.toDouble()),
            Measurement("streamGcCount", gc.long("n").toDouble()),
            Measurement("streamGcMs", gc.long("ns") / 1_000_000.0),
        )
    }
}
