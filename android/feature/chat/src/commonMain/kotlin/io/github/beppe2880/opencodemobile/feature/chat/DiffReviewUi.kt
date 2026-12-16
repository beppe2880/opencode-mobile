package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextField
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_cancel
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_add_to_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_clear_selection
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_comment
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_count
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_delete
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_edit
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_editor_label
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_editor_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_empty_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_empty_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_explain
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_new_line
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_new_lines
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_old_line
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_old_lines
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_outdated
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_outdated_description
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_remove
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_save
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_status
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_with_old_line
import io.github.beppe2880.opencodemobile.feature.chat.resources.diff_review_with_old_lines
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** "Lines 12–14 (old lines 10–11)", or "Removed line 30" when no line is left in the new file. */
@Composable
internal fun reviewLocation(lines: List<DiffLine>): String {
    val old = lines.oldSpan()
    val new = lines.newSpan() ?: return when {
        old == null -> ""
        old.first == old.last -> stringResource(Res.string.diff_review_old_line, old.first)
        else -> stringResource(Res.string.diff_review_old_lines, old.first, old.last)
    }
    val place = if (new.first == new.last) {
        stringResource(Res.string.diff_review_new_line, new.first)
    } else {
        stringResource(Res.string.diff_review_new_lines, new.first, new.last)
    }
    return when {
        old == null || old == new -> place
        old.first == old.last -> stringResource(Res.string.diff_review_with_old_line, place, old.first)
        else -> stringResource(Res.string.diff_review_with_old_lines, place, old.first, old.last)
    }
}

/** Above the message box while review comments wait: their count, opening the list. */
@Composable
internal fun ReviewStatus(state: ChatState, onEvent: (ChatEvent) -> Unit) {
    val count = state.review.size
    if (count == 0) return
    OcChip(
        text = pluralStringResource(Res.plurals.diff_review_status, count, count),
        onClick = { onEvent(ChatEvent.ReviewSheet(true)) },
        leadingIcon = Icons.Outlined.RateReview,
        modifier = Modifier.testTag("chat_review_status"),
    )
}

/** Under the changes while lines are selected: where they are, Clear and Comment. */
@Composable
internal fun DiffSelectionBar(selection: DiffSelection, directory: String, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    val lines = remember(selection) { UnifiedDiff.parse(selection.patch).reviewLines(selection.range).orEmpty() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.layer01)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)
            .testTag("chat_review_selection"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                relativePath(selection.path, directory),
                style = OcTheme.mono.codeSmall,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.StartEllipsis,
            )
            Text(reviewLocation(lines), style = MaterialTheme.typography.labelMedium, color = c.textBase)
        }
        OcIconButton(
            icon = Icons.Outlined.Close,
            contentDescription = stringResource(Res.string.diff_review_clear_selection),
            onClick = { onEvent(ChatEvent.ClearDiffSelection) },
            modifier = Modifier.testTag("chat_review_selection_clear"),
        )
        OcButton(
            text = stringResource(Res.string.diff_review_comment),
            onClick = { onEvent(ChatEvent.CommentOnSelection) },
            leadingIcon = Icons.Outlined.AddComment,
            compact = true,
            modifier = Modifier.testTag("chat_review_comment"),
        )
    }
}

/** One comment under its file in the changes, or in the review list: tap to edit, × to remove. */
@Composable
internal fun ReviewNoteRow(note: ReviewNote, onEvent: (ChatEvent) -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    val editLabel = stringResource(Res.string.diff_review_edit)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, c.borderBase, shape)
            .background(c.bgBase)
            .clickable(role = Role.Button, onClickLabel = editLabel) { onEvent(ChatEvent.EditReviewNote(note.id)) }
            .padding(start = OcSpacing.sm)
            .testTag("chat_review_note_${note.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Column(Modifier.weight(1f).padding(vertical = OcSpacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                Text(reviewLocation(note.lines), style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                if (note.outdated) OutdatedBadge(note.id)
            }
            Text(note.comment, style = MaterialTheme.typography.bodySmall, color = c.textBase, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        OcIconButton(
            icon = Icons.Outlined.Close,
            contentDescription = stringResource(Res.string.diff_review_remove),
            onClick = { onEvent(ChatEvent.RemoveReviewNote(note.id)) },
            modifier = Modifier.testTag("chat_review_remove_${note.id}"),
        )
    }
}

@Composable
private fun OutdatedBadge(id: String) {
    val description = stringResource(Res.string.diff_review_outdated_description)
    OcBadge(
        stringResource(Res.string.diff_review_outdated),
        OcTheme.colors.warning,
        Modifier.semantics { contentDescription = description }.testTag("chat_review_outdated_$id"),
    )
}

/** Every review comment of the chat, by file, with their lines; "Add to message" puts them in the draft. */
@Composable
internal fun ReviewSheet(state: ChatState, onEvent: (ChatEvent) -> Unit) {
    val c = OcTheme.colors
    val notes = remember(state.review) { state.review.ordered() }
    OcBottomSheet(onDismiss = { onEvent(ChatEvent.ReviewSheet(false)) }, testTag = "chat_review_sheet") {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = OcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                        Text(
                            stringResource(Res.string.diff_review_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textBase,
                            modifier = Modifier.weight(1f),
                        )
                        if (notes.isNotEmpty()) {
                            Text(
                                pluralStringResource(Res.plurals.diff_review_count, notes.size, notes.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textMuted,
                                modifier = Modifier.testTag("chat_review_count"),
                            )
                        }
                    }
                    Text(stringResource(Res.string.diff_review_explain), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                }
            }
            if (notes.isEmpty()) {
                item(key = "empty") {
                    OcEmptyState(
                        icon = Icons.Outlined.RateReview,
                        title = stringResource(Res.string.diff_review_empty_title),
                        message = stringResource(Res.string.diff_review_empty_message),
                        modifier = Modifier.testTag("chat_review_empty"),
                    )
                }
            }
            itemsIndexed(notes, key = { _, note -> note.id }) { index, note ->
                Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    // The notes come by file: its path heads the first of them.
                    if (index == 0 || notes[index - 1].path != note.path) {
                        Text(
                            relativePath(note.path, state.directory),
                            style = OcTheme.mono.codeSmall,
                            color = c.textBase,
                            maxLines = 1,
                            overflow = TextOverflow.StartEllipsis,
                            modifier = Modifier.testTag("chat_review_file_${note.path}"),
                        )
                    }
                    DiffExcerpt(note.lines, maxHeight = 140.dp)
                    ReviewNoteRow(note, onEvent)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(OcSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            OcButton(
                text = stringResource(Res.string.diff_review_add_to_message),
                onClick = { onEvent(ChatEvent.AddReviewToDraft) },
                enabled = notes.isNotEmpty(),
                modifier = Modifier.weight(1f).testTag("chat_review_add_to_draft"),
            )
        }
    }
}

/** Writes or edits one comment, under the lines it is about; a dialog on wide screens. */
@Composable
internal fun ReviewEditorPanel(editor: ReviewEditor, directory: String, onEvent: (ChatEvent) -> Unit) {
    val dismiss = { onEvent(ChatEvent.CloseReviewEditor) }
    val size = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val wide = with(density) { size.width.toDp() >= 600.dp }
    val maxHeight = with(density) { size.height.toDp() * 0.85f }
    if (wide) {
        Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                color = OcTheme.colors.bgBase,
                shape = RoundedCornerShape(OcRadius.sheet),
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().testTag("chat_review_editor").exposeTestTags(),
            ) {
                ReviewEditorContent(editor, directory, onEvent, Modifier.heightIn(max = maxHeight))
            }
        }
    } else {
        OcBottomSheet(onDismiss = dismiss, testTag = "chat_review_editor") {
            ReviewEditorContent(editor, directory, onEvent, Modifier.heightIn(max = maxHeight).windowInsetsPadding(WindowInsets.navigationBars))
        }
    }
}

@Composable
private fun ReviewEditorContent(editor: ReviewEditor, directory: String, onEvent: (ChatEvent) -> Unit, modifier: Modifier) {
    val c = OcTheme.colors
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        modifier = modifier.imePadding().padding(OcSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.diff_review_editor_title),
                style = MaterialTheme.typography.titleMedium,
                color = c.textBase,
                modifier = Modifier.weight(1f),
            )
            if (editor.noteId != null) {
                OcIconButton(
                    icon = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(Res.string.diff_review_delete),
                    onClick = { onEvent(ChatEvent.RemoveReviewNote(editor.noteId)) },
                    tint = c.danger.fg,
                    modifier = Modifier.testTag("chat_review_editor_delete"),
                )
            }
        }
        Text(
            relativePath(editor.path, directory),
            style = OcTheme.mono.codeSmall,
            color = c.textMuted,
            maxLines = 1,
            overflow = TextOverflow.StartEllipsis,
        )
        Text(reviewLocation(editor.lines), style = MaterialTheme.typography.labelMedium, color = c.textBase)
        DiffExcerpt(
            editor.lines,
            maxHeight = 160.dp,
            modifier = Modifier.weight(1f, fill = false).testTag("chat_review_editor_excerpt"),
        )
        OcTextField(
            value = editor.comment,
            onValueChange = { onEvent(ChatEvent.ReviewCommentChanged(it)) },
            label = stringResource(Res.string.diff_review_editor_label),
            singleLine = false,
            minLines = 3,
            maxLines = 8,
            modifier = Modifier.focusRequester(focus).testTag("chat_review_editor_field"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            OcButton(
                text = stringResource(UiRes.string.oc_cancel),
                onClick = { onEvent(ChatEvent.CloseReviewEditor) },
                variant = OcButtonVariant.Secondary,
                modifier = Modifier.weight(1f).testTag("chat_review_editor_cancel"),
            )
            OcButton(
                text = stringResource(Res.string.diff_review_save),
                onClick = { onEvent(ChatEvent.SaveReviewNote) },
                enabled = editor.comment.isNotBlank(),
                leadingIcon = if (editor.noteId != null) Icons.Outlined.Edit else Icons.Outlined.AddComment,
                modifier = Modifier.weight(1f).testTag("chat_review_editor_save"),
            )
        }
    }
}
