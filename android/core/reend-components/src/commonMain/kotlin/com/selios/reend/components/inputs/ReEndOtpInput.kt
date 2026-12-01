package com.selios.reend.components.inputs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween
import kotlinx.coroutines.delay

/**
 * Entrada de código de un solo uso.
 *
 * Port de `OTPInput` (`otp-input.tsx`) con cajas de 48 × 56 dp, Orbitron 24 sp
 * bold y separador central de 16 dp. El componente es controlado: el consumidor
 * mantiene [value] y recibe el valor completo mediante [onChange].
 *
 * Modelo posicional: las cajas vacías se representan con un espacio para que
 * escribir en una caja intermedia no desplace el resto de dígitos. El valor
 * completo no contiene espacios.
 *
 * `onComplete` se dispara cuando el código pasa de incompleto a completo y
 * también al pegar un código completo. A diferencia del fuente React, no se
 * pierde el aviso al teclear.
 *
 * [testTagPrefix] permite distinguir varias instancias en ReEnd Lab y en tests
 * de UI; los tags resultantes son `<prefix>-input`, `<prefix>-row` y
 * `<prefix>-box-N`.
 */
@Composable
fun ReEndOtpInput(
    modifier: Modifier = Modifier,
    length: Int = 6,
    value: String = "",
    onChange: ((String) -> Unit)? = null,
    onComplete: ((String) -> Unit)? = null,
    success: Boolean = false,
    error: Boolean = false,
    enabled: Boolean = true,
    resendCooldown: Int? = null,
    onResend: (() -> Unit)? = null,
    resendLabel: String = "RESEND",
    testTagPrefix: String = "otp",
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val safeLength = length.coerceAtLeast(1)
    val cells = remember(value, safeLength) { OtpCode.cells(value, safeLength) }
    val midpoint = (safeLength + 1) / 2
    val focusRequesters = remember(safeLength) { List(safeLength) { FocusRequester() } }
    var pendingFocus by remember(safeLength) { mutableStateOf<Int?>(null) }

    // Las cajas pueden quedar fuera de recomposición cuando solo cambia el
    // valor de otra caja. Los callbacks leen estos estados actualizados para no
    // reconstruir el OTP con un `value` viejo.
    val currentValue by rememberUpdatedState(value)
    val currentCells by rememberUpdatedState(cells)
    val currentLength by rememberUpdatedState(safeLength)
    val currentRequesters by rememberUpdatedState(focusRequesters)
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnComplete by rememberUpdatedState(onComplete)
    val currentResendCooldown by rememberUpdatedState(resendCooldown)
    val currentOnResend by rememberUpdatedState(onResend)

    LaunchedEffect(pendingFocus) {
        val target = pendingFocus ?: return@LaunchedEffect
        if (target in focusRequesters.indices) {
            focusRequesters[target].requestFocus()
        }
        pendingFocus = null
    }

    val shakeOffset = remember { Animatable(0f) }
    val shakePixels = otpShakePixels(LocalDensity.current)
    LaunchedEffect(error) {
        if (error && !reduceMotion) {
            shakeOffset.snapTo(0f)
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = ReEndMotionSpecs.shake(amplitude = shakePixels),
            )
        } else {
            shakeOffset.snapTo(0f)
        }
    }

    var countdown by remember { mutableIntStateOf(resendCooldown ?: 0) }
    LaunchedEffect(resendCooldown) {
        if (resendCooldown != null && resendCooldown > 0) {
            countdown = resendCooldown
        }
    }
    LaunchedEffect(countdown > 0) {
        while (countdown > 0) {
            delay(1_000)
            countdown -= 1
        }
    }

    fun focus(index: Int) {
        if (index in currentRequesters.indices) {
            pendingFocus = index
        }
    }

    fun commit(index: Int, digit: String) {
        val handler = currentOnChange ?: return
        val length = currentLength
        val previous = currentValue
        val next = OtpCode.withDigit(previous, length, index, digit)
        val wasComplete = OtpCode.isComplete(previous, length)
        handler(next)
        if (digit.isNotEmpty() && index < length - 1) {
            focus(index + 1)
        }
        if (!wasComplete && OtpCode.isComplete(next, length)) {
            currentOnComplete?.invoke(next)
        }
    }

    fun backspace(index: Int) {
        if (currentCells.getOrNull(index).isNullOrEmpty() && index > 0) {
            commit(index - 1, "")
            focus(index - 1)
        } else {
            commit(index, "")
        }
    }

    fun paste(raw: String) {
        val handler = currentOnChange ?: return
        val length = currentLength
        val digits = raw.filter(Char::isDigit).take(length)
        if (digits.isEmpty()) return
        val next = OtpCode.fromPaste(digits, length)
        handler(next)
        focus(minOf(digits.length, length - 1))
        if (digits.length == length) {
            currentOnComplete?.invoke(next)
        }
    }

    Column(
        modifier = modifier
            .testTag("$testTagPrefix-input")
            .semantics {
                contentDescription = "One-time password input"
                when {
                    error -> stateDescription = "Invalid code"
                    success -> stateDescription = "Code accepted"
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ReEndSpace.s6),
    ) {
        Row(
            modifier = Modifier
                .testTag("$testTagPrefix-row")
                .graphicsLayer { translationX = shakeOffset.value },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OtpGroup(
                cells = cells,
                start = 0,
                end = midpoint,
                length = safeLength,
                enabled = enabled,
                success = success,
                error = error,
                focusRequesters = focusRequesters,
                testTagPrefix = testTagPrefix,
                onDigit = ::commit,
                onBackspace = ::backspace,
                onPaste = ::paste,
                onFocusIndex = ::focus,
            )

            if (safeLength >= 4) {
                OtpSeparator(colors = colors)
            }

            OtpGroup(
                cells = cells,
                start = midpoint,
                end = safeLength,
                length = safeLength,
                enabled = enabled,
                success = success,
                error = error,
                focusRequesters = focusRequesters,
                testTagPrefix = testTagPrefix,
                onDigit = ::commit,
                onBackspace = ::backspace,
                onPaste = ::paste,
                onFocusIndex = ::focus,
            )
        }

        val resend = onResend
        if (resend != null) {
            OtpResend(
                countdown = countdown,
                resendLabel = resendLabel,
                onClick = {
                    if (countdown == 0) {
                        currentOnResend?.invoke()
                        val cooldown = currentResendCooldown
                        if (cooldown != null && cooldown > 0) {
                            countdown = cooldown
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun OtpGroup(
    cells: List<String>,
    start: Int,
    end: Int,
    length: Int,
    enabled: Boolean,
    success: Boolean,
    error: Boolean,
    focusRequesters: List<FocusRequester>,
    testTagPrefix: String,
    onDigit: (Int, String) -> Unit,
    onBackspace: (Int) -> Unit,
    onPaste: (String) -> Unit,
    onFocusIndex: (Int) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2)) {
        for (index in start until end) {
            OtpCell(
                index = index,
                length = length,
                digit = cells.getOrNull(index).orEmpty(),
                enabled = enabled,
                success = success,
                error = error,
                focusRequester = focusRequesters[index],
                testTagPrefix = testTagPrefix,
                onDigit = onDigit,
                onBackspace = onBackspace,
                onPaste = onPaste,
                onFocusIndex = onFocusIndex,
            )
        }
    }
}

@Composable
private fun OtpSeparator(colors: ReEndColors) {
    Box(
        modifier = Modifier.width(ReEndSpace.s4),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(ReEndSpace.s2)
                .height(1.dp)
                .background(colors.border),
        )
    }
}

@Composable
private fun OtpCell(
    index: Int,
    length: Int,
    digit: String,
    enabled: Boolean,
    success: Boolean,
    error: Boolean,
    focusRequester: FocusRequester,
    testTagPrefix: String,
    onDigit: (Int, String) -> Unit,
    onBackspace: (Int) -> Unit,
    onPaste: (String) -> Unit,
    onFocusIndex: (Int) -> Unit,
) {
    val colors = ReEndTheme.colors
    val shape = RectangleShape
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val filled = digit.isNotEmpty()
    val target = otpCellStyle(
        colors = colors,
        focused = focused,
        filled = filled,
        success = success,
        error = error,
        enabled = enabled,
    )

    // `.transition-all` de Tailwind usa cubic-bezier(.4,0,.2,1), no ease-default.
    val colorSpec = otpCellTransitionSpec()
    val borderColor by animateColorAsState(target.border, colorSpec, label = "otpBorder")
    val backgroundColor by animateColorAsState(target.background, colorSpec, label = "otpBackground")
    val textColor by animateColorAsState(target.text, colorSpec, label = "otpText")

    // Destello compartido con el resto de campos (ReEndFieldRing.kt).
    val ringFlash = rememberReEndFieldFlash(
        focused = focused,
        error = error,
        success = success,
    )

    var selection by remember { mutableStateOf(TextRange(digit.length)) }
    LaunchedEffect(digit) {
        selection = TextRange(digit.length)
    }
    LaunchedEffect(focused) {
        if (focused) {
            selection = TextRange(0, digit.length)
        }
    }
    val fieldValue = TextFieldValue(
        text = digit,
        selection = selection.clampTo(digit.length),
    )

    CompositionLocalProvider(
        LocalTextSelectionColors provides TextSelectionColors(
            handleColor = colors.primary,
            backgroundColor = colors.pureWhite.copy(alpha = 0.25f),
        ),
    ) {
        // El anillo vive en la caja externa: `BasicTextField` recorta su propio
        // nodo y un ring exterior dibujado dentro de él no se vería.
        Box(
            modifier = Modifier
                .size(48.dp, 56.dp)
                .reEndFieldRings(
                    shape = shape,
                    flashColor = colors.white.copy(
                        alpha = reEndFieldFlashAlpha(
                            peakAlpha = ReEndFieldFlashPeakAlpha,
                            flash = ringFlash.alpha,
                        ),
                    ),
                    flashProgress = ringFlash.progress,
                    staticColor = if (focused) target.ring else null,
                ),
        ) {
            BasicTextField(
                value = fieldValue,
                onValueChange = { next ->
                    if (next.text == digit) {
                        selection = next.selection.clampTo(digit.length)
                    } else {
                        val allSelected = digit.isNotEmpty() &&
                            fieldValue.selection == TextRange(0, digit.length)
                        when (val edit = resolveOtpEdit(next.text, digit, allSelected)) {
                            is OtpEdit.Type -> {
                                selection = TextRange(edit.digit.length)
                                onDigit(index, edit.digit)
                            }

                            is OtpEdit.Paste -> {
                                selection = TextRange(0)
                                onPaste(edit.digits)
                            }

                            OtpEdit.Reject -> {
                                selection = TextRange(digit.length)
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("$testTagPrefix-box-${index + 1}")
                    .focusRequester(focusRequester)
                    .clip(shape)
                    .background(backgroundColor)
                    .border(1.dp, borderColor, shape)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) {
                            false
                        } else {
                            when {
                                event.key == Key.Backspace -> {
                                    onBackspace(index)
                                    true
                                }

                                event.key == Key.DirectionLeft -> {
                                    onFocusIndex(index - 1)
                                    true
                                }

                                event.key == Key.DirectionRight -> {
                                    onFocusIndex(index + 1)
                                    true
                                }

                                else -> false
                            }
                        }
                    }
                    .semantics {
                        contentDescription = "Digit ${index + 1} of $length"
                    },
                enabled = enabled,
                textStyle = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 24.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = textColor,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                maxLines = 1,
                minLines = 1,
                visualTransformation = VisualTransformation.None,
                interactionSource = interaction,
                cursorBrush = SolidColor(colors.primary),
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        inner()
                    }
                },
            )
        }
    }
}

@Composable
private fun OtpResend(
    countdown: Int,
    resendLabel: String,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val linkColor by animateColorAsState(
        targetValue = if (hovered) colors.primary.copy(alpha = 0.8f) else colors.primary,
        // `transition-colors` de Tailwind: 150 ms con cubic-bezier(.4,0,.2,1).
        animationSpec = reEndTween(
            durationMillis = ReEndDuration.fast,
            easing = ReEndEasing.sharp,
        ),
        label = "otpResendColor",
    )

    if (countdown > 0) {
        Row(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$resendLabel available in ",
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 13.sp,
                    color = colors.mutedForeground,
                ),
            )
            Text(
                text = "${countdown}s",
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 12.sp,
                    color = colors.mutedForeground,
                ),
            )
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Didn't receive code? ",
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 13.sp,
                    color = colors.mutedForeground,
                ),
            )
            Text(
                text = "[$resendLabel]",
                modifier = Modifier
                    .semantics { role = Role.Button }
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick,
                    ),
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = linkColor,
                ),
            )
        }
    }
}

/** Duración de `transition-all duration-200` en las cajas OTP. */
internal const val OtpTransitionDurationMillis: Int = 200

/** `transition-all duration-200` con easing `sharp` (cubic-bezier .4,0,.2,1). */
internal fun otpCellTransitionSpec(): TweenSpec<Color> = tween(
    durationMillis = OtpTransitionDurationMillis,
    easing = ReEndEasing.sharp,
)

private fun TextRange.clampTo(length: Int): TextRange = TextRange(
    start = start.coerceIn(0, length),
    end = end.coerceIn(0, length),
)

/** Amplitud del shake en píxeles, a partir del token en dp. */
internal fun otpShakePixels(density: Density): Float =
    with(density) { ReEndMotionSpecs.shakeAmplitude.toPx() }

/** Colores de una caja OTP ya resueltos según el estado visual. */
internal data class OtpCellStyle(
    val border: Color,
    val ring: Color,
    val background: Color,
    val text: Color,
)

/**
 * Resuelve el bloque `cn(...)` del TSX.
 *
 * Precedencias:
 * - borde: foco > success > error > lleno > base;
 * - ring: foco > error > ninguno;
 * - fondo: disabled > foco > base;
 * - texto: disabled > success > lleno sin error > base.
 */
internal fun otpCellStyle(
    colors: ReEndColors,
    focused: Boolean,
    filled: Boolean,
    success: Boolean,
    error: Boolean,
    enabled: Boolean,
): OtpCellStyle {
    val border = when {
        focused -> colors.primary
        success -> colors.green
        error -> colors.destructive
        filled -> colors.white.copy(alpha = 0.2f)
        else -> colors.border
    }
    val ring = when {
        focused -> colors.primary.copy(alpha = 0.1f)
        error -> colors.destructive.copy(alpha = 0.1f)
        else -> Color.Transparent
    }
    val background = when {
        !enabled -> colors.surfaceCanvas
        focused -> colors.surfaceHover
        else -> colors.surface1
    }
    val text = when {
        !enabled -> colors.textDisabled
        success -> colors.textSuccess
        filled && !error -> colors.primary
        else -> colors.foreground
    }
    return OtpCellStyle(
        border = border,
        ring = ring,
        background = background,
        text = text,
    )
}

/** Operaciones puras sobre el valor posicional del OTP. */
internal object OtpCode {
    fun cells(value: String, length: Int): List<String> =
        List(length.coerceAtLeast(0)) { index ->
            value.getOrNull(index)
                ?.takeUnless { it == ' ' }
                ?.toString()
                .orEmpty()
        }

    fun withDigit(value: String, length: Int, index: Int, digit: String): String {
        val chars = CharArray(length) { position ->
            value.getOrNull(position)?.takeUnless { it == ' ' } ?: ' '
        }
        if (index in chars.indices) {
            chars[index] = digit.firstOrNull() ?: ' '
        }
        return chars.concatToString()
    }

    fun fromPaste(raw: String, length: Int): String {
        val digits = raw.filter(Char::isDigit).take(length)
        return buildString(length) {
            for (position in 0 until length) {
                append(digits.getOrNull(position) ?: ' ')
            }
        }
    }

    fun isComplete(value: String, length: Int): Boolean =
        length > 0 && (0 until length).all { value.getOrNull(it)?.isDigit() == true }
}

/** Resultado de interpretar un cambio de texto en una caja. */
internal sealed interface OtpEdit {
    data class Type(val digit: String) : OtpEdit
    data class Paste(val digits: String) : OtpEdit
    data object Reject : OtpEdit
}

/**
 * Devuelve los dígitos que realmente se insertaron entre [currentDigit] y
 * [rawText]. El cálculo por prefijo/sufijo permite distinguir un pegado de un
 * segundo carácter tecleado cuando el cursor no está al final.
 */
internal fun otpInsertedDigits(rawText: String, currentDigit: String): String {
    if (currentDigit.isEmpty()) return rawText.filter(Char::isDigit)

    val maxPrefix = minOf(rawText.length, currentDigit.length)
    var prefix = 0
    while (prefix < maxPrefix && rawText[prefix] == currentDigit[prefix]) {
        prefix += 1
    }

    val maxSuffix = minOf(rawText.length - prefix, currentDigit.length - prefix)
    var suffix = 0
    while (
        suffix < maxSuffix &&
        rawText[rawText.lastIndex - suffix] == currentDigit[currentDigit.lastIndex - suffix]
    ) {
        suffix += 1
    }

    val start = prefix
    val end = rawText.length - suffix
    return if (end > start) rawText.substring(start, end).filter(Char::isDigit) else ""
}

/**
 * Replica el `maxLength={1}` del `<input>` web: un segundo carácter tecleado
 * se rechaza, mientras que un pegado de varios dígitos se reparte desde la
 * primera caja, incluso si el cursor no estaba al final.
 */
internal fun resolveOtpEdit(
    rawText: String,
    currentDigit: String,
    selectionCoversAll: Boolean,
): OtpEdit {
    val rawDigits = rawText.filter(Char::isDigit)
    val inserted = if (selectionCoversAll) {
        rawDigits
    } else {
        otpInsertedDigits(rawText, currentDigit)
    }
    return when {
        // Pegado sobre una caja con todo seleccionado: BasicTextField entrega
        // el texto nuevo completo, con varios dígitos.
        selectionCoversAll && rawDigits.length > 1 -> OtpEdit.Paste(rawDigits)
        // Pegado en una caja con contenido y cursor parcial: solo los dígitos
        // insertados cuentan; un único dígito sería un tecleo normal.
        inserted.length > 1 -> OtpEdit.Paste(inserted)
        selectionCoversAll -> OtpEdit.Type(inserted)
        currentDigit.isEmpty() -> OtpEdit.Type(inserted)
        rawText.isEmpty() -> OtpEdit.Type("")
        else -> OtpEdit.Reject
    }
}
