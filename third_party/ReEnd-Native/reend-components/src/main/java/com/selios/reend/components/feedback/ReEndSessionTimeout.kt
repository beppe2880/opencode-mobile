package com.selios.reend.components.feedback

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndKeyframe
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndInfiniteFloat

/**
 * Modal de expiración de sesión portado de `SessionTimeoutModal`.
 *
 * - Título centrado "⏱ SESSION EXPIRING" (16 sp).
 * - Cuenta atrás 48 sp con corchetes de esquina y color naranja/rojo.
 * - Pulso: 2 s cuando queda <= [warningAt]; 0,5 s cuando queda <= 30 s.
 * - Barra de progreso de 128×2 dp con transición de 1 s.
 *
 * @param open si está visible. Compón este composable bajo `if (open)` o pásalo como
 *   guarda (equivalente a `<Dialog open={open}>`).
 * @param onAutoLogout se invoca cuando la cuenta atrás llega a 0.
 * @param onDismissRequest cierre opcional (X, scrim, back). La web es un `Dialog`
 *   controlado sin `onOpenChange`, así que por defecto no se cierra.
 */
@Composable
fun ReEndSessionTimeout(
    secondsRemaining: Int,
    onExtend: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    open: Boolean = true,
    onAutoLogout: (() -> Unit)? = null,
    onDismissRequest: (() -> Unit)? = null,
    warningAt: Int = 60,
) {
    LaunchedEffect(open, secondsRemaining) {
        if (open && secondsRemaining <= 0 && onAutoLogout != null) {
            onAutoLogout()
        }
    }

    if (!open) return

    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val isCritical = secondsRemaining <= warningAt
    val isUrgent = secondsRemaining <= 30
    val accent = if (isCritical) colors.red else colors.orange
    val progress = if (warningAt > 0) {
        (secondsRemaining / (warningAt * 2f) * 100f).coerceIn(0f, 100f)
    } else {
        0f
    }
    val pulseAlpha = countdownPulseAlpha(
        active = isCritical && !reduceMotion,
        urgent = isUrgent,
    )

    ReEndDialog(
        // Fiel a la web: sin `onOpenChange`, X/scrim/back no cierran salvo que se pase handler.
        onDismissRequest = { onDismissRequest?.invoke() },
        modifier = modifier,
        size = ReEndDialogSize.Sm,
        showCloseButton = true,
        contentPadding = PaddingValues(0.dp),
        bodyScrollable = false,
        header = {
            Text(
                text = "⏱ SESSION EXPIRING",
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.05.em,
                color = colors.foreground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { heading() },
            )
        },
        footer = {
            ReEndButton(
                onClick = onLogout,
                variant = ReEndButtonVariant.Ghost,
                size = ReEndButtonSize.Md,
            ) { Text("LOG OUT") }
            ReEndButton(
                onClick = onExtend,
                variant = ReEndButtonVariant.Primary,
                size = ReEndButtonSize.Md,
            ) { Text("STAY CONNECTED") }
        },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ReEndSpace.s8),
        ) {
            Text(
                text = "Your session will expire due to inactivity. Stay connected to continue.",
                fontFamily = Inter,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.mutedForeground,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = ReEndSpace.s5),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
                modifier = Modifier.padding(vertical = ReEndSpace.s8),
            ) {
                CountdownDisplay(
                    secondsRemaining = secondsRemaining,
                    accent = accent,
                    alpha = pulseAlpha,
                )
                Text(
                    text = "REMAINING",
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.15.em,
                    color = colors.mutedForeground,
                )
                CountdownProgress(
                    fraction = progress / 100f,
                    accent = accent,
                )
            }
        }
    }
}

@Composable
private fun CountdownDisplay(
    secondsRemaining: Int,
    accent: androidx.compose.ui.graphics.Color,
    alpha: Float,
) {
    val bracketColor = accent.copy(alpha = 0.35f)
    Box {
        Text(
            text = formatSessionCountdown(secondsRemaining),
            style = TextStyle(
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = 48.sp,
                letterSpacing = 0.12.em,
                fontFeatureSettings = "tnum",
                color = accent,
            ),
            modifier = Modifier
                .graphicsLayer { this.alpha = alpha }
                // `aria-live="polite" aria-atomic="true"` de la web.
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = ReEndSpace.s2),
        )
        Text("◤", modifier = Modifier.align(Alignment.TopStart).offset(x = (-8).dp, y = (-4).dp), fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 10.sp, color = bracketColor)
        Text("◥", modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-4).dp), fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 10.sp, color = bracketColor)
        Text("◣", modifier = Modifier.align(Alignment.BottomStart).offset(x = (-8).dp, y = 4.dp), fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 10.sp, color = bracketColor)
        Text("◢", modifier = Modifier.align(Alignment.BottomEnd).offset(x = 8.dp, y = 4.dp), fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 10.sp, color = bracketColor)
    }
}

@Composable
private fun CountdownProgress(
    fraction: Float,
    accent: androidx.compose.ui.graphics.Color,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (reduceMotion) snap() else tween(
            ReEndKeyframe.Rotate.durationMillis,
            easing = ReEndEasing.sharp,
        ),
        label = "countdownProgress",
    )
    Box(
        Modifier
            .width(128.dp)
            .height(2.dp)
            .background(colors.surface0),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .background(accent),
        )
    }
}

@Composable
private fun countdownPulseAlpha(active: Boolean, urgent: Boolean): Float {
    val reduceMotion = ReEndTheme.reduceMotion
    // Urgente: 500 ms `ease-in-out`; crítico: `animate-pulse` de Tailwind (2 s).
    val pulse = reEndInfiniteFloat(
        spec = if (urgent) {
            ReEndMotionSpecs.pulseAlphaLoop(
                durationMillis = ReEndDuration.slow,
                easing = ReEndEasing.inOut,
            )
        } else {
            ReEndMotionSpecs.pulseAlphaLoop()
        },
        initialValue = 1f,
        targetValue = 0.5f,
        label = "countdown-pulse",
        reduceMotion = reduceMotion,
        frozenValue = 1f,
    )
    return if (active) pulse else 1f
}

/** Formatea una cuenta atrás en segundos como `mm:ss`. */
fun formatSessionCountdown(seconds: Int): String {
    val clamped = seconds.coerceAtLeast(0)
    val m = clamped / 60
    val s = clamped % 60
    return "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
}
