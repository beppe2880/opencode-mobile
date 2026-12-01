package com.selios.reend.components.overlay

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/** Registration handle returned by [ReEndCommandPaletteShortcut.attach]. */
class ReEndCommandPaletteShortcutRegistration internal constructor(
    private val detach: () -> Unit,
) {
    private var disposed = false

    fun dispose() {
        if (disposed) return
        disposed = true
        detach()
    }
}

/** Pure Cmd/Ctrl+K predicate. */
internal fun isReEndCommandPaletteShortcut(
    key: Key,
    ctrlPressed: Boolean,
    metaPressed: Boolean,
): Boolean = key == Key.K && (ctrlPressed || metaPressed)

/**
 * Command Palette shortcut.
 *
 * The multiplatform library cannot attach to an Android `View`; the app shell binds
 * this predicate with `Modifier.onKeyEvent`. [attach] remains as a no-op handle so
 * host code can keep a single lifecycle shape.
 */
object ReEndCommandPaletteShortcut {

    fun matches(event: KeyEvent): Boolean =
        event.type == KeyEventType.KeyDown &&
            isReEndCommandPaletteShortcut(event.key, event.isCtrlPressed, event.isMetaPressed)

    fun attach(enabled: Boolean = true, onToggle: () -> Unit): ReEndCommandPaletteShortcutRegistration =
        ReEndCommandPaletteShortcutRegistration(detach = {})
}
