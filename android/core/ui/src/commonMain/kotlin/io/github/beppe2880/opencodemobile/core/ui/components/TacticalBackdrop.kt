package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.selios.reend.foundation.theme.ReEndParticleField
import com.selios.reend.foundation.theme.ReEndParticleSpeed
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.ReEndTopographicBackground
import io.github.beppe2880.opencodemobile.core.domain.EffectsLevel

/** The effects budget selected in Settings; the app shell provides it. */
val LocalEffectsLevel = staticCompositionLocalOf { EffectsLevel.Balanced }

/**
 * Shared tactical backdrop: topographic contours, particles and a translucent scrim.
 * Screens use a transparent container so the contours remain visible without hurting
 * text contrast.
 */
@Composable
fun TacticalBackdrop(
    modifier: Modifier = Modifier,
    interactive: Boolean = false,
    particleCount: Int = 10,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val level = LocalEffectsLevel.current
    val animate = !reduceMotion && level != EffectsLevel.Minimal && level != EffectsLevel.Off
    val count = when (level) {
        EffectsLevel.Full -> particleCount * 2
        EffectsLevel.Balanced -> particleCount
        EffectsLevel.Minimal, EffectsLevel.Off -> 0
    }
    if (level == EffectsLevel.Off) {
        Box(modifier.fillMaxSize().background(colors.background), content = content)
    } else {
        ReEndTopographicBackground(
            modifier = modifier.fillMaxSize(),
            color = colors.primary.copy(alpha = 0.12f),
            bands = 12,
            centers = 3,
            animate = animate,
            interactive = interactive,
        ) {
            Box(Modifier.fillMaxSize().background(colors.background.copy(alpha = 0.72f)))
            if (!reduceMotion && count > 0) {
                ReEndParticleField(
                    modifier = Modifier.fillMaxSize(),
                    count = count,
                    color = colors.primary,
                    speed = ReEndParticleSpeed.Slow,
                    minAlpha = 0.12f,
                    maxAlpha = 0.32f,
                )
            }
            content()
        }
    }
}
