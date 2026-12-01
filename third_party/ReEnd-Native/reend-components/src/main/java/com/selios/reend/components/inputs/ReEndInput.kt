package com.selios.reend.components.inputs

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.rememberReEndFocusVisibleState
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

/** Estado visual de los campos de texto (`input`, `textarea`). */
enum class ReEndFieldState { Default, Error, Success, Warning }

/** Tamaño del `ReEndInput` (sm = 32dp, md = 44dp, lg = 52dp). */
enum class ReEndInputSize { Sm, Md, Lg }

/** Estado del `ReEndHelperText`. */
enum class ReEndHelperTextState { Help, Error, Warning, Success }

/** Altura del campo según el tamaño. */
internal fun inputHeight(size: ReEndInputSize): Dp = when (size) {
    ReEndInputSize.Sm -> 32.dp
    ReEndInputSize.Md -> 44.dp
    ReEndInputSize.Lg -> 52.dp
}

/** Color del borde del campo según estado/foco/hover. */
internal fun fieldBorderColor(
    colors: ReEndColors,
    state: ReEndFieldState,
    focused: Boolean,
    hovered: Boolean,
): Color = when (state) {
    ReEndFieldState.Error -> colors.destructive
    ReEndFieldState.Success -> colors.textSuccess
    ReEndFieldState.Warning -> colors.orange
    ReEndFieldState.Default -> when {
        focused -> colors.primary
        hovered -> colors.borderStrong
        else -> colors.input
    }
}

/** Color del texto de ayuda según estado. */
internal fun helperTextColor(colors: ReEndColors, state: ReEndHelperTextState): Color = when (state) {
    ReEndHelperTextState.Help -> colors.mutedForeground
    ReEndHelperTextState.Error -> colors.destructive
    ReEndHelperTextState.Warning -> colors.orange
    ReEndHelperTextState.Success -> colors.textSuccess
}

/** Color del contador de caracteres del textarea. */
internal fun counterColor(colors: ReEndColors, count: Int, maxLength: Int?): Color = when {
    maxLength != null && count > maxLength -> colors.destructive
    maxLength != null && maxLength > 0 && count.toFloat() / maxLength >= 0.8f -> colors.orange
    else -> colors.mutedForeground
}

/**
 * Campo de texto ReEnd — portado de `Input` (3 tamaños + estados default/error/success/warning,
 * slots de icono izquierdo/derecho).
 */
@Composable
fun ReEndInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    state: ReEndFieldState = ReEndFieldState.Default,
    size: ReEndInputSize = ReEndInputSize.Md,
    enabled: Boolean = true,
    placeholder: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    maxLength: Int? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    focusFlash: Boolean = true,
) {
    val colors = ReEndTheme.colors
    val shape = RoundedCornerShape(0.dp)
    val height = inputHeight(size)

    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val focusVisible by rememberReEndFocusVisibleState(interaction, enabled)

    // `transition-all duration-150` del wrapper; reduced-motion ⇒ 0.
    val targetBorderColor = fieldBorderColor(colors, state, focused, hovered)
    val borderColor by animateColorAsState(
        targetBorderColor,
        reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "inputBorder",
    )
    val containerBg = if (enabled) colors.surface1 else colors.background
    // El borde CSS conserva 1px; el foco añade un shadow exterior de 3px al 10%.
    val focusRingColor = when (state) {
        ReEndFieldState.Error -> colors.destructive.copy(alpha = 0.1f)
        ReEndFieldState.Default -> colors.primary.copy(alpha = 0.1f)
        else -> null
    }
    // El destello solo se instala si el campo lo activa.
    val flash = if (focusFlash) {
        rememberReEndFieldFlash(
            focused = focused && enabled,
            error = enabled && state == ReEndFieldState.Error,
            success = enabled && state == ReEndFieldState.Success,
        )
    } else {
        null
    }
    val staticRing = if (focusVisible && enabled) focusRingColor else null
    val flashColor = if (flash != null) {
        colors.white.copy(
            alpha = reEndFieldFlashAlpha(
                peakAlpha = ReEndFieldFlashPeakAlpha,
                flash = flash.alpha,
            ),
        )
    } else {
        Color.Transparent
    }
    val ringModifier = if (flash != null) {
        Modifier.reEndFieldRings(
            shape = shape,
            flashColor = flashColor,
            flashProgress = flash.progress,
            staticColor = staticRing,
        )
    } else if (staticRing != null) {
        Modifier.reEndFieldRing(shape, staticRing, progress = 1f)
    } else {
        Modifier
    }

    val textStyle = TextStyle(
        fontFamily = JetBrainsMono,
        fontSize = 14.sp,
        color = colors.foreground,
    )

    val textHorizontalPadding = if (leadingIcon == null && trailingIcon == null) {
        if (size == ReEndInputSize.Sm) ReEndSpace.s2 else ReEndSpace.s3
    } else {
        0.dp
    }

    Box(
        modifier = modifier
            .then(ringModifier)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .hoverable(interactionSource = interaction, enabled = enabled)
            .clip(shape)
            .background(containerBg)
            .border(1.dp, borderColor, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = ReEndSpace.s3, end = ReEndSpace.s2),
                    contentAlignment = Alignment.Center,
                ) {
                    CompositionLocalProvider(LocalContentColor provides colors.mutedForeground) {
                        leadingIcon()
                    }
                }
            }

            BasicTextField(
                value = value,
                onValueChange = { next ->
                    onValueChange(if (maxLength != null) next.take(maxLength) else next)
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                enabled = enabled,
                textStyle = textStyle,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                singleLine = true,
                maxLines = 1,
                minLines = 1,
                visualTransformation = visualTransformation,
                interactionSource = interaction,
                cursorBrush = SolidColor(colors.primary),
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = textHorizontalPadding),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder ?: "",
                                style = textStyle.copy(color = colors.mutedForeground),
                                maxLines = 1,
                            )
                        }
                        inner()
                    }
                },
            )

            if (trailingIcon != null) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = ReEndSpace.s2, end = ReEndSpace.s3),
                    contentAlignment = Alignment.Center,
                ) {
                    CompositionLocalProvider(LocalContentColor provides colors.mutedForeground) {
                        trailingIcon()
                    }
                }
            }
        }
    }
}

/**
 * Etiqueta de campo — portada de `Label` (Orbitron, MAYÚSCULAS, tracking amplio).
 * Puede marcar el campo como requerido u opcional.
 */
@Composable
fun ReEndLabel(
    text: String,
    modifier: Modifier = Modifier,
    required: Boolean = false,
    optional: Boolean = false,
) {
    val colors = ReEndTheme.colors
    val style = TextStyle(
        fontFamily = Orbitron,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 0.1.em,
        color = colors.mutedForeground,
    )
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text = text.uppercase(), style = style)
        if (required) {
            Text(text = " *", style = style.copy(color = colors.textAccent))
        } else if (optional) {
            Text(
                text = " · OPTIONAL",
                style = style.copy(color = colors.textPlaceholder, fontSize = 9.sp),
            )
        }
    }
}

/**
 * Texto de ayuda — portado de `HelperText` (error / warning / help / success).
 */
@Composable
fun ReEndHelperText(
    text: String,
    modifier: Modifier = Modifier,
    state: ReEndHelperTextState = ReEndHelperTextState.Help,
) {
    val colors = ReEndTheme.colors
    Text(
        text = text,
        modifier = modifier,
        style = TextStyle(
            fontFamily = Inter,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            color = helperTextColor(colors, state),
        ),
    )
}

/**
 * Área de texto multilínea — portada de `Textarea` (mismas variantes + contador de caracteres).
 */
@Composable
fun ReEndTextarea(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    state: ReEndFieldState = ReEndFieldState.Default,
    enabled: Boolean = true,
    placeholder: String? = null,
    showCount: Boolean = false,
    maxLength: Int? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusFlash: Boolean = true,
) {
    val colors = ReEndTheme.colors
    val shape = RoundedCornerShape(0.dp)

    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val focusVisible by rememberReEndFocusVisibleState(interaction, enabled)

    val targetBorderColor = fieldBorderColor(colors, state, focused, hovered)
    val borderColor by animateColorAsState(
        targetBorderColor,
        reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "textareaBorder",
    )
    val containerBg = if (enabled) colors.surface1 else colors.background
    val focusRingColor = when (state) {
        ReEndFieldState.Error -> colors.destructive.copy(alpha = 0.1f)
        ReEndFieldState.Default -> colors.primary.copy(alpha = 0.1f)
        else -> null
    }
    // El destello solo se instala si el campo lo activa.
    val flash = if (focusFlash) {
        rememberReEndFieldFlash(
            focused = focused && enabled,
            error = enabled && state == ReEndFieldState.Error,
            success = enabled && state == ReEndFieldState.Success,
        )
    } else {
        null
    }
    val staticRing = if (focusVisible && enabled) focusRingColor else null
    val flashColor = if (flash != null) {
        colors.white.copy(
            alpha = reEndFieldFlashAlpha(
                peakAlpha = ReEndFieldFlashPeakAlpha,
                flash = flash.alpha,
            ),
        )
    } else {
        Color.Transparent
    }
    val ringModifier = if (flash != null) {
        Modifier.reEndFieldRings(
            shape = shape,
            flashColor = flashColor,
            flashProgress = flash.progress,
            staticColor = staticRing,
        )
    } else if (staticRing != null) {
        Modifier.reEndFieldRing(shape, staticRing, progress = 1f)
    } else {
        Modifier
    }

    val textStyle = TextStyle(
        fontFamily = JetBrainsMono,
        fontSize = 14.sp,
        color = colors.foreground,
    )

    val count = value.length
    val counter = if (maxLength != null) "$count/$maxLength" else count.toString()

    Box(
        modifier = modifier
            .then(ringModifier)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .hoverable(interactionSource = interaction, enabled = enabled)
            .clip(shape)
            .background(containerBg)
            .border(1.dp, borderColor, shape),
    ) {
        BasicTextField(
            value = value,
            onValueChange = { next ->
                onValueChange(if (maxLength != null) next.take(maxLength) else next)
            },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 120.dp),
            enabled = enabled,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = false,
            maxLines = Int.MAX_VALUE,
            minLines = 1,
            visualTransformation = VisualTransformation.None,
            interactionSource = interaction,
            cursorBrush = SolidColor(colors.primary),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = ReEndSpace.s3,
                            top = 10.dp,
                            end = ReEndSpace.s3,
                            bottom = if (showCount) 28.dp else 10.dp,
                        ),
                    contentAlignment = Alignment.TopStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder ?: "",
                            style = textStyle.copy(color = colors.mutedForeground),
                        )
                    }
                    inner()
                }
            },
        )

        if (showCount) {
            Text(
                text = counter,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = ReEndSpace.s3, bottom = ReEndSpace.s2),
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    color = counterColor(colors, count, maxLength),
                ),
            )
        }
    }
}
