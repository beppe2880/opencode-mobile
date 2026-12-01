package com.selios.reend.components.feedback

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.selios.reend.components.core.reEndSafeArea
import com.selios.reend.components.overlay.ReEndBackdropBlurRadius
import com.selios.reend.components.overlay.ReEndInAppOverlayEffect
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/** Tamaños de diálogo portados de `dialogContentVariants`. */
enum class ReEndDialogSize {
    Sm, Md, Lg, Xl, Fullscreen;

    internal fun maxWidth(): Dp = when (this) {
        Sm -> 400.dp
        Md -> 540.dp
        Lg -> 720.dp
        Xl -> 960.dp
        Fullscreen -> Dp.Unspecified
    }
}

/**
 * Diálogo modal portado de `Dialog` (radix). Se muestra únicamente mientras está
 * compuesto: compónelo bajo un `if (open) { ... }`.
 *
 * Réplica del overlay (`bg-black/75` + fade), del panel (`bg-surface-3`, borde,
 * sombra, `max-h-[90vh]`, `animate-dialog-in`) y de header/footer con divisores.
 *
 * @param dismissOnBackPress cierra con el botón/gesto atrás.
 * @param dismissOnClickOutside cierra al pulsar el scrim.
 * @param contentPadding padding del cuerpo (el original `DialogContent` no añade
 *   padding; los slots web sí; por defecto se mantiene el del cuerpo nativo).
 * @param bodyScrollable permite que el cuerpo haga scroll (web: `overflow-y-auto`).
 * @param header fila superior (borde inferior).
 * @param footer fila inferior alineada a la derecha (borde superior).
 * @param windowInsets insets de *safe area* aplicados alrededor del panel.
 * @param applyWindowInsets permite desactivar el padding de safe-area.
 * @param inAppOverlay renderiza el diálogo en la composición actual (`Box` + scrim) en
 *   lugar de abrir una ventana `Dialog`. Es un modo *opt-in* que permite el
 *   `backdrop-blur` real cuando se compone dentro del slot `overlay` de
 *   [com.selios.reend.components.overlay.ReEndOverlayHost]. Sin host se renderiza
 *   en línea (limitado al padre) y sin desenfoque. Por defecto se conserva el
 *   comportamiento de ventana.
 * @param backdropBlurRadius radio solicitado al host en modo [inAppOverlay]
 *   (`backdrop-blur-[4px]` en la web).
 * @param content cuerpo.
 */
@Composable
fun ReEndDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    size: ReEndDialogSize = ReEndDialogSize.Md,
    title: String? = null,
    text: String? = null,
    showCloseButton: Boolean = true,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = ReEndSpace.s6, vertical = ReEndSpace.s4),
    bodyScrollable: Boolean = true,
    header: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable RowScope.() -> Unit)? = null,
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    applyWindowInsets: Boolean = true,
    inAppOverlay: Boolean = false,
    backdropBlurRadius: Dp = ReEndBackdropBlurRadius,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val shape = RoundedCornerShape(0.dp)

    // Entrada: `animate-fade-in` del overlay + `animate-dialog-in` del panel.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    // `animate-fade-in` / `animate-dialog-in` declaran `0.3s ease` (catálogo DialogIn).
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = ReEndMotionSpecs.dialogIn<Float>(reduceMotion),
        label = "dialogIn",
    )

    val overlayContent: @Composable () -> Unit = {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val maxPanelHeight = maxHeight * 0.9f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.75f * progress))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { if (dismissOnClickOutside) onDismissRequest() },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (applyWindowInsets) {
                                Modifier.reEndSafeArea(windowInsets)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = modifier
                            .graphicsLayer {
                                alpha = progress
                                scaleX = ReEndMotionSpecs.dialogInitialScale +
                                    (1f - ReEndMotionSpecs.dialogInitialScale) * progress
                                scaleY = ReEndMotionSpecs.dialogInitialScale +
                                    (1f - ReEndMotionSpecs.dialogInitialScale) * progress
                                // `dialog-in` va de translateY(-48%) a -50%: 2 % de la altura del panel.
                                translationY = (1f - progress) * this.size.height * 0.02f
                            }
                            .then(sizeModifier(size, maxPanelHeight))
                            .shadow(
                                elevation = 20.dp,
                                shape = shape,
                                clip = false,
                                ambientColor = Color.Black,
                                spotColor = Color.Black,
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { /* consume clicks sobre el panel */ },
                        shape = shape,
                        color = colors.surface3,
                        border = BorderStroke(1.dp, colors.border),
                    ) {
                        Box {
                            Column(
                                Modifier
                                    .then(
                                        if (size == ReEndDialogSize.Fullscreen) Modifier.fillMaxSize()
                                        else Modifier.fillMaxWidth(),
                                    ),
                            ) {
                                when {
                                    header != null -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = ReEndSpace.s6, vertical = ReEndSpace.s4),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) { header() }
                                        DialogDivider(colors.border)
                                    }
                                    title != null -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = ReEndSpace.s6, top = ReEndSpace.s4, bottom = ReEndSpace.s4, end = 56.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = title.uppercase(),
                                                fontFamily = Orbitron,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                letterSpacing = 0.05.em,
                                                color = colors.foreground,
                                                modifier = Modifier.semantics { heading() },
                                            )
                                        }
                                        DialogDivider(colors.border)
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .then(
                                            if (bodyScrollable) {
                                                Modifier
                                                    .weight(1f, fill = false)
                                                    .verticalScroll(rememberScrollState())
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .padding(contentPadding),
                                ) {
                                    text?.let {
                                        Text(
                                            text = it,
                                            fontFamily = Inter,
                                            fontSize = 14.sp,
                                            lineHeight = 20.sp,
                                            color = colors.mutedForeground,
                                        )
                                    }
                                    content()
                                }

                                if (footer != null) {
                                    DialogDivider(colors.border)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = ReEndSpace.s6, vertical = ReEndSpace.s4),
                                        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3, Alignment.End),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) { footer() }
                                }
                            }
                            if (showCloseButton) {
                                DialogCloseButton(onClick = onDismissRequest)
                            }
                        }
                    }
                }
            }
        }
    }

    if (inAppOverlay) {
        // Modo opt-in: misma composición (Box + scrim). Si hay un ReEndOverlayHost
        // encima, el host desenfoca el contenido mientras este diálogo está compuesto.
        if (dismissOnBackPress && LocalOnBackPressedDispatcherOwner.current != null) {
            BackHandler { onDismissRequest() }
        }
        ReEndInAppOverlayEffect(backdropBlurRadius)
        Box(modifier = Modifier.fillMaxSize()) {
            overlayContent()
        }
    } else {
        Dialog(
            onDismissRequest = onDismissRequest,
            properties = DialogProperties(
                dismissOnBackPress = dismissOnBackPress,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
            ),
        ) {
            overlayContent()
        }
    }
}

@Composable
private fun BoxScope.DialogCloseButton(onClick: () -> Unit) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    // `transition-colors` de Tailwind (150 ms, cubic-bezier(.4,0,.2,1)).
    val color by animateColorAsState(
        targetValue = if (hovered) colors.foreground else colors.mutedForeground,
        animationSpec = tween(
            if (reduceMotion) 0 else ReEndDuration.fast,
            easing = ReEndEasing.sharp,
        ),
        label = "dialogCloseColor",
    )
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .size(48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = "Close" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "✕",
            fontFamily = JetBrainsMono,
            fontSize = 14.sp,
            lineHeight = 14.sp,
            color = color,
        )
    }
}

@Composable
private fun DialogDivider(color: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color),
    )
}

private fun sizeModifier(size: ReEndDialogSize, maxPanelHeight: Dp): Modifier = when (size) {
    ReEndDialogSize.Fullscreen -> Modifier.fillMaxSize()
    else -> Modifier
        .fillMaxWidth()
        .widthIn(max = size.maxWidth())
        .heightIn(max = maxPanelHeight)
}
