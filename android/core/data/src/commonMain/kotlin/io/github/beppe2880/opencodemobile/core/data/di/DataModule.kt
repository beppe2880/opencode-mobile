package io.github.beppe2880.opencodemobile.core.data.di

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.approval.RemoteApprovalAdminRepository
import io.github.beppe2880.opencodemobile.core.data.cache.CacheDatabase
import io.github.beppe2880.opencodemobile.core.data.cache.ListCache
import io.github.beppe2880.opencodemobile.core.data.cache.MessageCache
import io.github.beppe2880.opencodemobile.core.data.cache.RoomListCache
import io.github.beppe2880.opencodemobile.core.data.cache.RoomMessageCache
import io.github.beppe2880.opencodemobile.core.data.catalog.PreferencesFolderPreferences
import io.github.beppe2880.opencodemobile.core.data.catalog.PreferencesRecentModelRepository
import io.github.beppe2880.opencodemobile.core.data.catalog.RemoteCatalogRepository
import io.github.beppe2880.opencodemobile.core.data.chat.RemoteChatRepository
import io.github.beppe2880.opencodemobile.core.data.draft.PreferencesDraftRepository
import io.github.beppe2880.opencodemobile.core.data.events.AppVisibility
import io.github.beppe2880.opencodemobile.core.data.events.SseEventRepository
import io.github.beppe2880.opencodemobile.core.data.files.RemoteFileRepository
import io.github.beppe2880.opencodemobile.core.data.harness.RemoteHarnessAdminRepository
import io.github.beppe2880.opencodemobile.core.data.integration.BrowserOAuth
import io.github.beppe2880.opencodemobile.core.data.integration.RemoteIntegrationRepository
import io.github.beppe2880.opencodemobile.core.data.mcp.RemoteMcpRepository
import io.github.beppe2880.opencodemobile.core.data.server.StoredServerRepository
import io.github.beppe2880.opencodemobile.core.data.services.RemoteCredentialRepository
import io.github.beppe2880.opencodemobile.core.data.services.RemoteDiagnosticsRepository
import io.github.beppe2880.opencodemobile.core.data.services.RemoteGenerateRepository
import io.github.beppe2880.opencodemobile.core.data.services.RemoteServerConfigRepository
import io.github.beppe2880.opencodemobile.core.data.services.RemoteSkillRepository
import io.github.beppe2880.opencodemobile.core.data.services.RemoteVoiceServiceRepository
import io.github.beppe2880.opencodemobile.core.data.services.RemoteWebsearchRepository
import io.github.beppe2880.opencodemobile.core.data.session.PreferencesMutedSessionRepository
import io.github.beppe2880.opencodemobile.core.data.session.PreferencesPinnedSessionRepository
import io.github.beppe2880.opencodemobile.core.data.session.PreferencesUnreadSessionRepository
import io.github.beppe2880.opencodemobile.core.data.session.RemoteSessionInsightRepository
import io.github.beppe2880.opencodemobile.core.data.session.RemoteSessionRepository
import io.github.beppe2880.opencodemobile.core.data.settings.PreferencesSettingsRepository
import io.github.beppe2880.opencodemobile.core.data.share.StoredShareRepository
import io.github.beppe2880.opencodemobile.core.data.star.PreferencesGitHubStarRepository
import io.github.beppe2880.opencodemobile.core.data.stt.CloudSpeechToTextRepository
import io.github.beppe2880.opencodemobile.core.data.stt.appLanguage
import io.github.beppe2880.opencodemobile.core.data.terminal.RemoteTerminalRepository
import io.github.beppe2880.opencodemobile.core.data.update.GitHubUpdateRepository
import io.github.beppe2880.opencodemobile.core.data.update.GitHubWhatsNewRepository
import io.github.beppe2880.opencodemobile.core.data.vcs.RemoteVcsRepository
import io.github.beppe2880.opencodemobile.core.data.workspace.RemoteWorkspaceAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.ApprovalAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.CredentialRepository
import io.github.beppe2880.opencodemobile.core.domain.DiagnosticsRepository
import io.github.beppe2880.opencodemobile.core.domain.DraftRepository
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.FolderPreferences
import io.github.beppe2880.opencodemobile.core.domain.GenerateRepository
import io.github.beppe2880.opencodemobile.core.domain.GitHubStarRepository
import io.github.beppe2880.opencodemobile.core.domain.HarnessAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.IntegrationRepository
import io.github.beppe2880.opencodemobile.core.domain.McpRepository
import io.github.beppe2880.opencodemobile.core.domain.MutedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeThemeIds
import io.github.beppe2880.opencodemobile.core.domain.PinnedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerConfigRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionInsightRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ShareRepository
import io.github.beppe2880.opencodemobile.core.domain.SkillRepository
import io.github.beppe2880.opencodemobile.core.domain.SpeechToTextRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalRepository
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.UpdateRepository
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.domain.VoiceServiceRepository
import io.github.beppe2880.opencodemobile.core.domain.WebsearchRepository
import io.github.beppe2880.opencodemobile.core.domain.WhatsNewRepository
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceAdminRepository
import io.github.beppe2880.opencodemobile.core.network.GitHubReleases
import io.github.beppe2880.opencodemobile.core.network.SpeechToTextClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Qualifier of the process-wide [CoroutineScope] that owns shared connections. */
val AppScope = named("AppScope")

/** Qualifiers of the two non-sensitive key-value stores, provided by [platformDataModule]. */
internal val SettingsStore = named("settings")
internal val DraftsStore = named("drafts")

/** Qualifier of the secure store of speech-to-text API keys (EncryptedSharedPreferences / Keychain), never backed up. */
internal val SttKeysStore = named("stt_keys")

/**
 * Platform bindings: `OpenCodeClientFactory`, `ServerStore`, `CacheDatabase`, `AppVisibility`,
 * `ServerDiscovery`, `NetworkMonitor`, `ShareStore`, `VoiceRecorder` and the [SettingsStore] /
 * [DraftsStore] / [SttKeysStore] [Settings].
 */
internal expect val platformDataModule: Module

val dataModule = module {
    includes(platformDataModule)
    single(AppScope) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single { OpenCodeClients(get(), get()) }

    single<MessageCache> { RoomMessageCache(get<CacheDatabase>().messages()) }
    single<ListCache> { RoomListCache(get<CacheDatabase>().lists()) }

    single<ServerRepository> {
        val messages = get<MessageCache>()
        val lists = get<ListCache>()
        val drafts = get<Settings>(DraftsStore)
        val settings = get<Settings>(SettingsStore)
        StoredServerRepository(
            store = get(),
            factory = get(),
            scope = get(AppScope),
            onRemoved = { serverId ->
                messages.clearServer(serverId)
                lists.clearServer(serverId)
                withContext(Dispatchers.IO) {
                    PreferencesDraftRepository.clearServer(drafts, serverId)
                    PreferencesRecentModelRepository.clearServer(settings, serverId)
                    PreferencesFolderPreferences.clearServer(settings, serverId)
                    PreferencesPinnedSessionRepository.clearServer(settings, serverId)
                    PreferencesMutedSessionRepository.clearServer(settings, serverId)
                    PreferencesUnreadSessionRepository.clearServer(settings, serverId)
                }
            },
        )
    }
    single<EventRepository> { SseEventRepository(get(), get(), get(), get(), get(AppScope), lists = get()) }
    single<SessionRepository> { RemoteSessionRepository(get(), get()) }
    single<SessionInsightRepository> { RemoteSessionInsightRepository(get()) }
    single<ChatRepository> { RemoteChatRepository(get(), get()) }
    single<CatalogRepository> { RemoteCatalogRepository(get()) }
    single<TerminalRepository> { RemoteTerminalRepository(get(), network = get()) }
    single<FileRepository> { RemoteFileRepository(get()) }
    single<McpRepository> { RemoteMcpRepository(get()) }
    single<HarnessAdminRepository> { RemoteHarnessAdminRepository(get()) }
    single { BrowserOAuth(get(), get(SettingsStore), get<AppVisibility>().isVisible) }
    single<IntegrationRepository> { RemoteIntegrationRepository(get(), get(), get()) }
    single<VcsRepository> { RemoteVcsRepository(get()) }
    single<WorkspaceAdminRepository> { RemoteWorkspaceAdminRepository(get()) }
    single<CredentialRepository> { RemoteCredentialRepository(get()) }
    single<ApprovalAdminRepository> { RemoteApprovalAdminRepository(get()) }
    single<ServerConfigRepository> { RemoteServerConfigRepository(get()) }
    single<SkillRepository> { RemoteSkillRepository(get()) }
    single<DiagnosticsRepository> { RemoteDiagnosticsRepository(get()) }
    single<WebsearchRepository> { RemoteWebsearchRepository(get()) }
    single<GenerateRepository> { RemoteGenerateRepository(get()) }
    single<VoiceServiceRepository> { RemoteVoiceServiceRepository(get()) }
    // The theme catalog is in core:ui; the app's modules provide it.
    single<SettingsRepository> { PreferencesSettingsRepository(get(SettingsStore), get<OpenCodeThemeIds>()) }
    single<DraftRepository> { PreferencesDraftRepository(get(DraftsStore), get()) }
    single<RecentModelRepository> { PreferencesRecentModelRepository(get(SettingsStore), get()) }
    single<FolderPreferences> { PreferencesFolderPreferences(get(SettingsStore)) }
    single<PinnedSessionRepository> { PreferencesPinnedSessionRepository(get(SettingsStore), get()) }
    single<MutedSessionRepository> { PreferencesMutedSessionRepository(get(SettingsStore), get(), get(AppScope)) }
    single<UnreadSessionRepository> { PreferencesUnreadSessionRepository(get(SettingsStore), get()) }
    single<ShareRepository> { StoredShareRepository(get(), get(AppScope)) }
    single<SpeechToTextRepository> { CloudSpeechToTextRepository(get(SttKeysStore), get(), SpeechToTextClient(), ::appLanguage) }
    single<UpdateRepository> {
        val releases = GitHubReleases()
        GitHubUpdateRepository(releases::recent, get(SettingsStore))
    }
    single<WhatsNewRepository> {
        val releases = GitHubReleases()
        GitHubWhatsNewRepository(releases::history, get(SettingsStore))
    }
    single<GitHubStarRepository> { PreferencesGitHubStarRepository(get(SettingsStore)) }
}
