package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.text.MAX_UNWRAPPED_LINE_CHARS
import io.github.beppe2880.opencodemobile.core.ui.text.clipUnwrapped
import io.github.beppe2880.opencodemobile.core.ui.theme.OcColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_added
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_deleted
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_more_lines
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_stats
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_written
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_open_file
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_show_less
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_line_commented
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_line_selected
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_select_line
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val DIFF_PREVIEW_LINES = 60
private const val DIFF_MAX_LINES = 2_000

/** "+12 −3" in success/danger colors, announced as a sentence. */
@Composable
internal fun DiffStats(additions: Int, deletions: Int, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val description = stringResource(Res.string.chat_diff_stats, additions, deletions)
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = c.success.fg)) { append("+$additions") }
            append(" ")
            withStyle(SpanStyle(color = c.danger.fg)) { append("−$deletions") }
        },
        style = OcTheme.mono.codeSmall,
        maxLines = 1,
        modifier = modifier.semantics { contentDescription = description },
    )
}

/** Red/green unified diff of one file with old/new line numbers, like the OpenCode UI. */
@Composable
internal fun FileDiffView(
    diff: FileDiff,
    directory: String,
    full: Boolean,
    onToggleFull: () -> Unit,
    modifier: Modifier = Modifier,
    /** False when the path and stats already show right above. */
    showHeader: Boolean = true,
    /** Shows an open button in the header. */
    onOpenFile: (() -> Unit)? = null,
    /** Lines can be tapped to comment on them; null for a read-only diff. */
    marks: DiffLineMarks? = null,
) {
    val c = OcTheme.colors
    val lines = remember(diff.patch) { UnifiedDiff.parse(diff.patch) }
    val shown = if (full) lines.take(DIFF_MAX_LINES) else lines.take(DIFF_PREVIEW_LINES)
    val hidden = lines.size - shown.size
    val numberWidth = remember(lines) { lines.numberWidth() }
    val labels = marks?.let {
        DiffLineLabels(
            select = stringResource(Res.string.diff_review_select_line),
            selected = stringResource(Res.string.diff_review_line_selected),
            commented = stringResource(Res.string.diff_review_line_commented),
        )
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OcRadius.md))
            .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.md))
            .background(c.layer01),
    ) {
        if (showHeader) {
            FileDiffHeader(
                diff,
                directory,
                Modifier
                    .fillMaxWidth()
                    .padding(start = OcSpacing.sm, end = if (onOpenFile != null) 0.dp else OcSpacing.sm)
                    .padding(vertical = OcSpacing.xs),
                onOpenFile = onOpenFile,
            )
        }
        // Comments show right under their last line: the lines between them scroll sideways as one block.
        val breaks = marks?.notesAfter?.keys?.filter { it < shown.size }?.sorted().orEmpty()
        val blocks = (breaks + shown.lastIndex).distinct().filter { it >= 0 }
        var from = 0
        blocks.forEach { end ->
            val range = from..end
            from = end + 1
            if (!range.isEmpty()) {
                key(range.first) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val viewport = maxWidth
                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .widthIn(min = viewport)
                                    .width(IntrinsicSize.Max),
                            ) {
                                for (index in range) {
                                    val line = shown[index]
                                    if (marks != null && labels != null && line.kind != DiffLineKind.Hunk) {
                                        DiffLineRow(
                                            line,
                                            numberWidth,
                                            c,
                                            selected = index in (marks.selected ?: IntRange.EMPTY),
                                            commented = index in marks.commented,
                                            labels = labels,
                                            onClick = { marks.onLine(index) },
                                            modifier = Modifier.testTag("chat_diff_line_${diff.path}_$index"),
                                        )
                                    } else {
                                        DiffLineRow(line, numberWidth, c)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (end in breaks) marks?.notesAfter?.get(end)?.forEach { note -> key(note.id) { marks.noteContent(note) } }
        }
        if (hidden > 0 || (full && lines.size > DIFF_PREVIEW_LINES)) {
            Text(
                text = if (hidden > 0) pluralStringResource(Res.plurals.chat_diff_more_lines, hidden, hidden) else stringResource(Res.string.chat_show_less),
                style = MaterialTheme.typography.labelMedium,
                color = c.textAccent,
                modifier = Modifier
                    .clickable(role = Role.Button, enabled = !full || lines.size > DIFF_PREVIEW_LINES, onClick = onToggleFull)
                    .heightIn(min = 40.dp)
                    .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.sm)
                    .testTag("chat_diff_more_${diff.path}"),
            )
        }
    }
}

/** Path relative to [directory], status and line counts of one changed file. */
@Composable
internal fun FileDiffHeader(diff: FileDiff, directory: String, modifier: Modifier = Modifier, onOpenFile: (() -> Unit)? = null) {
    val c = OcTheme.colors
    val path = relativePath(diff.path, directory)
    val statusLabel = when (diff.status) {
        "added" -> stringResource(Res.string.chat_diff_added)
        "deleted" -> stringResource(Res.string.chat_diff_deleted)
        FileDiff.WRITTEN -> stringResource(Res.string.chat_diff_written)
        else -> null
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Text(
            text = path,
            style = OcTheme.mono.codeSmall,
            color = c.textBase,
            maxLines = 1,
            overflow = TextOverflow.StartEllipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        statusLabel?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = c.textFaint) }
        DiffStats(diff.additions, diff.deletions)
        if (onOpenFile != null) {
            OcIconButton(
                icon = Icons.Outlined.FileOpen,
                contentDescription = stringResource(Res.string.chat_open_file),
                onClick = onOpenFile,
                modifier = Modifier.size(36.dp).testTag("chat_diff_open_${diff.path}"),
            )
        }
    }
}

/**
 * What the changes sheet adds to a diff: the [selected] and [commented] line indices, taps on
 * lines, and the comments shown right under their last line ([notesAfter], by that line's index).
 */
internal class DiffLineMarks(
    val selected: IntRange?,
    val commented: Set<Int>,
    val notesAfter: Map<Int, List<ReviewNote>> = emptyMap(),
    val noteContent: @Composable (ReviewNote) -> Unit = {},
    val onLine: (Int) -> Unit,
)

/** How many lines of a diff [FileDiffView] shows. */
internal fun diffShownLines(full: Boolean): Int = if (full) DIFF_MAX_LINES else DIFF_PREVIEW_LINES

private class DiffLineLabels(val select: String, val selected: String, val commented: String)

private fun List<DiffLine>.numberWidth(): Int = (maxOfOrNull { maxOf(it.oldLine ?: 0, it.newLine ?: 0) } ?: 0).toString().length

/**
 * One line rendered as a single Text: line numbers, marker and content over a tinted row. With
 * [onClick] the line can be tapped to comment on it: taller, tinted while [selected], and with a
 * bar along its start edge when [commented].
 */
@Composable
private fun DiffLineRow(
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
        style = OcTheme.mono.codeSmall,
        softWrap = false,
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .then(if (bar != null) Modifier.drawBehind { drawRect(bar, size = Size(3.dp.toPx(), size.height)) } else Modifier)
            .then(interactive)
            .padding(horizontal = OcSpacing.sm, vertical = if (onClick != null) 4.dp else 1.dp),
    )
}

/** The commented [lines] of a review note, as the diff showed them. */
@Composable
internal fun DiffExcerpt(lines: List<DiffLine>, maxHeight: Dp, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val numberWidth = remember(lines) { lines.numberWidth() }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .clip(RoundedCornerShape(OcRadius.sm))
            .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.sm))
            .background(c.layer01),
    ) {
        val viewport = maxWidth
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .widthIn(min = viewport)
                .width(IntrinsicSize.Max),
        ) {
            lines.forEach { DiffLineRow(it, numberWidth, c) }
        }
    }
}

/**
 * The content of [line] as drawn: tabs as four spaces, cut to [MAX_UNWRAPPED_LINE_CHARS] because
 * lines are not wrapped and the diff column measures its widest line (minified code or an inline
 * SVG can hold hundreds of thousands of characters on one line).
 */
internal fun diffLineContent(line: DiffLine): String =
    if (line.kind == DiffLineKind.Hunk) line.text.clipUnwrapped() else line.text.replace("\t", "    ").clipUnwrapped()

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

@PreviewLightDark
@Composable
private fun FileDiffViewPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        FileDiffView(
            diff = FileDiff(
                path = "android/core/domain/Session.kt",
                status = "modified",
                additions = 2,
                deletions = 1,
                patch = """
                    @@ -10,4 +10,5 @@
                     data class Session(
                    -    val id: String,
                    +    val id: SessionId,
                    +    val title: String,
                         val directory: String,
                """.trimIndent(),
            ),
            directory = "",
            full = false,
            onToggleFull = {},
            modifier = Modifier.padding(OcSpacing.md),
        )
    }
}
