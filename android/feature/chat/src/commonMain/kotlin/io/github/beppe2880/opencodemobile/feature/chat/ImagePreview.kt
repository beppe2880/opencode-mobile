package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.beppe2880.opencodemobile.core.domain.AttachedImageSize
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.theme.OcDarkColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_close_preview
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_actions
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_select
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_open_image
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * Decodes a base64 `data:` image or a [CachedMedia] file, downsampled so its longer side is
 * about [maxSide] pixels.
 */
internal fun decodeDataImage(dataUri: String, maxSide: Int): ImageBitmap? = try {
    if (CachedMedia.isCached(dataUri)) {
        decodeImageFile(CachedMedia.location(dataUri), maxSide)
    } else {
        decodeImage(decodeImageDataUri(dataUri), maxSide)
    }
} catch (e: IllegalArgumentException) {
    null
}

/**
 * Decodes an encoded image (JPEG, PNG, ...), halving its size while the longer side stays at
 * least twice [maxSide]; null when the format is not supported.
 */
internal expect fun decodeImage(bytes: ByteArray, maxSide: Int): ImageBitmap?

/** Decodes the image file at [path] as [decodeImage]; null when it is missing or not supported. */
internal expect fun decodeImageFile(path: String, maxSide: Int): ImageBitmap?

/** The first [maxBytes] of the file at [path] (all of it when shorter); null when it cannot be read. */
internal expect fun readFileHead(path: String, maxBytes: Int): ByteArray?

/** Full-screen dialog drawn behind the system bars. */
internal expect fun edgeToEdgeDialogProperties(): DialogProperties

/**
 * Thumbnails decoded recently, by data URI and decoded size: a row created again shows them at
 * once instead of blinking while they decode, as when a sent prompt is confirmed under its
 * server id. Bounded by count and by pixels, as the larger sizes decode bigger bitmaps.
 */
private object Thumbnails {
    private const val MAX = 24

    /** About 24 MB at four bytes a pixel. */
    private const val MAX_PIXELS = 6_000_000L
    private val lock = SynchronizedObject()

    private data class Key(val dataUri: String, val maxSide: Int)

    // Least recently used first.
    private val bitmaps = LinkedHashMap<Key, ImageBitmap>()
    private var kept = 0L

    private fun pixels(bitmap: ImageBitmap): Long = bitmap.width.toLong() * bitmap.height

    fun get(dataUri: String, maxSide: Int): ImageBitmap? = synchronized(lock) {
        val key = Key(dataUri, maxSide)
        bitmaps.remove(key)?.also { bitmaps[key] = it }
    }

    fun put(dataUri: String, maxSide: Int, bitmap: ImageBitmap) {
        synchronized(lock) {
            val key = Key(dataUri, maxSide)
            bitmaps.remove(key)?.let { kept -= pixels(it) }
            bitmaps[key] = bitmap
            kept += pixels(bitmap)
            // The newest one always stays.
            while (bitmaps.size > 1 && (bitmaps.size > MAX || kept > MAX_PIXELS)) {
                bitmaps.remove(bitmaps.keys.first())?.let { kept -= pixels(it) }
            }
        }
    }
}

@Composable
private fun rememberDataImage(dataUri: String?, maxSide: Int, cached: Boolean = false): ImageBitmap? {
    val initial = remember { if (cached) dataUri?.let { Thumbnails.get(it, maxSide) } else null }
    val image by produceState(initial, dataUri, maxSide) {
        val known = if (cached) dataUri?.let { Thumbnails.get(it, maxSide) } else null
        value = known ?: dataUri?.let { uri ->
            withContext(Dispatchers.Default) { decodeDataImage(uri, maxSide) }?.also { if (cached) Thumbnails.put(uri, maxSide, it) }
        }
    }
    return image
}

/** [dataUri] decoded through the shared thumbnail cache, [Decoded.Failed] when it is not a supported image. */
@Composable
internal fun rememberCachedDataImage(dataUri: String, maxSide: Int): Decoded {
    val initial = remember { Thumbnails.get(dataUri, maxSide)?.let { Decoded.Ready(it) } ?: Decoded.Pending }
    val decoded by produceState(initial, dataUri, maxSide) {
        val bitmap = Thumbnails.get(dataUri, maxSide)
            ?: withContext(Dispatchers.Default) { decodeDataImage(dataUri, maxSide) }?.also { Thumbnails.put(dataUri, maxSide, it) }
        value = bitmap?.let { Decoded.Ready(it) } ?: Decoded.Failed
    }
    return decoded
}

/**
 * One of the [count] images sent with a prompt, as big as [size] (the setting) says in a
 * transcript [available] wide (see [attachedImageSize]): a square thumbnail, or a card like
 * those of the images read by tools. An image icon while it is not available locally.
 */
@Composable
internal fun ImageThumbnail(
    dataUri: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: AttachedImageSize = AttachedImageSize.Thumbnails,
    count: Int = 1,
    available: Dp = Dp.Unspecified,
    onLongClick: (() -> Unit)? = null,
    /** Null outside image selection; then a tap calls [onClick] to toggle the image. */
    selected: Boolean? = null,
    name: String? = null,
) {
    val c = OcTheme.colors
    val bitmap = rememberDataImage(dataUri, maxSide = size.decodeSide, cached = true)
    val square = size == AttachedImageSize.Thumbnails
    // The header gives the shape before the image is decoded, so the row does not jump.
    val headerAspect = remember(dataUri, square) { if (square) null else dataUriAspect(dataUri) }
    val aspect = bitmap?.let { it.width.toFloat() / it.height } ?: headerAspect
    val (width, height) = attachedImageSize(aspect, count, size, available.value)
    val shape = RoundedCornerShape(if (square) OcRadius.md else OcRadius.lg)
    Box(
        modifier = modifier
            .size(width.dp, height.dp)
            .clip(shape)
            .background(c.layer02)
            .then(
                if (selected != null) {
                    Modifier.imageSelectionToggle(selected, name, onClick)
                } else {
                    Modifier.combinedClickable(
                        role = Role.Image,
                        onClickLabel = stringResource(Res.string.chat_open_image),
                        onLongClickLabel = onLongClick?.let { stringResource(Res.string.chat_image_select) },
                        onLongClick = onLongClick,
                        onClick = onClick,
                    )
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            // As the cards of tool images: the only one whole (a very wide one letterboxed), a row or a square filled.
            val scale = if (square || count > 1) ContentScale.Crop else ContentScale.Fit
            Image(bitmap, contentDescription = null, contentScale = scale, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Outlined.Image, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(24.dp))
        }
        ImageSelectionMark(selected, shape, "chat_image_check")
    }
}

/**
 * Full-screen viewer: swipe between the images, pinch to zoom, drag when zoomed, double tap to
 * toggle zoom, back to close. [onPage] reports the image on screen.
 */
@Composable
internal fun ImagePreviewDialog(
    preview: ImagePreview,
    onPage: (Int) -> Unit,
    onDismiss: () -> Unit,
    /** Opens the actions of the image on screen; null hides the ⋮ button. */
    onActions: ((Int) -> Unit)? = null,
    /** Replaces the position and buttons, dark in both themes; gets the page on screen and a way to show another one. */
    chrome: (@Composable BoxScope.(page: Int, showPage: (Int) -> Unit) -> Unit)? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = edgeToEdgeDialogProperties(),
    ) {
        // Photos are viewed on dark whatever the app theme.
        val viewer = OcDarkColors
        val count = preview.images.size
        val pager = rememberPagerState(initialPage = preview.index.coerceIn(0, (count - 1).coerceAtLeast(0))) { count }
        val scope = rememberCoroutineScope()
        // Pages zoomed in: a drag pans the image instead of turning the page.
        var zoomed by remember { mutableStateOf(emptySet<Int>()) }
        val currentOnPage by rememberUpdatedState(onPage)
        LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { currentOnPage(it) } }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(viewer.bgDeep)
                .exposeTestTags()
                .testTag("chat_image_preview"),
            contentAlignment = Alignment.Center,
        ) {
            HorizontalPager(
                state = pager,
                userScrollEnabled = pager.currentPage !in zoomed,
                key = { it },
                modifier = Modifier.fillMaxSize().testTag("chat_image_preview_pager"),
            ) { page ->
                PreviewPage(
                    image = preview.images[page],
                    onZoomed = { zoomedIn -> zoomed = if (zoomedIn) zoomed + page else zoomed - page },
                    modifier = Modifier.testTag("chat_image_preview_page_$page"),
                )
            }
            if (chrome != null) {
                OcTheme(darkTheme = true) { chrome(pager.currentPage) { page -> scope.launch { pager.animateScrollToPage(page) } } }
            } else if (count > 1) {
                Box(
                    // As tall as the buttons on the other side, so the counter lines up with them.
                    Modifier
                        .align(Alignment.TopStart)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(OcSpacing.md)
                        .height(44.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${pager.currentPage + 1} / $count",
                        style = MaterialTheme.typography.labelLarge,
                        color = viewer.textBase,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(viewer.scrim)
                            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs)
                            .testTag("chat_image_preview_position"),
                    )
                }
            }
            if (chrome == null) Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(OcSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                val page = pager.currentPage
                if (onActions != null && preview.images.getOrNull(page)?.messageId != null) {
                    ViewerButton(Icons.Outlined.MoreVert, stringResource(Res.string.chat_image_actions), "chat_image_actions_button") { onActions(page) }
                }
                ViewerButton(Icons.Outlined.Close, stringResource(Res.string.chat_close_preview), "chat_image_preview_close", onDismiss)
            }
            overlay()
        }
    }
}

/** A round button of the viewer's chrome, dark in both themes. */
@Composable
private fun ViewerButton(icon: ImageVector, contentDescription: String, tag: String, onClick: () -> Unit) {
    val viewer = OcDarkColors
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(viewer.scrim)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = viewer.textBase)
    }
}

/**
 * One image of the viewer with its own zoom. One finger at full size is left to the pager, so
 * it turns the page; two fingers zoom, and once zoomed in one finger pans.
 */
@Composable
private fun PreviewPage(image: PreviewImage, onZoomed: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val viewer = OcDarkColors
    val bitmap = rememberDataImage(image.dataUri, maxSide = 2048)
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val currentOnZoomed by rememberUpdatedState(onZoomed)
    LaunchedEffect(Unit) { snapshotFlow { scale > 1f }.collect { currentOnZoomed(it) } }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            bitmap != null -> Image(
                bitmap = bitmap,
                contentDescription = image.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } > 1 || scale > 1f) {
                                    scale = (scale * event.calculateZoom()).coerceIn(1f, 6f)
                                    offset = if (scale == 1f) Offset.Zero else offset + event.calculatePan()
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            if (scale > 1f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        })
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            image.failed -> Text(
                stringResource(Res.string.chat_image_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = viewer.textBase,
                modifier = Modifier.padding(OcSpacing.lg),
            )
            else -> OcSpinner(size = 24.dp)
        }
    }
}
