package com.selios.reend.components.overlay

import android.os.Build
import android.view.KeyEvent
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView

/**
 * Registro de [ReEndCommandPaletteShortcut.attach]. Llamar a [dispose] al desmontar la pantalla.
 */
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

/**
 * Predicado puro del atajo Cmd/Ctrl+K. Se separa del `KeyEvent` para poder probarlo sin Android.
 */
internal fun isReEndCommandPaletteShortcut(
    keyCode: Int,
    ctrlPressed: Boolean,
    metaPressed: Boolean,
): Boolean = keyCode == KeyEvent.KEYCODE_K && (ctrlPressed || metaPressed)

/**
 * Atajo global de Command Palette, sin imponer una `Activity`.
 *
 * Usa `View.addOnUnhandledKeyEventListener` sobre la vista raíz de Compose: recibe las
 * teclas que ningún control ha consumido (incluido Ctrl/Cmd+K) sin envolver el `Window`
 * ni el `Callback` de la Activity. El host puede usar [attach] con cualquier `View`
 * (por ejemplo, desde una app View-based) o [rememberReEndCommandPaletteShortcut] en Compose.
 *
 * Limitación: `OnUnhandledKeyEventListener` existe desde API 28; en API 26–27 el helper
 * no registra nada y el atajo debe resolverse en la pantalla correspondiente.
 */
object ReEndCommandPaletteShortcut {

    /** `true` si el evento es un ACTION_DOWN de Ctrl/Cmd+K sin repetición. */
    fun matches(event: KeyEvent): Boolean =
        event.action == KeyEvent.ACTION_DOWN &&
            event.repeatCount == 0 &&
            isReEndCommandPaletteShortcut(
                keyCode = event.keyCode,
                ctrlPressed = event.isCtrlPressed,
                metaPressed = event.isMetaPressed,
            )

    /**
     * Registra el atajo en [view]. Devuelve un handle idempotente para desregistrarlo.
     * En API < 28 devuelve un registro inerte.
     */
    fun attach(
        view: View,
        enabled: Boolean = true,
        onToggle: () -> Unit,
    ): ReEndCommandPaletteShortcutRegistration {
        if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return ReEndCommandPaletteShortcutRegistration(detach = {})
        }
        val listener = View.OnUnhandledKeyEventListener { _, event ->
            if (matches(event)) {
                onToggle()
                true
            } else {
                false
            }
        }
        view.addOnUnhandledKeyEventListener(listener)
        return ReEndCommandPaletteShortcutRegistration(
            detach = { view.removeOnUnhandledKeyEventListener(listener) },
        )
    }
}

/**
 * Registra Ctrl/Cmd+K mientras el composable esté en pantalla.
 *
 * Debe llamarse fuera de [ReEndCommandPalette] (el palette solo se compone cuando está
 * abierto, así que no puede capturar la tecla que lo abre):
 *
 * ```kotlin
 * val open = remember { mutableStateOf(false) }
 * rememberReEndCommandPaletteShortcut { open.value = !open.value }
 * if (open.value) ReEndCommandPalette(open = true, onOpenChange = { open.value = it }, groups = groups)
 * ```
 *
 * @param enabled permite desactivar el atajo (por ejemplo en pantallas de edición).
 */
@Composable
fun rememberReEndCommandPaletteShortcut(
    enabled: Boolean = true,
    onToggle: () -> Unit,
) {
    val view = LocalView.current
    val currentOnToggle by rememberUpdatedState(onToggle)
    DisposableEffect(view, enabled) {
        val registration = ReEndCommandPaletteShortcut.attach(
            view = view,
            enabled = enabled,
            onToggle = { currentOnToggle() },
        )
        onDispose { registration.dispose() }
    }
}
