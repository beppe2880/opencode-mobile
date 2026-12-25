package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLine
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLineKind
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLineLabels
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLineRow
import io.github.beppe2880.opencodemobile.core.ui.diff.UnifiedDiff
import io.github.beppe2880.opencodemobile.core.ui.diff.isDiffLineCut
import io.github.beppe2880.opencodemobile.core.ui.diff.numberWidth
import io.github.beppe2880.opencodemobile.core.ui.platform.TextClipboard
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberTextClipboard
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_copied
import io.github.beppe2880.opencodemobile.core.ui.selection.OcSelectionContainer
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_added
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_copy_full
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_deleted
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_lines_cut
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_more_lines
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_stats
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_diff_written
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_open_file
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_show_less
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_line_commented
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_line_selected
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_select_line
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

private const val DIFF_MAX_LINES = 2_000

/** Android refuses a clip of about 1 MB (two bytes per character) by throwing. */
private const val MAX_COPIED_CHARS = 400_000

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
    clipboard: TextClipboard = rememberTextClipboard(),
) {
    val c = OcTheme.colors
    val lines = remember(diff.patch) { UnifiedDiff.parse(diff.patch) }
    val previewLines = LocalDiffLines.current
    val shown = if (full) lines.take(DIFF_MAX_LINES) else lines.take(previewLines)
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
                        OcSelectionContainer {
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
        if (remember(lines, shown.size) { shown.any(::isDiffLineCut) }) CutLinesRow(diff, clipboard)
        if (hidden > 0 || (full && lines.size > previewLines)) {
            Text(
                text = if (hidden > 0) pluralStringResource(Res.plurals.chat_diff_more_lines, hidden, hidden) else stringResource(Res.string.chat_show_less),
                style = MaterialTheme.typography.labelMedium,
                color = c.textAccent,
                modifier = Modifier
                    .clickable(role = Role.Button, enabled = !full || lines.size > previewLines, onClick = onToggleFull)
                    .heightIn(min = 40.dp)
                    .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.sm)
                    .testTag("chat_diff_more_${diff.path}"),
            )
        }
    }
}

/** Says that lines of [diff] are shown without their end, and copies it whole. */
@Composable
private fun CutLinesRow(diff: FileDiff, clipboard: TextClipboard) {
    val c = OcTheme.colors
    val scope = rememberCoroutineScope()
    var copied by remember(diff.patch) { mutableStateOf(false) }
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = OcSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.chat_diff_lines_cut),
            style = MaterialTheme.typography.labelMedium,
            color = c.textMuted,
            modifier = Modifier.padding(vertical = OcSpacing.sm),
        )
        if (diff.patch.length <= MAX_COPIED_CHARS) {
            Text(
                text = stringResource(if (copied) UiRes.string.oc_copied else Res.string.chat_diff_copy_full),
                style = MaterialTheme.typography.labelMedium,
                color = c.textAccent,
                modifier = Modifier
                    .clickable(role = Role.Button) {
                        scope.launch {
                            clipboard.setText(diff.patch)
                            copied = true
                        }
                    }
                    .heightIn(min = 40.dp)
                    .wrapContentHeight()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("chat_diff_copy_${diff.path}"),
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
@Composable
internal fun diffShownLines(full: Boolean): Int = if (full) DIFF_MAX_LINES else LocalDiffLines.current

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
