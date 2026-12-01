package com.selios.reend.components.signature

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.components.icons.ReEndIcons

/*
 * Iconos de trazo equivalentes a los de `lucide-react` usados por los componentes
 * signature. Delegan en el set compartido `components/icons/ReEndIcons.kt` para que
 * toda la librería use la misma geometría (viewport 24×24, stroke-width 2, caps/joins
 * redondeados). Así se evita duplicar los paths y se mantiene la API de los helpers.
 */

@Composable
internal fun ReEndCrosshairIcon(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
) {
    Icon(
        imageVector = ReEndIcons.Crosshair,
        contentDescription = null,
        tint = color,
        modifier = modifier.size(size).clearAndSetSemantics {},
    )
}

@Composable
internal fun ReEndTerminalIcon(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
) {
    Icon(
        imageVector = ReEndIcons.Terminal,
        contentDescription = null,
        tint = color,
        modifier = modifier.size(size).clearAndSetSemantics {},
    )
}

@Composable
internal fun ReEndAlertTriangleIcon(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    Icon(
        imageVector = ReEndIcons.AlertTriangle,
        contentDescription = null,
        tint = color,
        modifier = modifier.size(size).clearAndSetSemantics {},
    )
}
