package io.github.beppe2880.opencodemobile.core.ui.diff

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.text.MAX_UNWRAPPED_LINE_CHARS
import io.github.beppe2880.opencodemobile.core.ui.text.cells
import io.github.beppe2880.opencodemobile.core.ui.text.clipUnwrapped
import io.github.beppe2880.opencodemobile.core.ui.text.isClippedUnwrapped
import io.github.beppe2880.opencodemobile.core.ui.theme.OcColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme

/** What screen readers say about a line that can be tapped: the action, and its states. */
class DiffLineLabels(val select: String, val selected: String, val commented: String)

/** Digits of the largest line number, so the numbers of every row take the same room. */
fun List<DiffLine>.numberWidth(): Int = (maxOfOrNull { maxOf(it.oldLine ?: 0, it.newLine ?: 0) } ?: 0).toString().length

/**
 * One line rendered as a single Text: line numbers, marker and content over a tinted row. With
 * [onClick] the line can be tapped to comment on it: taller, tinted while [selected], and with a
 * bar along its start edge when [commented].
 */
@Composable
fun DiffLineRow(
    line: DiffLine,
    numberWidth: Int,
    c: OcColors,
    selected: Boolean = false,
    commented: Boolean = false,
    labels: DiffLineLabels? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val background = when {
        selected -> c.info.bg
        else -> when (line.kind) {
            DiffLineKind.Added -> c.diff.addedBackground
            DiffLineKind.Removed -> c.diff.removedBackground
            DiffLineKind.Hunk -> c.diff.hunkBackground
            DiffLineKind.Context -> c.diff.contextBackground
        }
    }
    // Only comments draw the bar, so a selection over commented lines still shows them.
    val bar = c.bgAccent.takeIf { commented }
    val interactive = if (onClick != null && labels != null) {
        val state = listOfNotNull(labels.selected.takeIf { selected }, labels.commented.takeIf { commented }).joinToString(", ")
        Modifier
            .clickable(onClickLabel = labels.select, onClick = onClick)
            .semantics { if (state.isNotEmpty()) stateDescription = state }
    } else {
        Modifier
    }
    Text(
        text = remember(line, numberWidth, c) { diffLineText(line, numberWidth, c) },
        style = OcTheme.code.codeSmall,
        softWrap = false,
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .then(if (bar != null) Modifier.drawBehind { drawRect(bar, size = Size(3.dp.toPx(), size.height)) } else Modifier)
            .then(interactive)
            .padding(horizontal = OcSpacing.sm, vertical = if (onClick != null) 4.dp else 1.dp),
    )
}

/**
 * The content of [line] as drawn: tabs as four spaces, cut to [MAX_UNWRAPPED_LINE_CHARS] because
 * lines are not wrapped and the diff column measures its widest line (minified code or an inline
 * SVG can hold hundreds of thousands of characters on one line).
 */
fun diffLineContent(line: DiffLine): String = wholeContent(line).clipUnwrapped()

/** Whether [line] is drawn without its end: see [diffLineContent]. */
fun isDiffLineCut(line: DiffLine): Boolean = wholeContent(line).isClippedUnwrapped()

private fun wholeContent(line: DiffLine): String = if (line.kind == DiffLineKind.Hunk) line.text else line.text.replace("\t", "    ")

/** Monospace cells [line] takes when drawn with [numberWidth], to size a list that scrolls sideways without measuring every line. */
fun diffLineColumns(line: DiffLine, numberWidth: Int): Int {
    val content = diffLineContent(line).sumOf { it.cells() }
    // Both numbers, the space between them, the gap after them and the marker.
    return if (line.kind == DiffLineKind.Hunk) content else 2 * numberWidth + 5 + content
}

private fun diffLineText(line: DiffLine, numberWidth: Int, c: OcColors): AnnotatedString = buildAnnotatedString {
    if (line.kind == DiffLineKind.Hunk) {
        withStyle(SpanStyle(color = c.diff.hunkText)) { append(diffLineContent(line)) }
        return@buildAnnotatedString
    }
    withStyle(SpanStyle(color = c.diff.lineNumber)) {
        append((line.oldLine?.toString() ?: "").padStart(numberWidth))
        append(" ")
        append((line.newLine?.toString() ?: "").padStart(numberWidth))
        append("  ")
    }
    when (line.kind) {
        DiffLineKind.Added -> withStyle(SpanStyle(color = c.diff.added)) { append("+ ") }
        DiffLineKind.Removed -> withStyle(SpanStyle(color = c.diff.removed)) { append("- ") }
        else -> append("  ")
    }
    withStyle(SpanStyle(color = c.diff.text)) { append(diffLineContent(line)) }
}
