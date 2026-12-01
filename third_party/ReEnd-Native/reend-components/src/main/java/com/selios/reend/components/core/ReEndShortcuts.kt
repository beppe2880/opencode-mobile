package com.selios.reend.components.core

import android.os.Build
import android.view.KeyEvent
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalView

/**
 * Combinación de teclas normalizada, independiente de `KeyEvent`.
 *
 * Se compara con [reEndKeyStrokeMatches]; los eventos con `repeatCount > 0` no
 * coinciden para que un atajo se dispare una sola vez por pulsación.
 */
@Immutable
data class ReEndKeyStroke(
    val key: Key,
    val ctrl: Boolean = false,
    val meta: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
    val repeatCount: Int = 0,
)

/**
 * Atajo declarativo con acción.
 *
 * ```kotlin
 * val save = ReEndShortcut(Key.S, ctrl = true) { saveDocument() }
 * Row(Modifier.reEndShortcut(save)) { … }
 * ```
 *
 * @param key tecla principal.
 * @param ctrl exige Ctrl.
 * @param meta exige Meta/Cmd. Para servir a ambas plataformas crea dos atajos
 *   (o usa [ReEndShortcuts] con la lista).
 * @param shift exige Shift.
 * @param alt exige Alt.
 * @param enabled permite desactivar el atajo sin desmontarlo.
 * @param onTrigger acción al coincidir.
 */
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
        get() = ReEndKeyStroke(
            key = key,
            ctrl = ctrl,
            meta = meta,
            shift = shift,
            alt = alt,
        )

    /** `true` si [stroke] coincide y el atajo está habilitado. */
    fun matches(stroke: ReEndKeyStroke): Boolean = reEndShortcutMatches(this, stroke)
}

/**
 * Compara una combinación esperada con una pulsación real. Función pura:
 * no depende de Android para poder probarse en JVM.
 *
 * Reglas:
 * - la tecla y los cuatro modificadores deben coincidir exactamente;
 * - una pulsación repetida ([ReEndKeyStroke.repeatCount] > 0) no coincide.
 */
fun reEndKeyStrokeMatches(
    expected: ReEndKeyStroke,
    actual: ReEndKeyStroke,
): Boolean = expected.key == actual.key &&
    expected.ctrl == actual.ctrl &&
    expected.meta == actual.meta &&
    expected.shift == actual.shift &&
    expected.alt == actual.alt &&
    actual.repeatCount == 0

/** `true` si el atajo está habilitado y [stroke] coincide. */
fun reEndShortcutMatches(shortcut: ReEndShortcut, stroke: ReEndKeyStroke): Boolean =
    shortcut.enabled && reEndKeyStrokeMatches(shortcut.stroke, stroke)

/**
 * Convierte un `KeyEvent` de Compose/Android a [ReEndKeyStroke].
 *
 * Solo es válido en Android; la lógica testeable vive en [reEndKeyStrokeMatches].
 */
internal fun KeyEvent.toReEndKeyStroke(): ReEndKeyStroke = ReEndKeyStroke(
    key = Key(keyCode.toLong()),
    ctrl = isCtrlPressed,
    meta = isMetaPressed,
    shift = isShiftPressed,
    alt = isAltPressed,
    repeatCount = repeatCount,
)

/**
 * Añade un atajo al subárbol. Usa `onKeyEvent` (burbuja) para no robar la tecla
 * a un campo que la consuma antes; el evento se consume si el atajo coincide.
 *
 * ```kotlin
 * Column(Modifier.reEndShortcut(ReEndShortcut(Key.Escape) { close() })) { … }
 * ```
 *
 * El modificador solo recibe teclas mientras algún nodo del subárbol tenga foco.
 * Para atajos globales usa [ReEndShortcutHost].
 *
 * @param shortcut atajo a escuchar.
 * @param enabled desactiva el modificador; también respeta `shortcut.enabled`.
 */
fun Modifier.reEndShortcut(
    shortcut: ReEndShortcut,
    enabled: Boolean = true,
): Modifier = reEndShortcuts(listOf(shortcut), enabled)

/**
 * Variante para varios atajos, evaluados en orden; gana el primero que coincide.
 *
 * Permite registrar Ctrl y Cmd del mismo comando sin duplicar lógica:
 * `reEndShortcuts(listOf(ctrlS, cmdS))`.
 */
fun Modifier.reEndShortcuts(
    shortcuts: List<ReEndShortcut>,
    enabled: Boolean = true,
): Modifier {
    if (!enabled || shortcuts.none { it.enabled }) return this
    return onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        val stroke = event.nativeKeyEvent.toReEndKeyStroke()
        val shortcut = shortcuts.firstOrNull { reEndShortcutMatches(it, stroke) }
            ?: return@onKeyEvent false
        shortcut.onTrigger()
        true
    }
}

/** Handle idempotente para desregistrar un [ReEndShortcutHost] o [ReEndShortcuts.attach]. */
class ReEndShortcutRegistration internal constructor(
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
 * Registro global de atajos sobre una `View`, sin imponer `Activity` ni `Window`.
 *
 * Usa `View.addOnUnhandledKeyEventListener` (API 28+), igual que
 * `ReEndCommandPaletteShortcut`: recibe solo las teclas que ningún control consumió.
 * En API 26–27 devuelve un registro inerte; el host debe resolver el atajo en la
 * pantalla correspondiente.
 *
 * ```kotlin
 * val registration = ReEndShortcuts.attach(view, listOf(save, close))
 * // al desmontar:
 * registration.dispose()
 * ```
 */
object ReEndShortcuts {

    /** `true` si [shortcut] coincide con un `ACTION_DOWN` no repetido. */
    fun matches(shortcut: ReEndShortcut, event: KeyEvent): Boolean =
        event.action == KeyEvent.ACTION_DOWN &&
            reEndShortcutMatches(shortcut, event.toReEndKeyStroke())

    /**
     * Registra [shortcuts] en [view]. Devuelve un handle idempotente.
     * Si [enabled] es `false` o la API es < 28, no registra nada.
     */
    fun attach(
        view: View,
        shortcuts: List<ReEndShortcut>,
        enabled: Boolean = true,
    ): ReEndShortcutRegistration = attachReEndShortcutHandler(
        view = view,
        enabled = enabled,
    ) { event ->
        if (event.action != KeyEvent.ACTION_DOWN) return@attachReEndShortcutHandler false
        val stroke = event.toReEndKeyStroke()
        val shortcut = shortcuts.firstOrNull { reEndShortcutMatches(it, stroke) }
        if (shortcut != null) {
            shortcut.onTrigger()
            true
        } else {
            false
        }
    }
}

/**
 * Host de atajos globales dentro de la composición.
 *
 * Registra [shortcuts] en la vista raíz actual mediante `OnUnhandledKeyEventListener`
 * y pinta [content] en un [Box]. Es independiente de Command Palette y no necesita
 * foco: sirve para `Ctrl/Cmd+S`, `Escape`, etc. La lista se lee siempre actualizada
 * sin re-registrar el listener.
 *
 * ```kotlin
 * ReEndShortcutHost(
 *     shortcuts = listOf(
 *         ReEndShortcut(Key.S, ctrl = true) { save() },
 *         ReEndShortcut(Key.Escape) { close() },
 *     ),
 * ) {
 *     ScreenContent()
 * }
 * ```
 *
 * Limitación: `OnUnhandledKeyEventListener` requiere API 28; en 26–27 el host es
 * inerte y el atajo debe resolverse con [Modifier.reEndShortcut] o en la pantalla.
 *
 * @param shortcuts atajos activos; se evalúan en orden.
 * @param modifier modifier del contenedor.
 * @param enabled permite desactivar todo el host.
 * @param content contenido de la pantalla.
 */
@Composable
fun ReEndShortcutHost(
    shortcuts: List<ReEndShortcut>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val view = LocalView.current
    val currentShortcuts = rememberUpdatedState(shortcuts)

    DisposableEffect(view, enabled) {
        val registration = attachReEndShortcutHandler(
            view = view,
            enabled = enabled,
        ) { event ->
            if (event.action != KeyEvent.ACTION_DOWN) return@attachReEndShortcutHandler false
            val stroke = event.toReEndKeyStroke()
            val shortcut = currentShortcuts.value
                .firstOrNull { reEndShortcutMatches(it, stroke) }
            if (shortcut != null) {
                shortcut.onTrigger()
                true
            } else {
                false
            }
        }
        onDispose { registration.dispose() }
    }

    Box(modifier = modifier) {
        content()
    }
}

/** Implementación común de registro; compartida por el object y el host. */
private fun attachReEndShortcutHandler(
    view: View,
    enabled: Boolean,
    handler: (KeyEvent) -> Boolean,
): ReEndShortcutRegistration {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        return ReEndShortcutRegistration(detach = {})
    }
    val listener = View.OnUnhandledKeyEventListener { _, event ->
        handler(event)
    }
    view.addOnUnhandledKeyEventListener(listener)
    return ReEndShortcutRegistration(
        detach = { view.removeOnUnhandledKeyEventListener(listener) },
    )
}
