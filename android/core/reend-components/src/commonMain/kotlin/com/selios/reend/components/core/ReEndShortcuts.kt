package com.selios.reend.components.core

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type

/** Normalized key combination, independent of the platform event. */
@Immutable
data class ReEndKeyStroke(
    val key: Key,
    val ctrl: Boolean = false,
    val meta: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
    val repeatCount: Int = 0,
)

/** Declarative shortcut with an action. */
@Immutable
class ReEndShortcut(
    val key: Key,
    val ctrl: Boolean = false,
    val meta: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
    val enabled: Boolean = true,
    val onTrigger: () -> Unit,
) {
    val stroke: ReEndKeyStroke
        get() = ReEndKeyStroke(key, ctrl, meta, shift, alt)

    fun matches(stroke: ReEndKeyStroke): Boolean = reEndShortcutMatches(this, stroke)
}

/** Pure matcher used by tests and the Compose modifier. */
fun reEndKeyStrokeMatches(expected: ReEndKeyStroke, actual: ReEndKeyStroke): Boolean =
    expected.key == actual.key &&
        expected.ctrl == actual.ctrl &&
        expected.meta == actual.meta &&
        expected.shift == actual.shift &&
        expected.alt == actual.alt &&
        actual.repeatCount == 0

fun reEndShortcutMatches(shortcut: ReEndShortcut, stroke: ReEndKeyStroke): Boolean =
    shortcut.enabled && reEndKeyStrokeMatches(shortcut.stroke, stroke)

internal fun KeyEvent.toReEndKeyStroke(): ReEndKeyStroke = ReEndKeyStroke(
    key = key,
    ctrl = isCtrlPressed,
    meta = isMetaPressed,
    shift = isShiftPressed,
    alt = isAltPressed,
)

fun Modifier.reEndShortcut(shortcut: ReEndShortcut, enabled: Boolean = true): Modifier =
    reEndShortcuts(listOf(shortcut), enabled)

fun Modifier.reEndShortcuts(shortcuts: List<ReEndShortcut>, enabled: Boolean = true): Modifier {
    if (!enabled || shortcuts.none { it.enabled }) return this
    return onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        val stroke = event.toReEndKeyStroke()
        val shortcut = shortcuts.firstOrNull { reEndShortcutMatches(it, stroke) }
            ?: return@onKeyEvent false
        shortcut.onTrigger()
        true
    }
}

/** Idempotent handle for hosts that register shortcuts outside composition. */
class ReEndShortcutRegistration internal constructor(private val detach: () -> Unit) {
    private var disposed = false

    fun dispose() {
        if (disposed) return
        disposed = true
        detach()
    }
}

/** Shortcut host scoped to the focused subtree. */
@Composable
fun ReEndShortcutHost(
    shortcuts: List<ReEndShortcut>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.reEndShortcuts(shortcuts, enabled)) {
        content()
    }
}
