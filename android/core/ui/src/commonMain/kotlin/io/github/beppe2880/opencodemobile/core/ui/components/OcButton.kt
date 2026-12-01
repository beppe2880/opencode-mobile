package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme

enum class OcButtonVariant { Primary, Secondary, Ghost, Danger, Inverse }

/**
 * Standard button. Primary = accent fill, Secondary = hairline outlined surface,
 * Ghost = text only, Danger = destructive fill, Inverse = high-contrast neutral fill.
 */
@Composable
fun OcButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: OcButtonVariant = OcButtonVariant.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    compact: Boolean = false,
) {
    val reEndVariant = when (variant) {
        OcButtonVariant.Primary -> com.selios.reend.components.core.ReEndButtonVariant.Primary
        OcButtonVariant.Secondary -> com.selios.reend.components.core.ReEndButtonVariant.Secondary
        OcButtonVariant.Ghost -> com.selios.reend.components.core.ReEndButtonVariant.Ghost
        OcButtonVariant.Danger -> com.selios.reend.components.core.ReEndButtonVariant.Danger
        OcButtonVariant.Inverse -> com.selios.reend.components.core.ReEndButtonVariant.Primary
    }
    val haptics = LocalTacticalHaptics.current
    com.selios.reend.components.core.ReEndButton(
        onClick = {
            haptics.selection()
            onClick()
        },
        modifier = modifier,
        variant = reEndVariant,
        size = if (compact) com.selios.reend.components.core.ReEndButtonSize.Sm else com.selios.reend.components.core.ReEndButtonSize.Md,
        enabled = enabled,
        loading = loading,
    ) {
        if (leadingIcon != null && !loading) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = com.selios.reend.foundation.theme.Orbitron,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                fontSize = 12.sp,
                letterSpacing = 0.06.em,
            ),
        )
    }
}

/** 48dp touch target icon button with token tint. */
@Composable
fun OcIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = OcTheme.colors.iconBase,
    iconSize: Dp = 20.dp,
) {
    val haptics = LocalTacticalHaptics.current
    IconButton(
        onClick = {
            haptics.selection()
            onClick()
        },
        enabled = enabled,
        modifier = modifier,
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = tint,
            disabledContentColor = OcTheme.colors.textFaint,
        ),
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(iconSize))
    }
}

/** Round filled action, used for the composer send/stop buttons. */
@Composable
fun OcRoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = OcTheme.colors.bgInverse,
    content: Color = OcTheme.colors.textInverse,
    size: Dp = 36.dp,
) {
    val colors = OcTheme.colors
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val haptics = LocalTacticalHaptics.current
        IconButton(
            onClick = {
                haptics.selection()
                onClick()
            },
            enabled = enabled,
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = Color.Transparent,
                contentColor = content,
                disabledContentColor = colors.textFaint,
            ),
        ) {
            androidx.compose.material3.Surface(
                shape = CircleShape,
                color = if (enabled) container else colors.layer03,
                contentColor = if (enabled) content else colors.textFaint,
                modifier = Modifier.size(size),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
