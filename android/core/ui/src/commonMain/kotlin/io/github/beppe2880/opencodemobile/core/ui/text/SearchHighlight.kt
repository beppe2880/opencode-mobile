package io.github.beppe2880.opencodemobile.core.ui.text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme

/**
 * [text] lowercased and without accents, one character per input character (é and É become e,
 * Ñ becomes n, ü u, ç c, ø o), so a folded match index is an index of the original text.
 * Latin-1 Supplement and Latin Extended-A are mapped; other scripts only lower their case.
 */
fun searchFold(text: String): String = buildString(text.length) {
    for (c in text) append(FOLDED[c] ?: c.lowercaseChar())
}

/** The non-overlapping ranges of the folded [needle] in [text], left to right; none for an empty needle. */
fun searchRanges(text: String, needle: String): List<IntRange> {
    if (needle.isEmpty() || text.length < needle.length) return emptyList()
    val folded = searchFold(text)
    val out = ArrayList<IntRange>()
    var from = 0
    while (true) {
        val at = folded.indexOf(needle, from)
        if (at < 0) return out
        out.add(at until at + needle.length)
        from = at + needle.length
    }
}

/**
 * Search matches to mark in one text: every occurrence of [needle] (already [searchFold]ed) takes
 * [match]; the occurrence numbered [current] (0-based, -1 for none) takes [currentMatch].
 */
@Immutable
data class TextHighlight(
    val needle: String,
    val current: Int,
    val match: SpanStyle,
    val currentMatch: SpanStyle,
)

/** [text] with the matches of [highlight] marked; [text] itself without one or without matches. */
fun highlighted(text: AnnotatedString, highlight: TextHighlight?): AnnotatedString {
    if (highlight == null) return text
    val ranges = searchRanges(text.text, highlight.needle)
    if (ranges.isEmpty()) return text
    return AnnotatedString.Builder(text).apply {
        ranges.forEachIndexed { index, range ->
            addStyle(if (index == highlight.current) highlight.currentMatch else highlight.match, range.first, range.last + 1)
        }
    }.toAnnotatedString()
}

/** [text] with the matches of [highlight] marked. */
fun highlighted(text: String, highlight: TextHighlight?): AnnotatedString = highlighted(AnnotatedString(text), highlight)

/**
 * The search highlight styles of the theme, told apart by strength rather than hue, so they read
 * in light and dark themes alike: matches on a light tint of the warning color, the current match
 * filled with the full color and black or white text, whichever reads better on it.
 */
@Composable
fun rememberSearchHighlightStyles(): Pair<SpanStyle, SpanStyle> {
    val warning = OcTheme.colors.warning
    return remember(warning) {
        val fill = warning.fg
        val ink = if (fill.luminance() > 0.4f) Color.Black else Color.White
        SpanStyle(background = fill.copy(alpha = MATCH_TINT)) to SpanStyle(background = fill, color = ink)
    }
}

/** Opacity of the warning color behind matches other than the current one. */
private const val MATCH_TINT = 0.28f

/** Accented letters of U+00C0..U+017F and their folded form; others only keep `Char.lowercaseChar()`. */
private val FOLDED: Map<Char, Char> = mapOf(

    '\u00C0' to 'a', '\u00C1' to 'a', '\u00C2' to 'a', '\u00C3' to 'a', '\u00C4' to 'a', '\u00C5' to 'a', '\u00C7' to 'c', '\u00C8' to 'e',
    '\u00C9' to 'e', '\u00CA' to 'e', '\u00CB' to 'e', '\u00CC' to 'i', '\u00CD' to 'i', '\u00CE' to 'i', '\u00CF' to 'i', '\u00D1' to 'n',
    '\u00D2' to 'o', '\u00D3' to 'o', '\u00D4' to 'o', '\u00D5' to 'o', '\u00D6' to 'o', '\u00D8' to 'o', '\u00D9' to 'u', '\u00DA' to 'u',
    '\u00DB' to 'u', '\u00DC' to 'u', '\u00DD' to 'y', '\u00E0' to 'a', '\u00E1' to 'a', '\u00E2' to 'a', '\u00E3' to 'a', '\u00E4' to 'a',
    '\u00E5' to 'a', '\u00E7' to 'c', '\u00E8' to 'e', '\u00E9' to 'e', '\u00EA' to 'e', '\u00EB' to 'e', '\u00EC' to 'i', '\u00ED' to 'i',
    '\u00EE' to 'i', '\u00EF' to 'i', '\u00F1' to 'n', '\u00F2' to 'o', '\u00F3' to 'o', '\u00F4' to 'o', '\u00F5' to 'o', '\u00F6' to 'o',
    '\u00F8' to 'o', '\u00F9' to 'u', '\u00FA' to 'u', '\u00FB' to 'u', '\u00FC' to 'u', '\u00FD' to 'y', '\u00FF' to 'y', '\u0100' to 'a',
    '\u0101' to 'a', '\u0102' to 'a', '\u0103' to 'a', '\u0104' to 'a', '\u0105' to 'a', '\u0106' to 'c', '\u0107' to 'c', '\u0108' to 'c',
    '\u0109' to 'c', '\u010A' to 'c', '\u010B' to 'c', '\u010C' to 'c', '\u010D' to 'c', '\u010E' to 'd', '\u010F' to 'd', '\u0112' to 'e',
    '\u0113' to 'e', '\u0114' to 'e', '\u0115' to 'e', '\u0116' to 'e', '\u0117' to 'e', '\u0118' to 'e', '\u0119' to 'e', '\u011A' to 'e',
    '\u011B' to 'e', '\u011C' to 'g', '\u011D' to 'g', '\u011E' to 'g', '\u011F' to 'g', '\u0120' to 'g', '\u0121' to 'g', '\u0122' to 'g',
    '\u0123' to 'g', '\u0124' to 'h', '\u0125' to 'h', '\u0128' to 'i', '\u0129' to 'i', '\u012A' to 'i', '\u012B' to 'i', '\u012C' to 'i',
    '\u012D' to 'i', '\u012E' to 'i', '\u012F' to 'i', '\u0134' to 'j', '\u0135' to 'j', '\u0136' to 'k', '\u0137' to 'k', '\u0139' to 'l',
    '\u013A' to 'l', '\u013B' to 'l', '\u013C' to 'l', '\u013D' to 'l', '\u013E' to 'l', '\u0143' to 'n', '\u0144' to 'n', '\u0145' to 'n',
    '\u0146' to 'n', '\u0147' to 'n', '\u0148' to 'n', '\u014C' to 'o', '\u014D' to 'o', '\u014E' to 'o', '\u014F' to 'o', '\u0150' to 'o',
    '\u0151' to 'o', '\u0154' to 'r', '\u0155' to 'r', '\u0156' to 'r', '\u0157' to 'r', '\u0158' to 'r', '\u0159' to 'r', '\u015A' to 's',
    '\u015B' to 's', '\u015C' to 's', '\u015D' to 's', '\u015E' to 's', '\u015F' to 's', '\u0160' to 's', '\u0161' to 's', '\u0162' to 't',
    '\u0163' to 't', '\u0164' to 't', '\u0165' to 't', '\u0168' to 'u', '\u0169' to 'u', '\u016A' to 'u', '\u016B' to 'u', '\u016C' to 'u',
    '\u016D' to 'u', '\u016E' to 'u', '\u016F' to 'u', '\u0170' to 'u', '\u0171' to 'u', '\u0172' to 'u', '\u0173' to 'u', '\u0174' to 'w',
    '\u0175' to 'w', '\u0176' to 'y', '\u0177' to 'y', '\u0178' to 'y', '\u0179' to 'z', '\u017A' to 'z', '\u017B' to 'z', '\u017C' to 'z',
    '\u017D' to 'z', '\u017E' to 'z',
)
