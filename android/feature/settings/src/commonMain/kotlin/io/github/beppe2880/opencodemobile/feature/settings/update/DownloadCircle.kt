package io.github.beppe2880.opencodemobile.feature.settings.update

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberReducedMotion
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A circle that fills from the bottom like a liquid as [fraction] goes from 0 to 1, with a
 * moving wave on top (a flat surface with reduced motion). With [percent] the level as a
 * percentage sits in the middle, following the liquid rather than [fraction] so the two always
 * agree, and turns [contentColor] where the liquid covers it; [icon] replaces it once done.
 * Purely visual: the caller gives the semantics.
 */
@Composable
internal fun DownloadCircle(
    fraction: Float,
    fillColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    percent: Boolean = false,
    icon: ImageVector? = null,
) {
    val c = OcTheme.colors
    val reduced = rememberReducedMotion()
    val level by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(350), label = "level")
    val phase = if (reduced) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "wave")
        transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "phase").value
    }
    val measurer = rememberTextMeasurer()
    val style = OcTheme.mono.code.copy(fontSize = 24.sp, fontWeight = FontWeight.Medium)
    val label = if (percent) "${(level * 100).roundToInt()}%" else null
    val text = remember(label, measurer, style) { label?.let { measurer.measure(it, TextStyle.Default.merge(style)) } }
    Box(modifier.size(CircleSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(CircleSize)) {
            val ring = 1.5.dp.toPx()
            val radius = size.minDimension / 2 - 4.dp.toPx() - ring
            val center = Offset(size.width / 2, size.height / 2)
            drawCircle(c.borderBase, radius = size.minDimension / 2 - ring / 2, style = Stroke(ring))
            val inside = Path().apply { addOval(Rect(center, radius)) }
            clipPath(inside) {
                drawCircle(c.layer01, radius, center)
                val textAt = text?.let { Offset(center.x - it.size.width / 2f, center.y - it.size.height / 2f) }
                if (text != null && textAt != null) drawText(text, color = c.textBase, topLeft = textAt)
                // Fully empty or full: no wave peeking over the edge.
                if (level > 0f) {
                    val top = center.y + radius - level * 2 * radius
                    val amplitude = if (level >= 1f || reduced) 0f else 5.dp.toPx()
                    drawPath(wave(top - 3.dp.toPx(), amplitude * 0.6f, -phase * 0.6f, radius), fillColor.copy(alpha = 0.4f))
                    val front = wave(top, amplitude, phase, radius)
                    drawPath(front, fillColor)
                    if (text != null && textAt != null) clipPath(front) { drawText(text, color = contentColor, topLeft = textAt) }
                }
            }
        }
        if (icon != null) Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(44.dp))
    }
}

/** The liquid below a sine wave at [top]: one wavelength is [radius], shifted by [phase] of it. */
private fun DrawScope.wave(top: Float, amplitude: Float, phase: Float, radius: Float): Path = Path().apply {
    val length = radius
    val step = 4.dp.toPx()
    moveTo(0f, size.height)
    var x = 0f
    while (x <= size.width + step) {
        lineTo(x, top + amplitude * sin(2 * PI * (x / length + phase)).toFloat())
        x += step
    }
    lineTo(size.width, size.height)
    close()
}

private val CircleSize = 160.dp
