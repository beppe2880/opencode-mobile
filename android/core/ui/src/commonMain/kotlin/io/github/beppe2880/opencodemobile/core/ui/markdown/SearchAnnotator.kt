package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.ui.text.withStyle
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.utils.getUnescapedTextInNode
import io.github.beppe2880.opencodemobile.core.ui.text.TextHighlight
import org.intellij.markdown.MarkdownTokenTypes

/**
 * Marks the search matches [ranges] (offsets in the parsed text) in its plain text and the spaces
 * between words, so a match spanning words is marked whole; the match numbered
 * [TextHighlight.current] takes the current style. Text the renderer changes (escapes, formula
 * placeholders) and everything else is left to [base].
 */
internal fun highlightAnnotator(base: MarkdownAnnotator, ranges: List<IntRange>, highlight: TextHighlight): MarkdownAnnotator {
    if (ranges.isEmpty()) return base
    return markdownAnnotator(base.config) { content, child ->
        if (child.type == MarkdownTokenTypes.TEXT || child.type == MarkdownTokenTypes.WHITE_SPACE) {
            val start = child.startOffset
            val end = child.endOffset
            val first = ranges.indexOfFirst { it.last >= start }
            if (first >= 0 && ranges[first].first < end) {
                val raw = content.substring(start, end)
                val plain = child.type == MarkdownTokenTypes.WHITE_SPACE || child.getUnescapedTextInNode(content) == raw
                if (plain && raw.none { placeholderIndex(it) >= 0 }) {
                    var at = start
                    var index = first
                    while (index < ranges.size && ranges[index].first < end) {
                        val range = ranges[index]
                        val from = maxOf(range.first, start)
                        val to = minOf(range.last + 1, end)
                        if (from > at) append(content, at, from)
                        val style = if (index == highlight.current) highlight.currentMatch else highlight.match
                        withStyle(style) { append(content, from, to) }
                        at = to
                        index++
                    }
                    if (at < end) append(content, at, end)
                    return@markdownAnnotator true
                }
            }
        }
        base.annotate?.invoke(this, content, child) ?: false
    }
}
