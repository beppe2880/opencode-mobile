package com.selios.reend.components.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.signature.ReEndGlitchIntensity
import com.selios.reend.components.signature.ReEndGlitchText
import com.selios.reend.components.utility.ReEndCopyClipboard
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/**
 * Códigos de error de sistema documentados en `ai/05-feedback.md` §10.
 *
 * Cada preset conserva el copy oficial (título, mensaje, referencia y acciones)
 * del catálogo de error pages.
 */
enum class ReEndErrorCode(
    /** Código HTTP visible (404/403/500/503). */
    val status: Int,
    /** Título oficial en mayúsculas. */
    val defaultTitle: String,
    /** Mensaje oficial. */
    val defaultMessage: String,
    /** Etiqueta de la acción primaria recomendada. */
    val primaryActionLabel: String,
    /** Etiqueta de la acción secundaria recomendada. */
    val secondaryActionLabel: String,
) {
    /** 404 — ruta inexistente. */
    NotFound(404, "SIGNAL LOST", "Page not found.", "GO HOME", "BACK"),

    /** 403 — permisos insuficientes. */
    Forbidden(403, "ACCESS DENIED", "You do not have permission.", "REQUEST ACCESS", "GO HOME"),

    /** 500 — fallo del servidor. */
    ServerError(500, "SYSTEM MALFUNCTION", "Server error.", "RETRY", "CONTACT SUPPORT"),

    /** 503 — mantenimiento o servicio no disponible. */
    Unavailable(503, "MAINTENANCE MODE", "System under maintenance.", "RETRY", "GO HOME"),
    ;

    /** Código como texto (`"404"`). */
    val statusText: String get() = status.toString()

    /** Referencia copiable documentada (`EF-404-3B2C`). */
    val reference: String get() = reEndErrorReference(statusText)
}

/** Escala de [ReEndErrorState]: tarjeta compacta o página completa. */
enum class ReEndErrorStateSize { Compact, FullPage }

/** Copy resuelto de un [ReEndErrorCode]. */
data class ReEndErrorCopy(
    val status: String,
    val title: String,
    val message: String,
    val reference: String,
    val primaryActionLabel: String,
    val secondaryActionLabel: String,
)

/** Resuelve el copy oficial del preset, sin overrides. */
fun ReEndErrorCode.copyText(): ReEndErrorCopy = ReEndErrorCopy(
    status = statusText,
    title = defaultTitle,
    message = defaultMessage,
    reference = reference,
    primaryActionLabel = primaryActionLabel,
    secondaryActionLabel = secondaryActionLabel,
)

/** Construye la referencia de soporte documentada: `EF-<status>-3B2C`. */
internal fun reEndErrorReference(status: String): String = "EF-$status-3B2C"

/** Acento de cada código: 404 primario, 403 rojo, 500 naranja, 503 azul. */
internal fun reEndErrorAccent(colors: ReEndColors, code: ReEndErrorCode): Color = when (code) {
    ReEndErrorCode.NotFound -> colors.primary
    ReEndErrorCode.Forbidden -> colors.red
    ReEndErrorCode.ServerError -> colors.orange
    ReEndErrorCode.Unavailable -> colors.blue
}

/** Tamaño del código de error: 60 sp en tarjeta y 120 sp en página completa. */
internal fun reEndErrorCodeFontSize(size: ReEndErrorStateSize): TextUnit = when (size) {
    ReEndErrorStateSize.Compact -> 60.sp
    ReEndErrorStateSize.FullPage -> 120.sp
}

/**
 * Estado de error de sistema — portado del patrón “Error pages” de
 * `ai/05-feedback.md` §10 (404/403/500/503).
 *
 * Composición visual:
 * - Panel `surface-1` con borde, scanlines y corner brackets.
 * - Código grande Orbitron Black con glow y glitch opcional.
 * - Título (encabezado), mensaje, referencia copiable y acciones.
 *
 * El código es decorativo para el lector de pantalla: se anuncia como
 * “Error 404” y el título real queda como `heading`.
 *
 * @param code preset con copy, color y acciones recomendadas.
 * @param title sobreescribe el título del preset.
 * @param message sobreescribe el mensaje del preset.
 * @param size `Compact` (tarjeta) o `FullPage` (página de error).
 * @param glitch aplica `ReEndGlitchText` al código; con reduce-motion el
 *   temblor se detiene y el código queda estático.
 * @param showReference muestra la referencia `EF-<code>-3B2C` seleccionable.
 * @param copyReference añade el botón de copiar referencia (§10.3); por defecto
 *   se mantiene la selección de texto para no alterar el layout existente.
 * @param onPrimaryAction acción primaria; si [action] es `null` se pinta un
 *   `ReEndButton` con la etiqueta recomendada.
 * @param onSecondaryAction acción secundaria con la misma regla.
 * @param primaryActionLabel sobreescribe la etiqueta primaria.
 * @param secondaryActionLabel sobreescribe la etiqueta secundaria.
 * @param action slot que sustituye por completo a las acciones por defecto.
 */
@Composable
fun ReEndErrorState(
    code: ReEndErrorCode,
    modifier: Modifier = Modifier,
    title: String? = null,
    message: String? = null,
    size: ReEndErrorStateSize = ReEndErrorStateSize.FullPage,
    glitch: Boolean = true,
    showReference: Boolean = true,
    copyReference: Boolean = false,
    onPrimaryAction: (() -> Unit)? = null,
    onSecondaryAction: (() -> Unit)? = null,
    primaryActionLabel: String? = null,
    secondaryActionLabel: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val copy = code.copyText()
    val accent = reEndErrorAccent(colors, code)
    val isFullPage = size == ReEndErrorStateSize.FullPage
    val resolvedTitle = title ?: copy.title
    val resolvedMessage = message ?: copy.message
    val hasDefaultActions = onPrimaryAction != null || onSecondaryAction != null
    val horizontalPadding = if (isFullPage) ReEndSpace.s6 else ReEndSpace.s3
    val verticalPadding = if (isFullPage) ReEndSpace.s24 else ReEndSpace.s5

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface1)
            .border(1.dp, colors.border)
            // `scanline-overlay::after` + `corner-brackets` de la referencia web.
            .drawWithContent {
                drawContent()
                drawReEndErrorScanlines(light = !colors.isDark)
                drawReEndErrorBrackets(accent.copy(alpha = 0.40f))
            }
            .semantics {
                liveRegion = if (isFullPage) LiveRegionMode.Assertive else LiveRegionMode.Polite
            }
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        // `min-h-screen flex-col justify-center`: centra si el host acota la altura.
        verticalArrangement = Arrangement.Center,
    ) {
        if (isFullPage) {
            Text(
                text = "ENDFIELD SYSTEM // ERROR",
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    lineHeight = 15.4.sp,
                    letterSpacing = 0.20.em,
                    color = colors.mutedForeground,
                ),
                modifier = Modifier.padding(bottom = ReEndSpace.s8),
            )
        }

        ErrorCode(
            code = code,
            accent = accent,
            size = size,
            glitch = glitch,
        )

        Text(
            text = resolvedTitle.uppercase(),
            style = TextStyle(
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = if (isFullPage) 18.sp else 12.sp,
                lineHeight = if (isFullPage) 24.sp else 16.sp,
                letterSpacing = if (isFullPage) 0.05.em else 0.08.em,
                color = colors.foreground,
                textAlign = TextAlign.Center,
            ),
            modifier = Modifier
                .padding(top = if (isFullPage) ReEndSpace.s2 else ReEndSpace.s3)
                .semantics { heading() },
        )

        Text(
            text = resolvedMessage,
            style = if (isFullPage) {
                ReEndTheme.typography.bodySm.copy(
                    lineHeight = (14 * 1.625f).sp,
                    color = colors.mutedForeground,
                    textAlign = TextAlign.Center,
                )
            } else {
                TextStyle(
                    fontFamily = Inter,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.mutedForeground,
                    textAlign = TextAlign.Center,
                )
            },
            modifier = Modifier
                .padding(top = if (isFullPage) ReEndSpace.s2 else ReEndSpace.s1)
                .widthIn(max = 420.dp),
        )

        if (showReference) {
            Row(
                modifier = Modifier.padding(top = ReEndSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
            ) {
                SelectionContainer {
                    Text(
                        text = copy.reference,
                        style = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            lineHeight = 16.5.sp,
                            color = colors.mutedForeground,
                        ),
                    )
                }
                if (copyReference) {
                    ReEndCopyClipboard(text = copy.reference)
                }
            }
        }

        if (action != null) {
            Column(Modifier.padding(top = if (isFullPage) ReEndSpace.s8 else ReEndSpace.s5)) {
                action()
            }
        } else if (hasDefaultActions) {
            Row(
                modifier = Modifier.padding(top = if (isFullPage) ReEndSpace.s8 else ReEndSpace.s5),
                horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onPrimaryAction != null) {
                    ReEndButton(
                        onClick = onPrimaryAction,
                        variant = ReEndButtonVariant.Primary,
                        size = ReEndButtonSize.Md,
                    ) {
                        Text((primaryActionLabel ?: copy.primaryActionLabel).uppercase())
                    }
                }
                if (onSecondaryAction != null) {
                    ReEndButton(
                        onClick = onSecondaryAction,
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Md,
                    ) {
                        Text((secondaryActionLabel ?: copy.secondaryActionLabel).uppercase())
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorCode(
    code: ReEndErrorCode,
    accent: Color,
    size: ReEndErrorStateSize,
    glitch: Boolean,
) {
    val fontSize = reEndErrorCodeFontSize(size)
    val style = TextStyle(
        fontFamily = Orbitron,
        fontWeight = FontWeight.Black,
        fontSize = fontSize,
        lineHeight = fontSize,
        letterSpacing = 0.08.em,
        // `text-shadow: 0 0 30px currentColor`.
        shadow = Shadow(
            color = accent.copy(alpha = 0.85f),
            offset = Offset.Zero,
            blurRadius = 30f,
        ),
    )
    // El código es decorativo; se anuncia como “Error 404” y el título
    // (heading) comunica el significado real.
    val decorative = Modifier.clearAndSetSemantics {
        contentDescription = "Error ${code.status}"
    }

    if (glitch) {
        ReEndGlitchText(
            text = code.statusText,
            modifier = decorative,
            intensity = ReEndGlitchIntensity.Medium,
            continuous = false,
            style = style,
            color = accent,
        )
    } else {
        Text(
            text = code.statusText,
            modifier = decorative,
            style = style,
            color = accent,
        )
    }
}

/** `.scanline-overlay::after`: bandas de 2 px cada 4 px (blanco 1.5 % / negro 4 %). */
private fun DrawScope.drawReEndErrorScanlines(light: Boolean) {
    val band = 2.dp.toPx()
    val step = 4.dp.toPx()
    val color = if (light) Color.Black.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.015f)
    var y = 0f
    while (y < size.height) {
        drawRect(
            color = color,
            topLeft = Offset(0f, y),
            size = Size(size.width, band),
        )
        y += step
    }
}

/** `corner-brackets`: 24×24 dp, 2 dp, esquinas TL + BR. */
private fun DrawScope.drawReEndErrorBrackets(color: Color) {
    val length = 24.dp.toPx()
    val stroke = 2.dp.toPx()
    // Top-left.
    drawLine(color, Offset(0f, 0f), Offset(length, 0f), strokeWidth = stroke)
    drawLine(color, Offset(0f, 0f), Offset(0f, length), strokeWidth = stroke)
    // Bottom-right.
    drawLine(color, Offset(size.width, size.height), Offset(size.width - length, size.height), strokeWidth = stroke)
    drawLine(color, Offset(size.width, size.height), Offset(size.width, size.height - length), strokeWidth = stroke)
}
