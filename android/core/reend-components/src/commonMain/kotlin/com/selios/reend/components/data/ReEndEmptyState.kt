package com.selios.reend.components.data

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme

/** Presets de [ReEndEmptyState] (8 principales + aliases heredados + default). */
enum class ReEndEmptyStatePreset {
    Default,
    Search,
    EmptyList,
    NoNotifications,
    ErrorLoading,
    NoPermission,
    EmptyFilter,
    InboxZero,
    NoConnection,
    Error,
    Permission,
    Empty,
}

/** Tamaño del estado vacío (`sm`/`md`/`lg`). */
enum class ReEndEmptyStateSize { Sm, Md, Lg }

/** Texto resuelto de un preset de estado vacío. */
data class ReEndEmptyStateCopy(val title: String, val description: String)

fun ReEndEmptyStatePreset.copyText(): ReEndEmptyStateCopy = when (this) {
    ReEndEmptyStatePreset.Search ->
        ReEndEmptyStateCopy("NO RESULTS FOUND", "Try adjusting your search query.")
    ReEndEmptyStatePreset.EmptyList, ReEndEmptyStatePreset.Empty ->
        ReEndEmptyStateCopy("NO ITEMS YET", "Add your first item to get started.")
    ReEndEmptyStatePreset.NoNotifications ->
        ReEndEmptyStateCopy("NO NOTIFICATIONS", "You're all caught up. Check back later.")
    ReEndEmptyStatePreset.ErrorLoading, ReEndEmptyStatePreset.Error ->
        ReEndEmptyStateCopy("FAILED TO LOAD", "An error occurred. Please try again.")
    ReEndEmptyStatePreset.NoPermission, ReEndEmptyStatePreset.Permission ->
        ReEndEmptyStateCopy("ACCESS RESTRICTED", "You don't have permission to view this.")
    ReEndEmptyStatePreset.EmptyFilter ->
        ReEndEmptyStateCopy("NO MATCHING RESULTS", "Try adjusting or clearing your filters.")
    ReEndEmptyStatePreset.InboxZero ->
        ReEndEmptyStateCopy("INBOX ZERO", "All messages have been processed.")
    ReEndEmptyStatePreset.NoConnection ->
        ReEndEmptyStateCopy("NO CONNECTION", "Check your network and try again.")
    ReEndEmptyStatePreset.Default -> ReEndEmptyStateCopy("", "")
}

/** Estado vacío (`EmptyState`) con icono, título, descripción y acción opcionales. */
@Composable
fun ReEndEmptyState(
    modifier: Modifier = Modifier,
    preset: ReEndEmptyStatePreset = ReEndEmptyStatePreset.Default,
    size: ReEndEmptyStateSize = ReEndEmptyStateSize.Md,
    icon: (@Composable () -> Unit)? = null,
    title: String? = null,
    description: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val copy = preset.copyText()
    val resolvedTitle = title ?: copy.title
    val resolvedDescription = description ?: copy.description

    val padding = when (size) {
        ReEndEmptyStateSize.Sm -> Modifier.padding(horizontal = 16.dp, vertical = 32.dp)
        ReEndEmptyStateSize.Md -> Modifier.padding(horizontal = 32.dp, vertical = 64.dp)
        ReEndEmptyStateSize.Lg -> Modifier.padding(horizontal = 48.dp, vertical = 96.dp)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(padding),
        horizontalAlignment = Alignment.CenterHorizontally,
        // `justify-center`: solo actúa si el contenedor tiene altura fija.
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            // `text-muted-foreground/30 [&>svg]:w-12 [&>svg]:h-12`
            CompositionLocalProvider(
                LocalContentColor provides colors.mutedForeground.copy(alpha = 0.3f),
            ) {
                Box(
                    modifier = Modifier
                        .padding(bottom = 24.dp)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    icon()
                }
            }
        }
        if (resolvedTitle.isNotEmpty()) {
            Text(
                text = resolvedTitle.uppercase(),
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    // `text-[18px]` no fija line-height: hereda 1.5 (27px).
                    lineHeight = 27.sp,
                    letterSpacing = 0.05.em,
                    color = colors.foreground,
                ),
                textAlign = TextAlign.Center,
                // La web usa `<h3>`; se conserva el rol de encabezado.
                modifier = Modifier.padding(bottom = 12.dp).semantics { heading() },
            )
        }
        if (resolvedDescription.isNotEmpty()) {
            Text(
                text = resolvedDescription,
                // `text-[14px] leading-relaxed`: 14 × 1.625 = 22.75px.
                style = ReEndTheme.typography.bodySm.copy(
                    lineHeight = 22.75.sp,
                    color = colors.mutedForeground,
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 360.dp),
            )
        }
        if (action != null) {
            Box(Modifier.padding(top = 24.dp)) { action() }
        }
    }
}
