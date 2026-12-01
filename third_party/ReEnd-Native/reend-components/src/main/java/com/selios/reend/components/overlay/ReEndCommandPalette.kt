package com.selios.reend.components.overlay

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.selios.reend.components.core.reEndSafeArea
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import kotlinx.coroutines.delay

/** Comando del palette (equivalente a `CommandItem`). */
class ReEndCommandItem(
    val id: String,
    val label: String,
    val recent: Boolean = false,
    val onSelect: () -> Unit = {},
)

/** Grupo de comandos (equivalente a `CommandGroup`). */
class ReEndCommandGroup(
    val label: String,
    val items: List<ReEndCommandItem>,
)

/** Filtra grupos por query (case-insensitive), eliminando grupos vacíos. */
internal fun filterCommandGroups(
    groups: List<ReEndCommandGroup>,
    query: String,
): List<ReEndCommandGroup> {
    if (query.trim().isEmpty()) return groups
    // La web comprueba `trim()` para el vacío pero filtra con la consulta original.
    val lower = query.lowercase()
    return groups
        .map { group ->
            ReEndCommandGroup(
                label = group.label,
                items = group.items.filter { it.label.lowercase().contains(lower) },
            )
        }
        .filter { it.items.isNotEmpty() }
}

/**
 * Command Palette ReEnd — portado de `CommandPalette`.
 *
 * Diálogo modal con búsqueda, navegación por flechas, hover que mueve el índice
 * activo, Enter para seleccionar y Escape para cerrar. Overlay `black/60`,
 * panel `max-w-[600px]` con sombra `0 24px 64px rgba(0,0,0,.6)` y entrada
 * fade + zoom de 150 ms.
 *
 * @param windowInsets insets de *safe area* aplicados al panel y a su separación superior.
 * @param applyWindowInsets permite desactivar el padding de safe-area.
 * @param inAppOverlay renderiza el palette en la composición actual (`Box` + scrim) en
 *   lugar de abrir una ventana `Dialog`. Es un modo *opt-in*: dentro del slot `overlay`
 *   de [ReEndOverlayHost] permite el `backdrop-blur` real. Sin host se renderiza en línea
 *   (limitado al padre) y sin desenfoque. Por defecto se conserva la ventana.
 * @param backdropBlurRadius radio solicitado al host en modo [inAppOverlay]
 *   (`backdrop-blur-sm` = 4 px en la web).
 */
@Composable
fun ReEndCommandPalette(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    groups: List<ReEndCommandGroup>,
    modifier: Modifier = Modifier,
    onSelect: ((ReEndCommandItem) -> Unit)? = null,
    placeholder: String = "Type a command or search...",
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    applyWindowInsets: Boolean = true,
    inAppOverlay: Boolean = false,
    backdropBlurRadius: Dp = ReEndBackdropBlurRadius,
) {
    if (!open) return

    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    val shape = RoundedCornerShape(0.dp)
    val reduceMotion = ReEndTheme.reduceMotion

    var query by remember { mutableStateOf("") }
    var activeIndex by remember { mutableIntStateOf(0) }
    var shown by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    val filtered = remember(query, groups) { filterCommandGroups(groups, query) }
    val allItems = remember(filtered) { filtered.flatMap { it.items } }

    LaunchedEffect(Unit) {
        shown = true
        delay(10)
        runCatching { focusRequester.requestFocus() }
    }

    fun selectItem(item: ReEndCommandItem) {
        item.onSelect()
        onSelect?.invoke(item)
        onOpenChange(false)
    }

    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = if (reduceMotion) tween(0) else tween(ReEndDuration.fast, easing = ReEndEasing.cssEase),
        label = "paletteIn",
    )

    val overlayContent: @Composable () -> Unit = {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val topPadding = maxHeight * 0.2f

            // Backdrop: bg-black/60 (+ backdrop-blur-sm, no reproducible en Compose).
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onOpenChange(false) },
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (applyWindowInsets) {
                            Modifier.reEndSafeArea(windowInsets)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = ReEndSpace.s4),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(topPadding))

                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = progress
                            scaleX = 0.95f + 0.05f * progress
                            scaleY = 0.95f + 0.05f * progress
                        }
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .shadow(
                            elevation = 24.dp,
                            shape = shape,
                            clip = false,
                            ambientColor = Color.Black,
                            spotColor = Color.Black,
                        )
                        .clip(shape)
                        .background(colors.surface2)
                        .border(1.dp, colors.border, shape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { /* consume clicks dentro del panel */ }
                        .semantics { paneTitle = "Command palette" }
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionDown -> {
                                    if (allItems.isNotEmpty()) {
                                        activeIndex = (activeIndex + 1).coerceAtMost(allItems.lastIndex)
                                    }
                                    true
                                }
                                Key.DirectionUp -> {
                                    activeIndex = (activeIndex - 1).coerceAtLeast(0)
                                    true
                                }
                                Key.Enter, Key.NumPadEnter -> {
                                    allItems.getOrNull(activeIndex)?.let { selectItem(it) }
                                    true
                                }
                                Key.Escape -> {
                                    onOpenChange(false)
                                    true
                                }
                                else -> false
                            }
                        },
                ) {
                    // Search input
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s3),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
                    ) {
                        Text(
                            text = "⌕",
                            fontSize = 16.sp,
                            color = colors.mutedForeground,
                        )

                        BasicTextField(
                            value = query,
                            onValueChange = {
                                query = it
                                activeIndex = 0
                            },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                                .semantics { contentDescription = "Search" },
                            textStyle = typography.body.copy(color = colors.cardForeground),
                            singleLine = true,
                            cursorBrush = SolidColor(colors.primary),
                            decorationBox = { innerTextField ->
                                if (query.isEmpty()) {
                                    Text(
                                        text = placeholder,
                                        style = typography.body.copy(
                                            color = colors.mutedForeground.copy(alpha = 0.5f),
                                        ),
                                    )
                                }
                                innerTextField()
                            },
                        )

                        Text(
                            text = "ESC",
                            modifier = Modifier
                                .background(colors.surface3)
                                .border(1.dp, colors.border, RoundedCornerShape(0.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            style = TextStyle(
                                fontFamily = com.selios.reend.foundation.theme.JetBrainsMono,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = colors.mutedForeground,
                            ),
                        )
                    }

                    // Divider
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.border),
                    )

                    // Results
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = ReEndSpace.s2)
                            .semantics { role = Role.DropdownList },
                    ) {
                        if (filtered.isEmpty()) {
                            Text(
                                text = "No results found.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s8),
                                style = typography.bodySm.copy(color = colors.mutedForeground),
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            var counter = 0
                            for (group in filtered) {
                                Text(
                                    text = group.label.uppercase(),
                                    modifier = Modifier.padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s2),
                                    style = TextStyle(
                                        fontFamily = Orbitron,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Normal,
                                        letterSpacing = 0.12.em,
                                    ),
                                    color = colors.mutedForeground,
                                )

                                for (item in group.items) {
                                    val index = counter
                                    counter += 1
                                    val isActive = index == activeIndex

                                    key(item.id) {
                                        val interaction = remember(item.id) { MutableInteractionSource() }
                                        val hovered by interaction.collectIsHoveredAsState()
                                        LaunchedEffect(hovered) {
                                            if (hovered) activeIndex = index
                                        }

                                        // `transition-colors` de 150 ms entre activo/inactivo.
                                        val itemSpec =
                                            tween<Color>(if (reduceMotion) 0 else ReEndDuration.fast, easing = ReEndEasing.sharp)
                                        val rowBackground by animateColorAsState(
                                            targetValue = if (isActive) colors.primary.copy(alpha = 0.08f) else Color.Transparent,
                                            animationSpec = itemSpec,
                                            label = "commandItemBackground",
                                        )
                                        val rowForeground by animateColorAsState(
                                            targetValue = if (isActive) colors.primary else colors.mutedForeground,
                                            animationSpec = itemSpec,
                                            label = "commandItemForeground",
                                        )

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 44.dp)
                                                .background(rowBackground)
                                                .hoverable(interaction)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = { selectItem(item) },
                                                )
                                                .padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s2)
                                                .semantics {
                                                    role = Role.Button
                                                    selected = isActive
                                                },
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
                                        ) {
                                            Text(
                                                text = if (item.recent) "◆" else "◇",
                                                style = TextStyle(fontSize = 8.sp, lineHeight = 10.sp),
                                                color = colors.primary,
                                            )
                                            Text(
                                                text = item.label,
                                                style = typography.bodySm.copy(
                                                    color = rowForeground,
                                                    lineHeight = 20.sp,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (inAppOverlay) {
        // Modo opt-in: Box + scrim en la composición actual. ReEndOverlayHost desenfoca
        // el contenido de debajo mientras el palette está compuesto.
        if (LocalOnBackPressedDispatcherOwner.current != null) {
            BackHandler { onOpenChange(false) }
        }
        ReEndInAppOverlayEffect(backdropBlurRadius)
        Box(modifier = Modifier.fillMaxSize()) {
            overlayContent()
        }
    } else {
        Dialog(
            onDismissRequest = { onOpenChange(false) },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
            ),
        ) {
            overlayContent()
        }
    }
}
