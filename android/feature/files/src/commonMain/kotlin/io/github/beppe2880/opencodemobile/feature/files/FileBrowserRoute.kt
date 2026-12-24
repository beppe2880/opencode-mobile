package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcErrorState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBarTitle
import io.github.beppe2880.opencodemobile.core.ui.platform.OcBackHandler
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_browse_files
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_close
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_retry
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.text.relativeTime
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.files.resources.Res
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_change_added
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_change_deleted
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_change_stats
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_counts
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_empty
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_error
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_file_count
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_folder_changes
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_folder_count
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_hidden_count
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_hide_hidden
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_offline
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_offline_message
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_offline_saved
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_offline_title
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_only_hidden
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_only_hidden_message
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_refresh_failed
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_search
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_search_empty
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_search_folder
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_search_limit
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_search_loading_folder
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_search_loading_worktree
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_search_worktree
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_show_hidden
import io.github.beppe2880.opencodemobile.feature.files.resources.file_reload
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
fun FileBrowserRoute(
    target: FileBrowserTarget,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (path: String, change: FileChangeKind?) -> Unit,
    onOpenAncestor: (String) -> Unit,
) {
    val viewModel: FileBrowserViewModel = koinViewModel { parametersOf(target) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(FileBrowserEvent.VisibilityChanged(true))
        onPauseOrDispose { viewModel.onEvent(FileBrowserEvent.VisibilityChanged(false)) }
    }
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            FileBrowserEffect.NavigateBack -> onBack()
            is FileBrowserEffect.Open -> if (effect.entry.isDirectory) onOpenFolder(effect.entry.path) else onOpenFile(effect.entry.path, effect.change)
        }
    }
    FileBrowserScreen(target, state, viewModel::onEvent, onClose, onOpenAncestor)
}

@Composable
private fun FileBrowserScreen(
    target: FileBrowserTarget,
    state: FileBrowserState,
    onEvent: (FileBrowserEvent) -> Unit,
    onClose: () -> Unit,
    onOpenAncestor: (String) -> Unit,
) {
    val rootName = ServerPaths.name(target.directory) ?: target.directory
    val entries = state.entries
    val search = state.search
    // Keep the list across edits, but release its last layout and rows on clear or close.
    val resultsState = if (search != null && search.query.isNotBlank()) rememberLazyListState() else null
    OcBackHandler(enabled = search != null) { onEvent(FileBrowserEvent.Back) }
    Scaffold(
        modifier = Modifier.testTag("file_browser"),
        containerColor = OcTheme.colors.bgBase,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Column {
                OcTopBar(
                    titleContent = {
                        if (search == null) {
                            OcTopBarTitle(stringResource(UiRes.string.oc_browse_files), rootName)
                        } else {
                            val focus = remember { FocusRequester() }
                            val focusManager = LocalFocusManager.current
                            LaunchedEffect(Unit) { if (search.query.isEmpty()) focus.requestFocus() }
                            OcSearchField(
                                value = search.query,
                                onValueChange = { query ->
                                    if (resultsState != null && query.trim() != search.query.trim()) {
                                        if (resultsState.canScrollBackward || resultsState.isScrollInProgress) {
                                            resultsState.requestScrollToItem(0)
                                        }
                                    }
                                    onEvent(FileBrowserEvent.QueryChanged(query))
                                },
                                placeholder = stringResource(Res.string.browser_search),
                                modifier = Modifier.focusRequester(focus).testTag("file_browser_query"),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                clearTestTag = "file_browser_clear",
                            )
                        }
                    },
                    leading = {
                        OcIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(UiRes.string.oc_back),
                            onClick = { onEvent(FileBrowserEvent.Back) },
                            modifier = Modifier.testTag("file_browser_back"),
                        )
                    },
                    actions = {
                        if (search != null) return@OcTopBar
                        if (entries != null) {
                            OcIconButton(
                                icon = Icons.Outlined.Search,
                                contentDescription = stringResource(Res.string.browser_search),
                                onClick = { onEvent(FileBrowserEvent.StartSearch) },
                                modifier = Modifier.testTag("file_browser_search"),
                            )
                        }
                        if (state.loading && entries != null) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                OcSpinner(Modifier.testTag("file_browser_refreshing"), size = 20.dp)
                            }
                        } else {
                            OcIconButton(
                                icon = Icons.Outlined.Refresh,
                                contentDescription = stringResource(Res.string.file_reload),
                                onClick = { onEvent(FileBrowserEvent.Reload) },
                                enabled = !state.loading,
                                modifier = Modifier.testTag("file_browser_reload"),
                            )
                        }
                        OcIconButton(
                            icon = Icons.Outlined.Close,
                            contentDescription = stringResource(UiRes.string.oc_close),
                            onClick = onClose,
                            modifier = Modifier.testTag("file_browser_close"),
                        )
                    },
                )
                if (target.folder.isNotEmpty()) {
                    FileBreadcrumbs(rootName, target.folder, onOpenAncestor)
                    OcDivider()
                }
                if ((state.rows.isNotEmpty() || state.deleted.isNotEmpty()) && state.error == null && search == null) {
                    FileBrowserCounts(state, onToggleHidden = { onEvent(FileBrowserEvent.ToggleHidden) })
                    OcDivider()
                }
                if (state.offline && entries != null) {
                    val savedAt = state.savedAt
                    val now = remember(savedAt) { Clock.System.now().toEpochMilliseconds() }
                    FileBrowserWarning(
                        text = if (savedAt == null) {
                            stringResource(Res.string.browser_offline)
                        } else {
                            stringResource(Res.string.browser_offline_saved, relativeTime(savedAt, now))
                        },
                        tag = "file_browser_offline_banner",
                        loading = state.loading,
                        onRetry = { onEvent(FileBrowserEvent.Reload) },
                    )
                } else if (state.refreshFailed) {
                    FileBrowserWarning(
                        text = stringResource(Res.string.browser_refresh_failed),
                        tag = "file_browser_refresh_warning",
                        loading = state.loading,
                        onRetry = { onEvent(FileBrowserEvent.Reload) },
                    )
                }
            }
        },
    ) { padding ->
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(Modifier.fillMaxSize().padding(padding).imePadding()) {
            when {
                state.error != null -> OcErrorState(
                    title = stringResource(Res.string.browser_error),
                    message = state.error.resolve(),
                    onRetry = { onEvent(FileBrowserEvent.Reload) },
                    modifier = Modifier.align(Alignment.Center),
                    retryTestTag = "file_browser_retry",
                )
                entries == null && state.offline -> OcErrorState(
                    title = stringResource(Res.string.browser_offline_title),
                    message = stringResource(Res.string.browser_offline_message),
                    onRetry = { onEvent(FileBrowserEvent.Reload) },
                    modifier = Modifier.align(Alignment.Center).testTag("file_browser_offline"),
                    retryTestTag = "file_browser_retry",
                )
                entries == null -> OcSpinner(Modifier.align(Alignment.Center).testTag("file_browser_loading"))
                search != null && resultsState != null ->
                    FileSearchResults(search, resultsState, state.changes, PaddingValues(bottom = bottom), onEvent)
                state.rows.isEmpty() && state.deleted.isEmpty() && state.hiddenCount > 0 -> OcEmptyState(
                    icon = Icons.Outlined.VisibilityOff,
                    title = stringResource(Res.string.browser_only_hidden),
                    message = stringResource(Res.string.browser_only_hidden_message),
                    modifier = Modifier.align(Alignment.Center).testTag("file_browser_only_hidden"),
                    action = {
                        OcButton(
                            text = stringResource(Res.string.browser_show_hidden),
                            onClick = { onEvent(FileBrowserEvent.ToggleHidden) },
                            variant = OcButtonVariant.Secondary,
                            modifier = Modifier.testTag("file_browser_show_hidden"),
                        )
                    },
                )
                state.rows.isEmpty() && state.deleted.isEmpty() -> OcEmptyState(
                    icon = Icons.Outlined.FolderOpen,
                    title = stringResource(Res.string.browser_empty),
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("file_browser_entries"),
                    contentPadding = PaddingValues(bottom = bottom),
                ) {
                    // Both kinds of row are prefixed: a file may be named "deleted:a.txt".
                    items(state.rows, key = { "entry:${it.entry.path}" }) { row ->
                        val entry = row.entry
                        FileBrowserRow(
                            entry = row.target,
                            label = row.label,
                            dimmed = row.hidden,
                            change = state.changes.files[entry.path],
                            hasChanges = entry.isDirectory && entry.path in state.changes.folders,
                            onClick = { onEvent(FileBrowserEvent.Open(row.target)) },
                        )
                        OcDivider()
                    }
                    // Deleted files are gone from the listing: shown last, struck through, and opened on their diff.
                    items(state.deleted, key = { "deleted:${it.path}" }) { change ->
                        DeletedFileRow(change, onClick = { onEvent(FileBrowserEvent.Open(WorkspaceEntry(change.path, isDirectory = false))) })
                        OcDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun FileSearchResults(
    search: FileSearch,
    listState: LazyListState,
    changes: FolderChanges,
    padding: PaddingValues,
    onEvent: (FileBrowserEvent) -> Unit,
) {
    val local = search.local
    val other = search.matches
    LazyColumn(Modifier.fillMaxSize().testTag("file_browser_results"), state = listState, contentPadding = padding) {
        if (search.noMatches) {
            item {
                SearchLabel(stringResource(Res.string.browser_search_empty))
                SearchLimitHint(search.reachedLimit)
            }
            return@LazyColumn
        }
        item { SearchLabel(stringResource(Res.string.browser_search_folder), heading = true) }
        if (local == null) {
            item {
                // Most scans finish before the next frame. Avoid composing an animated spinner for each keystroke.
                var slow by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(100)
                    slow = true
                }
                if (slow) SearchSpinner(stringResource(Res.string.browser_search_loading_folder), "file_browser_filter_loading")
            }
            return@LazyColumn
        }
        if (local.isEmpty()) item { SearchLabel(stringResource(Res.string.browser_search_empty)) }
        items(local, key = { it.path }) { entry ->
            FileBrowserRow(
                entry = entry,
                change = changes.files[entry.path],
                hasChanges = entry.isDirectory && entry.path in changes.folders,
                onClick = { onEvent(FileBrowserEvent.Open(entry)) },
            )
            OcDivider()
        }
        item { SearchLabel(stringResource(Res.string.browser_search_worktree), heading = true) }
        when {
            search.loading -> item { SearchSpinner(stringResource(Res.string.browser_search_loading_worktree), "file_browser_search_loading") }
            search.error != null -> item {
                SearchLabel(search.error.resolve())
                OcButton(
                    text = stringResource(UiRes.string.oc_retry),
                    onClick = { onEvent(FileBrowserEvent.RetrySearch) },
                    variant = OcButtonVariant.Ghost,
                    modifier = Modifier.testTag("file_browser_search_retry"),
                )
            }
            other.isEmpty() -> item { SearchLabel(stringResource(Res.string.browser_search_empty)) }
            else -> items(other, key = { it.path }) { entry ->
                FileBrowserRow(entry, change = changes.all[entry.path], showPath = true, onClick = { onEvent(FileBrowserEvent.Open(entry)) })
                OcDivider()
            }
        }
        if (search.reachedLimit != null) item { SearchLimitHint(search.reachedLimit) }
    }
}

@Composable
private fun SearchLimitHint(limit: Int?) {
    if (limit != null) SearchLabel(stringResource(Res.string.browser_search_limit, formatInteger(limit.toLong())))
}

@Composable
private fun SearchSpinner(description: String, tag: String) {
    OcSpinner(Modifier.padding(OcSpacing.lg).testTag(tag).semantics { contentDescription = description })
}

@Composable
private fun SearchLabel(text: String, heading: Boolean = false) {
    Text(
        text,
        modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)
            .semantics { if (heading) heading() else liveRegion = LiveRegionMode.Polite },
        style = if (heading) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
        color = if (heading) OcTheme.colors.textAccent else OcTheme.colors.textMuted,
    )
}

@Composable
private fun FileBrowserCounts(state: FileBrowserState, onToggleHidden: () -> Unit) {
    val folders = state.rows.count { it.entry.isDirectory }
    val files = state.rows.size - folders
    val hidden = state.hiddenCount
    val folderCount = if (folders == 0) null else pluralStringResource(Res.plurals.browser_folder_count, folders, formatInteger(folders.toLong()))
    val fileCount = if (files == 0) null else pluralStringResource(Res.plurals.browser_file_count, files, formatInteger(files.toLong()))
    val hiddenCount = if (hidden == 0) null else pluralStringResource(Res.plurals.browser_hidden_count, hidden, formatInteger(hidden.toLong()))
    var counts = ""
    for (count in listOfNotNull(folderCount, fileCount, hiddenCount)) {
        counts = if (counts.isEmpty()) count else stringResource(Res.string.browser_counts, counts, count)
    }
    Row(Modifier.fillMaxWidth().padding(start = OcSpacing.lg, end = OcSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = counts,
            modifier = Modifier.weight(1f).testTag("file_browser_counts"),
            style = MaterialTheme.typography.labelMedium,
            color = OcTheme.colors.textMuted,
        )
        OcButton(
            text = stringResource(if (state.showHidden) Res.string.browser_hide_hidden else Res.string.browser_show_hidden),
            onClick = onToggleHidden,
            variant = OcButtonVariant.Ghost,
            compact = true,
            leadingIcon = if (state.showHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
            modifier = Modifier.testTag("file_browser_toggle_hidden"),
        )
    }
}

@Composable
private fun FileBrowserWarning(text: String, tag: String, loading: Boolean, onRetry: () -> Unit) {
    val warning = OcTheme.colors.warning
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(warning.bg)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }.testTag(tag),
            color = OcTheme.colors.textBase,
            style = MaterialTheme.typography.bodySmall,
        )
        OcButton(
            text = stringResource(UiRes.string.oc_retry),
            onClick = onRetry,
            enabled = !loading,
            variant = OcButtonVariant.Ghost,
            modifier = Modifier.testTag("file_browser_refresh_retry"),
        )
    }
}

@Composable
private fun FileBreadcrumbs(rootName: String, folder: String, onOpenAncestor: (String) -> Unit) {
    val colors = OcTheme.colors
    val crumbs = folder.split('/').runningFold("") { path, name -> if (path.isEmpty()) name else "$path/$name" }
    Row(
        modifier = Modifier.fillMaxWidth()
            // Start at the current folder, at the end of the path.
            .horizontalScroll(rememberScrollState(), reverseScrolling = true)
            .padding(horizontal = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        crumbs.forEach { path ->
            val current = path == folder
            Box(
                modifier = Modifier
                    .testTag("file_browser_crumb_$path")
                    .then(if (current) Modifier else Modifier.clickable(role = Role.Button) { onOpenAncestor(path) })
                    .heightIn(min = 48.dp)
                    .padding(horizontal = OcSpacing.sm),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = if (path.isEmpty()) rootName else path.substringAfterLast('/'),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (current) colors.textBase else colors.textAccent,
                )
            }
            if (!current) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = colors.iconMuted)
        }
    }
}

@Composable
private fun FileBrowserRow(
    entry: WorkspaceEntry,
    label: String = entry.name,
    dimmed: Boolean = false,
    change: FileChange? = null,
    hasChanges: Boolean = false,
    showPath: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = OcTheme.colors
    Row(
        Modifier.fillMaxWidth()
            .testTag("file_browser_entry_${entry.path}")
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = fileBrowserIcon(entry),
            contentDescription = null,
            tint = if (entry.isDirectory && !dimmed) colors.iconBase else colors.iconMuted,
        )
        Column(Modifier.weight(1f).padding(horizontal = OcSpacing.md)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (dimmed) colors.textMuted else colors.textBase,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (showPath) {
                Text(
                    text = if ('/' in entry.path) entry.path else "./${entry.path}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                )
            }
        }
        change?.let { ChangeMark(it) }
        if (entry.isDirectory) {
            if (hasChanges) FolderChangesDot()
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = colors.iconMuted)
        }
    }
}

@Composable
private fun DeletedFileRow(change: FileChange, onClick: () -> Unit) {
    val colors = OcTheme.colors
    Row(
        Modifier.fillMaxWidth()
            .testTag("file_browser_deleted_${change.path}")
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = fileBrowserIcon(WorkspaceEntry(change.path, isDirectory = false)),
            contentDescription = null,
            tint = colors.iconMuted,
        )
        Text(
            text = change.path.substringAfterLast('/'),
            modifier = Modifier.weight(1f).padding(horizontal = OcSpacing.md),
            style = MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.LineThrough),
            color = colors.textFaint,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        ChangeMark(change)
    }
}

/** A file's uncommitted change, as the Changes sheet shows it: "new file" or "deleted", then +added −removed. */
@Composable
internal fun ChangeMark(change: FileChange) {
    val colors = OcTheme.colors
    val label = when (change.kind) {
        FileChangeKind.Added -> stringResource(Res.string.browser_change_added)
        FileChangeKind.Deleted -> stringResource(Res.string.browser_change_deleted)
        FileChangeKind.Modified -> null
    }
    val stats = stringResource(Res.string.browser_change_stats, change.additions, change.deletions)
    Row(
        modifier = Modifier.testTag("file_browser_change_${change.path}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        label?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = colors.textFaint, maxLines = 1) }
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.success.fg)) { append("+${change.additions}") }
                append(" ")
                withStyle(SpanStyle(color = colors.danger.fg)) { append("−${change.deletions}") }
            },
            style = OcTheme.mono.codeSmall,
            maxLines = 1,
            modifier = Modifier.semantics { contentDescription = stats },
        )
    }
}

/** A folder with uncommitted changes somewhere inside. */
@Composable
private fun FolderChangesDot() {
    val description = stringResource(Res.string.browser_folder_changes)
    Box(
        Modifier
            .testTag("file_browser_folder_changes")
            .padding(horizontal = OcSpacing.sm)
            .size(8.dp)
            .background(OcTheme.colors.warning.fg, CircleShape)
            .semantics { contentDescription = description },
    )
}

private fun fileBrowserIcon(entry: WorkspaceEntry): ImageVector {
    if (entry.isDirectory) return Icons.Outlined.Folder
    return when (entry.name.substringAfterLast('.', "").lowercase()) {
        "avif", "bmp", "gif", "heic", "heif", "ico", "jpeg", "jpg", "png", "svg", "tif", "tiff", "webp" -> Icons.Outlined.Image
        "json", "jsonc", "toml", "yaml", "yml" -> Icons.Outlined.DataObject
        "md", "markdown", "mdx" -> Icons.AutoMirrored.Outlined.Article
        "bash", "bat", "cmd", "fish", "ps1", "sh", "zsh" -> Icons.Outlined.Terminal
        "pdf" -> Icons.Outlined.PictureAsPdf
        "c", "cc", "cpp", "cs", "css", "dart", "go", "h", "hpp", "html", "java", "js", "jsx", "kt", "kts", "lua", "mjs", "php",
        "py", "rb", "rs", "sql", "svelte", "swift", "ts", "tsx", "vue", "xml",
        -> Icons.Outlined.Code
        else -> Icons.Outlined.Description
    }
}
