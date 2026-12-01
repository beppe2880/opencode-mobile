package com.selios.reend.patterns

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.core.reEndSafeArea
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndIcon
import com.selios.reend.foundation.theme.ReEndOpacity
import com.selios.reend.foundation.theme.ReEndShadowSpec
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndBoxShadow

// ─── Lógica pura (testable) ──────────────────────────────────────────────────

/** Altura canónica del FAB (56 dp). */
internal fun reEndFabHeight(): Dp = 56.dp

/** Solo el FAB de icono reserva un cuadrado de 56 dp. */
internal fun reEndFabMinWidth(extended: Boolean): Dp = if (extended) 0.dp else reEndFabHeight()

/** Un FAB es extendido solo si se pidió y hay una etiqueta visible. */
internal fun reEndFabIsExtended(extended: Boolean, label: String?): Boolean =
    extended && !label.isNullOrBlank()

/** Escala hover/press; reduce-motion la fija en 1 (sin transformación). */
internal fun reEndFabScaleTarget(
    hovered: Boolean,
    pressed: Boolean,
    reduceMotion: Boolean,
): Float = when {
    reduceMotion -> 1f
    pressed -> 0.97f
    hovered -> 1.05f
    else -> 1f
}

/** Etiqueta accesible: el label visible manda en el FAB extendido. */
internal fun reEndFabAccessibleLabel(
    extended: Boolean,
    label: String?,
    contentDescription: String,
): String = if (extended && !label.isNullOrBlank()) label else contentDescription

// ─── Componente ──────────────────────────────────────────────────────────────

/**
 * FAB flotante portado de `PatternsSection` (`#fab`).
 *
 * ## Forma
 *
 * - **Icono:** rombo de 56 dp (`clip-path: polygon(50% 0%, 100% 50%, 50% 100%, 0% 50%)`),
 *   área táctil completa.
 * - **Extendido:** píldora `clip-corner` de 56 dp de alto con icono + etiqueta.
 *   Se activa con `extended = true` y un [label] no vacío.
 *
 * ## Interacción y accesibilidad
 *
 * Rol de botón, `contentDescription` obligatoria (por defecto el label en modo
 * extendido), hover `scale(1.05)`, press `scale(0.97)` y foco visible fuera del
 * recorte. Con reduce-motion no se escala. El icono del FAB extendido es decorativo
 * para no duplicar el label.
 *
 * ## Estilo
 *
 * Fondo `primary`, contenido `primaryForeground`, glow `8dp/32dp` al 40 % que sube a
 * `12dp/48dp` al 60 % con hover. Sin colores literales.
 *
 * Para anclarlo a la esquina inferior derecha con safe area usa [ReEndFabDock].
 *
 * @param onClick acción del FAB.
 * @param label etiqueta visible; su presencia activa el modo extendido por defecto.
 * @param extended fuerza/desactiva la forma extendida.
 * @param contentDescription descripción accesible.
 * @param icon icono (por defecto `+`).
 * @param enabled habilita la interacción.
 */
@Composable
fun ReEndFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    extended: Boolean = label != null,
    contentDescription: String = label ?: "Open actions",
    icon: ImageVector = ReEndIcons.Plus,
    enabled: Boolean = true,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val isExtended = reEndFabIsExtended(extended, label)
    val shape: Shape = if (isExtended) ReEndClipCornerShape(12.dp) else ReEndPatternDiamondShape

    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = reEndFabScaleTarget(hovered, pressed, reduceMotion),
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else ReEndDuration.fast,
            easing = ReEndEasing.default,
        ),
        label = "fabScale",
    )
    val glow = ReEndShadowSpec(
        color = colors.primary.copy(alpha = if (hovered) 0.6f else 0.4f),
        offsetY = if (hovered) 12.dp else 8.dp,
        blur = if (hovered) 48.dp else 32.dp,
    )
    val accessibleLabel = reEndFabAccessibleLabel(isExtended, label, contentDescription)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else ReEndOpacity.disabled
            }
            .height(reEndFabHeight())
            .then(
                if (isExtended) {
                    Modifier.heightIn(min = reEndFabHeight())
                } else {
                    Modifier
                        .width(reEndFabMinWidth(isExtended))
                        .height(reEndFabHeight())
                },
            )
            .reEndBoxShadow(glow, shape)
            .reEndFocusVisible(
                interactionSource = interaction,
                enabled = enabled,
                shape = shape,
                color = colors.primary,
                offset = 4.dp,
            )
            .clip(shape)
            .background(colors.primary)
            .hoverable(interaction, enabled = enabled)
            .reEndHandCursor()
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = accessibleLabel,
                onClick = onClick,
            )
            .semantics {
                this.contentDescription = accessibleLabel
                if (!enabled) disabled()
            }
            .padding(horizontal = if (isExtended) ReEndSpace.s5 else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isExtended) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primaryForeground,
                    modifier = Modifier.size(ReEndIcon.sm),
                )
                Text(
                    text = label.orEmpty().uppercase(),
                    style = TextStyle(
                        fontFamily = Orbitron,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.08.em,
                    ),
                    color = colors.primaryForeground,
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primaryForeground,
                modifier = Modifier.size(ReEndIcon.md),
            )
        }
    }
}

/**
 * Contenedor de pantalla con el FAB anclado a una esquina y safe area.
 *
 * Uso:
 * ```kotlin
 * ReEndFabDock(fab = { ReEndFab(onClick = ::openChat, label = "CHAT") }) {
 *     ScreenContent()
 * }
 * ```
 *
 * @param alignment esquina del FAB (`BottomEnd` por defecto).
 * @param padding separación de 24 dp respecto al borde.
 * @param content contenido de la pantalla.
 * @param fab FAB u otro overlay.
 */
@Composable
fun ReEndFabDock(
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.BottomEnd,
    padding: Dp = ReEndSpace.s6,
    content: @Composable BoxScope.() -> Unit = {},
    fab: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        content()
        Box(
            modifier = Modifier
                .align(alignment)
                .reEndSafeArea(
                    sides = WindowInsetsSides.Bottom + WindowInsetsSides.End,
                )
                .padding(padding),
        ) {
            fab()
        }
    }
}
