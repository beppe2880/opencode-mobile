package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.mikepenz.markdown.annotator.annotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.compose.LocalReferenceLinkHandler
import com.mikepenz.markdown.compose.elements.MarkdownText
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.utils.resolveImageAlt
import com.mikepenz.markdown.utils.resolveImageLink
import io.github.beppe2880.opencodemobile.core.domain.PublicImageLoader
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.resources.Res
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_markdown_image
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_markdown_image_failed
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_markdown_image_load
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_markdown_image_loading
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_markdown_image_open
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_markdown_image_tap_to_load
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.jetbrains.compose.resources.stringResource

/**
 * Downloads the images of markdown messages; null where nothing may be downloaded (previews, the
 * offline demo): images then show as links.
 */
val LocalPublicImageLoader = staticCompositionLocalOf<PublicImageLoader?> { null }

/** How a markdown image may be shown. */
internal enum class ImageAccess {
    /** Downloaded and shown by itself: a public host that serves files as they are. */
    Automatic,

    /** Downloaded when the user asks, as any other host learns who reads the message. */
    OnTap,

    /** Only opened in the browser: plain http, credentials in the address, or no downloader. */
    OpenOnly,

    /** Neither shown nor opened: a relative path, a local file, a data or app address. */
    None,
}

/**
 * Hosts whose images are downloaded without asking: public files served as they are. Only
 * addresses without a query qualify, so nothing per reader can ride along with the request.
 */
private val AUTOMATIC_HOSTS = setOf("raw.githubusercontent.com")

internal fun imageAccessOf(url: String, canDownload: Boolean): ImageAccess {
    val address = webAddressOf(url) ?: return ImageAccess.None
    if (!address.https || address.unusual || !canDownload) return ImageAccess.OpenOnly
    val automatic = address.host in AUTOMATIC_HOSTS && address.port == null && !address.query
    return if (automatic) ImageAccess.Automatic else ImageAccess.OnTap
}

/**
 * An http(s) address; [unusual] when it carries credentials or characters hosts parse
 * differently, [query] when it has a query string.
 */
private class WebAddress(val https: Boolean, val host: String, val port: String?, val unusual: Boolean, val query: Boolean)

private fun webAddressOf(url: String): WebAddress? {
    if (url.any { it.isWhitespace() || it.isISOControl() }) return null
    val https = url.startsWith("https://", ignoreCase = true)
    if (!https && !url.startsWith("http://", ignoreCase = true)) return null
    val authority = url.substring(if (https) 8 else 7).substringBefore('/').substringBefore('?').substringBefore('#')
    val unusual = '@' in authority || '\\' in authority || '%' in authority
    val hostPort = authority.substringAfterLast('@')
    val (host, port) = if (hostPort.startsWith('[')) {
        hostPort.substringBefore(']') + "]" to hostPort.substringAfter(']', "").removePrefix(":")
    } else {
        hostPort.substringBefore(':') to hostPort.substringAfter(':', "")
    }
    if (host.isEmpty() || host == "[]") return null
    return WebAddress(https, host.lowercase(), port.ifEmpty { null }, unusual, query = '?' in url.substringBefore('#'))
}

/** The host [url] points to, for http(s) addresses. */
internal fun imageHostOf(url: String): String? = webAddressOf(url)?.host

/** What an image is called: its alternate text, else its file name, else its address. */
internal fun imageLabelOf(alt: String?, url: String): String {
    alt?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    val path = url.substringBefore('#').substringBefore('?').trimEnd('/')
    val name = path.substringAfterLast('/')
    return if (name.isNotEmpty() && path.contains("://") && path.substringAfter("://").contains('/')) name else url
}

/** A paragraph's text and the images it shows on lines of their own, in order. */
internal sealed interface ParagraphPart {
    class Text(val nodes: List<ASTNode>) : ParagraphPart

    class Image(val node: ASTNode) : ParagraphPart
}

private val BLANK = setOf(MarkdownTokenTypes.WHITE_SPACE, MarkdownTokenTypes.HARD_LINE_BREAK)

/**
 * The parts of [paragraph] when some of its lines hold nothing but images, which are then shown
 * as images between the text; null when it has no such line. Images within text stay inline
 * (see [imageAnnotator]).
 */
internal fun imageParagraphParts(paragraph: ASTNode): List<ParagraphPart>? {
    // Most paragraphs have no image: nothing is allocated for them.
    if (paragraph.children.none { it.type == MarkdownElementTypes.IMAGE }) return null
    val parts = mutableListOf<ParagraphPart>()
    var text = mutableListOf<ASTNode>()
    var line = mutableListOf<ASTNode>()
    var found = false
    fun flushText() {
        val trimmed = text.dropWhile { it.type in BLANK || it.type == MarkdownTokenTypes.EOL }
            .dropLastWhile { it.type in BLANK || it.type == MarkdownTokenTypes.EOL }
        if (trimmed.isNotEmpty()) parts += ParagraphPart.Text(trimmed)
        text = mutableListOf()
    }
    fun endLine(eol: ASTNode?) {
        val content = line.filterNot { it.type in BLANK }
        if (content.isNotEmpty() && content.all { it.type == MarkdownElementTypes.IMAGE }) {
            flushText()
            content.forEach { parts += ParagraphPart.Image(it) }
            found = true
        } else {
            text += line
            if (eol != null) text += eol
        }
        line = mutableListOf()
    }
    paragraph.children.forEach { if (it.type == MarkdownTokenTypes.EOL) endLine(it) else line += it }
    endLine(null)
    flushText()
    return parts.takeIf { found }
}

internal const val IMAGE_ICON_KEY = "ocImageIcon"

/**
 * Images within text as an image icon and their name, a link to the image when it has a web
 * address: the renderer would otherwise leave an empty square for each.
 */
internal fun imageAnnotator(base: MarkdownAnnotator, linkStyles: TextLinkStyles, iconText: String): MarkdownAnnotator =
    markdownAnnotator(base.config) { content, child ->
        if (child.type != MarkdownElementTypes.IMAGE) return@markdownAnnotator base.annotate?.invoke(this, content, child) ?: false
        val url = child.resolveImageLink(content, null)
        val label = imageLabelOf(child.resolveImageAlt(content), url.orEmpty())
        appendInlineContent(IMAGE_ICON_KEY, iconText)
        append('\u00A0')
        // Inside a link the link's own target applies. The renderer builds a link's text from
        // copies of its nodes, which have no parent.
        val inLink = child.parent.let { it == null || it.type == MarkdownElementTypes.LINK_TEXT }
        if (url != null && !inLink && webAddressOf(url) != null) {
            withLink(LinkAnnotation.Url(url, linkStyles)) { append(label) }
        } else {
            append(label)
        }
        true
    }

/** The icon [imageAnnotator] puts before an image's name, in [color]. */
internal fun imageIconContent(color: Color): Pair<String, InlineTextContent> =
    IMAGE_ICON_KEY to InlineTextContent(Placeholder(1.2.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
        Icon(Icons.Outlined.Image, contentDescription = null, tint = color, modifier = Modifier.fillMaxSize())
    }

/** A paragraph with images on lines of their own (see [imageParagraphParts]). */
@Composable
internal fun ImageParagraph(content: String, node: ASTNode, parts: List<ParagraphPart>, style: TextStyle) {
    val settings = annotatorSettings()
    val references = LocalReferenceLinkHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        parts.forEach { part ->
            when (part) {
                is ParagraphPart.Text -> {
                    val text = buildAnnotatedString {
                        pushStyle(style.toSpanStyle())
                        buildMarkdownAnnotatedString(content, part.nodes, settings)
                        pop()
                    }
                    MarkdownText(content = text, node = node, style = style, sourceContent = content)
                }
                is ParagraphPart.Image -> MarkdownImage(
                    url = part.node.resolveImageLink(content, references).orEmpty(),
                    alt = part.node.resolveImageAlt(content),
                )
            }
        }
    }
}

/** Longest side, in pixels, images are decoded at: about the width of a phone screen. */
private const val DECODE_SIDE = 1600

/** Larger images are refused: decoding them would take too much memory even downsampled. */
private const val MAX_SOURCE_PIXELS = 40_000_000L

/**
 * Pixels of the images kept for messages scrolled back into view: about 24 MiB at four bytes a
 * pixel, two of the largest decoded images ([DECODE_SIDE] squared) or many smaller ones.
 */
private const val CACHE_PIXELS = 6_000_000L

private val MaxImageHeight = 360.dp
private val MaxCardWidth = 360.dp

/**
 * The power of two an image of [width] x [height] pixels is divided by so its longer side is at
 * most [maxSide]; null when it has no size or is too large to decode.
 */
internal fun markdownImageSampleSize(width: Int, height: Int, maxSide: Int): Int? {
    if (width <= 0 || height <= 0 || width.toLong() * height > MAX_SOURCE_PIXELS) return null
    var sample = 1
    while ((maxOf(width, height) + sample - 1) / sample > maxSide) sample *= 2
    return sample
}

/** Decodes an encoded image downsampled as [markdownImageSampleSize] says; null when it cannot. */
internal expect fun decodeMarkdownImage(bytes: ByteArray, maxSide: Int): ImageBitmap?

/**
 * The values put last, up to [maxPixels] in total as [pixelsOf] counts them; the least recently
 * used go first, and a value larger than the whole budget is not kept.
 */
internal class PixelBoundedCache<V : Any>(private val maxPixels: Long, private val pixelsOf: (V) -> Long) {
    // Least recently used first.
    private val entries = LinkedHashMap<String, V>()
    private var pixels = 0L

    fun get(key: String): V? = entries.remove(key)?.also { entries[key] = it }

    fun put(key: String, value: V) {
        entries.remove(key)?.let { pixels -= pixelsOf(it) }
        val size = pixelsOf(value)
        if (size > maxPixels) return
        // Tiny icons still retain a URL and platform bitmap, even at one pixel each.
        while (pixels + size > maxPixels || entries.size >= 64) {
            val eldest = entries.keys.first()
            pixels -= pixelsOf(entries.remove(eldest)!!)
        }
        entries[key] = value
        pixels += size
    }

    val keys: Set<String> get() = entries.keys
}

/**
 * Images shown recently, so a message scrolled back into view shows them without downloading
 * them again; one evicted has to be loaded (or tapped) again. Only used from the main thread.
 */
private val MarkdownImageCache = PixelBoundedCache<ImageBitmap>(CACHE_PIXELS) { it.width.toLong() * it.height }

private sealed interface ImageLoad {
    data object Waiting : ImageLoad
    data object Loading : ImageLoad
    data object Failed : ImageLoad
    class Ready(val bitmap: ImageBitmap) : ImageLoad
}

/**
 * A markdown image on a line of its own: as wide as it is up to the message width and
 * [MaxImageHeight] tall, keeping its proportions. Until it is shown, and when it cannot be, a
 * compact card with its name loads it on tap or opens its link.
 */
@Composable
internal fun MarkdownImage(url: String, alt: String?, modifier: Modifier = Modifier) {
    val loader = LocalPublicImageLoader.current
    val access = remember(url, loader) { imageAccessOf(url, canDownload = loader != null) }
    val downloadable = loader != null && (access == ImageAccess.Automatic || access == ImageAccess.OnTap)
    var attempt by remember(url, access) { mutableIntStateOf(if (access == ImageAccess.Automatic) 1 else 0) }
    // Keyed by the address: an image whose address changes (a message streaming in) never shows
    // the previous one, not even for the frame before the new load starts.
    val state = remember(url, loader) {
        mutableStateOf(
            MarkdownImageCache.get(url)?.let { ImageLoad.Ready(it) }
                ?: if (downloadable && attempt > 0) ImageLoad.Loading else ImageLoad.Waiting,
        )
    }
    LaunchedEffect(state, attempt) {
        if (state.value is ImageLoad.Ready) return@LaunchedEffect
        val cached = MarkdownImageCache.get(url)
        state.value = when {
            cached != null -> ImageLoad.Ready(cached)
            loader == null || !downloadable || attempt == 0 -> ImageLoad.Waiting
            else -> {
                state.value = ImageLoad.Loading
                val bitmap = loader.load(url)?.let { bytes -> withContext(Dispatchers.Default) { decodeMarkdownImage(bytes, DECODE_SIDE) } }
                if (bitmap == null) {
                    ImageLoad.Failed
                } else {
                    MarkdownImageCache.put(url, bitmap)
                    ImageLoad.Ready(bitmap)
                }
            }
        }
    }
    val load = state.value
    val uriHandler = LocalUriHandler.current
    val onOpen: (() -> Unit)? = if (access == ImageAccess.None) null else ({ runCatching { uriHandler.openUri(url) } })
    val ready = load as? ImageLoad.Ready
    if (ready != null) {
        LoadedImage(ready.bitmap, alt?.trim()?.takeIf { it.isNotEmpty() } ?: stringResource(Res.string.oc_markdown_image), onOpen, modifier)
    } else {
        ImageCard(
            label = imageLabelOf(alt, url),
            host = imageHostOf(url),
            load = load,
            access = access,
            onLoad = if (downloadable) ({ attempt += 1 }) else null,
            onOpen = onOpen,
            modifier = modifier,
        )
    }
}

@Composable
private fun LoadedImage(bitmap: ImageBitmap, description: String, onOpen: (() -> Unit)?, modifier: Modifier) {
    val shape = RoundedCornerShape(OcRadius.md)
    val openLabel = stringResource(Res.string.oc_markdown_image_open)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val aspect = bitmap.width.toFloat() / bitmap.height
        // Its pixels as dp, as a browser shows it, never wider than the message.
        var width = minOf(maxWidth, bitmap.width.dp)
        var height = width / aspect
        if (height > MaxImageHeight) {
            height = MaxImageHeight
            width = height * aspect
        }
        Image(
            bitmap = bitmap,
            contentDescription = description,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(width, height)
                .clip(shape)
                .then(if (onOpen != null) Modifier.clickable(onClickLabel = openLabel, role = Role.Image, onClick = onOpen) else Modifier)
                .testTag("markdown_image"),
        )
    }
}

@Composable
private fun ImageCard(
    label: String,
    host: String?,
    load: ImageLoad,
    access: ImageAccess,
    onLoad: (() -> Unit)?,
    onOpen: (() -> Unit)?,
    modifier: Modifier,
) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    val status = when {
        load == ImageLoad.Loading -> stringResource(Res.string.oc_markdown_image_loading)
        load == ImageLoad.Failed -> stringResource(Res.string.oc_markdown_image_failed)
        access == ImageAccess.OnTap && onLoad != null -> stringResource(Res.string.oc_markdown_image_tap_to_load)
        else -> null
    }
    // The card loads the image when it can, else opens its link; the button beside opens the link.
    val onClick = when {
        load == ImageLoad.Loading -> null
        onLoad != null -> onLoad
        else -> onOpen
    }
    val clickLabel = if (onClick === onLoad) stringResource(Res.string.oc_markdown_image_load) else stringResource(Res.string.oc_markdown_image_open)
    Row(
        modifier = modifier
            .widthIn(max = MaxCardWidth)
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(c.layer02)
            .border(1.dp, c.borderMuted, shape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick) else Modifier)
            .padding(start = OcSpacing.md, end = if (onOpen != null && onClick !== onOpen) 0.dp else OcSpacing.md)
            .testTag("markdown_image_card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        if (load == ImageLoad.Loading) {
            OcSpinner(size = 18.dp)
        } else {
            Icon(
                if (load == ImageLoad.Failed) Icons.Outlined.BrokenImage else Icons.Outlined.Image,
                contentDescription = null,
                tint = c.iconMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(Modifier.weight(1f, fill = false).padding(vertical = OcSpacing.xs)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = c.textBase, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val detail = listOfNotNull(host, status).joinToString(" · ")
            if (detail.isNotEmpty()) {
                Text(
                    detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        if (onOpen != null && onClick !== onOpen) {
            OcIconButton(
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = stringResource(Res.string.oc_markdown_image_open),
                onClick = onOpen,
                tint = c.iconMuted,
                iconSize = 18.dp,
                modifier = Modifier.testTag("markdown_image_open"),
            )
        }
    }
}
