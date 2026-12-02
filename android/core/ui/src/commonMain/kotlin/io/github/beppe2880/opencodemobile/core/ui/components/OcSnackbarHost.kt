package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira

/**
 * Toast field-bloom: barra oscura cuadrada con una banda de acento de 6 dp a la izquierda
 * y una sola frase. Entra revelándose desde la izquierda (280 ms mech); con reduce-motion
 * aparece sin animar. Los errores no llevan rojo: la banda es del acento.
 */
@Composable
fun OcSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = ReEndTheme.reduceMotion
    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
        snackbar = { data -> ToastBar(data, reduceMotion) },
    )
}

@Composable
private fun ToastBar(data: SnackbarData, reduceMotion: Boolean) {
    val colors = ReEndTheme.colors
    val bar = if (colors.isDark) Color(0xFF141414) else colors.foreground
    val onBar = if (colors.isDark) colors.textPrimary else colors.background
    val wipe = remember { androidx.compose.animation.core.Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(data) {
        if (!reduceMotion) {
            wipe.animateTo(1f, androidx.compose.animation.core.tween(durationMillis = 280, easing = ReEndEasing.mech))
        } else {
            wipe.snapTo(1f)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bar)
            .drawWithContent {
                if (wipe.value < 1f) {
                    clipRect(right = size.width * wipe.value) {
                        this@drawWithContent.drawContent()
                    }
                } else {
                    drawContent()
                }
            },
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(0.dp),
    ) {
        Box(
            Modifier
                .width(6.dp)
                .fillMaxHeight()
                .background(colors.primary),
        )
        Text(
            text = data.visuals.message,
            style = androidx.compose.ui.text.TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 1.5.em),
            color = onBar,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        )
        data.visuals.actionLabel?.let { action ->
            Text(
                text = action,
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = saira(600, 125f),
                    fontSize = 12.sp,
                    letterSpacing = 0.08.em,
                ),
                color = colors.primary,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = { data.performAction() },
                    ),
            )
        }
    }
}
