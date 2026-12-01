package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.selios.reend.foundation.theme.ReEndParticleField
import com.selios.reend.foundation.theme.ReEndParticleSpeed
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.ReEndTopographicBackground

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
    ReEndTopographicBackground(
        modifier = modifier.fillMaxSize(),
        color = colors.primary.copy(alpha = 0.12f),
        bands = 12,
        centers = 3,
        animate = !reduceMotion,
        interactive = interactive,
    ) {
        Box(Modifier.fillMaxSize().background(colors.background.copy(alpha = 0.72f)))
        if (!reduceMotion && particleCount > 0) {
            ReEndParticleField(
                modifier = Modifier.fillMaxSize(),
                count = particleCount,
                color = colors.primary,
                speed = ReEndParticleSpeed.Slow,
                minAlpha = 0.12f,
                maxAlpha = 0.32f,
            )
        }
        content()
    }
}
