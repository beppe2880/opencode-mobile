package io.github.beppe2880.opencodemobile.feature.chat.imageeditor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.PanoramaFishEye
import androidx.compose.material.icons.outlined.PinDrop
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Rotate90DegreesCcw
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material.icons.outlined.Square
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcConfirmDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextInputDialog
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.AttachmentLimits
import io.github.beppe2880.opencodemobile.feature.chat.ImageEditorRequest
import io.github.beppe2880.opencodemobile.feature.chat.edgeToEdgeDialogProperties
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_add
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_close
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_color
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_color_black
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_color_blue
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_color_green
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_color_red
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_color_white
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_color_yellow
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_crop_reset
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_discard
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_discard_text
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_discard_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_hint_crop
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_hint_draw
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_hint_marker
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_hint_redact
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_hint_text
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_keep_editing
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_load_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_marker_delete
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_marker_edit
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_marker_instruction
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_marker_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_notes_heading
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_redo
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_rotate_left
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_rotate_right
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_save
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_save_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_size
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_size_large
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_size_medium
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_size_small
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_text_label
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_text_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_title
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_tool_arrow
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_tool_crop
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_tool_ellipse
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_tool_marker
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_tool_pen
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_tool_rectangle
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_tool_redact
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_tool_text
import io.github.beppe2880.opencodemobile.feature.chat.resources.image_editor_undo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/**
 * The annotation colors. They belong to the picture, not to the app theme, so they stay the
 * same in every theme and are saved as they show.
 */
internal val EditorPalette: List<Pair<Color, StringResource>> = listOf(
    Color(0xFFE5484D) to Res.string.image_editor_color_red,
    Color(0xFFFFC53D) to Res.string.image_editor_color_yellow,
    Color(0xFF30A46C) to Res.string.image_editor_color_green,
    Color(0xFF0090FF) to Res.string.image_editor_color_blue,
    Color.White to Res.string.image_editor_color_white,
    Color.Black to Res.string.image_editor_color_black,
)

/** The edits of the open image and the chosen tool, kept across configuration changes. */
internal class ImageEditorSession : ViewModel() {
    val history = mutableStateOf(EditorHistory())
    val tool = mutableStateOf(EditorTool.Pen)
    val color = mutableStateOf(EditorPalette.first().first)
    val size = mutableStateOf(EditorSize.Medium)

    /** Forgets the edits once they are saved or discarded, so the image opens clean next time. */
    fun reset() {
        history.value = EditorHistory()
    }
}

private sealed interface Loaded {
    data object Pending : Loaded

    data object Failed : Loaded

    class Ready(val bitmap: ImageBitmap) : Loaded
}

/** The text being written: a new label or marker at a source point (sized in source pixels), or the instruction of marker [index]. */
private sealed interface Writing {
    data class Label(val at: Offset, val size: Float) : Writing

    data class NewMarker(val at: Offset, val radius: Float) : Writing

    data class Marker(val index: Int) : Writing
}

/** Status and navigation bar icons that contrast with the editor's background. */
@Composable
internal expect fun EditorWindowBars(dark: Boolean)

/**
 * Edits a composer image on the device. Cancel leaves the attachment as it was; Save gives the
 * flattened copy, the number of markers and their numbered instructions for the draft.
 */
@Composable
internal fun ImageEditorDialog(
    request: ImageEditorRequest,
    onCancel: () -> Unit,
    onSave: (edited: PromptAttachment, markers: Int, notes: String) -> Unit,
) {
    val attachment = request.attachment
    val loaded by produceState<Loaded>(Loaded.Pending, attachment.uri) {
        value = withContext(Dispatchers.Default) { loadEditableImage(attachment.uri) }?.let { Loaded.Ready(it) } ?: Loaded.Failed
    }
    // Kept by the chat's ViewModel store, so a rotation, a fold or a theme change keeps the edits.
    val session = viewModel(key = "image-editor-${attachment.uri.length}-${attachment.uri.hashCode()}") { ImageEditorSession() }
    var history by session.history
    var tool by session.tool
    var color by session.color
    var size by session.size
    var writing by remember { mutableStateOf<Writing?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    val document = history.current
    val textMeasurer = rememberTextMeasurer()
    val fonts = LocalFontFamilyResolver.current
    val scope = rememberCoroutineScope()
    val cancel = {
        session.reset()
        onCancel()
    }
    val close = { if (document.isEdited && !saving) confirmDiscard = true else if (!saving) cancel() }

    Dialog(onDismissRequest = close, properties = edgeToEdgeDialogProperties()) {
        val c = OcTheme.colors
        EditorWindowBars(dark = c.isDark)
        Column(
            Modifier
                .fillMaxSize()
                .background(c.bgDeep)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .exposeTestTags()
                .testTag("image_editor"),
        ) {
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = OcSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OcIconButton(Icons.Outlined.Close, stringResource(Res.string.image_editor_close), close, Modifier.testTag("image_editor_close"))
                Text(
                    stringResource(Res.string.image_editor_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textBase,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = OcSpacing.xs),
                )
                OcIconButton(
                    Icons.AutoMirrored.Outlined.Undo,
                    stringResource(Res.string.image_editor_undo),
                    { history = history.undo() },
                    Modifier.testTag("image_editor_undo"),
                    enabled = history.canUndo && !saving,
                )
                OcIconButton(
                    Icons.AutoMirrored.Outlined.Redo,
                    stringResource(Res.string.image_editor_redo),
                    { history = history.redo() },
                    Modifier.testTag("image_editor_redo"),
                    enabled = history.canRedo && !saving,
                )
                Spacer(Modifier.width(OcSpacing.xs))
                OcButton(
                    text = stringResource(Res.string.image_editor_save),
                    onClick = {
                        val bitmap = (loaded as? Loaded.Ready)?.bitmap ?: return@OcButton
                        saving = true
                        saveFailed = false
                        scope.launch {
                            val markers = document.markers
                            val edited = withContext(Dispatchers.Default) {
                                // A measurer of its own, at one pixel per sp: the screen's is not shared across threads.
                                val measurer = TextMeasurer(fonts, Density(1f), LayoutDirection.Ltr, cacheSize = 0)
                                val flat = flattenEdited(bitmap, document, measurer, request.firstMarker, AttachmentLimits.MAX_IMAGE_SIDE)
                                editedAttachment(attachment, flat)
                            }
                            if (edited == null) {
                                saving = false
                                saveFailed = true
                            } else {
                                val heading = getString(Res.string.image_editor_notes_heading, edited.name)
                                session.reset()
                                onSave(edited, markers.size, markerNotes(heading, markers, request.firstMarker))
                            }
                        }
                    },
                    enabled = document.isEdited && loaded is Loaded.Ready,
                    loading = saving,
                    compact = true,
                    modifier = Modifier.padding(end = OcSpacing.sm).testTag("image_editor_save"),
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (val image = loaded) {
                    Loaded.Pending -> OcSpinner(size = 24.dp)
                    Loaded.Failed -> Text(
                        stringResource(Res.string.image_editor_load_failed),
                        color = c.textMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(OcSpacing.lg).testTag("image_editor_load_failed"),
                    )
                    is Loaded.Ready -> EditorCanvas(
                        image = image.bitmap,
                        document = document,
                        tool = tool,
                        color = color,
                        size = size,
                        firstMarker = request.firstMarker,
                        textMeasurer = textMeasurer,
                        actions = remember {
                            EditorCanvasActions(
                                onMark = { history = history.push(history.current.add(it)) },
                                onCrop = { history = history.push(history.current.withCrop(it)) },
                                onTextAt = { at, textSize -> writing = Writing.Label(at, textSize) },
                                onMarkerAt = { at, radius -> writing = Writing.NewMarker(at, radius) },
                                onEditMarker = { writing = Writing.Marker(it) },
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                        placed = when (val current = writing) {
                            is Writing.NewMarker -> EditorMark.Marker(current.at, "", color, current.radius)
                            is Writing.Label -> EditorMark.Label(current.at, "…", color, current.size)
                            else -> null
                        },
                    )
                }
            }
            if (saveFailed) {
                Text(
                    stringResource(Res.string.image_editor_save_failed),
                    color = c.danger.fg,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.xs).testTag("image_editor_save_failed"),
                )
            }
            MarkerList(
                markers = document.markers,
                firstMarker = request.firstMarker,
                onEdit = { writing = Writing.Marker(it) },
                onDelete = { history = history.push(history.current.removeMarker(it)) },
            )
            Text(
                stringResource(tool.hint),
                color = c.textMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                modifier = Modifier.padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.xs).testTag("image_editor_hint"),
            )
            // One height for every tool's options, so switching tools never resizes the picture.
            Box(Modifier.fillMaxWidth().height(OPTIONS_HEIGHT), contentAlignment = Alignment.CenterStart) {
                if (tool == EditorTool.Crop) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = OcSpacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs, Alignment.CenterHorizontally),
                    ) {
                        OcIconButton(
                            Icons.Outlined.Rotate90DegreesCcw,
                            stringResource(Res.string.image_editor_rotate_left),
                            { history = history.push(history.current.rotate(clockwise = false)) },
                            Modifier.testTag("image_editor_rotate_left"),
                        )
                        OcIconButton(
                            Icons.Outlined.Rotate90DegreesCw,
                            stringResource(Res.string.image_editor_rotate_right),
                            { history = history.push(history.current.rotate(clockwise = true)) },
                            Modifier.testTag("image_editor_rotate_right"),
                        )
                        OcIconButton(
                            Icons.Outlined.RestartAlt,
                            stringResource(Res.string.image_editor_crop_reset),
                            { history = history.push(history.current.withCrop(EditorDocument.FULL_CROP)) },
                            Modifier.testTag("image_editor_crop_reset"),
                            enabled = document.crop != EditorDocument.FULL_CROP,
                        )
                    }
                } else if (tool.colored) {
                    StyleRow(color, { color = it }, size, { size = it })
                }
            }
            ToolRow(tool) { tool = it }
        }

        when (val current = writing) {
            is Writing.Label -> OcTextInputDialog(
                title = stringResource(Res.string.image_editor_text_title),
                initialValue = "",
                confirmLabel = stringResource(Res.string.image_editor_add),
                onConfirm = { text ->
                    writing = null
                    history = history.push(history.current.add(EditorMark.Label(current.at, text, color, current.size)))
                },
                onDismiss = { writing = null },
                testTagPrefix = "image_editor_text",
                label = stringResource(Res.string.image_editor_text_label),
            )
            is Writing.NewMarker -> OcTextInputDialog(
                title = stringResource(Res.string.image_editor_marker_title, request.firstMarker + document.markers.size),
                initialValue = "",
                confirmLabel = stringResource(Res.string.image_editor_add),
                onConfirm = { text ->
                    writing = null
                    history = history.push(history.current.add(EditorMark.Marker(current.at, text, color, current.radius)))
                },
                onDismiss = { writing = null },
                testTagPrefix = "image_editor_marker",
                label = stringResource(Res.string.image_editor_marker_instruction),
            )
            is Writing.Marker -> document.markers.getOrNull(current.index)?.let { marker ->
                OcTextInputDialog(
                    title = stringResource(Res.string.image_editor_marker_title, request.firstMarker + current.index),
                    initialValue = marker.instruction,
                    confirmLabel = stringResource(Res.string.image_editor_save),
                    onConfirm = { text ->
                        writing = null
                        history = history.push(history.current.replaceMarker(current.index, text))
                    },
                    onDismiss = { writing = null },
                    testTagPrefix = "image_editor_marker",
                    label = stringResource(Res.string.image_editor_marker_instruction),
                )
            }
            null -> Unit
        }
        if (confirmDiscard) {
            OcConfirmDialog(
                title = stringResource(Res.string.image_editor_discard_title),
                text = stringResource(Res.string.image_editor_discard_text),
                confirmLabel = stringResource(Res.string.image_editor_discard),
                dismissLabel = stringResource(Res.string.image_editor_keep_editing),
                onConfirm = {
                    confirmDiscard = false
                    cancel()
                },
                onDismiss = { confirmDiscard = false },
                destructive = true,
                testTagPrefix = "image_editor_discard",
            )
        }
    }
}

private val OPTIONS_HEIGHT = 48.dp

private val EditorTool.icon: ImageVector get() = when (this) {
    EditorTool.Pen -> Icons.Outlined.Draw
    EditorTool.Arrow -> Icons.Outlined.NorthEast
    EditorTool.Rectangle -> Icons.Outlined.CropSquare
    EditorTool.Ellipse -> Icons.Outlined.PanoramaFishEye
    EditorTool.Text -> Icons.Outlined.TextFields
    EditorTool.Redact -> Icons.Outlined.Square
    EditorTool.Marker -> Icons.Outlined.PinDrop
    EditorTool.Crop -> Icons.Outlined.Crop
}

private val EditorTool.label: StringResource get() = when (this) {
    EditorTool.Pen -> Res.string.image_editor_tool_pen
    EditorTool.Arrow -> Res.string.image_editor_tool_arrow
    EditorTool.Rectangle -> Res.string.image_editor_tool_rectangle
    EditorTool.Ellipse -> Res.string.image_editor_tool_ellipse
    EditorTool.Text -> Res.string.image_editor_tool_text
    EditorTool.Redact -> Res.string.image_editor_tool_redact
    EditorTool.Marker -> Res.string.image_editor_tool_marker
    EditorTool.Crop -> Res.string.image_editor_tool_crop
}

private val EditorTool.hint: StringResource get() = when (this) {
    EditorTool.Pen, EditorTool.Arrow, EditorTool.Rectangle, EditorTool.Ellipse -> Res.string.image_editor_hint_draw
    EditorTool.Text -> Res.string.image_editor_hint_text
    EditorTool.Redact -> Res.string.image_editor_hint_redact
    EditorTool.Marker -> Res.string.image_editor_hint_marker
    EditorTool.Crop -> Res.string.image_editor_hint_crop
}

private val EditorSize.label: StringResource get() = when (this) {
    EditorSize.Small -> Res.string.image_editor_size_small
    EditorSize.Medium -> Res.string.image_editor_size_medium
    EditorSize.Large -> Res.string.image_editor_size_large
}

@Composable
private fun ToolRow(selected: EditorTool, onSelect: (EditorTool) -> Unit) {
    val c = OcTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        EditorTool.entries.forEach { tool ->
            val active = tool == selected
            val label = stringResource(tool.label)
            Column(
                Modifier
                    .clip(RoundedCornerShape(OcRadius.md))
                    .background(if (active) c.layer03 else Color.Transparent)
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tool) })
                    .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs)
                    .testTag("image_editor_tool_${tool.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(tool.icon, contentDescription = null, tint = if (active) c.textBase else c.iconMuted, modifier = Modifier.size(22.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) c.textBase else c.textMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun StyleRow(color: Color, onColor: (Color) -> Unit, size: EditorSize, onSize: (EditorSize) -> Unit) {
    val c = OcTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val colorGroup = stringResource(Res.string.image_editor_color)
        EditorPalette.forEach { (swatch, name) ->
            val active = swatch == color
            val description = stringResource(name)
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .selectable(selected = active, role = Role.RadioButton, onClick = { onColor(swatch) })
                    .semantics { contentDescription = "$colorGroup: $description" }
                    .testTag("image_editor_color_${EditorPalette.indexOfFirst { it.first == swatch }}"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(if (active) 30.dp else 24.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(BorderStroke(if (active) 2.dp else 1.dp, if (active) c.textBase else c.borderStrong), CircleShape),
                )
            }
        }
        Spacer(Modifier.width(OcSpacing.sm))
        val sizeGroup = stringResource(Res.string.image_editor_size)
        EditorSize.entries.forEach { option ->
            val active = option == size
            val description = stringResource(option.label)
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .selectable(selected = active, role = Role.RadioButton, onClick = { onSize(option) })
                    .semantics { contentDescription = "$sizeGroup: $description" }
                    .testTag("image_editor_size_${option.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (active) c.layer03 else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size((option.line * 1.5f + 2f).dp).clip(CircleShape).background(if (active) c.textBase else c.iconMuted))
                }
            }
        }
    }
}

/** The markers with their instructions: tap one to change it, or delete it. */
@Composable
private fun MarkerList(markers: List<EditorMark.Marker>, firstMarker: Int, onEdit: (Int) -> Unit, onDelete: (Int) -> Unit) {
    if (markers.isEmpty()) return
    val c = OcTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 132.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = OcSpacing.sm)
            .testTag("image_editor_markers"),
    ) {
        markers.forEachIndexed { index, marker ->
            val number = firstMarker + index
            val editLabel = stringResource(Res.string.image_editor_marker_edit, number)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(OcRadius.md))
                        .clickable(role = Role.Button, onClickLabel = editLabel, onClick = { onEdit(index) })
                        .padding(horizontal = OcSpacing.xs, vertical = OcSpacing.xs)
                        .testTag("image_editor_marker_$number"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).background(marker.color),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(number.toString(), style = MaterialTheme.typography.labelMedium, color = contrastOn(marker.color))
                    }
                    Text(
                        marker.instruction,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textBase,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = OcSpacing.sm),
                    )
                }
                OcIconButton(
                    Icons.Outlined.Delete,
                    stringResource(Res.string.image_editor_marker_delete, number),
                    { onDelete(index) },
                    Modifier.testTag("image_editor_marker_delete_$number"),
                    tint = c.iconMuted,
                )
            }
        }
    }
}
