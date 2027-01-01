package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme

/** The parent owns the gutter, including when this title shares a row with controls. */
@Composable
fun OcSheetHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = OcTheme.colors.textBase,
        modifier = modifier.semantics { heading() },
    )
}

/** Short action lists. Forms and lazy lists own their scrolling inside OcBottomSheet. */
@Composable
fun OcActionSheet(
    title: String,
    onDismiss: () -> Unit,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    OcBottomSheet(onDismiss = onDismiss, testTag = testTag) {
        Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = OcSpacing.md)) {
            OcSheetHeader(title, Modifier.padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm))
            content()
        }
    }
}

@Composable
fun OcActionRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    val c = OcTheme.colors
    OcListRow(
        title = title,
        titleMaxLines = 2,
        titleColor = if (destructive) c.danger.fg else c.textBase,
        leading = { Icon(icon, contentDescription = null, tint = if (destructive) c.danger.fg else c.iconBase) },
        onClick = onClick,
        modifier = modifier,
    )
}
