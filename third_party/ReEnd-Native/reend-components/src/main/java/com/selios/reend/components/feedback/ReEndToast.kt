package com.selios.reend.components.feedback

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.ReEndShadows
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndBoxShadow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/** Variantes de toast portadas desde `sonner` (info/success/warning/error). */
enum class ReEndToastVariant {
    Info, Success, Warning, Error;

    /** Duración de auto-dismiss por defecto (ms). `0`/negativo = no auto-dismiss. */
    val defaultDurationMillis: Long
        get() = when (this) {
            Info -> 5_000L
            Success -> 4_000L
            Warning -> 8_000L
            Error -> 0L
        }
}

/** Un toast en cola, equivalente a un `<Toast>` de radix + opciones de sonner. */
data class ReEndToast(
    val id: Long,
    val title: String?,
    val description: String?,
    val variant: ReEndToastVariant,
    val durationMillis: Long,
    val actionLabel: String?,
    val onAction: (() -> Unit)?,
    val dismissible: Boolean,
)

/**
 * Estado observable de la cola de toasts. Es una clase pura (JVM) sin dependencias
 * de composición: se puede crear en un ViewModel o recordar con `remember`.
 */
@Stable
class ReEndToastState(private val limit: Int = 3) {

    private val nextId = AtomicLong(0L)
    private val _toasts = mutableStateListOf<ReEndToast>()

    /** Toasts actualmente visibles (más antiguo primero). */
    val toasts: List<ReEndToast> get() = _toasts

    fun show(
        title: String? = null,
        description: String? = null,
        variant: ReEndToastVariant = ReEndToastVariant.Info,
        durationMillis: Long = variant.defaultDurationMillis,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        dismissible: Boolean = true,
    ): Long {
        val id = nextId.getAndIncrement()
        if (limit > 0) {
            while (_toasts.size >= limit) _toasts.removeAt(0)
        }
        _toasts += ReEndToast(id, title, description, variant, durationMillis, actionLabel, onAction, dismissible)
        return id
    }

    fun info(title: String? = null, description: String? = null, durationMillis: Long = ReEndToastVariant.Info.defaultDurationMillis, actionLabel: String? = null, onAction: (() -> Unit)? = null) =
        show(title, description, ReEndToastVariant.Info, durationMillis, actionLabel, onAction)

    fun success(title: String? = null, description: String? = null, durationMillis: Long = ReEndToastVariant.Success.defaultDurationMillis, actionLabel: String? = null, onAction: (() -> Unit)? = null) =
        show(title, description, ReEndToastVariant.Success, durationMillis, actionLabel, onAction)

    fun warning(title: String? = null, description: String? = null, durationMillis: Long = ReEndToastVariant.Warning.defaultDurationMillis, actionLabel: String? = null, onAction: (() -> Unit)? = null) =
        show(title, description, ReEndToastVariant.Warning, durationMillis, actionLabel, onAction)

    fun error(title: String? = null, description: String? = null, durationMillis: Long = ReEndToastVariant.Error.defaultDurationMillis, actionLabel: String? = null, onAction: (() -> Unit)? = null) =
        show(title, description, ReEndToastVariant.Error, durationMillis, actionLabel, onAction)

    fun dismiss(id: Long) {
        _toasts.removeAll { it.id == id }
    }

    fun clear() {
        _toasts.clear()
    }
}

/**
 * Host de toasts. Réplica del viewport de `toast.tsx` + `sonner.tsx`:
 * - móvil (`< sm` = 640 dp): arriba, ancho completo, apilado invertido (el más nuevo arriba);
 * - escritorio: abajo-derecha, máx. 420 dp, el más nuevo junto al borde inferior.
 *
 * Pausa el auto-dismiss mientras el puntero está sobre el toast, como radix/sonner.
 */
@Composable
fun ReEndToastHost(
    state: ReEndToastState,
    modifier: Modifier = Modifier,
) {
    val leaving = remember { mutableStateMapOf<Long, Boolean>() }
    val scope = rememberCoroutineScope()

    fun requestDismiss(id: Long) {
        if (leaving[id] == true) return
        leaving[id] = true
        scope.launch {
            delay(ReEndDuration.fast.toLong())
            state.dismiss(id)
            leaving.remove(id)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(ReEndSpace.s4),
    ) {
        val compact = maxWidth < 640.dp
        val fullWidthToast = maxWidth < 768.dp
        val ordered = if (compact) state.toasts.asReversed() else state.toasts

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(
                ReEndSpace.s3,
                if (compact) Alignment.Top else Alignment.Bottom,
            ),
            horizontalAlignment = if (compact) Alignment.CenterHorizontally else Alignment.End,
        ) {
            ordered.forEach { toast ->
                androidx.compose.runtime.key(toast.id) {
                    ReEndToastItem(
                        toast = toast,
                        leaving = leaving[toast.id] == true,
                        slideFromTop = compact,
                        fullWidth = fullWidthToast,
                        onDismiss = { requestDismiss(toast.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReEndToastItem(
    toast: ReEndToast,
    leaving: Boolean,
    slideFromTop: Boolean,
    fullWidth: Boolean,
    onDismiss: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val shape = RoundedCornerShape(0.dp)
    val accent = accentFor(toast.variant)
    val isError = toast.variant == ReEndToastVariant.Error
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val reduceMotion = ReEndTheme.reduceMotion

    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    val duration = if (reduceMotion) 0 else ReEndDuration.fast
    val progress by animateFloatAsState(
        targetValue = if (shown && !leaving) 1f else 0f,
        animationSpec = tween(duration, easing = ReEndEasing.cssEase),
        label = "toastProgress",
    )

    // Auto-dismiss con pausa al pasar el puntero (radix/sonner pausan en hover/focus).
    var remaining by remember(toast.id) { mutableLongStateOf(toast.durationMillis) }
    LaunchedEffect(toast.id, hovered, toast.durationMillis) {
        if (toast.durationMillis <= 0L || hovered || leaving) return@LaunchedEffect
        var left = remaining
        while (left > 0L) {
            val step = minOf(100L, left)
            delay(step)
            left -= step
            remaining = left
        }
        onDismiss()
    }

    val borderColor = if (isError) colors.destructive.copy(alpha = 0.40f) else colors.border

    Box(
        modifier = Modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier.width(388.dp))
            .graphicsLayer {
                // Entrada: 100 % de la altura propia (`slide-in-from-*-full`).
                // Salida: `slide-out-to-right-full` + `fade-out-80` (opacidad final 0.8).
                alpha = if (leaving) 0.8f + 0.2f * progress else progress
                translationY = if (leaving) {
                    0f
                } else {
                    (1f - progress) * size.height * (if (slideFromTop) -1f else 1f)
                }
                translationX = if (leaving) (1f - progress) * size.width else 0f
            }
            .reEndBoxShadow(ReEndShadows.lg(colors.primary), shape)
            .reEndBoxShadow(ReEndShadows.lgSecondary(colors.primary), shape)
            .clip(shape)
            .background(colors.surface2, shape)
            .border(1.dp, borderColor, shape)
            .drawBehind { drawRect(accent, size = Size(3.dp.toPx(), size.height)) }
            .semantics {
                liveRegion = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite
            }
            .hoverable(interaction),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = ReEndSpace.s6, top = ReEndSpace.s6, end = 48.dp, bottom = ReEndSpace.s6),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s4),
        ) {
            Text(
                text = glyphFor(toast.variant),
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                lineHeight = 14.sp,
                color = accent,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(ReEndSpace.s1),
            ) {
                toast.title?.let {
                    Text(
                        text = it.uppercase(),
                        fontFamily = Orbitron,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        letterSpacing = 0.05.em,
                        color = colors.foreground,
                    )
                }
                toast.description?.let {
                    Text(
                        text = it,
                        fontFamily = Inter,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = colors.mutedForeground,
                    )
                }
            }
            if (toast.actionLabel != null && toast.onAction != null) {
                val actionLabel = toast.actionLabel
                val onAction = toast.onAction
                ReEndToastAction(
                    label = actionLabel,
                    onClick = { onAction.invoke() },
                )
            }
        }
        if (toast.dismissible) {
            ToastCloseButton(
                modifier = Modifier.align(Alignment.TopEnd),
                isError = isError,
                onClick = onDismiss,
            )
        }
    }
}

/** `ToastAction` + `sonner.actionButton`: h-8, px-3, text-sm font-medium, bg-primary. */
@Composable
private fun ReEndToastAction(label: String, onClick: () -> Unit) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(0.dp))
            .background(colors.primary)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = ReEndSpace.s3),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = Inter,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.primaryForeground,
        )
    }
}

@Composable
private fun ToastCloseButton(
    modifier: Modifier = Modifier,
    isError: Boolean,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val tint = when {
        isError && hovered -> colors.foreground
        isError -> colors.red.copy(alpha = 0.75f)
        hovered -> colors.foreground
        else -> colors.foreground.copy(alpha = 0.50f)
    }
    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = "Dismiss notification" },
        contentAlignment = Alignment.Center,
    ) {
        // `X` de lucide (`h-4 w-4`).
        Icon(
            imageVector = ReEndIcons.X,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun accentFor(variant: ReEndToastVariant): Color {
    val colors = ReEndTheme.colors
    return when (variant) {
        ReEndToastVariant.Info -> colors.blue
        ReEndToastVariant.Success -> colors.green
        ReEndToastVariant.Warning -> colors.orange
        ReEndToastVariant.Error -> colors.destructive
    }
}

private fun glyphFor(variant: ReEndToastVariant): String = when (variant) {
    ReEndToastVariant.Info -> "◆"
    ReEndToastVariant.Success -> "✓"
    ReEndToastVariant.Warning -> "⚠"
    ReEndToastVariant.Error -> "✕"
}
