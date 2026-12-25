package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlin.io.encoding.Base64

/** A project icon ready to draw. */
internal class ProjectIconImage(
    val bitmap: ImageBitmap,
    /** Parts of it are see-through, so what lies behind matters. */
    val transparent: Boolean,
    /** Average brightness of what is drawn, 0 to 1. */
    val brightness: Float,
)

/**
 * The icons drawn since the app started, by their data and size: each is decoded once, off the main
 * thread and one at a time, however many rows show it. Failures are kept too.
 */
internal object ProjectIcons {
    data class Key(val data: String, val side: Int)

    class Entry(val image: ProjectIconImage?)

    private val entries = MutableStateFlow(emptyMap<Key, Entry>())
    private val dispatcher = Dispatchers.Default.limitedParallelism(1)

    /** The outcome for [key], null while it is not known yet. */
    fun known(key: Key): Entry? = entries.value[key]

    suspend fun load(key: Key): Entry = withContext(dispatcher) {
        known(key) ?: Entry(decodeProjectIcon(key.data, key.side)).also { entry ->
            entries.update { (if (it.size >= MAX_ENTRIES) it - it.keys.first() else it) + (key to entry) }
        }
    }

    private const val MAX_ENTRIES = 128
}

/** Draws the image of a `data:` URL to fit [side] pixels; null when it is damaged, too large or of an unknown kind. */
internal fun decodeProjectIcon(data: String, side: Int): ProjectIconImage? {
    val (type, bytes) = dataUrl(data) ?: return null
    val bitmap = if (type == "image/svg+xml") {
        safeSvg(bytes.decodeToString())?.let { drawSvgIcon(it, side) }
    } else {
        decodeRasterIcon(bytes, side)
    } ?: return null
    return measured(bitmap)
}

/** The lower case type and the content of a `data:` URL, Base64 or percent-encoded. */
internal fun dataUrl(url: String): Pair<String, ByteArray>? {
    if (!url.startsWith("data:", ignoreCase = true)) return null
    val comma = url.indexOf(',')
    if (comma < 0) return null
    val header = url.substring("data:".length, comma).lowercase()
    val content = url.substring(comma + 1)
    val bytes = if (header.endsWith(";base64")) {
        runCatching { BASE64.decode(content) }.getOrNull()
    } else {
        percentDecoded(content)
    }
    return bytes?.takeIf { it.isNotEmpty() }?.let { header.substringBefore(';').trim() to it }
}

private fun percentDecoded(text: String): ByteArray? {
    val source = text.encodeToByteArray()
    val out = ByteArray(source.size)
    var from = 0
    var to = 0
    while (from < source.size) {
        if (source[from] == '%'.code.toByte()) {
            if (from + 2 >= source.size) return null
            out[to++] = source.decodeToString(from + 1, from + 3).toIntOrNull(16)?.toByte() ?: return null
            from += 3
        } else {
            out[to++] = source[from++]
        }
    }
    return out.copyOf(to)
}

private fun measured(bitmap: ImageBitmap): ProjectIconImage? {
    val pixels = bitmap.toPixelMap()
    var clear = 0
    var weight = 0f
    var light = 0f
    for (y in 0 until pixels.height) {
        for (x in 0 until pixels.width) {
            val color = pixels[x, y]
            if (color.alpha < 0.5f) clear++
            weight += color.alpha
            light += color.alpha * color.luminance()
        }
    }
    // Nothing visible: what it draws is not supported here.
    if (weight < 1f) return null
    return ProjectIconImage(bitmap, transparent = clear > pixels.width * pixels.height * ROUNDED_CORNERS, brightness = light / weight)
}

/** Decodes PNG, ICO, JPEG or WebP [bytes], no larger than needed for [side] pixels. */
internal expect fun decodeRasterIcon(bytes: ByteArray, side: Int): ImageBitmap?

/** Draws [svg], already made safe by [safeSvg], in a square of [side] pixels. */
internal expect fun drawSvgIcon(svg: String, side: Int): ImageBitmap?

/** Pixels per side an image may have before it is decoded. */
internal const val MAX_ICON_SIDE = 2048

private val BASE64 = Base64.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)

/** The share of see-through pixels that rounded corners alone leave. */
private const val ROUNDED_CORNERS = 0.22f
