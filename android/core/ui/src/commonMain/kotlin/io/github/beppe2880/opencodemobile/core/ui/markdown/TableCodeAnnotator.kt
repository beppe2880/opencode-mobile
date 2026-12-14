package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import com.mikepenz.markdown.annotator.AnnotatorSettings
import com.mikepenz.markdown.annotator.DefaultAnnotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotator
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMTokenTypes

/**
 * Inline code in table cells without the spaces the renderer adds around it. In a paragraph they
 * pad the code background; at the start of a cell they push the code past the column's left edge,
 * and only the first line of a wrapped value. The code's own text goes through [base] as usual
 * (search matches included); everything outside table cells is left to [base].
 */
internal fun tableCodeAnnotator(base: MarkdownAnnotator, codeSpanStyle: SpanStyle): MarkdownAnnotator {
    lateinit var settings: AnnotatorSettings
    val annotator = markdownAnnotator(base.config) { content, child ->
        if (child.type == MarkdownElementTypes.CODE_SPAN && child.inTableCell() && child.children.size >= 2) {
            pushStyle(codeSpanStyle)
            // Without the opening and closing backticks, as the renderer does.
            buildMarkdownAnnotatedString(content, child.children.subList(1, child.children.size - 1), settings)
            pop()
            true
        } else {
            base.annotate?.invoke(this, content, child) ?: false
        }
    }
    // Only the code's leaf tokens are built with these settings: they hold no links.
    settings = DefaultAnnotatorSettings(
        linkTextSpanStyle = TextLinkStyles(),
        codeSpanStyle = codeSpanStyle,
        annotator = annotator,
        highlightSpanStyle = SpanStyle(),
    )
    return annotator
}

private fun ASTNode.inTableCell(): Boolean {
    var node = parent
    while (node != null) {
        if (node.type == GFMTokenTypes.CELL) return true
        node = node.parent
    }
    return false
}
