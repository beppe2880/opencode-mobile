package io.github.beppe2880.opencodemobile

import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.LocalRuntime
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeThemeIds
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionEventObserver
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceServer
import io.github.beppe2880.opencodemobile.core.ui.theme.OpenCodeThemes
import io.github.beppe2880.opencodemobile.feature.chat.BtwMemory
import io.github.beppe2880.opencodemobile.feature.chat.ChatViewModel
import io.github.beppe2880.opencodemobile.feature.chat.DiffReviewMemory
import io.github.beppe2880.opencodemobile.feature.chat.FirstPrompt
import io.github.beppe2880.opencodemobile.feature.chat.ImageMemory
import io.github.beppe2880.opencodemobile.feature.chat.ProviderConnectionViewModel
import io.github.beppe2880.opencodemobile.feature.chat.RecentChats
import io.github.beppe2880.opencodemobile.feature.chat.ScrollMemory
import io.github.beppe2880.opencodemobile.feature.chat.SessionMediaViewModel
import io.github.beppe2880.opencodemobile.feature.chat.VoiceInputViewModel
import io.github.beppe2880.opencodemobile.feature.chat.WorktreePickerViewModel
import io.github.beppe2880.opencodemobile.feature.connect.ConnectViewModel
import io.github.beppe2880.opencodemobile.feature.files.FileBrowserViewModel
import io.github.beppe2880.opencodemobile.feature.files.FileViewerViewModel
import io.github.beppe2880.opencodemobile.feature.sessions.GitHubNoticeViewModel
import io.github.beppe2880.opencodemobile.feature.sessions.GitHubViewModel
import io.github.beppe2880.opencodemobile.feature.sessions.SessionsViewModel
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.SettingsViewModel
import io.github.beppe2880.opencodemobile.feature.settings.assistant.AppliedProposals
import io.github.beppe2880.opencodemobile.feature.settings.assistant.AssistantViewModel
import io.github.beppe2880.opencodemobile.feature.settings.assistant.ServerAgentChats
import io.github.beppe2880.opencodemobile.feature.settings.notice.RemoteAccessNoticeViewModel
import io.github.beppe2880.opencodemobile.feature.settings.notice.ThisDeviceNoticeViewModel
import io.github.beppe2880.opencodemobile.feature.settings.star.GitHubStarViewModel
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateNoticeViewModel
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateSheetSession
import io.github.beppe2880.opencodemobile.feature.settings.usage.UsageViewModel
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.WhatsNewButtonViewModel
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.WhatsNewViewModel
import io.github.beppe2880.opencodemobile.feature.terminal.TerminalTimelines
import io.github.beppe2880.opencodemobile.feature.terminal.TerminalViewModel
import io.github.beppe2880.opencodemobile.widget.WidgetLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.dsl.onClose

/** Calls [retain] with the ids of the saved servers, now and whenever one is added or removed. */
private fun Scope.onSavedServers(retain: (Set<String>) -> Unit) {
    val servers = get<ServerRepository>()
    get<CoroutineScope>(named("AppScope")).launch {
        // Empty until the saved servers are read: nothing is remembered of any chat before that.
        servers.loaded.first { it }
        servers.servers.collect { saved -> retain(saved.mapTo(HashSet()) { it.id }) }
    }
}

/** ViewModels and UI state holders shared by the Android and iOS apps. */
fun sharedModule(appInfo: AppInfo): Module = module {
    single { appInfo }
    // Stored ids of themes no longer shipped read as none (PreferencesSettingsRepository).
    single<OpenCodeThemeIds> { OpenCodeThemeIds { OpenCodeThemes.byId(it) != null } }
    // The runtime is bound only by the Android GitHub build, which controls the companion running a
    // server on the phone; one instance, so every request to it and its effect run one at a time.
    single { ThisDeviceServer(getOrNull<LocalRuntime>() ?: LocalRuntime.None, get(), get(), betaAvailable = appInfo.hasBetaFeatures) }
    viewModel { ConnectViewModel(get(), get(), get<ThisDeviceServer>(), getOrNull()) }
    viewModel {
        SessionsViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
            mutes = get(), unreadStore = get(), drafts = get(), live = get(),
        )
    }
    viewModel { GitHubViewModel(get(), get()) }
    viewModel { GitHubNoticeViewModel(get(), get(), get()) }
    // Kept across chats for the whole app run.
    single { ImageMemory() }
    // These forget the chats of a server once it is removed.
    single { ScrollMemory().also { memory -> onSavedServers(memory::retainServers) } }
    single { DiffReviewMemory().also { memory -> onSavedServers(memory::retainServers) } }
    // Also told of every event of the stream, so what a chat left is dropped when its session changes.
    single { RecentChats().also { recent -> onSavedServers(recent::retainServers) } } bind SessionEventObserver::class
    // The process-wide scope supplied by the real and demo data modules.
    single { BtwMemory(get(named("AppScope"))) } onClose { it?.close() }
    single { FirstPrompt.Pending() }
    viewModel { params ->
        val id = params.get<String>()
        val serverId = get<ServerRepository>().activeServer.value?.id.orEmpty()
        ChatViewModel(
            id, get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
            mutes = get(), unreadStore = get(), btwMemory = get(),
            serverId = serverId,
            draftOnly = id.isEmpty(),
            recentChats = get(),
            live = get(),
            mentionRecents = get(),
            reviews = get(),
            sourcesVisibility = get(),
        ).also { vm -> get<FirstPrompt.Pending>().take(serverId, id)?.let(vm::sendFirst) }
    }
    viewModel { VoiceInputViewModel(get(), get(), get()) }
    viewModel { params -> WorktreePickerViewModel(get(), get(), get(), get(), get(), get(), params.get()) }
    viewModel { params -> SessionMediaViewModel(params.get(), get(), get(), get()) }
    viewModel { ProviderConnectionViewModel(get(), get(), get()) }
    viewModel { params ->
        SettingsViewModel(
            get(), get(), get(), get(), get(), params.getOrNull(), wifi = get(),
            connection = get<EventRepository>().connection, links = get<EventRepository>().links,
            reconnect = get<EventRepository>()::reconnect,
            fonts = get(),
            nerdFonts = get(),
            initialOption = params.getOrNull(),
        )
    }
    // Shared by the review and the cards of the chats.
    single { AppliedProposals(get()) }
    viewModel { params ->
        val pending = get<FirstPrompt.Pending>()
        val servers = get<ServerRepository>()
        val chats = ServerAgentChats(servers, get(), get(), get(), get()) { id, request, context, commands ->
            val first = FirstPrompt(request.words, request.attachments + context, request.references, commands)
            pending.put(servers.activeServer.value?.id.orEmpty(), id, first)
        }
        AssistantViewModel(get(), get(), get(), params.get(), chats, get())
    }
    viewModel { UsageViewModel(get(), get(), get()) }
    // The update sheet is offered once per app run; an update found by "Check for updates" is
    // shared with the session list.
    single { UpdateSheetSession() }
    // Settings passes false: there the sheet only opens for "Check for updates".
    viewModel { params -> UpdateNoticeViewModel(get(), get(), get(), get(), get(), automatic = params.getOrNull<Boolean>() ?: true) }
    viewModel { WhatsNewViewModel(get(), get()) }
    viewModel { WhatsNewButtonViewModel(get(), get(), get()) }
    // The banner above the sessions passes true: opening it counts a day of use.
    viewModel { params -> GitHubStarViewModel(get(), countUse = params.getOrNull<Boolean>() ?: false) }
    viewModel { RemoteAccessNoticeViewModel(get(), get()) }
    viewModel { ThisDeviceNoticeViewModel(get(), get()) }
    single { TerminalTimelines() }
    viewModel { params ->
        TerminalViewModel(
            params.get(), get(), get(), get(), get(), get(),
            login = params.getOrNull<Boolean>() ?: false, integrations = get(), catalog = get(), servers = get(),
        )
    }
    viewModel { params -> FileViewerViewModel(params.get(), get(), get(), get()) }
    viewModel { params -> FileBrowserViewModel(params.get(), get(), get(), get(), get(), get()) }
    // Home screen widget: Glance on Android, WidgetKit on iOS.
    single {
        val settings = get<SettingsRepository>()
        WidgetLoader(get(), get(), mutes = get(), live = get(), limit = { settings.settings.value.widgetSessions })
    }
}
