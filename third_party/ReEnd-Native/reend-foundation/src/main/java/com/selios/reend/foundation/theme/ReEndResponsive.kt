package com.selios.reend.foundation.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Clase de tamaño resuelta a partir de los breakpoints de [ReEndBreakpoint].
 *
 * La nomenclatura sigue los tokens (`--bp-*`) y no los prefijos Tailwind:
 * `Mobile < 480`, `Tablet < 768`, `Laptop < 1024`, `Desktop < 1280`,
 * `Wide >= 1280` (hasta 1536 se considera `Desktop` y a partir de ahí `Wide`).
 */
enum class ReEndBreakpointClass {
    Mobile,
    Tablet,
    Laptop,
    Desktop,
    Wide,
}

/**
 * Resuelve la [ReEndBreakpointClass] para un ancho en dp.
 *
 * Es una función pura y estable, apta para tests y para usar fuera de composición
 * (por ejemplo, al decidir cuántas columnas pintar en un `LazyVerticalGrid`).
 *
 * Los umbrales son los tokens nativos: 480/768/1024/1280/1536 dp. Un ancho
 * negativo se trata como `Mobile`.
 */
fun reEndBreakpointFor(width: Dp): ReEndBreakpointClass = when {
    width < ReEndBreakpoint.mobile -> ReEndBreakpointClass.Mobile
    width < ReEndBreakpoint.tablet -> ReEndBreakpointClass.Tablet
    width < ReEndBreakpoint.laptop -> ReEndBreakpointClass.Laptop
    width < ReEndBreakpoint.desktop -> ReEndBreakpointClass.Desktop
    else -> ReEndBreakpointClass.Wide
}

/**
 * `true` cuando el ancho es menor que [breakpoint].
 *
 * Por defecto usa 768 dp (el mismo umbral que `ReEndNavSidebar`), pero se puede
 * pasar cualquier token: `reEndIsCompact(width, ReEndBreakpoint.mobile)`.
 */
fun reEndIsCompact(
    width: Dp,
    breakpoint: Dp = ReEndBreakpoint.tablet,
): Boolean = width < breakpoint

/**
 * Ancho de la ventana/contenedor actual en dp, sin `BoxWithConstraints`.
 *
 * Usa [LocalWindowInfo.containerSize] y [LocalDensity]. En Android el tamaño es el
 * de la ventana de la actividad; en desktop, el del contenedor de la ventana. Si la
 * plataforma todavía no ha medido (típicamente `0`), devuelve `0.dp` y los helpers
 * lo tratan como compacto.
 *
 * No reacciona a cambios de orientación/ventana por sí solo: al leer un valor de
 * [LocalWindowInfo] la composición se invalida cuando cambia, así que úsalo dentro
 * de un composable normal.
 */
@Composable
@ReadOnlyComposable
fun reEndWindowWidth(): Dp {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    return with(density) { windowInfo.containerSize.width.toDp() }
}

/**
 * Breakpoint actual a partir del ancho de ventana, sin `BoxWithConstraints`.
 *
 * ```kotlin
 * when (reEndBreakpoint()) {
 *     ReEndBreakpointClass.Mobile -> MobileLayout()
 *     else -> DesktopLayout()
 * }
 * ```
 */
@Composable
@ReadOnlyComposable
fun reEndBreakpoint(): ReEndBreakpointClass = reEndBreakpointFor(reEndWindowWidth())

/**
 * `true` si el ancho de ventana actual es menor que [breakpoint].
 *
 * Es la variante composable de [reEndIsCompact]; se llama `reEndWindowIsCompact`
 * para no colisionar con la firma pura de un solo argumento (un `Dp` de ancho).
 * Útil cuando no se dispone de un `BoxWithConstraints` (p. ej. en el cuerpo de un
 * `Scaffold`).
 */
@Composable
@ReadOnlyComposable
fun reEndWindowIsCompact(breakpoint: Dp = ReEndBreakpoint.tablet): Boolean =
    reEndIsCompact(reEndWindowWidth(), breakpoint)

/**
 * Selector responsive sin `BoxWithConstraints`.
 *
 * Evalúa el ancho de ventana y compone [compact] o [expanded]. El umbral se puede
 * ajustar por instancia; los valores por defecto coinciden con la sidebar (768 dp).
 *
 * ```kotlin
 * ReEndResponsive(
 *     compact = { MobileNav() },
 *     expanded = { DesktopNav() },
 * )
 * ```
 *
 * @param modifier se aplica al `Box` contenedor.
 * @param compactBreakpoint ancho por debajo del cual se usa [compact].
 * @param compact contenido para anchos menores que el breakpoint.
 * @param expanded contenido para anchos iguales o mayores.
 */
@Composable
fun ReEndResponsive(
    modifier: Modifier = Modifier,
    compactBreakpoint: Dp = ReEndBreakpoint.tablet,
    compact: @Composable () -> Unit,
    expanded: @Composable () -> Unit,
) {
    val isCompact = reEndWindowIsCompact(compactBreakpoint)
    Box(modifier = modifier) {
        if (isCompact) compact() else expanded()
    }
}
