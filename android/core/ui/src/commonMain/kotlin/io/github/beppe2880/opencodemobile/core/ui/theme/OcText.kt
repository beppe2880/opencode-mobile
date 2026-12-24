package io.github.beppe2880.opencodemobile.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.MonoFont

/**
 * The text sizes and fonts chosen in Settings, on top of the system text size. The chat size is
 * not here: [OcChatText] applies it to the transcript only.
 */
@Immutable
data class OcTextSettings(
    val interfaceScale: Float = 1f,
    val codeScale: Float = 1f,
    val terminalScale: Float = 1f,
    val codeFont: MonoFont = MonoFont.PlexMono,
    val terminalFont: MonoFont = MonoFont.PlexMono,
)

fun AppSettings.ocText(): OcTextSettings = OcTextSettings(interfaceTextScale, codeTextScale, terminalTextScale, codeFont, terminalFont)

val LocalOcText = staticCompositionLocalOf { OcTextSettings() }

/** Size of terminal text at 100%, in sp. */
const val TERMINAL_FONT_SIZE = 13

/**
 * Chat text at [scale]: grows with it, while code inside keeps its own size and the interface
 * size does not apply. Scales the density, so everything measured in sp follows (formulas, icons).
 */
@Composable
fun OcChatText(scale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val text = LocalOcText.current
    val typography = ocMaterialTypography()
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * scale),
        LocalOcMono provides ocMonoTypography(),
        // The density already grows by the chat size, which is not the one of code.
        LocalOcCode provides ocMonoTypography(text.codeFont, text.codeScale / scale),
    ) {
        MaterialTheme(typography = typography, content = content)
    }
}

/** The imported font of the terminal where its text is previewed; null for the one of [OcTextSettings]. */
val LocalTerminalFont = staticCompositionLocalOf<FontFamily?> { null }

/** Text as the terminal draws it. */
@Composable
fun ocTerminalTextStyle(text: OcTextSettings = LocalOcText.current): TextStyle {
    val family = LocalTerminalFont.current ?: monoFamily(text.terminalFont)
    return remember(family, text.terminalScale) {
        TextStyle(fontFamily = family, fontSize = TERMINAL_FONT_SIZE.sp, lineHeight = 17.sp).scaled(text.terminalScale)
    }
}

internal fun TextStyle.scaled(scale: Float): TextStyle = if (scale == 1f) {
    this
} else {
    copy(
        fontSize = if (fontSize.isSpecified) fontSize * scale else fontSize,
        lineHeight = if (lineHeight.isSpecified) lineHeight * scale else lineHeight,
        letterSpacing = if (letterSpacing.isSpecified) letterSpacing * scale else letterSpacing,
    )
}

internal fun Typography.scaled(scale: Float): Typography = if (scale == 1f) {
    this
} else {
    Typography(
        displayLarge = displayLarge.scaled(scale),
        displayMedium = displayMedium.scaled(scale),
        displaySmall = displaySmall.scaled(scale),
        headlineLarge = headlineLarge.scaled(scale),
        headlineMedium = headlineMedium.scaled(scale),
        headlineSmall = headlineSmall.scaled(scale),
        titleLarge = titleLarge.scaled(scale),
        titleMedium = titleMedium.scaled(scale),
        titleSmall = titleSmall.scaled(scale),
        bodyLarge = bodyLarge.scaled(scale),
        bodyMedium = bodyMedium.scaled(scale),
        bodySmall = bodySmall.scaled(scale),
        labelLarge = labelLarge.scaled(scale),
        labelMedium = labelMedium.scaled(scale),
        labelSmall = labelSmall.scaled(scale),
    )
}
