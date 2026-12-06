package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcConfirmDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextInputDialog
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_cancel
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_close
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_retry
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_create
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_creating
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_current
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_destination_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_empty
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_force_remove
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_force_warning
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_loading
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_main
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_move_chat
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_move_queued
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_name
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_new_chat
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_no_matches
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_opening
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_refresh
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_remove
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_remove_confirm
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_remove_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_removing
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_search
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_worktrees_title
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
internal fun WorktreePickerSheet(
    state: WorktreePickerState,
    onEvent: (WorktreePickerEvent) -> Unit,
    movePending: Boolean,
) {
    val c = OcTheme.colors
    val busy = state.operation != null
    val dismiss = { onEvent(WorktreePickerEvent.Dismiss) }
    OcBottomSheet(onDismiss = dismiss, testTag = "chat_worktree_sheet", dismissEnabled = !busy) {
        var searchOpen by rememberSaveable { mutableStateOf(false) }
        var query by rememberSaveable { mutableStateOf("") }
        val searchFocus = remember { FocusRequester() }
        val focus = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val hideKeyboard = {
            focus.clearFocus()
            keyboard?.hide()
        }
        LaunchedEffect(searchOpen) {
            if (searchOpen && searchFocus.requestFocus()) keyboard?.show()
        }
        Column(Modifier.fillMaxWidth().padding(start = OcSpacing.lg, end = OcSpacing.lg, bottom = OcSpacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.chat_worktrees_title),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                OcIconButton(
                    Icons.Outlined.Search,
                    stringResource(Res.string.chat_worktrees_search),
                    {
                        if (searchOpen) {
                            hideKeyboard()
                            query = ""
                        }
                        searchOpen = !searchOpen
                    },
                    Modifier.testTag("worktree_search_button").semantics { selected = searchOpen },
                    enabled = !busy && state.inventory != null,
                    tint = if (searchOpen) c.textAccent else c.iconBase,
                )
                OcIconButton(
                    Icons.Outlined.Refresh,
                    stringResource(Res.string.chat_worktrees_refresh),
                    { onEvent(WorktreePickerEvent.Refresh) },
                    Modifier.testTag("worktree_refresh_button"),
                    enabled = !busy,
                )
                OcIconButton(
                    Icons.Outlined.Close,
                    stringResource(UiRes.string.oc_close),
                    dismiss,
                    Modifier.testTag("worktree_close_button"),
                    enabled = !busy,
                )
            }
            Text(stringResource(Res.string.chat_worktrees_hint), color = c.textMuted, style = MaterialTheme.typography.bodyMedium)
            if (movePending) {
                Text(
                    stringResource(Res.string.chat_worktrees_move_queued),
                    modifier = Modifier.padding(top = OcSpacing.sm).testTag("worktree_move_pending"),
                    color = c.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (searchOpen) {
                OcSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = stringResource(Res.string.chat_worktrees_search),
                    modifier = Modifier.padding(top = OcSpacing.sm).focusRequester(searchFocus).testTag("worktree_search_field"),
                    enabled = !busy,
                    keyboardActions = KeyboardActions(onSearch = { hideKeyboard() }),
                    clearTestTag = "worktree_search_clear",
                )
            }
            state.operation?.let { operation ->
                val label = when (operation) {
                    WorktreeOperation.Loading, WorktreeOperation.Refreshing -> Res.string.chat_worktrees_loading
                    WorktreeOperation.Creating -> Res.string.chat_worktrees_creating
                    WorktreeOperation.Removing -> Res.string.chat_worktrees_removing
                    WorktreeOperation.Opening -> Res.string.chat_worktrees_opening
                }
                Text(stringResource(label), Modifier.padding(top = OcSpacing.md), color = c.textMuted)
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = OcSpacing.sm).testTag("worktree_progress"))
            }
            state.error?.let { error ->
                Text(error.resolve(), Modifier.padding(top = OcSpacing.md).testTag("worktree_error"), color = c.danger.fg)
                if (state.inventory == null) {
                    OcButton(
                        text = stringResource(UiRes.string.oc_retry),
                        onClick = { onEvent(WorktreePickerEvent.Reload) },
                        modifier = Modifier.testTag("worktree_retry_button"),
                        variant = OcButtonVariant.Secondary,
                    )
                }
                if (state.forceCandidate?.let(state::canRemove) == true) {
                    TextButton(
                        onClick = {
                            hideKeyboard()
                            onEvent(WorktreePickerEvent.RequestForceRemove)
                        },
                        modifier = Modifier.align(Alignment.End).testTag("worktree_force_button"),
                        enabled = !busy,
                    ) {
                        Text(stringResource(Res.string.chat_worktrees_force_remove), color = c.danger.fg)
                    }
                }
            }
            val choices = state.choices
            val matches = choices.matchingWorktrees(query, state.branches)
            val current = state.currentWorktree
            if (state.inventory != null && matches.isEmpty()) {
                val message = if (choices.isEmpty()) Res.string.chat_worktrees_empty else Res.string.chat_worktrees_no_matches
                Text(
                    stringResource(message),
                    Modifier.padding(vertical = OcSpacing.md).testTag("worktree_empty"),
                    color = c.textMuted,
                )
            }
            LazyColumn(Modifier.heightIn(max = 280.dp).padding(vertical = OcSpacing.sm)) {
                items(matches, key = { it.value }) { (index, directory) ->
                    val isCurrent = current == directory
                    val label = directory.worktreeName()
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.weight(1f).heightIn(min = 60.dp).testTag("worktree_choice_$index")
                                .clickable(enabled = !busy, role = Role.Button) {
                                    hideKeyboard()
                                    onEvent(WorktreePickerEvent.Choose(directory))
                                }
                                .padding(vertical = OcSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                val place = when {
                                    isCurrent -> stringResource(Res.string.chat_worktrees_current)
                                    directory == state.inventory?.root -> stringResource(Res.string.chat_worktrees_main)
                                    else -> directory
                                }
                                // The header shows the branch, so the row names it too.
                                val detail = state.branches[directory]?.let { "$it · $place" } ?: place
                                Text(
                                    detail,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textMuted,
                                )
                            }
                            if (isCurrent) {
                                // Same box and size as the remove button, so both icons share one column.
                                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(20.dp), tint = c.textAccent)
                                }
                            }
                        }
                        if (state.canRemove(directory)) {
                            OcIconButton(
                                Icons.Outlined.DeleteOutline,
                                stringResource(Res.string.chat_worktrees_remove, label),
                                {
                                    hideKeyboard()
                                    onEvent(WorktreePickerEvent.RequestRemove(directory))
                                },
                                Modifier.testTag("worktree_remove_$index"),
                                enabled = !busy,
                            )
                        }
                    }
                }
            }
            OcButton(
                stringResource(Res.string.chat_worktrees_create),
                {
                    hideKeyboard()
                    onEvent(WorktreePickerEvent.RequestCreate)
                },
                Modifier.fillMaxWidth().testTag("worktree_create_button"),
                enabled = !busy && state.inventory != null,
                leadingIcon = Icons.Outlined.Add,
            )
        }
    }

    val dismissDialog = { onEvent(WorktreePickerEvent.DismissDialog) }
    state.destination?.let { directory ->
        AlertDialog(
            onDismissRequest = dismissDialog,
            modifier = Modifier.exposeTestTags().testTag("worktree_destination_dialog"),
            shape = RoundedCornerShape(OcRadius.xl),
            containerColor = c.bgBase,
            titleContentColor = c.textBase,
            title = { Text(directory.worktreeName()) },
            text = {
                Column(
                    Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    Text(directory, color = c.textMuted, style = MaterialTheme.typography.bodySmall)
                    Text(
                        stringResource(Res.string.chat_worktrees_destination_hint),
                        color = c.textMuted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (state.canMoveTo(directory)) {
                        OcButton(
                            stringResource(Res.string.chat_worktrees_move_chat),
                            { onEvent(WorktreePickerEvent.MoveSession) },
                            Modifier.fillMaxWidth().testTag("worktree_destination_move"),
                            variant = OcButtonVariant.Secondary,
                            enabled = !movePending,
                        )
                    }
                    OcButton(
                        stringResource(Res.string.chat_worktrees_new_chat),
                        { onEvent(WorktreePickerEvent.StartSession) },
                        Modifier.fillMaxWidth().testTag("worktree_destination_new"),
                        variant = OcButtonVariant.Secondary,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = dismissDialog, modifier = Modifier.testTag("worktree_destination_cancel")) {
                    Text(stringResource(UiRes.string.oc_cancel), color = c.textMuted)
                }
            },
        )
    }
    if (state.creating) {
        OcTextInputDialog(
            title = stringResource(Res.string.chat_worktrees_create),
            initialValue = "",
            confirmLabel = stringResource(Res.string.chat_worktrees_create),
            onConfirm = { onEvent(WorktreePickerEvent.Create(it)) },
            onDismiss = dismissDialog,
            testTagPrefix = "worktree_create",
            label = stringResource(Res.string.chat_worktrees_name),
        )
    }
    state.removing?.let { directory ->
        val label = directory.worktreeName()
        OcConfirmDialog(
            title = stringResource(Res.string.chat_worktrees_remove, label),
            text = stringResource(Res.string.chat_worktrees_remove_message, directory),
            confirmLabel = stringResource(Res.string.chat_worktrees_remove_confirm),
            onConfirm = { onEvent(WorktreePickerEvent.Remove) },
            onDismiss = dismissDialog,
            destructive = true,
            testTagPrefix = "worktree_remove",
        )
    }
    if (state.confirmingForce) {
        state.forceCandidate?.takeIf(state::canRemove)?.let { directory ->
            val name = directory.worktreeName()
            val forceLabel = stringResource(Res.string.chat_worktrees_force_remove)
            OcTextInputDialog(
                title = forceLabel,
                initialValue = "",
                confirmLabel = forceLabel,
                onConfirm = { onEvent(WorktreePickerEvent.ForceRemove(it)) },
                onDismiss = dismissDialog,
                testTagPrefix = "worktree_force",
                label = stringResource(Res.string.chat_worktrees_name),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                message = stringResource(Res.string.chat_worktrees_force_warning, directory, name),
                destructive = true,
                trimInput = false,
                isValid = { it == name },
            )
        }
    }
}
