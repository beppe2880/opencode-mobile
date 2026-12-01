package com.selios.reend.components.content

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.core.ReEndDiamondSpinner
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndMotionDuration

/** Relaciones de aspecto documentadas para contenido editorial. */
enum class ReEndMediaAspectRatio(val ratio: Float) {
    /** 16:9 (`aspect-video`, `--ratio-feature`). */
    Video(16f / 9f),

    /** 21:9 (`--ratio-banner`). */
    Banner(21f / 9f),

    /** 4:3. */
    Classic(4f / 3f),

    /** 1:1 (`aspect-square`). */
    Square(1f),

    /** 3:4 (`--ratio-portrait`). */
    Portrait(3f / 4f),
}

/** Estado de carga de un medio. */
enum class ReEndMediaState { Loading, Loaded, Error }

/**
 * Marco de imagen/media ReEnd (`ai/07-content-media.md` §4).
 *
 * Mantiene una proporción fija (sin CLS), recorta el contenido con `ContentScale.Crop`,
 * añade el borde de esquina `clip-corner` y una caption de 12 sp itálica. El zoom de
 * hover (1.05 en 500 ms) se desactiva con `ReEndTheme.reduceMotion`.
 *
 * Los estados [ReEndMediaState.Loading] y [ReEndMediaState.Error] sustituyen el
 * contenido por un spinner de diamante o un placeholder con reintento; el estado se
 * anuncia con `stateDescription` (la web no tiene equivalente ARIA explícito).
 *
 * @param painter imagen ya decodificada (Coil/`AsyncImage` queda al host).
 * @param contentDescription alt obligatorio; `null` solo si la imagen es decorativa.
 * @param caption texto `figcaption`; no sustituye al alt.
 * @param hoverZoom activa el zoom visual sutil al hover.
 * @param onRetry muestra un botón de reintento cuando el estado es [ReEndMediaState.Error].
 */
@Composable
fun ReEndMediaFrame(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    aspectRatio: ReEndMediaAspectRatio = ReEndMediaAspectRatio.Video,
    state: ReEndMediaState = ReEndMediaState.Loaded,
    caption: String? = null,
    hoverZoom: Boolean = true,
    errorMessage: String = "MEDIA UNAVAILABLE",
    retryLabel: String = "RETRY",
    onRetry: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    ReEndMediaFrameLayout(
        modifier = modifier,
        aspectRatio = aspectRatio,
        state = state,
        caption = caption,
        hoverZoom = hoverZoom,
        errorMessage = errorMessage,
        retryLabel = retryLabel,
        onRetry = onRetry,
        onClick = onClick,
    ) {
        Image(
            painter = painter,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Marco de media con slot de contenido (video, `AsyncImage`, canvas, mapa…).
 *
 * El slot debe llenar el espacio disponible (`Modifier.fillMaxSize()`); el marco ya
 * fija la proporción y recorta. El consumidor es responsable del `contentDescription`
 * del contenido interactivo.
 */
@Composable
fun ReEndMediaFrame(
    modifier: Modifier = Modifier,
    aspectRatio: ReEndMediaAspectRatio = ReEndMediaAspectRatio.Video,
    state: ReEndMediaState = ReEndMediaState.Loaded,
    caption: String? = null,
    hoverZoom: Boolean = true,
    errorMessage: String = "MEDIA UNAVAILABLE",
    retryLabel: String = "RETRY",
    onRetry: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    ReEndMediaFrameLayout(
        modifier = modifier,
        aspectRatio = aspectRatio,
        state = state,
        caption = caption,
        hoverZoom = hoverZoom,
        errorMessage = errorMessage,
        retryLabel = retryLabel,
        onRetry = onRetry,
        onClick = onClick,
        media = content,
    )
}

@Composable
private fun ReEndMediaFrameLayout(
    modifier: Modifier,
    aspectRatio: ReEndMediaAspectRatio,
    state: ReEndMediaState,
    caption: String?,
    hoverZoom: Boolean,
    errorMessage: String,
    retryLabel: String,
    onRetry: (() -> Unit)?,
    onClick: (() -> Unit)?,
    media: @Composable BoxScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val zoom by animateFloatAsState(
        targetValue = if ((hovered || pressed) && hoverZoom && state == ReEndMediaState.Loaded && !reduceMotion) {
            1.05f
        } else {
            1f
        },
        animationSpec = tween(
            durationMillis = reEndMotionDuration(ReEndDuration.slow),
            easing = ReEndEasing.default,
        ),
        label = "mediaZoom",
    )

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio.ratio)
                .clipToBounds()
                .background(colors.surface2)
                .border(1.dp, colors.border)
                .hoverable(interactionSource = interaction)
                .reEndFocusVisible(
                    interactionSource = interaction,
                    color = colors.primary,
                    inset = true,
                )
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
                )
                .semantics {
                    when (state) {
                        ReEndMediaState.Loading -> stateDescription = "Loading media"
                        ReEndMediaState.Error -> {
                            stateDescription = "Media error"
                            liveRegion = LiveRegionMode.Polite
                        }
                        ReEndMediaState.Loaded -> Unit
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            when (state) {
                ReEndMediaState.Loaded -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                            },
                    ) {
                        media()
                    }
                }
                ReEndMediaState.Loading -> {
                    ReEndDiamondSpinner(spinning = !reduceMotion)
                }
                ReEndMediaState.Error -> {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = ReEndIcons.AlertTriangle,
                            contentDescription = null,
                            tint = colors.orange,
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            text = errorMessage.uppercase(),
                            style = TextStyle(
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                letterSpacing = 0.12.em,
                            ),
                            color = colors.mutedForeground,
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
            }

            // Borde `clip-corner` decorativo de la web.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(
                        width = 1.dp,
                        color = colors.primary.copy(alpha = 0.2f),
                        shape = ReEndClipCornerShape(12.dp),
                    )
                    .clearAndSetSemantics {},
            )
        }

        if (caption != null) {
            Text(
                text = caption,
                modifier = Modifier.padding(top = 8.dp),
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 12.sp,
                    lineHeight = 12.sp * 1.4f,
                    fontStyle = FontStyle.Italic,
                    color = colors.mutedForeground,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
