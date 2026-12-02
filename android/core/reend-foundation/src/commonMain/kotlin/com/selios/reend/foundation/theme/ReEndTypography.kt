package com.selios.reend.foundation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
/**
 * Escala tipográfica de ReEnd (variante field-bloom).
 *
 * - **Saira** (variable, `wdth` 50–125): interfaz — navegación, botones, etiquetas,
 *   números, títulos, wordmark. Etiquetas y campos van anchos (125 / 112 %).
 * - **Inter**: lectura — prosa, formularios, descripciones.
 * - **JetBrains Mono**: solo código, comandos y datos tabulares crudos.
 */
@Immutable
data class ReEndTypography(
    /** Wordmark y cifras decorativas grandes: Saira 800, ancho 125 %, caja 0.84. */
    val displayXl: TextStyle = TextStyle(
        fontFamily = saira(800, 125f),
        fontSize = ReEndType.displayXl,
        fontWeight = FontWeight.ExtraBold,
        lineHeight = ReEndType.displayXl * 0.84f,
    ),
    val displayLg: TextStyle = TextStyle(
        fontFamily = saira(800, 125f),
        fontSize = ReEndType.displayLg,
        fontWeight = FontWeight.ExtraBold,
        lineHeight = ReEndType.displayLg * 0.84f,
    ),
    /** Títulos: Saira 700 a ancho 100 %, sin letter-spacing. */
    val h1: TextStyle = TextStyle(fontFamily = saira(700), fontSize = ReEndType.h1, fontWeight = FontWeight.Bold, lineHeight = ReEndType.h1 * 1.25f),
    val h2: TextStyle = TextStyle(fontFamily = saira(700), fontSize = ReEndType.h2, fontWeight = FontWeight.Bold, lineHeight = ReEndType.h2 * 1.35f),
    val h3: TextStyle = TextStyle(fontFamily = saira(700), fontSize = ReEndType.h3, fontWeight = FontWeight.SemiBold, lineHeight = ReEndType.h3 * 1.45f),
    val h4: TextStyle = TextStyle(fontFamily = saira(600), fontSize = ReEndType.h4, fontWeight = FontWeight.SemiBold, lineHeight = ReEndType.h4 * 1.45f),
    val bodyLg: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.bodyLg, lineHeight = ReEndType.bodyLg * ReEndType.lhBody),
    val body: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.body, lineHeight = ReEndType.body * ReEndType.lhBody),
    val bodySm: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.bodySm, lineHeight = ReEndType.bodySm * ReEndType.lhBody),
    val caption: TextStyle = TextStyle(fontFamily = Inter, fontSize = ReEndType.caption, lineHeight = ReEndType.caption * ReEndType.lhCaption),
    /** 眉标: etiqueta inglesa upper-case Saira 600, ancho 125 %, 11 sp, tracking 0.14 em. */
    val overline: TextStyle = TextStyle(
        fontFamily = saira(600, 125f),
        fontSize = ReEndType.overline,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.14.em,
        lineHeight = ReEndType.overline * ReEndType.lhCaption,
    ),
    /** Etiquetas pequeñas upper-case (controles, botones): Saira 600, ancho 125 %. */
    val label: TextStyle = TextStyle(
        fontFamily = saira(600, 125f),
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.14.em,
    ),
    /** Campos de datos (número, fecha, conteo): Saira 400, ancho 112 %, cifras tabulares. */
    val field: TextStyle = TextStyle(
        fontFamily = saira(400, 112f),
        fontSize = 13.sp,
        lineHeight = 19.5.sp,
        fontFeatureSettings = "tnum",
    ),
    /** Código y datos crudos: JetBrains Mono, nunca prosa. */
    val mono: TextStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = ReEndType.bodySm, lineHeight = ReEndType.bodySm * ReEndType.lhBody),
)

/** Tipografía por defecto. */
val ReEndTypographyDefaults = ReEndTypography()
