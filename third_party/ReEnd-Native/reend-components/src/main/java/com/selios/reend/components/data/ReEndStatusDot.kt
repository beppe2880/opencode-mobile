package com.selios.reend.components.data

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndShadowSpec
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndBoxShadow

/** Estado del [ReEndStatusDot] (`online` / `offline` / `busy`). */
enum class ReEndStatusDotStatus { Online, Offline, Busy }

/** Etiqueta canónica del estado (siempre debe acompañar al color). */
val ReEndStatusDotStatus.label: String
    get() = when (this) {
        ReEndStatusDotStatus.Online -> "Online"
        ReEndStatusDotStatus.Offline -> "Offline"
        ReEndStatusDotStatus.Busy -> "Busy"
    }

/** Tamaños del rombo. `Sm` es el patrón web (8 dp). */
enum class ReEndStatusDotSize(val dp: Dp) {
    Sm(8.dp),
    Md(10.dp),
    Lg(12.dp),
}

internal fun reEndStatusDotColor(
    colors: ReEndColors,
    status: ReEndStatusDotStatus,
): Color = when (status) {
    ReEndStatusDotStatus.Online -> colors.green
    ReEndStatusDotStatus.Offline -> colors.grayMid
    ReEndStatusDotStatus.Busy -> colors.destructive
}

/** Solo online/busy tienen glow en la spec; offline es plano. */
internal fun reEndStatusDotHasGlow(status: ReEndStatusDotStatus): Boolean =
    status != ReEndStatusDotStatus.Offline

/**
 * Status dot público — rombo de estado con glow opcional.
 *
 * Portado del patrón `10.7 Status dot` de `04-data-display.md`. El rombo es un
 * cuadrado rotado 45° (no un círculo). **El color nunca es la única señal**:
 * cuando [label] es `null` se publica [contentDescription] con el estado
 * canónico; cuando hay [label], el texto visible acompaña al rombo.
 *
 * ```kotlin
 * ReEndStatusDot(status = ReEndStatusDotStatus.Online, label = "Online")
 * ReEndStatusDot(status = ReEndStatusDotStatus.Busy)
 * ```
 *
 * @param status estado representado.
 * @param modifier modifier del contenedor.
 * @param size tamaño del rombo.
 * @param label texto visible junto al rombo; `null` deja solo el rombo.
 * @param contentDescription descripción accesible cuando no hay [label].
 */
@Composable
fun ReEndStatusDot(
    status: ReEndStatusDotStatus,
    modifier: Modifier = Modifier,
    size: ReEndStatusDotSize = ReEndStatusDotSize.Sm,
    label: String? = null,
    contentDescription: String? = null,
) {
    val colors = ReEndTheme.colors
    val description = contentDescription ?: status.label

    if (label == null) {
        Box(modifier = modifier) {
            ReEndStatusDotGlyph(
                status = status,
                size = size,
                description = description,
                announce = true,
            )
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReEndStatusDotGlyph(
                status = status,
                size = size,
                description = description,
                announce = false,
            )
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = colors.foreground,
                ),
            )
        }
    }
}

@Composable
private fun ReEndStatusDotGlyph(
    status: ReEndStatusDotStatus,
    size: ReEndStatusDotSize,
    description: String,
    announce: Boolean,
) {
    val colors = ReEndTheme.colors
    val color = reEndStatusDotColor(colors, status)
    Box(
        modifier = Modifier
            .size(size.dp)
            .graphicsLayer { rotationZ = 45f }
            .then(
                if (reEndStatusDotHasGlow(status)) {
                    // `box-shadow: 0 0 6px <color> / .5` sobre la silueta del rombo.
                    Modifier.reEndBoxShadow(
                        ReEndShadowSpec(
                            color = color.copy(alpha = 0.5f),
                            blur = 6.dp,
                        ),
                    )
                } else {
                    Modifier
                },
            )
            .background(color)
            .clearAndSetSemantics {
                if (announce) this.contentDescription = description
            },
    )
}
