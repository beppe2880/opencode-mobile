package com.selios.reend.components.utility

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.ReEndTheme
import kotlinx.coroutines.delay

/**
 * Conmutador de tema ReEnd — portado de `ThemeSwitcher`.
 *
 * Icono lucide Sun/Moon (16 dp) con `p-2` y hover `text-primary`. Al alternar,
 * el icono rota 360°, escala a 0 y desaparece en 500 ms con
 * `cubic-bezier(0.25, 0.8, 0.25, 1)`, y vuelve a aparecer.
 *
 * API controlada: recibe [isLight] y delega el cambio en [onToggle]. Si se pasa
 * [preference], ese estado manda sobre [isLight] y el toggle se persiste (si la
 * preferencia tiene almacén). `onToggle` se sigue invocando para que el host pueda
 * reaccionar (por ejemplo, cambiar `darkTheme`).
 *
 * @param preference preferencia opcional de [rememberReEndThemePreference].
 */
@Composable
fun ReEndThemeSwitcher(
    isLight: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    preference: ReEndThemePreference? = null,
) {
    ReEndThemeSwitcherImpl(
        isLight = preference?.isLight ?: isLight,
        onToggle = {
            preference?.toggle()
            onToggle()
        },
        modifier = modifier,
    )
}

/**
 * Variante que usa directamente una [ReEndThemePreference] (normalmente creada con
 * [rememberReEndThemePreference]) y notifica el nuevo valor con [onToggle].
 */
@Composable
fun ReEndThemeSwitcher(
    preference: ReEndThemePreference,
    modifier: Modifier = Modifier,
    onToggle: (isLight: Boolean) -> Unit = {},
) {
    ReEndThemeSwitcherImpl(
        isLight = preference.isLight,
        onToggle = {
            preference.toggle()
            onToggle(preference.isLight)
        },
        modifier = modifier,
    )
}

@Composable
private fun ReEndThemeSwitcherImpl(
    isLight: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    var animationKey by remember { mutableIntStateOf(0) }
    var animating by remember { mutableStateOf(false) }

    LaunchedEffect(animationKey) {
        if (animationKey == 0) return@LaunchedEffect
        animating = true
        delay(ReEndDuration.slow.toLong())
        animating = false
    }

    val spec: AnimationSpec<Float> =
        if (reduceMotion) snap() else tween(ReEndDuration.slow, easing = ReEndEasing.default)
    val rotation by animateFloatAsState(
        targetValue = if (animating) 360f else 0f,
        animationSpec = spec,
        label = "themeRotation",
    )
    val scale by animateFloatAsState(
        targetValue = if (animating) 0f else 1f,
        animationSpec = spec,
        label = "themeScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (animating) 0f else 1f,
        animationSpec = spec,
        label = "themeAlpha",
    )
    val tint by animateColorAsState(
        targetValue = if (hovered) colors.primary else colors.mutedForeground,
        animationSpec = tween(if (reduceMotion) 0 else ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "themeTint",
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(
                role = Role.Button,
                interactionSource = interaction,
                indication = null,
                onClick = {
                    animationKey += 1
                    onToggle()
                },
            )
            .semantics {
                contentDescription = if (isLight) "Switch to dark mode" else "Switch to light mode"
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            // Mismos glifos lucide que la web: luna en claro, sol en oscuro.
            imageVector = if (isLight) ReEndIcons.Moon else ReEndIcons.Sun,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer {
                    rotationZ = rotation
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                },
        )
    }
}
