package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Draws a fenced block from its source; `closed` is false while it is still streaming. */
typealias FenceContent = @Composable (source: String, closed: Boolean) -> Unit

/**
 * What [OcMarkdown] draws instead of the code of a fenced block, by language in lower case. The
 * app provides them for blocks that belong to other features. The source comes from a model or
 * from anything it read: never act on it without asking the user.
 */
val LocalFenceContent = staticCompositionLocalOf<Map<String, FenceContent>> { emptyMap() }
