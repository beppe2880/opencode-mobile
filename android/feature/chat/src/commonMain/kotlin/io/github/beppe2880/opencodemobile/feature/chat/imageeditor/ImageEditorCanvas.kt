package io.github.beppe2880.opencodemobile.feature.chat.imageeditor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_canvas
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_fit
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The thickness of the chosen [EditorSize], in dp on screen whatever the zoom. */
internal enum class EditorSize(val line: Float, val text: Float, val marker: Float) {
    Small(line = 2f, text = 14f, marker = 10f),
    Medium(line = 4f, text = 20f, marker = 14f),
    Large(line = 8f, text = 30f, marker = 20f),
}

/** What the canvas reports; points are in source pixels. */
@Stable
internal class EditorCanvasActions(
    val onMark: (EditorMark) -> Unit,
    val onCrop: (Rect) -> Unit,
    /** A tap with the text tool, and the text size in source pixels. */
    val onTextAt: (Offset, Float) -> Unit,
    /** A tap with the marker tool away from the markers, and the marker radius in source pixels. */
    val onMarkerAt: (Offset, Float) -> Unit,
    val onEditMarker: (Int) -> Unit,
)

/** Which crop edges a drag moves; none of them moves the whole rectangle. */
private data class CropGrip(val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean) {
    val moves: Boolean get() = !left && !top && !right && !bottom
}

/**
 * The image with its edits, fitted to the space. One finger uses [tool]; two fingers zoom
 * (up to [MAX_ZOOM]) and pan. While cropping, the whole turned image shows with the crop on top.
 */
@Composable
internal fun EditorCanvas(
    image: ImageBitmap,
    document: EditorDocument,
    tool: EditorTool,
    color: Color,
    size: EditorSize,
    firstMarker: Int,
    textMeasurer: TextMeasurer,
    actions: EditorCanvasActions,
    modifier: Modifier = Modifier,
    /** A mark shown but not yet added, such as a marker while its instruction is written. */
    placed: EditorMark? = null,
) {
    val cropping = tool == EditorTool.Crop
    val source = remember(image) { Size(image.width.toFloat(), image.height.toFloat()) }
    val geometry = remember(source, document.turns, document.crop, cropping) { EditorGeometry.of(source, document, cropping) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    // Not keyed: the gesture handler below keeps these states for the canvas' whole life.
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    // A turn or a new crop changes the picture: it fits again.
    LaunchedEffect(geometry) {
        zoom = 1f
        pan = Offset.Zero
    }
    var pending by remember { mutableStateOf<EditorMark?>(null) }
    var cropDraft by remember { mutableStateOf<Rect?>(null) }
    val density = LocalDensity.current
    val margin = with(density) { OcSpacing.md.toPx() }
    val fit = if (viewport == IntSize.Zero) {
        1f
    } else {
        min((viewport.width - 2 * margin) / geometry.output.width, (viewport.height - 2 * margin) / geometry.output.height).coerceAtLeast(0.01f)
    }
    val scale = fit * zoom
    val origin = Offset((viewport.width - geometry.output.width * scale) / 2f, (viewport.height - geometry.output.height * scale) / 2f) + pan

    val currentDocument by rememberUpdatedState(document)
    val currentTool by rememberUpdatedState(tool)
    val currentColor by rememberUpdatedState(color)
    val currentSize by rememberUpdatedState(size)
    val currentGeometry by rememberUpdatedState(geometry)
    val currentScale by rememberUpdatedState(scale)
    val currentOrigin by rememberUpdatedState(origin)
    val currentFit by rememberUpdatedState(fit)
    val currentActions by rememberUpdatedState(actions)

    Box(modifier.onSizeChanged { viewport = it }) {
        val description = stringResource(Res.string.image_editor_canvas)
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = description }
                .testTag("image_editor_canvas")
                .pointerInput(Unit) {
                    val slop = viewConfiguration.touchSlop
                    val grab = 28.dp.toPx()
                    fun toSource(screen: Offset) = currentGeometry.toSource((screen - currentOrigin) / currentScale)
                    fun onImage(screen: Offset): Boolean {
                        val out = (screen - currentOrigin) / currentScale
                        return out.x in 0f..currentGeometry.output.width && out.y in 0f..currentGeometry.output.height
                    }
                    fun cropOnScreen(crop: Rect): Rect {
                        val oriented = currentGeometry.oriented
                        return Rect(
                            currentOrigin.x + crop.left * oriented.width * currentScale,
                            currentOrigin.y + crop.top * oriented.height * currentScale,
                            currentOrigin.x + crop.right * oriented.width * currentScale,
                            currentOrigin.y + crop.bottom * oriented.height * currentScale,
                        )
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val start = down.position
                        val tool = currentTool
                        val width = currentSize.line.dp.toPx() / currentScale
                        val startCrop = currentDocument.crop
                        val grip = if (tool == EditorTool.Crop) {
                            val r = cropOnScreen(startCrop)
                            val left = abs(start.x - r.left) < grab
                            val right = !left && abs(start.x - r.right) < grab
                            val top = abs(start.y - r.top) < grab
                            val bottom = !top && abs(start.y - r.bottom) < grab
                            val inY = start.y in r.top - grab..r.bottom + grab
                            val inX = start.x in r.left - grab..r.right + grab
                            when {
                                ((left || right) && inY) || ((top || bottom) && inX) ->
                                    CropGrip(left && inY, top && inX, right && inY, bottom && inX)
                                r.contains(start) -> CropGrip(left = false, top = false, right = false, bottom = false)
                                else -> null
                            }
                        } else {
                            null
                        }
                        pending = when (tool) {
                            EditorTool.Pen -> EditorMark.Stroke(listOf(toSource(start)), currentColor, width)
                            EditorTool.Arrow -> EditorMark.Arrow(toSource(start), toSource(start), currentColor, width)
                            EditorTool.Rectangle, EditorTool.Ellipse ->
                                EditorMark.Shape(toSource(start), toSource(start), tool == EditorTool.Ellipse, currentColor, width)
                            EditorTool.Redact -> EditorMark.Redaction(toSource(start), toSource(start))
                            else -> null
                        }
                        var multi = false
                        var moved = false
                        var last = start
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed > 1 || multi) {
                                if (!multi) {
                                    multi = true
                                    pending = null
                                    cropDraft = null
                                }
                                if (pressed > 1) {
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    val oldScale = currentScale
                                    val newZoom = (zoom * event.calculateZoom()).coerceIn(1f, MAX_ZOOM)
                                    val newScale = currentFit * newZoom
                                    val point = (centroid - currentOrigin) / oldScale
                                    val centered = Offset(
                                        (viewport.width - currentGeometry.output.width * newScale) / 2f,
                                        (viewport.height - currentGeometry.output.height * newScale) / 2f,
                                    )
                                    val wanted = centroid - point * newScale + event.calculatePan() - centered
                                    zoom = newZoom
                                    pan = clampPan(wanted, currentGeometry.output * newScale, viewport)
                                }
                            } else {
                                // The lift counts too: its position is where the drag ends.
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change != null) {
                                    last = change.position
                                    if (!moved && (last - start).getDistance() > slop) moved = true
                                    if (moved) {
                                        val point = toSource(last)
                                        when (val mark = pending) {
                                            is EditorMark.Stroke -> if ((point - mark.points.last()).getDistance() * currentScale > 2f) {
                                                pending = mark.copy(points = mark.points + point)
                                            }
                                            is EditorMark.Arrow -> pending = mark.copy(end = point)
                                            is EditorMark.Shape -> pending = mark.copy(end = point)
                                            is EditorMark.Redaction -> pending = mark.copy(end = point)
                                            else -> if (grip != null) {
                                                val oriented = currentGeometry.oriented
                                                val dx = (last.x - start.x) / currentScale / oriented.width
                                                val dy = (last.y - start.y) / currentScale / oriented.height
                                                cropDraft = dragCrop(startCrop, grip, dx, dy)
                                            }
                                        }
                                    }
                                }
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } while (event.changes.any { it.pressed })
                        if (multi) return@awaitEachGesture
                        val mark = pending
                        pending = null
                        when (tool) {
                            EditorTool.Pen -> mark?.let(currentActions.onMark)
                            EditorTool.Arrow, EditorTool.Rectangle, EditorTool.Ellipse, EditorTool.Redact ->
                                if (mark != null && moved && !tooShort(start, last, slop)) currentActions.onMark(mark)
                            EditorTool.Text -> if (!moved && onImage(start)) {
                                currentActions.onTextAt(toSource(start), currentSize.text.dp.toPx() / currentScale)
                            }
                            EditorTool.Marker -> if (!moved) {
                                val hit = currentDocument.markers.indexOfFirst { marker ->
                                    val at = currentOrigin + currentGeometry.toOutput(marker.anchor) * currentScale
                                    (at - start).getDistance() <= max(marker.radius * currentScale, grab)
                                }
                                when {
                                    hit >= 0 -> currentActions.onEditMarker(hit)
                                    onImage(start) -> currentActions.onMarkerAt(toSource(start), currentSize.marker.dp.toPx() / currentScale)
                                }
                            }
                            EditorTool.Crop -> cropDraft?.let(currentActions.onCrop)
                        }
                        cropDraft = null
                    }
                },
        ) {
            withTransform({
                translate(origin.x, origin.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                drawEdited(image, document, geometry, textMeasurer, firstMarker, pending ?: placed)
            }
            if (cropping) drawCropFrame(origin, scale, geometry.oriented, cropDraft ?: document.crop)
        }
        if (zoom > 1f) {
            OcIconButton(
                icon = Icons.Outlined.FitScreen,
                contentDescription = stringResource(Res.string.image_editor_fit),
                onClick = {
                    zoom = 1f
                    pan = Offset.Zero
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(OcSpacing.sm)
                    .testTag("image_editor_fit"),
                tint = OcTheme.colors.textBase,
            )
        }
    }
}

/** Moves the [grip] edges of [crop] by a drag of [dx], [dy] (fractions of the image). */
private fun dragCrop(crop: Rect, grip: CropGrip, dx: Float, dy: Float): Rect {
    if (grip.moves) {
        val x = dx.coerceIn(-crop.left, 1f - crop.right)
        val y = dy.coerceIn(-crop.top, 1f - crop.bottom)
        return crop.translate(x, y)
    }
    val min = EditorDocument.MIN_CROP
    return Rect(
        if (grip.left) (crop.left + dx).coerceIn(0f, crop.right - min) else crop.left,
        if (grip.top) (crop.top + dy).coerceIn(0f, crop.bottom - min) else crop.top,
        if (grip.right) (crop.right + dx).coerceIn(crop.left + min, 1f) else crop.right,
        if (grip.bottom) (crop.bottom + dy).coerceIn(crop.top + min, 1f) else crop.bottom,
    )
}

/** Keeps the zoomed image from being dragged out of view: it can move until its edges reach the viewport's. */
private fun clampPan(pan: Offset, content: Size, viewport: IntSize): Offset {
    val x = max(0f, (content.width - viewport.width) / 2f)
    val y = max(0f, (content.height - viewport.height) / 2f)
    return Offset(pan.x.coerceIn(-x, x), pan.y.coerceIn(-y, y))
}

/** Dims what the crop leaves out and frames the rest, with thirds and corner handles. */
private fun DrawScope.drawCropFrame(origin: Offset, scale: Float, oriented: Size, crop: Rect) {
    val image = Rect(origin, oriented * scale)
    val frame = Rect(
        origin.x + crop.left * oriented.width * scale,
        origin.y + crop.top * oriented.height * scale,
        origin.x + crop.right * oriented.width * scale,
        origin.y + crop.bottom * oriented.height * scale,
    )
    val outside = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(image)
        addRect(frame)
    }
    drawPath(outside, Color.Black.copy(alpha = 0.6f))
    val line = 1.dp.toPx()
    for (i in 1..2) {
        val x = frame.left + frame.width * i / 3f
        val y = frame.top + frame.height * i / 3f
        drawLine(Color.White.copy(alpha = 0.5f), Offset(x, frame.top), Offset(x, frame.bottom), line)
        drawLine(Color.White.copy(alpha = 0.5f), Offset(frame.left, y), Offset(frame.right, y), line)
    }
    // White over a dark edge, so the frame shows on light and dark pictures alike.
    val edge = Color.Black.copy(alpha = 0.55f)
    drawRect(edge, frame.topLeft, frame.size, style = Stroke(4.dp.toPx()))
    drawRect(Color.White, frame.topLeft, frame.size, style = Stroke(2.dp.toPx()))
    val handle = 18.dp.toPx()
    val thick = 4.dp.toPx()
    for (color in listOf(edge, Color.White)) {
        val width = if (color == edge) thick + 2.dp.toPx() else thick
        for (corner in listOf(frame.topLeft, frame.topRight, frame.bottomLeft, frame.bottomRight)) {
            val sx = if (corner.x == frame.left) 1f else -1f
            val sy = if (corner.y == frame.top) 1f else -1f
            drawLine(color, corner, corner + Offset(sx * handle, 0f), width, StrokeCap.Square)
            drawLine(color, corner, corner + Offset(0f, sy * handle), width, StrokeCap.Square)
        }
    }
}

private const val MAX_ZOOM = 8f
