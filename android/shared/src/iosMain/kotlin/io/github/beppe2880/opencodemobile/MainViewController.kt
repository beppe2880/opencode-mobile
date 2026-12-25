package io.github.beppe2880.opencodemobile

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.uikit.OnFocusBehavior
import androidx.compose.ui.window.ComposeUIViewController
import io.github.beppe2880.opencodemobile.api.OpenCodeApiVersion
import io.github.beppe2880.opencodemobile.core.data.di.AppScope
import io.github.beppe2880.opencodemobile.core.data.di.dataModule
import io.github.beppe2880.opencodemobile.core.domain.NoUpdateInstaller
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalFontRepository
import io.github.beppe2880.opencodemobile.core.domain.UpdateInstaller
import io.github.beppe2880.opencodemobile.core.ui.platform.FollowSystemTextSize
import io.github.beppe2880.opencodemobile.core.ui.selection.systemTranslation
import io.github.beppe2880.opencodemobile.core.ui.theme.isDark
import io.github.beppe2880.opencodemobile.core.ui.theme.isDarkTheme
import io.github.beppe2880.opencodemobile.fake.DemoContainer
import io.github.beppe2880.opencodemobile.fake.DemoHost
import io.github.beppe2880.opencodemobile.feature.chat.RecentChats
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import io.github.beppe2880.opencodemobile.widget.WidgetSnapshots
import org.koin.core.Koin
import org.koin.core.context.startKoin
import org.koin.dsl.module
import platform.Foundation.NSBundle
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidReceiveMemoryWarningNotification
import platform.UIKit.UIViewController

private var koin: Koin? = null
private lateinit var demoData: DemoContainer

/** iOS updates come from the store: the notice never downloads an APK. */
private val iosUpdateModule = module { single<UpdateInstaller> { NoUpdateInstaller } }

/**
 * Entry point used by iosApp: starts Koin once and returns the Compose root controller.
 * [reloadWidgets] asks WidgetKit to redraw the home screen widget, and [translate] shows the system
 * translation of a text, null before iOS 17.4 (both Swift-only APIs).
 */
@Suppress("FunctionName", "unused")
fun MainViewController(reloadWidgets: () -> Unit, translate: ((String) -> Unit)?): UIViewController {
    systemTranslation = translate
    val app = koin ?: run {
        val version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "dev"
        val appInfo = AppInfo(versionName = version, apiVersion = OpenCodeApiVersion.OPENCODE, updateTarget = UpdateTarget.Ios)
        val started = startKoin { modules(dataModule, sharedModule(appInfo), iosUpdateModule) }.koin
        WidgetSnapshots(started.get(), started.get(), started.get(), started.get(), reloadWidgets).start(started.get(AppScope))
        demoData = DemoContainer(listOf(sharedModule(appInfo), iosUpdateModule))
        // iOS warns before it ends an app for its memory: what is kept only to open recent chats faster goes first.
        val recentChats = started.get<RecentChats>()
        NSNotificationCenter.defaultCenter.addObserverForName(UIApplicationDidReceiveMemoryWarningNotification, null, NSOperationQueue.mainQueue) {
            recentChats.onMemoryPressure(critical = true)
        }
        started.also { koin = it }
    }
    // The screens move content above the keyboard themselves (imePadding); the default
    // behavior would shift the focused field a second time.
    return ComposeUIViewController(configure = { onFocusBehavior = OnFocusBehavior.DoNothing }) {
        val settings = remember { app.get<SettingsRepository>() }
        val fonts = remember { app.get<TerminalFontRepository>() }
        val appSettings by settings.settings.collectAsState()
        val sessionToOpen by AppLinks.sessionToOpen.collectAsState()
        val newSession by AppLinks.newSession.collectAsState()
        var demo by rememberSaveable { mutableStateOf(false) }
        // The live demo of Settings: edit mode on the real settings, back to Settings on exit.
        var liveDemo by rememberSaveable { mutableStateOf(false) }
        var openSettings by rememberSaveable { mutableStateOf(false) }
        var openSettingsArea by rememberSaveable { mutableStateOf<String?>(null) }
        FollowSystemTextSize {
            if (demo) {
                DemoHost(
                    container = demoData.container(realSettings = settings.takeIf { liveDemo }, realFonts = fonts.takeIf { liveDemo }),
                    onExit = {
                        demoData.close()
                        demo = false
                        if (liveDemo) openSettings = true
                        liveDemo = false
                    },
                    onOpenSettingsArea = { area ->
                        demoData.close()
                        demo = false
                        openSettings = true
                        openSettingsArea = area.name
                        liveDemo = false
                    },
                    edit = liveDemo,
                    realDarkTheme = isDarkTheme(appSettings.openCodeTheme, appSettings.theme.isDark()),
                )
            } else {
                key("real") {
                    OpenCodeApp(
                        onTryDemo = { demo = true },
                        onCustomizeInDemo = {
                            liveDemo = true
                            demo = true
                        },
                        openSettings = openSettings,
                        openSettingsArea = SettingsArea.entries.firstOrNull { it.name == openSettingsArea },
                        onSettingsOpened = {
                            openSettings = false
                            openSettingsArea = null
                        },
                        openSessionId = sessionToOpen,
                        onSessionOpened = { AppLinks.sessionToOpen.value = null },
                        openNewSession = newSession,
                        onNewSessionOpened = { AppLinks.newSession.value = false },
                    )
                }
            }
        }
    }
}
