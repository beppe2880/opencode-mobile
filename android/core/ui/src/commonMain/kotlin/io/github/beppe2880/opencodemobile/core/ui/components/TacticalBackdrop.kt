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
 * Fondo único de pantalla (field-bloom): contornos topográficos de tinta al 9 %.
 *
 * El papel/paneles del contenido son opacos, así que la prosa nunca se lee sobre los
 * contornos. Las líneas solo se mueven con [EffectsLevel.Full]; el nivel Balanced las
 * mantiene estáticas. [neural] es opt-in para trabajo vivo (generación en curso) y
 * comunica estado; nunca se activa para una pantalla que está simplemente abierta.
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
            color = colors.foreground.copy(alpha = 0.09f),
            bands = 12,
            centers = 3,
            animate = animate,
            interactive = interactive && animate,
        ) {
            if (neural && !reduceMotion && level != EffectsLevel.Minimal) {
                ReEndParticleField(
                    modifier = Modifier.fillMaxSize(),
                    count = if (level == EffectsLevel.Full) neuralParticles * 2 else neuralParticles,
                    color = colors.foreground,
                    speed = ReEndParticleSpeed.Slow,
                    minAlpha = 0.10f,
                    maxAlpha = 0.24f,
                )
            }
            content()
        }
    }
}
