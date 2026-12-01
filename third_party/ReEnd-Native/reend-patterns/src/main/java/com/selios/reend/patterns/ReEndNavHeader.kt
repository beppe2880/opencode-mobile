package com.selios.reend.patterns

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import com.selios.reend.components.core.ReEndPopupAlign
import com.selios.reend.components.core.ReEndPopupPositionProvider
import com.selios.reend.components.core.ReEndPopupSide
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.core.reEndLinkOnClickLabel
import com.selios.reend.components.core.reEndLinkSemantics
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndIcon
import com.selios.reend.foundation.theme.ReEndLayout
import com.selios.reend.foundation.theme.ReEndOpacity
import com.selios.reend.foundation.theme.ReEndShadows
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.ReEndZ
import com.selios.reend.foundation.theme.reEndBoxShadow
import com.selios.reend.foundation.theme.reEndTween
import kotlin.math.roundToInt

/** Breakpoint compacto del header, alineado con `sm` de la web (640 px). */
private val HeaderCompactBreakpoint = 640.dp

private val HeaderBrandStyle = TextStyle(
    fontFamily = Orbitron,
    fontSize = 12.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = 0.08.em,
)

private val HeaderBrandMarkStyle = TextStyle(
    fontFamily = Orbitron,
    fontSize = 9.sp,
    fontWeight = FontWeight.Bold,
    lineHeight = 9.sp,
)

private val HeaderLinkStyle = TextStyle(
    fontFamily = Orbitron,
    fontSize = 12.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.08.em,
)

private val HeaderDiamondStyle = TextStyle(
    fontFamily = Orbitron,
    fontSize = 6.sp,
    lineHeight = 6.sp,
)

/**
 * Cabecera de navegación ReEnd, portada del patrón `#nav-header` de
 * `NavigationDemos.tsx` y de `ai/03-core-components.md` §18.
 *
 * ## Layout
 *
 * - Alto fijo de 64 dp (`ReEndLayout.headerHeight`), fondo `background` al 85 % y
 *   borde inferior de 1 dp.
 * - `sticky = true` añade `zIndex(ReEndZ.header)` para que el host pueda fijarla en
 *   la parte superior de un `Column`/`Scaffold`. Compose no puede fijar un
 *   composable respecto al scroll global; el pin lo aporta el contenedor.
 * - Escritorio: marca, nav horizontal scrolleable y acciones. Compacto (< 640 dp):
 *   marca, acciones y botón de menú; los links se abren en un panel superpuesto.
 *
 * ## Interacción y accesibilidad
 *
 * - Links como `Role.Button` con `selected` en el activo, `stateDescription`
 *   `Current page` y pista `opens in a new tab` en externos.
 * - `←`/`→` (y `↑`/`↓`) recorren los links, `Home`/`End` van a los extremos.
 * - El panel compacto atrapa la interacción en un `Popup` focusable, recibe el foco
 *   en el primer link, cierra con `Escape`/back/clic fuera y devuelve el foco al
 *   botón de menú.
 * - Las acciones de búsqueda/tema son botones de 44 dp con `focus-visible` y
 *   etiquetas localizables; el slot [actions] permite añadir más.
 *
 * ## Estilo
 *
 * Todos los colores salen de [ReEndTheme]; las transiciones usan [reEndTween] y
 * respetan `ReEndTheme.reduceMotion`.
 *
 * @param brand slot de marca; si es `null` se pinta el logo EF + wordmark por defecto.
 * @param onBrandClick hace clicable la marca con semántica de enlace.
 * @param items enlaces principales; el activo se resuelve con [activeId] o `item.active`.
 * @param onNavigate acción al activar un link; por defecto invoca `item.onClick`.
 * @param actions slot de acciones adicionales a la derecha (se ejecuta en `RowScope`).
 * @param onSearchClick muestra un botón de búsqueda si no es `null`.
 * @param onThemeToggle muestra un botón sol/luna si no es `null`.
 * @param sticky añade el z-index de header; el pin lo aporta el contenedor.
 * @param compactBreakpoint ancho por debajo del cual se usa el menú compacto.
 */
@Composable
fun ReEndNavHeader(
    modifier: Modifier = Modifier,
    brand: (@Composable () -> Unit)? = null,
    brandLabel: String = "ENDFIELD",
    brandMark: String = "EF",
    onBrandClick: (() -> Unit)? = null,
    items: List<ReEndNavItem> = emptyList(),
    activeId: String? = null,
    onNavigate: (ReEndNavItem) -> Unit = { it.onClick() },
    actions: (@Composable RowScope.() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    onThemeToggle: (() -> Unit)? = null,
    searchLabel: String = "Search",
    themeToggleLabel: String? = null,
    sticky: Boolean = true,
    compactBreakpoint: Dp = HeaderCompactBreakpoint,
    menuLabel: String = "Open menu",
    navigationLabel: String = "Main navigation",
) {
    val colors = ReEndTheme.colors
    val density = LocalDensity.current
    val windowInfo = LocalWindowInfo.current
    val screenWidth = with(density) { windowInfo.containerSize.width.toDp() }
    val screenHeight = with(density) { windowInfo.containerSize.height.toDp() }

    var anchor by remember { mutableStateOf(IntRect.Zero) }
    var menuOpen by remember { mutableStateOf(false) }
    var restoreMenuFocus by remember { mutableStateOf(false) }
    val menuTriggerFocus = remember { FocusRequester() }
    val desktopFocusRequesters = remember(items.size) {
        List(items.size) { FocusRequester() }
    }
    val compactFocusRequesters = remember(items.size) {
        List(items.size) { FocusRequester() }
    }

    val themeLabel = themeToggleLabel ?: if (colors.isDark) {
        "Switch to light theme"
    } else {
        "Switch to dark theme"
    }
    val themeIcon = if (colors.isDark) ReEndIcons.Sun else ReEndIcons.Moon

    LaunchedEffect(menuOpen) {
        if (menuOpen) {
            // El Popup se compone en otra ventana; esperar layout antes de pedir foco.
            repeat(2) { withFrameNanos { } }
            runCatching { compactFocusRequesters.firstOrNull()?.requestFocus() }
        }
    }

    LaunchedEffect(menuOpen, restoreMenuFocus) {
        if (!menuOpen && restoreMenuFocus) {
            withFrameNanos { }
            runCatching { menuTriggerFocus.requestFocus() }
            restoreMenuFocus = false
        }
    }

    fun closeMenu(restoreFocus: Boolean) {
        menuOpen = false
        if (restoreFocus) restoreMenuFocus = true
    }

    val brandContent: @Composable () -> Unit = {
        if (brand != null) {
            brand()
        } else {
            ReEndNavHeaderDefaultBrand(
                label = brandLabel,
                mark = brandMark,
            )
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val compact = reEndNavIsCompact(maxWidth, compactBreakpoint)
        val horizontalPadding = if (compact) ReEndSpace.s4 else ReEndSpace.s6

        LaunchedEffect(compact) {
            if (!compact) closeMenu(restoreFocus = false)
        }
        LaunchedEffect(items.isEmpty()) {
            if (items.isEmpty()) closeMenu(restoreFocus = false)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned {
                    anchor = it.boundsInWindow(clipBounds = false).toIntRect()
                }
                .height(ReEndLayout.headerHeight)
                .then(if (sticky) Modifier.zIndex(ReEndZ.header) else Modifier)
                .background(colors.background.copy(alpha = ReEndOpacity.overlay))
                .drawBehind {
                    val stroke = 1.dp.toPx()
                    drawLine(
                        color = colors.border,
                        start = Offset(0f, size.height - stroke / 2f),
                        end = Offset(size.width, size.height - stroke / 2f),
                        strokeWidth = stroke,
                    )
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .heightIn(min = ReEndLayout.headerHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val brandModifier = if (onBrandClick != null) {
                    Modifier
                        .heightIn(min = 44.dp)
                        .reEndHandCursor()
                        .reEndLinkSemantics(brandLabel)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClickLabel = reEndLinkOnClickLabel(brandLabel),
                            onClick = onBrandClick,
                        )
                } else {
                    Modifier.heightIn(min = 44.dp)
                }
                Box(
                    modifier = brandModifier,
                    contentAlignment = Alignment.CenterStart,
                ) {
                    brandContent()
                }

                Spacer(Modifier.width(ReEndSpace.s4))

                if (!compact && items.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .horizontalScroll(rememberScrollState())
                            .semantics { paneTitle = navigationLabel },
                        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s1),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items.forEachIndexed { index, item ->
                            ReEndNavHeaderLink(
                                item = item,
                                active = reEndNavItemIsActive(item, activeId),
                                index = index,
                                focusRequesters = desktopFocusRequesters,
                                onNavigate = onNavigate,
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier.heightIn(min = 44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s1),
                ) {
                    if (onSearchClick != null) {
                        ReEndNavIconButton(
                            icon = ReEndIcons.Search,
                            contentDescription = searchLabel,
                            onClick = onSearchClick,
                        )
                    }
                    if (onThemeToggle != null) {
                        ReEndNavIconButton(
                            icon = themeIcon,
                            contentDescription = themeLabel,
                            onClick = onThemeToggle,
                        )
                    }
                    actions?.invoke(this)
                }

                if (compact && items.isNotEmpty()) {
                    ReEndNavIconButton(
                        icon = ReEndIcons.Menu,
                        contentDescription = menuLabel,
                        onClick = {
                            if (menuOpen) {
                                closeMenu(restoreFocus = false)
                            } else {
                                menuOpen = true
                            }
                        },
                        modifier = Modifier.focusRequester(menuTriggerFocus),
                        stateDescription = if (menuOpen) "Expanded" else "Collapsed",
                    )
                }
            }
        }

        if (compact && menuOpen && items.isNotEmpty()) {
            val panelWidth = (screenWidth - ReEndSpace.s8).coerceAtLeast(0.dp)
            val panelMaxHeight = (screenHeight - ReEndLayout.headerHeight - ReEndSpace.s12)
                .coerceAtLeast(160.dp)
            val sideOffsetPx = with(density) { ReEndSpace.s1.roundToPx() }
            val marginPx = with(density) { ReEndSpace.s4.roundToPx() }

            Popup(
                popupPositionProvider = ReEndPopupPositionProvider(
                    anchor = anchor,
                    side = ReEndPopupSide.Bottom,
                    align = ReEndPopupAlign.Start,
                    sideOffsetPx = sideOffsetPx,
                    marginPx = marginPx,
                    flip = true,
                    shift = true,
                ),
                onDismissRequest = { closeMenu(restoreFocus = true) },
                properties = PopupProperties(
                    focusable = true,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true,
                    clippingEnabled = true,
                ),
            ) {
                val reduceMotion = ReEndTheme.reduceMotion
                var entered by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { entered = true }
                val progress by animateFloatAsState(
                    targetValue = if (entered) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = reEndNavMotionDuration(
                            reduceMotion,
                            ReEndDuration.fast,
                        ),
                        easing = ReEndEasing.out,
                    ),
                    label = "navHeaderMenuProgress",
                )

                Column(
                    modifier = Modifier
                        .width(panelWidth)
                        .heightIn(max = panelMaxHeight)
                        .graphicsLayer {
                            alpha = progress
                            translationY = (1f - progress) * 8.dp.toPx()
                        }
                        .reEndBoxShadow(ReEndShadows.deep(colors.primary))
                        .background(colors.surface1)
                        .border(1.dp, colors.border)
                        .verticalScroll(rememberScrollState())
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                                closeMenu(restoreFocus = true)
                                true
                            } else {
                                false
                            }
                        }
                        .semantics { paneTitle = navigationLabel },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(ReEndSpace.s2),
                    ) {
                        items.forEachIndexed { index, item ->
                            ReEndNavHeaderCompactItem(
                                item = item,
                                active = reEndNavItemIsActive(item, activeId),
                                index = index,
                                focusRequesters = compactFocusRequesters,
                                onClick = {
                                    onNavigate(item)
                                    closeMenu(restoreFocus = false)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReEndNavHeaderDefaultBrand(
    label: String,
    mark: String,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(ReEndClipCornerShape(4.dp))
                .background(colors.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = mark,
                style = HeaderBrandMarkStyle,
                color = colors.primaryForeground,
            )
        }
        Spacer(Modifier.width(ReEndSpace.s3))
        Text(
            text = label.uppercase(),
            style = HeaderBrandStyle,
            color = colors.foreground,
        )
    }
}

@Composable
private fun ReEndNavHeaderLink(
    item: ReEndNavItem,
    active: Boolean,
    index: Int,
    focusRequesters: List<FocusRequester>,
    onNavigate: (ReEndNavItem) -> Unit,
) {
    val colors = ReEndTheme.colors
    val fallbackFocusRequester = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val foreground by animateColorAsState(
        targetValue = if (active || hovered) colors.primary else colors.mutedForeground,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.cssEase),
        label = "navHeaderLinkForeground",
    )

    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .focusRequester(focusRequesters.getOrElse(index) { fallbackFocusRequester })
            .reEndFocusVisible(
                interactionSource = interaction,
                color = colors.primary,
                inset = true,
            )
            .hoverable(interaction)
            .reEndHandCursor()
            .semantics {
                if (active) selected = true
                stateDescription = reEndNavStateDescription(active, item.external)
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = reEndLinkOnClickLabel(item.label),
                onClick = { onNavigate(item) },
            )
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val direction = reEndNavHorizontalKeyDirection(event.key)
                    ?: return@onPreviewKeyEvent false
                val target = reEndNavFocusTarget(index, focusRequesters.size, direction)
                    ?: return@onPreviewKeyEvent false
                runCatching { focusRequesters.getOrNull(target)?.requestFocus() }
                true
            }
            .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s2),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = item.label.uppercase(),
                style = HeaderLinkStyle,
                color = foreground,
            )
            if (item.external) {
                Spacer(Modifier.width(ReEndSpace.s1))
                Icon(
                    imageVector = ReEndIcons.ExternalLink,
                    contentDescription = null,
                    tint = foreground.copy(alpha = 0.7f),
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        if (active) {
            Text(
                text = "◆",
                style = HeaderDiamondStyle,
                color = colors.primary,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .clearAndSetSemantics { },
            )
        }
    }
}

@Composable
private fun ReEndNavHeaderCompactItem(
    item: ReEndNavItem,
    active: Boolean,
    index: Int,
    focusRequesters: List<FocusRequester>,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val fallbackFocusRequester = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val foreground by animateColorAsState(
        targetValue = if (active || hovered) colors.primary else colors.foreground,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.cssEase),
        label = "navHeaderCompactForeground",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .focusRequester(focusRequesters.getOrElse(index) { fallbackFocusRequester })
            .reEndFocusVisible(
                interactionSource = interaction,
                color = colors.primary,
                inset = true,
            )
            .hoverable(interaction)
            .reEndHandCursor()
            .semantics {
                if (active) selected = true
                stateDescription = reEndNavStateDescription(active, item.external)
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = reEndLinkOnClickLabel(item.label),
                onClick = onClick,
            )
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val direction = reEndNavHorizontalKeyDirection(event.key)
                    ?: return@onPreviewKeyEvent false
                val target = reEndNavFocusTarget(index, focusRequesters.size, direction)
                    ?: return@onPreviewKeyEvent false
                runCatching { focusRequesters.getOrNull(target)?.requestFocus() }
                true
            }
            .padding(horizontal = ReEndSpace.s3, vertical = ReEndSpace.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(18.dp)
                    .background(colors.primary),
            )
            Spacer(Modifier.width(ReEndSpace.s3))
        }
        Text(
            text = item.label.uppercase(),
            style = HeaderLinkStyle,
            color = foreground,
            modifier = Modifier.weight(1f),
        )
        if (item.external) {
            Spacer(Modifier.width(ReEndSpace.s2))
            Icon(
                imageVector = ReEndIcons.ExternalLink,
                contentDescription = null,
                tint = colors.mutedForeground,
                modifier = Modifier.size(ReEndIcon.xs),
            )
        }
        if (active) {
            Spacer(Modifier.width(ReEndSpace.s2))
            Text(
                text = "◆",
                style = HeaderDiamondStyle,
                color = colors.primary,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

private fun Rect.toIntRect(): IntRect = IntRect(
    left = left.roundToInt(),
    top = top.roundToInt(),
    right = right.roundToInt(),
    bottom = bottom.roundToInt(),
)
