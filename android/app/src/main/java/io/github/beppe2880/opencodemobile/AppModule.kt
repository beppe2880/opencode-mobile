package io.github.beppe2880.opencodemobile

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.beppe2880.opencodemobile.api.OpenCodeApiVersion
import io.github.beppe2880.opencodemobile.core.data.di.AppScope
import io.github.beppe2880.opencodemobile.core.data.stt.BackgroundRecording
import io.github.beppe2880.opencodemobile.core.network.AssistantEndpoints
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.notifications.AndroidMonitorNotifier
import io.github.beppe2880.opencodemobile.notifications.MonitorNotifier
import io.github.beppe2880.opencodemobile.notifications.SessionMonitor
import io.github.beppe2880.opencodemobile.notifications.SessionMonitorService
import io.github.beppe2880.opencodemobile.share.ShareMenuSwitch
import io.github.beppe2880.opencodemobile.voice.VoiceRecordingService
import io.github.beppe2880.opencodemobile.widget.WidgetUpdater
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module

private val AppVisible = named("AppVisible")

val appModule = module {
    includes(
        sharedModule(
            AppInfo(
                versionName = BuildConfig.VERSION_NAME,
                apiVersion = OpenCodeApiVersion.OPENCODE,
                updateTarget = distributionUpdateTarget,
                thisDevice = DISTRIBUTION_HAS_THIS_DEVICE,
                betaAvailable = BuildConfig.BETA_FEATURES,
            ),
        ),
    )

    // How updates install: the GitHub build downloads the APK itself, the Play build leaves it to Play.
    includes(distributionModule)

    // Debug builds can send "Ask AI" to a stand-in of the providers (tools/fake-ai-providers).
    if (BuildConfig.DEBUG && BuildConfig.ASSISTANT_URL.isNotEmpty()) {
        single { AssistantEndpoints { "${BuildConfig.ASSISTANT_URL}/${it.name}" } }
    }

    single { AndroidMonitorNotifier(androidContext()) }
    single<MonitorNotifier> { get<AndroidMonitorNotifier>() }
    single<BackgroundRecording> { VoiceRecordingService.recording(androidContext()) }
    // Whether a screen of the app is shown.
    single(AppVisible) {
        ProcessLifecycleOwner.get().lifecycle.currentStateFlow
            .map { it.isAtLeast(Lifecycle.State.STARTED) }
            .stateIn(get(AppScope), SharingStarted.Eagerly, false)
    }
    single { ShareMenuSwitch(androidContext(), get()) }
    single { WidgetUpdater(androidContext(), get(), get(), get(AppVisible), get()) }
    single {
        SessionMonitor(
            events = get(),
            sessions = get(),
            chat = get(),
            settings = get(),
            servers = get(),
            notifier = get<AndroidMonitorNotifier>(),
            visible = get(AppVisible),
            startService = { SessionMonitorService.start(androidContext()) },
            mutes = get(),
            live = get(),
        )
    }
}
