package io.github.beppe2880.opencodemobile

import android.app.Application
import android.content.ComponentCallbacks2
import io.github.beppe2880.opencodemobile.core.data.di.AppScope
import io.github.beppe2880.opencodemobile.feature.chat.RecentChats
import io.github.beppe2880.opencodemobile.notifications.AndroidMonitorNotifier
import io.github.beppe2880.opencodemobile.notifications.SessionMonitor
import io.github.beppe2880.opencodemobile.share.ShareMenuSwitch
import io.github.beppe2880.opencodemobile.widget.WidgetUpdater
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class OpenCodeApplication : Application() {
    private var recentChats: RecentChats? = null

    override fun onCreate() {
        super.onCreate()
        val koin = startKoin {
            androidContext(this@OpenCodeApplication)
            modules(dataModules() + appModule)
        }.koin
        recentChats = koin.get()
        koin.get<AndroidMonitorNotifier>().createChannels()
        // Idle until session notifications are enabled in Settings.
        koin.get<SessionMonitor>().start(koin.get(AppScope))
        koin.get<WidgetUpdater>().start(koin.get(AppScope))
        koin.get<ShareMenuSwitch>().start(koin.get(AppScope))
        startDistribution(koin, koin.get(AppScope))
    }

    /**
     * The system is short of memory: what is kept only to open recent chats faster goes first.
     * Newer Android versions only report it once the app is in the background; older ones
     * also while it is used.
     */
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        when {
            // The app left the screen; nothing says memory is short.
            level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> Unit
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ->
                recentChats?.onMemoryPressure(critical = true)
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> recentChats?.onMemoryPressure(critical = false)
        }
    }
}
