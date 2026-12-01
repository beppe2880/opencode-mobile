package com.selios.reend.components.utility

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndMotionDuration

/**
 * Bloque de spoiler ReEnd — portado de `SpoilerBlock`.
 *
 * Borde/fondo naranja al 20 %/3 %, cabecera `⚠ SPOILER — title`, contenido con
 * `blur(8px)` animado con la transición efectiva de `transition-[filter]` (150 ms;
 * `duration-400` no existe en Tailwind 3.4), overlay `bg-background/30` centrado con
 * el botón "REVEAL CONTENT" y "HIDE" al pie.
 */
@Composable
fun ReEndSpoilerBlock(
    modifier: Modifier = Modifier,
    title: String? = null,
    revealLabel: String = "REVEAL CONTENT",
    hideLabel: String = "HIDE",
    defaultRevealed: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    var revealed by remember { mutableStateOf(defaultRevealed) }

    val blurRadius by animateDpAsState(
        targetValue = if (revealed) 0.dp else 8.dp,
        animationSpec = if (reduceMotion) snap() else tween(ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "spoilerBlur",
    )

    val headerText = "SPOILER" + (title?.let { " — $it" } ?: "")

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(0.dp))
            .background(colors.orange.copy(alpha = 0.03f))
            .border(1.dp, colors.orange.copy(alpha = 0.2f), RoundedCornerShape(0.dp))
            .padding(24.dp)
            .semantics {
                stateDescription = if (revealed) "Expanded" else "Collapsed"
            },
    ) {
        Row(
            modifier = Modifier.padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = "⚠", fontFamily = Orbitron, fontSize = 13.sp, lineHeight = 13.sp, color = colors.primary)
            Text(
                text = headerText.uppercase(),
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.1.em,
                ),
                color = colors.primary,
            )
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .blur(blurRadius)
                    .then(if (revealed) Modifier else Modifier.consumeAllPointerInput()),
            ) {
                content()
            }

            if (!revealed) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(colors.background.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center,
                ) {
                    ReEndSpoilerActionButton(label = revealLabel, onClick = { revealed = true })
                }
            }
        }

        if (revealed) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                ReEndSpoilerTextButton(label = hideLabel, onClick = { revealed = false })
            }
        }
    }
}

/**
 * Spoiler inline ReEnd — portado de `SpoilerInline`.
 *
 * Réplica de `.spoiler`: fondo `hsl(foreground)` con contenido transparente que se
 * revela a color normal con hover, foco o clic (transición 200 ms).
 */
@Composable
fun ReEndSpoilerInline(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    var revealed by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val visualRevealed = revealed || hovered || focused

    // `.spoiler { transition: all 0.2s ease; }`.
    val spec = tween<Color>(reEndMotionDuration(200), easing = ReEndEasing.cssEase)
    val background by animateColorAsState(
        targetValue = if (visualRevealed) Color.Transparent else colors.foreground,
        animationSpec = spec,
        label = "spoilerInlineBg",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (visualRevealed) 1f else 0f,
        animationSpec = tween(reEndMotionDuration(200), easing = ReEndEasing.cssEase),
        label = "spoilerInlineAlpha",
    )

    Box(
        modifier = modifier
            .background(background)
            .hoverable(interaction)
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                role = Role.Button,
                interactionSource = interaction,
                indication = null,
                onClick = { revealed = true },
            )
            .semantics {
                if (!revealed) {
                    contentDescription = "Spoiler. Press to reveal hidden content."
                }
                stateDescription = if (revealed) "Revealed" else "Hidden"
            },
    ) {
        Box(Modifier.graphicsLayer { alpha = contentAlpha }) { content() }
    }
}

@Composable
private fun ReEndSpoilerActionButton(label: String, onClick: () -> Unit) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    // `transition-colors` por defecto: 150 ms `ease`.
    val background by animateColorAsState(
        targetValue = if (hovered) colors.primary.copy(alpha = 0.1f) else Color.Transparent,
        animationSpec = tween(if (reduceMotion) 0 else ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "spoilerRevealBg",
    )

    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(0.dp))
            .background(background)
            .border(1.dp, colors.primary, RoundedCornerShape(0.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.uppercase(),
            style = TextStyle(
                fontFamily = Orbitron,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.05.em,
            ),
            color = colors.primary,
        )
    }
}

@Composable
private fun ReEndSpoilerTextButton(label: String, onClick: () -> Unit) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val textColor by animateColorAsState(
        targetValue = if (hovered) colors.primary else colors.mutedForeground,
        animationSpec = tween(if (reduceMotion) 0 else ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "spoilerHideColor",
    )

    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.uppercase(),
            style = TextStyle(
                fontFamily = Orbitron,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.05.em,
            ),
            color = textColor,
        )
    }
}

/**
 * Bloquea los gestos del contenido oculto (`pointer-events-none`), dejando que el
 * overlay/botón de revelado reciba los toques.
 */
private fun Modifier.consumeAllPointerInput(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
        }
    }
}
