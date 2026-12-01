package com.selios.reend.components.feedback

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndDiamondSpinner
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndOpacity
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/**
 * Loader de página completa — portado de la variante `fullpage` de
 * `ai/05-feedback.md` §7.
 *
 * Muestra el spinner de diamante (24 dp) centrado y un texto de estado
 * (`INITIALIZING...` por defecto, 11 sp, tracking 0.15 em, uppercase).
 *
 * Reglas de uso: visible solo tras ~300 ms de espera para evitar el flash;
 * añade [detail] si la operación supera los 2 s y ofrece cancelación fuera del
 * componente si supera los 10 s.
 *
 * A11y: el contenedor es una live region `Polite`; el texto visible es el
 * anuncio. Si se pasa [contentDescription], se sustituye el texto por una
 * descripción única para el lector de pantalla (el texto sigue visible).
 * Con [ReEndTheme.reduceMotion] el spinner no gira y la entrada/salida son
 * instantáneas.
 *
 * @param visible controla la visibilidad con fade de 300/200 ms.
 * @param message texto de estado.
 * @param detail línea secundaria opcional.
 * @param scrim si `true`, cubre con `background` al 85 %; si no, usa `surface-0`.
 * @param contentDescription descripción accesible alternativa.
 */
@Composable
fun ReEndPageLoader(
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    message: String = "INITIALIZING...",
    detail: String? = null,
    scrim: Boolean = true,
    contentDescription: String? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion

    val enter: EnterTransition = if (reduceMotion) {
        EnterTransition.None
    } else {
        // `fade-in` del catálogo (300 ms, CSS ease).
        fadeIn(animationSpec = ReEndMotionSpecs.fadeIn<Float>())
    }
    val exit: ExitTransition = if (reduceMotion) {
        ExitTransition.None
    } else {
        // `fade-out` del catálogo (200 ms, ease-sharp).
        fadeOut(animationSpec = ReEndMotionSpecs.fadeOut<Float>())
    }
    val accessibility = if (contentDescription != null) {
        Modifier.clearAndSetSemantics {
            this.contentDescription = contentDescription
            liveRegion = LiveRegionMode.Polite
        }
    } else {
        Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (scrim) {
                        colors.background.copy(alpha = ReEndOpacity.overlay)
                    } else {
                        colors.surface0
                    },
                )
                .then(accessibility),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 320.dp),
            ) {
                if (reduceMotion) {
                    // Sin loop: spinner estático para respetar reduce-motion.
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .border(2.dp, colors.primary, ReEndClipCornerShape(8.dp))
                            .clearAndSetSemantics {},
                    )
                } else {
                    ReEndDiamondSpinner(
                        modifier = Modifier
                            .size(24.dp)
                            .clearAndSetSemantics {},
                        color = colors.primary,
                        spinning = true,
                    )
                }
                Text(
                    text = message.uppercase(),
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        lineHeight = 16.5.sp,
                        letterSpacing = 0.15.em,
                        textAlign = TextAlign.Center,
                        color = colors.mutedForeground,
                    ),
                    modifier = Modifier.padding(top = ReEndSpace.s2),
                )
                if (detail != null) {
                    Text(
                        text = detail,
                        style = ReEndTheme.typography.bodySm.copy(
                            lineHeight = (14 * 1.625f).sp,
                            color = colors.mutedForeground,
                            textAlign = TextAlign.Center,
                        ),
                        modifier = Modifier.padding(top = ReEndSpace.s1),
                    )
                }
            }
        }
    }
}
