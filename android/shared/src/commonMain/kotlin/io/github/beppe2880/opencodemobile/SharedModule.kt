package io.github.beppe2880.opencodemobile

import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeThemeIds
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.ui.theme.OpenCodeThemes
import io.github.beppe2880.opencodemobile.feature.chat.BtwMemory
import io.github.beppe2880.opencodemobile.feature.chat.ChatViewModel
import io.github.beppe2880.opencodemobile.feature.chat.ImageMemory
import io.github.beppe2880.opencodemobile.feature.chat.ProviderConnectionViewModel
import io.github.beppe2880.opencodemobile.feature.chat.ScrollMemory
import io.github.beppe2880.opencodemobile.feature.chat.VoiceInputViewModel
import io.github.beppe2880.opencodemobile.feature.chat.WorktreePickerViewModel
import io.github.beppe2880.opencodemobile.feature.connect.ConnectViewModel
import io.github.beppe2880.opencodemobile.feature.files.FileBrowserViewModel
import io.github.beppe2880.opencodemobile.feature.files.FileViewerViewModel
import io.github.beppe2880.opencodemobile.feature.sessions.SessionsViewModel
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.SettingsViewModel
import io.github.beppe2880.opencodemobile.feature.settings.notice.RemoteAccessNoticeViewModel
import io.github.beppe2880.opencodemobile.feature.settings.star.GitHubStarViewModel
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateNoticeViewModel
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateSheetSession
import io.github.beppe2880.opencodemobile.feature.settings.usage.UsageViewModel
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.WhatsNewButtonViewModel
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.WhatsNewViewModel
import io.github.beppe2880.opencodemobile.feature.terminal.TerminalTimelines
import io.github.beppe2880.opencodemobile.feature.terminal.TerminalViewModel
import io.github.beppe2880.opencodemobile.widget.WidgetLoader
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import org.koin.dsl.onClose

/** ViewModels and UI state holders shared by the Android and iOS apps. */
fun sharedModule(appInfo: AppInfo): Module = module {
    single { appInfo }
    // Stored ids of themes no longer shipped read as none (PreferencesSettingsRepository).
    single<OpenCodeThemeIds> { OpenCodeThemeIds { OpenCodeThemes.byId(it) != null } }
    viewModel { ConnectViewModel(get(), get()) }
    viewModel { SessionsViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), mutes = get(), unreadStore = get(), drafts = get()) }
    // Kept across chats for the whole app run.
    single { ImageMemory() }
    single { ScrollMemory() }
    // The process-wide scope supplied by the real and demo data modules.
    single { BtwMemory(get(named("AppScope"))) } onClose { it?.close() }
    viewModel { params ->
        ChatViewModel(
            params.get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
            mutes = get(), unreadStore = get(), btwMemory = get(),
            serverId = get<ServerRepository>().activeServer.value?.id.orEmpty(),
        )
    }
    viewModel { VoiceInputViewModel(get(), get(), get()) }
    viewModel { params -> WorktreePickerViewModel(get(), get(), get(), params.get()) }
    viewModel { ProviderConnectionViewModel(get(), get(), get()) }
    viewModel { params ->
        SettingsViewModel(get(), get(), get(), get(), get(), params.getOrNull(), wifi = get(), connection = get<EventRepository>().connection)
    }
    viewModel { UsageViewModel(get(), get()) }
    // The update sheet is offered once per app run; an update found by "Check for updates" is
    // shared with the session list.
    single { UpdateSheetSession() }
    // Settings passes false: there the sheet only opens for "Check for updates".
    viewModel { params -> UpdateNoticeViewModel(get(), get(), get(), get(), get(), automatic = params.getOrNull<Boolean>() ?: true) }
    viewModel { WhatsNewViewModel(get(), get()) }
    viewModel { WhatsNewButtonViewModel(get(), get(), get()) }
    // The banner above the sessions passes true: opening it counts a day of use.
    viewModel { params -> GitHubStarViewModel(get(), countUse = params.getOrNull<Boolean>() ?: false) }
    viewModel { RemoteAccessNoticeViewModel(get()) }
    single { TerminalTimelines() }
    viewModel { params -> TerminalViewModel(params.get(), get(), get(), get()) }
    viewModel { params -> FileViewerViewModel(params.get(), get()) }
    viewModel { params -> FileBrowserViewModel(params.get(), get(), get(), get()) }
    // Home screen widget: Glance on Android, WidgetKit on iOS.
    single { WidgetLoader(get(), get(), mutes = get()) }
}
