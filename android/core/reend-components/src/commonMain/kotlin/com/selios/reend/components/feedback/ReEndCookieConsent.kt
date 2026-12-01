package com.selios.reend.components.feedback

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/**
 * Barra de consentimiento de cookies portada de `CookieConsent`: fija al pie,
 * `bg-surface-2`, borde superior, mensaje + botón fantasma "CUSTOMIZE" y botón
 * primario con `clip-corner`. En anchos < 640 dp se apila en columna (`sm:flex-row`).
 */
@Composable
fun ReEndCookieConsent(
    onAccept: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    onCustomize: (() -> Unit)? = null,
    acceptLabel: String = "ACCEPT ALL",
    customizeLabel: String = "CUSTOMIZE",
) {
    val colors = ReEndTheme.colors
    val resolvedMessage = message
        ?: "We use cookies to enhance your experience. By continuing to use this site, you agree to our use of cookies."

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val stacked = maxWidth < 640.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface2)
                .semantics {
                    paneTitle = "Cookie consent"
                    liveRegion = LiveRegionMode.Polite
                },
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.border),
            )

            val contentModifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ReEndSpace.s6, vertical = ReEndSpace.s4)

            if (stacked) {
                Column(
                    modifier = contentModifier,
                    verticalArrangement = Arrangement.spacedBy(ReEndSpace.s4),
                    horizontalAlignment = Alignment.Start,
                ) {
                    CookieMessage(resolvedMessage, Modifier.fillMaxWidth())
                    CookieActions(
                        onAccept = onAccept,
                        onCustomize = onCustomize,
                        acceptLabel = acceptLabel,
                        customizeLabel = customizeLabel,
                    )
                }
            } else {
                Row(
                    modifier = contentModifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s4),
                ) {
                    CookieMessage(resolvedMessage, Modifier.weight(1f))
                    CookieActions(
                        onAccept = onAccept,
                        onCustomize = onCustomize,
                        acceptLabel = acceptLabel,
                        customizeLabel = customizeLabel,
                    )
                }
            }
        }
    }
}

@Composable
private fun CookieMessage(message: String, modifier: Modifier = Modifier) {
    Text(
        text = message,
        modifier = modifier,
        fontFamily = Inter,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = ReEndTheme.colors.mutedForeground,
    )
}

@Composable
private fun CookieActions(
    onAccept: () -> Unit,
    onCustomize: (() -> Unit)?,
    acceptLabel: String,
    customizeLabel: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onCustomize != null) {
            CookieTextButton(label = customizeLabel, onClick = onCustomize)
        }
        CookiePrimaryButton(label = acceptLabel, onClick = onAccept)
    }
}

@Composable
private fun CookieTextButton(label: String, onClick: () -> Unit) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val color by animateColorAsState(
        targetValue = if (hovered) colors.foreground else colors.mutedForeground,
        animationSpec = tween(if (reduceMotion) 0 else ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "cookieCustomizeColor",
    )
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s2),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label.uppercase(),
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.1.em,
                color = color,
            )
        }
    }
}

@Composable
private fun CookiePrimaryButton(label: String, onClick: () -> Unit) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(ReEndClipCornerShape(12.dp))
                .background(colors.primary)
                .padding(horizontal = ReEndSpace.s6, vertical = ReEndSpace.s2),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label.uppercase(),
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.1.em,
                color = colors.primaryForeground,
            )
        }
    }
}
