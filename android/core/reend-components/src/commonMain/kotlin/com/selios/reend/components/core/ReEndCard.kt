package com.selios.reend.components.core

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndShadows
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndBoxShadow
import com.selios.reend.foundation.theme.reEndCornerBrackets

private val CardShape = RoundedCornerShape(0.dp)

/** Genera los diamantes de rareza (1..6) del `OperatorCard`: `◆` rellenos + `◇` vacíos. */
internal fun rarityGlyphs(rarity: Int): String {
    val r = rarity.coerceIn(1, 6)
    return "◆".repeat(r) + "◇".repeat(6 - r)
}

/**
 * Card raíz ReEnd — portado de `Card` (fondo `surface-1`, borde, brackets de esquina,
 * estados hover/selected).
 *
 * La tarjeta es estática por defecto (`onClick = null`), igual que el `div` de la web.
 * Al pasar [onClick] se convierte en una superficie táctil/clicable: semántica de botón,
 * foco visible, hover y feedback de presión, sin ripple (el diseño ReEnd no lo usa).
 * El click del consumidor puede seguir añadiéndose con `Modifier.clickable` cuando no se
 * usa [onClick]; en ese caso la tarjeta no publica semántica de botón propia.
 *
 * @param hoverable eleva la tarjeta y refuerza borde/brackets al hacer hover.
 * @param selected estado seleccionado (borde y fondo primario tenues).
 * @param enabled solo aplica con [onClick]; deshabilitada no responde ni publica acción.
 * @param onClick handler opcional que hace la tarjeta clickable.
 */
@Composable
fun ReEndCard(
    modifier: Modifier = Modifier,
    hoverable: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion

    val clickHandler = reEndClickHandler(enabled = enabled, onClick = onClick)
    val interactive = clickHandler != null
    val rawClick = onClick
    val hoverEnabled = hoverable || interactive

    val interaction = remember { MutableInteractionSource() }
    val hoveredState by interaction.collectIsHoveredAsState()
    val hovered = hoverEnabled && hoveredState
    val pressedState by interaction.collectIsPressedAsState()
    val pressed = interactive && pressedState

    val borderWidth = if (selected) 2.dp else 1.dp
    val borderTarget = when {
        pressed -> colors.primary.copy(alpha = 0.5f)
        // En CSS el `hover:border-primary/20` va después de `border-primary/40`.
        hovered -> colors.primary.copy(alpha = 0.2f)
        selected -> colors.primary.copy(alpha = 0.4f)
        else -> colors.border
    }
    val backgroundTarget = when {
        pressed -> colors.primary.copy(alpha = 0.1f)
        selected -> colors.primary.copy(alpha = 0.06f)
        else -> colors.surface1
    }
    val bracketTarget = when {
        pressed -> colors.primary.copy(alpha = 0.8f)
        hovered -> colors.primary.copy(alpha = 0.6f)
        else -> colors.primary.copy(alpha = 0.4f)
    }

    val duration = if (reduceMotion) 0 else ReEndDuration.normal
    val borderColor by animateColorAsState(borderTarget, tween(duration, easing = ReEndEasing.default), label = "cardBorder")
    val background by animateColorAsState(backgroundTarget, tween(duration, easing = ReEndEasing.default), label = "cardBg")
    val bracketColor by animateColorAsState(bracketTarget, tween(duration, easing = ReEndEasing.default), label = "cardBrackets")

    val lift = animateDpAsState(
        targetValue = when {
            pressed || reduceMotion -> 0.dp
            hovered -> (-4).dp
            else -> 0.dp
        },
        animationSpec = tween(
            durationMillis = duration,
            easing = ReEndEasing.default,
        ),
        label = "cardLift",
    ).value

    val hoverShadow = hovered && !pressed
    val shadowAlpha by animateFloatAsState(
        targetValue = if (hoverShadow) 1f else 0f,
        animationSpec = tween(duration, easing = ReEndEasing.default),
        label = "cardShadow",
    )

    Column(
        modifier = modifier
            .then(
                if (interactive) {
                    Modifier.reEndFocusVisible(
                        interactionSource = interaction,
                        shape = CardShape,
                        color = colors.primary,
                        width = 2.dp,
                        inset = true,
                    )
                } else {
                    Modifier
                },
            )
            .graphicsLayer {
                translationY = lift.toPx()
                alpha = if (onClick != null && !enabled) 0.5f else 1f
            }
            .reEndBoxShadow(
                ReEndShadows.deep(colors.primary).copy(
                    color = Color.Black.copy(alpha = 0.5f * shadowAlpha),
                ),
                CardShape,
            )
            .reEndCornerBrackets(bracketColor)
            .clip(CardShape)
            .background(background)
            .border(borderWidth, borderColor, CardShape)
            .then(if (hoverEnabled) Modifier.hoverable(interactionSource = interaction) else Modifier)
            .then(
                if (rawClick != null) {
                    Modifier
                        .reEndHandCursor()
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            enabled = enabled,
                            role = Role.Button,
                            onClick = rawClick,
                        )
                } else {
                    Modifier
                },
            ),
        content = content,
    )
}

/** Cabecera de card (`items-start justify-between p-5`). */
@Composable
fun ReEndCardHeader(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.padding(20.dp),
        content = content,
    )
}

/** Meta/overline del card (JetBrainsMono, primary, MAYÚSCULAS, `mb-2`). */
@Composable
fun ReEndCardMeta(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = TextStyle(
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            letterSpacing = 0.15.em,
            color = ReEndTheme.colors.primary,
        ),
        modifier = modifier.padding(bottom = 8.dp),
    )
}

/** Título del card (Orbitron, bold, MAYÚSCULAS). */
@Composable
fun ReEndCardTitle(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
) {
    Text(
        text = text.uppercase(),
        style = TextStyle(
            fontFamily = Orbitron,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.02.em,
            color = ReEndTheme.colors.foreground,
        ),
        maxLines = maxLines,
        softWrap = softWrap,
        modifier = modifier,
    )
}

/** Descripción del card (Inter, `muted-foreground`, `leading-relaxed`). */
@Composable
fun ReEndCardDescription(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = Inter,
            fontSize = 14.sp,
            lineHeight = 14.sp * 1.625f,
            color = ReEndTheme.colors.mutedForeground,
        ),
        maxLines = maxLines,
        softWrap = softWrap,
        modifier = modifier,
    )
}

/** Cuerpo del card (`p-5`). */
@Composable
fun ReEndCardBody(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.padding(20.dp), content = content)
}

/** Pie del card (`px-5 py-4` con línea superior `border-t`). */
@Composable
fun ReEndCardFooter(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .drawBehind {
                drawLine(colors.border, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        content = content,
    )
}

/**
 * Tarjeta de operador — portada de `OperatorCard` (retrato 3:4, diamantes de rareza 1..6,
 * nombre + facción). Hoverable y seleccionable.
 */
@Composable
fun ReEndOperatorCard(
    name: String,
    modifier: Modifier = Modifier,
    faction: String? = null,
    rarity: Int = 5,
    imagePainter: Painter? = null,
    imageContentDescription: String? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    width: Dp = 120.dp,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion

    val interaction = remember { MutableInteractionSource() }
    val hovered = interaction.collectIsHoveredAsState().value
    val pressed = interaction.collectIsPressedAsState().value
    val rarityClamped = rarity.coerceIn(1, 6)

    val lift = animateDpAsState(
        targetValue = if (hovered && !pressed && !reduceMotion) (-4).dp else 0.dp,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else ReEndDuration.normal,
            easing = ReEndEasing.default,
        ),
        label = "operatorCardLift",
    ).value

    val borderWidth = if (selected) 2.dp else 1.dp
    val duration = if (reduceMotion) 0 else ReEndDuration.normal
    val shadowAlpha by animateFloatAsState(
        targetValue = if (hovered) 1f else 0f,
        animationSpec = tween(duration, easing = ReEndEasing.default),
        label = "operatorShadow",
    )
    val borderColor by animateColorAsState(
        when {
            selected -> colors.primary.copy(alpha = 0.4f)
            pressed || hovered -> colors.primary.copy(alpha = 0.2f)
            else -> colors.border
        },
        tween(duration, easing = ReEndEasing.default),
        label = "operatorBorder",
    )
    val background by animateColorAsState(
        if (selected) colors.primary.copy(alpha = 0.06f) else colors.surface1,
        tween(duration, easing = ReEndEasing.default),
        label = "operatorBg",
    )

    Column(
        modifier = modifier
            .width(width)
            .graphicsLayer { translationY = lift.toPx() }
            .reEndBoxShadow(
                ReEndShadows.deep(colors.primary).copy(
                    color = Color.Black.copy(alpha = 0.5f * shadowAlpha),
                ),
                CardShape,
            )
            .clip(CardShape)
            .background(background)
            .border(borderWidth, borderColor, CardShape)
            .reEndFocusVisible(
                interactionSource = interaction,
                shape = CardShape,
                color = colors.primary,
                inset = true,
            )
            .hoverable(interactionSource = interaction)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        // Retrato 3:4 con fallback a diamante si no hay imagen.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(ReEndClipCornerShape(8.dp))
                .background(colors.surface2),
        ) {
            if (imagePainter != null) {
                Image(
                    painter = imagePainter,
                    contentDescription = imageContentDescription ?: name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = "◆",
                    style = TextStyle(fontSize = 36.sp, color = colors.primary.copy(alpha = 0.2f)),
                )
            }
        }
        // Rareza.
        Text(
            text = rarityGlyphs(rarityClamped),
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = 10.sp,
                letterSpacing = 0.05.em,
                color = colors.primary,
            ),
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp),
        )
        // Nombre + facción.
        Column(modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
            Text(
                text = name.uppercase(),
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 13.sp * 1.25f,
                    color = colors.foreground,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (faction != null) {
                Text(
                    text = faction,
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = colors.mutedForeground,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Resuelve el click del `LinkCard`: con `href` delega en el host ([onOpenLink]) pasando
 * la URL y `external`; sin `href` usa [onClick], como el `div` de la web.
 */
internal fun reEndLinkCardClick(
    href: String?,
    external: Boolean,
    onOpenLink: ((String, Boolean) -> Unit)?,
    onClick: () -> Unit,
) {
    if (href != null) {
        onOpenLink?.invoke(href, external)
    } else {
        onClick()
    }
}

/**
 * Tarjeta de enlace — portada de `LinkCard` (icono 40.dp + título + flecha).
 *
 * Si [href] no es `null`, el click invoca [onOpenLink] con la URL y el flag [external]
 * (la web renderiza un `<a target="_blank" rel="noopener noreferrer">`); si [href] es
 * `null`, se usa [onClick], igual que el `div` interactivo de la web.
 */
@Composable
fun ReEndLinkCard(
    title: String,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit = {},
    href: String? = null,
    external: Boolean = false,
    onOpenLink: ((String, Boolean) -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion

    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val active = hovered || pressed
    val duration = if (reduceMotion) 0 else 200

    val bg by animateColorAsState(
        if (pressed) colors.primary.copy(alpha = 0.08f) else if (hovered) colors.primary.copy(alpha = 0.04f) else colors.surface1,
        tween(duration, easing = ReEndEasing.default),
        label = "linkCardBg",
    )
    val border by animateColorAsState(
        if (active) colors.primary.copy(alpha = 0.4f) else colors.border,
        tween(duration, easing = ReEndEasing.default),
        label = "linkCardBorder",
    )
    val arrowShift by animateDpAsState(
        targetValue = if (active && !reduceMotion) 4.dp else 0.dp,
        animationSpec = tween(duration, easing = ReEndEasing.default),
        label = "linkCardArrow",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(CardShape)
            .background(bg)
            .border(1.dp, border, CardShape)
            .reEndFocusVisible(
                interactionSource = interaction,
                shape = CardShape,
                color = colors.primary,
                inset = true,
            )
            .reEndLinkSemantics(title, external)
            .reEndHandCursor()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = reEndLinkOnClickLabel(title),
            ) {
                reEndLinkCardClick(href, external, onOpenLink, onClick)
            }
            .hoverable(interactionSource = interaction)
            .padding(12.dp),
    ) {
        if (icon != null) {
            CompositionLocalProvider(LocalContentColor provides colors.primary) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .background(colors.surface2),
                ) {
                    icon()
                }
            }
        }
        Text(
            text = title.uppercase(),
            style = TextStyle(
                fontFamily = Orbitron,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.foreground,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = ReEndIcons.ArrowRight,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { translationX = arrowShift.toPx() },
        )
    }
}
