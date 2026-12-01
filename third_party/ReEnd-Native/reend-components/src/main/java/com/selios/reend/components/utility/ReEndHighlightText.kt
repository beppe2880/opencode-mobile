package com.selios.reend.components.utility

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.rgb

/**
 * Color de fondo de `<mark>` / `.search-highlight`.
 *
 * ```css
 * mark, .search-highlight { background: rgba(255, 212, 41, 0.2); }
 * .light mark { background: rgba(255, 180, 0, 0.15); }
 * ```
 *
 * @param colors paleta activa; se usa [ReEndColors.isDark] para elegir el valor.
 */
fun reEndHighlightBackgroundColor(colors: ReEndColors = ReEndColors.Dark): Color =
    if (colors.isDark) rgb(255, 212, 41, 0.2f) else rgb(255, 180, 0, 0.15f)

/**
 * Rangos de coincidencia de [query] dentro de [text], para resaltar búsquedas.
 *
 * Las coincidencias son **no solapadas** y se devuelven en orden ascendente, como el
 * `indexOf` repetido de un buscador. [ignoreCase] replica el comportamiento habitual de
 * búsqueda (`true` por defecto).
 *
 * ```kotlin
 * reEndFindHighlightRanges("Endfield y endfield", "endfield")
 * // [0..7, 12..19]
 * ```
 *
 * @return lista vacía si [query] está en blanco, [text] está vacío o no hay coincidencias.
 */
fun reEndFindHighlightRanges(
    text: String,
    query: String,
    ignoreCase: Boolean = true,
): List<IntRange> {
    if (text.isEmpty() || query.isBlank()) return emptyList()
    val ranges = mutableListOf<IntRange>()
    var start = 0
    while (start <= text.length - query.length) {
        val index = text.indexOf(query, startIndex = start, ignoreCase = ignoreCase)
        if (index < 0) break
        ranges += index until (index + query.length)
        start = index + query.length
    }
    return ranges
}

/**
 * Normaliza [ranges] para pintar un [AnnotatedString]: recorta a `0..lastIndex`,
 * descarta rangos inválidos/vacíos y fusiona los que se solapan o son contiguos.
 *
 * Es útil cuando el consumidor aporta offsets de un motor de búsqueda distinto y no
 * quiere que dos spans superpuestos generen artefactos de color.
 */
fun reEndMergeHighlightRanges(
    ranges: Iterable<IntRange>,
    textLength: Int,
): List<IntRange> {
    if (textLength <= 0) return emptyList()
    val lastIndex = textLength - 1
    val cleaned = ranges
        .map { it.first.coerceAtLeast(0)..it.last.coerceAtMost(lastIndex) }
        .filter { it.first <= it.last }
        .sortedBy { it.first }

    val merged = mutableListOf<IntRange>()
    for (range in cleaned) {
        val previous = merged.lastOrNull()
        if (previous != null && range.first <= previous.last + 1) {
            merged[merged.lastIndex] = previous.first..maxOf(previous.last, range.last)
        } else {
            merged += range
        }
    }
    return merged
}

/**
 * Construye el texto resaltado con [SpanStyle] (fondo + color de acento).
 *
 * Es la parte pura de [ReEndHighlightText]; los rangos se normalizan antes de aplicar
 * los spans. Sin rangos devuelve el texto plano.
 *
 * @param text texto completo.
 * @param ranges rangos 0-based inclusivos a resaltar.
 * @param highlightColor color del texto resaltado (por defecto `primary`).
 * @param highlightBackground fondo del resaltado ([reEndHighlightBackgroundColor]).
 */
fun buildReEndHighlightedText(
    text: String,
    ranges: Iterable<IntRange>,
    highlightColor: Color,
    highlightBackground: Color,
): AnnotatedString {
    val normalized = reEndMergeHighlightRanges(ranges, text.length)
    if (normalized.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        val style = SpanStyle(color = highlightColor, background = highlightBackground)
        normalized.forEach { range ->
            addStyle(style, range.first, range.last + 1)
        }
    }
}

/**
 * Texto con resaltado de búsqueda — equivalente nativo de `<mark>` /
 * `.search-highlight` (`utilities.css` §9.1).
 *
 * Fondo amarillo al 20 % (15 % en light) y texto `primary`, sin radio, como el CSS.
 * Puede resaltar todas las apariciones de [query] o los [ranges] explícitos (se
 * combinan si se pasan ambos).
 *
 * ```kotlin
 * ReEndHighlightText(
 *     text = "Search results for Arknights Endfield",
 *     query = "endfield",
 * )
 *
 * // <mark> de un solo fragmento (contenido ya conocido como coincidencia)
 * ReEndMark("Arknights Endfield")
 * ```
 *
 * Nota de paridad: el `padding: 0 2px` de `mark` no existe a nivel de span en Compose;
 * si se necesita separación visual, envuelve el texto o usa espacios finos.
 *
 * @param text texto completo a mostrar.
 * @param query término a resaltar (todas las apariciones); `null` no resalta nada.
 * @param ranges rangos adicionales (0-based, inclusivos) para resaltar.
 * @param style estilo base del párrafo.
 * @param color color del texto no resaltado.
 * @param highlightColor color del texto resaltado; por defecto `primary`.
 * @param highlightBackground fondo del resaltado; por defecto según dark/light.
 * @param ignoreCase si la búsqueda de [query] ignora mayúsculas.
 */
@Composable
fun ReEndHighlightText(
    text: String,
    modifier: Modifier = Modifier,
    query: String? = null,
    ranges: List<IntRange> = emptyList(),
    style: TextStyle = ReEndTheme.typography.body,
    color: Color = ReEndTheme.colors.foreground,
    highlightColor: Color = ReEndTheme.colors.primary,
    highlightBackground: Color = reEndHighlightBackgroundColor(ReEndTheme.colors),
    ignoreCase: Boolean = true,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
) {
    val queryRanges = query
        ?.takeIf { it.isNotBlank() }
        ?.let { reEndFindHighlightRanges(text, it, ignoreCase) }
        .orEmpty()
    val annotated = buildReEndHighlightedText(
        text = text,
        ranges = queryRanges + ranges,
        highlightColor = highlightColor,
        highlightBackground = highlightBackground,
    )
    Text(
        text = annotated,
        modifier = modifier,
        style = style,
        color = color,
        textAlign = textAlign,
        overflow = overflow,
        maxLines = maxLines,
    )
}

/**
 * Fragmento `<mark>`: resalta **todo** el texto con el fondo de búsqueda.
 *
 * Es el equivalente directo de `<mark className="bg-primary/20 text-primary px-0.5">`.
 * Para resaltar solo coincidencias dentro de una frase usa [ReEndHighlightText].
 */
@Composable
fun ReEndMark(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = ReEndTheme.typography.body,
    color: Color = ReEndTheme.colors.foreground,
    highlightColor: Color = ReEndTheme.colors.primary,
    highlightBackground: Color = reEndHighlightBackgroundColor(ReEndTheme.colors),
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
) {
    ReEndHighlightText(
        text = text,
        modifier = modifier,
        ranges = if (text.isEmpty()) emptyList() else listOf(text.indices),
        style = style,
        color = color,
        highlightColor = highlightColor,
        highlightBackground = highlightBackground,
        textAlign = textAlign,
        overflow = overflow,
        maxLines = maxLines,
    )
}
