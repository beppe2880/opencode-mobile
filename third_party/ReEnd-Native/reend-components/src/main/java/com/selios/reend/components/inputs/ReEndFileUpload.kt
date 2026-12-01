package com.selios.reend.components.inputs

import android.content.ClipData
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndMotionDuration
import java.util.Locale
import kotlin.math.sqrt

/** Estado global de la zona de subida (equivale a `FileUploadState` en React). */
enum class ReEndFileUploadState { Idle, Hover, Dragging, DragInvalid, Uploading, Success, Error, Disabled }

/** Estado de cada archivo de la lista. */
enum class ReEndFileStatus { Uploading, Done, Error }

/** Elemento de archivo ya subido/validado, provisto por el host. */
data class ReEndUploadFile(
    val name: String,
    val sizeBytes: Long,
    val status: ReEndFileStatus = ReEndFileStatus.Uploading,
    val progress: Int = 0,
    val error: String? = null,
    /** Miniatura opcional (equivalente a `previewUrl` en React). */
    val preview: Painter? = null,
    /**
     * URI opcional del archivo. Si se indica, la fila se puede arrastrar fuera de la app
     * (drag & drop nativo de Android) mientras [ReEndFileUpload] lo permita.
     */
    val uri: Uri? = null,
)

/** Teclas que activan la zona de subida cuando tiene el foco (Enter/Espacio/centro DPAD). */
internal fun isReEndFileUploadActivationKey(key: Key): Boolean =
    key == Key.Enter || key == Key.NumPadEnter || key == Key.Spacebar || key == Key.DirectionCenter

/**
 * File upload ReEnd — portado de `FileUpload`. Renderiza la zona de drop y la lista
 * de archivos. El host provee el picker vía [onRequestPick] (invocado al pulsar la zona
 * o al activarla con Enter/Espacio/centro DPAD).
 *
 * Drag & drop:
 * - La zona acepta arrastres externos de Android cuando [onDropUris] no es `null`
 *   (`dragAndDropTarget` + `ClipData`); el host decide la validación final de tipo/tamaño.
 * - Las filas con [ReEndUploadFile.uri] se pueden arrastrar fuera de la app
 *   (`dragAndDropSource`), salvo que [enableFileDragOut] sea `false`.
 *
 * @param onDropUris callback con los URIs soltados sobre la zona. `null` desactiva la recepción.
 * @param enableFileDragOut permite exportar las filas que tienen [ReEndUploadFile.uri].
 */
@Composable
fun ReEndFileUpload(
    modifier: Modifier = Modifier,
    state: ReEndFileUploadState = ReEndFileUploadState.Idle,
    progress: Int = 0,
    error: String? = null,
    acceptLabel: String? = null,
    maxSizeMb: Int? = null,
    files: List<ReEndUploadFile> = emptyList(),
    onRequestPick: () -> Unit = {},
    onRemoveFile: (Int) -> Unit = {},
    onDropUris: ((List<Uri>) -> Unit)? = null,
    enableFileDragOut: Boolean = true,
) {
    val colors = ReEndTheme.colors
    val isDisabled = state == ReEndFileUploadState.Disabled

    val zoneInteraction = remember { MutableInteractionSource() }
    val zoneHovered by zoneInteraction.collectIsHoveredAsState()
    var dropState by remember { mutableStateOf<ReEndFileUploadState?>(null) }

    // El hover interno solo se aplica al estado Idle y no altera el contenido idle
    // (botón/instrucciones), para que la zona siga siendo clickeable con ratón.
    val displayState = when {
        isDisabled -> ReEndFileUploadState.Disabled
        dropState != null -> dropState ?: state
        state == ReEndFileUploadState.Idle && zoneHovered -> ReEndFileUploadState.Hover
        else -> state
    }
    val isInternalHover = displayState == ReEndFileUploadState.Hover && state == ReEndFileUploadState.Idle
    val showIdleContent = state == ReEndFileUploadState.Idle && dropState == null

    val bg by animateColorAsState(
        targetValue = when (displayState) {
            ReEndFileUploadState.Dragging -> colors.primary.copy(alpha = 0.03f)
            ReEndFileUploadState.DragInvalid, ReEndFileUploadState.Error -> colors.destructive.copy(alpha = 0.03f)
            ReEndFileUploadState.Success -> colors.green.copy(alpha = 0.03f)
            ReEndFileUploadState.Disabled -> colors.surfaceCanvas
            else -> colors.surface0
        },
        // 200 ms: feedback de zona documentado en el sistema.
        animationSpec = tween(reEndMotionDuration(200)),
        label = "uploadZoneBg",
    )
    val borderColor by animateColorAsState(
        targetValue = when (displayState) {
            ReEndFileUploadState.Hover -> colors.border.copy(alpha = 0.7f)
            ReEndFileUploadState.Dragging -> colors.primary
            ReEndFileUploadState.DragInvalid -> colors.destructive
            ReEndFileUploadState.Success -> colors.green.copy(alpha = 0.4f)
            ReEndFileUploadState.Error -> colors.destructive.copy(alpha = 0.4f)
            ReEndFileUploadState.Disabled -> colors.border.copy(alpha = 0.5f)
            else -> colors.border
        },
        // 200 ms: feedback de zona documentado en el sistema.
        animationSpec = tween(reEndMotionDuration(200)),
        label = "uploadZoneBorder",
    )
    val iconColor = when (displayState) {
        ReEndFileUploadState.Idle -> colors.mutedForeground.copy(alpha = 0.7f)
        ReEndFileUploadState.Hover -> colors.mutedForeground
        ReEndFileUploadState.Dragging -> colors.primary
        ReEndFileUploadState.DragInvalid -> colors.destructive
        ReEndFileUploadState.Uploading -> colors.primary.copy(alpha = 0.4f)
        ReEndFileUploadState.Success -> colors.green
        ReEndFileUploadState.Error -> colors.destructive
        ReEndFileUploadState.Disabled -> colors.mutedForeground.copy(alpha = 0.4f)
    }
    val labelColor = if (displayState == ReEndFileUploadState.Idle) colors.foreground.copy(alpha = 0.8f) else iconColor
    // `transition-colors` del icono y del label (el contenedor usa 200ms).
    val animatedIconColor by animateColorAsState(
        iconColor,
        tween(reEndMotionDuration(200)),
        label = "uploadIconColor",
    )
    val animatedLabelColor by animateColorAsState(
        labelColor,
        tween(reEndMotionDuration(200)),
        label = "uploadLabelColor",
    )
    val label = if (isInternalHover) {
        "Drag files here or click to upload"
    } else {
        when (displayState) {
            ReEndFileUploadState.Idle -> "Drag files here or click to upload"
            ReEndFileUploadState.Hover -> "Release to upload"
            ReEndFileUploadState.Dragging -> "Drop to upload"
            ReEndFileUploadState.DragInvalid -> "File type not supported"
            ReEndFileUploadState.Uploading -> "Uploading..."
            ReEndFileUploadState.Success -> "Upload complete"
            ReEndFileUploadState.Error -> "Upload failed"
            ReEndFileUploadState.Disabled -> "Upload disabled"
        }
    }
    val icon = when (displayState) {
        ReEndFileUploadState.DragInvalid, ReEndFileUploadState.Error -> "✕"
        ReEndFileUploadState.Uploading -> "◆"
        ReEndFileUploadState.Success -> "✓"
        else -> "↑"
    }
    val dashed = displayState == ReEndFileUploadState.Idle ||
        displayState == ReEndFileUploadState.Hover ||
        displayState == ReEndFileUploadState.Dragging ||
        displayState == ReEndFileUploadState.DragInvalid ||
        displayState == ReEndFileUploadState.Disabled

    val selectInteraction = remember { MutableInteractionSource() }
    val selectHovered by selectInteraction.collectIsHoveredAsState()

    // Recepción de archivos externos (DragEvent de Android → URIs).
    val dropTargetModifier = if (onDropUris != null) {
        Modifier.reEndFileDropTarget(
            enabled = !isDisabled,
            onDragStateChange = { dropState = it },
            onDropUris = onDropUris,
        )
    } else {
        Modifier
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(ReEndSpace.s2)) {
        // ── Zona de drop ──
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                // `disabled && "opacity-50"`
                .graphicsLayer { alpha = if (isDisabled) 0.5f else 1f }
                .background(bg)
                .then(
                    if (dashed) {
                        Modifier.dashedBorder(borderColor, strokeWidth = 2.dp)
                    } else {
                        Modifier.border(2.dp, borderColor)
                    },
                )
                .then(dropTargetModifier)
                .semantics {
                    role = Role.Button
                    contentDescription = "File upload zone"
                    stateDescription = label
                    if (isDisabled) disabled()
                }
                .onPreviewKeyEvent { event ->
                    if (!isDisabled &&
                        event.type == KeyEventType.KeyDown &&
                        isReEndFileUploadActivationKey(event.key)
                    ) {
                        onRequestPick()
                        true
                    } else {
                        false
                    }
                }
                .then(
                    if (isDisabled) {
                        Modifier
                    } else {
                        Modifier.clickable(
                            interactionSource = zoneInteraction,
                            onClick = onRequestPick,
                        )
                    },
                )
                .padding(vertical = 48.dp, horizontal = ReEndSpace.s6),
        ) {
            Text(
                text = icon,
                color = animatedIconColor,
                fontSize = 48.sp, // text-5xl
                modifier = Modifier.padding(bottom = ReEndSpace.s4),
            )
            Text(
                text = label,
                color = animatedLabelColor,
                style = TextStyle(fontSize = 14.sp),
                modifier = Modifier.padding(bottom = ReEndSpace.s1),
            )

            if (showIdleContent) {
                Text(
                    text = buildString {
                        if (acceptLabel != null) append(acceptLabel)
                        if (maxSizeMb != null) append(if (acceptLabel != null) " " else "").append("up to $maxSizeMb MB")
                    },
                    color = colors.mutedForeground.copy(alpha = 0.7f),
                    style = TextStyle(fontSize = 12.sp),
                    modifier = Modifier.padding(top = ReEndSpace.s1),
                )
            }

            if (showIdleContent) {
                Text(
                    text = "[SELECT FILES]",
                    style = TextStyle(
                        fontFamily = Orbitron,
                        fontSize = 11.sp,
                        letterSpacing = 0.05.em,
                        color = if (selectHovered) colors.primary else colors.mutedForeground,
                    ),
                    modifier = Modifier
                        .padding(top = ReEndSpace.s4)
                        .semantics { role = Role.Button }
                        .clickable(
                            interactionSource = selectInteraction,
                            indication = null,
                            enabled = !isDisabled,
                            onClick = onRequestPick,
                        )
                        .hoverable(interactionSource = selectInteraction)
                        .border(1.dp, if (selectHovered) colors.primary else colors.border)
                        .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s2),
                )
            }

            if (displayState == ReEndFileUploadState.Uploading && files.isEmpty()) {
                ZoneProgressBar(progress = progress)
            }

            if (error != null) {
                Text(
                    text = error,
                    color = colors.destructive,
                    style = TextStyle(
                        fontFamily = com.selios.reend.foundation.theme.JetBrainsMono,
                        fontSize = 11.sp,
                    ),
                    modifier = Modifier.padding(top = ReEndSpace.s2),
                )
            }
        }

        // ── Lista de archivos ──
        files.forEachIndexed { index, file ->
            FileRow(
                file = file,
                dragOutEnabled = enableFileDragOut,
                onRemove = { onRemoveFile(index) },
            )
        }
    }
}

@Composable
private fun ZoneProgressBar(progress: Int) {
    val colors = ReEndTheme.colors
    val fraction by animateFloatAsState(
        targetValue = (progress.coerceIn(0, 100)) / 100f,
        animationSpec = tween(reEndMotionDuration(ReEndDuration.normal)),
        label = "zoneProgress",
    )
    Column(modifier = Modifier.padding(top = ReEndSpace.s3).width(200.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(colors.surface2),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(colors.primary),
            )
        }
        Text(
            text = "${progress.coerceIn(0, 100)}%",
            color = colors.mutedForeground,
            style = TextStyle(fontFamily = Orbitron, fontSize = 11.sp),
            modifier = Modifier.padding(top = ReEndSpace.s1).align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun FileRow(
    file: ReEndUploadFile,
    dragOutEnabled: Boolean,
    onRemove: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val progressFraction by animateFloatAsState(
        targetValue = file.progress.coerceIn(0, 100) / 100f,
        animationSpec = tween(reEndMotionDuration(ReEndDuration.normal)),
        label = "fileProgress",
    )
    val removeInteraction = remember { MutableInteractionSource() }
    val removeHovered by removeInteraction.collectIsHoveredAsState()
    val dragSourceModifier = if (dragOutEnabled && file.uri != null) {
        Modifier.reEndFileDragSource(file)
    } else {
        Modifier
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
        modifier = Modifier
            .fillMaxWidth()
            .then(dragSourceModifier)
            .border(1.dp, colors.border)
            .background(colors.surface1)
            .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s3),
    ) {
        // Miniatura (80×80) o icono de archivo (40×40)
        if (file.preview != null) {
            Image(
                painter = file.preview,
                contentDescription = file.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(80.dp)
                    .border(1.dp, colors.border)
                    .background(colors.surface1),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(colors.surface2),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "◆", color = colors.mutedForeground, fontSize = 18.sp)
            }
        }

        // Información
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                color = colors.foreground,
                style = TextStyle(fontSize = 14.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = String.format(Locale.US, "%.1f MB", file.sizeBytes / 1048576.0),
                color = colors.mutedForeground.copy(alpha = 0.7f),
                style = TextStyle(fontFamily = Orbitron, fontSize = 11.sp),
            )

            when (file.status) {
                ReEndFileStatus.Uploading -> {
                    Box(
                        modifier = Modifier
                            .padding(top = ReEndSpace.s2)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(colors.surface2),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progressFraction)
                                .background(colors.primary),
                        )
                    }
                }
                ReEndFileStatus.Done -> {
                    Box(
                        modifier = Modifier
                            .padding(top = ReEndSpace.s2)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(colors.green),
                    )
                }
                ReEndFileStatus.Error -> {
                    Box(
                        modifier = Modifier
                            .padding(top = ReEndSpace.s2)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(colors.destructive),
                    )
                    if (file.error != null) {
                        Text(
                            text = file.error,
                            color = colors.destructive,
                            style = TextStyle(
                                fontFamily = com.selios.reend.foundation.theme.JetBrainsMono,
                                fontSize = 11.sp,
                            ),
                            modifier = Modifier.padding(top = ReEndSpace.s1),
                        )
                    }
                }
            }
        }

        // Estado / porcentaje
        when (file.status) {
            ReEndFileStatus.Uploading -> Text(
                text = "${file.progress.coerceIn(0, 100)}%",
                color = colors.mutedForeground,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                style = TextStyle(fontFamily = Orbitron, fontSize = 11.sp),
                modifier = Modifier.widthIn(min = 36.dp),
            )
            ReEndFileStatus.Done -> Text(text = "✓", color = colors.green, fontSize = 14.sp)
            ReEndFileStatus.Error -> Text(text = "✕", color = colors.destructive, fontSize = 14.sp)
        }

        // Eliminar
        Box(
            modifier = Modifier
                .size(40.dp)
                .semantics { role = Role.Button; contentDescription = "Remove ${file.name}" }
                .clickable(
                    interactionSource = removeInteraction,
                    indication = null,
                    onClick = onRemove,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "✕",
                color = if (removeHovered) colors.destructive else colors.mutedForeground.copy(alpha = 0.7f),
                fontSize = 14.sp,
            )
        }
    }
}

/** URIs contenidos en un evento de drag & drop de Android. */
private fun DragAndDropEvent.reEndUris(): List<Uri> {
    val clip = toAndroidDragEvent().clipData ?: return emptyList()
    return buildList {
        for (index in 0 until clip.itemCount) {
            clip.getItemAt(index).uri?.let(::add)
        }
    }
}

/**
 * Zona receptora de archivos externos. Acepta cualquier `ClipData` con descripción
 * (para poder distinguir visualmente un arrastre inválido) y solo consume si hay URIs.
 */
@Composable
private fun Modifier.reEndFileDropTarget(
    enabled: Boolean,
    onDragStateChange: (ReEndFileUploadState?) -> Unit,
    onDropUris: (List<Uri>) -> Unit,
): Modifier {
    if (!enabled) return this
    val currentOnDragStateChange by rememberUpdatedState(onDragStateChange)
    val currentOnDropUris by rememberUpdatedState(onDropUris)
    val target = remember {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                currentOnDragStateChange(
                    if (event.reEndUris().isNotEmpty()) {
                        ReEndFileUploadState.Dragging
                    } else {
                        ReEndFileUploadState.DragInvalid
                    },
                )
            }

            override fun onExited(event: DragAndDropEvent) {
                currentOnDragStateChange(null)
            }

            override fun onEnded(event: DragAndDropEvent) {
                currentOnDragStateChange(null)
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                val uris = event.reEndUris()
                currentOnDragStateChange(null)
                if (uris.isEmpty()) return false
                currentOnDropUris(uris)
                return true
            }
        }
    }
    return dragAndDropTarget(
        shouldStartDragAndDrop = { event -> event.toAndroidDragEvent().clipData != null },
        target = target,
    )
}

/**
 * Permite arrastrar una fila fuera de la app cuando tiene URI. Compose gestiona el
 * inicio del gesto (pulsación larga) y solo pide los datos de transferencia.
 */
private fun Modifier.reEndFileDragSource(file: ReEndUploadFile): Modifier {
    val uri = file.uri ?: return this
    return dragAndDropSource(
        transferData = {
            DragAndDropTransferData(
                clipData = ClipData.newRawUri(file.name, uri),
            )
        },
    )
}


/** Borde discontinuo (aproxima `border-2 border-dashed` del CSS, no soportado nativamente). */
private fun Modifier.dashedBorder(
    color: Color,
    strokeWidth: Dp = 1.dp,
    dash: Dp = 6.dp,
    gap: Dp = 4.dp,
): Modifier = drawBehind {
    val strokePx = strokeWidth.toPx()
    val dashPx = dash.toPx()
    val gapPx = gap.toPx()
    val total = dashPx + gapPx

    fun dashedLine(start: Offset, end: Offset) {
        val dx = end.x - start.x
        val dy = end.y - start.y
        val length = sqrt(dx * dx + dy * dy)
        if (length <= 0f) return
        var t = 0f
        while (t < length) {
            val s = t / length
            val e = (t + dashPx).coerceAtMost(length) / length
            drawLine(
                color = color,
                start = Offset(start.x + dx * s, start.y + dy * s),
                end = Offset(start.x + dx * e, start.y + dy * e),
                strokeWidth = strokePx,
            )
            t += total
        }
    }

    // El borde CSS se pinta dentro del box; centrar el trazo en el borde dejaría
    // 1dp fuera del componente (y del clip de la zona), así que se inserta medio trazo.
    val o = strokePx / 2f
    val w = size.width
    val h = size.height
    dashedLine(Offset(o, o), Offset(w - o, o))
    dashedLine(Offset(w - o, o), Offset(w - o, h - o))
    dashedLine(Offset(w - o, h - o), Offset(o, h - o))
    dashedLine(Offset(o, h - o), Offset(o, o))
}
