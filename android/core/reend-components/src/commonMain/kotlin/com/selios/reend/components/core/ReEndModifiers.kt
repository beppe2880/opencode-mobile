package com.selios.reend.components.core

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme

/* ──────────────────────────────────────────────────────────────────────────
 * Cursor de puntero (`cursor: pointer`)
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Cursor de mano para superficies clicables, equivalente a `cursor: pointer`.
 *
 * Solo tiene efecto con ratón/trackpad/stylus hover: en táctil Android no existe cursor,
 * por lo que el modificador es inerte (no añade área táctil ni cambia el click).
 * Aplícalo junto a `clickable`/`combinedClickable`; el icono se hereda a los hijos salvo
 * que otro `pointerHoverIcon` lo sobrescriba.
 */
fun Modifier.reEndHandCursor(): Modifier = pointerHoverIcon(PointerIcon.Hand)

/* ──────────────────────────────────────────────────────────────────────────
 * Superficie opcionalmente clicable
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Resuelve el handler efectivo de una superficie que acepta `onClick` opcional y
 * `enabled`. Centraliza la regla que comparten [ReEndCard], [ReEndListItem] y
 * [ReEndTimelineItem]: sin handler (o deshabilitada) la superficie no publica
 * acción de click ni instala `clickable`, conservando su semántica estática.
 *
 * Función pura para poder probarla sin composición.
 */
internal fun reEndClickHandler(
    enabled: Boolean,
    onClick: (() -> Unit)?,
): (() -> Unit)? = if (enabled) onClick else null

/* ──────────────────────────────────────────────────────────────────────────
 * Semántica de enlace (`Role.Link` aproximado)
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Descripción de estado que aproxima `Role.Link` (Compose no lo expone).
 * `external` añade la pista de apertura en pestaña nueva.
 */
fun reEndLinkStateDescription(external: Boolean = false): String =
    if (external) "Link, opens in a new tab" else "Link"

/** Etiqueta de la acción de click anunciada por accesibilidad. */
fun reEndLinkOnClickLabel(label: String): String = "Open $label"

/**
 * Semántica de enlace para superficies clicables:
 * [Role.Button] (no existe `Role.Link`) + acción `onClick` con etiqueta + [stateDescription].
 *
 * Aplícalo **antes** del `clickable` y pasa también `onClickLabel` al `clickable`: así la
 * acción real de click (la del `clickable`) conserva su handler mientras el rol y la
 * descripción vienen de este helper. El `onClick` propio devuelve `false` para no
 * reclamar el evento cuando no hay `clickable`.
 */
fun Modifier.reEndLinkSemantics(
    label: String,
    external: Boolean = false,
): Modifier = semantics {
    role = Role.Button
    stateDescription = reEndLinkStateDescription(external)
    onClick(label = reEndLinkOnClickLabel(label)) { false }
}

/* ──────────────────────────────────────────────────────────────────────────
 * `clip-path` animado
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Anima el `cutSize` de [ReEndClipCornerShape] con `animateDpAsState`.
 *
 * En la web `clip-path` **no** tiene transición/animación en los componentes ReEnd: las
 * clases `.clip-corner*` son estáticas. Por eso ningún componente lo usa hoy; queda como
 * helper opt-in por si un consumidor anima el recorte (p. ej. hover/expansión).
 * Respeta `ReEndTheme.reduceMotion` cuando [animationSpec] es `null`.
 */
@Composable
fun rememberReEndAnimatedClipCornerShape(
    cutSize: Dp,
    animationSpec: AnimationSpec<Dp>? = null,
    label: String = "reEndClipCorner",
): Shape {
    val reduceMotion = ReEndTheme.reduceMotion
    val spec = animationSpec ?: tween<Dp>(
        durationMillis = if (reduceMotion) 0 else ReEndDuration.normal,
        easing = ReEndEasing.default,
    )
    val animatedCut by animateDpAsState(
        targetValue = cutSize,
        animationSpec = spec,
        label = label,
    )
    return remember(animatedCut) { ReEndClipCornerShape(animatedCut) }
}
