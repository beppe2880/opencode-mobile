package io.github.beppe2880.opencodemobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.AppLock
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.LinkInfoRepository
import io.github.beppe2880.opencodemobile.core.domain.PublicImageLoader
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceServer
import io.github.beppe2880.opencodemobile.core.ui.components.LocalLinkInfo
import io.github.beppe2880.opencodemobile.core.ui.components.LocalThisDeviceStarting
import io.github.beppe2880.opencodemobile.core.ui.markdown.LocalPublicImageLoader
import io.github.beppe2880.opencodemobile.core.ui.selection.ProvideSelectionMenu
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.isDark
import io.github.beppe2880.opencodemobile.core.ui.theme.isDarkTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.ocText
import io.github.beppe2880.opencodemobile.navigation.AppNavHost
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.compose.getKoin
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
    val appLock = koinInject<AppLock>()
    val locked by appLock.locked.collectAsStateWithLifecycle()
    val dark = appSettings.theme.isDark()
    // A single-mode OpenCode theme is dark or light whatever the app setting: the bars follow it.
    val barsDark = isDarkTheme(appSettings.openCodeTheme, dark)
    LaunchedEffect(barsDark) { onDarkThemeChange(barsDark) }
    // Markdown images download through it; the demo provides none and stays offline.
    val koin = getKoin()
    val images = remember(koin) { koin.getOrNull<PublicImageLoader>() }
    val links = remember(koin) { koin.getOrNull<LinkInfoRepository>() }
    val thisDeviceStarting by (remember(koin) { koin.getOrNull<ThisDeviceServer>()?.starting } ?: remember { MutableStateFlow(false) })
        .collectAsStateWithLifecycle()
    OcTheme(darkTheme = dark, openCodeTheme = appSettings.openCodeTheme, text = appSettings.ocText()) {
        CompositionLocalProvider(LocalPublicImageLoader provides images, LocalLinkInfo provides links, LocalThisDeviceStarting provides thisDeviceStarting) {
            ProvideSelectionMenu(appSettings.selectionMenu) {
                Box(modifier.fillMaxSize().background(OcTheme.colors.bgBase).dismissKeyboardOnTap()) {
                    // Choosing the start screen needs the saved servers, read off the main thread.
                    // Hidden from accessibility services too while the lock screen covers it.
                    if (loaded) Box(if (locked) Modifier.clearAndSetSemantics {} else Modifier) {
                        AppNavHost(
                            onTryDemo = onTryDemo,
                            hasActiveServer = activeServer != null,
                            // Links from notifications and widgets wait for the unlock.
                            openSessionId = openSessionId.takeUnless { locked },
                            onSessionOpened = onSessionOpened,
                            openNewSession = openNewSession && !locked,
                            onNewSessionOpened = onNewSessionOpened,
                            onCustomizeInDemo = onCustomizeInDemo,
                            openSettings = openSettings,
                            openSettingsArea = openSettingsArea,
                            onSettingsOpened = onSettingsOpened,
                        )
                        if (activeServer != null && !locked) overlay(appSettings)
                    }
                    if (locked) AppLockScreen(appLock, darkBars = barsDark)
                }
            }
        }
    }
}
