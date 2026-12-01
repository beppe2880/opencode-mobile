package com.selios.reend.components.signature

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndSlotTextStyle
import com.selios.reend.components.core.reEndClickHandler
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.core.reEndInView
import com.selios.reend.components.core.rememberReEndInView
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndKeyframe
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndGlow
import com.selios.reend.foundation.theme.reEndInfiniteFloat
import com.selios.reend.foundation.theme.reEndTween
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/* ──────────────────────────────────────────────────────────────────────────
 * ReEndTacticalPanel — portado de `tactical-panel.tsx`
 * ────────────────────────────────────────────────────────────────────────── */

enum class ReEndPanelStatus { Online, Warning, Offline, Scanning }

internal fun panelStatusLabel(status: ReEndPanelStatus): String = when (status) {
    ReEndPanelStatus.Online -> "ONLINE"
    ReEndPanelStatus.Warning -> "CAUTION"
    ReEndPanelStatus.Offline -> "OFFLINE"
    ReEndPanelStatus.Scanning -> "SCANNING"
}

internal fun panelStatusColor(status: ReEndPanelStatus, colors: ReEndColors): Color = when (status) {
    ReEndPanelStatus.Online -> colors.green
    ReEndPanelStatus.Warning -> colors.yellow
    ReEndPanelStatus.Offline -> colors.red
    ReEndPanelStatus.Scanning -> colors.cyan
}

/**
 * Panel táctico con cabecera de estado y esquinas decorativas. Colapsable.
 *
 * Paridad web: sin `clip-corner` (borde recto), scanlines `rgba(255,255,255,.015)`
 * de 2 px cada 4 px por encima del contenido, cuatro esquinas de 24 dp y transición
 * de colapso de 300 ms. Admite modo controlado ([collapsed]) igual que React.
 */
@Composable
fun ReEndTacticalPanel(
    modifier: Modifier = Modifier,
    title: String,
    status: ReEndPanelStatus = ReEndPanelStatus.Online,
    collapsible: Boolean = false,
    initiallyCollapsed: Boolean = false,
    collapsed: Boolean? = null,
    onCollapseChange: ((Boolean) -> Unit)? = null,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    var internalCollapsed by remember { mutableStateOf(initiallyCollapsed) }
    val isControlled = collapsed != null
    val isCollapsed = collapsed ?: internalCollapsed
    val cornerColor = colors.primary.copy(alpha = 0.4f)
    val isLight = colors.background.luminance() > 0.5f
    val headerInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .background(colors.surface1)
            .border(1.dp, colors.border)
            .drawWithContent {
                drawContent()
                // `scanline-overlay` (::after) se pinta por encima del contenido.
                drawReEndScanlines(isLight)
                drawHudCorners(cornerColor, length = 24.dp.toPx(), inset = 1.dp.toPx())
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface0)
                .drawBehind {
                    drawLine(colors.border, Offset(0f, size.height - 0.5.dp.toPx()), Offset(size.width, size.height - 0.5.dp.toPx()), 1.dp.toPx())
                }
                .then(
                    if (collapsible) {
                        // La cabecera web no muestra ripple (es un div con onClick).
                        Modifier
                            .reEndFocusVisible(
                                interactionSource = headerInteraction,
                                color = colors.primary,
                                inset = true,
                            )
                            .clickable(
                                interactionSource = headerInteraction,
                                indication = null,
                                role = Role.Button,
                            ) {
                                val next = !isCollapsed
                                if (!isControlled) internalCollapsed = next
                                onCollapseChange?.invoke(next)
                            }
                    } else {
                        Modifier
                    },
                )
                .semantics {
                    if (collapsible) {
                        stateDescription = if (isCollapsed) "Collapsed" else "Expanded"
                    }
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReEndCrosshairIcon(color = colors.primary)
            Spacer(Modifier.width(12.dp))
            Text(
                text = title.uppercase(),
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 11.sp,
                    lineHeight = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.15.em,
                ),
                color = colors.foreground,
            )
            if (collapsible) {
                // gap-3 (12) + ml-1 (4) = 16 dp hasta el indicador +/−.
                Spacer(Modifier.width(16.dp))
                Text(
                    text = if (isCollapsed) "+" else "−",
                    // `leading-none`
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 14.sp, lineHeight = 14.sp),
                    color = colors.primary.copy(alpha = 0.6f),
                )
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ReEndStatusDiamond(color = panelStatusColor(status, colors), pulsing = status == ReEndPanelStatus.Scanning && !reduceMotion)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = panelStatusLabel(status),
                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp, letterSpacing = 0.1.em),
                    color = colors.mutedForeground,
                )
            }
            if (headerAction != null) {
                Spacer(Modifier.width(12.dp))
                // La web envuelve `headerAction` con stopPropagation: interactuar con
                // la acción no debe plegar/desplegar el panel.
                Box(Modifier.pointerInput(Unit) { detectTapGestures { } }) {
                    headerAction()
                }
            }
        }

        if (reduceMotion) {
            if (!isCollapsed) {
                Box(Modifier.padding(20.dp)) { content() }
            }
        } else {
            AnimatedVisibility(
                visible = !isCollapsed,
                enter = expandVertically(
                    expandFrom = Alignment.Top,
                    animationSpec = tween(ReEndDuration.normal, easing = ReEndEasing.sharp),
                ),
                exit = shrinkVertically(
                    shrinkTowards = Alignment.Top,
                    animationSpec = tween(ReEndDuration.normal, easing = ReEndEasing.sharp),
                ),
            ) {
                Box(Modifier.padding(20.dp)) { content() }
            }
        }
    }
}

@Composable
private fun ReEndStatusDiamond(color: Color, pulsing: Boolean) {
    // Tailwind `animate-pulse`: 2 s ease-in-out, opacity 1 → .5 → 1.
    val alpha = reEndInfiniteFloat(
        spec = ReEndMotionSpecs.pulseAlphaLoop(),
        initialValue = 1f,
        targetValue = 0.5f,
        label = "status-diamond-pulse",
        frozenValue = 1f,
    )
    Box(
        Modifier
            .size(8.dp)
            .graphicsLayer {
                rotationZ = 45f
                this.alpha = if (pulsing) alpha else 1f
            }
            .background(color)
            .clearAndSetSemantics {},
    )
}

/* ──────────────────────────────────────────────────────────────────────────
 * ReEndHoloCard — portado de `holo-card.tsx`
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Rol semántico de la tarjeta: solo es un botón cuando tiene [onClick].
 * Sin handler se mantiene decorativa (sin rol ni acción).
 */
internal fun holoCardRole(onClick: (() -> Unit)?): Role? = if (onClick != null) Role.Button else null

/**
 * Escala de pulsación: 1 sin interacción, sin pressed o con reduced-motion.
 * La web no define `:active`; es un feedback táctil nativo deliberado.
 */
internal fun holoCardPressedScale(
    pressed: Boolean,
    interactive: Boolean,
    reduceMotion: Boolean,
): Float = if (interactive && pressed && !reduceMotion) 0.99f else 1f

/**
 * Color del borde: `pressed` (> `hover`) gana sobre el hover de la web
 * (`primary/30`) e intensifica el acento al pulsar.
 */
internal fun holoCardBorderColor(
    hovered: Boolean,
    pressed: Boolean,
    interactive: Boolean,
    colors: ReEndColors,
): Color = when {
    interactive && pressed -> colors.primary.copy(alpha = 0.5f)
    hovered -> colors.primary.copy(alpha = 0.3f)
    else -> colors.border
}

/**
 * Tarjeta holográfica con shimmer y línea de escaneo animada al hacer hover.
 *
 * La línea recorre de `top: -10%` a `top: 100%` en 2000 ms (con su opacidad), el
 * shimmer (135°, `primary/3 %` al 40 %) aparece en 500 ms y el borde pasa a
 * `primary/30` en 500 ms.
 *
 * ## Interacción
 *
 * - Sin [onClick] la tarjeta es decorativa: conserva el hover (scan/shimmer) y no
 *   publica rol ni acción de click.
 * - Con [onClick] se añade `clickable` sin ripple con `Role.Button`, anillo de foco
 *   visible, cursor de mano, hover y un pressed sutil (borde `primary/50` + escala
 *   0.99, anulados con `ReEndTheme.reduceMotion`).
 *
 * @param onClick acción opcional; `null` (por defecto) deja la tarjeta decorativa.
 */
@Composable
fun ReEndHoloCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    value: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val clickHandler = reEndClickHandler(enabled = true, onClick = onClick)
    val interactive = clickHandler != null

    val shape = ReEndClipCornerShape(12.dp)

    val borderColor by animateColorAsState(
        targetValue = holoCardBorderColor(
            hovered = hovered,
            pressed = pressed,
            interactive = interactive,
            colors = colors,
        ),
        animationSpec = reEndTween(
            durationMillis = if (pressed) ReEndDuration.fast else ReEndDuration.slow,
            easing = ReEndEasing.sharp,
        ),
        label = "holo-border",
    )
    val scanProgress by animateFloatAsState(
        targetValue = if (hovered) 1f else 0f,
        animationSpec = reEndTween(ReEndKeyframe.ScanLine.durationMillis, easing = ReEndEasing.sharp),
        label = "holo-scan",
    )
    val shimmerProgress by animateFloatAsState(
        targetValue = if (hovered) 1f else 0f,
        animationSpec = reEndTween(ReEndDuration.slow, easing = ReEndEasing.sharp),
        label = "holo-shimmer",
    )
    val diamondColor by animateColorAsState(
        targetValue = if (hovered) colors.primary.copy(alpha = 0.6f) else colors.primary.copy(alpha = 0.2f),
        animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "holo-diamond",
    )
    // `group-hover:drop-shadow(...) transition-all` (150 ms por defecto).
    val iconGlow by animateFloatAsState(
        targetValue = if (hovered) 1f else 0f,
        animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "holo-icon-glow",
    )
    val pressScale by animateFloatAsState(
        targetValue = holoCardPressedScale(
            pressed = pressed,
            interactive = interactive,
            reduceMotion = ReEndTheme.reduceMotion,
        ),
        animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "holo-press-scale",
    )

    Box(
        modifier = modifier
            .then(
                if (interactive) {
                    Modifier.reEndFocusVisible(
                        interactionSource = interaction,
                        shape = shape,
                        color = colors.primary,
                        offset = 2.dp,
                    )
                } else {
                    Modifier
                },
            )
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(colors.surface1)
            .border(1.dp, borderColor)
            .drawBehind {
                // Feedback de pressed: velo muy tenue sobre la superficie.
                if (interactive && pressed) {
                    drawRect(colors.primary.copy(alpha = 0.04f))
                }
                // Línea de escaneo: top -10% → 100%, gradiente transparent/primary/transparent.
                if (scanProgress > 0f) {
                    val y = size.height * (-0.1f + 1.1f * scanProgress)
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, colors.primary.copy(alpha = 0.6f * scanProgress), Color.Transparent),
                        ),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                // Shimmer holográfico (135°, primary/3 % al 40 %, transparente al 60 %).
                if (shimmerProgress > 0f) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.4f to colors.primary.copy(alpha = 0.03f * shimmerProgress),
                                0.6f to Color.Transparent,
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height),
                        ),
                    )
                }
            }
            .hoverable(interaction)
            .then(
                if (clickHandler != null) {
                    Modifier
                        .reEndHandCursor()
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = holoCardRole(onClick),
                            onClick = clickHandler,
                        )
                } else {
                    Modifier
                },
            )
            .semantics {
                val role = holoCardRole(onClick)
                if (role != null) this.role = role
            },
    ) {
        Column(Modifier.padding(24.dp)) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .reEndGlow(colors.primary.copy(alpha = 0.5f * iconGlow), 8.dp),
                    tint = colors.primary,
                )
            } else {
                Text("◆", color = colors.primary, fontSize = 20.sp)
            }
            Spacer(Modifier.height(16.dp))
            if (value != null) {
                Text(
                    text = value,
                    // `text-3xl` = 30 px / 36 px de interlineado.
                    style = TextStyle(fontFamily = Orbitron, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
                    color = colors.primary,
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(
                text = title.uppercase(),
                // `text-sm` = 14 px / 20 px.
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.05.em,
                ),
                color = colors.foreground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp),
                color = colors.mutedForeground,
            )
        }
        // Diamante inferior derecho: absolute bottom-3 right-3, text-xs.
        Text(
            text = "◆",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .clearAndSetSemantics {},
            color = diamondColor,
            fontSize = 12.sp,
        )
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * ReEndTacticalBadge — portado de `tactical-badge.tsx`
 * ────────────────────────────────────────────────────────────────────────── */

enum class ReEndTacticalBadgeVariant { Default, Success, Warning, Danger, Info }

internal fun tacticalBadgeColors(variant: ReEndTacticalBadgeVariant, colors: ReEndColors): Triple<Color, Color, Color> = when (variant) {
    ReEndTacticalBadgeVariant.Default -> Triple(colors.primary.copy(alpha = 0.4f), colors.primary, colors.primary.copy(alpha = 0.1f))
    ReEndTacticalBadgeVariant.Success -> Triple(colors.green.copy(alpha = 0.4f), colors.green, colors.green.copy(alpha = 0.1f))
    ReEndTacticalBadgeVariant.Warning -> Triple(colors.yellow.copy(alpha = 0.4f), colors.yellow, colors.yellow.copy(alpha = 0.1f))
    ReEndTacticalBadgeVariant.Danger -> Triple(colors.red.copy(alpha = 0.4f), colors.red, colors.red.copy(alpha = 0.1f))
    ReEndTacticalBadgeVariant.Info -> Triple(colors.cyan.copy(alpha = 0.4f), colors.cyan, colors.cyan.copy(alpha = 0.1f))
}

/**
 * Insignia táctil con diamante previo y etiqueta en Orbitron (MAYÚSCULAS).
 * `clip-corner-sm` = recorte de 8 dp (no 2 dp).
 *
 * @param uppercase replica `text-transform: uppercase`. Compose no transforma el texto de
 *   un slot arbitrario: los consumidores deben usar [ReEndSlotText] (o pasar el texto ya
 *   en mayúsculas) dentro de [content] para que el parámetro tenga efecto.
 * @param textStyle sobreescribe el estilo heredado por el slot.
 */
@Composable
fun ReEndTacticalBadge(
    modifier: Modifier = Modifier,
    variant: ReEndTacticalBadgeVariant = ReEndTacticalBadgeVariant.Default,
    uppercase: Boolean = true,
    textStyle: TextStyle? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val (border, fg, bg) = tacticalBadgeColors(variant, colors)
    val shape = ReEndClipCornerShape(8.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("◆", color = fg, fontSize = 6.sp)
        ReEndSlotTextStyle(
            baseStyle = TextStyle(
                fontFamily = Orbitron,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.15.em,
                color = fg,
            ),
            textStyle = textStyle,
            uppercase = uppercase,
        ) {
            content()
        }
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * ReEndWarningBanner — portado de `warning-banner.tsx`
 * ────────────────────────────────────────────────────────────────────────── */

enum class ReEndWarningLevel { Caution, Alert, Critical }

internal fun warningLevelLabel(level: ReEndWarningLevel): String = when (level) {
    ReEndWarningLevel.Caution -> "CAUTION"
    ReEndWarningLevel.Alert -> "ALERT"
    ReEndWarningLevel.Critical -> "CRITICAL"
}

internal fun warningLevelColor(level: ReEndWarningLevel, colors: ReEndColors): Color = when (level) {
    ReEndWarningLevel.Caution -> colors.yellow
    ReEndWarningLevel.Alert -> colors.orange
    ReEndWarningLevel.Critical -> colors.red
}

/**
 * Banner de advertencia con icono de triángulo y etiqueta de nivel.
 * `clip-corner` de 12 dp, icono de 20 dp alineado arriba (mt-0.5), texto de 14 sp.
 */
@Composable
fun ReEndWarningBanner(
    modifier: Modifier = Modifier,
    level: ReEndWarningLevel = ReEndWarningLevel.Caution,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val accent = warningLevelColor(level, colors)
    val shape = ReEndClipCornerShape(12.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = 0.05f))
            .border(1.dp, accent.copy(alpha = 0.3f))
            .padding(16.dp),
    ) {
        ReEndAlertTriangleIcon(
            color = accent,
            modifier = Modifier.offset(y = 2.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = warningLevelLabel(level),
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 11.sp,
                    lineHeight = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.15.em,
                    color = accent,
                ),
            )
            Spacer(Modifier.height(4.dp))
            ProvideTextStyle(
                TextStyle(
                    fontFamily = Inter,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = colors.mutedForeground,
                ),
            ) {
                content()
            }
        }
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * ReEndCoordinateTag — portado de `coordinate-tag.tsx`
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Etiqueta de coordenada: label (muted) + valor (primary) + unidad opcional.
 */
@Composable
fun ReEndCoordinateTag(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    unit: String? = null,
) {
    val colors = ReEndTheme.colors
    val labelStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp, letterSpacing = 0.1.em)
    val unitStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp)
    Row(
        modifier = modifier
            .clipToBounds()
            .border(1.dp, colors.border)
            .background(colors.surface0),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .background(colors.surface2)
                .drawBehind {
                    val stroke = 1.dp.toPx()
                    // `border-r`: el trazo queda dentro del borde derecho.
                    drawLine(
                        colors.border,
                        Offset(size.width - stroke / 2f, 0f),
                        Offset(size.width - stroke / 2f, size.height),
                        stroke,
                    )
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(text = label.uppercase(), style = labelStyle, color = colors.mutedForeground)
        }
        Text(
            text = value,
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold),
            color = colors.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
        if (unit != null) {
            Text(
                text = unit,
                style = unitStyle,
                color = colors.mutedForeground,
                modifier = Modifier.padding(end = 10.dp),
            )
        }
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * ReEndHudOverlay — portado de `hud-overlay.tsx`
 * ────────────────────────────────────────────────────────────────────────── */

enum class ReEndBracketSize { Sm, Md, Lg }

private fun bracketDp(size: ReEndBracketSize): Dp = when (size) {
    ReEndBracketSize.Sm -> 20.dp
    ReEndBracketSize.Md -> 32.dp
    ReEndBracketSize.Lg -> 48.dp
}

private fun hudTimeNow(): String {
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    return "${pad2(now.hour)}:${pad2(now.minute)}:${pad2(now.second)}"
}

/** Cadencia del grano vivo del HUD (≈6 fps); estático con reduced-motion. */
internal const val HUD_NOISE_INTERVAL_MS = 160L

/**
 * Semilla estable del ruido. Combina el área en píxeles (para que cada tamaño
 * tenga un patrón propio), la semilla opcional del llamador y el fotograma
 * cuando el grano está animado.
 */
internal fun hudNoiseSeed(
    widthPx: Float,
    heightPx: Float,
    seed: Int? = null,
    frame: Int = 0,
): Int {
    val areaSeed = (widthPx.toInt() * 73856093) xor (heightPx.toInt() * 19349663)
    val base = (seed ?: 0) xor areaSeed
    return base + frame * 0x9E3779B1.toInt()
}

/** Hash entero determinista en `0..1` para el grano procedural del HUD. */
internal fun hudNoiseValue(seed: Int, index: Int): Float {
    var x = seed xor (index * 0x27D4EB2D)
    x = x xor (x shl 13)
    x = x xor (x ushr 17)
    x = x xor (x shl 5)
    return (x ushr 8).toFloat() / 0x1000000.toFloat()
}

/**
 * Overlay HUD: scanlines, ruido, esquinas, crosshair y barra de estado con reloj.
 * Las capas decorativas (scanlines/noise/brackets/crosshair) se ignoran por el lector.
 *
 * @param noiseSeed semilla opcional del grano; si es `null` se deriva del área.
 * @param noiseAnimated si `true`, el grano se refresca mientras el HUD está en
 *   pantalla. `ReEndTheme.reduceMotion` lo deja estático.
 */
@Composable
fun ReEndHudOverlay(
    modifier: Modifier = Modifier,
    systemLabel: String = "SYS::ENDFIELD v2.0",
    lat: String = "LAT 37.7749°N",
    lon: String = "LON 122.4194°W",
    showCoords: Boolean = true,
    showCrosshair: Boolean = true,
    showScanlines: Boolean = true,
    showNoise: Boolean = false,
    bracketSize: ReEndBracketSize = ReEndBracketSize.Md,
    noiseSeed: Int? = null,
    noiseAnimated: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    // `text-[9px]` hereda line-height 1.5 (13.5 px) del body.
    val mono9 = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp, lineHeight = 13.5.sp)
    val isLight = colors.background.luminance() > 0.5f

    var time by remember { mutableStateOf(hudTimeNow()) }
    LaunchedEffect(Unit) {
        while (true) {
            time = hudTimeNow()
            delay(1000)
        }
    }

    val inViewState = rememberReEndInView(threshold = 0.05f)
    // El fotograma se lee dentro de `drawBehind`, así el ticker invalida solo el
    // dibujo y no recomponer el HUD (ni su contenido) cada 160 ms.
    val noiseFrame = remember { mutableStateOf(0) }
    val animateNoise = showNoise && noiseAnimated && !reduceMotion && inViewState.isInView
    LaunchedEffect(animateNoise) {
        if (!animateNoise) {
            noiseFrame.value = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(HUD_NOISE_INTERVAL_MS)
            noiseFrame.value = (noiseFrame.value + 1) and 0xFF
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clipToBounds()
            .border(1.dp, colors.border)
            .background(colors.surface0)
            .reEndInView(inViewState)
            .then(if (showScanlines) Modifier.drawBehind { drawReEndScanlines(isLight) } else Modifier)
            .then(if (showNoise) Modifier.noiseOverlay(colors.foreground, noiseSeed, noiseFrame) else Modifier)
            .then(
                Modifier.drawWithContent {
                    drawContent()
                    drawHudCorners(
                        color = colors.primary.copy(alpha = 0.4f),
                        length = bracketDp(bracketSize).toPx(),
                        inset = 12.dp.toPx(),
                    )
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (showCrosshair) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics {}
                    .drawBehind {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val arm = 12.dp.toPx()
                        val c = colors.primary.copy(alpha = 0.2f)
                        drawLine(c, Offset(cx - arm, cy), Offset(cx + arm, cy), 1.dp.toPx())
                        drawLine(c, Offset(cx, cy - arm), Offset(cx, cy + arm), 1.dp.toPx())
                    },
            )
        }

        if (showCoords) {
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 48.dp, top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(systemLabel, style = mono9, color = colors.mutedForeground.copy(alpha = 0.6f))
                Text(time, style = mono9, color = colors.primary.copy(alpha = 0.6f))
            }
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 48.dp, top = 16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(lat, style = mono9, color = colors.mutedForeground.copy(alpha = 0.6f))
                Text(lon, style = mono9, color = colors.mutedForeground.copy(alpha = 0.6f))
            }
        }

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 48.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(6.dp)
                        .graphicsLayer { rotationZ = 45f }
                        .background(colors.green)
                        .clearAndSetSemantics {},
                )
                Spacer(Modifier.width(8.dp))
                Text("LINK ACTIVE", style = mono9, color = colors.green.copy(alpha = 0.8f))
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf("FPS:60", "MEM:47%", "NET:12ms").forEach { stat ->
                    Text(stat, style = mono9, color = colors.mutedForeground.copy(alpha = 0.5f))
                }
            }
        }

        Box(Modifier.align(Alignment.Center)) { content() }
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * Decoradores compartidos (drawBehind)
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * `.scanline-overlay::after`: bandas de 2 px cada 4 px con alpha 1.5 % (blanco en oscuro,
 * negro al 4 % en claro).
 */
private fun DrawScope.drawReEndScanlines(light: Boolean) {
    val band = 2.dp.toPx()
    val cycle = 4.dp.toPx()
    val color = if (light) Color.Black.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.015f)
    var y = band
    while (y < size.height) {
        drawRect(color = color, topLeft = Offset(0f, y), size = Size(size.width, band))
        y += cycle
    }
}

private fun Modifier.noiseOverlay(color: Color, seed: Int?, frame: State<Int>): Modifier = drawBehind {
    // Aproximación del `feTurbulence` SVG: opacidad 0.03 * 0.6 del contenedor.
    // La densidad se adapta al área (una mota por celda de 12 dp, acotada para no
    // disparar el coste de dibujo). La posición de cada mota sale de un hash
    // estable por área + semilla + fotograma: no hay LCG con estado compartido ni
    // un patrón fijo repetido entre instancias.
    val noiseSeed = hudNoiseSeed(size.width, size.height, seed, frame.value)
    val cell = 12.dp.toPx()
    val count = ((size.width / cell) * (size.height / cell)).toInt().coerceIn(400, 8000)
    repeat(count) { i ->
        val x = hudNoiseValue(noiseSeed, i * 2) * size.width
        val y = hudNoiseValue(noiseSeed, i * 2 + 1) * size.height
        drawCircle(color.copy(alpha = 0.018f), radius = 0.7f, center = Offset(x, y))
    }
}

private fun DrawScope.drawHudCorners(color: Color, length: Float, inset: Float) {
    val stroke = 2.dp.toPx()
    val right = size.width - inset
    val bottom = size.height - inset
    val left = inset
    val top = inset
    // top-left
    drawLine(color, Offset(left, top + length), Offset(left, top), stroke)
    drawLine(color, Offset(left, top), Offset(left + length, top), stroke)
    // top-right
    drawLine(color, Offset(right - length, top), Offset(right, top), stroke)
    drawLine(color, Offset(right, top), Offset(right, top + length), stroke)
    // bottom-left
    drawLine(color, Offset(left, bottom - length), Offset(left, bottom), stroke)
    drawLine(color, Offset(left, bottom), Offset(left + length, bottom), stroke)
    // bottom-right
    drawLine(color, Offset(right - length, bottom), Offset(right, bottom), stroke)
    drawLine(color, Offset(right, bottom), Offset(right, bottom - length), stroke)
}
