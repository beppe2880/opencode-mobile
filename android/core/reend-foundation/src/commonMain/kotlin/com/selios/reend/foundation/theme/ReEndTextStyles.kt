package com.selios.reend.foundation.theme

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em

/**
 * Helpers tipográficos equivalentes a `.ef-display`, `.ef-heading` y `.ef-overline`
 * (`ReEnd-components/src/styles/utilities.css`).
 *
 * Las clases web no fijan tamaño (lo aporta una utilidad Tailwind), así que estas
 * funciones reciben [TextUnit] y devuelven un [TextStyle] completo con la familia,
 * interlineado y tracking exactos del CSS. Para los textos ya listos con tamaño y color
 * del tema usa [ReEndDisplayText], [ReEndHeadingText] y [ReEndOverlineText].
 *
 * ```kotlin
 * Text(
 *     text = "ENDFIELD SYSTEM".uppercase(),
 *     style = ReEndTextStyles.display(ReEndType.h1),
 * )
 * ```
 *
 * Compose no implementa `text-transform: uppercase`; los helpers componibles lo aplican
 * sobre el [String] y esta versión de bajo nivel lo deja al consumidor.
 */
object ReEndTextStyles {

    /** `letter-spacing: 0.08em` de `.ef-display`. */
    const val displayTrackingEm: Float = 0.08f

    /** `letter-spacing: 0.05em` de `.ef-heading`. */
    const val headingTrackingEm: Float = 0.05f

    /** `letter-spacing: 0.12em` de `.ef-overline` (no 0.15em). */
    const val overlineTrackingEm: Float = 0.12f

    /**
     * `.ef-display`: Orbitron 700, `line-height: 0.95`, tracking `0.08em`, mayúsculas.
     *
     * @param fontSize tamaño a aplicar; por defecto el token `display-xl` (72 sp).
     */
    fun display(
        fontSize: TextUnit = ReEndType.displayXl,
        color: Color = Color.Unspecified,
        fontWeight: FontWeight = FontWeight.Bold,
    ): TextStyle = TextStyle(
        fontFamily = Orbitron,
        fontSize = fontSize,
        lineHeight = fontSize * ReEndType.lhDisplay,
        fontWeight = fontWeight,
        letterSpacing = displayTrackingEm.em,
        color = color,
    )

    /**
     * `.ef-heading`: Orbitron, `line-height: 1.0`, tracking `0.05em`, mayúsculas.
     *
     * No impone peso (igual que el CSS, que lo hereda); pasa [fontWeight] para igualar
     * los tokens `h1`–`h4` nativos.
     *
     * @param fontSize tamaño a aplicar; por defecto el token `h3` (28 sp).
     */
    fun heading(
        fontSize: TextUnit = ReEndType.h3,
        color: Color = Color.Unspecified,
        fontWeight: FontWeight? = null,
    ): TextStyle = TextStyle(
        fontFamily = Orbitron,
        fontSize = fontSize,
        lineHeight = fontSize * ReEndType.lhHeading,
        fontWeight = fontWeight,
        letterSpacing = headingTrackingEm.em,
        color = color,
    )

    /**
     * `.ef-overline`: JetBrains Mono 11 sp, tracking `0.12em`, mayúsculas.
     *
     * El CSS no declara interlineado; se usa `--lh-caption` (1.4) como el resto de la
     * escala mono nativa. El color por defecto del CSS es `muted-foreground`; aquí el
     * [TextStyle] deja [Color.Unspecified] y lo aplica [ReEndOverlineText].
     */
    fun overline(
        fontSize: TextUnit = ReEndType.overline,
        color: Color = Color.Unspecified,
        fontWeight: FontWeight? = null,
    ): TextStyle = TextStyle(
        fontFamily = JetBrainsMono,
        fontSize = fontSize,
        lineHeight = fontSize * ReEndType.lhCaption,
        fontWeight = fontWeight,
        letterSpacing = overlineTrackingEm.em,
        color = color,
    )
}

/**
 * Texto con `.ef-display` (Orbitron 700, lh 0.95, tracking 0.08em) en MAYÚSCULAS.
 *
 * ```kotlin
 * ReEndDisplayText("Endfield System", fontSize = ReEndType.h2)
 * ```
 *
 * @param uppercase aplica `uppercase()` como el `text-transform` del CSS.
 * @param color color explícito; por defecto `foreground`.
 */
@Composable
fun ReEndDisplayText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = ReEndType.displayXl,
    color: Color = ReEndTheme.colors.foreground,
    fontWeight: FontWeight = FontWeight.Bold,
    uppercase: Boolean = true,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = if (uppercase) text.uppercase() else text,
        modifier = modifier,
        style = ReEndTextStyles.display(fontSize = fontSize, fontWeight = fontWeight),
        color = color,
        textAlign = textAlign,
        overflow = overflow,
        maxLines = maxLines,
    )
}

/**
 * Texto con `.ef-heading` (Orbitron, lh 1.0, tracking 0.05em) en MAYÚSCULAS.
 *
 * @param fontWeight peso opcional; `null` hereda `LocalTextStyle`.
 * @param color color explícito; por defecto `foreground`.
 */
@Composable
fun ReEndHeadingText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = ReEndType.h3,
    color: Color = ReEndTheme.colors.foreground,
    fontWeight: FontWeight? = null,
    uppercase: Boolean = true,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = if (uppercase) text.uppercase() else text,
        modifier = modifier,
        style = ReEndTextStyles.heading(fontSize = fontSize, fontWeight = fontWeight),
        color = color,
        textAlign = textAlign,
        overflow = overflow,
        maxLines = maxLines,
    )
}

/**
 * Texto con `.ef-overline` (JetBrains Mono 11 sp, tracking 0.12em) en MAYÚSCULAS y
 * color `muted-foreground`, como la clase web.
 *
 * @param color color explícito; por defecto `mutedForeground`.
 */
@Composable
fun ReEndOverlineText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = ReEndType.overline,
    color: Color = ReEndTheme.colors.mutedForeground,
    fontWeight: FontWeight? = null,
    uppercase: Boolean = true,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = if (uppercase) text.uppercase() else text,
        modifier = modifier,
        style = ReEndTextStyles.overline(fontSize = fontSize, fontWeight = fontWeight),
        color = color,
        textAlign = textAlign,
        overflow = overflow,
        maxLines = maxLines,
    )
}
