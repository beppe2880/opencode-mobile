package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.resources.Res
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_close
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_code
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_description
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_diagram
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_failed
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_open
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_rendering
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_title
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.jetbrains.compose.resources.stringResource

/**
 * A Mermaid fence: its code while it streams, then the diagram, rendered once the fence is closed,
 * with a switch to its code. A source Mermaid rejects stays code.
 */
@Composable
internal fun MermaidBlock(fence: MermaidFence, code: @Composable () -> Unit) {
    if (!fence.closed) {
        code()
        return
    }
    val renderer = rememberMermaidRenderer()
    val colors = OcTheme.colors
    val theme = remember(colors) { mermaidConfig(colors) }
    val key = MermaidKey(fence.source, theme, LocalDensity.current.density)
    val result by produceState(renderer.cached(key), key) { value = renderer.cached(key) ?: renderer.render(key) }
    var showCode by rememberSaveable(fence.source) { mutableStateOf(false) }
    var fullScreen by remember { mutableStateOf(false) }
    var exporting by rememberSaveable(fence.source) { mutableStateOf(false) }
    val view = mermaidView(closed = true, showCode = showCode, rendered = result?.let { it is MermaidResult.Ready })
    val description = stringResource(Res.string.oc_mermaid_description, fence.type)
    Column(Modifier.fillMaxWidth().padding(vertical = OcSpacing.xs).testTag("markdown_mermaid")) {
        MermaidHeader(view, onShowCode = { showCode = it }, onOpen = { fullScreen = true }, onExport = { exporting = true })
        val ready = result as? MermaidResult.Ready
        if (view == MermaidView.Diagram && ready != null) {
            MermaidImage(ready, description)
            if (fullScreen) MermaidViewer(ready, description, onExport = { exporting = true }, onDismiss = { fullScreen = false })
        } else {
            code()
        }
    }
    if (exporting && result is MermaidResult.Ready) MermaidExportSheet(fence.source, fence.type, onDismiss = { exporting = false })
}

@Composable
private fun MermaidHeader(view: MermaidView, onShowCode: (Boolean) -> Unit, onOpen: () -> Unit, onExport: () -> Unit) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(bottom = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Icon(Icons.Outlined.AccountTree, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(16.dp))
        Text(stringResource(Res.string.oc_mermaid_title), style = MaterialTheme.typography.labelMedium, color = c.textMuted, modifier = Modifier.weight(1f))
        when (view) {
            MermaidView.Rendering -> {
                val label = stringResource(Res.string.oc_mermaid_rendering)
                OcSpinner(Modifier.semantics { contentDescription = label })
            }
            MermaidView.Failed -> Text(
                stringResource(Res.string.oc_mermaid_failed),
                style = MaterialTheme.typography.labelMedium,
                color = c.textMuted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("markdown_mermaid_failed"),
            )
            MermaidView.Diagram, MermaidView.Code -> {
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    MermaidToggle(stringResource(Res.string.oc_mermaid_diagram), view == MermaidView.Diagram, "markdown_mermaid_show_diagram") {
                        onShowCode(false)
                    }
                    MermaidToggle(stringResource(Res.string.oc_mermaid_code), view == MermaidView.Code, "markdown_mermaid_show_code") { onShowCode(true) }
                }
                OcIconButton(
                    icon = Icons.Outlined.Share,
                    contentDescription = stringResource(Res.string.oc_mermaid_export),
                    onClick = onExport,
                    tint = c.iconMuted,
                    modifier = Modifier.testTag("markdown_mermaid_export"),
                )
                if (view == MermaidView.Diagram) {
                    OcIconButton(
                        icon = Icons.Outlined.OpenInFull,
                        contentDescription = stringResource(Res.string.oc_mermaid_open),
                        onClick = onOpen,
                        tint = c.iconMuted,
                        modifier = Modifier.testTag("markdown_mermaid_open"),
                    )
                }
            }
            MermaidView.Streaming -> Unit
        }
    }
}

@Composable
private fun MermaidToggle(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    OcChip(
        text = label,
        onClick = onClick,
        selected = selected,
        modifier = Modifier
            .semantics {
                this.selected = selected
                role = Role.Tab
            }
            .testTag(tag),
    )
}

/** The diagram at its size, or as wide as the message when wider. */
@Composable
private fun MermaidImage(ready: MermaidResult.Ready, description: String) {
    val colors = OcTheme.colors
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OcRadius.md))
            .background(mermaidBackground(colors))
            .padding(OcSpacing.sm)
            .testTag("markdown_mermaid_diagram"),
        contentAlignment = Alignment.Center,
    ) {
        val natural = (ready.image.width / ready.scale).dp
        Image(
            bitmap = ready.image,
            contentDescription = description,
            contentScale = ContentScale.Fit,
            modifier = Modifier.width(min(natural, maxWidth)).aspectRatio(ready.image.width.toFloat() / ready.image.height),
        )
    }
}

/** The diagram full screen: pinch to zoom, drag when zoomed, double tap to toggle zoom. */
@Composable
private fun MermaidViewer(ready: MermaidResult.Ready, description: String, onExport: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val colors = OcTheme.colors
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        Box(Modifier.fillMaxSize().exposeTestTags().background(mermaidBackground(colors)).testTag("markdown_mermaid_viewer")) {
            Image(
                bitmap = ready.image,
                contentDescription = description,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(OcSpacing.md)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                scale = (scale * event.calculateZoom()).coerceIn(1f, 8f)
                                offset = if (scale == 1f) Offset.Zero else offset + event.calculatePan()
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            if (scale > 1f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 3f
                            }
                        })
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(OcSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                OcIconButton(
                    icon = Icons.Outlined.Share,
                    contentDescription = stringResource(Res.string.oc_mermaid_export),
                    onClick = onExport,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.layer03)
                        .testTag("markdown_mermaid_viewer_export"),
                )
                OcIconButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(Res.string.oc_close),
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.layer03)
                        .testTag("markdown_mermaid_viewer_close"),
                )
            }
        }
    }
}
