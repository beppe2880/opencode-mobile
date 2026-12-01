package com.selios.reend.components.gesture

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndMotionDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Resuelve un índice de slide con (o sin) bucle, portado de `scrollTo`. */
internal fun resolveCarouselIndex(index: Int, count: Int, loop: Boolean): Int {
    if (count <= 0) return 0
    return if (loop) {
        ((index % count) + count) % count
    } else {
        index.coerceIn(0, count - 1)
    }
}

/**
 * Carrusel con scroll-snap de ReEnd, portado de `Carousel`.
 *
 * Usa [HorizontalPager] para el snap horizontal, flechas ◂/▸ y puntos en forma de
 * diamante. Reproduce los tamaños/colores de la web: flechas de 44 dp (objetivo táctil
 * de 48 dp), fondo `surface-2/90`, borde `border`, hover `primary/8 %` + borde
 * `primary/30`; puntos de 8 dp con relleno (no contorno), activo `primary` a escala 1.25.
 *
 * @param itemCount número de slides.
 * @param itemContent composable de cada slide.
 */
@Composable
fun ReEndCarousel(
    itemCount: Int,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = false,
    autoPlayIntervalMillis: Long = 4000L,
    showDots: Boolean = true,
    showArrows: Boolean = true,
    loop: Boolean = false,
    itemContent: @Composable (index: Int) -> Unit,
) {
    val colors = ReEndTheme.colors
    val scope = rememberCoroutineScope()

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { itemCount.coerceAtLeast(0) })
    val current = pagerState.currentPage

    var focused by remember { mutableStateOf(false) }

    // El autoplay se reinicia en cada cambio de slide (la web depende de `current`).
    // `prefers-reduced-motion` en la web solo acorta transiciones CSS; el temporizador
    // JS sigue avanzando, así que aquí no se desactiva.
    val autoPlayEnabled = autoPlay && itemCount > 1
    LaunchedEffect(autoPlayEnabled, autoPlayIntervalMillis, current, itemCount, loop) {
        if (autoPlayEnabled) {
            delay(autoPlayIntervalMillis)
            val next = resolveCarouselIndex(pagerState.currentPage + 1, itemCount, loop)
            pagerState.animateScrollToPage(next)
        }
    }

    val goTo: (Int) -> Unit = { index ->
        scope.launch {
            pagerState.animateScrollToPage(resolveCarouselIndex(index, itemCount, loop))
        }
    }

    Column(
        modifier = modifier
            .focusable()
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionLeft -> {
                            goTo(current - 1)
                            true
                        }
                        Key.DirectionRight -> {
                            goTo(current + 1)
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            // `focus-visible:ring-1 ring-primary/40` (anillo interno de 1 dp).
            .drawBehind {
                if (focused) {
                    drawRect(
                        color = colors.primary.copy(alpha = 0.4f),
                        style = Stroke(1.dp.toPx()),
                    )
                }
            }
            .semantics { contentDescription = "Carousel, slide ${current + 1} of $itemCount" },
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = "Slide ${page + 1} of $itemCount" },
                ) {
                    itemContent(page)
                }
            }

            if (showArrows && itemCount > 1) {
                CarouselArrow(
                    glyph = "◂",
                    description = "Previous slide",
                    enabled = loop || current > 0,
                    onClick = { goTo(current - 1) },
                    modifier = Modifier.align(Alignment.CenterStart).offset(x = 6.dp),
                )
                CarouselArrow(
                    glyph = "▸",
                    description = "Next slide",
                    enabled = loop || current < itemCount - 1,
                    onClick = { goTo(current + 1) },
                    modifier = Modifier.align(Alignment.CenterEnd).offset(x = (-6).dp),
                )
            }
        }

        if (showDots && itemCount > 1) {
            CarouselDots(
                itemCount = itemCount,
                current = current,
                onClick = { index -> goTo(index) },
            )
        }
    }
}

/**
 * Fila de puntos con separación visual de 8 dp (web: diamantes de 8 px con `gap-2`).
 * Se usa un [Layout] que reporta solo 8 dp de alto y centra áreas táctiles de 32 dp; así
 * no se añade espacio vertical extra al carrusel.
 */
@Composable
private fun CarouselDots(
    itemCount: Int,
    current: Int,
    onClick: (Int) -> Unit,
) {
    Layout(
        content = {
            repeat(itemCount) { index ->
                ReEndCarouselDot(
                    active = index == current,
                    index = index,
                    onClick = { onClick(index) },
                )
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(Constraints()) }
        val step = 16.dp.roundToPx() // 8 dp de punto + 8 dp de gap
        val dot = 8.dp.roundToPx()
        val span = if (itemCount > 0) step * (itemCount - 1) + dot else 0
        val startCenter = (constraints.maxWidth - span) / 2 + dot / 2
        layout(constraints.maxWidth, dot) {
            placeables.forEachIndexed { index, placeable ->
                placeable.place(
                    x = startCenter + index * step - placeable.width / 2,
                    y = (dot - placeable.height) / 2,
                )
            }
        }
    }
}

@Composable
private fun CarouselArrow(
    glyph: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    // `prefers-reduced-motion` global: transiciones a ~0 ms.
    val durationMs = reEndMotionDuration(ReEndDuration.fast)

    val background by animateColorAsState(
        targetValue = if (hovered && enabled) colors.primary.copy(alpha = 0.08f) else colors.surface2.copy(alpha = 0.9f),
        animationSpec = tween(durationMs, easing = ReEndEasing.sharp),
        label = "carousel-arrow-bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (hovered && enabled) colors.primary.copy(alpha = 0.3f) else colors.border,
        animationSpec = tween(durationMs, easing = ReEndEasing.sharp),
        label = "carousel-arrow-border",
    )
    val textColor by animateColorAsState(
        targetValue = if (hovered && enabled) colors.primary else colors.mutedForeground,
        animationSpec = tween(durationMs, easing = ReEndEasing.sharp),
        label = "carousel-arrow-fg",
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.3f }
            .then(
                if (enabled) {
                    Modifier
                        .hoverable(interaction)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                },
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(44.dp) // `w-11 h-11`
                .background(background)
                .border(1.dp, borderColor),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = glyph, fontSize = 16.sp, color = textColor)
        }
    }
}

@Composable
private fun ReEndCarouselDot(
    active: Boolean,
    index: Int,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    // 200 ms: transición de los dots documentada en el sistema.
    val durationMs = reEndMotionDuration(200)

    val color by animateColorAsState(
        targetValue = when {
            active -> colors.primary
            hovered -> colors.mutedForeground.copy(alpha = 0.6f)
            else -> colors.mutedForeground.copy(alpha = 0.3f)
        },
        animationSpec = tween(durationMs, easing = ReEndEasing.sharp),
        label = "carousel-dot-color",
    )
    val scale by animateFloatAsState(
        targetValue = if (active) 1.25f else 1f,
        animationSpec = tween(durationMs, easing = ReEndEasing.sharp),
        label = "carousel-dot-scale",
    )

    Box(
        modifier = Modifier
            .size(32.dp)
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Tab
                selected = active
                contentDescription = "Go to slide ${index + 1}"
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    val path = Path().apply {
                        moveTo(w / 2f, 0f)
                        lineTo(w, h / 2f)
                        lineTo(w / 2f, h)
                        lineTo(0f, h / 2f)
                        close()
                    }
                    drawPath(path, color)
                },
        )
    }
}
