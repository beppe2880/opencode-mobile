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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_browse_files
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_close
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_retry
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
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
import io.github.beppe2880.opencodemobile.feature.files.resources.browser_refresh_failed
import io.github.beppe2880.opencodemobile.feature.files.resources.file_reload
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
fun FileBrowserRoute(
    target: FileBrowserTarget,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (String) -> Unit,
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
            is FileBrowserEffect.Open -> if (effect.entry.isDirectory) onOpenFolder(effect.entry.path) else onOpenFile(effect.entry.path)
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
    Scaffold(
        modifier = Modifier.testTag("file_browser"),
        containerColor = OcTheme.colors.bgBase,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Column {
                OcTopBar(
                    title = stringResource(UiRes.string.oc_browse_files),
                    subtitle = rootName,
                    leading = {
                        OcIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(UiRes.string.oc_back),
                            onClick = { onEvent(FileBrowserEvent.Back) },
                            modifier = Modifier.testTag("file_browser_back"),
                        )
                    },
                    actions = {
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
                if (!entries.isNullOrEmpty() && state.error == null) {
                    FileBrowserCounts(entries)
                    OcDivider()
                }
                if (state.refreshFailed) {
                    FileBrowserRefreshWarning(loading = state.loading, onRetry = { onEvent(FileBrowserEvent.Reload) })
                }
            }
        },
    ) { padding ->
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.error != null -> OcErrorState(
                    title = stringResource(Res.string.browser_error),
                    message = state.error.resolve(),
                    onRetry = { onEvent(FileBrowserEvent.Reload) },
                    modifier = Modifier.align(Alignment.Center),
                    retryTestTag = "file_browser_retry",
                )
                entries == null -> OcSpinner(Modifier.align(Alignment.Center).testTag("file_browser_loading"))
                entries.isEmpty() && state.deleted.isEmpty() -> OcEmptyState(
                    icon = Icons.Outlined.FolderOpen,
                    title = stringResource(Res.string.browser_empty),
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("file_browser_entries"),
                    contentPadding = PaddingValues(bottom = bottom),
                ) {
                    // Both kinds of row are prefixed: a file may be named "deleted:a.txt".
                    items(entries, key = { "entry:${it.path}" }) { entry ->
                        FileBrowserRow(
                            entry = entry,
                            change = state.changes.files[entry.path],
                            hasChanges = entry.isDirectory && entry.path in state.changes.folders,
                            onClick = { onEvent(FileBrowserEvent.Open(entry)) },
                        )
                        OcDivider()
                    }
                    // Deleted files are gone from the listing: shown last, struck through, and not opened.
                    items(state.deleted, key = { "deleted:${it.path}" }) { change ->
                        DeletedFileRow(change)
                        OcDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun FileBrowserCounts(entries: List<WorkspaceEntry>) {
    val folders = entries.count { it.isDirectory }
    val files = entries.size - folders
    val folderCount = if (folders == 0) null else pluralStringResource(Res.plurals.browser_folder_count, folders, formatInteger(folders.toLong()))
    val fileCount = if (files == 0) null else pluralStringResource(Res.plurals.browser_file_count, files, formatInteger(files.toLong()))
    Text(
        text = when {
            folderCount == null -> fileCount.orEmpty()
            fileCount == null -> folderCount
            else -> stringResource(Res.string.browser_counts, folderCount, fileCount)
        },
        modifier = Modifier.testTag("file_browser_counts").padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
        style = MaterialTheme.typography.labelMedium,
        color = OcTheme.colors.textMuted,
    )
}

@Composable
private fun FileBrowserRefreshWarning(loading: Boolean, onRetry: () -> Unit) {
    val warning = OcTheme.colors.warning
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(warning.bg)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Text(
            text = stringResource(Res.string.browser_refresh_failed),
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }.testTag("file_browser_refresh_warning"),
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
private fun FileBrowserRow(entry: WorkspaceEntry, change: FileChange?, hasChanges: Boolean, onClick: () -> Unit) {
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
            tint = if (entry.isDirectory) colors.iconBase else colors.iconMuted,
        )
        Text(
            text = entry.name,
            modifier = Modifier.weight(1f).padding(horizontal = OcSpacing.md),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textBase,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        change?.let { ChangeMark(it) }
        if (entry.isDirectory) {
            if (hasChanges) FolderChangesDot()
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = colors.iconMuted)
        }
    }
}

@Composable
private fun DeletedFileRow(change: FileChange) {
    val colors = OcTheme.colors
    Row(
        Modifier.fillMaxWidth()
            .testTag("file_browser_deleted_${change.path}")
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
private fun ChangeMark(change: FileChange) {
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
