package com.selios.reend.components.overlay

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.reEndTween

/** Radio por defecto de `backdrop-blur-[4px]` / `backdrop-blur-sm`. */
val ReEndBackdropBlurRadius: Dp = 4.dp

/**
 * `true` cuando la plataforma puede crear un `RenderEffect` real (Android 12 / API 31+).
 *
 * En versiones anteriores el blur nativo no existe: los overlays siguen funcionando con su
 * scrim, pero sin desenfoque. Consulta `ReEnd-Native/docs/05-LIMITATIONS.md`.
 */
fun reEndSupportsBackdropBlur(): Boolean = reEndSupportsBackdropBlur(Build.VERSION.SDK_INT)

internal fun reEndSupportsBackdropBlur(sdkInt: Int): Boolean =
    sdkInt >= Build.VERSION_CODES.S

/**
 * Desenfoca **el propio contenido** al que se aplica, no la ventana ni un `Dialog` ajeno.
 *
 * Es la primitiva que usa [ReEndBackdropBlur] y la que permite reproducir
 * `backdrop-filter: blur()` de la web: coloca el contenido de la app dentro de
 * [ReEndOverlayHost] y este modifier se encarga del resto.
 *
 * En Android < 12 es un no-op seguro. Para animar la aparición usa [ReEndBackdropBlur].
 *
 * @param radius radio del desenfoque; `4.dp` equivale a `backdrop-blur-[4px]`.
 * @param visible permite desactivarlo sin cambiar la composición.
 */
fun Modifier.reEndBackdropBlur(
    radius: Dp = ReEndBackdropBlurRadius,
    visible: Boolean = true,
): Modifier {
    if (!visible || radius <= 0.dp || !reEndSupportsBackdropBlur()) return this
    return graphicsLayer {
        val radiusPx = radius.toPx()
        renderEffect = BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
    }
}

/**
 * Envuelve [content] y le aplica un `backdrop-blur` real cuando [visible] es `true`.
 *
 * Usa `graphicsLayer { renderEffect = BlurEffect(radius, radius, TileMode.Clamp) }`.
 * El radio se anima con la duración `normal` del tema y respeta
 * `ReEndTheme.reduceMotion`; en Android < 12 no se aplica ningún efecto.
 *
 * Normalmente no necesitas llamarlo: [ReEndOverlayHost] ya envuelve el contenido de la app.
 * Úsalo directamente si quieres desenfocar una región concreta (por ejemplo, un panel bajo
 * un popover propio).
 *
 * @param visible activa o desactiva el efecto.
 * @param radius radio en dp; por defecto [ReEndBackdropBlurRadius].
 * @param enabled permite desactivar el efecto por configuración sin desmontar el contenido.
 */
@Composable
fun ReEndBackdropBlur(
    visible: Boolean,
    modifier: Modifier = Modifier,
    radius: Dp = ReEndBackdropBlurRadius,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val targetRadius =
        if (visible && enabled && reEndSupportsBackdropBlur()) radius.value.coerceAtLeast(0f) else 0f
    val animatedRadius by animateFloatAsState(
        targetValue = targetRadius,
        animationSpec = reEndTween(ReEndDuration.normal, ReEndEasing.cssEase),
        label = "reEndBackdropBlur",
    )
    val radiusPx = with(density) { animatedRadius.dp.toPx() }

    Box(
        modifier = modifier.graphicsLayer {
            if (radiusPx > 0.01f && reEndSupportsBackdropBlur()) {
                renderEffect = BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
            } else {
                renderEffect = null
            }
        },
        content = content,
    )
}

/**
 * Estado compartido entre [ReEndOverlayHost] y los overlays *in-app*.
 *
 * Cada overlay registrado aporta su radio de blur; el host usa el mayor. El contador
 * permite anidar overlays (un diálogo sobre otro) sin que el primero que se cierre
 * desactive el desenfoque del resto.
 *
 * Además de los componentes que se registran solos, un overlay propio puede activar el
 * blur con [show] y desactivarlo con [hide].
 */
@Stable
class ReEndOverlayHostState {
    private val requests = mutableStateMapOf<Any, Dp>()
    private var manualVisible by mutableStateOf(false)
    private var manualBlurRadius by mutableStateOf(ReEndBackdropBlurRadius)

    /** Número de overlays activos (automáticos + manual). */
    val overlayCount: Int get() = requests.size + if (manualVisible) 1 else 0

    /** `true` si hay al menos un overlay activo dentro del host. */
    val isOverlayOpen: Boolean get() = manualVisible || requests.isNotEmpty()

    /** Radio solicitado por los overlays activos, o `null` si no hay ninguno. */
    val requestedBlurRadius: Dp?
        get() = buildList {
            addAll(requests.values)
            if (manualVisible) add(manualBlurRadius)
        }.maxByOrNull { it.value }

    /**
     * Activa manualmente el blur del host para un overlay que no es
     * [ReEndDialog] / [ReEndCommandPalette] (por ejemplo, un popover propio).
     *
     * @param blurRadius radio solicitado; por defecto [ReEndBackdropBlurRadius].
     */
    fun show(blurRadius: Dp = ReEndBackdropBlurRadius) {
        manualBlurRadius = blurRadius.coerceAtLeast(0.dp)
        manualVisible = true
    }

    /** Desactiva la petición manual de [show]. */
    fun hide() {
        manualVisible = false
    }

    internal fun onOverlayEnter(token: Any, blurRadius: Dp) {
        requests[token] = blurRadius.coerceAtLeast(0.dp)
    }

    internal fun onOverlayExit(token: Any) {
        requests.remove(token)
    }
}

/** Crea y recuerda un [ReEndOverlayHostState]. */
@Composable
fun rememberReEndOverlayHostState(): ReEndOverlayHostState =
    remember { ReEndOverlayHostState() }

/** Host activo, o `null` si el consumidor no usa [ReEndOverlayHost]. */
val LocalReEndOverlayHost = staticCompositionLocalOf<ReEndOverlayHostState?> { null }

/**
 * Host de overlays con `backdrop-blur` real.
 *
 * Compón el contenido de la app dentro de [content] y los overlays que quieras mostrar
 * **encima y sin desenfocar** dentro de [overlay]. El host desenfoca [content] mientras
 * haya un overlay *in-app* abierto ([ReEndDialog] / [ReEndCommandPalette] con
 * `inAppOverlay = true`), o mientras lo indique un `ReEndOverlayHostState` con registros
 * manuales.
 *
 * Ejemplo:
 * ```kotlin
 * val hostState = rememberReEndOverlayHostState()
 * ReEndOverlayHost(state = hostState) {
 *     AppContent()
 * } overlayScope@{
 *     if (dialogOpen) {
 *         ReEndDialog(
 *             onDismissRequest = { dialogOpen = false },
 *             inAppOverlay = true,
 *         ) { ... }
 *     }
 *     if (paletteOpen) {
 *         ReEndCommandPalette(
 *             open = true,
 *             onOpenChange = { paletteOpen = it },
 *             groups = groups,
 *             inAppOverlay = true,
 *         )
 *     }
 * }
 * ```
 *
 * Los overlays **deben colocarse en [overlay]**. Si se componen dentro de [content] también
 * se desenfocarían, porque el blur se aplica a toda la capa de contenido.
 *
 * @param modifier modifier del host (ocupa todo el espacio disponible).
 * @param state estado compartido; usa [rememberReEndOverlayHostState].
 * @param blurRadius radio de reserva cuando no hay ningún overlay que solicite uno.
 * @param blurEnabled desactiva el blur conservando overlays y scrims.
 * @param content capa de la app que se desenfoca.
 * @param overlay capa superior con los overlays y sus scrims.
 */
@Composable
fun ReEndOverlayHost(
    modifier: Modifier = Modifier,
    state: ReEndOverlayHostState = rememberReEndOverlayHostState(),
    blurRadius: Dp = ReEndBackdropBlurRadius,
    blurEnabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val requestedRadius = state.requestedBlurRadius ?: blurRadius

    CompositionLocalProvider(LocalReEndOverlayHost provides state) {
        Box(modifier = modifier.fillMaxSize()) {
            ReEndBackdropBlur(
                visible = state.isOverlayOpen,
                modifier = Modifier.fillMaxSize(),
                radius = requestedRadius,
                enabled = blurEnabled,
            ) {
                content()
            }
            overlay()
        }
    }
}

/**
 * Registra el overlay actual en el [ReEndOverlayHost] más cercano (si existe) y lo da de
 * baja al salir de la composición. Es el mecanismo que activa el blur automáticamente.
 *
 * Sin host es un no-op: los componentes con `inAppOverlay = true` se siguen renderizando
 * en línea, pero sin desenfoque.
 */
@Composable
internal fun ReEndInAppOverlayEffect(blurRadius: Dp = ReEndBackdropBlurRadius) {
    val host = LocalReEndOverlayHost.current
    val token = remember { Any() }
    DisposableEffect(host, token, blurRadius) {
        host?.onOverlayEnter(token, blurRadius)
        onDispose { host?.onOverlayExit(token) }
    }
}
