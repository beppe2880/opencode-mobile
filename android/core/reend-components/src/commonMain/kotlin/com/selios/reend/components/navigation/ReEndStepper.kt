package com.selios.reend.components.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndGlow

/** Un paso del stepper. */
data class ReEndStep(val label: String, val description: String? = null)

/** Orientación del stepper. */
enum class ReEndStepperOrientation { Horizontal, Vertical }

/** Estado de un paso relativo a `currentStep`. */
enum class ReEndStepState { Complete, Current, Upcoming }

internal fun reEndStepState(index: Int, currentStep: Int): ReEndStepState = when {
    index < currentStep -> ReEndStepState.Complete
    index == currentStep -> ReEndStepState.Current
    else -> ReEndStepState.Upcoming
}

/**
 * Stepper ReEnd — portado de `Stepper`. Diamantes `◆`/`◇` como marcadores, conectores
 * entre pasos y etiquetas/descripciones opcionales. `currentStep` es 0-based.
 */
@Composable
fun ReEndStepper(
    modifier: Modifier = Modifier,
    steps: List<ReEndStep>,
    currentStep: Int,
    orientation: ReEndStepperOrientation = ReEndStepperOrientation.Horizontal,
) {
    val colors = ReEndTheme.colors
    val total = steps.size

    if (orientation == ReEndStepperOrientation.Vertical) {
        Column(modifier = modifier) {
            steps.forEachIndexed { index, step ->
                val state = reEndStepState(index, currentStep)
                val isComplete = state == ReEndStepState.Complete
                val isLast = index == steps.lastIndex

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .semantics {
                            contentDescription =
                                "Step ${index + 1} of $total: ${step.label}, ${state.label()}"
                            if (state == ReEndStepState.Current) selected = true
                        },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(ReEndSpace.s6),
                    ) {
                        ReEndStepperMarker(state)
                        if (!isLast) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = ReEndSpace.s1)
                                    .width(1.dp)
                                    .background(if (isComplete) colors.primary else colors.border),
                            )
                        }
                    }
                    Spacer(Modifier.width(ReEndSpace.s3))
                    Column(
                        modifier = Modifier.padding(bottom = if (isLast) 0.dp else ReEndSpace.s6),
                    ) {
                        ReEndStepperLabel(step.label, state)
                        step.description?.let {
                            Text(
                                text = it,
                                style = TextStyle(
                                    fontFamily = Inter,
                                    fontSize = 12.sp,
                                    color = colors.mutedForeground.copy(alpha = 0.6f),
                                ),
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    } else {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = modifier.fillMaxWidth(),
        ) {
            steps.forEachIndexed { index, step ->
                val state = reEndStepState(index, currentStep)
                val isComplete = state == ReEndStepState.Complete
                val isLast = index == steps.lastIndex

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .wrapContentWidth()
                        .semantics {
                            contentDescription =
                                "Step ${index + 1} of $total: ${step.label}, ${state.label()}"
                            if (state == ReEndStepState.Current) selected = true
                        },
                ) {
                    ReEndStepperMarker(state)
                    Spacer(Modifier.height(ReEndSpace.s2))
                    ReEndStepperLabel(step.label, state)
                    step.description?.let {
                        Text(
                            text = it,
                            textAlign = TextAlign.Center,
                            style = TextStyle(
                                fontFamily = Inter,
                                fontSize = 12.sp,
                                color = colors.mutedForeground.copy(alpha = 0.6f),
                            ),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }

                if (!isLast) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = ReEndSpace.s2, start = ReEndSpace.s2, end = ReEndSpace.s2)
                            .height(1.dp)
                            .background(if (isComplete) colors.primary else colors.border),
                    )
                }
            }
        }
    }
}

private fun ReEndStepState.label(): String = when (this) {
    ReEndStepState.Complete -> "completed"
    ReEndStepState.Current -> "current"
    ReEndStepState.Upcoming -> "upcoming"
}

@Composable
private fun ReEndStepperMarker(state: ReEndStepState) {
    val colors = ReEndTheme.colors
    val filled = state == ReEndStepState.Complete || state == ReEndStepState.Current
    val color = when (state) {
        ReEndStepState.Complete, ReEndStepState.Current -> colors.primary
        ReEndStepState.Upcoming -> colors.mutedForeground.copy(alpha = 0.4f)
    }
    val glow = if (state == ReEndStepState.Current) {
        Modifier.reEndGlow(colors.primary.copy(alpha = 0.3f), radius = 6.dp)
    } else {
        Modifier
    }
    Text(
        text = if (filled) "◆" else "◇",
        modifier = glow,
        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 13.sp, color = color),
    )
}

@Composable
private fun ReEndStepperLabel(label: String, state: ReEndStepState) {
    val colors = ReEndTheme.colors
    val (color, weight) = when (state) {
        ReEndStepState.Complete -> colors.primary to FontWeight.Normal
        ReEndStepState.Current -> colors.foreground to FontWeight.SemiBold
        ReEndStepState.Upcoming -> colors.mutedForeground.copy(alpha = 0.6f) to FontWeight.Normal
    }
    Text(
        text = label.uppercase(),
        textAlign = TextAlign.Center,
        style = TextStyle(
            fontFamily = Orbitron,
            fontSize = 11.sp,
            fontWeight = weight,
            letterSpacing = 0.05.em,
            color = color,
        ),
    )
}
