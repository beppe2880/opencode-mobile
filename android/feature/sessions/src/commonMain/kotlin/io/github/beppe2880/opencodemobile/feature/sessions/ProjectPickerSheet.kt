package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_all_projects
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_browse_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_project_search
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_new_project_search_empty
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_projects_title
import org.jetbrains.compose.resources.stringResource

/**
 * The Projects picker of the project filter: search, All projects, Choose folder (the server's
 * folder browser), then the filtered project and the others in the order of the project cards.
 */
@Composable
internal fun ProjectPickerSheet(state: SessionsState, picker: ProjectPickerState, onEvent: (SessionsEvent) -> Unit) {
    OcBottomSheet(onDismiss = { onEvent(SessionsEvent.DismissProjectPicker) }, testTag = "sessions_project_sheet") {
        // Lowest container that must move: the list shrinks above the keyboard and the navigation bar.
        val insets = Modifier.imePadding().windowInsetsPadding(WindowInsets.navigationBars)
        if (picker.browser != null) {
            FolderBrowser(state = picker.browser, onEvent = onEvent, modifier = insets)
        } else {
            ProjectPickerList(state, picker, onEvent, insets)
        }
    }
}

@Composable
private fun ProjectPickerList(state: SessionsState, picker: ProjectPickerState, onEvent: (SessionsEvent) -> Unit, modifier: Modifier) {
    val c = OcTheme.colors
    val rows = remember(state.projects, state.hiddenDirectories, state.projectActivity, state.directoryFilter, picker.query) {
        state.projectPickerRows
    }
    val selected = state.directoryFilter?.let(::directoryKey)
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            stringResource(Res.string.sessions_projects_title),
            style = MaterialTheme.typography.titleSmall,
            color = c.textBase,
            modifier = Modifier.padding(horizontal = OcSpacing.lg),
        )
        OcSearchField(
            value = picker.query,
            onValueChange = { onEvent(SessionsEvent.ProjectPickerQuery(it)) },
            placeholder = stringResource(Res.string.sessions_new_project_search),
            modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm).testTag("sessions_project_search"),
        )
        // Keeps its tallest height while the search narrows it, so the search field stays put; shrinks
        // (down from that minimum) only when the keyboard leaves less room. Scrolls inside the sheet.
        val density = LocalDensity.current
        var tallest by remember { mutableIntStateOf(0) }
        LazyColumn(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .heightIn(min = maxOf(280.dp, with(density) { tallest.toDp() }))
                .onSizeChanged { tallest = maxOf(tallest, it.height) }
                .selectableGroup()
                .testTag("sessions_project_list"),
        ) {
            item("all") {
                DirectoryOption(
                    title = stringResource(Res.string.sessions_all_projects),
                    path = null,
                    selected = state.directoryFilter == null,
                    onClick = { onEvent(SessionsEvent.FilterChanged(null)) },
                    icon = Icons.Outlined.FolderCopy,
                    checkMark = true,
                    modifier = Modifier.testTag("sessions_project_all"),
                )
            }
            item("choose") {
                ChooseFolderRow(onClick = { onEvent(SessionsEvent.ChooseFilterFolder) })
                OcDivider()
            }
            if (rows.isEmpty()) {
                item("empty") {
                    Text(
                        stringResource(Res.string.sessions_new_project_search_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                        modifier = Modifier
                            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md)
                            .testTag("sessions_project_search_empty"),
                    )
                }
            }
            items(rows, key = { "dir:" + directoryKey(it.directory) }) { row ->
                val project = row.project
                DirectoryOption(
                    title = row.name,
                    path = row.directory,
                    projectIcon = state.iconOf(project),
                    selected = directoryKey(row.directory) == selected,
                    onClick = { onEvent(SessionsEvent.FilterChanged(row.directory)) },
                    onHide = project?.let { { onEvent(SessionsEvent.HideProject(it.directory)) } },
                    checkMark = true,
                    modifier = Modifier.testTag(if (project != null) "sessions_project_${project.id}" else "sessions_project_folder"),
                )
            }
        }
    }
}

@Composable
private fun ChooseFolderRow(onClick: () -> Unit) {
    val c = OcTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs)
            .testTag("sessions_project_choose_folder"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
        Text(
            stringResource(Res.string.sessions_browse_title),
            style = MaterialTheme.typography.bodyMedium,
            color = c.textBase,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
    }
}
