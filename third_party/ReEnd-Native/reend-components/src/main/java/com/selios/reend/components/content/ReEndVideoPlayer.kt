package com.selios.reend.components.content

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.core.ReEndDiamondSpinner
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndShadowSpec
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndBoxShadow
import com.selios.reend.foundation.theme.reEndMotionDuration

/** Estado controlado por el host del reproductor de video. */
enum class ReEndVideoPlayerState { Idle, Playing, Paused, Buffering, Ended, Error }

/** `true` mientras el host está reproduciendo o cargando un frame. */
internal fun reEndVideoIsActive(state: ReEndVideoPlayerState): Boolean =
    state == ReEndVideoPlayerState.Playing || state == ReEndVideoPlayerState.Buffering

/** Etiqueta accesible del control play/pause. */
internal fun reEndVideoPlayPauseLabel(state: ReEndVideoPlayerState): String = when (state) {
    ReEndVideoPlayerState.Playing, ReEndVideoPlayerState.Buffering -> "Pause video"
    ReEndVideoPlayerState.Ended -> "Replay video"
    ReEndVideoPlayerState.Error -> "Retry video"
    else -> "Play video"
}

/** Descripción de estado anunciada por TalkBack. */
internal fun reEndVideoStateDescription(state: ReEndVideoPlayerState): String = when (state) {
    ReEndVideoPlayerState.Idle -> "Ready"
    ReEndVideoPlayerState.Playing -> "Playing"
    ReEndVideoPlayerState.Paused -> "Paused"
    ReEndVideoPlayerState.Buffering -> "Buffering"
    ReEndVideoPlayerState.Ended -> "Ended"
    ReEndVideoPlayerState.Error -> "Error"
}

/** Normaliza el progreso `0..1`; `NaN` se considera 0. */
internal fun reEndVideoClampProgress(progress: Float): Float =
    if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)

/** Paso de seek por teclado (`←`/`→`), 5 %. */
internal const val ReEndVideoSeekStep = 0.05f

/** Suma [delta] al progreso sin salir de `0..1`. */
internal fun reEndVideoSeekBy(progress: Float, delta: Float): Float =
    reEndVideoClampProgress(progress + delta)

/** Convierte una coordenada X de la barra en progreso `0..1`. */
internal fun reEndVideoProgressFraction(offsetX: Float, width: Float): Float =
    if (width <= 0f || width.isNaN() || offsetX.isNaN()) 0f
    else (offsetX / width).coerceIn(0f, 1f)

/**
 * Shell de reproductor de video ReEnd (`ai/07-content-media.md` §5).
 *
 * **No incluye Media3/ExoPlayer.** El host inyecta su reproductor real en el slot
 * [player] (`AndroidView { PlayerView(...) }`, `PlayerSurface`, etc.) y controla el
 * estado, el progreso y los tiempos. Este composable aporta el marco táctico:
 * poster con overlay oscuro, play de 64 dp, play/pause, barra de progreso de 3 dp,
 * estados buffering/error y scanlines decorativas.
 *
 * - El botón central aparece en Idle/Paused/Ended; al reproducir se oculta y el
 *   play/pause queda en la barra inferior.
 * - La barra de progreso admite tap si [onSeek] no es `null`, flechas `←`/`→`
 *   (±5 %), `Home`/`End`, `Espacio`/`Enter` para play/pause y publica
 *   `ProgressBarRangeInfo` + acción `setProgress` para TalkBack.
 * - Reduce-motion desactiva el escalado del botón; no hay autoplay.
 *
 * @param poster portada usada antes de reproducir y como fondo del shell.
 * @param posterContentDescription alt de la portada; `null` si es decorativa.
 * @param state estado controlado por el host.
 * @param progress fracción `0..1` (se recorta).
 * @param controls muestra los controles ReEnd (play/pause y tiempo).
 * @param player slot del reproductor real; se pinta cuando está activo.
 */
@Composable
fun ReEndVideoPlayer(
    modifier: Modifier = Modifier,
    poster: Painter? = null,
    posterContentDescription: String? = null,
    state: ReEndVideoPlayerState = ReEndVideoPlayerState.Idle,
    progress: Float = 0f,
    aspectRatio: ReEndMediaAspectRatio = ReEndMediaAspectRatio.Video,
    controls: Boolean = true,
    currentTimeLabel: String? = null,
    durationLabel: String? = null,
    errorMessage: String = "VIDEO UNAVAILABLE",
    retryLabel: String = "RETRY",
    onPlayPause: () -> Unit = {},
    onSeek: ((Float) -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    player: (@Composable BoxScope.() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val active = reEndVideoIsActive(state)
    val fraction = reEndVideoClampProgress(progress)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio.ratio)
            .clipToBounds()
            .background(colors.surface1)
            .border(1.dp, colors.border)
            .semantics { stateDescription = reEndVideoStateDescription(state) },
    ) {
        // 1. Contenido del host y/o poster. El player se compone siempre que exista
        // para que el host pueda preparar el buffer antes del primer play.
        if (player != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                player()
            }
        }
        if (poster != null && (!active || player == null)) {
            Image(
                painter = poster,
                contentDescription = posterContentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (player == null && poster == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.surface2)
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ReEndIcons.Play,
                    contentDescription = null,
                    tint = colors.primary.copy(alpha = 0.18f),
                    modifier = Modifier.size(64.dp),
                )
            }
        }

        // 2. Scrim de pausa/portada con fade de 200 ms (sin fade con reduce-motion).
        val scrimAlpha by animateFloatAsState(
            targetValue = if (active) 0f else 0.45f,
            animationSpec = tween(
                durationMillis = reEndMotionDuration(200),
                easing = ReEndEasing.out,
            ),
            label = "videoScrim",
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clearAndSetSemantics {},
        )

        // 3. Scanlines decorativas (no consumen toques).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val scanline = Color.White.copy(alpha = 0.015f)
                    val step = 4.dp.toPx()
                    val stroke = 1.dp.toPx()
                    var y = step / 2f
                    while (y < size.height) {
                        drawLine(
                            color = scanline,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke,
                        )
                        y += step
                    }
                }
                .clearAndSetSemantics {},
        )

        // 4. Estado central.
        when {
            state == ReEndVideoPlayerState.Error -> {
                VideoErrorOverlay(
                    message = errorMessage,
                    retryLabel = retryLabel,
                    onRetry = onRetry,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            state == ReEndVideoPlayerState.Buffering -> {
                ReEndDiamondSpinner(
                    modifier = Modifier.align(Alignment.Center),
                    spinning = !reduceMotion,
                )
            }
            !active && controls -> {
                VideoCenterButton(
                    state = state,
                    onClick = onPlayPause,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        // 5. Controles inferiores + barra de progreso.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            if (controls && active) {
                VideoControlsRow(
                    state = state,
                    currentTimeLabel = currentTimeLabel,
                    durationLabel = durationLabel,
                    onPlayPause = onPlayPause,
                )
            }
            VideoProgressBar(
                fraction = fraction,
                onSeek = onSeek,
                onPlayPause = onPlayPause,
            )
        }
    }
}

@Composable
private fun VideoCenterButton(
    state: ReEndVideoPlayerState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val label = reEndVideoPlayPauseLabel(state)
    val scale by animateFloatAsState(
        targetValue = if (hovered && !reduceMotion) 1.1f else 1f,
        animationSpec = tween(
            durationMillis = reEndMotionDuration(ReEndDuration.normal),
            easing = ReEndEasing.default,
        ),
        label = "videoPlayScale",
    )
    val shape = ReEndClipCornerShape(12.dp)

    Box(
        modifier = modifier
            .size(64.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            // `hover:shadow-[0_0_30px_hsl(47_100%_56%/0.3)]` de la web.
            .reEndBoxShadow(
                spec = ReEndShadowSpec(
                    color = colors.primary.copy(alpha = if (hovered) 0.3f else 0f),
                    blur = 30.dp,
                ),
                shape = shape,
            )
            .reEndFocusVisible(
                interactionSource = interaction,
                shape = shape,
                color = colors.primary,
            )
            .clip(shape)
            .background(
                if (hovered) colors.primary else colors.primary.copy(alpha = 0.9f),
            )
            .reEndHandCursor()
            .hoverable(interactionSource = interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = when (state) {
                ReEndVideoPlayerState.Ended -> ReEndIcons.RotateCcw
                ReEndVideoPlayerState.Playing -> ReEndIcons.Pause
                else -> ReEndIcons.Play
            },
            contentDescription = null,
            tint = colors.primaryForeground,
            modifier = Modifier
                .size(24.dp)
                .padding(start = if (state == ReEndVideoPlayerState.Playing) 0.dp else 2.dp),
        )
    }
}

@Composable
private fun VideoErrorOverlay(
    message: String,
    retryLabel: String,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = ReEndIcons.AlertTriangle,
            contentDescription = null,
            tint = colors.orange,
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = message.uppercase(),
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = colors.white,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            ReEndButton(
                onClick = onRetry,
                variant = ReEndButtonVariant.Secondary,
                size = ReEndButtonSize.Sm,
            ) {
                Text(text = retryLabel.uppercase())
            }
        }
    }
}

@Composable
private fun VideoControlsRow(
    state: ReEndVideoPlayerState,
    currentTimeLabel: String?,
    durationLabel: String?,
    onPlayPause: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val label = reEndVideoPlayPauseLabel(state)
    val timeStyle = TextStyle(
        fontFamily = JetBrainsMono,
        fontSize = 11.sp,
        lineHeight = 16.sp,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .reEndFocusVisible(
                    interactionSource = interaction,
                    shape = ReEndClipCornerShape(8.dp),
                    color = colors.primary,
                    inset = true,
                )
                .reEndHandCursor()
                .hoverable(interactionSource = interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = label,
                    onClick = onPlayPause,
                )
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (
                    state == ReEndVideoPlayerState.Playing ||
                    state == ReEndVideoPlayerState.Buffering
                ) {
                    ReEndIcons.Pause
                } else {
                    ReEndIcons.Play
                },
                contentDescription = null,
                tint = colors.white,
                modifier = Modifier.size(18.dp),
            )
        }
        if (currentTimeLabel != null) {
            Text(
                text = currentTimeLabel,
                style = timeStyle,
                color = colors.white,
            )
        }
        Spacer(Modifier.weight(1f))
        if (durationLabel != null) {
            Text(
                text = durationLabel,
                style = timeStyle,
                color = colors.mutedForeground,
            )
        }
    }
}

@Composable
private fun VideoProgressBar(
    fraction: Float,
    onSeek: ((Float) -> Unit)?,
    onPlayPause: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val interactive = onSeek != null
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp)
            .focusable(interactionSource = interaction, enabled = interactive)
            .reEndFocusVisible(
                interactionSource = interaction,
                enabled = interactive,
                shape = ReEndClipCornerShape(4.dp),
                color = colors.primary,
                inset = true,
            )
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        val seek = onSeek ?: return@onPreviewKeyEvent false
                        seek(reEndVideoSeekBy(fraction, -ReEndVideoSeekStep))
                    }
                    Key.DirectionRight -> {
                        val seek = onSeek ?: return@onPreviewKeyEvent false
                        seek(reEndVideoSeekBy(fraction, ReEndVideoSeekStep))
                    }
                    Key.MoveHome -> {
                        val seek = onSeek ?: return@onPreviewKeyEvent false
                        seek(0f)
                    }
                    Key.MoveEnd -> {
                        val seek = onSeek ?: return@onPreviewKeyEvent false
                        seek(1f)
                    }
                    Key.Spacebar, Key.Enter, Key.NumPadEnter -> onPlayPause()
                    else -> return@onPreviewKeyEvent false
                }
                true
            }
            .pointerInput(onSeek) {
                val seek = onSeek ?: return@pointerInput
                detectTapGestures { offset ->
                    seek(reEndVideoProgressFraction(offset.x, size.width.toFloat()))
                }
            }
            .semantics {
                contentDescription = "Video progress"
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                if (onSeek != null) {
                    setProgress { target ->
                        onSeek(reEndVideoClampProgress(target))
                        true
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(colors.gray),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(3.dp)
                    .background(colors.primary),
            )
        }
    }
}
