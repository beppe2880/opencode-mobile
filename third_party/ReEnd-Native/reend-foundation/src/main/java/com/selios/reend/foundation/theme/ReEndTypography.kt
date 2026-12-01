package com.selios.reend.foundation.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.R

/** Orbitron — fuente display/UI (`--font-display`, `--font-ui`). */
val Orbitron = FontFamily(
    Font(R.font.orbitron_400, FontWeight.Normal),
    Font(R.font.orbitron_500, FontWeight.Medium),
    Font(R.font.orbitron_600, FontWeight.SemiBold),
    Font(R.font.orbitron_700, FontWeight.Bold),
    Font(R.font.orbitron_800, FontWeight.ExtraBold),
    Font(R.font.orbitron_900, FontWeight.Black),
)

/** JetBrains Mono — fuente mono (`--font-mono`). */
val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono_400, FontWeight.Normal),
    Font(R.font.jetbrains_mono_500, FontWeight.Medium),
    Font(R.font.jetbrains_mono_600, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono_700, FontWeight.Bold),
)

/** Inter — fuente de cuerpo (`--font-body`). */
val Inter = FontFamily(
    Font(R.font.inter_300, FontWeight.Light),
    Font(R.font.inter_400, FontWeight.Normal),
    Font(R.font.inter_500, FontWeight.Medium),
    Font(R.font.inter_600, FontWeight.SemiBold),
    Font(R.font.inter_700, FontWeight.Bold),
)

/**
 * Noto Sans SC — sustituto OFL de Source Han Sans para CJK.
 *
 * Incluye Latin, puntuación CJK y el bloque unificado U+4E00–U+9FFF (subset).
 * Licencia en `tools/fonts/licenses/NotoSansSC-OFL.txt`.
 */
val NotoSansSC = FontFamily(
    Font(R.font.noto_sans_sc_regular, FontWeight.Normal),
)

/** Alias semántico: Source Han Sans se sustituye por Noto Sans SC (misma familia CJK). */
val SourceHanSans = NotoSansSC

/** Escala tipográfica de ReEnd. */
@Immutable
data class ReEndTypography(
    val displayXl: TextStyle = TextStyle(fontFamily = Orbitron, fontSize = ReEndType.displayXl, fontWeight = FontWeight.Bold, lineHeight = ReEndType.displayXl * 0.95f),
    val displayLg: TextStyle = TextStyle(fontFamily = Orbitron, fontSize = ReEndType.displayLg, fontWeight = FontWeight.Bold, lineHeight = ReEndType.displayLg * 0.95f),
    val h1: TextStyle = TextStyle(fontFamily = Orbitron, fontSize = ReEndType.h1, fontWeight = FontWeight.Bold, lineHeight = ReEndType.h1),
    val h2: TextStyle = TextStyle(fontFamily = Orbitron, fontSize = ReEndType.h2, fontWeight = FontWeight.Bold, lineHeight = ReEndType.h2),
    val h3: TextStyle = TextStyle(fontFamily = Orbitron, fontSize = ReEndType.h3, fontWeight = FontWeight.SemiBold, lineHeight = ReEndType.h3),
    val h4: TextStyle = TextStyle(fontFamily = Orbitron, fontSize = ReEndType.h4, fontWeight = FontWeight.SemiBold, lineHeight = ReEndType.h4),
    val bodyLg: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.bodyLg, lineHeight = ReEndType.bodyLg * ReEndType.lhBody),
    val body: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.body, lineHeight = ReEndType.body * ReEndType.lhBody),
    val bodySm: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.bodySm, lineHeight = ReEndType.bodySm * ReEndType.lhBody),
    val caption: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.caption, lineHeight = ReEndType.caption * ReEndType.lhCaption),
    val overline: TextStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = ReEndType.overline, letterSpacing = 0.15.em, lineHeight = ReEndType.overline * ReEndType.lhCaption),
    val label: TextStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, letterSpacing = 0.15.em),
    val mono: TextStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = ReEndType.bodySm, lineHeight = ReEndType.bodySm * ReEndType.lhBody),
)

/** Tipografía por defecto. */
val ReEndTypographyDefaults = ReEndTypography()
