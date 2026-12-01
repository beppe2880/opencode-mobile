package com.selios.reend.foundation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tokens del patrón de navegación lateral (`ai/01-installation.md` §8.5 y
 * `NavigationDemos.tsx#nav-sidebar`).
 *
 * La web declara tokens CSS de color de sidebar; el port nativo usa la paleta
 * semántica del tema ([ReEndColors.surface0], [ReEndColors.border],
 * [ReEndColors.primary]). Los tokens de **métricas** sí son exclusivos del patrón
 * y viven aquí para que `ReEndNavSidebar` deje de repetir literales.
 *
 * Los valores por defecto son exactamente los que usaba el componente, por lo que
 * adoptarlos no cambia su API ni su apariencia.
 *
 * ```kotlin
 * val tokens = ReEndSidebarTokens.Default
 * Column(Modifier.padding(tokens.padding)) { … }
 * ```
 */
@Immutable
data class ReEndSidebarTokens(
    /** Ancho del panel fijo (`--sidebar-width`). */
    val width: Dp = ReEndLayout.sidebarWidth,
    /** Padding interior del panel. */
    val padding: Dp = ReEndSpace.s4,
    /** Separación vertical entre ítems. */
    val itemGap: Dp = ReEndSpace.s1,
    /** Separación entre secciones. */
    val sectionGap: Dp = ReEndSpace.s2,
    /** Padding horizontal de la cabecera de sección. */
    val sectionPaddingHorizontal: Dp = ReEndSpace.s2,
    /** Padding vertical de la cabecera de sección. */
    val sectionPaddingVertical: Dp = ReEndSpace.s1,
    /** Altura mínima de un ítem (objetivo táctil de 44 dp). */
    val itemHeight: Dp = 44.dp,
    /** Padding horizontal de un ítem. */
    val itemPaddingHorizontal: Dp = ReEndSpace.s3,
    /** Padding vertical de un ítem. */
    val itemPaddingVertical: Dp = ReEndSpace.s2,
    /** Ancho del indicador activo (borde izquierdo primario). */
    val activeIndicatorWidth: Dp = 2.dp,
    /** Tamaño de los iconos de sección/ítem. */
    val iconSize: Dp = ReEndIcon.xs,
    /** Tamaño del icono del trigger compacto. */
    val triggerIconSize: Dp = ReEndIcon.sm,
    /** Altura mínima del trigger compacto (objetivo táctil de 48 dp). */
    val triggerHeight: Dp = 48.dp,
    /** Padding horizontal del trigger compacto. */
    val triggerPaddingHorizontal: Dp = ReEndSpace.s4,
    /** Padding vertical del trigger compacto. */
    val triggerPaddingVertical: Dp = ReEndSpace.s2,
    /** Altura de la cabecera del drawer modal. */
    val drawerHeaderHeight: Dp = 56.dp,
    /** Separación entre secciones tras el header del panel. */
    val headerGap: Dp = ReEndSpace.s2,
) {
    companion object {
        /** Valores canónicos del componente; no crear tokens ad-hoc. */
        val Default = ReEndSidebarTokens()
    }
}
