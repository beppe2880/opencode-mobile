package com.selios.reend.foundation.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.selios.reend.foundation.R
import java.util.concurrent.ConcurrentHashMap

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

/**
 * Saira variable font cache. Every (weight, width) pair builds one [FontFamily] and is
 * cached so recomposition never re-creates it. The variable `wdth` axis carries the wide
 * geometry (112 for fields, 125 for upper-case labels and wordmarks).
 */
private val sairaCache = ConcurrentHashMap<Pair<Int, Float>, FontFamily>()

actual fun saira(weight: Int, width: Float): FontFamily = sairaCache.getOrPut(weight to width) {
    FontFamily(
        Font(
            R.font.saira,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.width(width),
            ),
        ),
    )
}
