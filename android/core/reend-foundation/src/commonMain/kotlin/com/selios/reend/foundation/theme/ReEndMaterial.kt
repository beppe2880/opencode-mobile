package com.selios.reend.foundation.theme

import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Maps the ReEnd token set onto a Material 3 [androidx.compose.material3.ColorScheme].
 *
 * ReEnd components read [ReEndTheme.colors] directly, but the app still contains
 * Material controls (text fields, sliders, dialogs). Mapping the palette here keeps
 * every one of them inside the tactical system instead of falling back to purple.
 */
fun reEndColorScheme(colors: ReEndColors) = if (colors.isDark) {
    darkColorScheme(
        primary = colors.primary,
        onPrimary = colors.primaryForeground,
        primaryContainer = colors.surface3,
        onPrimaryContainer = colors.primary,
        inversePrimary = colors.yellowDark,
        secondary = colors.secondary,
        onSecondary = colors.secondaryForeground,
        secondaryContainer = colors.surface2,
        onSecondaryContainer = colors.foreground,
        tertiary = colors.lime,
        onTertiary = colors.black,
        tertiaryContainer = colors.surface2,
        onTertiaryContainer = colors.lime,
        background = colors.background,
        onBackground = colors.foreground,
        surface = colors.surface1,
        onSurface = colors.foreground,
        surfaceVariant = colors.surface2,
        onSurfaceVariant = colors.mutedForeground,
        surfaceTint = colors.primary,
        inverseSurface = colors.foreground,
        inverseOnSurface = colors.background,
        error = colors.destructive,
        onError = colors.destructiveForeground,
        errorContainer = colors.redSoft,
        onErrorContainer = colors.destructive,
        outline = colors.borderStrong,
        outlineVariant = colors.border,
        scrim = Color.Black.copy(alpha = 0.72f),
        surfaceBright = colors.surface3,
        surfaceDim = colors.surface0,
        surfaceContainer = colors.surface1,
        surfaceContainerHigh = colors.surface2,
        surfaceContainerHighest = colors.surface3,
        surfaceContainerLow = colors.surface0,
        surfaceContainerLowest = colors.black,
    )
} else {
    lightColorScheme(
        primary = colors.primary,
        onPrimary = colors.primaryForeground,
        primaryContainer = colors.surface3,
        onPrimaryContainer = colors.primary,
        inversePrimary = colors.yellowDark,
        secondary = colors.secondary,
        onSecondary = colors.secondaryForeground,
        secondaryContainer = colors.surface2,
        onSecondaryContainer = colors.foreground,
        tertiary = colors.lime,
        onTertiary = colors.black,
        tertiaryContainer = colors.surface2,
        onTertiaryContainer = colors.limeDark,
        background = colors.background,
        onBackground = colors.foreground,
        surface = colors.surface1,
        onSurface = colors.foreground,
        surfaceVariant = colors.surface2,
        onSurfaceVariant = colors.mutedForeground,
        surfaceTint = colors.primary,
        inverseSurface = colors.foreground,
        inverseOnSurface = colors.background,
        error = colors.destructive,
        onError = colors.destructiveForeground,
        errorContainer = colors.redSoft,
        onErrorContainer = colors.destructive,
        outline = colors.borderStrong,
        outlineVariant = colors.border,
        scrim = Color.Black.copy(alpha = 0.5f),
        surfaceBright = colors.surface1,
        surfaceDim = colors.surface3,
        surfaceContainer = colors.surface1,
        surfaceContainerHigh = colors.surface2,
        surfaceContainerHighest = colors.surface3,
        surfaceContainerLow = colors.surface0,
        surfaceContainerLowest = Color.White,
    )
}

/** Maps the ReEnd type scale onto Material 3's [Typography]. */
fun reEndMaterialTypography(typography: ReEndTypography = ReEndTypographyDefaults): Typography =
    Typography(
        displayLarge = typography.displayXl,
        displayMedium = typography.displayLg,
        displaySmall = typography.h1,
        headlineLarge = typography.h1,
        headlineMedium = typography.h2,
        headlineSmall = typography.h3,
        titleLarge = typography.h4,
        titleMedium = typography.h4,
        titleSmall = typography.bodySm,
        bodyLarge = typography.bodyLg,
        bodyMedium = typography.body,
        bodySmall = typography.bodySm,
        labelLarge = typography.bodySm,
        labelMedium = typography.caption,
        labelSmall = typography.label,
    )
