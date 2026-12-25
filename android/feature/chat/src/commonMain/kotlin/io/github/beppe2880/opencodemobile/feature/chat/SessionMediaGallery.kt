package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.MediaFilter
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaItem
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaOrigin
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaType
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcErrorState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSkeleton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.platform.FollowSystemTextSize
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberMediaFiles
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberTextClipboard
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberTextShare
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_copied
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_failed
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_save
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_saved
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_share
import io.github.beppe2880.opencodemobile.core.ui.text.asString
import io.github.beppe2880.opencodemobile.core.ui.text.formatDuration
import io.github.beppe2880.opencodemobile.core.ui.text.formatFileSize
import io.github.beppe2880.opencodemobile.core.ui.text.relativeTime
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_action_copy
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_action_copy_link
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_action_open
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_action_open_link
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_action_show_in_chat
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_action_view
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_close
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_count
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_empty_filter
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_empty_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_empty_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_error_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_filter_all
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_filter_audio
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_filter_documents
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_filter_images
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_filter_links
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_filter_videos
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_more
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_occurrences
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_origin_generated
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_origin_prompt
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_origin_reply
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_origin_text
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_origin_tool
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_origin_written
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_scanning
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_see_all
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_tile_image
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_tile_video
import io.github.beppe2880.opencodemobile.feature.chat.resources.media_title
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/**
 * The media gallery of a chat, full screen over it: resolves its ViewModel (kept while the chat
 * is, so it opens again at once), hands files and links to the system, and leaves for the
 * transcript with [onShowInChat].
 */
@Composable
internal fun SessionMediaHost(
    sessionId: String,
    serverId: String,
    directory: String,
    onDismiss: () -> Unit,
    onOpenFile: (ViewedFile) -> Unit,
    onShowInChat: (messageId: String, callId: String?) -> Unit,
) {
    val viewModel: SessionMediaViewModel = koinViewModel(key = "media-$serverId-$sessionId") { parametersOf(sessionId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, directory) { viewModel.onEvent(SessionMediaEvent.Open(directory)) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = rememberTextClipboard()
    val shareText = rememberTextShare()
    val imageExport = rememberImageExport()
    val uriHandler = LocalUriHandler.current
    // Out of the dialog, whose saved state is not kept while a file is open.
    val gridState = rememberLazyGridState()
    val files = rememberMediaFiles(
        onSaved = { scope.launch { snackbar.showSnackbar(getString(UiRes.string.oc_file_saved)) } },
        onFailed = { viewModel.onEvent(SessionMediaEvent.Handed(false)) },
    )
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            is SessionMediaEffect.ShowInChat -> onShowInChat(effect.messageId, effect.callId)
            is SessionMediaEffect.OpenUrl -> if (runCatching { uriHandler.openUri(effect.url) }.isFailure) {
                viewModel.onEvent(SessionMediaEvent.Handed(false))
            }
            is SessionMediaEffect.CopyText -> scope.launch {
                clipboard.setText(effect.text)
                snackbar.showSnackbar(getString(UiRes.string.oc_copied))
            }
            is SessionMediaEffect.ShareText -> shareText(effect.text)
            is SessionMediaEffect.ExportImage -> scope.launch {
                val ok = try {
                    imageExport(listOf(effect.image), effect.mode)
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                viewModel.onEvent(SessionMediaEvent.Handed(ok))
                if (ok && effect.mode == ImageExportMode.Copy) snackbar.showSnackbar(getString(UiRes.string.oc_copied))
            }
            is SessionMediaEffect.OpenFile -> onOpenFile(effect.file)
            is SessionMediaEffect.HandFile -> files(effect.file, effect.action)
            is SessionMediaEffect.ShowMessage -> scope.launch { snackbar.showSnackbar(effect.message.asString()) }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = edgeToEdgeDialogProperties()) {
        MediaWindowBars(dark = OcTheme.colors.isDark)
        Box(Modifier.fillMaxSize().background(OcTheme.colors.bgBase).exposeTestTags().testTag("media_gallery")) {
            FollowSystemTextSize { SessionMediaScreen(state, viewModel::onEvent, onClose = onDismiss, gridState = gridState) }
            SnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
            )
        }
    }
    state.viewer?.let { viewer ->
        val preview = ImagePreview(
            images = viewer.ids.map { id ->
                val item = state.item(id)
                PreviewImage(
                    name = item?.name,
                    dataUri = item?.let(state::contentOf),
                    failed = id in state.failed,
                    messageId = item?.messageId,
                )
            },
            index = viewer.index,
        )
        ImagePreviewDialog(
            preview,
            onPage = { viewModel.onEvent(SessionMediaEvent.ViewerPage(it)) },
            onDismiss = { viewModel.onEvent(SessionMediaEvent.CloseViewer) },
            onActions = { page -> viewer.ids.getOrNull(page)?.let { viewModel.onEvent(SessionMediaEvent.ShowActions(it)) } },
        )
    }
    // After the viewer, so its sheet opens over it.
    state.actions?.let { id -> state.item(id)?.let { MediaActionsSheet(it, state, viewModel::onEvent) } }
}

/** The gallery: title, filter chips and the items of the filter, grouped by kind under [MediaFilter.All]. */
@Composable
internal fun SessionMediaScreen(
    state: SessionMediaState,
    onEvent: (SessionMediaEvent) -> Unit,
    onClose: () -> Unit,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    Column(Modifier.fillMaxSize()) {
        OcTopBar(
            title = stringResource(Res.string.media_title),
            subtitle = when {
                state.loading -> null
                state.scanning -> stringResource(Res.string.media_scanning)
                else -> pluralStringResource(Res.plurals.media_count, state.items.size, state.items.size)
            },
            leading = {
                OcIconButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(Res.string.media_close),
                    onClick = onClose,
                    modifier = Modifier.testTag("media_close"),
                )
            },
            actions = { if (state.scanning && !state.loading) OcSpinner(Modifier.padding(end = OcSpacing.md), size = 16.dp) },
        )
        if (!state.loading && state.error == null && state.items.isNotEmpty()) FilterChips(state, onEvent)
        val now = remember { Clock.System.now().toEpochMilliseconds() }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading -> GallerySkeleton()
                state.error != null -> OcErrorState(
                    title = stringResource(Res.string.media_error_title),
                    message = state.error.resolve(),
                    onRetry = { onEvent(SessionMediaEvent.Retry) },
                    retryTestTag = "media_retry",
                    modifier = Modifier.align(Alignment.Center),
                )
                state.shown.isEmpty() && !state.scanning -> OcEmptyState(
                    icon = Icons.Outlined.PhotoLibrary,
                    title = stringResource(Res.string.media_empty_title),
                    message = stringResource(if (state.items.isEmpty()) Res.string.media_empty_message else Res.string.media_empty_filter),
                    modifier = Modifier.align(Alignment.Center).testTag("media_empty"),
                )
                else -> GalleryGrid(state, gridState, now, onEvent)
            }
        }
    }
}

@Composable
private fun FilterChips(state: SessionMediaState, onEvent: (SessionMediaEvent) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        for (filter in MediaFilter.entries) {
            val count = state.count(filter)
            if (filter != MediaFilter.All && count == 0 && state.filter != filter) continue
            OcChip(
                text = stringResource(filter.label),
                secondaryText = count.toString(),
                selected = state.filter == filter,
                onClick = { onEvent(SessionMediaEvent.Filter(filter)) },
                // Bounded, so the chip's label gets its width inside the scrolling row.
                modifier = Modifier.widthIn(max = CHIP_MAX).testTag("media_filter_${filter.name.lowercase()}"),
            )
        }
    }
    OcDivider()
}

/** One cell of the gallery grid. */
private sealed interface GalleryCell {
    val key: String

    data class Header(val type: SessionMediaType, val count: Int, val more: Boolean) : GalleryCell {
        override val key: String get() = "header:$type"
    }

    data class Tile(val item: SessionMediaItem) : GalleryCell {
        override val key: String get() = "tile:${item.id}"
    }

    data class Line(val item: SessionMediaItem) : GalleryCell {
        override val key: String get() = "line:${item.id}"
    }

    data object Scanning : GalleryCell {
        override val key: String get() = "scanning"
    }
}

/**
 * The cells of [state]: under [MediaFilter.All] a section per kind, each with its first
 * [GALLERY_SECTION_TILES] pictures or [GALLERY_SECTION_LINES] rows; otherwise every item of the filter.
 */
private fun galleryCells(state: SessionMediaState): List<GalleryCell> {
    val out = ArrayList<GalleryCell>()
    fun cell(item: SessionMediaItem): GalleryCell = if (item.type.isVisual) GalleryCell.Tile(item) else GalleryCell.Line(item)
    if (state.filter == MediaFilter.All) {
        val byType = state.items.groupBy { it.type }
        for (type in SessionMediaType.entries) {
            val items = byType[type].orEmpty()
            if (items.isEmpty()) continue
            val limit = if (type.isVisual) GALLERY_SECTION_TILES else GALLERY_SECTION_LINES
            out += GalleryCell.Header(type, items.size, items.size > limit)
            items.take(limit).mapTo(out, ::cell)
        }
    } else {
        state.shown.mapTo(out, ::cell)
    }
    if (state.scanning) out += GalleryCell.Scanning
    return out
}

private val SessionMediaType.isVisual: Boolean get() = this == SessionMediaType.Image || this == SessionMediaType.Video

@Composable
private fun GalleryGrid(state: SessionMediaState, gridState: LazyGridState, now: Long, onEvent: (SessionMediaEvent) -> Unit) {
    val cells = remember(state.items, state.filter, state.scanning) { galleryCells(state) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(TILE_MIN),
        state = gridState,
        modifier = Modifier.fillMaxSize().testTag("media_grid"),
        contentPadding = PaddingValues(
            start = OcSpacing.gutter,
            end = OcSpacing.gutter,
            top = OcSpacing.sm,
            // The end of the list stays above the navigation bar.
            bottom = OcSpacing.xl + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        ),
        horizontalArrangement = Arrangement.spacedBy(TILE_GAP),
        verticalArrangement = Arrangement.spacedBy(TILE_GAP),
    ) {
        items(
            cells,
            key = { it.key },
            span = { cell -> if (cell is GalleryCell.Tile) GridItemSpan(1) else GridItemSpan(maxLineSpan) },
            contentType = { it::class },
        ) { cell ->
            when (cell) {
                is GalleryCell.Header -> SectionHeader(cell, onEvent)
                is GalleryCell.Tile -> MediaTile(cell.item, state, onEvent)
                is GalleryCell.Line -> MediaLine(cell.item, cell.item.id in state.reading, now, onEvent)
                GalleryCell.Scanning -> Row(
                    Modifier.fillMaxWidth().padding(vertical = OcSpacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OcSpinner(size = 14.dp)
                    Text(stringResource(Res.string.media_scanning), style = MaterialTheme.typography.bodySmall, color = OcTheme.colors.textMuted)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(header: GalleryCell.Header, onEvent: (SessionMediaEvent) -> Unit) {
    val c = OcTheme.colors
    val filter = MediaFilter.entries.first { it.type == header.type }
    Row(
        Modifier.fillMaxWidth().padding(top = OcSpacing.md, bottom = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(filter.label),
            style = MaterialTheme.typography.titleSmall,
            color = c.textBase,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (header.more) {
            Text(
                stringResource(Res.string.media_see_all, header.count),
                style = MaterialTheme.typography.labelMedium,
                color = c.textAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(OcRadius.sm))
                    .clickable(role = Role.Button) { onEvent(SessionMediaEvent.Filter(filter)) }
                    .heightIn(min = 32.dp)
                    .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs)
                    .testTag("media_see_all_${filter.name.lowercase()}"),
            )
        }
    }
}

/** A square picture: the thumbnail of an image, or a play mark and name for a video. */
@Composable
private fun MediaTile(item: SessionMediaItem, state: SessionMediaState, onEvent: (SessionMediaEvent) -> Unit) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    val content = state.contentOf(item)
    val viewable = isViewableImage(item)
    val failed = item.id in state.failed
    val currentOnEvent by rememberUpdatedState(onEvent)
    if (viewable && content == null && item.ref != null && !failed) {
        LaunchedEffect(item.id) { currentOnEvent(SessionMediaEvent.Load(item.id)) }
    }
    val label = stringResource(if (item.type == SessionMediaType.Video) Res.string.media_tile_video else Res.string.media_tile_image, item.name)
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(c.layer02)
            .combinedClickable(
                role = Role.Image,
                onClickLabel = stringResource(if (viewable) Res.string.media_action_view else Res.string.media_action_open),
                onLongClickLabel = stringResource(Res.string.media_more),
                onLongClick = { onEvent(SessionMediaEvent.ShowActions(item.id)) },
                onClick = { onEvent(SessionMediaEvent.Tap(item.id)) },
            )
            .semantics { contentDescription = label }
            .testTag("media_item_${tagOf(item.id)}"),
        contentAlignment = Alignment.Center,
    ) {
        when {
            item.type == SessionMediaType.Video -> {
                Icon(Icons.Outlined.PlayCircle, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(36.dp))
                TileCaption(item.name, Modifier.align(Alignment.BottomStart))
                item.durationMs?.let { TileBadge(formatDuration(it), Modifier.align(Alignment.TopEnd)) }
            }
            viewable && content != null -> when (val image = rememberCachedDataImage(content, TILE_DECODE_SIDE)) {
                is Decoded.Ready -> Image(image.bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Decoded.Pending -> OcSkeleton(Modifier.fillMaxSize(), shape)
                Decoded.Failed -> Icon(Icons.Outlined.BrokenImage, null, tint = c.iconMuted)
            }
            viewable && !failed && item.ref != null -> OcSkeleton(Modifier.fillMaxSize(), shape)
            else -> {
                Icon(if (failed) Icons.Outlined.BrokenImage else Icons.Outlined.Image, null, tint = c.iconMuted, modifier = Modifier.size(28.dp))
                TileCaption(item.name, Modifier.align(Alignment.BottomStart))
            }
        }
    }
}

@Composable
private fun TileCaption(text: String, modifier: Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = OcTheme.colors.textMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.fillMaxWidth().padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs),
    )
}

@Composable
private fun TileBadge(text: String, modifier: Modifier) {
    val c = OcTheme.colors
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = c.textBase,
        modifier = modifier
            .padding(OcSpacing.xs)
            .background(c.bgBase.copy(alpha = 0.85f), RoundedCornerShape(OcRadius.sm))
            .padding(horizontal = OcSpacing.xs),
    )
}

/** An audio file, document or link: icon, name, details, and its actions. */
@Composable
private fun MediaLine(item: SessionMediaItem, reading: Boolean, now: Long, onEvent: (SessionMediaEvent) -> Unit) {
    val c = OcTheme.colors
    val link = item.type == SessionMediaType.Link
    val title = if (link) item.title ?: linkHost(item.name) else item.name
    val subtitle = if (link) {
        item.name.substringAfter("://")
    } else {
        listOfNotNull(fileKind(item), item.durationMs?.let { formatDuration(it) }, item.bytes?.let { formatFileSize(it) }, relativeTime(item.createdAt, now))
            .joinToString(" · ")
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OcRadius.md))
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(if (link) Res.string.media_action_open_link else Res.string.media_action_open),
            ) { onEvent(SessionMediaEvent.Tap(item.id)) }
            .heightIn(min = 60.dp)
            .padding(vertical = OcSpacing.xs)
            .testTag("media_item_${tagOf(item.id)}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(OcRadius.md)).background(c.layer02),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (reading) OcSpinner(size = 16.dp)
        OcIconButton(
            icon = Icons.Outlined.MoreVert,
            contentDescription = stringResource(Res.string.media_more),
            onClick = { onEvent(SessionMediaEvent.ShowActions(item.id)) },
            tint = c.iconMuted,
            modifier = Modifier.testTag("media_more_${tagOf(item.id)}"),
        )
    }
}

/** An item's details and what can be done with it. */
@Composable
private fun MediaActionsSheet(item: SessionMediaItem, state: SessionMediaState, onEvent: (SessionMediaEvent) -> Unit) {
    val c = OcTheme.colors
    val now = remember { Clock.System.now().toEpochMilliseconds() }
    val reading = item.id in state.reading
    OcBottomSheet(onDismiss = { onEvent(SessionMediaEvent.DismissActions) }, testTag = "media_actions_sheet") {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            val shape = RoundedCornerShape(OcRadius.md)
            Box(Modifier.size(56.dp).clip(shape).background(c.layer02), contentAlignment = Alignment.Center) {
                val content = state.contentOf(item)?.takeIf { isViewableImage(item) }
                val bitmap = content?.let { rememberCachedDataImage(it, TILE_DECODE_SIDE) } as? Decoded.Ready
                if (bitmap != null) {
                    Image(bitmap.bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(item.icon, contentDescription = null, tint = c.iconMuted)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val link = item.type == SessionMediaType.Link
                Text(
                    if (link) item.title ?: linkHost(item.name) else item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textBase,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val details = if (link) {
                    item.name
                } else {
                    listOfNotNull(fileKind(item), item.durationMs?.let { formatDuration(it) }, item.bytes?.let { formatFileSize(it) }).joinToString(" · ")
                }
                if (details.isNotEmpty()) {
                    Text(details, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                val origin = listOfNotNull(
                    stringResource(item.origin.label),
                    relativeTime(item.createdAt, now),
                    if (item.occurrences > 1) pluralStringResource(Res.plurals.media_occurrences, item.occurrences, item.occurrences) else null,
                ).joinToString(" · ")
                Text(origin, style = MaterialTheme.typography.bodySmall, color = c.textFaint, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (reading) OcSpinner(size = 18.dp)
        }
        OcDivider()
        Column(
            Modifier.fillMaxWidth().padding(vertical = OcSpacing.xs).windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            // Over the viewer, View would only show what is already on screen.
            val actions = availableActions(item, canCopyImage = true).filterNot { it == MediaAction.View && state.viewer != null }
            for (action in actions) {
                ActionRow(action, item, enabled = !reading || action == MediaAction.ShowInChat) {
                    onEvent(SessionMediaEvent.Act(item.id, action))
                }
            }
        }
    }
}

@Composable
private fun ActionRow(action: MediaAction, item: SessionMediaItem, enabled: Boolean, onClick: () -> Unit) {
    val c = OcTheme.colors
    val link = item.type == SessionMediaType.Link
    val (icon, label) = when (action) {
        MediaAction.View -> Icons.Outlined.ZoomIn to Res.string.media_action_view
        MediaAction.Open -> Icons.AutoMirrored.Outlined.OpenInNew to if (link) Res.string.media_action_open_link else Res.string.media_action_open
        MediaAction.Share -> Icons.Outlined.Share to UiRes.string.oc_file_share
        MediaAction.Save -> Icons.Outlined.Download to UiRes.string.oc_file_save
        MediaAction.Copy -> Icons.Outlined.ContentCopy to Res.string.media_action_copy
        MediaAction.CopyLink -> Icons.Outlined.ContentCopy to Res.string.media_action_copy_link
        MediaAction.ShowInChat -> Icons.Outlined.Forum to Res.string.media_action_show_in_chat
    }
    val color = if (enabled) c.textBase else c.textFaint
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = OcSpacing.gutter)
            .testTag("media_action_${action.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.lg),
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) c.iconBase else c.textFaint, modifier = Modifier.size(20.dp))
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

@Composable
private fun GallerySkeleton() {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(TILE_MIN),
        modifier = Modifier.fillMaxSize().padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TILE_GAP),
        verticalArrangement = Arrangement.spacedBy(TILE_GAP),
        userScrollEnabled = false,
    ) {
        items(SKELETON_TILES) { OcSkeleton(Modifier.aspectRatio(1f), RoundedCornerShape(OcRadius.md)) }
    }
}

private val MediaFilter.label: StringResource
    get() = when (this) {
        MediaFilter.All -> Res.string.media_filter_all
        MediaFilter.Images -> Res.string.media_filter_images
        MediaFilter.Videos -> Res.string.media_filter_videos
        MediaFilter.Audio -> Res.string.media_filter_audio
        MediaFilter.Documents -> Res.string.media_filter_documents
        MediaFilter.Links -> Res.string.media_filter_links
    }

private val SessionMediaOrigin.label: StringResource
    get() = when (this) {
        SessionMediaOrigin.Prompt -> Res.string.media_origin_prompt
        SessionMediaOrigin.Tool -> Res.string.media_origin_tool
        SessionMediaOrigin.Generated -> Res.string.media_origin_generated
        SessionMediaOrigin.Reply -> Res.string.media_origin_reply
        SessionMediaOrigin.Written -> Res.string.media_origin_written
        SessionMediaOrigin.Text -> Res.string.media_origin_text
    }

private val SessionMediaItem.icon: ImageVector
    get() = when (type) {
        SessionMediaType.Image -> Icons.Outlined.Image
        SessionMediaType.Video -> Icons.Outlined.PlayCircle
        SessionMediaType.Audio -> Icons.Outlined.AudioFile
        SessionMediaType.Document -> if (mime == "application/pdf" || name.endsWith(".pdf", ignoreCase = true)) {
            Icons.Outlined.PictureAsPdf
        } else {
            Icons.Outlined.Description
        }
        SessionMediaType.Link -> Icons.Outlined.Link
    }

/** The extension of the file in capitals (`PDF`), or the subtype of its media type; null when neither says anything. */
private fun fileKind(item: SessionMediaItem): String? {
    val extension = item.name.substringAfterLast('.', "").takeIf { it.length in 1..5 && it.all(Char::isLetterOrDigit) }
    return (extension ?: item.mime.substringAfter('/', "").substringBefore(';').takeIf { it.length in 1..8 })?.uppercase()
}

private fun linkHost(url: String): String = url.substringAfter("://").substringBefore('/').substringBefore('?').removePrefix("www.")

/** Item ids hold `:` and path characters; test tags keep letters, digits and `_`. */
private fun tagOf(id: String): String = id.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("")

private val TILE_MIN = 104.dp
private val CHIP_MAX = 220.dp
private val TILE_GAP = 4.dp
private const val TILE_DECODE_SIDE = 384
private const val SKELETON_TILES = 12
private const val GALLERY_SECTION_TILES = 12
private const val GALLERY_SECTION_LINES = 5
