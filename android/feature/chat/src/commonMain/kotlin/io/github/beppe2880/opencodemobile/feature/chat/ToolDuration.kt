package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import io.github.beppe2880.opencodemobile.core.ui.text.formatDuration
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme

/** Server clock minus device clock ([ChatState.clockOffsetMs]), for the live times of transcript rows. */
internal val LocalClockOffset = compositionLocalOf { 0L }

private val Part.Tool.ticking: Boolean
    get() = completedAt == null && (status == ToolStatus.Running || status == ToolStatus.Streaming)

/**
 * How long [tool] took or, while it runs, has taken so far. Counted from the call, so waiting for a
 * permission is included. Null when the server gave no times.
 */
internal fun toolDurationMs(tool: Part.Tool, deviceNow: Long, offsetMs: Long): Long? {
    val start = tool.startedAt ?: return null
    val end = tool.completedAt
    return when {
        end != null -> (end - start).coerceAtLeast(0)
        tool.ticking -> elapsedMs(start, deviceNow, offsetMs)
        else -> null
    }
}

/** `12s`, `1m 05s`, `1h 02m`: always two digits after the first unit, so a live time does not jump. */
internal fun formatToolDuration(millis: Long, live: Boolean): String {
    if (millis < 1_000) return if (live) "0s" else formatDuration(millis)
    val seconds = millis / 1_000
    val minutes = seconds / 60
    fun two(value: Long) = value.toString().padStart(2, '0')
    return when {
        seconds < 60 -> "${seconds}s"
        minutes < 60 -> "${minutes}m ${two(seconds % 60)}s"
        else -> "${minutes / 60}h ${two(minutes % 60)}m"
    }
}

/** The time of [tool] in its row: ticks every second while it runs, then stays. */
@Composable
internal fun ToolDuration(tool: Part.Tool) {
    val live = tool.ticking
    val now = if (live) rememberNow() else 0L
    val duration = toolDurationMs(tool, now, LocalClockOffset.current) ?: return
    Text(
        formatToolDuration(duration, live),
        style = OcTheme.mono.codeSmall,
        color = OcTheme.colors.textMuted,
        maxLines = 1,
        modifier = Modifier.testTag("chat_tool_duration_${tool.callId}"),
    )
}
