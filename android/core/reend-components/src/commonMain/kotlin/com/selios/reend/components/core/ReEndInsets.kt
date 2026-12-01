package com.selios.reend.components.core

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Aplica los insets de *safe area* como padding, replicando
 * `env(safe-area-inset-*)` / `var(--safe-*)` de la web.
 *
 * En Android se apoya en [WindowInsets.safeDrawing], que incluye barras de sistema,
 * cutout (notch) y, en algunos hosts, el IME. Es un no-op cuando los insets son cero
 * (por ejemplo, un `Dialog` que no es edge-to-edge), así que es seguro añadirlo siempre.
 *
 * Uso típico en overlays anclados a los bordes:
 * ```kotlin
 * Box(Modifier.fillMaxSize().reEndSafeArea()) { ... }
 *
 * // Solo los lados que importan (hoja inferior).
 * Modifier.reEndSafeArea(sides = WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
 * ```
 *
 * @param windowInsets insets a aplicar; por defecto [WindowInsets.safeDrawing].
 * @param sides lados a consumir; por defecto todos
 *   ([WindowInsetsSides.Horizontal] + [WindowInsetsSides.Vertical]).
 */
@Composable
fun Modifier.reEndSafeArea(
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    sides: WindowInsetsSides = WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical,
): Modifier = windowInsetsPadding(windowInsets.only(sides))
