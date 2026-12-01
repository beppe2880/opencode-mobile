package com.selios.reend.foundation.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Hash determinista 0..1 para el grano de [reEndNoiseOverlay]. */
internal fun reEndNoise01(seed: Int, index: Int): Float {
    var x = (index + 1) * 0x9E3779B1.toInt() xor (seed * 0x85EBCA77.toInt())
    x = x xor (x ushr 16)
    x *= 0x7FEB352D
    x = x xor (x ushr 15)
    x *= 0x846CA68B.toInt()
    x = x xor (x ushr 16)
    return (abs(x) % 10_000) / 10_000f
}

/**
 * `.scanline-overlay`: bandas horizontales de 2 dp cada 4 dp.
 *
 * En dark usa blanco al 1.5 %; en light, negro al 4 %. Se dibuja detrás del
 * contenido, por lo que no captura gestos.
 */
@Composable
fun Modifier.reEndScanlines(
    color: Color = Color.Unspecified,
    spacing: Dp = 4.dp,
    thickness: Dp = 2.dp,
): Modifier {
    val resolved = if (color == Color.Unspecified) {
        val c = ReEndTheme.colors
        if (c.isDark) Color.White.copy(alpha = 0.015f) else Color.Black.copy(alpha = 0.04f)
    } else {
        color
    }
    return drawBehind {
        val step = spacing.toPx().coerceAtLeast(1f)
        val band = thickness.toPx().coerceAtLeast(0.5f)
        var y = 0f
        while (y < size.height) {
            drawRect(color = resolved, topLeft = Offset(0f, y), size = Size(size.width, band))
            y += step
        }
    }
}

/**
 * `.bg-noise-overlay`: grano determinista (sin SVG) al 2.5 % por defecto.
 *
 * [cellSize] controla la densidad; [seed] permite variar el patrón sin cambiar
 * el resultado entre frames.
 */
@Composable
fun Modifier.reEndNoiseOverlay(
    color: Color = Color.Unspecified,
    seed: Int = 0,
    cellSize: Dp = 3.dp,
    alpha: Float = 0.025f,
): Modifier {
    val resolved = if (color == Color.Unspecified) ReEndTheme.colors.foreground else color
    return drawBehind {
        val step = cellSize.toPx().coerceAtLeast(1f)
        var index = 0
        var y = 0f
        while (y < size.height) {
            var x = 0f
            while (x < size.width) {
                val n = reEndNoise01(seed, index++)
                if (n > 0.55f) {
                    drawRect(
                        color = resolved.copy(alpha = alpha * (0.4f + n * 0.6f)),
                        topLeft = Offset(x, y),
                        size = Size(1f, 1f),
                    )
                }
                x += step
            }
            y += step
        }
    }
}
