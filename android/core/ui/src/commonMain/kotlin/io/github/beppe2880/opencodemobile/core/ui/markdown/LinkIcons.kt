package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotator
import io.github.beppe2880.opencodemobile.core.domain.PublicSites
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaIndex
import io.github.beppe2880.opencodemobile.core.ui.components.OcSiteIcon
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.findChildOfType
import org.intellij.markdown.ast.getTextInNode
import org.intellij.markdown.flavours.gfm.GFMTokenTypes

/** Whether links in the text show the icon of their site. */
enum class LinkIcons {
    Off,

    /** The text is still being written: icons keep their room and nothing is downloaded. */
    Reserved,
    Shown,
}

private const val KEY = "ocSite:"

/** Not empty, as the renderer asks, and neither read aloud, nor visible in a copy, nor a place to break the line. */
private const val SILENT = "\u2060"

/** Puts the site's icon before each link to a public page. The line cannot break between the two. */
internal fun linkIconAnnotator(base: MarkdownAnnotator, icons: Map<String, InlineTextContent>): MarkdownAnnotator =
    markdownAnnotator(base.config) { content, child ->
        val key = linkUrlOf(content, child)?.let(::iconKeyOf)
        if (key != null && key in icons) {
            appendInlineContent(key, SILENT)
            append('\u00A0')
        }
        base.annotate?.invoke(this, content, child) ?: false
    }

private fun linkUrlOf(content: String, node: ASTNode): String? = when (node.type) {
    MarkdownElementTypes.INLINE_LINK ->
        // An image that is a link already has an icon of its own.
        if (node.findChildOfType(MarkdownElementTypes.LINK_TEXT)?.children.orEmpty().any { it.type == MarkdownElementTypes.IMAGE }) {
            null
        } else {
            node.findChildOfType(MarkdownElementTypes.LINK_DESTINATION)?.getTextInNode(content)?.toString()?.removeSurrounding("<", ">")
        }
    MarkdownElementTypes.AUTOLINK -> node.getTextInNode(content).toString().removeSurrounding("<", ">")
    // The renderer builds a link's text from copies of its nodes, which have no parent.
    GFMTokenTypes.GFM_AUTOLINK ->
        node.getTextInNode(content).toString().takeIf { node.parent != null && node.parent?.type != MarkdownElementTypes.LINK_TEXT }
    else -> null
}

private fun iconKeyOf(url: String): String? = PublicSites.hostOf(url)?.let { KEY + it }

/** The icons of the sites [text] links to, for [linkIconAnnotator]. */
internal fun linkIconContent(text: String, load: Boolean): Map<String, InlineTextContent> =
    SessionMediaIndex.linksIn(text).map { it.first }.filter(PublicSites::isPublic).mapNotNull { url -> iconKeyOf(url)?.let { it to url } }
        .distinctBy { it.first }
        .associate { (key, url) ->
            key to InlineTextContent(Placeholder(1.05.em, 1.05.em, PlaceholderVerticalAlign.TextCenter)) {
                OcSiteIcon(url, size = 16.dp, modifier = Modifier.fillMaxSize(), load = load)
            }
        }
