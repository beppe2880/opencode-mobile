package com.selios.reend.foundation.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.selios.reend.foundation.R

actual val Orbitron: FontFamily = FontFamily(
    Font(R.font.orbitron_400, FontWeight.Normal),
    Font(R.font.orbitron_500, FontWeight.Medium),
    Font(R.font.orbitron_600, FontWeight.SemiBold),
    Font(R.font.orbitron_700, FontWeight.Bold),
    Font(R.font.orbitron_800, FontWeight.ExtraBold),
    Font(R.font.orbitron_900, FontWeight.Black),
)

actual val JetBrainsMono: FontFamily = FontFamily(
    Font(R.font.jetbrains_mono_400, FontWeight.Normal),
    Font(R.font.jetbrains_mono_500, FontWeight.Medium),
    Font(R.font.jetbrains_mono_600, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono_700, FontWeight.Bold),
)

actual val Inter: FontFamily = FontFamily(
    Font(R.font.inter_300, FontWeight.Light),
    Font(R.font.inter_400, FontWeight.Normal),
    Font(R.font.inter_500, FontWeight.Medium),
    Font(R.font.inter_600, FontWeight.SemiBold),
    Font(R.font.inter_700, FontWeight.Bold),
)

actual val NotoSansSC: FontFamily = FontFamily(
    Font(R.font.noto_sans_sc_regular, FontWeight.Normal),
)
