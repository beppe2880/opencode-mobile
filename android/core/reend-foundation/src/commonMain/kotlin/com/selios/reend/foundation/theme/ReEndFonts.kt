package com.selios.reend.foundation.theme

import androidx.compose.ui.text.font.FontFamily

/** Font families used by the ReEnd typography. */
expect val Orbitron: FontFamily

expect val JetBrainsMono: FontFamily

expect val Inter: FontFamily

expect val NotoSansSC: FontFamily

/**
 * Saira variable font (SIL OFL 1.1): the interface family for labels, numbers and titles.
 *
 * [width] is the variable `wdth` axis in percent: 112 for wide fields, 125 for upper-case
 * labels and wordmarks. Android loads the real variable font; platforms without it fall
 * back to a static family and ignore the width axis (documented limitation).
 */
expect fun saira(weight: Int, width: Float = 100f): FontFamily

/** Base Saira family at regular weight. */
val Saira: FontFamily
    get() = saira(400)

/** Semantic alias: Source Han Sans is substituted by Noto Sans SC. */
val SourceHanSans: FontFamily
    get() = NotoSansSC
