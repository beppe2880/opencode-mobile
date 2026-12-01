package com.selios.reend.patterns

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.core.reEndLinkStateDescription
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndIcon
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

// ─── Modelo compartido ───────────────────────────────────────────────────────

/**
 * Enlace de navegación de los patrones [ReEndNavHeader] y [ReEndNavSidebar].
 *
 * @param id identificador estable; se compara con `activeId` para resolver el estado activo.
 * @param label texto visible y anunciado (el header lo pinta en mayúsculas como la web).
 * @param external `true` añade el icono de enlace externo y la pista de accesibilidad.
 * @param active estado activo por defecto; `activeId` tiene prioridad cuando no es `null`.
 * @param onClick acción de navegación; el llamador también puede interceptarla con
 *   `onNavigate`, que por defecto la invoca.
 */
@Immutable
data class ReEndNavItem(
    val id: String,
    val label: String,
    val external: Boolean = false,
    val active: Boolean = false,
    val onClick: () -> Unit = {},
)

/** Sección de la [ReEndNavSidebar]: título colapsable + enlaces. */
@Immutable
data class ReEndNavSection(
    val id: String,
    val title: String,
    val items: List<ReEndNavItem> = emptyList(),
    val initiallyExpanded: Boolean = true,
)

/** Fila visible de la sidebar (cabecera de sección o ítem). */
internal sealed interface ReEndNavSidebarRow {
    val key: String
    val sectionIndex: Int

    data class Section(
        override val sectionIndex: Int,
        val section: ReEndNavSection,
        val expanded: Boolean,
    ) : ReEndNavSidebarRow {
        override val key: String get() = "section:${section.id}"
    }

    data class Item(
        override val sectionIndex: Int,
        val section: ReEndNavSection,
        val item: ReEndNavItem,
    ) : ReEndNavSidebarRow {
        override val key: String get() = "item:${section.id}:${item.id}"
    }
}

// ─── Contrato puro (testeable sin composición) ───────────────────────────────

/** El `activeId` explícito gana; sin él se usa el flag del propio ítem. */
internal fun reEndNavItemIsActive(item: ReEndNavItem, activeId: String?): Boolean =
    activeId?.let { it == item.id } ?: item.active

/** Resuelve si una sección está expandida, con fallback a su estado inicial. */
internal fun reEndNavSectionExpanded(
    expanded: List<Boolean>,
    index: Int,
    fallback: Boolean,
): Boolean = expanded.getOrNull(index) ?: fallback

/** Alterna una sección y garantiza que la lista tenga un flag para [index]. */
internal fun reEndNavSidebarToggleSection(
    expanded: List<Boolean>,
    index: Int,
    fallback: Boolean = true,
): List<Boolean> {
    if (index < 0) return expanded
    val next = expanded.toMutableList()
    while (next.size <= index) next += fallback
    next[index] = !next[index]
    return next
}

/** Serializa los flags de sección para `rememberSaveable` (String estable). */
internal fun reEndNavExpandedCode(flags: List<Boolean>): String =
    flags.joinToString(separator = "") { if (it) "1" else "0" }

/** Reconstruye flags desde el código guardado, usando el estado inicial como fallback. */
internal fun reEndNavExpandedFlags(
    code: String,
    sections: List<ReEndNavSection>,
): List<Boolean> = sections.mapIndexed { index, section ->
    when (code.getOrNull(index)) {
        '0' -> false
        '1' -> true
        else -> section.initiallyExpanded
    }
}

/**
 * Construye las filas visibles de la sidebar: cabecera de cada sección y, si está
 * expandida, sus ítems en orden. Las secciones colapsadas no exponen ítems al foco.
 */
internal fun reEndNavSidebarRows(
    sections: List<ReEndNavSection>,
    expanded: List<Boolean>,
    collapsible: Boolean = true,
): List<ReEndNavSidebarRow> = buildList {
    sections.forEachIndexed { index, section ->
        val isExpanded = !collapsible || reEndNavSectionExpanded(
            expanded = expanded,
            index = index,
            fallback = section.initiallyExpanded,
        )
        add(ReEndNavSidebarRow.Section(index, section, isExpanded))
        if (isExpanded) {
            section.items.forEach { item ->
                add(ReEndNavSidebarRow.Item(index, section, item))
            }
        }
    }
}

/** Direcciones de foco compartidas por header (horizontal) y sidebar (vertical). */
internal enum class ReEndNavFocusDirection { Next, Previous, First, Last }

/**
 * Calcula el índice destino dentro de una lista de filas/ítems.
 *
 * - [ReEndNavFocusDirection.Next] y [ReEndNavFocusDirection.Previous] hacen clamp en los
 *   extremos (sin wrap), igual que la navegación del mega menú.
 * - `Home`/`End` van al primero/último.
 * - Un índice fuera de rango entra por el extremo coherente con la dirección.
 * - Una lista vacía no tiene destino (`null`).
 */
internal fun reEndNavFocusTarget(
    current: Int,
    count: Int,
    direction: ReEndNavFocusDirection,
): Int? {
    if (count <= 0) return null
    if (current !in 0 until count) {
        return when (direction) {
            ReEndNavFocusDirection.Next,
            ReEndNavFocusDirection.First,
            -> 0

            ReEndNavFocusDirection.Previous,
            ReEndNavFocusDirection.Last,
            -> count - 1
        }
    }
    return when (direction) {
        ReEndNavFocusDirection.Next -> (current + 1).coerceAtMost(count - 1)
        ReEndNavFocusDirection.Previous -> (current - 1).coerceAtLeast(0)
        ReEndNavFocusDirection.First -> 0
        ReEndNavFocusDirection.Last -> count - 1
    }
}

/** Teclas de navegación horizontal del header (`←`/`→`, `↑`/`↓` y `Home`/`End`). */
internal fun reEndNavHorizontalKeyDirection(key: Key): ReEndNavFocusDirection? = when (key) {
    Key.DirectionRight, Key.DirectionDown -> ReEndNavFocusDirection.Next
    Key.DirectionLeft, Key.DirectionUp -> ReEndNavFocusDirection.Previous
    Key.MoveHome -> ReEndNavFocusDirection.First
    Key.MoveEnd -> ReEndNavFocusDirection.Last
    else -> null
}

/** Teclas de navegación vertical de la sidebar (`↑`/`↓` y `Home`/`End`). */
internal fun reEndNavVerticalKeyDirection(key: Key): ReEndNavFocusDirection? = when (key) {
    Key.DirectionDown -> ReEndNavFocusDirection.Next
    Key.DirectionUp -> ReEndNavFocusDirection.Previous
    Key.MoveHome -> ReEndNavFocusDirection.First
    Key.MoveEnd -> ReEndNavFocusDirection.Last
    else -> null
}

/** Descripción de estado que combina `aria-current` y la pista de enlace externo. */
internal fun reEndNavStateDescription(active: Boolean, external: Boolean): String = when {
    active && external -> "Current page, opens in a new tab"
    active -> "Current page"
    else -> reEndLinkStateDescription(external)
}

/** Duración efectiva de las transiciones del patrón (`0` con reduce-motion). */
internal fun reEndNavMotionDuration(reduceMotion: Boolean, durationMillis: Int): Int =
    if (reduceMotion) 0 else durationMillis

/** `true` cuando el ancho cae por debajo del breakpoint compacto. */
internal fun reEndNavIsCompact(width: Dp, breakpoint: Dp): Boolean = width < breakpoint

// ─── UI compartida mínima ────────────────────────────────────────────────────

/**
 * Botón de icono de 44 dp usado por las acciones del header y el cierre del drawer.
 * Mantiene el objetivo táctil, el anillo `focus-visible` y el tinte hover del sistema.
 */
@Composable
internal fun ReEndNavIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = ReEndIcon.sm,
    stateDescription: String? = null,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val tint by animateColorAsState(
        targetValue = if (hovered) colors.primary else colors.mutedForeground,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.cssEase),
        label = "navIconTint",
    )

    Box(
        modifier = modifier
            .size(size)
            .reEndFocusVisible(
                interactionSource = interaction,
                color = colors.primary,
                inset = true,
            )
            .hoverable(interaction)
            .reEndHandCursor()
            .semantics {
                if (stateDescription != null) this.stateDescription = stateDescription
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}
