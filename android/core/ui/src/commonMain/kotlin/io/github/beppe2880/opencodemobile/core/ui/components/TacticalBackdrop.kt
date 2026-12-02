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
 * The tactical background used by the command screens: a topographic field with a dimming
 * layer so content stays readable.
 *
 * The topographic lines only move with [EffectsLevel.Full]; the default Balanced level keeps
 * them static, so an idle screen draws nothing continuously. [neural] is a deliberate opt-in
 * for short-lived AI activity (a generation in progress, live operations): it adds the
 * particle network on top, and it is never on for a screen that is merely open.
 */
@Composable
fun TacticalBackdrop(
    modifier: Modifier = Modifier,
    interactive: Boolean = false,
    neural: Boolean = false,
    neuralParticles: Int = 8,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val level = LocalEffectsLevel.current
    val animate = !reduceMotion && level == EffectsLevel.Full
    if (level == EffectsLevel.Off) {
        Box(modifier.fillMaxSize().background(colors.background), content = content)
    } else {
        ReEndTopographicBackground(
            modifier = modifier.fillMaxSize(),
            color = colors.primary.copy(alpha = 0.12f),
            bands = 12,
            centers = 3,
            animate = animate,
            interactive = interactive && animate,
        ) {
            Box(Modifier.fillMaxSize().background(colors.background.copy(alpha = 0.72f)))
            if (neural && !reduceMotion && level != EffectsLevel.Minimal) {
                ReEndParticleField(
                    modifier = Modifier.fillMaxSize(),
                    count = if (level == EffectsLevel.Full) neuralParticles * 2 else neuralParticles,
                    color = colors.primary,
                    speed = ReEndParticleSpeed.Slow,
                    minAlpha = 0.10f,
                    maxAlpha = 0.24f,
                )
            }
            content()
        }
    }
}
