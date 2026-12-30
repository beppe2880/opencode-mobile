package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ProjectFolderKind
import io.github.beppe2880.opencodemobile.core.domain.ProjectIcon
import io.github.beppe2880.opencodemobile.core.domain.ProjectListOptions
import io.github.beppe2880.opencodemobile.core.domain.ProjectSort
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.SharedContent
import io.github.beppe2880.opencodemobile.core.ui.components.LocalEditMode
import io.github.beppe2880.opencodemobile.core.ui.components.OcAgentChips
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcModelPicker
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSharedContent
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextField
import io.github.beppe2880.opencodemobile.core.ui.components.editable
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_row
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_agent
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_create
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_directory
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_model
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_model_default
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_other_directory
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_path_label
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_path_placeholder
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_project_options
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_project_search
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_project_search_empty
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_rule_hidden_both
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_rule_hidden_temporary
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_rule_hidden_worktrees
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_selection_hidden
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_show
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_show_all
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_show_temporary
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_show_worktrees
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_sort
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_sort_most_used
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_sort_name
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_sort_recent
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_project_hide
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_project_unhide
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_projects_hidden
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_share_choose
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_share_discard
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_share_new
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_share_sheet_hint
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun NewSessionSheet(
    state: NewSessionState,
    projects: List<Project>,
    onEvent: (SessionsEvent) -> Unit,
    /** Directories of the projects hidden on this device. */
    hidden: Set<String> = emptySet(),
    /** Order and folder kinds of the project list. */
    options: ProjectListOptions = ProjectListOptions(),
    /** The server's temp folder, which marks temporary projects. */
    temporaryDirectory: String? = null,
    /** Opens [GitHubSheet]; null hides its row. */
    onGitHub: (() -> Unit)? = null,
    /** Off when the setting hides the project icons. */
    showIcons: Boolean = true,
) {
    OcBottomSheet(onDismiss = { onEvent(SessionsEvent.DismissNewSession) }, testTag = "sessions_new_sheet") {
        if (state.pickingModel) {
            OcModelPicker(
                models = state.models,
                selected = state.effectiveModel,
                recent = state.recentModels,
                onSelect = { onEvent(SessionsEvent.NewSessionModel(it)) },
                onBack = { onEvent(SessionsEvent.NewSessionModelPicker(false)) },
                favorites = state.favoriteModels,
                onToggleFavorite = { onEvent(SessionsEvent.ToggleFavoriteModel(it)) },
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
            )
        } else if (state.browser != null) {
            FolderBrowser(
                state = state.browser,
                onEvent = onEvent,
                modifier = Modifier.imePadding().windowInsetsPadding(WindowInsets.navigationBars),
            )
        } else {
            NewSessionForm(
                state = state,
                projects = projects,
                onEvent = onEvent,
                hidden = hidden,
                options = options,
                temporaryDirectory = temporaryDirectory,
                onGitHub = onGitHub,
                showIcons = showIcons,
            )
        }
    }
}

@Composable
internal fun NewSessionForm(
    state: NewSessionState,
    projects: List<Project>,
    onEvent: (SessionsEvent) -> Unit,
    /** False for the preview in Settings: no own scrolling or insets, and no directories. */
    inSheet: Boolean = true,
    /** Directories of the projects hidden on this device: listed under "Hidden (N)", not selectable. */
    hidden: Set<String> = emptySet(),
    /** Order of the projects and the temporary folders and worktrees listed, see [sheetProjects]. */
    options: ProjectListOptions = ProjectListOptions(),
    temporaryDirectory: String? = null,
    onGitHub: (() -> Unit)? = null,
    /** Off when the setting hides the project icons. */
    showIcons: Boolean = true,
) {
    val c = OcTheme.colors
    val focusManager = LocalFocusManager.current
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (inSheet) {
                    Modifier.imePadding().verticalScroll(scroll).windowInsetsPadding(WindowInsets.navigationBars)
                } else {
                    Modifier
                },
            )
            .padding(bottom = OcSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Text(
            stringResource(Res.string.sessions_new_title),
            style = MaterialTheme.typography.titleMedium,
            color = c.textBase,
            modifier = Modifier.padding(horizontal = OcSpacing.lg),
        )
        if (state.shared != null && inSheet) {
            OcSharedContent(
                content = state.shared,
                message = stringResource(Res.string.sessions_share_sheet_hint),
                modifier = Modifier.padding(horizontal = OcSpacing.lg).testTag("sessions_new_shared"),
            )
        }
        // Creating waits while the search hides the selected project (see selectionHiddenBySearch).
        var selectionHidden = false
        var selectedProjectListed = false
        // The preview in Settings shows only what its setting changes: the model.
        if (inSheet) {
            Label(stringResource(Res.string.sessions_new_directory))
            var showAll by rememberSaveable { mutableStateOf(false) }
            var showHidden by rememberSaveable { mutableStateOf(false) }
            var showRuleHidden by rememberSaveable { mutableStateOf(false) }
            // Local UI state like showAll: the sheet leaves composition when it closes, which resets it.
            var query by rememberSaveable { mutableStateOf("") }
            val selectedDirectory = state.directory.takeUnless { state.customDirectory }
            val groups = remember(projects, hidden, options, temporaryDirectory, state.projectUse, selectedDirectory) {
                sheetProjects(projects, hidden, options, temporaryDirectory, state.projectUse, selectedDirectory)
            }
            val shown = groups.shown
            val ruleRows = groups.byRule
            val hiddenRows = groups.byHand
            val searchable = shown.size + ruleRows.size > COLLAPSED_PROJECTS
            val searching = searchable && query.isNotBlank()
            val visible = visibleProjects(shown, if (searchable) query else "", showAll, state.directory)
            selectedProjectListed = !state.customDirectory && visible.any { it.directory == state.directory }
            // While searching, temporary folders, worktrees and hidden projects that match show inline (dimmed).
            val ruleMatches = if (searching) visibleProjects(ruleRows, query, showAll = true, selectedDirectory = "") else emptyList()
            val hiddenMatches = if (searching) visibleProjects(hiddenRows, query, showAll = true, selectedDirectory = "") else emptyList()
            selectionHidden = selectionHiddenBySearch(shown, visible, if (searchable) query else "", state.directory, state.customDirectory)
            if (searchable || ruleRows.isNotEmpty() || options != ProjectListOptions()) {
                Row(
                    modifier = Modifier.padding(start = OcSpacing.lg, end = OcSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                ) {
                    if (searchable) {
                        OcSearchField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = stringResource(Res.string.sessions_new_project_search),
                            modifier = Modifier.weight(1f).testTag("sessions_new_project_search"),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    ProjectListFilter(options, onChange = { onEvent(SessionsEvent.SetProjectListOptions(it)) })
                }
            }
            if (searching && visible.isEmpty() && ruleMatches.isEmpty() && hiddenMatches.isEmpty()) {
                Text(
                    stringResource(Res.string.sessions_new_project_search_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    modifier = Modifier
                        .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)
                        .testTag("sessions_new_project_search_empty"),
                )
            }
            val selectProject: (Project) -> Unit = { project ->
                // The search is done: close the keyboard so Create session is in view.
                focusManager.clearFocus()
                onEvent(SessionsEvent.NewSessionDirectory(project.directory, custom = false))
            }
            visible.forEach { project ->
                DirectoryOption(
                    title = project.displayName,
                    path = project.directory,
                    projectIcon = project.icon.takeIf { showIcons },
                    selected = !state.customDirectory && state.directory == project.directory,
                    onClick = { selectProject(project) },
                    onHide = { onEvent(SessionsEvent.HideProject(project.directory)) },
                    modifier = Modifier.testTag("sessions_new_project_${project.id}"),
                )
            }
            ruleMatches.forEach { project -> RuleHiddenOption(project, showIcons, onClick = { selectProject(project) }, onEvent = onEvent) }
            hiddenMatches.forEach { project -> HiddenProjectRow(project, showIcons, onEvent) }
            // "Show all" while collapsed; once everything is listed, the temporary folders and worktrees, then the hidden projects.
            if (!searching && visible.size < shown.size) {
                FooterLink(
                    text = stringResource(Res.string.sessions_new_show_all, shown.size),
                    onClick = { showAll = true },
                    modifier = Modifier.testTag("sessions_new_show_all"),
                )
            } else if (!searching) {
                if (ruleRows.isNotEmpty()) {
                    FooterLink(
                        text = ruleFooter(groups.ruleKinds, ruleRows.size),
                        onClick = { showRuleHidden = !showRuleHidden },
                        trailingIcon = if (showRuleHidden) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        modifier = Modifier.testTag("sessions_new_rule_hidden_toggle"),
                    )
                    if (showRuleHidden) {
                        ruleRows.forEach { project -> RuleHiddenOption(project, showIcons, onClick = { selectProject(project) }, onEvent = onEvent) }
                    }
                }
                if (hiddenRows.isNotEmpty()) {
                    FooterLink(
                        text = stringResource(Res.string.sessions_projects_hidden, hiddenRows.size),
                        onClick = { showHidden = !showHidden },
                        trailingIcon = if (showHidden) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        modifier = Modifier.testTag("sessions_new_hidden_toggle"),
                    )
                    if (showHidden) hiddenRows.forEach { project -> HiddenProjectRow(project, showIcons, onEvent) }
                }
            }
            DirectoryOption(
                title = stringResource(Res.string.sessions_new_other_directory),
                path = null,
                selected = state.customDirectory || projects.none { it.directory == state.directory },
                onClick = { onEvent(SessionsEvent.NewSessionDirectory(if (state.customDirectory) state.directory else "", custom = true)) },
                modifier = Modifier.testTag("sessions_new_other_directory"),
            )
            if (state.customDirectory || projects.none { it.directory == state.directory }) {
                OcTextField(
                    value = state.directory,
                    onValueChange = { onEvent(SessionsEvent.NewSessionDirectory(it, custom = true)) },
                    label = stringResource(Res.string.sessions_new_path_label),
                    placeholder = stringResource(Res.string.sessions_new_path_placeholder),
                    mono = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                    trailingIcon = { BrowseButton { onEvent(SessionsEvent.BrowseFolders) } },
                    modifier = Modifier.padding(horizontal = OcSpacing.lg).testTag("sessions_new_path_field"),
                )
            }
            if (onGitHub != null) {
                FooterLink(
                    text = stringResource(Res.string.github_row),
                    onClick = onGitHub,
                    leadingIcon = Icons.Outlined.CloudDownload,
                    modifier = Modifier.testTag("sessions_new_github"),
                )
            }
        }
        if (state.agents.isNotEmpty()) {
            Label(stringResource(Res.string.sessions_new_agent))
            OcAgentChips(
                agents = state.agents,
                selected = state.agent,
                onSelect = { onEvent(SessionsEvent.NewSessionAgent(it)) },
                modifier = Modifier.padding(horizontal = OcSpacing.lg),
                testTagPrefix = "sessions_new_agent",
            )
        }
        Label(stringResource(Res.string.sessions_new_model))
        val model = state.effectiveModel
        val selectedModel = model?.let { ref -> state.models.firstOrNull { it.ref.key == ref.key } }
        OcChip(
            text = selectedModel?.name ?: model?.id ?: stringResource(Res.string.sessions_new_model_default),
            secondaryText = selectedModel?.providerName ?: model?.providerId,
            onClick = { onEvent(SessionsEvent.NewSessionModelPicker(true)) },
            trailingIcon = Icons.Outlined.ExpandMore,
            modifier = Modifier.padding(horizontal = OcSpacing.lg).editable(SettingsPart.NewChat, LocalEditMode.current).testTag("sessions_new_model"),
        )
        state.error?.let {
            Text(
                it.resolve(),
                color = c.danger.fg,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = OcSpacing.lg),
            )
        }
        // Keep the destination by Create when the selected row may have scrolled away.
        if (inSheet && (selectionHidden || !selectedProjectListed || scroll.canScrollBackward)) {
            Destination(state.directory, selectionHidden)
        }
        OcButton(
            text = stringResource(Res.string.sessions_new_create),
            onClick = { onEvent(SessionsEvent.CreateSession) },
            enabled = state.canCreate && !selectionHidden,
            loading = state.creating,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)
                .testTag("sessions_new_create_button"),
        )
    }
}

/** Above the session list while a chat is picked for content shared from another app. */
@Composable
internal fun ShareChoice(content: SharedContent, onEvent: (SessionsEvent) -> Unit) {
    OcSharedContent(
        content = content,
        message = stringResource(Res.string.sessions_share_choose),
        modifier = Modifier.padding(start = OcSpacing.gutter, end = OcSpacing.gutter, top = OcSpacing.md).testTag("sessions_share_choice"),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.End)) {
            OcButton(
                text = stringResource(Res.string.sessions_share_discard),
                onClick = { onEvent(SessionsEvent.DiscardShare) },
                variant = OcButtonVariant.Ghost,
                compact = true,
                modifier = Modifier.testTag("sessions_share_discard"),
            )
            OcButton(
                text = stringResource(Res.string.sessions_share_new),
                onClick = { onEvent(SessionsEvent.StartNewSession) },
                variant = OcButtonVariant.Secondary,
                compact = true,
                modifier = Modifier.testTag("sessions_share_new"),
            )
        }
    }
}

/** Above Create: the directory the session starts in, or why Create waits. */
@Composable
private fun Destination(directory: String, selectionHidden: Boolean) {
    val c = OcTheme.colors
    if (selectionHidden) {
        Text(
            stringResource(Res.string.sessions_new_selection_hidden),
            style = MaterialTheme.typography.bodySmall,
            color = c.warning.fg,
            modifier = Modifier.padding(horizontal = OcSpacing.lg).testTag("sessions_new_selection_hidden"),
        )
    } else if (directory.isNotBlank()) {
        val label = stringResource(Res.string.sessions_new_directory)
        Row(
            modifier = Modifier
                .padding(horizontal = OcSpacing.lg)
                .semantics(mergeDescendants = true) {}
                .testTag("sessions_new_destination"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            Icon(Icons.Outlined.Folder, contentDescription = label, tint = c.iconMuted, modifier = Modifier.size(16.dp))
            Text(directory, style = OcTheme.mono.codeSmall, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = OcTheme.colors.textMuted,
        modifier = Modifier.padding(start = OcSpacing.lg, end = OcSpacing.lg, top = OcSpacing.sm),
    )
}

@Composable
private fun FooterLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    leadingIcon: ImageVector? = null,
) {
    val c = OcTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        if (leadingIcon != null) Icon(leadingIcon, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = c.textAccent)
        if (trailingIcon != null) Icon(trailingIcon, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DirectoryOption(
    title: String,
    path: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Offered on long press; null for rows that cannot be hidden. */
    onHide: (() -> Unit)? = null,
    /** The icon of the project avatar; null shows its initial. */
    projectIcon: ProjectIcon? = null,
    /** Shown instead of the project avatar on rows without a [path]. */
    icon: ImageVector = Icons.Outlined.CreateNewFolder,
    /** A check mark on the selected row only, instead of a radio button on every row. */
    checkMark: Boolean = false,
    /** Listed although the project list options leave it out (a temporary folder or a worktree). */
    dimmed: Boolean = false,
) {
    val c = OcTheme.colors
    var menu by remember { mutableStateOf(false) }
    val hideLabel = stringResource(Res.string.sessions_project_hide)
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { this.selected = selected }
                .combinedClickable(
                    role = Role.RadioButton,
                    onClick = onClick,
                    onLongClick = onHide?.let { { menu = true } },
                    onLongClickLabel = onHide?.let { hideLabel },
                )
                .heightIn(min = 48.dp)
                .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            if (path != null) {
                Box(Modifier.alpha(if (dimmed) 0.5f else 1f)) { OcProjectAvatar(title, icon = projectIcon) }
            } else {
                Icon(icon, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f).alpha(if (dimmed) 0.6f else 1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (path != null) {
                    Text(path, style = OcTheme.mono.codeSmall, color = c.textFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!checkMark) {
                RadioButton(
                    selected = selected,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = c.bgAccent, unselectedColor = c.iconMuted),
                )
            } else if (selected) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(20.dp))
            }
        }
        if (onHide != null) {
            ProjectMenu(expanded = menu, onDismiss = { menu = false }, onHide = onHide)
        }
    }
}

/** The long-press menu of a project row. */
@Composable
internal fun ProjectMenu(expanded: Boolean, onDismiss: () -> Unit, onHide: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = OcTheme.colors.bgBase) {
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.sessions_project_hide)) },
            leadingIcon = { Icon(Icons.Outlined.VisibilityOff, contentDescription = null, tint = OcTheme.colors.iconBase) },
            onClick = {
                onDismiss()
                onHide()
            },
            modifier = Modifier.testTag("sessions_project_hide"),
        )
    }
}

/** A hidden project: dimmed, not selectable, with Unhide. */
@Composable
private fun HiddenProjectRow(project: Project, showIcon: Boolean, onEvent: (SessionsEvent) -> Unit) {
    val c = OcTheme.colors
    val title = project.displayName
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = OcSpacing.lg, end = OcSpacing.sm, top = OcSpacing.xs, bottom = OcSpacing.xs)
            .testTag("sessions_new_hidden_${project.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Box(Modifier.alpha(0.5f)) { OcProjectAvatar(title, icon = project.icon.takeIf { showIcon }) }
        Column(Modifier.weight(1f).alpha(0.6f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(project.directory, style = OcTheme.mono.codeSmall, color = c.textFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Outlined.VisibilityOff, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(16.dp))
        OcButton(
            text = stringResource(Res.string.sessions_project_unhide),
            onClick = { onEvent(SessionsEvent.UnhideProject(project.directory)) },
            variant = OcButtonVariant.Ghost,
            compact = true,
            modifier = Modifier.testTag("sessions_new_unhide_${project.id}"),
        )
    }
}

/** A temporary folder or worktree the project list options leave out: dimmed, still selectable. */
@Composable
private fun RuleHiddenOption(project: Project, showIcon: Boolean, onClick: () -> Unit, onEvent: (SessionsEvent) -> Unit) {
    DirectoryOption(
        title = project.displayName,
        path = project.directory,
        projectIcon = project.icon.takeIf { showIcon },
        selected = false,
        onClick = onClick,
        onHide = { onEvent(SessionsEvent.HideProject(project.directory)) },
        dimmed = true,
        modifier = Modifier.testTag("sessions_new_rule_hidden_${project.id}"),
    )
}

/** The footer of the projects the options leave out, named after their kinds. */
@Composable
private fun ruleFooter(kinds: Set<ProjectFolderKind>, count: Int): String = when (kinds) {
    setOf(ProjectFolderKind.Temporary) -> stringResource(Res.string.sessions_new_rule_hidden_temporary, count)
    setOf(ProjectFolderKind.Worktree) -> stringResource(Res.string.sessions_new_rule_hidden_worktrees, count)
    else -> stringResource(Res.string.sessions_new_rule_hidden_both, count)
}

/**
 * Next to the project search: the order of the projects and whether temporary folders and worktrees
 * are listed. The menu stays open while options change; the icon is accented when they differ from
 * the defaults.
 */
@Composable
private fun ProjectListFilter(options: ProjectListOptions, onChange: (ProjectListOptions) -> Unit) {
    val c = OcTheme.colors
    var open by remember { mutableStateOf(false) }
    Box {
        OcIconButton(
            icon = Icons.Outlined.Tune,
            contentDescription = stringResource(Res.string.sessions_new_project_options),
            onClick = { open = true },
            tint = if (options != ProjectListOptions()) c.textAccent else c.iconBase,
            modifier = Modifier.testTag("sessions_new_project_options"),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = c.bgBase) {
            MenuHeader(stringResource(Res.string.sessions_new_sort))
            ProjectSort.entries.forEach { sort ->
                val picked = options.sort == sort
                DropdownMenuItem(
                    text = { Text(sortLabel(sort)) },
                    leadingIcon = {
                        RadioButton(
                            selected = picked,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = c.bgAccent, unselectedColor = c.iconMuted),
                        )
                    },
                    onClick = { onChange(options.copy(sort = sort)) },
                    modifier = Modifier.semantics { selected = picked }.testTag("sessions_new_sort_${sort.name}"),
                )
            }
            OcDivider(Modifier.padding(vertical = OcSpacing.xs))
            MenuHeader(stringResource(Res.string.sessions_new_show))
            MenuToggle(
                text = stringResource(Res.string.sessions_new_show_temporary),
                checked = options.showTemporary,
                onClick = { onChange(options.copy(showTemporary = !options.showTemporary)) },
                testTag = "sessions_new_show_temporary",
            )
            MenuToggle(
                text = stringResource(Res.string.sessions_new_show_worktrees),
                checked = options.showWorktrees,
                onClick = { onChange(options.copy(showWorktrees = !options.showWorktrees)) },
                testTag = "sessions_new_show_worktrees",
            )
        }
    }
}

@Composable
private fun sortLabel(sort: ProjectSort): String = when (sort) {
    ProjectSort.MostUsed -> stringResource(Res.string.sessions_new_sort_most_used)
    ProjectSort.Recent -> stringResource(Res.string.sessions_new_sort_recent)
    ProjectSort.Name -> stringResource(Res.string.sessions_new_sort_name)
}

@Composable
private fun MenuHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = OcTheme.colors.textMuted,
        modifier = Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs).semantics { heading() },
    )
}

@Composable
private fun MenuToggle(text: String, checked: Boolean, onClick: () -> Unit, testTag: String) {
    val c = OcTheme.colors
    DropdownMenuItem(
        text = { Text(text) },
        leadingIcon = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(checkedColor = c.bgAccent, uncheckedColor = c.iconMuted),
            )
        },
        onClick = onClick,
        modifier = Modifier.semantics { toggleableState = ToggleableState(checked) }.testTag(testTag),
    )
}
