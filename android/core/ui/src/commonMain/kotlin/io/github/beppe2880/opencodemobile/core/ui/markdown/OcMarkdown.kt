package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import com.mikepenz.markdown.compose.LocalMarkdownTypography
import com.mikepenz.markdown.compose.components.CurrentComponentsBridge
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownHighlightedCodeBlock
import com.mikepenz.markdown.compose.elements.MarkdownHighlightedCodeFence
import com.mikepenz.markdown.compose.elements.MarkdownTable
import com.mikepenz.markdown.compose.elements.MarkdownTableHeader
import com.mikepenz.markdown.compose.elements.MarkdownTableRow
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.model.DefaultMarkdownColors
import com.mikepenz.markdown.model.DefaultMarkdownTypography
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.MarkdownColors
import com.mikepenz.markdown.model.MarkdownTypography
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownInlineContent
import dev.snipme.highlights.Highlights
import io.github.beppe2880.opencodemobile.core.ui.resources.Res
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_markdown_copy_link
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_markdown_image
import io.github.beppe2880.opencodemobile.core.ui.text.TextHighlight
import io.github.beppe2880.opencodemobile.core.ui.text.searchRanges
import io.github.beppe2880.opencodemobile.core.ui.theme.OcColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcMarkdownPalette
import io.github.beppe2880.opencodemobile.core.ui.theme.OcMonoTypography
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.intellij.markdown.MarkdownElementTypes
import org.jetbrains.compose.resources.stringResource

/**
 * Renders assistant markdown with highlighted code fences (with copy header).
 * Parsing goes through [cache] so only the streaming message re-parses as it grows.
 */
@Composable
fun OcMarkdown(
    id: String,
    content: String,
    cache: MarkdownCache,
    modifier: Modifier = Modifier,
    /** Search matches to mark in the text; code blocks are not marked. */
    highlight: TextHighlight? = null,
    /** Called with a link's address when it is long pressed, to copy it; null leaves long presses alone. */
    onLinkLongPress: ((String) -> Unit)? = null,
    linkIcons: LinkIcons = LinkIcons.Off,
) {
    val colors = OcTheme.colors
    val typography = MaterialTheme.typography
    val mono = OcTheme.code
    val highlights = remember(colors.isDark, colors.syntax) {
        Highlights.Builder().theme(syntaxTheme(colors.syntax, colors.isDark))
    }
    // The active OpenCode theme's markdown colors; the app's own themes have none.
    val palette = colors.markdown
    val mdColors = remember(colors) { markdownColors(colors) }
    val parsed = cache.parsedFor(id, content)
    val formulas = parsed.formulas
    val growLines = formulas.any { !it.display }
    val mdTypography = remember(typography, colors, mono, growLines) { markdownTypography(typography, mono, colors, palette, growLines = growLines) }
    // The renderer lays out the paragraphs of a quote like any other, with the paragraph style of
    // the current typography: colored quotes provide one whose text is the quote style.
    val quoteTypography = remember(typography, colors, mono, growLines) {
        palette?.let { markdownTypography(typography, mono, colors, it, quoteText = true, growLines = growLines) }
    }
    val ranges = remember(parsed, highlight?.needle) { highlight?.let { searchRanges(parsed.text, it.needle) }.orEmpty() }
    val imageText = stringResource(Res.string.oc_markdown_image)
    val siteIcons = remember(parsed.text, linkIcons) {
        if (linkIcons == LinkIcons.Off) emptyMap() else linkIconContent(parsed.text, load = linkIcons == LinkIcons.Shown)
    }
    val annotator = remember(palette, formulas, mdTypography, mdColors, ranges, highlight, imageText, siteIcons.keys) {
        val base = mathAnnotator(if (palette != null) coloredAnnotator(palette) else markdownAnnotator(), formulas, mdTypography.inlineCode.toSpanStyle())
        val highlighted = if (highlight == null) base else highlightAnnotator(base, ranges, highlight)
        val images = imageAnnotator(highlighted, mdTypography.textLink, imageText)
        val links = if (siteIcons.isEmpty()) images else linkIconAnnotator(images, siteIcons)
        tableCodeAnnotator(links, mdTypography.inlineCode.copy(background = mdColors.inlineCodeBackground).toSpanStyle())
    }
    val mathContent = rememberMathInlineContent(formulas, mdTypography.paragraph, colors.isDark)
    val imageIconColor = mdTypography.textLink.style?.color?.takeIf { it.isSpecified } ?: colors.textAccent
    val inlineContent = markdownInlineContent(remember(mathContent, imageIconColor, siteIcons) { mathContent + imageIconContent(imageIconColor) + siteIcons })
    val viewConfiguration = LocalViewConfiguration.current
    val components = remember(highlights, quoteTypography, formulas, mathContent, viewConfiguration) {
        val defaultBlockQuote = CurrentComponentsBridge.blockQuote
        val defaultParagraph = CurrentComponentsBridge.paragraph
        markdownComponents(
            paragraph = { model ->
                val formula = soleDisplayFormula(model.content.substring(model.node.startOffset, model.node.endOffset), formulas)
                val imageParts = remember(model.node) { if (formula == null) imageParagraphParts(model.node) else null }
                when {
                    formula != null -> MathBlock(formula, typesetOf(formula, formulas, mathContent), model.typography.paragraph, model.typography.inlineCode)
                    imageParts != null -> ImageParagraph(model.content, model.node, imageParts, model.typography.paragraph)
                    else -> defaultParagraph(model)
                }
            },
            blockQuote = if (quoteTypography == null) {
                defaultBlockQuote
            } else {
                { model ->
                    CompositionLocalProvider(LocalMarkdownTypography provides quoteTypography) { defaultBlockQuote(model) }
                }
            },
            // Code blocks keep the screen's touch targets for their copy buttons; see inlineLinkTargets.
            codeFence = {
                val fence = remember(it.content, it.node) { it.content.substring(it.node.startOffset, it.node.endOffset) }
                val code = @Composable {
                    MarkdownHighlightedCodeFence(
                        content = it.content,
                        node = it.node,
                        style = it.typography.code,
                        highlightsBuilder = rememberOwnHighlights(highlights, fence),
                        showHeader = true,
                    )
                }
                val block = remember(fence) { fencedBlockOf(fence) }
                val mermaid = remember(fence) { mermaidFenceOf(fence) }
                val custom = block?.let { LocalFenceContent.current[block.language] }
                CompositionLocalProvider(LocalViewConfiguration provides viewConfiguration) {
                    when {
                        custom != null -> custom(block.source, block.closed)
                        mermaid != null -> MermaidBlock(mermaid, code)
                        else -> code()
                    }
                }
            },
            codeBlock = {
                val block = remember(it.content, it.node) { it.content.substring(it.node.startOffset, it.node.endOffset) }
                CompositionLocalProvider(LocalViewConfiguration provides viewConfiguration) {
                    MarkdownHighlightedCodeBlock(
                        content = it.content,
                        node = it.node,
                        style = it.typography.code,
                        highlightsBuilder = rememberOwnHighlights(highlights, block),
                        showHeader = true,
                    )
                }
            },
            // Cells wrap instead of being cut to one line: on a phone a cut cell cannot be read
            // even by scrolling the table sideways.
            table = {
                MarkdownTable(
                    content = it.content,
                    node = it.node,
                    style = it.typography.table,
                    headerBlock = { content, header, tableWidth, style ->
                        MarkdownTableHeader(content, header, tableWidth, style, maxLines = Int.MAX_VALUE, overflow = TextOverflow.Clip)
                    },
                    rowBlock = { content, row, tableWidth, style ->
                        MarkdownTableRow(
                            content, row, tableWidth, style,
                            verticalAlignment = Alignment.Top,
                            maxLines = Int.MAX_VALUE,
                            overflow = TextOverflow.Clip,
                        )
                    },
                )
            },
        )
    }
    val markdown = @Composable { markdownModifier: Modifier ->
        Markdown(
            state = parsed.state,
            colors = mdColors,
            typography = mdTypography,
            components = components,
            annotator = annotator,
            inlineContent = inlineContent,
            modifier = markdownModifier,
        )
    }
    val linkTargets = remember(viewConfiguration) { inlineLinkTargets(viewConfiguration) }
    CompositionLocalProvider(LocalViewConfiguration provides linkTargets) {
        if (onLinkLongPress == null) {
            markdown(modifier)
        } else {
            val press = remember { LinkLongPress() }
            // TalkBack cannot long press: the same copy is offered as a custom action per link.
            val copyLink = stringResource(Res.string.oc_markdown_copy_link)
            val links = remember(parsed) { copyableLinks(parsed) }
            val copyActions = Modifier.semantics {
                customActions = links.map { (url, label) ->
                    val name = if (links.size == 1) copyLink else "$copyLink: $label"
                    CustomAccessibilityAction(name) { onLinkLongPress(url); true }
                }
            }
            CompositionLocalProvider(LocalUriHandler provides rememberLinkUriHandler(press, onLinkLongPress)) {
                markdown(modifier.watchLongPress(press).then(if (links.isEmpty()) Modifier else copyActions))
            }
        }
    }
}

/**
 * [screen] without the minimum touch target. Compose grows a link's touch area to 48dp, about two
 * lines of text: a press on the line above or below a link then opened or copied it, and the text
 * there could not be selected. A link in a paragraph is as tall as its line, as in a TextView.
 */
private fun inlineLinkTargets(screen: ViewConfiguration): ViewConfiguration = object : ViewConfiguration by screen {
    override val minimumTouchTargetSize: DpSize get() = DpSize.Zero
}

private fun markdownColors(c: OcColors): MarkdownColors = DefaultMarkdownColors(
    text = c.markdown?.text ?: c.textBase,
    codeBackground = if (c.isDark) c.layer01 else c.layer02,
    inlineCodeBackground = c.layer02,
    dividerColor = c.markdown?.horizontalRule ?: c.borderBase,
    tableBackground = if (c.isDark) c.layer01 else c.layer02,
    // The renderer's own highlight colors; search matches are marked by [highlightAnnotator].
    highlightText = c.warning.fg,
    highlightBackground = c.warning.bg,
)

/**
 * The text styles of markdown; with a [palette] (an OpenCode theme) the text, headings, inline
 * code, link text, quotes, list markers and code block text take its colors like in the OpenCode
 * terminal app. [quoteText] gives the text the quote style, for the content of a quote: inline
 * code, links and (through the annotator) bold and italic text inside keep their own colors.
 */
internal fun markdownTypography(
    t: Typography,
    mono: OcMonoTypography,
    c: OcColors,
    palette: OcMarkdownPalette?,
    quoteText: Boolean = false,
    growLines: Boolean = false,
): MarkdownTypography {
    // A line with a tall formula (a fraction, a root) grows instead of being drawn over its neighbors.
    fun TextStyle.growing() = if (growLines) {
        copy(lineHeight = TextUnit.Unspecified)
    } else {
        this
    }
    // Inline code keeps its own size: lines grow when it is larger than the text can hold.
    val codeSize = t.bodyMedium.fontSize * 0.92f * mono.scale
    val codeLine = codeSize * CODE_LINE
    fun TextStyle.fitting() = if (mono.scale > 1f && lineHeight.isSp && codeLine > lineHeight) {
        copy(lineHeight = codeLine)
    } else {
        this
    }
    val body: TextStyle = t.bodyMedium.copy(color = c.textBase).fitting().growing()
    val inlineCode = body.merge(mono.code.copy(fontSize = codeSize))
    if (palette == null) {
        return DefaultMarkdownTypography(
            h1 = t.titleLarge,
            h2 = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            h3 = t.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            h4 = t.titleSmall,
            h5 = body,
            h6 = body,
            text = body,
            code = mono.codeSmall,
            inlineCode = inlineCode,
            quote = body.copy(color = c.textMuted),
            paragraph = body,
            ordered = body,
            bullet = body,
            list = body,
            textLink = TextLinkStyles(
                style = body.copy(color = c.textAccent, textDecoration = TextDecoration.Underline).toSpanStyle(),
            ),
            table = t.bodySmall.fitting().growing(),
        )
    }
    val paragraph = body.copy(color = palette.text)
    fun TextStyle.heading() = copy(color = palette.heading, fontWeight = FontWeight.Bold)
    val quote = paragraph.copy(color = palette.blockQuote, fontStyle = FontStyle.Italic)
    val text = if (quoteText) quote else paragraph
    return DefaultMarkdownTypography(
        h1 = t.titleLarge.heading().copy(textDecoration = TextDecoration.Underline),
        h2 = t.titleMedium.heading(),
        h3 = t.titleSmall.heading(),
        h4 = t.titleSmall.heading(),
        h5 = paragraph.heading(),
        h6 = paragraph.heading(),
        text = text,
        code = mono.codeSmall.copy(color = palette.codeBlock),
        inlineCode = inlineCode.copy(color = palette.inlineCode),
        quote = quote,
        paragraph = text,
        // The list renderers draw their marker (number or bullet) with these styles and the
        // item content as paragraphs.
        ordered = paragraph.copy(color = palette.listNumber),
        bullet = paragraph.copy(color = palette.listBullet),
        list = text,
        textLink = TextLinkStyles(
            style = paragraph.copy(color = palette.linkText, textDecoration = TextDecoration.Underline).toSpanStyle(),
        ),
        table = t.bodySmall.copy(color = palette.text).fitting().growing(),
    )
}

/** Line height of code relative to its size. */
private const val CODE_LINE = 1.4f

/**
 * Colors bold and italic text with [palette]. The renderer styles them itself (bold, italic)
 * without a hook for the color, so the color is pushed when it reaches the node and popped at its
 * closing delimiter, the node's last child: both styles then end at the same place.
 */
private fun coloredAnnotator(palette: OcMarkdownPalette): MarkdownAnnotator = markdownAnnotator { _, child ->
    when (child.type) {
        MarkdownElementTypes.STRONG -> pushStyle(SpanStyle(color = palette.strong, fontWeight = FontWeight.Bold))
        MarkdownElementTypes.EMPH -> pushStyle(SpanStyle(color = palette.emphasis, fontStyle = FontStyle.Italic))
        else -> {
            val parent = child.parent
            if (parent != null && parent.type in COLORED_SPANS && child === parent.children.lastOrNull()) pop()
        }
    }
    // The renderer still handles every node: it appends the text and its own bold or italic.
    false
}

private val COLORED_SPANS = setOf(MarkdownElementTypes.STRONG, MarkdownElementTypes.EMPH)

/**
 * The renderer writes the code and its language into the builder and colors it on another thread: a
 * builder shared by two blocks, or by two versions of one that streams, gives one the colors of the
 * other, past the end of its text.
 */
@Composable
private fun rememberOwnHighlights(shared: Highlights.Builder, code: String): Highlights.Builder = remember(shared, code) { shared.copy() }
