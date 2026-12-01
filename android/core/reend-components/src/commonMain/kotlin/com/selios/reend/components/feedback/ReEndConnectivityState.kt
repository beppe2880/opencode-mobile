package com.selios.reend.components.feedback

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/** Estados de conectividad del sistema (`online`, `offline`, `slow`). */
enum class ReEndConnectivity { Online, Offline, Slow }

/** Presentación de [ReEndConnectivityState]: banner inline o página completa. */
enum class ReEndConnectivityVariant { Banner, FullPage }

/** Copy resuelto de un estado de conectividad. */
data class ReEndConnectivityCopy(
    val title: String,
    val message: String,
    val retryLabel: String?,
)

/** Copy oficial de cada estado (ver `ai/05-feedback.md` §11). */
fun ReEndConnectivity.copyText(): ReEndConnectivityCopy = when (this) {
    ReEndConnectivity.Online -> ReEndConnectivityCopy(
        title = "LINK RESTORED",
        message = "System link restored. All operations nominal.",
        retryLabel = null,
    )
    ReEndConnectivity.Offline -> ReEndConnectivityCopy(
        title = "CONNECTION LOST",
        message = "You are currently offline. Some features may not be available.",
        retryLabel = "RETRY",
    )
    ReEndConnectivity.Slow -> ReEndConnectivityCopy(
        title = "DEGRADED LINK",
        message = "Connection is slow. Some actions may take longer than usual.",
        retryLabel = "RETRY",
    )
}

/**
 * Clasifica el estado de red a partir de los hechos que aporta el host.
 *
 * `navigator.onLine` solo indica interfaz de red, no conectividad real: el host
 * debe combinar un heartbeat con esta función. La latencia por encima de
 * [slowThresholdMillis] se marca como [ReEndConnectivity.Slow], nunca como caída.
 *
 * @param isOnline resultado del monitor de red (`ConnectivityManager`/heartbeat).
 * @param latencyMillis latencia del último heartbeat, o `null` si no se midió.
 * @param slowThresholdMillis umbral de degradación (2 s por defecto).
 */
fun reEndConnectivityOf(
    isOnline: Boolean,
    latencyMillis: Long? = null,
    slowThresholdMillis: Long = 2_000L,
): ReEndConnectivity = when {
    !isOnline -> ReEndConnectivity.Offline
    latencyMillis != null && latencyMillis > slowThresholdMillis -> ReEndConnectivity.Slow
    else -> ReEndConnectivity.Online
}

/** Acento del banner: verde al reconectar, naranja en offline/slow (§11.1). */
internal fun reEndConnectivityAccent(colors: ReEndColors, state: ReEndConnectivity): Color = when (state) {
    ReEndConnectivity.Online -> colors.green
    ReEndConnectivity.Offline -> colors.orange
    ReEndConnectivity.Slow -> colors.orange
}

/** Color del indicador de estado: verde/rojo/naranja (§11.2). */
internal fun reEndConnectivityDotColor(colors: ReEndColors, state: ReEndConnectivity): Color = when (state) {
    ReEndConnectivity.Online -> colors.green
    ReEndConnectivity.Offline -> colors.red
    ReEndConnectivity.Slow -> colors.orange
}

/** Etiqueta canónica del indicador (`ONLINE`/`OFFLINE`/`SLOW`). */
internal fun reEndConnectivityLabel(state: ReEndConnectivity): String = when (state) {
    ReEndConnectivity.Online -> "ONLINE"
    ReEndConnectivity.Offline -> "OFFLINE"
    ReEndConnectivity.Slow -> "SLOW"
}

/**
 * Indicador compacto de estado de red — portado de §11.2.
 *
 * Diamante de 8 dp rotado 45° + label Orbitron 10 sp. El color del diamante
 * codifica el estado; el texto evita depender solo del color. Se usa junto al
 * banner/full page o como leyenda de estados.
 *
 * @param state estado a representar.
 * @param label etiqueta visible; por defecto `ONLINE`/`OFFLINE`/`SLOW`.
 * @param size tamaño del diamante (8 dp).
 */
@Composable
fun ReEndConnectivityIndicator(
    state: ReEndConnectivity,
    modifier: Modifier = Modifier,
    label: String? = null,
    size: Dp = 8.dp,
) {
    val colors = ReEndTheme.colors
    val resolvedLabel = label ?: reEndConnectivityLabel(state)
    val dotColor = reEndConnectivityDotColor(colors, state)
    val textColor = if (state == ReEndConnectivity.Online) {
        colors.mutedForeground
    } else {
        dotColor
    }

    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = resolvedLabel
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer { rotationZ = 45f }
                .background(dotColor)
                .clearAndSetSemantics {},
        )
        Text(
            text = resolvedLabel.uppercase(),
            style = TextStyle(
                fontFamily = Orbitron,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.15.em,
            ),
            color = textColor,
        )
    }
}

/**
 * Estado de conectividad — portado de “Connectivity & System States”
 * (`ai/05-feedback.md` §11).
 *
 * - [ReEndConnectivityVariant.Banner]: fila tintada al 8 %, borde al 20 %,
 *   acento izquierdo de 3 dp, icono, mensaje y reintento opcional.
 * - [ReEndConnectivityVariant.FullPage]: icono grande, título, mensaje y reintento.
 *
 * El host controla las transiciones (debounce 500–1000 ms) y solo debe cambiar
 * el estado en cruces reales online↔offline o al entrar/salir de `slow`.
 *
 * @param state estado actual de la red.
 * @param variant banner inline o estado de página completa.
 * @param title sobreescribe el título (solo se muestra en `FullPage`).
 * @param message sobreescribe el mensaje del preset.
 * @param onRetry muestra el botón de reintento en offline/slow.
 * @param retryLabel sobreescribe la etiqueta (`RETRY`).
 */
@Composable
fun ReEndConnectivityState(
    state: ReEndConnectivity,
    modifier: Modifier = Modifier,
    variant: ReEndConnectivityVariant = ReEndConnectivityVariant.Banner,
    title: String? = null,
    message: String? = null,
    onRetry: (() -> Unit)? = null,
    retryLabel: String? = null,
) {
    val colors = ReEndTheme.colors
    val copy = state.copyText()
    val accent = reEndConnectivityAccent(colors, state)
    val resolvedTitle = title ?: copy.title
    val resolvedMessage = message ?: copy.message
    val resolvedRetryLabel = retryLabel ?: copy.retryLabel ?: "RETRY"
    val showRetry = onRetry != null && state != ReEndConnectivity.Online
    val semantics = Modifier.semantics { liveRegion = LiveRegionMode.Polite }

    when (variant) {
        ReEndConnectivityVariant.Banner -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .background(accent.copy(alpha = 0.08f))
                    .border(1.dp, accent.copy(alpha = 0.20f))
                    // `border-l-[3px] border-l-ef-*`.
                    .drawBehind {
                        drawRect(
                            color = accent,
                            size = Size(3.dp.toPx(), size.height),
                        )
                    }
                    .then(semantics)
                    .padding(horizontal = ReEndSpace.s5, vertical = ReEndSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ConnectivityStatusGlyph(
                    state = state,
                    color = accent,
                    // §11.3 usa un icono de 20 px en la confirmación de éxito.
                    size = if (state == ReEndConnectivity.Online) 20.dp else 16.dp,
                )
                Spacer(Modifier.width(ReEndSpace.s3))
                Text(
                    text = resolvedMessage,
                    style = ReEndTheme.typography.bodySm.copy(
                        lineHeight = (14 * 1.625f).sp,
                        color = accent,
                    ),
                    modifier = Modifier.weight(1f),
                )
                if (showRetry) {
                    Spacer(Modifier.width(ReEndSpace.s2))
                    ReEndButton(
                        onClick = onRetry,
                        variant = ReEndButtonVariant.Secondary,
                        size = ReEndButtonSize.Sm,
                    ) {
                        Text(resolvedRetryLabel.uppercase())
                    }
                }
            }
        }

        ReEndConnectivityVariant.FullPage -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .then(semantics)
                    .padding(horizontal = ReEndSpace.s6, vertical = ReEndSpace.s16),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                ConnectivityStatusGlyph(
                    state = state,
                    color = accent,
                    size = 40.dp,
                )
                Text(
                    text = resolvedTitle.uppercase(),
                    style = TextStyle(
                        fontFamily = Orbitron,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                        letterSpacing = 0.05.em,
                        color = colors.foreground,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier
                        .padding(top = ReEndSpace.s4)
                        .semantics { heading() },
                )
                Text(
                    text = resolvedMessage,
                    style = ReEndTheme.typography.bodySm.copy(
                        lineHeight = (14 * 1.625f).sp,
                        color = colors.mutedForeground,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier
                        .padding(top = ReEndSpace.s2)
                        .widthIn(max = 360.dp),
                )
                if (showRetry) {
                    ReEndButton(
                        onClick = onRetry,
                        modifier = Modifier.padding(top = ReEndSpace.s6),
                        variant = ReEndButtonVariant.Primary,
                        size = ReEndButtonSize.Md,
                    ) {
                        Text(resolvedRetryLabel.uppercase())
                    }
                }
            }
        }
    }
}

/**
 * Icono del estado: check con entrada fade+zoom para `Online` (§11.3) y arcos
 * de señal para `Offline`/`Slow`. Decorativo: el texto comunica el estado.
 */
@Composable
private fun ConnectivityStatusGlyph(
    state: ReEndConnectivity,
    color: Color,
    size: Dp,
) {
    if (state == ReEndConnectivity.Online) {
        ConnectivityOnlineGlyph(color = color, size = size)
    } else {
        ConnectivityGlyph(state = state, color = color, size = size)
    }
}

@Composable
private fun ConnectivityOnlineGlyph(color: Color, size: Dp) {
    val reduceMotion = ReEndTheme.reduceMotion
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val progress by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = ReEndMotionSpecs.fadeIn<Float>(reduceMotion),
        label = "connectivityOnline",
    )
    Icon(
        imageVector = ReEndIcons.CircleCheck,
        contentDescription = null,
        tint = color,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                alpha = progress
                scaleX = 0.95f + 0.05f * progress
                scaleY = 0.95f + 0.05f * progress
            }
            .clearAndSetSemantics {},
    )
}

/**
 * Icono de conectividad dibujado con Canvas (arcos de señal + diamante).
 * Decorativo: el estado se comunica por el mensaje textual.
 */
@Composable
private fun ConnectivityGlyph(
    state: ReEndConnectivity,
    color: Color,
    size: Dp,
) {
    Canvas(
        modifier = Modifier
            .size(size)
            .clearAndSetSemantics {},
    ) {
        val width = this.size.width
        val height = this.size.height
        val stroke = (width * 0.11f).coerceAtLeast(1f)
        val centerX = width / 2f
        val baseY = height * 0.86f
        val arcs = when (state) {
            ReEndConnectivity.Online -> 3
            ReEndConnectivity.Slow -> 2
            ReEndConnectivity.Offline -> 3
        }
        repeat(arcs) { index ->
            val radius = width * (0.46f - index * 0.13f)
            drawArc(
                color = color,
                startAngle = 225f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(centerX - radius, baseY - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        // Punto/diamante base de la señal.
        drawCircle(
            color = color,
            radius = stroke * 0.9f,
            center = Offset(centerX, baseY),
        )
        if (state == ReEndConnectivity.Offline) {
            // `WifiOff`: diagonal sobre los arcos.
            drawLine(
                color = color,
                start = Offset(width * 0.16f, height * 0.86f),
                end = Offset(width * 0.84f, height * 0.14f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
