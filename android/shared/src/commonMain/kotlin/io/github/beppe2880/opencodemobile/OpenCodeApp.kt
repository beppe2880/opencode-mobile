package io.github.beppe2880.opencodemobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.selios.reend.foundation.theme.ReEndAccentMode
import com.selios.reend.platform.LocalReEndHaptics
import io.github.beppe2880.opencodemobile.core.domain.AccentMode
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.EffectsLevel
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.ui.components.LocalEffectsLevel
import io.github.beppe2880.opencodemobile.core.ui.components.LocalTacticalHaptics
import io.github.beppe2880.opencodemobile.core.ui.components.rememberTacticalHaptics
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.isDark
import io.github.beppe2880.opencodemobile.core.ui.theme.isDarkTheme
import io.github.beppe2880.opencodemobile.navigation.AppNavHost
import org.koin.compose.koinInject

/**
 * The app shell: theme, start screen and navigation. [overlay] is drawn above the navigation
 * while a server is active (Android shows the notifications intro there).
 */
@Composable
fun OpenCodeApp(
    modifier: Modifier = Modifier,
    openSessionId: String? = null,
    onSessionOpened: () -> Unit = {},
    /** Opens the new session sheet over the session list (Android widget button). */
    openNewSession: Boolean = false,
    onNewSessionOpened: () -> Unit = {},
    onDarkThemeChange: (Boolean) -> Unit = {},
    onTryDemo: (() -> Unit)? = null,
    /** Opens the offline demo in edit mode (Android); null hides the entry in Settings. */
    onCustomizeInDemo: (() -> Unit)? = null,
    openSettings: Boolean = false,
    /** The category [openSettings] opens; null for the first page. */
    openSettingsArea: SettingsArea? = null,
    onSettingsOpened: () -> Unit = {},
    overlay: @Composable (AppSettings) -> Unit = {},
) {
    val settings = koinInject<SettingsRepository>()
    val servers = koinInject<ServerRepository>()
    val appSettings by settings.settings.collectAsStateWithLifecycle()
    val loaded by servers.loaded.collectAsStateWithLifecycle()
    val activeServer by servers.activeServer.collectAsStateWithLifecycle()
    val dark = appSettings.theme.isDark()
    // A single-mode OpenCode theme is dark or light whatever the app setting: the bars follow it.
    val barsDark = isDarkTheme(appSettings.openCodeTheme, dark)
    LaunchedEffect(barsDark) { onDarkThemeChange(barsDark) }
    val haptics = rememberTacticalHaptics()
    androidx.compose.runtime.CompositionLocalProvider(
        LocalEffectsLevel provides appSettings.effectsLevel,
        LocalTacticalHaptics provides haptics,
        LocalReEndHaptics provides haptics,
    ) {
        OcTheme(
            darkTheme = dark,
            openCodeTheme = appSettings.openCodeTheme,
            accentMode = when (appSettings.accentMode) {
                AccentMode.Lime -> ReEndAccentMode.Lime
                AccentMode.Yellow -> ReEndAccentMode.Yellow
                AccentMode.Ice -> ReEndAccentMode.Ice
            },
            reduceMotion = appSettings.effectsLevel == EffectsLevel.Off,
        ) {
            Box(modifier.fillMaxSize().background(OcTheme.colors.bgBase).dismissKeyboardOnTap()) {
                // Choosing the start screen needs the saved servers, read off the main thread.
                if (loaded) {
                    AppNavHost(
                        onTryDemo = onTryDemo,
                        hasActiveServer = activeServer != null,
                        openSessionId = openSessionId,
                        onSessionOpened = onSessionOpened,
                        openNewSession = openNewSession,
                        onNewSessionOpened = onNewSessionOpened,
                        onCustomizeInDemo = onCustomizeInDemo,
                        openSettings = openSettings,
                        openSettingsArea = openSettingsArea,
                        onSettingsOpened = onSettingsOpened,
                    )
                    if (activeServer != null) overlay(appSettings)
                }
            }
        }
    }
}
