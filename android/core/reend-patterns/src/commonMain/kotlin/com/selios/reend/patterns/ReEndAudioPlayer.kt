package com.selios.reend.patterns

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndIcon
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import kotlin.math.roundToInt

// ─── Modelo ──────────────────────────────────────────────────────────────────

/** Metadatos de la pista. La reproducción real la aporta el host. */
@Immutable
data class ReEndAudioTrack(
    val title: String,
    val subtitle: String? = null,
    val durationMs: Long = 0L,
)

/** Acción de búsqueda usada por el teclado del progreso. */
internal enum class ReEndAudioSeekAction { Rewind, Forward, Start, End }

/** Paso de búsqueda por teclado (`←`/`→`). */
internal const val ReEndAudioStepMs = 5_000L

/** Paso de volumen por teclado (`←`/`→`), 5 %. */
internal const val ReEndAudioVolumeStep = 0.05f

// ─── Lógica pura (testable) ──────────────────────────────────────────────────

/**
 * Formatea milisegundos como `mm:ss`, o `h:mm:ss` a partir de una hora.
 *
 * Los valores negativos se recortan a cero. Los minutos/segundos siempre llevan dos
 * dígitos para que la etiqueta no baile al actualizar el tiempo.
 */
internal fun reEndFormatAudioTime(milliseconds: Long): String {
    val totalSeconds = milliseconds.coerceAtLeast(0L) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    val mm = minutes.toString().padStart(2, '0')
    val ss = seconds.toString().padStart(2, '0')
    return if (hours > 0L) "$hours:$mm:$ss" else "$mm:$ss"
}

/** Etiqueta `actual / total` del reproductor. */
internal fun reEndAudioProgressLabel(positionMs: Long, durationMs: Long): String =
    "${reEndFormatAudioTime(positionMs)} / ${reEndFormatAudioTime(durationMs)}"

/** Fracción 0..1 para pintar el progreso; duración no positiva devuelve `0f`. */
internal fun reEndAudioFraction(positionMs: Long, durationMs: Long): Float {
    if (durationMs <= 0L) return 0f
    return (positionMs.toDouble() / durationMs.toDouble()).toFloat().coerceIn(0f, 1f)
}

/** Convierte una fracción 0..1 en posición, recortada a la duración. */
internal fun reEndAudioSeekTo(fraction: Float, durationMs: Long): Long {
    if (durationMs <= 0L) return 0L
    return (fraction.coerceIn(0f, 1f) * durationMs.toDouble()).toLong().coerceIn(0L, durationMs)
}

/** Suma [deltaMs] a la posición sin salir de `0..durationMs`. */
internal fun reEndAudioSeekBy(positionMs: Long, durationMs: Long, deltaMs: Long): Long {
    if (durationMs <= 0L) return 0L
    return (positionMs + deltaMs).coerceIn(0L, durationMs)
}

/** Resuelve el salto de teclado (`←`/`→` = ±5 s, `Home`/`End` = extremos). */
internal fun reEndAudioSeekForAction(
    positionMs: Long,
    durationMs: Long,
    action: ReEndAudioSeekAction,
): Long = when (action) {
    ReEndAudioSeekAction.Rewind -> reEndAudioSeekBy(positionMs, durationMs, -ReEndAudioStepMs)
    ReEndAudioSeekAction.Forward -> reEndAudioSeekBy(positionMs, durationMs, ReEndAudioStepMs)
    ReEndAudioSeekAction.Start -> 0L
    ReEndAudioSeekAction.End -> durationMs.coerceAtLeast(0L)
}

/** Recorta el volumen a `0..1`; `NaN` se considera 0. */
internal fun reEndAudioClampVolume(volume: Float): Float =
    if (volume.isNaN()) 0f else volume.coerceIn(0f, 1f)

/** Volumen como porcentaje entero (`0..100`). */
internal fun reEndAudioVolumePercent(volume: Float): Int =
    (reEndAudioClampVolume(volume) * 100f).roundToInt()

/** Etiqueta accesible del volumen (`70%`). */
internal fun reEndAudioVolumeLabel(volume: Float): String =
    "${reEndAudioVolumePercent(volume)}%"

/** Suma [delta] al volumen sin salir de `0..1`. */
internal fun reEndAudioVolumeBy(volume: Float, delta: Float): Float =
    reEndAudioClampVolume(reEndAudioClampVolume(volume) + delta)

// ─── Componente ──────────────────────────────────────────────────────────────

/**
 * Reproductor de audio inline portado de `PatternsSection` (`#audio-player`).
 *
 * El componente es **controlado**: el host (ExoPlayer/MediaPlayer, un servicio o un
 * `StateFlow`) posee [isPlaying] y [positionMs], y actualiza el estado desde
 * [onPlayPause] y [onSeek]. El slot [audioSlot] permite colocar el motor o una
 * visualización del host dentro del reproductor sin acoplar el design system a un
 * SDK de media.
 *
 * ## Interacción
 *
 * - Botón diamante de 36 dp (área táctil 48 dp) con `Play`/`Pause` dinámico.
 * - Barra de progreso de 4 dp con click y arrastre para buscar; teclado `←`/`→`
 *   ±5 s y `Home`/`End` para los extremos.
 * - Se anuncia como `Slider` con `progressBarRangeInfo`, `setProgress` y descripción
 *   de estado “actual de total”.
 *
 * ## Tokens y movimiento
 *
 * Superficies y textos salen de [ReEndTheme]. El escalado hover/press del botón se
 * desactiva con [ReEndTheme.reduceMotion]. No hay autoplay: el host decide cuándo
 * empieza la reproducción y debe respetar el audio focus de Android.
 *
 * @param track título, subtítulo y duración por defecto.
 * @param isPlaying estado de reproducción.
 * @param positionMs posición actual en milisegundos.
 * @param onPlayPause alterna reproducción/pausa.
 * @param onSeek búsqueda absoluta en milisegundos.
 * @param durationMs duración efectiva; si es `<= 0` se usa [ReEndAudioTrack.durationMs].
 * @param audioSlot slot opcional para el motor/visualización del host.
 * @param leading slot opcional para el arte; por defecto un cuadrado con `◆`.
 * @param volume volumen actual `0..1` (se recorta).
 * @param onVolumeChange callback de volumen; al pasarlo se muestra el control de
 *   48×4 dp de la web (`Volume2` + barra).
 * @param volumeLabel etiqueta accesible del control de volumen.
 * @param showVolume fuerza/oculta el control; por defecto aparece si hay callback.
 */
@Composable
fun ReEndAudioPlayer(
    modifier: Modifier = Modifier,
    track: ReEndAudioTrack,
    isPlaying: Boolean,
    positionMs: Long,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    durationMs: Long = track.durationMs,
    audioSlot: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    volume: Float = 1f,
    onVolumeChange: ((Float) -> Unit)? = null,
    volumeLabel: String = "Volume",
    showVolume: Boolean = onVolumeChange != null,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    val effectiveDuration = if (durationMs > 0L) durationMs else track.durationMs
    val safePosition = positionMs.coerceIn(0L, effectiveDuration.coerceAtLeast(0L))

    Column(
        modifier = modifier
            .widthIn(max = 512.dp)
            .fillMaxWidth()
            .background(colors.surface1)
            .border(1.dp, colors.border)
            .padding(ReEndSpace.s4),
        verticalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(colors.surface3)
                        .border(1.dp, colors.border),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "◆",
                        style = TextStyle(
                            fontFamily = Orbitron,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        ),
                        color = colors.primary,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = TextStyle(
                        fontFamily = Orbitron,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.05f.em,
                    ),
                    color = colors.foreground,
                )
                if (!track.subtitle.isNullOrBlank()) {
                    Text(
                        text = track.subtitle,
                        style = typography.caption,
                        color = colors.mutedForeground,
                    )
                }
            }
        }

        if (audioSlot != null) {
            Box(modifier = Modifier.fillMaxWidth()) {
                audioSlot()
            }
        }

        ReEndAudioProgress(
            positionMs = safePosition,
            durationMs = effectiveDuration,
            onSeek = onSeek,
        )

        // Fila de transporte de la web: play · progreso + tiempo · volumen.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReEndAudioPlayButton(
                isPlaying = isPlaying,
                onClick = onPlayPause,
            )

            Spacer(Modifier.widthIn(min = ReEndSpace.s3))

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
            ) {
                ReEndAudioProgress(
                    modifier = Modifier.weight(1f),
                    positionMs = safePosition,
                    durationMs = effectiveDuration,
                    onSeek = onSeek,
                )
                Text(
                    text = reEndAudioProgressLabel(
                        safePosition,
                        effectiveDuration.coerceAtLeast(0L),
                    ),
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    ),
                    color = colors.mutedForeground,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            if (showVolume && onVolumeChange != null) {
                Spacer(Modifier.widthIn(min = ReEndSpace.s3))
                ReEndAudioVolumeControl(
                    volume = volume,
                    label = volumeLabel,
                    onVolumeChange = onVolumeChange,
                )
            }
        }
    }
}

@Composable
private fun ReEndAudioProgress(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val fraction = reEndAudioFraction(positionMs, durationMs)
    val enabled = durationMs > 0L
    val label = reEndAudioProgressLabel(positionMs, durationMs.coerceAtLeast(0L))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .reEndFocusVisible(
                interactionSource = interaction,
                enabled = enabled,
                shape = RoundedCornerShape(0.dp),
                color = colors.primary,
                inset = true,
            )
            .focusable(interactionSource = interaction, enabled = enabled)
            .onPreviewKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }
                val action = when (event.key) {
                    Key.DirectionLeft -> ReEndAudioSeekAction.Rewind
                    Key.DirectionRight -> ReEndAudioSeekAction.Forward
                    Key.MoveHome -> ReEndAudioSeekAction.Start
                    Key.MoveEnd -> ReEndAudioSeekAction.End
                    else -> return@onPreviewKeyEvent false
                }
                onSeek(reEndAudioSeekForAction(positionMs, durationMs, action))
                true
            }
            .pointerInput(durationMs) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (size.width <= 0) return@awaitEachGesture
                    fun seekAt(x: Float) {
                        onSeek(reEndAudioSeekTo((x / size.width.toFloat()).coerceIn(0f, 1f), durationMs))
                    }
                    seekAt(down.position.x)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        seekAt(change.position.x)
                        change.consume()
                    }
                }
            }
            .semantics {
                contentDescription = "Seek"
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f, 0)
                stateDescription = label
                if (enabled) {
                    setProgress { target ->
                        onSeek(reEndAudioSeekTo(target, durationMs))
                        true
                    }
                }
            }
            .reEndHandCursor(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(colors.surface3),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(colors.primary),
            )
        }
    }
}

@Composable
private fun ReEndAudioVolumeControl(
    volume: Float,
    label: String,
    onVolumeChange: (Float) -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val safeVolume = reEndAudioClampVolume(volume)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s1),
    ) {
        Icon(
            imageVector = ReEndIcons.Volume2,
            contentDescription = null,
            tint = colors.mutedForeground,
            modifier = Modifier.size(14.dp),
        )
        Box(
            modifier = Modifier
                .width(48.dp)
                .heightIn(min = 44.dp)
                .reEndFocusVisible(
                    interactionSource = interaction,
                    shape = RoundedCornerShape(0.dp),
                    color = colors.primary,
                    inset = true,
                )
                .focusable(interactionSource = interaction)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val next = when (event.key) {
                        Key.DirectionLeft -> reEndAudioVolumeBy(safeVolume, -ReEndAudioVolumeStep)
                        Key.DirectionRight -> reEndAudioVolumeBy(safeVolume, ReEndAudioVolumeStep)
                        Key.MoveHome -> 0f
                        Key.MoveEnd -> 1f
                        else -> return@onPreviewKeyEvent false
                    }
                    onVolumeChange(next)
                    true
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (size.width <= 0) return@awaitEachGesture
                        fun updateAt(x: Float) {
                            onVolumeChange(
                                reEndAudioClampVolume(x / size.width.toFloat()),
                            )
                        }
                        updateAt(down.position.x)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            updateAt(change.position.x)
                            change.consume()
                        }
                    }
                }
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(safeVolume, 0f..1f, 0)
                    stateDescription = reEndAudioVolumeLabel(safeVolume)
                    setProgress { target ->
                        onVolumeChange(reEndAudioClampVolume(target))
                        true
                    }
                }
                .reEndHandCursor(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(4.dp)
                    .background(colors.surface3),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(safeVolume)
                        .background(colors.primary),
                )
            }
        }
    }
}

@Composable
private fun ReEndAudioPlayButton(isPlaying: Boolean, onClick: () -> Unit) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            reduceMotion -> 1f
            pressed -> 0.97f
            hovered -> 1.05f
            else -> 1f
        },
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = if (reduceMotion) 0 else ReEndDuration.fast,
            easing = ReEndEasing.default,
        ),
        label = "audioPlayScale",
    )
    val actionLabel = if (isPlaying) "Pause" else "Play"

    Box(
        modifier = Modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .reEndFocusVisible(
                    interactionSource = interaction,
                    shape = ReEndPatternDiamondShape,
                    color = colors.primary,
                    offset = 4.dp,
                )
                .clip(ReEndPatternDiamondShape)
                .background(colors.primary)
                .hoverable(interaction)
                .reEndHandCursor()
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = actionLabel,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) ReEndIcons.Pause else ReEndIcons.Play,
                contentDescription = null,
                tint = colors.primaryForeground,
                modifier = Modifier.size(ReEndIcon.xs),
            )
        }
    }
}
