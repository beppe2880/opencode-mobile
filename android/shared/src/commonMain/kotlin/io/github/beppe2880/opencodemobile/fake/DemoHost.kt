package io.github.beppe2880.opencodemobile.fake

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.selios.reend.foundation.theme.ReEndAccentMode
import com.selios.reend.platform.LocalReEndHaptics
import io.github.beppe2880.opencodemobile.core.domain.AccentMode
import io.github.beppe2880.opencodemobile.core.domain.EffectsLevel
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.ui.components.LocalEffectsLevel
import io.github.beppe2880.opencodemobile.core.ui.components.LocalTacticalHaptics
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.rememberTacticalHaptics
import io.github.beppe2880.opencodemobile.core.ui.platform.OcBackHandler
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.isDark
import io.github.beppe2880.opencodemobile.core.ui.theme.isDarkTheme
import io.github.beppe2880.opencodemobile.dismissKeyboardOnTap
import io.github.beppe2880.opencodemobile.feature.settings.customize.LiveEditHost
import io.github.beppe2880.opencodemobile.navigation.AppNavHost
import io.github.beppe2880.opencodemobile.shared.resources.Res
import io.github.beppe2880.opencodemobile.shared.resources.app_demo_exit
import io.github.beppe2880.opencodemobile.shared.resources.app_demo_label
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.KoinIsolatedContext
import org.koin.core.KoinApplication

/** No real repositories, stores, network clients, widgets or notification monitors enter this container. */
@Composable
fun DemoHost(
    container: KoinApplication,
    onExit: () -> Unit,
    realDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    /** The live demo of Settings: the real screens in edit mode, its own bar to leave. */
    edit: Boolean = false,
    /** Leaves the live demo for a category page of Settings. */
    onOpenSettingsArea: (SettingsArea) -> Unit = { onExit() },
    /** Styles the system bars for a dark (true) or light theme; restored to [realDarkTheme] on exit. */
    onDarkThemeChange: (Boolean) -> Unit = {},
) {
    val settings = remember(container) { container.koin.get<SettingsRepository>() }
    val preferences by settings.settings.collectAsStateWithLifecycle()
    val dark = preferences.theme.isDark()
    val barsDark = isDarkTheme(preferences.openCodeTheme, dark)
    DisposableEffect(barsDark, realDarkTheme) {
        onDarkThemeChange(barsDark)
        onDispose { onDarkThemeChange(realDarkTheme) }
    }
    KoinIsolatedContext(container) {
        val haptics = rememberTacticalHaptics()
        androidx.compose.runtime.CompositionLocalProvider(
            LocalEffectsLevel provides preferences.effectsLevel,
            LocalTacticalHaptics provides haptics,
            LocalReEndHaptics provides haptics,
        ) {
            OcTheme(
                darkTheme = dark,
                openCodeTheme = preferences.openCodeTheme,
                accentMode = when (preferences.accentMode) {
                    AccentMode.Lime -> ReEndAccentMode.Lime
                    AccentMode.Yellow -> ReEndAccentMode.Yellow
                    AccentMode.Ice -> ReEndAccentMode.Ice
                },
                reduceMotion = preferences.effectsLevel == EffectsLevel.Off,
            ) {
                // Destination back handlers take precedence; back from the demo root exits it.
                OcBackHandler(onBack = onExit)
                Column(
                    modifier.fillMaxSize().background(OcTheme.colors.bgBase).dismissKeyboardOnTap()
                        .statusBarsPadding().consumeWindowInsets(WindowInsets.statusBars),
                ) {
                    if (edit) {
                        LiveEditHost(onDone = onExit, modifier = Modifier.weight(1f), onOpenArea = onOpenSettingsArea) {
                            AppNavHost(isDemo = true, hasActiveServer = true, onConnectServer = onExit)
                        }
                        return@Column
                    }
                    Row(
                        Modifier.background(OcTheme.colors.bgDeep).padding(horizontal = OcSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(Res.string.app_demo_label),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = OcTheme.colors.textMuted,
                        )
                        OcButton(
                            text = stringResource(Res.string.app_demo_exit),
                            onClick = onExit,
                            variant = OcButtonVariant.Ghost,
                            modifier = Modifier.testTag("demo_exit"),
                        )
                    }
                    AppNavHost(
                        isDemo = true,
                        hasActiveServer = true,
                        modifier = Modifier.weight(1f),
                        onConnectServer = onExit,
                    )
                }
            }
        }
    }
}
