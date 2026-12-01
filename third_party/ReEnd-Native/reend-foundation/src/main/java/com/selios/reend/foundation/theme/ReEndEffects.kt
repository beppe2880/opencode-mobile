package com.selios.reend.foundation.theme

import android.graphics.BlurMaskFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Gradientes portados desde `--ef-gradient-*`. */
object ReEndGradients {
    /** `linear-gradient(135deg, #ffd429 0%, #ffa502 100%)` */
    val primary: Brush = Brush.linearGradient(
        colors = listOf(rgb(255, 212, 41), rgb(255, 165, 2)),
        start = Offset(0f, Float.POSITIVE_INFINITY),
        end = Offset(Float.POSITIVE_INFINITY, 0f),
    )

    /** `linear-gradient(180deg, rgba(10,10,10,0.9), rgba(10,10,10,0.4) 50%, rgba(10,10,10,0.95))` */
    val overlay: Brush = Brush.verticalGradient(
        colors = listOf(rgb(10, 10, 10, 0.9f), rgb(10, 10, 10, 0.4f), rgb(10, 10, 10, 0.95f)),
    )

    /** `linear-gradient(90deg, transparent, #ffd429 50%, transparent)` */
    val line: Brush = Brush.horizontalGradient(
        colors = listOf(Color.Transparent, rgb(255, 212, 41), Color.Transparent),
    )

    /** `linear-gradient(145deg, rgba(255,212,41,0.05), transparent 60%)` */
    val cardHover: Brush = Brush.linearGradient(
        colors = listOf(rgb(255, 212, 41, 0.05f), Color.Transparent),
        start = Offset(0f, Float.POSITIVE_INFINITY),
        end = Offset(Float.POSITIVE_INFINITY, 0f),
    )
}

/** Especificación de sombra (equivalente a `box-shadow`). */
data class ReEndShadowSpec(
    val color: Color,
    val offsetX: Dp = 0.dp,
    val offsetY: Dp = 0.dp,
    val blur: Dp = 0.dp,
    /** `box-shadow` spread: expande (`> 0`) o contrae (`< 0`) la forma antes de desenfocar. */
    val spread: Dp = 0.dp,
)

/** Sombras portadas desde `--shadow-*`. */
object ReEndShadows {
    fun sm(primary: Color) = ReEndShadowSpec(Color(0f, 0f, 0f, 0.3f), offsetY = 1.dp, blur = 2.dp)
    fun md(primary: Color) = ReEndShadowSpec(Color(0f, 0f, 0f, 0.4f), offsetY = 4.dp, blur = 6.dp)
    fun lg(primary: Color) = ReEndShadowSpec(
        Color(0f, 0f, 0f, 0.5f),
        offsetY = 10.dp,
        blur = 15.dp,
        spread = (-3).dp,
    )

    /** Segunda capa de `--shadow-lg` (`0 4px 6px -4px rgb(0 0 0 / 0.4)`). */
    fun lgSecondary(primary: Color) = ReEndShadowSpec(
        Color(0f, 0f, 0f, 0.4f),
        offsetY = 4.dp,
        blur = 6.dp,
        spread = (-4).dp,
    )

    fun glow(primary: Color) = ReEndShadowSpec(primary.copy(alpha = 0.2f), blur = 20.dp)
    fun accent(primary: Color) = ReEndShadowSpec(primary.copy(alpha = 0.35f), blur = 16.dp)

    /** `--shadow-glow-sm/md/lg` (sin offset, negro). */
    fun glowSm(primary: Color) = ReEndShadowSpec(Color(0f, 0f, 0f, 0.25f), blur = 6.dp)
    fun glowMd(primary: Color) = ReEndShadowSpec(Color(0f, 0f, 0f, 0.35f), blur = 12.dp)
    fun glowLg(primary: Color) = ReEndShadowSpec(Color(0f, 0f, 0f, 0.5f), blur = 24.dp)

    /** `hover:shadow-[0_16px_48px_rgba(0,0,0,0.5)]` (Card, Dropdown). */
    fun deep(primary: Color) = ReEndShadowSpec(
        Color(0f, 0f, 0f, 0.5f),
        offsetY = 16.dp,
        blur = 48.dp,
    )
}

/**
 * `box-shadow` real mediante `drawBehind` + [BlurMaskFilter] nativo.
 *
 * A diferencia de `graphicsLayer.shadowElevation` (que usa la elevación de RenderNode y
 * solo aproxima el color/tamaño), esto dibuja la silueta de [shape] con blur y spread,
 * igual que el `box-shadow` de CSS. Se dibuja **detrás** del contenido y antes de
 * cualquier `Modifier.clip`, por lo que el halo puede sobresalir de los límites.
 *
 * Requiere API 26+ (minSdk del proyecto) por `Paint.nativePaint`.
 *
 * @param spec color, offsets, blur y spread (todos en dp).
 * @param shape forma de la silueta; por defecto rectangular.
 */
fun Modifier.reEndBoxShadow(
    spec: ReEndShadowSpec,
    shape: Shape = RectangleShape,
): Modifier = drawBehind {
    if (spec.color.alpha <= 0f) return@drawBehind

    val spreadPx = spec.spread.toPx()
    val outline = shape.createOutline(
        Size(
            width = (size.width + spreadPx * 2f).coerceAtLeast(0.01f),
            height = (size.height + spreadPx * 2f).coerceAtLeast(0.01f),
        ),
        layoutDirection,
        this,
    )
    val path = Path().apply { addOutline(outline) }
    val blurPx = spec.blur.toPx().coerceAtLeast(0f)

    val paint = Paint().apply {
        color = spec.color
        isAntiAlias = true
    }
    // `asFrameworkPaint()` está deprecado; `nativePaint` es la extensión actual.
    val frameworkPaint = paint.nativePaint
    if (blurPx > 0f) {
        frameworkPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
    }

    drawIntoCanvas { canvas ->
        canvas.save()
        // El spread expande la forma; el translate la recoloca en el borde original.
        canvas.translate(spec.offsetX.toPx() - spreadPx, spec.offsetY.toPx() - spreadPx)
        canvas.nativeCanvas.drawPath(path.asAndroidPath(), frameworkPaint)
        canvas.restore()
    }
}

/** Dibuja un resplandor (glow) detrás del contenido, aproximando `--shadow-glow`. */
fun Modifier.reEndGlow(color: Color, radius: Dp = 12.dp): Modifier = drawBehind {
    drawGlow(color, radius)
}

internal fun DrawScope.drawGlow(color: Color, radius: Dp) {
    val r = radius.toPx()
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(color, color.copy(alpha = 0f)),
            center = Offset(size.width / 2f, size.height / 2f),
            radius = r,
        ),
    )
}

/** Decoración de fondo en rejilla (`--bg-grid-*`). */
fun Modifier.reEndGrid(
    gridSize: Dp = 60.dp,
    lineColor: Color = Color.White.copy(alpha = 0.03f),
): Modifier = drawBehind {
    val step = gridSize.toPx()
    var x = 0f
    while (x <= size.width) {
        drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}
