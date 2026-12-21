package io.github.beppe2880.opencodemobile.core.ui.text

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString

/**
 * Longest line drawn without wrapping. Compose cannot measure a layout wider than about
 * 262,000 px (`Constraints`), which a line of minified code or an inline SVG reaches at a few
 * tens of thousands of monospace characters: measuring it throws and closes the app. Longer
 * lines are cut and end with [LINE_CUT_MARK]; even at the largest font scale the cut line stays
 * far below the limit.
 */
const val MAX_UNWRAPPED_LINE_CHARS = 2_000

/** Appended to a line cut by [clipUnwrapped]. */
const val LINE_CUT_MARK = " …"

/** This line cut to [max] characters plus [LINE_CUT_MARK] when longer, never splitting a surrogate pair. */
fun String.clipUnwrapped(max: Int = MAX_UNWRAPPED_LINE_CHARS): String =
    if (length <= max) this else substring(0, cutIndex(this, max)) + LINE_CUT_MARK

/** As [String.clipUnwrapped], keeping the styles of the part that stays. */
fun AnnotatedString.clipUnwrapped(max: Int = MAX_UNWRAPPED_LINE_CHARS): AnnotatedString =
    if (length <= max) {
        this
    } else {
        buildAnnotatedString {
            append(subSequence(0, cutIndex(text, max)))
            append(LINE_CUT_MARK)
        }
    }

private fun cutIndex(text: CharSequence, max: Int): Int = if (max > 0 && text[max - 1].isHighSurrogate()) max - 1 else max
