package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme

@Composable
fun OcDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset.Zero,
    shape: Shape = MenuDefaults.shape,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.exposeTestTags(),
        offset = offset,
        shape = shape,
        border = border,
        containerColor = OcTheme.colors.bgBase,
        content = content,
    )
}

@Composable
fun OcMenuSection(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        color = OcTheme.colors.textMuted,
        modifier = modifier.padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.xs).semantics { heading() },
    )
}

@Composable
fun OcMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    destructive: Boolean = false,
) {
    val c = OcTheme.colors
    DropdownMenuItem(
        text = { ProvideTextStyle(MaterialTheme.typography.bodyMedium, text) },
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        colors = MenuDefaults.itemColors(
            textColor = if (destructive) c.danger.fg else c.textBase,
            leadingIconColor = if (destructive) c.danger.fg else c.iconBase,
            trailingIconColor = c.iconMuted,
            disabledTextColor = c.textFaint,
            disabledLeadingIconColor = c.iconMuted,
            disabledTrailingIconColor = c.iconMuted,
        ),
    )
}
