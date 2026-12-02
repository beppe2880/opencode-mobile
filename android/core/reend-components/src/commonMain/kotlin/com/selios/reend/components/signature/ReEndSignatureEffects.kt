package com.selios.reend.components.signature

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndKeyframe
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndInfiniteFloat
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/* ──────────────────────────────────────────────────────────────────────────
 * ReEndGlitchText — portado de `glitch-text.tsx`
 * ────────────────────────────────────────────────────────────────────────── */

enum class ReEndGlitchIntensity { Low, Medium, High }

private data class GlitchConfig(
    val offsetDp: Dp,
    val durationMs: Int,
    val intervalMs: Int,
    /** Coordenadas de la banda superior: `inset(top% 0 bottom% 0)`. */
    val topClipFrom: Float,
    val topClipTo: Float,
    /** Coordenadas de la banda inferior. */
    val bottomClipFrom: Float,
    val bottomClipTo: Float,
)

private fun glitchConfig(intensity: ReEndGlitchIntensity): GlitchConfig = when (intensity) {
    // low: inset(15% 0 70% 0) / inset(65% 0 15% 0)
    ReEndGlitchIntensity.Low -> GlitchConfig(1.dp, 6000, 4000, 0.15f, 0.30f, 0.65f, 0.85f)
    // medium: inset(20% 0 50% 0) / inset(50% 0 20% 0)
    ReEndGlitchIntensity.Medium -> GlitchConfig(2.dp, 3000, 2500, 0.20f, 0.50f, 0.50f, 0.80f)
    // high: inset(10% 0 60% 0) / inset(55% 0 10% 0)
    ReEndGlitchIntensity.High -> GlitchConfig(4.dp, 1200, 1200, 0.10f, 0.40f, 0.55f, 0.90f)
}

/**
 * Desplazamiento de los keyframes `glitch` (translate en px):
 * 0/90/100% → (0,0), 92% → (-2,1), 94% → (2,-1), 96% → (-1,-1), 98% → (1,1).
 */
private fun glitchJitter(phase: Float, px: Float): Offset {
    val f = ((phase % 1f) + 1f) % 1f
    val frames = floatArrayOf(0f, 0.90f, 0.92f, 0.94f, 0.96f, 0.98f, 1f)
    val xs = floatArrayOf(0f, 0f, -2f, 2f, -1f, 1f, 0f)
    val ys = floatArrayOf(0f, 0f, 1f, -1f, -1f, 1f, 0f)
    for (i in 1 until frames.size) {
        if (f <= frames[i]) {
            val span = (frames[i] - frames[i - 1]).coerceAtLeast(0.000001f)
            val t = (f - frames[i - 1]) / span
            return Offset(
                x = (xs[i - 1] + (xs[i] - xs[i - 1]) * t) * px,
                y = (ys[i - 1] + (ys[i] - ys[i - 1]) * t) * px,
            )
        }
    }
    return Offset.Zero
}

/**
 * Texto con efecto glitch RGB-split (Orbitron). Las capas cian/roja son decorativas
 * y quedan ocultas del lector de pantalla.
 *
 * Ambas capas están siempre presentes (como en la web); [continuous] solo controla si el
 * temblor se dispara en ráfagas periódicas o de forma permanente. La capa roja lleva el
 * retardo de animación de 0.1 s de la referencia.
 *
 * @param text contenido a renderizar.
 * @param intensity intensidad del desplazamiento (Low/Medium/High).
 * @param continuous si es `true`, el glitch se dispara en ráfagas periódicas;
 *   si es `false`, el desfase se mantiene siempre visible.
 * @param continuousIntervalMillis intervalo entre ráfagas (0 → usa el de la intensidad).
 */
@Composable
fun ReEndGlitchText(
    text: String,
    modifier: Modifier = Modifier,
    intensity: ReEndGlitchIntensity = ReEndGlitchIntensity.Medium,
    continuous: Boolean = false,
    continuousIntervalMillis: Int = 0,
    // La web no impone tipografía ni color: hereda del contexto (`currentColor`).
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val cfg = glitchConfig(intensity)
    val interval = if (continuousIntervalMillis > 0) continuousIntervalMillis else cfg.intervalMs

    // `animate-glitch` está siempre activo cuando `continuous = false`.
    // En modo continuo se replica el setInterval + setTimeout de la web: el
    // primer golpe llega tras `interval` y cada timeout apaga la ráfaga.
    var glitching by remember { mutableStateOf(true) }
    LaunchedEffect(continuous, interval, cfg.durationMs, reduceMotion) {
        if (!continuous) {
            glitching = true
            return@LaunchedEffect
        }
        glitching = false
        if (reduceMotion) return@LaunchedEffect
        coroutineScope {
            while (true) {
                delay(interval.toLong())
                glitching = true
                launch {
                    delay(cfg.durationMs.toLong())
                    glitching = false
                }
            }
        }
    }

    // `glitch` del catálogo (lineal, 3 s por defecto; intensidad ajustable).
    val phase = reEndInfiniteFloat(
        spec = ReEndMotionSpecs.loopSpec(
            ReEndKeyframe.Glitch,
            durationMillis = cfg.durationMs,
        ),
        initialValue = 0f,
        targetValue = 1f,
        label = "glitch-phase",
        reduceMotion = reduceMotion,
    )

    val density = LocalDensity.current
    val offsetPx = with(density) { cfg.offsetDp.toPx() }
    val jitterUnit = with(density) { 1.dp.toPx() }
    val jitterActive = glitching && !reduceMotion

    // La capa roja tiene `animation-delay: 0.1s`.
    val redPhase = phase - (100f / cfg.durationMs)

    val cyanJitter = if (jitterActive) glitchJitter(phase, jitterUnit) else Offset.Zero
    val redJitter = if (jitterActive) glitchJitter(redPhase, jitterUnit) else Offset.Zero

    // El RGB split base (±offset) se conserva siempre y el jitter de los
    // keyframes se suma encima. Así el efecto sigue siendo legible aunque el
    // `animation` de CSS sustituya el `transform` inline en la web.
    val cyanBaseX = -offsetPx
    val redBaseX = offsetPx

    val inheritedColor = LocalContentColor.current
    val baseColor = if (color == Color.Unspecified) inheritedColor else color

    Box(modifier) {
        // Las capas decorativas van debajo del texto visible (web: texto z-10).
        Text(
            text = text,
            style = style,
            color = colors.cyan.copy(alpha = 0.7f),
            modifier = Modifier
                .clearAndSetSemantics {}
                .graphicsLayer {
                    translationX = cyanBaseX + cyanJitter.x
                    translationY = cyanJitter.y
                }
                .clipBand(cfg.topClipFrom, cfg.topClipTo),
        )
        Text(
            text = text,
            style = style,
            color = colors.red.copy(alpha = 0.7f),
            modifier = Modifier
                .clearAndSetSemantics {}
                .graphicsLayer {
                    translationX = redBaseX + redJitter.x
                    translationY = redJitter.y
                }
                .clipBand(cfg.bottomClipFrom, cfg.bottomClipTo),
        )
        Text(text = text, style = style, color = baseColor)
    }
}

/** Recorta el contenido a una banda horizontal (equivalente al `clip-path: inset(...)`). */
private fun Modifier.clipBand(topFraction: Float, bottomFraction: Float): Modifier = drawWithContent {
    clipRect(
        top = size.height * topFraction,
        bottom = size.height * bottomFraction,
    ) {
        this@drawWithContent.drawContent()
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * ReEndDiamondLoader — portado de `diamond-loader.tsx`
 * ────────────────────────────────────────────────────────────────────────── */

enum class ReEndDiamondLoaderSize { Sm, Md, Lg }

private fun diamondLoaderSize(size: ReEndDiamondLoaderSize): Dp = when (size) {
    ReEndDiamondLoaderSize.Sm -> 16.dp
    ReEndDiamondLoaderSize.Md -> 28.dp
    ReEndDiamondLoaderSize.Lg -> 44.dp
}

/**
 * Loader de tres anillos-diamante concéntricos rotando a distintas velocidades.
 * Decorativo: se ignora por el lector de pantalla.
 */
@Composable
fun ReEndDiamondLoader(
    modifier: Modifier = Modifier,
    size: ReEndDiamondLoaderSize = ReEndDiamondLoaderSize.Md,
    label: String? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val s = diamondLoaderSize(size)
    val spinning = !reduceMotion

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.size(s * 2).clearAndSetSemantics {}) {
            ReEndDiamondRing(durationMillis = 1200, reverse = false, spinning = spinning, scale = 1f, alpha = 1f, color = colors.primary)
            ReEndDiamondRing(durationMillis = 1600, reverse = true, spinning = spinning, scale = 0.75f, alpha = 0.75f, color = colors.primary)
            ReEndDiamondRing(durationMillis = 2000, reverse = false, spinning = spinning, scale = 0.5f, alpha = 0.5f, color = colors.primary)
        }
        if (label != null) {
            Text(
                text = label.uppercase(),
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.15.em),
                color = colors.mutedForeground,
            )
        }
    }
}

@Composable
private fun ReEndDiamondRing(
    durationMillis: Int,
    reverse: Boolean,
    spinning: Boolean,
    scale: Float,
    alpha: Float,
    color: Color,
) {
    // `animation-direction: reverse` de CSS recorre los keyframes al revés de forma
    // continua (360° → 0°), no un ping-pong ida y vuelta.
    val rotation = reEndInfiniteFloat(
        // `rotate`/`diamond-spin` del catálogo (lineal, Restart).
        spec = ReEndMotionSpecs.loopSpec(
            ReEndKeyframe.Rotate,
            durationMillis = durationMillis,
        ),
        initialValue = 0f,
        targetValue = if (reverse) -360f else 360f,
        label = "diamond-ring",
        reduceMotion = !spinning,
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .border(2.dp, color)
            .graphicsLayer {
                rotationZ = 45f + if (spinning) rotation else 0f
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            },
    )
}

/* ──────────────────────────────────────────────────────────────────────────
 * ReEndDataStream — portado de `data-stream.tsx`
 * ────────────────────────────────────────────────────────────────────────── */

enum class ReEndDataStreamColorMode { Mono, Classified, Transmission }
enum class ReEndDataStreamMessageType { System, Data, Warning, Classified }

data class ReEndDataStreamMessage(
    val text: String,
    val type: ReEndDataStreamMessageType? = null,
) {
    companion object {
        val Defaults: List<ReEndDataStreamMessage> = listOf(
            ReEndDataStreamMessage("[SYS] Initializing ENDFIELD protocol..."),
            ReEndDataStreamMessage("[NET] Connection established — latency: 12ms"),
            ReEndDataStreamMessage("[SEC] Authentication verified ◆ Level: ALPHA"),
            ReEndDataStreamMessage("[DAT] Loading design tokens: 94 variables mapped"),
            ReEndDataStreamMessage("[GPU] Render pipeline: Optimized (60fps locked)"),
            ReEndDataStreamMessage("[SYS] Component registry: 70 modules online"),
            ReEndDataStreamMessage("[NET] Sync complete — all nodes operational"),
            ReEndDataStreamMessage("[DAT] Color system: HSL-based, 9 neutrals, 9 accents"),
            ReEndDataStreamMessage("[SEC] Encryption: AES-256 ◆ Status: ACTIVE"),
            ReEndDataStreamMessage("[SYS] ENDFIELD DESIGN SYSTEM v2.0 ◆ READY"),
        )
    }
}

internal fun dataStreamIntervalMs(speed: Int): Int = when (speed) {
    1 -> 2000
    2 -> 1500
    3 -> 1000
    4 -> 600
    5 -> 300
    else -> 1000
}

internal fun resolveDataStreamColor(
    message: ReEndDataStreamMessage,
    override: ReEndDataStreamColorMode?,
    colors: ReEndColors,
): Color {
    if (override != null) {
        return when (override) {
            ReEndDataStreamColorMode.Mono -> colors.mutedForeground
            ReEndDataStreamColorMode.Classified -> colors.primary
            ReEndDataStreamColorMode.Transmission -> colors.cyan
        }
    }
    if (message.type != null) {
        return when (message.type) {
            ReEndDataStreamMessageType.System -> colors.mutedForeground
            ReEndDataStreamMessageType.Data -> colors.cyan
            ReEndDataStreamMessageType.Warning -> colors.orange
            ReEndDataStreamMessageType.Classified -> colors.primary
        }
    }
    return when {
        message.text.contains("[SEC]") -> colors.green
        message.text.contains("[NET]") -> colors.blue
        message.text.contains("[DAT]") -> colors.cyan
        message.text.contains("[GPU]") -> colors.purple
        else -> colors.mutedForeground
    }
}

/**
 * Ticker de mensajes estilo terminal ("LIVE FEED"). Añade una línea cada
 * [speed]-intervalo y conserva las últimas 8, con cursor parpadeante (`cursorBlink`
 * 1 s step-end) y entrada de cada línea (opacity 0→1, x -10→0).
 */
@Composable
fun ReEndDataStream(
    modifier: Modifier = Modifier,
    messages: List<ReEndDataStreamMessage> = ReEndDataStreamMessage.Defaults,
    speed: Int = 3,
    messageType: ReEndDataStreamColorMode? = null,
    /** Keeps cycling the messages forever; command surfaces pass false so an idle panel is static. */
    loop: Boolean = true,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val intervalMs = dataStreamIntervalMs(speed)

    // La web mantiene las líneas ya mostradas cuando cambian `messages`/`speed`;
    // solo reinicia el índice del intervalo. Por eso el estado no se keya por mensajes.
    var lines by remember { mutableStateOf(emptyList<Pair<Long, ReEndDataStreamMessage>>()) }
    var nextLineId by remember { mutableStateOf(0L) }
    // A finite pass stops the chrome animations once every message has been shown, so an
    // idle command panel does not keep drawing frames.
    var streaming by remember { mutableStateOf(false) }

    LaunchedEffect(messages, intervalMs, loop) {
        if (messages.isEmpty()) return@LaunchedEffect
        streaming = true
        var i = 0
        while (loop || i < messages.size) {
            delay(intervalMs.toLong())
            lines = (lines + (nextLineId++ to messages[i % messages.size])).takeLast(8)
            i++
        }
        streaming = false
    }

    val animateChrome = streaming && !reduceMotion

    // Cursor and live dot: timers toggling their alpha, not animation clocks. They only run
    // while lines are still arriving, so an idle panel draws nothing.
    var blink by remember { mutableStateOf(true) }
    var pulse by remember { mutableStateOf(true) }
    LaunchedEffect(animateChrome) {
        if (!animateChrome) {
            blink = true
            pulse = true
            return@LaunchedEffect
        }
        var tick = 0
        while (true) {
            delay(500)
            blink = !blink
            if (++tick % 2 == 0) pulse = !pulse
        }
    }
    val cursorAlpha = if (blink) 1f else 0f
    val pulseAlpha = if (pulse) 1f else 0.5f

    // `text-xs` = 12 px / 16 px.
    val monoLine = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, lineHeight = 16.sp)
    val scrollState = rememberScrollState()
    LaunchedEffect(lines) {
        // Primer frame: compone+mide la línea nueva. Segundo: maxValue ya es el real.
        withFrameNanos { }
        withFrameNanos { }
        scrollState.scrollTo(scrollState.maxValue)
    }

    Column(
        modifier = modifier
            // `clip-corner` (no `clip-corner-sm`) = corte de 12 dp.
            .clip(ReEndClipCornerShape(12.dp))
            .border(1.dp, colors.border)
            .background(colors.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface0)
                .drawBehind {
                    drawLine(colors.border, Offset(0f, size.height - 0.5.dp.toPx()), Offset(size.width, size.height - 0.5.dp.toPx()), 1.dp.toPx())
                }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReEndTerminalIcon(color = colors.primary)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "LIVE FEED",
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    letterSpacing = 0.1.em,
                ),
                color = colors.mutedForeground,
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(6.dp)
                    .graphicsLayer {
                        rotationZ = 45f
                        alpha = if (reduceMotion) 1f else pulseAlpha
                    }
                    .background(colors.green)
                    .clearAndSetSemantics {},
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "ACTIVE",
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                color = colors.green,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(192.dp)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            lines.forEach { (id, msg) ->
                key(id) {
                    StreamLine(
                        message = msg,
                        color = resolveDataStreamColor(msg, messageType, colors),
                        style = monoLine,
                        instant = reduceMotion,
                    )
                }
            }
            Box(
                Modifier
                    .width(8.dp)
                    .height(16.dp)
                    .background(colors.primary)
                    .graphicsLayer { alpha = cursorAlpha }
                    .clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun StreamLine(
    message: ReEndDataStreamMessage,
    color: Color,
    style: TextStyle,
    instant: Boolean,
) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val progress by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = ReEndMotionSpecs.transition<Float>(
            reduceMotion = instant,
            durationMillis = ReEndDuration.normal,
            easing = ReEndEasing.default,
        ),
        label = "stream-line-in",
    )
    Text(
        text = message.text,
        style = style,
        color = color,
        modifier = Modifier.graphicsLayer {
            alpha = progress
            translationX = -10.dp.toPx() * (1f - progress)
        },
    )
}

/* ──────────────────────────────────────────────────────────────────────────
 * ReEndScanDivider — portado de `scan-divider.tsx`
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Divisor (`py-2`, `gap-4`) con líneas de gradiente a ambos lados y etiqueta opcional
 * entre dos diamantes de 6 px separados 8 dp.
 */
@Composable
fun ReEndScanDivider(
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val colors = ReEndTheme.colors
    val line = colors.primary.copy(alpha = 0.3f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReEndScanLine(line, Modifier.weight(1f))
        if (label != null) {
            Spacer(Modifier.width(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "◆",
                    style = TextStyle(fontSize = 6.sp),
                    color = colors.primary.copy(alpha = 0.6f),
                )
                Text(
                    text = label.uppercase(),
                    style = TextStyle(
                        fontFamily = Orbitron,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.em,
                    ),
                    color = colors.primary.copy(alpha = 0.6f),
                )
                Text(
                    text = "◆",
                    style = TextStyle(fontSize = 6.sp),
                    color = colors.primary.copy(alpha = 0.6f),
                )
            }
            Spacer(Modifier.width(16.dp))
        } else {
            // `gap-4` también separa las dos líneas cuando no hay etiqueta.
            Spacer(Modifier.width(16.dp))
        }
        ReEndScanLine(line, Modifier.weight(1f))
    }
}

@Composable
private fun ReEndScanLine(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .drawBehind {
                drawRect(Brush.horizontalGradient(listOf(Color.Transparent, color, Color.Transparent)))
            }
            .clearAndSetSemantics {},
    )
}
