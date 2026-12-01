package com.selios.reend.components.layout

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.core.reEndLinkOnClickLabel
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndLinkSemantics
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.ReEndType

/**
 * Footer ReEnd — portado de `Footer`. Fondo `background` con borde superior, área de
 * columnas ([columns]) y barra inferior con marca, tagline, copyright y nota.
 */
@Composable
fun ReEndFooter(
    modifier: Modifier = Modifier,
    brand: String? = null,
    tagline: String? = null,
    copyright: String? = null,
    note: String? = null,
    columns: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background),
    ) {
        HorizontalDivider(color = colors.border)

        if (columns != null) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s10),
                    modifier = Modifier
                        .widthIn(max = 1024.dp)
                        .fillMaxWidth()
                        .padding(horizontal = ReEndSpace.s6, vertical = ReEndSpace.s12),
                ) {
                    columns()
                }
            }
        }

        if (brand != null || copyright != null || note != null) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = colors.border)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .widthIn(max = 1024.dp)
                            .fillMaxWidth()
                            .padding(horizontal = ReEndSpace.s6, vertical = ReEndSpace.s6),
                    ) {
                        if (brand != null) {
                            Column {
                                Text(
                                    text = brand.uppercase(),
                                    style = TextStyle(
                                        fontFamily = Orbitron,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.1.em,
                                        color = colors.foreground,
                                    ),
                                )
                                if (tagline != null) {
                                    Text(
                                        text = tagline,
                                        style = TextStyle(
                                            fontFamily = JetBrainsMono,
                                            fontSize = 10.sp,
                                            color = colors.mutedForeground,
                                        ),
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                            }
                        }
                        if (copyright != null) {
                            Text(
                                text = copyright,
                                style = TextStyle(
                                    fontFamily = JetBrainsMono,
                                    fontSize = 12.sp,
                                    color = colors.grayMid,
                                ),
                            )
                        }
                    }
                }

                if (note != null) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = note,
                            textAlign = TextAlign.Center,
                            style = TextStyle(
                                fontFamily = JetBrainsMono,
                                fontSize = 9.sp,
                                lineHeight = 13.sp,
                                color = colors.mutedForeground.copy(alpha = 0.4f),
                            ),
                            modifier = Modifier
                                .widthIn(max = 1024.dp)
                                .fillMaxWidth()
                                .padding(horizontal = ReEndSpace.s6)
                                .padding(bottom = ReEndSpace.s6),
                        )
                    }
                }
            }
        }
    }
}

/** Columna del footer: título en `overline` y lista de enlaces. */
@Composable
fun ReEndFooterColumn(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    Column(modifier = modifier) {
        Text(
            text = title.uppercase(),
            style = TextStyle(
                fontFamily = Orbitron,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.15.em,
                color = colors.mutedForeground,
            ),
        )
        Spacer(Modifier.height(ReEndSpace.s3))
        Column(verticalArrangement = Arrangement.spacedBy(ReEndSpace.s2)) {
            content()
        }
    }
}

/** Enlace del footer (cuerpo `body` en `grayMid`, hover en `primary`). */
@Composable
fun ReEndFooterLink(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    external: Boolean = false,
    label: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val active = hovered || pressed
    val linkLabel = label ?: "Link"
    val textColor by animateColorAsState(
        targetValue = if (active) colors.primary else colors.grayMid,
        animationSpec = tween(
            durationMillis = if (ReEndTheme.reduceMotion) 0 else ReEndDuration.fast,
            easing = ReEndEasing.cssEase,
        ),
        label = "footerLinkColor",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .reEndFocusVisible(
                interactionSource = interaction,
                color = colors.primary,
                inset = true,
            )
            .reEndLinkSemantics(linkLabel, external)
            .reEndHandCursor()
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = reEndLinkOnClickLabel(linkLabel),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        ProvideTextStyle(
            TextStyle(
                fontFamily = Inter,
                fontSize = ReEndType.bodySm,
                color = textColor,
            ),
        ) {
            content()
        }
    }
}
