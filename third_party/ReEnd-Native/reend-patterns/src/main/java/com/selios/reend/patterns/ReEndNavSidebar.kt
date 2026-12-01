package com.selios.reend.patterns

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.core.reEndLinkOnClickLabel
import com.selios.reend.components.core.reEndSafeArea
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndBreakpoint
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndLayout
import com.selios.reend.foundation.theme.ReEndSidebarTokens
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

private val SidebarSectionStyle = TextStyle(
    fontFamily = Orbitron,
    fontSize = 11.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = 0.15.em,
)

private val SidebarDrawerTitleStyle = TextStyle(
    fontFamily = Orbitron,
    fontSize = 13.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = 0.12.em,
)

private val SidebarItemStyle = TextStyle(
    fontFamily = Orbitron,
    fontSize = 12.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.08.em,
)

/**
 * Navegación lateral ReEnd, portada del patrón `#nav-sidebar` de
 * `NavigationDemos.tsx` y de `ai/03-core-components.md` §19.
 *
 * ## Layout
 *
 * - Escritorio: panel de [width] (280 dp por defecto), fondo `surface0`, borde de
 *   1 dp y secciones con cabecera + ítems.
 * - Compacto (< 768 dp): botón de apertura y drawer modal desde el borde inicial,
 *   con scrim, `focus trap` del `Dialog`, `Escape`/back/click fuera y restauración
 *   de foco al botón. El estado puede ser interno o controlado con [drawerOpen].
 *
 * ## Secciones e ítems
 *
 * - [collapsible] permite colapsar/expandir secciones; el estado se conserva en
 *   `rememberSaveable` (código estable por índice).
 * - El ítem activo se resuelve con [activeId] o `item.active`: borde izquierdo de
 *   2 dp, texto `primary` y semántica `selected` + `Current page`.
 * - Los ítems externos añaden `ExternalLink` y la pista de accesibilidad.
 *
 * ## Teclado y accesibilidad
 *
 * - `↑`/`↓` recorren las filas visibles (cabeceras + ítems), `Home`/`End` van a
 *   los extremos; `←`/`→` colapsan/expanden la sección enfocada.
 * - `Enter`/`Espacio` activan la fila mediante `clickable`.
 * - `Escape` cierra el drawer. `Dialog` bloquea la interacción fuera del panel.
 * - Cabeceras de sección con `heading()` y `stateDescription Expanded/Collapsed`;
 *   `paneTitle` identifica la navegación.
 *
 * ## Slots
 *
 * [header] y [footer] se pintan dentro del panel, con separador. Sirven para marca,
 * selector de versión, enlaces secundarios, etc.
 *
 * @param width ancho del panel fijo (también límite superior del drawer).
 * @param compactBreakpoint ancho por debajo del cual se usa el drawer.
 * @param drawerOpen estado controlado del drawer; `null` = no controlado. Sin
 *   `onDrawerOpenChange`, un valor controlado deja el drawer en modo solo lectura.
 * @param onDrawerOpenChange notificación de apertura/cierre del drawer.
 * @param drawerTriggerLabel texto del botón compacto que abre el drawer.
 * @param drawerCloseLabel etiqueta accesible del botón de cierre.
 * @param autoCollapseOnNavigate cierra el drawer al activar un ítem.
 */
@Composable
fun ReEndNavSidebar(
    modifier: Modifier = Modifier,
    sections: List<ReEndNavSection>,
    activeId: String? = null,
    onNavigate: (ReEndNavItem) -> Unit = { it.onClick() },
    collapsible: Boolean = true,
    width: Dp = ReEndLayout.sidebarWidth,
    header: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    compactBreakpoint: Dp = ReEndBreakpoint.tablet,
    drawerOpen: Boolean? = null,
    onDrawerOpenChange: ((Boolean) -> Unit)? = null,
    drawerTitle: String = "NAVIGATION",
    drawerTriggerLabel: String = "OPEN NAVIGATION",
    drawerCloseLabel: String = "Close navigation",
    navigationLabel: String = "Documentation navigation",
    autoCollapseOnNavigate: Boolean = true,
) {
    var expandedCode by rememberSaveable(sections.map { it.id }) {
        mutableStateOf(
            reEndNavExpandedCode(sections.map { it.initiallyExpanded }),
        )
    }
    val expandedFlags = remember(sections, expandedCode) {
        reEndNavExpandedFlags(expandedCode, sections)
    }
    val rows = remember(sections, expandedFlags, collapsible) {
        reEndNavSidebarRows(sections, expandedFlags, collapsible)
    }
    val rowFocusRequesters = remember(rows.size) {
        List(rows.size) { FocusRequester() }
    }

    var internalDrawerOpen by rememberSaveable { mutableStateOf(false) }
    val drawerVisible = drawerOpen ?: internalDrawerOpen
    val setDrawerVisible: (Boolean) -> Unit = { next ->
        if (drawerOpen == null) internalDrawerOpen = next
        onDrawerOpenChange?.invoke(next)
    }

    val triggerFocusRequester = remember { FocusRequester() }
    var restoreTriggerFocus by remember { mutableStateOf(false) }

    val toggleSection: (Int) -> Unit = { index ->
        val fallback = sections.getOrNull(index)?.initiallyExpanded ?: true
        val next = reEndNavSidebarToggleSection(expandedFlags, index, fallback)
        expandedCode = reEndNavExpandedCode(next)
    }

    LaunchedEffect(drawerVisible, restoreTriggerFocus) {
        if (!drawerVisible && restoreTriggerFocus) {
            withFrameNanos { }
            runCatching { triggerFocusRequester.requestFocus() }
            restoreTriggerFocus = false
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val compact = reEndNavIsCompact(maxWidth, compactBreakpoint)

        if (compact) {
            ReEndNavSidebarTrigger(
                modifier = Modifier.fillMaxWidth(),
                label = drawerTriggerLabel,
                expanded = drawerVisible,
                focusRequester = triggerFocusRequester,
                onClick = { setDrawerVisible(true) },
            )

            if (drawerVisible) {
                val drawerWidth = width.coerceAtMost(
                    (maxWidth - ReEndSpace.s8).coerceAtLeast(0.dp),
                )
                ReEndNavSidebarDrawer(
                    width = drawerWidth,
                    title = drawerTitle,
                    closeLabel = drawerCloseLabel,
                    navigationLabel = navigationLabel,
                    sections = sections,
                    expanded = expandedFlags,
                    activeId = activeId,
                    collapsible = collapsible,
                    focusRequesters = rowFocusRequesters,
                    header = header,
                    footer = footer,
                    onToggleSection = toggleSection,
                    onItemActivated = { item ->
                        if (autoCollapseOnNavigate) setDrawerVisible(false)
                        onNavigate(item)
                    },
                    onRequestClose = { restoreFocus ->
                        if (restoreFocus) restoreTriggerFocus = true
                        setDrawerVisible(false)
                    },
                )
            }
        } else {
            val boundedHeight = constraints.hasBoundedHeight
            ReEndNavSidebarPanel(
                modifier = Modifier
                    .width(width)
                    .then(if (boundedHeight) Modifier.fillMaxHeight() else Modifier),
                sections = sections,
                expanded = expandedFlags,
                activeId = activeId,
                collapsible = collapsible,
                focusRequesters = rowFocusRequesters,
                header = header,
                footer = footer,
                navigationLabel = navigationLabel,
                scrollable = boundedHeight,
                onToggleSection = toggleSection,
                onNavigate = onNavigate,
            )
        }
    }
}

@Composable
private fun ReEndNavSidebarPanel(
    modifier: Modifier = Modifier,
    sections: List<ReEndNavSection>,
    expanded: List<Boolean>,
    activeId: String?,
    collapsible: Boolean,
    focusRequesters: List<FocusRequester>,
    header: (@Composable () -> Unit)?,
    footer: (@Composable () -> Unit)?,
    navigationLabel: String,
    scrollable: Boolean,
    onToggleSection: (Int) -> Unit,
    onNavigate: (ReEndNavItem) -> Unit,
) {
    val colors = ReEndTheme.colors
    ReEndNavSidebarContent(
        modifier = modifier
            .background(colors.surface0)
            .border(1.dp, colors.border)
            .semantics { paneTitle = navigationLabel },
        sections = sections,
        expanded = expanded,
        activeId = activeId,
        collapsible = collapsible,
        focusRequesters = focusRequesters,
        header = header,
        footer = footer,
        scrollable = scrollable,
        onToggleSection = onToggleSection,
        onItemActivated = onNavigate,
    )
}

@Composable
private fun ReEndNavSidebarContent(
    modifier: Modifier = Modifier,
    sections: List<ReEndNavSection>,
    expanded: List<Boolean>,
    activeId: String?,
    collapsible: Boolean,
    focusRequesters: List<FocusRequester>,
    header: (@Composable () -> Unit)?,
    footer: (@Composable () -> Unit)?,
    scrollable: Boolean,
    onToggleSection: (Int) -> Unit,
    onItemActivated: (ReEndNavItem) -> Unit,
) {
    val colors = ReEndTheme.colors
    val tokens = ReEndSidebarTokens.Default
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(tokens.padding),
        verticalArrangement = Arrangement.spacedBy(tokens.itemGap),
    ) {
        if (header != null) {
            header()
            Spacer(Modifier.height(tokens.headerGap))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.border),
            )
            Spacer(Modifier.height(tokens.headerGap))
        }

        var nextFocusIndex = 0
        sections.forEachIndexed { sectionIndex, section ->
            val isExpanded = !collapsible || reEndNavSectionExpanded(
                expanded = expanded,
                index = sectionIndex,
                fallback = section.initiallyExpanded,
            )
            val headerFocusIndex = nextFocusIndex
            nextFocusIndex += 1

            if (sectionIndex > 0) Spacer(Modifier.height(tokens.sectionGap))
            ReEndNavSidebarSectionHeader(
                section = section,
                expanded = isExpanded,
                collapsible = collapsible,
                index = headerFocusIndex,
                focusRequesters = focusRequesters,
                onToggle = { onToggleSection(sectionIndex) },
            )

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = reEndTween(
                        durationMillis = ReEndDuration.fast,
                        easing = ReEndEasing.default,
                    ),
                ),
                exit = shrinkVertically(
                    animationSpec = reEndTween(
                        durationMillis = ReEndDuration.fast,
                        easing = ReEndEasing.default,
                    ),
                ),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(tokens.itemGap)) {
                    section.items.forEachIndexed { itemIndex, item ->
                        val itemFocusIndex = headerFocusIndex + 1 + itemIndex
                        ReEndNavSidebarLink(
                            item = item,
                            active = reEndNavItemIsActive(item, activeId),
                            focusRequester = if (isExpanded) {
                                focusRequesters.getOrNull(itemFocusIndex)
                            } else {
                                null
                            },
                            focusRequesters = focusRequesters,
                            focusIndex = itemFocusIndex,
                            onActivate = { onItemActivated(item) },
                        )
                    }
                }
            }

            if (isExpanded) nextFocusIndex += section.items.size
        }

        if (footer != null) {
            Spacer(Modifier.height(tokens.padding))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.border),
            )
            Spacer(Modifier.height(tokens.padding))
            footer()
        }
    }
}

@Composable
private fun ReEndNavSidebarSectionHeader(
    section: ReEndNavSection,
    expanded: Boolean,
    collapsible: Boolean,
    index: Int,
    focusRequesters: List<FocusRequester>,
    onToggle: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val fallbackFocusRequester = remember { FocusRequester() }
    val tokens = ReEndSidebarTokens.Default
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val titleColor by animateColorAsState(
        targetValue = if (collapsible && hovered) colors.foreground else colors.mutedForeground,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.cssEase),
        label = "navSidebarSectionTitle",
    )

    val base = Modifier
        .fillMaxWidth()
        .heightIn(min = tokens.itemHeight)
        .semantics { heading() }

    val interactive = if (collapsible) {
        base
            .focusRequester(focusRequesters.getOrElse(index) { fallbackFocusRequester })
            .reEndFocusVisible(
                interactionSource = interaction,
                color = colors.primary,
                inset = true,
            )
            .hoverable(interaction)
            .reEndHandCursor()
            .semantics {
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = if (expanded) {
                    "Collapse ${section.title}"
                } else {
                    "Expand ${section.title}"
                },
                onClick = onToggle,
            )
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> if (expanded) {
                        onToggle()
                        true
                    } else {
                        false
                    }

                    Key.DirectionRight -> if (!expanded) {
                        onToggle()
                        true
                    } else {
                        false
                    }

                    else -> {
                        val direction = reEndNavVerticalKeyDirection(event.key)
                            ?: return@onPreviewKeyEvent false
                        val target = reEndNavFocusTarget(
                            current = index,
                            count = focusRequesters.size,
                            direction = direction,
                        ) ?: return@onPreviewKeyEvent false
                        runCatching { focusRequesters.getOrNull(target)?.requestFocus() }
                        true
                    }
                }
            }
    } else {
        base
    }

    Row(
        modifier = interactive.padding(
            horizontal = tokens.sectionPaddingHorizontal,
            vertical = tokens.sectionPaddingVertical,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = section.title.uppercase(),
            style = SidebarSectionStyle,
            color = titleColor,
            modifier = Modifier.weight(1f),
        )
        if (collapsible) {
            Icon(
                imageVector = if (expanded) ReEndIcons.Minus else ReEndIcons.Plus,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(tokens.iconSize),
            )
        }
    }
}

@Composable
private fun ReEndNavSidebarLink(
    item: ReEndNavItem,
    active: Boolean,
    focusRequester: FocusRequester?,
    focusRequesters: List<FocusRequester>,
    focusIndex: Int,
    onActivate: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    val tokens = ReEndSidebarTokens.Default
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val foreground by animateColorAsState(
        targetValue = when {
            active -> colors.primary
            hovered -> colors.cardForeground
            else -> colors.mutedForeground
        },
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.cssEase),
        label = "navSidebarItemForeground",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = tokens.itemHeight)
            .drawBehind {
                if (active) {
                    drawRect(
                        color = colors.primary,
                        topLeft = Offset.Zero,
                        size = Size(tokens.activeIndicatorWidth.toPx(), size.height),
                    )
                }
            }
            .then(
                if (focusRequester != null) {
                    Modifier.focusRequester(focusRequester)
                } else {
                    Modifier
                },
            )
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
                onClick = onActivate,
            )
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val direction = reEndNavVerticalKeyDirection(event.key)
                    ?: return@onPreviewKeyEvent false
                val target = reEndNavFocusTarget(focusIndex, focusRequesters.size, direction)
                    ?: return@onPreviewKeyEvent false
                runCatching { focusRequesters.getOrNull(target)?.requestFocus() }
                true
            }
            .padding(
                start = tokens.itemPaddingHorizontal,
                end = tokens.itemPaddingHorizontal,
                top = tokens.itemPaddingVertical,
                bottom = tokens.itemPaddingVertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.label,
            style = typography.bodySm.copy(
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = foreground,
            modifier = Modifier.weight(1f),
        )
        if (item.external) {
            Spacer(Modifier.width(ReEndSpace.s2))
            Icon(
                imageVector = ReEndIcons.ExternalLink,
                contentDescription = null,
                tint = colors.mutedForeground,
                modifier = Modifier.size(tokens.iconSize),
            )
        }
    }
}

@Composable
private fun ReEndNavSidebarTrigger(
    modifier: Modifier = Modifier,
    label: String,
    expanded: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val tokens = ReEndSidebarTokens.Default
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val borderColor by animateColorAsState(
        targetValue = if (hovered) colors.primary.copy(alpha = 0.6f) else colors.border,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.cssEase),
        label = "navSidebarTriggerBorder",
    )

    Row(
        modifier = modifier
            .heightIn(min = tokens.triggerHeight)
            .focusRequester(focusRequester)
            .reEndFocusVisible(
                interactionSource = interaction,
                color = colors.primary,
                inset = true,
            )
            .hoverable(interaction)
            .reEndHandCursor()
            .semantics {
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .border(1.dp, borderColor)
            .background(colors.surface0)
            .padding(
                horizontal = tokens.triggerPaddingHorizontal,
                vertical = tokens.triggerPaddingVertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = ReEndIcons.Menu,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(tokens.triggerIconSize),
        )
        Spacer(Modifier.width(ReEndSpace.s3))
        Text(
            text = label.uppercase(),
            style = SidebarItemStyle,
            color = colors.foreground,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (expanded) ReEndIcons.Minus else ReEndIcons.Plus,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(tokens.iconSize),
        )
    }
}

@Composable
private fun ReEndNavSidebarDrawer(
    width: Dp,
    title: String,
    closeLabel: String,
    navigationLabel: String,
    sections: List<ReEndNavSection>,
    expanded: List<Boolean>,
    activeId: String?,
    collapsible: Boolean,
    focusRequesters: List<FocusRequester>,
    header: (@Composable () -> Unit)?,
    footer: (@Composable () -> Unit)?,
    onToggleSection: (Int) -> Unit,
    onItemActivated: (ReEndNavItem) -> Unit,
    onRequestClose: (restoreFocus: Boolean) -> Unit,
) {
    Dialog(
        onDismissRequest = { onRequestClose(true) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val colors = ReEndTheme.colors
            val reduceMotion = ReEndTheme.reduceMotion
            val tokens = ReEndSidebarTokens.Default
            val drawerWidth = width.coerceAtMost(
                (maxWidth - ReEndSpace.s8).coerceAtLeast(0.dp),
            )
            val drawerFocusRequester = remember { FocusRequester() }
            var entered by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                entered = true
                withFrameNanos { }
                runCatching {
                    (focusRequesters.firstOrNull() ?: drawerFocusRequester).requestFocus()
                }
            }

            val progress by animateFloatAsState(
                targetValue = if (entered) 1f else 0f,
                animationSpec = tween(
                    durationMillis = reEndNavMotionDuration(
                        reduceMotion,
                        ReEndDuration.normal,
                    ),
                    easing = ReEndEasing.out,
                ),
                label = "navSidebarDrawerProgress",
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onPreviewKeyEvent { event ->
                        if (
                            event.type == KeyEventType.KeyDown &&
                            event.key == Key.Escape
                        ) {
                            onRequestClose(true)
                            true
                        } else {
                            false
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(colors.background.copy(alpha = 0.78f * progress))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onRequestClose(true) },
                        ),
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(drawerWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = -(1f - progress) * drawerWidth.toPx()
                        }
                        .background(colors.surface0)
                        .border(1.dp, colors.border)
                        .reEndSafeArea()
                        // Consume taps dentro del panel para que no lleguen al scrim.
                        .pointerInput(Unit) { detectTapGestures(onTap = { }) }
                        .focusRequester(drawerFocusRequester)
                        .focusable()
                        .semantics { paneTitle = navigationLabel },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = tokens.drawerHeaderHeight)
                            .padding(horizontal = tokens.padding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = title.uppercase(),
                            style = SidebarDrawerTitleStyle,
                            color = colors.foreground,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { heading() },
                        )
                        ReEndNavIconButton(
                            icon = ReEndIcons.X,
                            contentDescription = closeLabel,
                            onClick = { onRequestClose(true) },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.border),
                    )
                    ReEndNavSidebarContent(
                        modifier = Modifier.weight(1f),
                        sections = sections,
                        expanded = expanded,
                        activeId = activeId,
                        collapsible = collapsible,
                        focusRequesters = focusRequesters,
                        header = header,
                        footer = footer,
                        scrollable = true,
                        onToggleSection = onToggleSection,
                        onItemActivated = onItemActivated,
                    )
                }
            }
        }
    }
}
