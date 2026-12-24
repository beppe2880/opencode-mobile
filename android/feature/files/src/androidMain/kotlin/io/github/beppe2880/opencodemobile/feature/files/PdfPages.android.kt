package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollable2DState
import androidx.compose.foundation.gestures.scrollable2D
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.feature.files.resources.Res
import io.github.beppe2880.opencodemobile.feature.files.resources.pdf_page
import io.github.beppe2880.opencodemobile.feature.files.resources.pdf_page_failed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f

/** Widest bitmap of a whole page; a zoomed page gets a sharp copy of only the part on screen. */
private const val MAX_PAGE_BITMAP_WIDTH = 1600

/** Tallest page laid out at the highest zoom, in pixels: Compose cannot measure much more. */
private const val MAX_PAGE_HEIGHT = 60_000f
private const val MIN_PAGE_RATIO = 0.05f

/** How long the pages stay still before the part on screen is drawn sharp. */
private const val SHARPEN_DELAY_MS = 120L
private val PAGE_GAP = 8.dp

@Composable
internal actual fun PdfPages(
    path: String,
    bottomPadding: Dp,
    onPosition: (PdfPosition) -> Unit,
    onProblem: (PdfProblem) -> Unit,
    modifier: Modifier,
) {
    val currentOnProblem by rememberUpdatedState(onProblem)
    var document by remember(path) { mutableStateOf<PdfDocument?>(null) }
    var firstRatio by remember(path) { mutableFloatStateOf(1f) }
    LaunchedEffect(path) {
        when (val opening = PdfDocument.open(path)) {
            is PdfOpening.Failed -> currentOnProblem(opening.problem)
            is PdfOpening.Ready -> {
                firstRatio = opening.document.ratio(0) ?: 1f
                document = opening.document
            }
        }
    }
    val opened = document
    if (opened == null) {
        Box(modifier, contentAlignment = Alignment.Center) { OcSpinner(size = 20.dp) }
        return
    }
    DisposableEffect(opened) {
        // Waits for the page being drawn, which cannot be interrupted.
        onDispose { CoroutineScope(Dispatchers.IO).launch(start = CoroutineStart.UNDISPATCHED) { opened.close() } }
    }
    BoxWithConstraints(modifier) {
        val gap = with(LocalDensity.current) { PAGE_GAP.toPx() }
        val list = rememberLazyListState()
        val pages = remember(opened, constraints.maxWidth) { PdfPagesState(opened, list, constraints.maxWidth, gap, firstRatio) }
        LaunchedEffect(pages) { pages.measurePages() }
        val currentOnPosition by rememberUpdatedState(onPosition)
        LaunchedEffect(pages) {
            snapshotFlow { pages.middlePage }.collect { page -> if (page != null) currentOnPosition(PdfPosition(page + 1, opened.pageCount)) }
        }
        PageList(pages, bottomPadding)
    }
}

/** Zoom and scroll of the pages: the list scrolls down, [left] is how much of a zoomed page is off the start. */
@Stable
private class PdfPagesState(val document: PdfDocument, val list: LazyListState, val width: Int, private val gap: Float, private val firstRatio: Float) {
    var zoom by mutableFloatStateOf(1f)
        private set
    var left by mutableFloatStateOf(0f)
        private set
    val zoomed: Boolean get() = zoom > 1.01f

    /** Pages shaped unlike the first one. */
    private val ratios = mutableStateMapOf<Int, Float>()

    val middlePage: Int?
        get() = list.layoutInfo.let { info ->
            val middle = (info.viewportEndOffset + info.viewportStartOffset) / 2
            (info.visibleItemsInfo.firstOrNull { it.offset + it.size > middle } ?: info.visibleItemsInfo.lastOrNull())?.index
        }

    suspend fun measurePages() {
        for (index in 1 until document.pageCount) {
            val ratio = document.ratio(index) ?: continue
            if (ratio != firstRatio) ratios[index] = ratio
        }
    }

    /** The size of page [index] at [zoom]. */
    fun pageSize(index: Int, zoom: Float = this.zoom): IntSize {
        val ratio = (ratios[index] ?: firstRatio).coerceIn(MIN_PAGE_RATIO, MAX_PAGE_HEIGHT / (width * MAX_ZOOM))
        return IntSize((width * zoom).roundToInt(), (width * ratio * zoom).roundToInt().coerceAtLeast(1))
    }

    /** The height of page [index] in the list, with the gap below it. */
    fun rowHeight(index: Int): Int = pageSize(index).height + (gap * zoom).roundToInt()

    /** Scrolls by a [drag] of the finger; returns what moved. */
    fun drag(drag: Offset): Offset {
        val from = left
        left = (left - drag.x).coerceIn(0f, width * (zoom - 1f))
        return Offset(from - left, -list.dispatchRawDelta(-drag.y))
    }

    /** What is under [point] now, to keep it under the fingers while zooming. */
    fun anchorAt(point: Offset): Anchor? {
        val items = list.layoutInfo.visibleItemsInfo
        val item = items.firstOrNull { it.offset + it.size > point.y } ?: items.lastOrNull() ?: return null
        return Anchor(item.index, (point.x + left) / (width * zoom), (point.y - item.offset) / item.size)
    }

    fun zoomTo(target: Float, anchor: Anchor, point: Offset) {
        zoom = target.coerceIn(1f, MAX_ZOOM)
        left = (anchor.x * width * zoom - point.x).coerceIn(0f, width * (zoom - 1f))
        list.requestScrollToItem(anchor.page, (anchor.y * rowHeight(anchor.page) - point.y).roundToInt())
    }

    /** The part of page [index] on screen, when it is larger than the bitmap of the whole page; null otherwise. */
    fun sharpRegion(index: Int): SharpRegion? {
        val size = pageSize(index)
        if (size.width <= pageBitmapSize(index).width * 1.05f) return null
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return null
        val top = (-item.offset).coerceAtLeast(0)
        val bottom = minOf(size.height, info.viewportEndOffset - item.offset)
        val start = left.roundToInt()
        val end = minOf(size.width, start + width)
        return if (bottom > top && end > start) SharpRegion(size, IntRect(start, top, end, bottom)) else null
    }

    /** Size of the bitmap of the whole page. */
    fun pageBitmapSize(index: Int): IntSize {
        val size = pageSize(index, 1f)
        val scale = minOf(1f, MAX_PAGE_BITMAP_WIDTH / size.width.toFloat(), MAX_PAGE_BITMAP_WIDTH * 2 / size.height.toFloat())
        return IntSize((size.width * scale).roundToInt().coerceAtLeast(1), (size.height * scale).roundToInt().coerceAtLeast(1))
    }

    /** A point of a page: [x] and [y] are fractions of its width and row height. */
    class Anchor(val page: Int, val x: Float, val y: Float)
}

/** [region] of a page that is [size] pixels large. */
private data class SharpRegion(val size: IntSize, val region: IntRect)

private class SharpImage(val part: SharpRegion, val bitmap: ImageBitmap)

@Composable
private fun PageList(pages: PdfPagesState, bottomPadding: Dp) {
    val scope = rememberCoroutineScope()
    val drag = rememberScrollable2DState(pages::drag)
    LazyColumn(
        state = pages.list,
        contentPadding = PaddingValues(bottom = bottomPadding),
        // Zoomed, one drag moves the page in every direction.
        userScrollEnabled = !pages.zoomed,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(pages) {
                awaitEachGesture {
                    // Before the list, so two fingers zoom instead of scrolling.
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var anchor: PdfPagesState.Anchor? = null
                    var fingers = 0
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 2) {
                            val point = event.calculateCentroid()
                            if (pressed != fingers) anchor = pages.anchorAt(point)
                            anchor?.let { pages.zoomTo(pages.zoom * event.calculateZoom(), it, point) }
                            event.changes.forEach { it.consume() }
                        }
                        fingers = pressed
                    } while (pressed > 0)
                }
            }
            .pointerInput(pages) {
                detectTapGestures(onDoubleTap = { point ->
                    val anchor = pages.anchorAt(point) ?: return@detectTapGestures
                    val target = if (pages.zoomed) 1f else DOUBLE_TAP_ZOOM
                    scope.launch { animate(pages.zoom, target) { zoom, _ -> pages.zoomTo(zoom, anchor, point) } }
                })
            }
            .scrollable2D(drag, enabled = pages.zoomed),
    ) {
        items(pages.document.pageCount, key = { it }) { index -> Page(pages, index) }
    }
}

@Composable
private fun Page(pages: PdfPagesState, index: Int) {
    val bitmapSize = pages.pageBitmapSize(index)
    val drawn by produceState<Result<ImageBitmap?>?>(null, pages, index, bitmapSize) {
        value = Result.success(pages.document.render(index, bitmapSize, IntRect(IntOffset.Zero, bitmapSize)))
    }
    val sharp by produceState<SharpImage?>(null, pages, index) {
        snapshotFlow { pages.sharpRegion(index) }.collectLatest { part ->
            if (part == null) {
                value = null
            } else {
                delay(SHARPEN_DELAY_MS)
                pages.document.render(index, part.size, part.region)?.let { value = SharpImage(part, it) }
            }
        }
    }
    val label = stringResource(Res.string.pdf_page, index + 1, pages.document.pageCount)
    Box(
        Modifier
            .layout { measurable, constraints ->
                val size = pages.pageSize(index)
                val page = measurable.measure(Constraints.fixed(size.width, size.height))
                layout(constraints.maxWidth, pages.rowHeight(index)) { page.place(-pages.left.roundToInt(), 0) }
            }
            .semantics { contentDescription = label }
            .testTag("pdf_page_${index + 1}"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().clipToBounds()) {
            drawRect(Color.White)
            val whole = IntSize(size.width.roundToInt(), size.height.roundToInt())
            drawn?.getOrNull()?.let { drawImage(it, dstSize = whole) }
            sharp?.let { image ->
                // Kept in place, stretched, until the next one is ready.
                val scale = size.width / image.part.size.width
                val region = image.part.region
                drawImage(
                    image.bitmap,
                    dstOffset = IntOffset((region.left * scale).roundToInt(), (region.top * scale).roundToInt()),
                    dstSize = IntSize((region.width * scale).roundToInt(), (region.height * scale).roundToInt()),
                )
            }
        }
        if (drawn != null && drawn?.getOrNull() == null) {
            Text(stringResource(Res.string.pdf_page_failed), style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
        }
    }
}
