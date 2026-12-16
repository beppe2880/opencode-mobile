package io.github.beppe2880.opencodemobile.feature.chat.imageeditor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws the edited image in pixels of the saved image (see [EditorGeometry.output]), from the
 * origin: the source turned and cropped, then every mark in order, then [pending] (the mark
 * being drawn). The caller places and scales it.
 */
internal fun DrawScope.drawEdited(
    image: ImageBitmap,
    document: EditorDocument,
    geometry: EditorGeometry,
    textMeasurer: TextMeasurer,
    firstMarker: Int,
    pending: EditorMark? = null,
) {
    clipRect(0f, 0f, geometry.output.width, geometry.output.height) {
        inSource(geometry) {
            drawImage(
                image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(image.width, image.height),
                dstSize = IntSize(geometry.source.width.roundToInt(), geometry.source.height.roundToInt()),
                filterQuality = FilterQuality.High,
            )
        }
        var number = firstMarker
        for (mark in document.marks) {
            drawMark(mark, geometry, textMeasurer, if (mark is EditorMark.Marker) number++ else 0)
        }
        pending?.let { drawMark(it, geometry, textMeasurer, number) }
    }
}

/** Runs [block] with source pixel coordinates. */
private inline fun DrawScope.inSource(geometry: EditorGeometry, crossinline block: DrawScope.() -> Unit) {
    val source = geometry.source
    withTransform({
        translate(-geometry.cropPixels.left, -geometry.cropPixels.top)
        when (geometry.turns) {
            1 -> translate(source.height, 0f)
            2 -> translate(source.width, source.height)
            3 -> translate(0f, source.width)
        }
        if (geometry.turns != 0) rotate(90f * geometry.turns, pivot = Offset.Zero)
    }) { block() }
}

private fun DrawScope.drawMark(mark: EditorMark, geometry: EditorGeometry, textMeasurer: TextMeasurer, number: Int) {
    when (mark) {
        is EditorMark.Stroke -> inSource(geometry) {
            val points = mark.points
            if (points.size == 1) {
                drawCircle(mark.color, mark.width / 2, points[0])
            } else {
                drawPath(smoothPath(points), mark.color, style = Stroke(mark.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        is EditorMark.Arrow -> inSource(geometry) { drawArrow(mark) }
        is EditorMark.Shape -> inSource(geometry) {
            val rect = spanned(mark.start, mark.end)
            val stroke = Stroke(mark.width, join = StrokeJoin.Round)
            if (mark.oval) drawOval(mark.color, rect.topLeft, rect.size, style = stroke) else drawRect(mark.color, rect.topLeft, rect.size, style = stroke)
        }
        is EditorMark.Redaction -> inSource(geometry) {
            val rect = spanned(mark.start, mark.end)
            drawRect(Color.Black, rect.topLeft, rect.size)
        }
        is EditorMark.Label -> drawLabel(mark, geometry, textMeasurer)
        is EditorMark.Marker -> drawMarker(mark, geometry, textMeasurer, number)
    }
}

private fun smoothPath(points: List<Offset>) = Path().apply {
    moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size - 1) {
        val mid = (points[i] + points[i + 1]) / 2f
        quadraticTo(points[i].x, points[i].y, mid.x, mid.y)
    }
    lineTo(points.last().x, points.last().y)
}

private fun DrawScope.drawArrow(arrow: EditorMark.Arrow) {
    val stroke = Stroke(arrow.width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val angle = atan2(arrow.end.y - arrow.start.y, arrow.end.x - arrow.start.x)
    val length = hypot(arrow.end.x - arrow.start.x, arrow.end.y - arrow.start.y)
    val head = minOf(arrow.width * 4f + 8f, length * 0.6f)
    val path = Path().apply {
        moveTo(arrow.start.x, arrow.start.y)
        lineTo(arrow.end.x, arrow.end.y)
        for (side in listOf(-1, 1)) {
            val a = angle + side * ARROW_HEAD_ANGLE
            moveTo(arrow.end.x, arrow.end.y)
            lineTo(arrow.end.x - head * cos(a), arrow.end.y - head * sin(a))
        }
    }
    drawPath(path, arrow.color, style = stroke)
}

/** Text or numbers in front of [color]: dark on light colors, white otherwise. */
internal fun contrastOn(color: Color): Color = if (color.luminance() > 0.5f) Color.Black else Color.White

private fun DrawScope.drawLabel(label: EditorMark.Label, geometry: EditorGeometry, textMeasurer: TextMeasurer) {
    val at = geometry.toOutput(label.anchor)
    // Wraps at the right edge, or at a third of the image when the text starts closer to it.
    val maxWidth = max(geometry.output.width - at.x, geometry.output.width / 3).roundToInt().coerceAtLeast(1)
    val layout = textMeasurer.measure(
        label.text,
        TextStyle(fontSize = label.size.toSp(), fontWeight = FontWeight.SemiBold, lineHeight = (label.size * 1.2f).toSp()),
        constraints = Constraints(maxWidth = maxWidth),
    )
    // Kept whole inside the picture, even when placed near an edge.
    val topLeft = Offset(
        at.x.coerceIn(0f, max(0f, geometry.output.width - layout.size.width)),
        (at.y - layout.size.height / 2f).coerceIn(0f, max(0f, geometry.output.height - layout.size.height)),
    )
    // An outline in the contrasting color keeps the text legible on any background. Fill is
    // explicit: the text paint would otherwise keep the stroke style of the outline.
    drawText(layout, contrastOn(label.color), topLeft, drawStyle = Stroke(label.size / 7f, join = StrokeJoin.Round))
    drawText(layout, label.color, topLeft, drawStyle = Fill)
}

private fun DrawScope.drawMarker(marker: EditorMark.Marker, geometry: EditorGeometry, textMeasurer: TextMeasurer, number: Int) {
    val center = geometry.toOutput(marker.anchor)
    val r = marker.radius
    drawCircle(contrastOn(marker.color), r * 1.12f, center)
    drawCircle(marker.color, r, center)
    val layout = textMeasurer.measure(
        number.toString(),
        TextStyle(fontSize = (r * if (number > 9) 0.95f else 1.15f).toSp(), fontWeight = FontWeight.Bold),
    )
    drawText(layout, contrastOn(marker.color), center - Offset(layout.size.width / 2f, layout.size.height / 2f), drawStyle = Fill)
}

/**
 * The saved image: the edits drawn into a new bitmap, its longer side at most [maxSide]. Only
 * pixels are copied, so nothing of the original file (such as its metadata) carries over.
 */
internal fun flattenEdited(
    image: ImageBitmap,
    document: EditorDocument,
    textMeasurer: TextMeasurer,
    firstMarker: Int,
    maxSide: Int,
): ImageBitmap {
    val geometry = EditorGeometry.of(Size(image.width.toFloat(), image.height.toFloat()), document)
    val scale = minOf(1f, maxSide / max(geometry.output.width, geometry.output.height))
    val width = (geometry.output.width * scale).roundToInt().coerceAtLeast(1)
    val height = (geometry.output.height * scale).roundToInt().coerceAtLeast(1)
    val bitmap = ImageBitmap(width, height)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(width.toFloat(), height.toFloat())) {
        drawRect(Color.White)
        withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
            drawEdited(image, document, geometry, textMeasurer, firstMarker)
        }
    }
    return bitmap
}

private const val ARROW_HEAD_ANGLE = 0.5f
