package com.selios.reend.components.gesture

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndKeyframe
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndInfiniteFloat
import com.selios.reend.platform.LocalReEndHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Fases del gesto pull-to-refresh, portadas de `PTRPhase`. */
enum class ReEndPullToRefreshPhase { Idle, Pulling, Threshold, Refreshing, Complete }

private val PullMaxDistance = 120.dp
private const val IndicatorFadeMillis = 200
private const val CompleteHoldMillis = 1000L

/** Progreso de arrastre 0..1 respecto al umbral (opacidad y rotación del diamante). */
internal fun pullProgress(distance: Float, threshold: Float): Float =
    if (threshold <= 0f) 0f else (distance / threshold).coerceIn(0f, 1f)

/**
 * Pull-to-refresh táctico de ReEnd, portado de `PullToRefresh`.
 *
 * El contenido es desplazable verticalmente; al arrastrar hacia abajo estando en el tope
 * se revela un indicador con forma de diamante. Fases: `idle → pulling → threshold →
 * refreshing → complete`. La etiqueta va debajo del diamante (columna) y el indicador
 * vuelve a su sitio con una transición de 200 ms al quedar `idle`, igual que la web.
 *
 * @param onRefresh acción asíncrona que se ejecuta al soltar superado el umbral.
 * @param threshold distancia (dp) para disparar el refresh.
 */
@Composable
fun ReEndPullToRefresh(
    onRefresh: suspend () -> Unit,
    modifier: Modifier = Modifier,
    threshold: Dp = 60.dp,
    refreshingLabel: String = "SYNCING...",
    completeLabel: String = "UPDATED",
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val haptics = LocalReEndHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val phase = remember { mutableStateOf(ReEndPullToRefreshPhase.Idle) }
    val distance = remember { mutableStateOf(0f) }
    val thresholdFired = remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    val thresholdPx = with(density) { threshold.toPx() }
    val maxPullPx = with(density) { PullMaxDistance.toPx() }

    val currentOnRefresh = rememberUpdatedState(onRefresh)

    // Al soltar: dispara el refresh si se cruzó el umbral; si no, vuelve a idle.
    val release: () -> Unit = {
        if (phase.value == ReEndPullToRefreshPhase.Threshold) {
            // navigator.vibrate(20) en la web.
            haptics?.confirm()
            thresholdFired.value = false
            phase.value = ReEndPullToRefreshPhase.Refreshing
            distance.value = thresholdPx
            scope.launch {
                try {
                    currentOnRefresh.value()
                    phase.value = ReEndPullToRefreshPhase.Complete
                    // La web siempre mantiene "UPDATED" 1000 ms, también con reduced motion.
                    delay(CompleteHoldMillis)
                    phase.value = ReEndPullToRefreshPhase.Idle
                    distance.value = 0f
                } catch (t: Throwable) {
                    phase.value = ReEndPullToRefreshPhase.Idle
                    distance.value = 0f
                }
            }
        } else {
            thresholdFired.value = false
            phase.value = ReEndPullToRefreshPhase.Idle
            distance.value = 0f
        }
    }
    val currentRelease = rememberUpdatedState(release)

    // Acumula (o reduce) la distancia de arrastre y actualiza la fase.
    val onPull: (Float) -> Unit = { delta ->
        val next = (distance.value + delta).coerceIn(0f, maxPullPx)
        distance.value = next
        if (next >= thresholdPx) {
            if (!thresholdFired.value) {
                // navigator.vibrate(10) al cruzar el umbral.
                thresholdFired.value = true
                haptics?.selection()
            }
            phase.value = ReEndPullToRefreshPhase.Threshold
        } else if (next > 0f) {
            phase.value = ReEndPullToRefreshPhase.Pulling
        } else {
            thresholdFired.value = false
            phase.value = ReEndPullToRefreshPhase.Idle
        }
    }

    val canPull = {
        enabled &&
            phase.value != ReEndPullToRefreshPhase.Refreshing &&
            phase.value != ReEndPullToRefreshPhase.Complete
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (!canPull() || source != NestedScrollSource.UserInput) return Offset.Zero
            // Al invertir el gesto (dedo hacia arriba) se reduce el arrastre acumulado
            // antes de permitir que el contenido vuelva a hacer scroll.
            if (available.y < 0f && distance.value > 0f) {
                val consumed = minOf(-available.y, distance.value)
                onPull(-consumed)
                return Offset(0f, -consumed)
            }
            return Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (!canPull() || source != NestedScrollSource.UserInput) return Offset.Zero
            // En el tope, el arrastre hacia abajo (delta positivo) queda sin consumir y
            // alimenta el indicador. Es el mismo signo que usa Material3 PullToRefresh.
            if (available.y > 0f) {
                onPull(available.y)
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }
    }

    val isActive = phase.value == ReEndPullToRefreshPhase.Refreshing ||
        phase.value == ReEndPullToRefreshPhase.Complete
    val progress = pullProgress(distance.value, thresholdPx)
    val targetOpacity = if (isActive) 1f else progress
    val targetY = if (isActive) 0f else distance.value - thresholdPx
    val diamondRotation = if (isActive) 0f else progress * 45f

    // La web solo anima transform/opacity (0.2s ease) al volver a idle; durante el
    // arrastre los valores se aplican de forma inmediata.
    val idle = phase.value == ReEndPullToRefreshPhase.Idle
    val indicatorOpacity by animateFloatAsState(
        targetValue = targetOpacity,
        // La web usa `transition: … 0.2s ease`, es decir CSS `ease` explícito.
        animationSpec = if (idle) tween<Float>(IndicatorFadeMillis, easing = ReEndEasing.cssEase) else snap<Float>(),
        label = "ptr-opacity",
    )
    val indicatorY by animateFloatAsState(
        targetValue = targetY,
        animationSpec = if (idle) tween<Float>(IndicatorFadeMillis, easing = ReEndEasing.cssEase) else snap<Float>(),
        label = "ptr-y",
    )

    // `.animate-rotate` = rotate 1s linear infinite (catalog `rotate`).
    val spin = reEndInfiniteFloat(
        spec = ReEndMotionSpecs.loopSpec(ReEndKeyframe.Rotate),
        initialValue = 0f,
        targetValue = 360f,
        label = "ptr-spin",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .nestedScroll(connection)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        // Espera a que haya al menos un dedo en pantalla.
                        do {
                            val down = awaitPointerEvent()
                        } while (down.changes.none { it.pressed })
                        // Espera a que todos los dedos se levanten.
                        do {
                            val up = awaitPointerEvent()
                        } while (up.changes.any { it.pressed })
                        currentRelease.value()
                    }
                }
            },
    ) {
        // Contenido desplazable.
        Box(Modifier.fillMaxSize().verticalScroll(scrollState)) { content() }

        // Indicador superpuesto en la parte superior.
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = indicatorY
                    alpha = indicatorOpacity
                }
                .semantics {
                    if (isActive) {
                        contentDescription =
                            if (phase.value == ReEndPullToRefreshPhase.Refreshing) "Refreshing" else "Updated"
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (phase.value) {
                ReEndPullToRefreshPhase.Refreshing ->
                    DiamondOutline(
                        topColor = colors.primary,
                        color = colors.primary.copy(alpha = 0.5f),
                        rotation = 0f,
                        sweep = if (reduceMotion) null else spin,
                    )
                ReEndPullToRefreshPhase.Complete ->
                    Text(
                        text = "✓",
                        style = TextStyle(fontSize = 16.sp),
                        color = colors.primary,
                    )
                else ->
                    DiamondOutline(
                        topColor = colors.primary.copy(alpha = 0.55f),
                        color = colors.primary.copy(alpha = 0.55f),
                        rotation = diamondRotation,
                    )
            }
            if (isActive) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (phase.value == ReEndPullToRefreshPhase.Refreshing) {
                        refreshingLabel.uppercase()
                    } else {
                        completeLabel.uppercase()
                    },
                    style = TextStyle(
                        fontFamily = Orbitron,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.1.em,
                    ),
                    color = colors.mutedForeground,
                )
            }
        }
    }
}

/**
 * Contorno de diamante (rombo) de 24 dp, con rotación configurable.
 * En la fase de refresh solo el lado superior usa [topColor] (borde `border-t-primary`
 * sobre `border-primary/30`); el resto usa [color].
 */
@Composable
private fun DiamondOutline(
    topColor: Color,
    color: Color,
    rotation: Float,
    sweep: Float? = null,
) {
    Spacer(
        Modifier
            .size(24.dp)
            .graphicsLayer {
                rotationZ = rotation
                clip = false
            }
            .drawBehind {
                val w = size.width
                val h = size.height
                val top = Offset(w / 2f, 0f)
                val right = Offset(w, h / 2f)
                val bottom = Offset(w / 2f, h)
                val left = Offset(0f, h / 2f)
                val stroke = 2.dp.toPx()
                // Contorno completo: el diamante se mantiene como diamante.
                val diamond = Path().apply {
                    moveTo(top.x, top.y)
                    lineTo(right.x, right.y)
                    lineTo(bottom.x, bottom.y)
                    lineTo(left.x, left.y)
                    close()
                }
                drawPath(
                    path = diamond,
                    color = color,
                    style = Stroke(
                        width = stroke,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Miter,
                    ),
                )
                // Segmento brillante que recorre el contorno durante refresh.
                // No rotamos la forma completa: a 45° se veía como un rectángulo.
                if (sweep != null) {
                    val edges = arrayOf(
                        top to right,
                        right to bottom,
                        bottom to left,
                        left to top,
                    )
                    val index = (((sweep % 360f) + 360f) % 360f / 90f).toInt() % edges.size
                    val (start, end) = edges[index]
                    drawLine(
                        color = topColor,
                        start = start,
                        end = end,
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                } else if (topColor != color) {
                    drawLine(
                        color = topColor,
                        start = top,
                        end = right,
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            },
    )
}
