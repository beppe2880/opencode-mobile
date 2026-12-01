package com.selios.reend.foundation.theme

import androidx.compose.ui.text.font.FontFamily

/** Font families used by the ReEnd typography. */
expect val Orbitron: FontFamily

expect val JetBrainsMono: FontFamily

expect val Inter: FontFamily

expect val NotoSansSC: FontFamily

/** Semantic alias: Source Han Sans is substituted by Noto Sans SC. */
val SourceHanSans: FontFamily
    get() = NotoSansSC
