package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import kotlinx.coroutines.delay

/** A move of the transcript to the row [rowKey]; [seq] grows with every move, so the same row can be shown twice. */
data class TranscriptJump(val rowKey: String, val seq: Int)

/**
 * The key of the transcript row that shows message [messageId]: the tool group holding its call
 * [callId] when set, else its prompt, notice or shell row, its first answer, thought or error, a
 * tool group of the message, or its turn's footer. Null when the message has no row.
 */
internal fun sourceRow(items: List<ChatItem>, messageId: String, callId: String?): String? {
    fun inGroup(group: ChatItem.Tools, call: String?): Boolean =
        group.tools.indices.any { i -> group.owner(i) == messageId && (call == null || group.tools[i].callId == call) }

    fun holds(item: ChatItem, call: String?): Boolean = when (item) {
        is ChatItem.Tools -> inGroup(item, call)
        is ChatItem.Activity -> item.entries.any { it is ChatItem.Tools && inGroup(it, call) }
        else -> false
    }
    if (callId != null) items.firstOrNull { holds(it, callId) }?.let { return it.key }
    items.firstOrNull { it.key == messageId }?.let { return it.key }
    items.firstOrNull { it.key.startsWith("$messageId/") }?.let { return it.key }
    items.firstOrNull { holds(it, null) }?.let { return it.key }
    // A thought inside an activity row.
    items.firstOrNull { item -> item is ChatItem.Activity && item.entries.any { it.key.startsWith("$messageId/") } }?.let { return it.key }
    return items.firstOrNull { it.key == "footer-$messageId" }?.key
}

/**
 * Marks the row a jump [seq] landed on: a tinted, outlined frame a little outside its bounds
 * (the layout does not move) that fades in and out.
 */
@Composable
internal fun jumpMark(seq: Int, reducedMotion: Boolean): Modifier {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(seq) {
        alpha.snapTo(if (reducedMotion) 1f else 0f)
        if (!reducedMotion) alpha.animateTo(1f, tween(MARK_IN_MS))
        delay(MARK_HOLD_MS)
        if (reducedMotion) alpha.snapTo(0f) else alpha.animateTo(0f, tween(MARK_OUT_MS))
    }
    val c = OcTheme.colors
    return Modifier.drawBehind {
        val a = alpha.value
        if (a <= 0f) return@drawBehind
        val inset = 6.dp.toPx()
        val radius = CornerRadius(OcRadius.lg.toPx() + inset)
        val topLeft = Offset(-inset, -inset)
        val area = Size(size.width + inset * 2, size.height + inset * 2)
        drawRoundRect(c.textAccent.copy(alpha = 0.10f * a), topLeft, area, radius)
        drawRoundRect(c.borderFocus.copy(alpha = a), topLeft, area, radius, style = Stroke(1.5.dp.toPx()))
    }
}

private const val MARK_IN_MS = 180
private const val MARK_HOLD_MS = 1_200L
private const val MARK_OUT_MS = 700
