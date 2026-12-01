package com.selios.reend.components.inputs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.reEndFocusRing
import com.selios.reend.components.core.rememberReEndFocusVisibleState
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndDiamondShape
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

/** Checkbox ReEnd — portado de `Checkbox` (◆ marcado, − indeterminado). */
@Composable
fun ReEndCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    indeterminate: Boolean = false,
    label: String? = null,
    helperText: String? = null,
) {
    val colors = ReEndTheme.colors
    val shape = RoundedCornerShape(0.dp)

    val interaction = remember { MutableInteractionSource() }
    val boxInteraction = remember { MutableInteractionSource() }
    val focusVisible by rememberReEndFocusVisibleState(interaction, enabled)
    val hovered by boxInteraction.collectIsHoveredAsState()

    val boxBg by animateColorAsState(
        targetValue = when {
            indeterminate -> colors.primary.copy(alpha = 0.5f)
            checked -> colors.primary
            else -> Color.Transparent
        },
        animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "checkboxBg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked || indeterminate -> colors.primary
            hovered -> colors.primary.copy(alpha = 0.6f)
            else -> colors.input
        },
        animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "checkboxBorder",
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    interactionSource = interaction,
                    indication = null,
                    onValueChange = onCheckedChange,
                )
                .semantics { if (indeterminate) toggleableState = ToggleableState.Indeterminate }
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.4f },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .hoverable(interactionSource = boxInteraction)
                    .then(
                        if (focusVisible) {
                            Modifier.reEndFocusRing(shape, colors.primary, offset = 2.dp, width = 2.dp)
                        } else {
                            Modifier
                        },
                    )
                    .clip(shape)
                    .background(boxBg)
                    .border(2.dp, borderColor, shape),
                contentAlignment = Alignment.Center,
            ) {
                if (indeterminate) {
                    Text(
                        text = "−",
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.primaryForeground),
                    )
                } else if (checked) {
                    Text(
                        text = "◆",
                        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.primaryForeground),
                    )
                }
            }
            if (label != null) {
                Text(
                    text = label,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontSize = 14.sp,
                        lineHeight = 14.sp,
                        color = colors.foreground,
                    ),
                )
            }
        }
        if (helperText != null) {
            Text(
                text = helperText,
                modifier = Modifier.padding(start = 30.dp),
                style = TextStyle(fontFamily = Inter, fontSize = 12.sp, color = colors.mutedForeground),
            )
        }
    }
}

private data class ReEndRadioItemRegistration(
    val value: String,
    val enabled: Boolean,
    val requestFocus: () -> Unit,
)

private class ReEndRadioGroupState(
    val selected: String?,
    val enabled: Boolean,
    val onSelect: (String) -> Unit,
    val items: MutableList<ReEndRadioItemRegistration>,
)

private val LocalReEndRadioGroup = staticCompositionLocalOf<ReEndRadioGroupState?> { null }

/**
 * Grupo de radios ReEnd — portado de `RadioGroup`. Contenedor con selección única y
 * navegación por teclado (flechas/Home/End), como Radix RadioGroup.
 */
@Composable
fun ReEndRadioGroup(
    selected: String?,
    onSelectedChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val items = remember { mutableListOf<ReEndRadioItemRegistration>() }
    val state = remember(selected, enabled, onSelectedChange) {
        ReEndRadioGroupState(selected, enabled, onSelectedChange, items)
    }
    CompositionLocalProvider(LocalReEndRadioGroup provides state) {
        Column(
            modifier = modifier
                .selectableGroup()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || items.isEmpty()) {
                        false
                    } else {
                        // Radix omite los items deshabilitados en la navegación por flechas.
                        val navigable = items.filter { it.enabled }
                        if (navigable.isEmpty()) return@onPreviewKeyEvent false
                        val currentIndex = navigable.indexOfFirst { it.value == selected }.let {
                            if (it >= 0) it else 0
                        }
                        val targetIndex = when (event.key) {
                            Key.DirectionRight, Key.DirectionDown -> (currentIndex + 1) % navigable.size
                            Key.DirectionLeft, Key.DirectionUp -> (currentIndex - 1 + navigable.size) % navigable.size
                            Key.MoveHome -> 0
                            Key.MoveEnd -> navigable.lastIndex
                            else -> return@onPreviewKeyEvent false
                        }
                        val target = navigable[targetIndex]
                        target.requestFocus()
                        state.onSelect(target.value)
                        true
                    }
                },
            verticalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
            content = content,
        )
    }
}

/**
 * Elemento del `ReEndRadioGroup` — portado de `RadioGroupItem` (◇ sin marcar → ◆ marcado).
 */
@Composable
fun ReEndRadioGroupItem(
    value: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    helperText: String? = null,
    enabled: Boolean = true,
) {
    val group = LocalReEndRadioGroup.current ?: return
    val selected = group.selected == value
    val itemEnabled = group.enabled && enabled
    val colors = ReEndTheme.colors

    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focusVisible by rememberReEndFocusVisibleState(interaction, itemEnabled)
    val focusRequester = remember { FocusRequester() }

    DisposableEffect(value, group, itemEnabled) {
        val registration = ReEndRadioItemRegistration(value, itemEnabled) { focusRequester.requestFocus() }
        group.items += registration
        onDispose { group.items -= registration }
    }

    val glyphColor by animateColorAsState(
        targetValue = when {
            selected -> colors.primary
            hovered -> colors.mutedForeground
            else -> colors.mutedForeground.copy(alpha = 0.5f)
        },
        animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "radioGlyph",
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier
                .focusRequester(focusRequester)
                .selectable(
                    selected = selected,
                    enabled = itemEnabled,
                    role = Role.RadioButton,
                    interactionSource = interaction,
                    indication = null,
                    onClick = { group.onSelect(value) },
                )
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .graphicsLayer { alpha = if (itemEnabled) 1f else 0.4f },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(18.dp)
                    .then(
                        if (focusVisible) {
                            Modifier.reEndFocusRing(
                                RoundedCornerShape(0.dp),
                                colors.primary,
                                offset = 2.dp,
                                width = 2.dp,
                            )
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Text(
                    text = if (selected) "◆" else "◇",
                    style = TextStyle(
                        fontSize = 18.sp,
                        lineHeight = 18.sp,
                        color = glyphColor,
                    ),
                )
            }
            if (label != null) {
                Text(
                    text = label,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontSize = 14.sp,
                        lineHeight = 14.sp,
                        color = colors.foreground,
                    ),
                )
            }
        }
        if (helperText != null) {
            Text(
                text = helperText,
                modifier = Modifier.padding(start = 30.dp),
                style = TextStyle(fontFamily = Inter, fontSize = 12.sp, color = colors.mutedForeground),
            )
        }
    }
}

/**
 * Switch ReEnd — portado de `Switch` (track cuadrado, pulgar en diamante que gira al alternar).
 */
@Composable
fun ReEndSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
    offLabel: String? = null,
    onLabel: String? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val shape = RoundedCornerShape(0.dp)

    val interaction = remember { MutableInteractionSource() }
    val focusVisible by rememberReEndFocusVisibleState(interaction, enabled)

    // Rotación del diamante: una vuelta por cada alternado (a partir del primero).
    var spinKey by remember { mutableIntStateOf(0) }
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(checked) {
        if (spinKey > 0) {
            if (!reduceMotion) {
                rotation.snapTo(0f)
                rotation.animateTo(
                    targetValue = 360f,
                    animationSpec = tween(350, easing = ReEndEasing.bounce),
                )
            } else {
                rotation.snapTo(0f)
            }
        }
        spinKey += 1
    }

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 4.dp,
        animationSpec = if (reduceMotion) snap() else reEndTween(200, easing = ReEndEasing.default),
        label = "switchThumb",
    )

    val trackBg by animateColorAsState(
        targetValue = if (checked) colors.primary else colors.surface3,
        animationSpec = reEndTween(200, easing = ReEndEasing.default),
        label = "switchTrackBg",
    )
    val trackBorder by animateColorAsState(
        targetValue = if (checked) colors.primary else colors.input,
        animationSpec = reEndTween(200, easing = ReEndEasing.default),
        label = "switchTrackBorder",
    )

    Row(
        modifier = modifier
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interaction,
                indication = null,
                onValueChange = onCheckedChange,
            )
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
    ) {
        if (offLabel != null || onLabel != null) {
            Text(
                text = (if (checked) (onLabel ?: "") else (offLabel ?: "")).uppercase(),
                modifier = Modifier.widthIn(min = 32.dp),
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    letterSpacing = 0.1.em,
                    textAlign = TextAlign.End,
                    color = colors.mutedForeground,
                ),
            )
        }

        Box(
            modifier = Modifier
                .size(44.dp, 24.dp)
                .then(
                    if (focusVisible) {
                        Modifier.reEndFocusRing(shape, colors.primary, offset = 2.dp, width = 2.dp)
                    } else {
                        Modifier
                    },
                )
                .clip(shape)
                .background(trackBg)
                .border(1.dp, trackBorder, shape),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = thumbOffset)
                    .size(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .graphicsLayer { rotationZ = rotation.value }
                        .clip(ReEndDiamondShape(7.dp))
                        .background(
                            if (checked) {
                                colors.primaryForeground
                            } else {
                                colors.foreground.copy(alpha = 0.8f)
                            },
                        ),
                )
            }
        }

        if (label != null) {
            Text(
                text = label,
                style = TextStyle(fontFamily = Inter, fontSize = 14.sp, color = colors.foreground),
            )
        }
    }
}
