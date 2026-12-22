package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import io.github.beppe2880.opencodemobile.core.ui.components.OcSliderRow
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_ios_text_size_label
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoUserBubble
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val SCALE_START = 1f
private const val SCALE_LAST = 1.5f
private val SCALES = 0.8f..1.8f

/** The iOS text size slider is dragged, and the chat under it grows at once. */
@Composable
internal fun IosTextSizeDemo(active: Boolean) {
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var dragging by remember { mutableStateOf(false) }
    var rested by remember { mutableStateOf(SCALE_LAST) }
    // The scene shows its own sizes, whatever the size of the phone it runs on.
    val density = Density(LocalDensity.current.density, fontScale = 1f)
    val row = targets.bounds("slider")
    val exact = if (dragging && row != null) scaleAt(sliderFraction(row, finger.position.x, density)) else rested
    // iOS moves between fixed sizes.
    val scale = (exact * 10).roundToInt() / 10f
    DemoLoop(active, finalFrame = {
        finger.hide()
        dragging = false
        rested = SCALE_LAST
    }) {
        dragging = false
        rested = SCALE_START
        delay(900)
        targets.bounds("slider")?.let { slider ->
            finger.show(sliderThumb(slider, fractionOf(SCALE_START), density))
            dragging = true
            finger.drag(sliderThumb(slider, fractionOf(SCALE_LAST), density), durationMillis = 1600)
            rested = SCALE_LAST
            dragging = false
        }
        finger.hide()
        delay(2600)
    }
    CompositionLocalProvider(LocalDensity provides density) {
        Box(Modifier.fillMaxSize().then(targets.root())) {
            Column {
                Box(Modifier.then(targets.target("slider"))) {
                    OcSliderRow(
                        title = stringResource(Res.string.tips_ios_text_size_label),
                        value = scale,
                        onValueChange = {},
                        valueRange = SCALES,
                        valueLabel = "${(scale * 100).roundToInt()}%",
                    )
                }
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    Column(
                        Modifier.padding(horizontal = OcSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                    ) {
                        DemoUserBubble("Add a dark mode toggle")
                        Text(
                            "Done. The toggle is in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OcTheme.colors.textBase,
                        )
                    }
                }
            }
            finger.Draw()
        }
    }
}

private fun scaleAt(fraction: Float): Float = SCALES.start + (SCALES.endInclusive - SCALES.start) * fraction

private fun fractionOf(scale: Float): Float = (scale - SCALES.start) / (SCALES.endInclusive - SCALES.start)
