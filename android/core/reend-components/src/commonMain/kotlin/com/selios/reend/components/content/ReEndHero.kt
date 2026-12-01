package com.selios.reend.components.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndBreakpoint
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.ReEndType

/** Alineación horizontal del contenido del hero. */
enum class ReEndHeroAlignment { Center, Start }

/**
 * Acción del hero (CTA). El primer CTA declarado se pinta como primario y el
 * segundo como secundario, igual que el patrón web.
 */
data class ReEndHeroAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
)

/** `true` cuando el ancho disponible usa la escala compacta del hero (< 768 dp). */
internal fun reEndHeroIsCompact(width: Dp): Boolean = width < ReEndBreakpoint.tablet

/** Tamaño del título del hero según el ancho (36 sp compacto, 56 sp amplio). */
internal fun reEndHeroTitleSize(compact: Boolean): TextUnit =
    if (compact) ReEndType.h2 else ReEndType.displayLg

/**
 * Hero / landing ReEnd, portado de `Hero / Landing Section`
 * (`ai/07-content-media.md` §1).
 *
 * Anatomía: fondo con glow radial + scanlines, overline/badge, título display,
 * subtítulo, fila de CTAs, terminal opcional y slot [media]. El layout es
 * responsive: por debajo de 768 dp reduce el título a 36 sp y apila los CTAs
 * a ancho completo; por encima usa 56 sp y los reparte en una fila.
 *
 * El hero no anima su fondo ni su título, por lo que reduce-motion no necesita
 * una rama especial. El cursor del terminal (si se usa [terminal]) lo gestiona
 * [ReEndCodeBlock] y se congela con `ReEndTheme.reduceMotion`.
 *
 * @param title titular principal; admite `\n` para forzar líneas.
 * @param overline texto del badge superior (versión, sistema, categoría).
 * @param subtitle una o dos frases; el ancho se limita a 576 dp.
 * @param primaryAction primer CTA.
 * @param secondaryAction segundo CTA (variante secundaria).
 * @param terminal comando/cadena para el bloque terminal de apoyo.
 * @param terminalLabel etiqueta de la cabecera del terminal.
 * @param media slot visual (captura, ilustración, tarjeta). Se coloca bajo los CTAs.
 * @param contentAlignment alineación del bloque de texto.
 */
@Composable
fun ReEndHero(
    title: String,
    modifier: Modifier = Modifier,
    overline: String? = null,
    subtitle: String? = null,
    primaryAction: ReEndHeroAction? = null,
    secondaryAction: ReEndHeroAction? = null,
    terminal: String? = null,
    terminalLabel: String = "TERMINAL",
    media: (@Composable () -> Unit)? = null,
    contentAlignment: ReEndHeroAlignment = ReEndHeroAlignment.Center,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.primary.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width / 2f, 0f),
                        radius = size.width.coerceAtLeast(size.height) * 0.7f,
                    ),
                )
                val scanline = if (colors.isDark) {
                    Color.White.copy(alpha = 0.015f)
                } else {
                    Color.Black.copy(alpha = 0.04f)
                }
                val step = 4.dp.toPx()
                val stroke = 1.dp.toPx()
                var y = step / 2f
                while (y < size.height) {
                    drawLine(
                        color = scanline,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = stroke,
                    )
                    y += step
                }
            },
    ) {
        val compact = reEndHeroIsCompact(maxWidth)
        val horizontalPadding = if (compact) 24.dp else 48.dp
        val verticalPadding = if (compact) 64.dp else 96.dp
        val alignment = when (contentAlignment) {
            ReEndHeroAlignment.Center -> Alignment.CenterHorizontally
            ReEndHeroAlignment.Start -> Alignment.Start
        }
        val textAlign = when (contentAlignment) {
            ReEndHeroAlignment.Center -> TextAlign.Center
            ReEndHeroAlignment.Start -> TextAlign.Start
        }
        val actions = listOfNotNull(primaryAction, secondaryAction)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 900.dp)
                    .fillMaxWidth(),
                horizontalAlignment = alignment,
            ) {
                if (overline != null) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 24.dp)
                            .border(
                                width = 1.dp,
                                color = colors.primary.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(0.dp),
                            )
                            .background(
                                color = colors.primary.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(0.dp),
                            )
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "◆ ${overline.uppercase()}",
                            fontFamily = Orbitron,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            letterSpacing = 0.15.em,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                val titleSize = reEndHeroTitleSize(compact)
                Text(
                    text = title.uppercase(),
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .semantics { heading() },
                    style = typography.displayLg.copy(
                        fontSize = titleSize,
                        lineHeight = titleSize * 0.95f,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.04.em,
                        color = colors.foreground,
                        textAlign = textAlign,
                        shadow = Shadow(
                            color = colors.primary.copy(alpha = 0.3f),
                            offset = Offset.Zero,
                            blurRadius = 20f,
                        ),
                    ),
                )

                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        modifier = Modifier
                            .padding(top = 16.dp)
                            .widthIn(max = 576.dp),
                        style = typography.bodyLg.copy(
                            color = colors.mutedForeground,
                            textAlign = textAlign,
                        ),
                    )
                }

                if (actions.isNotEmpty()) {
                    if (compact) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            actions.forEachIndexed { index, action ->
                                HeroActionButton(
                                    action = action,
                                    primary = index == 0,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .padding(top = 32.dp)
                                .widthIn(max = 560.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(
                                space = 16.dp,
                                alignment = if (contentAlignment == ReEndHeroAlignment.Center) {
                                    Alignment.CenterHorizontally
                                } else {
                                    Alignment.Start
                                },
                            ),
                        ) {
                            actions.forEachIndexed { index, action ->
                                HeroActionButton(
                                    action = action,
                                    primary = index == 0,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                if (terminal != null) {
                    ReEndCodeBlock(
                        code = terminal,
                        language = "bash",
                        variant = ReEndCodeBlockVariant.Terminal,
                        title = terminalLabel,
                        copyable = false,
                        showCursor = true,
                        modifier = Modifier
                            .padding(top = 40.dp)
                            .widthIn(max = 448.dp)
                            .fillMaxWidth(),
                    )
                }

                if (media != null) {
                    Box(
                        modifier = Modifier
                            .padding(top = 48.dp)
                            .widthIn(max = 900.dp)
                            .fillMaxWidth(),
                    ) {
                        media()
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroActionButton(
    action: ReEndHeroAction,
    primary: Boolean,
    modifier: Modifier = Modifier,
) {
    ReEndButton(
        onClick = action.onClick,
        modifier = modifier,
        variant = if (primary) ReEndButtonVariant.Primary else ReEndButtonVariant.Secondary,
        size = ReEndButtonSize.Lg,
        enabled = action.enabled,
    ) {
        Text(text = action.label.uppercase())
    }
}
