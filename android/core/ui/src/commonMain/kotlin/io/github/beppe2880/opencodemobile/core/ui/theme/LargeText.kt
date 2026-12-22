package io.github.beppe2880.opencodemobile.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity

/** Layouts fit side by side up to this font scale. */
private const val LARGE_TEXT_SCALE = 1.3f

/**
 * Whether the text is larger than the usual sizes (the iOS accessibility sizes, the top of the
 * Android font size setting), the interface size of the settings included: what sits side by side
 * then stacks, so nothing is cut.
 */
@Composable
@ReadOnlyComposable
fun isLargeText(): Boolean = LocalDensity.current.fontScale * OcTheme.mono.scale > LARGE_TEXT_SCALE
