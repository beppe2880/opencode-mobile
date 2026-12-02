package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.data.ReEndDescriptionDetail
import com.selios.reend.components.data.ReEndDescriptionTerm
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndFieldMotion
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndHatch
import com.selios.reend.foundation.theme.saira

/**
 * Console entrance: board content is revealed top→bottom through an animated clip
 * rect (520 ms mech) with a 100 ms stagger per board index. Skipped entirely under
 * reduced motion; the progress is remembered only for the first composition.
 */
@Composable
fun PowerIn(
    index: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduceMotion = ReEndTheme.reduceMotion
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = ReEndFieldMotion.POWER,
                    delayMillis = index * 100,
                    easing = ReEndEasing.mech,
                ),
            )
        }
    }
    Box(
        modifier = modifier.drawWithContent {
            clipRect(bottom = size.height * progress.value) {
                this@drawWithContent.drawContent()
            }
        },
    ) {
        content()
    }
}

/**
 * Busy hatch: draws the diagonal 斜线纹 hatch (foreground ink at 22 %) over the wrapped
 * control while [busy] is true. The wrapped control keeps its own spinner and clicks.
 */
@Composable
fun ButtonBusy(
    busy: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    Box(modifier = modifier) {
        content()
        if (busy) {
            Box(modifier = Modifier.matchParentSize().reEndHatch(colors.foreground))
        }
    }
}

/**
 * Done pass: arms when [busy] rises, and on a clean drop ([failed] false) sweeps a
 * signal band across the acted row once (600 ms mech). Reduced motion skips the sweep.
 */
@Composable
fun DoneFlash(
    busy: Boolean,
    failed: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val sweeping = remember { mutableStateOf(false) }
    var wasBusy by remember { mutableStateOf(false) }
    LaunchedEffect(busy) {
        when {
            busy -> wasBusy = true
            wasBusy && !failed && !reduceMotion -> {
                wasBusy = false
                sweeping.value = true
            }
            !busy -> wasBusy = false
        }
    }
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(sweeping.value) {
        if (sweeping.value) {
            sweep.snapTo(0f)
            sweep.animateTo(1f, tween(durationMillis = ReEndFieldMotion.SWEEP, easing = ReEndEasing.mech))
            sweeping.value = false
        }
    }
    Box(
        modifier = modifier.drawWithContent {
            this@drawWithContent.drawContent()
            if (sweeping.value) {
                val band = size.width * 0.3f
                val x = (size.width + band) * sweep.value - band
                drawRect(
                    color = colors.primary.copy(alpha = 0.35f),
                    topLeft = Offset(x, 0f),
                    size = Size(band, size.height),
                )
            }
        },
    ) {
        content()
    }
}

/** Remembers the row key of the last acted row (for screens with a global busy flag). */
class ActedKey {
    var value: String? by mutableStateOf(null)
}

@Composable
fun rememberActedKey(): ActedKey = remember { ActedKey() }

/**
 * Small Saira label for tab buttons and compact actions (field grammar: wide Latin
 * labels in Saira, never inline Orbitron).
 */
internal fun sairaTabStyle(): TextStyle = TextStyle(
    fontFamily = saira(600, 125f),
    fontWeight = FontWeight.SemiBold,
    fontSize = 9.sp,
    letterSpacing = 0.08.em,
)

internal fun sairaLabelStyle(): TextStyle = TextStyle(
    fontFamily = saira(600, 125f),
    fontWeight = FontWeight.SemiBold,
    fontSize = 10.sp,
    letterSpacing = 0.08.em,
)

/** Saira bold style replacing the old inline Orbitron entity names. */
internal fun sairaEntityStyle(): TextStyle = TextStyle(
    fontFamily = saira(700),
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
    lineHeight = 13.sp * 1.5f,
)

/**
 * Label/value row inside a [ReEndDescriptionList]: hairline term above, value set in
 * the Saira field style with tabular figures below.
 */
@Composable
fun FieldTerm(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    ReEndDescriptionTerm(modifier = modifier) {
        Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    ReEndDescriptionDetail {
        Text(
            text = value,
            style = TextStyle(
                fontFamily = saira(400, 112f),
                fontSize = 13.sp,
                lineHeight = 13.sp * 1.5f,
                fontFeatureSettings = "tnum",
            ),
            color = ReEndTheme.colors.textPrimary,
        )
    }
}
