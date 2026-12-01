package com.selios.reend.foundation.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Escala de espaciado (`--space-*`). */
object ReEndSpace {
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp
    val s4 = 16.dp
    val s5 = 20.dp
    val s6 = 24.dp
    val s8 = 32.dp
    val s10 = 40.dp
    val s12 = 48.dp
    val s16 = 64.dp
    val s20 = 80.dp
    val s24 = 96.dp
    val s32 = 128.dp
}

/** Radios (`--radius*`). */
object ReEndRadius {
    val none = 0.dp
    val sm = 2.dp
    val md = 4.dp
}

/** Tamaños de icono (`--icon-*`). */
object ReEndIcon {
    val xs = 16.dp
    val sm = 20.dp
    val md = 24.dp
    val lg = 32.dp
    val xl = 48.dp
    val xxl = 64.dp
}

/** Escala tipográfica (`--type-*` y `--lh-*`). */
object ReEndType {
    val displayXl = 72.sp
    val displayLg = 56.sp
    val h1 = 48.sp
    val h2 = 36.sp
    val h3 = 28.sp
    val h4 = 22.sp
    val bodyLg = 18.sp
    val body = 16.sp
    val bodySm = 14.sp
    val caption = 12.sp
    val overline = 11.sp

    val lhHeading = 1.0f
    val lhDisplay = 0.95f
    val lhBody = 1.6f
    val lhCaption = 1.4f
}

/** Escala de opacidad (`--opacity-*`). */
object ReEndOpacity {
    const val overlay = 0.85f
    const val hover = 0.08f
    const val disabled = 0.38f
    const val border = 0.12f
    const val focus = 0.24f
    const val muted = 0.5f
}

/** Duraciones de animación (`--duration-*`), en milisegundos. */
object ReEndDuration {
    const val instant = 100
    const val fast = 150
    const val normal = 300
    const val slow = 500
    const val slower = 800
}

/** Z-index (`--z-*`). */
object ReEndZ {
    const val below = -1f
    const val base = 0f
    const val raised = 1f
    const val dropdown = 100f
    const val sticky = 200f
    const val header = 1000f
    const val overlay = 1500f
    const val modal = 2000f
    const val toast = 3000f
    const val tooltip = 4000f
    const val max = 9999f
}

/** Breakpoints (`--bp-*`), referencia para layouts responsive. */
object ReEndBreakpoint {
    val mobile = 480.dp
    val tablet = 768.dp
    val laptop = 1024.dp
    val desktop = 1280.dp
    val wide = 1536.dp
}

/** Layout (`--header-height`, `--sidebar-width`, `--container-*`, `--grid-*`, `--content-*`). */
object ReEndLayout {
    val headerHeight = 64.dp
    val sidebarWidth = 280.dp
    val containerMax = 1280.dp
    val containerPadding = 24.dp
    val gridColumns = 12
    val gridGutter = 24.dp
    val contentNarrow = 680.dp
    val contentDefault = 960.dp
    val contentWide = 1200.dp
}

/** Mapa de tamaño `Dp` a su equivalente en `sp` para tipografía accesible. */
val Dp.toSpCompat: TextUnit get() = value.sp
