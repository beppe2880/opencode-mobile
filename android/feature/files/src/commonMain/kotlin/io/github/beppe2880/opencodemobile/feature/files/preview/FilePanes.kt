package io.github.beppe2880.opencodemobile.feature.files.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.platform.MediaFileAction
import io.github.beppe2880.opencodemobile.core.ui.platform.openWithSupported
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_save
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_share
import io.github.beppe2880.opencodemobile.core.ui.selection.OcSelectionContainer
import io.github.beppe2880.opencodemobile.core.ui.text.formatFileSize
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.files.resources.Res
import io.github.beppe2880.opencodemobile.feature.files.resources.file_archive_count
import io.github.beppe2880.opencodemobile.feature.files.resources.file_archive_cut
import io.github.beppe2880.opencodemobile.feature.files.resources.file_archive_empty
import io.github.beppe2880.opencodemobile.feature.files.resources.file_archive_locked
import io.github.beppe2880.opencodemobile.feature.files.resources.file_open_with
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** A file with nothing to show here: why, what it is ([details]), and what can be done with it. */
@Composable
internal fun FileActionsPane(
    icon: ImageVector,
    title: String,
    message: String,
    details: String,
    actionsEnabled: Boolean,
    onAction: (MediaFileAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    OcEmptyState(icon = icon, title = title, message = message, modifier = modifier, action = {
        if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.bodySmall, color = OcTheme.colors.textFaint)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            val button = @Composable { label: String, buttonIcon: ImageVector, action: MediaFileAction, tag: String, variant: OcButtonVariant ->
                OcButton(label, { onAction(action) }, Modifier.testTag(tag), variant, enabled = actionsEnabled, leadingIcon = buttonIcon, compact = true)
            }
            if (openWithSupported) {
                button(
                    stringResource(Res.string.file_open_with),
                    Icons.AutoMirrored.Outlined.OpenInNew,
                    MediaFileAction.Open,
                    "file_open_action",
                    OcButtonVariant.Primary,
                )
            }
            button(stringResource(UiRes.string.oc_file_share), Icons.Outlined.Share, MediaFileAction.Share, "file_share_action", OcButtonVariant.Secondary)
            button(stringResource(UiRes.string.oc_file_save), Icons.Outlined.Download, MediaFileAction.Save, "file_save_action", OcButtonVariant.Secondary)
        }
    })
}

/** What a ZIP archive holds; nothing is extracted. */
@Composable
internal fun ArchivePane(listing: ZipListing, bottomPadding: Dp, centered: Modifier) {
    val c = OcTheme.colors
    if (listing.entries.isEmpty()) {
        OcEmptyState(Icons.Outlined.FolderZip, stringResource(Res.string.file_archive_empty), centered.testTag("file_archive_empty"))
        return
    }
    val files = remember(listing) { listing.entries.count { !it.isDirectory } }
    LazyColumn(Modifier.fillMaxSize().testTag("file_archive"), contentPadding = PaddingValues(bottom = OcSpacing.lg + bottomPadding)) {
        item(key = "count") {
            Text(
                if (listing.entries.size < listing.total) {
                    stringResource(Res.string.file_archive_cut, formatInteger(listing.entries.size.toLong()), formatInteger(listing.total))
                } else {
                    pluralStringResource(Res.plurals.file_archive_count, files, formatInteger(files.toLong()))
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md).semantics { heading() }.testTag("file_archive_count"),
            )
            OcDivider()
        }
        // An archive can hold the same path twice.
        items(listing.entries.size, key = { it }) { ArchiveRow(listing.entries[it]) }
    }
}

@Composable
private fun ArchiveRow(entry: ZipEntry) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Icon(
            if (entry.isDirectory) Icons.Outlined.Folder else Icons.Outlined.InsertDriveFile,
            contentDescription = null,
            tint = c.iconMuted,
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                entry.path.substringAfterLast('/'),
                style = MaterialTheme.typography.bodyMedium,
                color = c.textBase,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val folder = entry.path.substringBeforeLast('/', "")
            if (folder.isNotEmpty()) {
                Text(folder, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.StartEllipsis)
            }
        }
        if (entry.encrypted) Icon(Icons.Outlined.Lock, stringResource(Res.string.file_archive_locked), Modifier.size(16.dp), tint = c.iconMuted)
        if (!entry.isDirectory) Text(formatFileSize(entry.size), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
    }
}

/** The rows of a CSV file under its first one; the whole table scrolls sideways together. [footer] goes after the last row. */
@Composable
internal fun TablePane(table: CsvTable, bottomPadding: Dp, footer: String?) {
    val c = OcTheme.colors
    val style = MaterialTheme.typography.bodySmall
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val charWidth = remember(style, density) { with(density) { measurer.measure("0", style).size.width.toDp() } }
    val widths = remember(table, charWidth) { table.widths.map { charWidth * (it + 1) + OcSpacing.sm * 2 } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxOf(maxWidth, widths.fold(0.dp) { sum, column -> sum + column })
        val row = @Composable { cells: List<String>, header: Boolean ->
            Column(Modifier.width(width).background(if (header) c.layer02 else c.bgBase)) {
                Row {
                    cells.forEachIndexed { column, cell ->
                        Text(
                            cell,
                            style = style,
                            fontWeight = if (header) FontWeight.SemiBold else null,
                            color = c.textBase,
                            maxLines = MAX_CELL_LINES,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(widths[column]).padding(horizontal = OcSpacing.sm, vertical = OcSpacing.sm),
                        )
                    }
                }
                OcDivider()
            }
        }
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            OcSelectionContainer {
                LazyColumn(Modifier.width(width).fillMaxHeight().testTag("file_table"), contentPadding = PaddingValues(bottom = OcSpacing.lg + bottomPadding)) {
                    stickyHeader(key = "header") { row(table.rows.first(), true) }
                    items(table.rows.size - 1, key = { it }) { row(table.rows[it + 1], false) }
                    if (footer != null) {
                        item(key = "footer") {
                            Text(footer, style = style, color = c.textMuted, modifier = Modifier.padding(OcSpacing.md).testTag("file_truncated"))
                        }
                    }
                }
            }
        }
    }
}

/** A longer cell is cut; the text of the file shows it whole. */
private const val MAX_CELL_LINES = 8
