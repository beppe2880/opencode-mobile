package com.selios.reend.foundation.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Escala tipográfica de ReEnd. */
@Immutable
data class ReEndTypography(
    val displayXl: TextStyle =
        TextStyle(fontFamily = Orbitron, fontSize = ReEndType.displayXl, fontWeight = FontWeight.Bold, lineHeight = ReEndType.displayXl * 0.95f),
    val displayLg: TextStyle =
        TextStyle(fontFamily = Orbitron, fontSize = ReEndType.displayLg, fontWeight = FontWeight.Bold, lineHeight = ReEndType.displayLg * 0.95f),
    val h1: TextStyle = TextStyle(fontFamily = Orbitron, fontSize = ReEndType.h1, fontWeight = FontWeight.Bold, lineHeight = ReEndType.h1),
    val h2: TextStyle = TextStyle(fontFamily = Orbitron, fontSize = ReEndType.h2, fontWeight = FontWeight.Bold, lineHeight = ReEndType.h2),
    val h3: TextStyle = TextStyle(fontFamily = Orbitron, fontSize = ReEndType.h3, fontWeight = FontWeight.SemiBold, lineHeight = ReEndType.h3),
    val h4: TextStyle = TextStyle(fontFamily = Orbitron, fontSize = ReEndType.h4, fontWeight = FontWeight.SemiBold, lineHeight = ReEndType.h4),
    val bodyLg: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.bodyLg, lineHeight = ReEndType.bodyLg * ReEndType.lhBody),
    val body: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.body, lineHeight = ReEndType.body * ReEndType.lhBody),
    val bodySm: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.bodySm, lineHeight = ReEndType.bodySm * ReEndType.lhBody),
    val caption: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.caption, lineHeight = ReEndType.caption * ReEndType.lhCaption),
    val overline: TextStyle =
        TextStyle(fontFamily = JetBrainsMono, fontSize = ReEndType.overline, letterSpacing = 0.15.em, lineHeight = ReEndType.overline * ReEndType.lhCaption),
    val label: TextStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, letterSpacing = 0.15.em),
    val mono: TextStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = ReEndType.bodySm, lineHeight = ReEndType.bodySm * ReEndType.lhBody),
)

/** Tipografía por defecto. */
val ReEndTypographyDefaults = ReEndTypography()
