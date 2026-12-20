package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import io.github.beppe2880.opencodemobile.core.ui.theme.OcColors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.io.encoding.Base64
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The bundled renderer page, among Compose resources. */
internal const val MERMAID_PAGE = "files/mermaid/index.html"

/** A diagram to render: its [source], the Mermaid configuration of the [theme] and the pixels per dp. */
internal data class MermaidKey(val source: String, val theme: String, val scale: Float)

internal sealed interface MermaidResult {
    /** [image] has [scale] pixels per dp of the diagram. */
    class Ready(val image: ImageBitmap, val scale: Float) : MermaidResult

    data object Failed : MermaidResult
}

/** The renderer page in a web view, which only loads the bundled page; created and called on the main thread. */
internal interface MermaidPage {
    fun evaluate(script: String)

    fun destroy()
}

/** Calls of the page, on the main thread. */
internal interface MermaidPageListener {
    fun onReady()

    fun onDone(id: String, png: String, scale: String)

    fun onFail(id: String, message: String)
}

/** A diagram drawn by the page: a base64 PNG with [scale] pixels per dp, or the document of an SVG export. */
internal class MermaidRaster(val data: String, val scale: Float)

/** Opens the page at a URI with its listener. */
internal typealias MermaidPageFactory = (uri: String, listener: MermaidPageListener) -> MermaidPage

/** At most about 16 MB a diagram. */
private const val MAX_PIXELS = 4_000_000
private const val MAX_SIDE = 4096

/** Exported PNGs are sharper than the screen: [EXPORT_SCALE] pixels per dp, within about 48 MB. */
internal const val EXPORT_SCALE = 4f
private const val EXPORT_MAX_PIXELS = 12_000_000
private const val EXPORT_MAX_SIDE = 8192

/** The file formats of a diagram export. */
internal enum class MermaidExportFormat(val mime: String, val extension: String, val uniformType: String) {
    Png("image/png", "png", "public.png"),
    Svg("image/svg+xml", "svg", "public.svg-image"),
}

/**
 * A diagram to export: its [source] drawn with the Mermaid [theme] as [format], on the CSS color
 * [background] or a transparent one when null; a PNG has [scale] pixels per dp.
 */
internal data class MermaidExportRequest(
    val source: String,
    val theme: String,
    val format: MermaidExportFormat,
    val background: String?,
    val scale: Float = EXPORT_SCALE,
)

/**
 * One renderer page and its requests, by id. Everything happens on the main thread; [render]
 * returns null when the page does not load, does not answer or rejects the source.
 */
internal class MermaidPageSession(open: (MermaidPageListener) -> MermaidPage, private val timeout: Duration = 20.seconds) : MermaidPageListener {
    private val ready = CompletableDeferred<Unit>()
    private val pending = HashMap<String, CompletableDeferred<MermaidRaster?>>()
    private var nextId = 0
    private val page = open(this)

    /** False once the page did not load or answer in time: it is replaced. */
    var healthy = true
        private set

    suspend fun render(source: String, theme: String, scale: Float): MermaidRaster? =
        request { id -> "window.ocRender(${jsonString(id)}, ${jsonString(source)}, $theme, $scale, $MAX_PIXELS, $MAX_SIDE)" }

    suspend fun export(request: MermaidExportRequest): MermaidRaster? = request { id ->
        val background = request.background?.let(::jsonString) ?: "null"
        "window.ocExport(${jsonString(id)}, ${jsonString(request.source)}, ${request.theme}, ${jsonString(request.format.extension)}, " +
            "${request.scale}, $background, $EXPORT_MAX_PIXELS, $EXPORT_MAX_SIDE)"
    }

    private suspend fun request(script: (id: String) -> String): MermaidRaster? {
        if (withTimeoutOrNull(timeout) { ready.await() } == null) {
            healthy = false
            return null
        }
        val id = (++nextId).toString()
        val result = CompletableDeferred<MermaidRaster?>()
        pending[id] = result
        try {
            page.evaluate(script(id))
            return withTimeoutOrNull(timeout) { result.await() }.also { if (!result.isCompleted) healthy = false }
        } finally {
            pending.remove(id)
        }
    }

    override fun onReady() {
        ready.complete(Unit)
    }

    override fun onDone(id: String, png: String, scale: String) {
        pending.remove(id)?.complete(scale.toFloatOrNull()?.takeIf { it > 0f }?.let { MermaidRaster(png, it) })
    }

    override fun onFail(id: String, message: String) {
        pending.remove(id)?.complete(null)
    }

    fun close() {
        pending.values.forEach { it.complete(null) }
        pending.clear()
        page.destroy()
    }
}

/**
 * Least recently used values by key, bounded by count and by total weight; the newest one always
 * stays. Used on the main thread only.
 */
internal class MermaidCache<K : Any, V : Any>(private val maxEntries: Int, private val maxWeight: Long, private val weight: (V) -> Long) {
    // Least recently used first.
    private val values = LinkedHashMap<K, V>()
    private var kept = 0L

    operator fun get(key: K): V? = values.remove(key)?.also { values[key] = it }

    fun put(key: K, value: V) {
        values.remove(key)?.let { kept -= weight(it) }
        values[key] = value
        kept += weight(value)
        while (values.size > 1 && (values.size > maxEntries || kept > maxWeight)) {
            values.remove(values.keys.first())?.let { kept -= weight(it) }
        }
    }

    val size: Int get() = values.size
}

/**
 * Turns Mermaid sources into images with one offscreen renderer page, created at the first
 * diagram and closed after [idleTimeout] without requests. Results, failures included, are cached
 * by [MermaidKey]; a diagram is rendered once even when several blocks ask for it. Called on the
 * main thread; [scope] runs on it too.
 */
internal class MermaidRenderer(
    private val openPage: (MermaidPageListener) -> MermaidPage,
    private val scope: CoroutineScope,
    private val idleTimeout: Duration = 60.seconds,
    private val decode: suspend (MermaidRaster) -> MermaidResult = ::decodeRaster,
) {
    private val cache = MermaidCache<MermaidKey, MermaidResult>(maxEntries = 48, maxWeight = 8_000_000L) {
        if (it is MermaidResult.Ready) it.image.width.toLong() * it.image.height else 0L
    }
    private val inFlight = HashMap<MermaidKey, Deferred<MermaidResult>>()
    private val mutex = Mutex()
    private var session: MermaidPageSession? = null
    private var idle: Job? = null

    fun cached(key: MermaidKey): MermaidResult? = cache[key]

    suspend fun render(key: MermaidKey): MermaidResult {
        cache[key]?.let { return it }
        val request = inFlight.getOrPut(key) {
            // In the renderer's scope, so a block scrolled away does not waste a render already started.
            scope.async {
                try {
                    renderNow(key)
                } finally {
                    inFlight.remove(key)
                }
            }
        }
        return request.await()
    }

    private suspend fun renderNow(key: MermaidKey): MermaidResult = mutex.withLock {
        cache[key]?.let { return it }
        val raster = withSession { it.render(key.source, key.theme, key.scale) }
        val result = raster?.let { decode(it) } ?: MermaidResult.Failed
        cache.put(key, result)
        result
    }

    /** The file of a diagram, never cached; null when the page fails or rejects the source. */
    suspend fun export(request: MermaidExportRequest): ByteArray? {
        val raster = mutex.withLock { withSession { it.export(request) } } ?: return null
        return withContext(Dispatchers.Default) { exportBytes(request.format, raster.data) }
    }

    /** Runs [block] on the page, opened if needed, and closes the page when broken or later when idle; under [mutex]. */
    private suspend fun <T> withSession(block: suspend (MermaidPageSession) -> T): T {
        idle?.cancel()
        val current = session ?: MermaidPageSession(openPage).also { session = it }
        val result = block(current)
        if (!current.healthy) {
            current.close()
            session = null
        }
        idle = scope.launch {
            delay(idleTimeout)
            mutex.withLock {
                session?.close()
                session = null
            }
        }
        return result
    }
}

/** The bytes of an exported file from what the page answered: base64 for a PNG, the document of an SVG. */
internal fun exportBytes(format: MermaidExportFormat, data: String): ByteArray? = when (format) {
    MermaidExportFormat.Png -> try {
        Base64.decode(data).takeIf { it.isNotEmpty() }
    } catch (e: IllegalArgumentException) {
        null
    }
    MermaidExportFormat.Svg -> data.takeIf { it.contains("<svg") }?.encodeToByteArray()
}

/** The name of an exported diagram: `mermaid-<type>.<extension>`, the type reduced to safe characters. */
internal fun mermaidExportName(type: String, format: MermaidExportFormat): String {
    val stem = type.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(32)
    return (if (stem.isEmpty()) "mermaid" else "mermaid-$stem") + "." + format.extension
}

private suspend fun decodeRaster(raster: MermaidRaster): MermaidResult = withContext(Dispatchers.Default) {
    try {
        MermaidResult.Ready(Base64.decode(raster.data).decodeToImageBitmap(), raster.scale)
    } catch (e: IllegalArgumentException) {
        MermaidResult.Failed
    }
}

// Lives for the process; the page inside is closed when idle.
private var sharedRenderer: MermaidRenderer? = null

/** The app's renderer, created on first use: a screen without diagrams never loads Mermaid. */
internal fun sharedMermaidRenderer(uri: String, open: MermaidPageFactory): MermaidRenderer = sharedRenderer
    ?: MermaidRenderer({ open(uri, it) }, CoroutineScope(SupervisorJob() + Dispatchers.Main)).also { sharedRenderer = it }

/** The renderer of the platform: a web view with the bundled Mermaid page. */
@Composable
internal expect fun rememberMermaidRenderer(): MermaidRenderer

/**
 * The Mermaid configuration of the app's [colors], as a JavaScript object literal: the `base`
 * theme with the OpenCode colors, labels drawn as SVG text so the diagram can be drawn as an image.
 */
internal fun mermaidConfig(colors: OcColors, fontSize: Int = 14): String {
    val background = mermaidBackground(colors)
    fun css(color: Color): String = jsonString(cssColor(color.compositeOver(background)))
    val variables = listOf(
        "darkMode" to colors.isDark.toString(),
        "background" to css(background),
        "fontFamily" to jsonString("sans-serif"),
        "fontSize" to jsonString("${fontSize}px"),
        "primaryColor" to css(colors.info.bg),
        "primaryBorderColor" to css(colors.info.border),
        "primaryTextColor" to css(colors.textBase),
        "secondaryColor" to css(colors.success.bg),
        "secondaryBorderColor" to css(colors.success.border),
        "secondaryTextColor" to css(colors.textBase),
        "tertiaryColor" to css(colors.layer03),
        "tertiaryBorderColor" to css(colors.borderStrong),
        "tertiaryTextColor" to css(colors.textBase),
        "mainBkg" to css(colors.info.bg),
        "nodeBorder" to css(colors.info.border),
        "nodeTextColor" to css(colors.textBase),
        "textColor" to css(colors.textBase),
        "titleColor" to css(colors.textBase),
        "lineColor" to css(colors.textMuted),
        "clusterBkg" to css(colors.layer03),
        "clusterBorder" to css(colors.borderStrong),
        "edgeLabelBackground" to css(background),
        "noteBkgColor" to css(colors.warning.bg),
        "noteBorderColor" to css(colors.warning.border),
        "noteTextColor" to css(colors.textBase),
        "actorBkg" to css(colors.info.bg),
        "actorBorder" to css(colors.info.border),
        "actorTextColor" to css(colors.textBase),
        "actorLineColor" to css(colors.textMuted),
        "signalColor" to css(colors.textBase),
        "signalTextColor" to css(colors.textBase),
        "labelBoxBkgColor" to css(colors.layer03),
        "labelBoxBorderColor" to css(colors.borderStrong),
        "labelTextColor" to css(colors.textBase),
        "loopTextColor" to css(colors.textBase),
        "activationBkgColor" to css(colors.layer03),
        "activationBorderColor" to css(colors.borderStrong),
        "errorBkgColor" to css(colors.danger.bg),
        "errorTextColor" to css(colors.danger.fg),
    ).joinToString(",") { (name, value) -> "\"$name\":$value" }
    return "{\"theme\":\"base\",\"darkMode\":${colors.isDark},\"fontFamily\":\"sans-serif\",\"htmlLabels\":false," +
        "\"flowchart\":{\"htmlLabels\":false},\"themeVariables\":{$variables}}"
}

/** The background diagrams are drawn on: the one of code blocks. */
internal fun mermaidBackground(colors: OcColors): Color = if (colors.isDark) colors.layer01 else colors.layer02

/** `#rrggbb` of [color], its alpha ignored. */
internal fun cssColor(color: Color): String {
    fun channel(value: Float) = (value * 255).roundToInt().toString(16).padStart(2, '0')
    return "#" + channel(color.red) + channel(color.green) + channel(color.blue)
}

/** A JSON (and JavaScript) string literal of [text]. */
internal fun jsonString(text: String): String = buildString(text.length + 2) {
    append('"')
    for (c in text) {
        when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\u2028' -> append("\\u2028")
            '\u2029' -> append("\\u2029")
            else -> if (c < ' ' || c == '\u007f') append("\\u").append(c.code.toString(16).padStart(4, '0')) else append(c)
        }
    }
    append('"')
}
