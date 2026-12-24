package io.github.beppe2880.opencodemobile.core.ui.text

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString

/**
 * Longest line drawn without wrapping. Compose cannot measure a layout wider than about
 * 262,000 px (`Constraints`), which a line of minified code or an inline SVG reaches at a few
 * tens of thousands of monospace characters: measuring it throws and closes the app. Longer
 * lines are cut and end with [LINE_CUT_MARK]; even at the largest font scale the cut line stays
 * far below the limit. Counted in monospace cells: a wide character, such as an ideograph, is two.
 */
const val MAX_UNWRAPPED_LINE_CHARS = 2_000

/** Appended to a line cut by [clipUnwrapped]. */
const val LINE_CUT_MARK = " …"

/** Monospace cells this character can take: beyond the Latin, Greek, Cyrillic and Arabic blocks it can be two. */
internal fun Char.cells(): Int = if (code >= 0x1100) 2 else 1

/** This line cut to [max] cells plus [LINE_CUT_MARK] when longer, never splitting a surrogate pair. */
fun String.clipUnwrapped(max: Int = MAX_UNWRAPPED_LINE_CHARS): String =
    if (!isClippedUnwrapped(max)) this else substring(0, cutIndex(this, max)) + LINE_CUT_MARK

/** Whether [clipUnwrapped] cuts this line. */
fun String.isClippedUnwrapped(max: Int = MAX_UNWRAPPED_LINE_CHARS): Boolean = cutIndex(this, max) < length

/** As [String.clipUnwrapped], keeping the styles of the part that stays. */
fun AnnotatedString.clipUnwrapped(max: Int = MAX_UNWRAPPED_LINE_CHARS): AnnotatedString =
    if (!text.isClippedUnwrapped(max)) {
        this
    } else {
        buildAnnotatedString {
            append(subSequence(0, cutIndex(text, max)))
            append(LINE_CUT_MARK)
        }
    }

/** Where [text] passes [max] cells; its length when it does not. */
private fun cutIndex(text: String, max: Int): Int {
    var cells = 0
    for (index in text.indices) {
        cells += text[index].cells()
        if (cells > max) return if (index > 0 && text[index - 1].isHighSurrogate()) index - 1 else index
    }
    return text.length
}
