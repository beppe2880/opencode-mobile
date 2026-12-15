package io.github.beppe2880.opencodemobile.core.data.di

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.cache.CacheDatabaseHolder
import io.github.beppe2880.opencodemobile.core.data.cache.FileMediaCache
import io.github.beppe2880.opencodemobile.core.data.cache.ListCache
import io.github.beppe2880.opencodemobile.core.data.cache.MessageCache
import io.github.beppe2880.opencodemobile.core.data.cache.RoomListCache
import io.github.beppe2880.opencodemobile.core.data.cache.RoomMediaIndex
import io.github.beppe2880.opencodemobile.core.data.cache.RoomMessageCache
import io.github.beppe2880.opencodemobile.core.data.catalog.PreferencesFolderPreferences
import io.github.beppe2880.opencodemobile.core.data.catalog.PreferencesRecentModelRepository
import io.github.beppe2880.opencodemobile.core.data.catalog.RemoteCatalogRepository
import io.github.beppe2880.opencodemobile.core.data.chat.OpenTranscript
import io.github.beppe2880.opencodemobile.core.data.chat.RemoteChatRepository
import io.github.beppe2880.opencodemobile.core.data.draft.PreferencesDraftRepository
import io.github.beppe2880.opencodemobile.core.data.events.AppVisibility
import io.github.beppe2880.opencodemobile.core.data.events.SseEventRepository
import io.github.beppe2880.opencodemobile.core.data.files.RemoteFileRepository
import io.github.beppe2880.opencodemobile.core.data.integration.BrowserOAuth
import io.github.beppe2880.opencodemobile.core.data.integration.RemoteIntegrationRepository
import io.github.beppe2880.opencodemobile.core.data.lock.LockNetworks
import io.github.beppe2880.opencodemobile.core.data.lock.LockTrust
import io.github.beppe2880.opencodemobile.core.data.lock.ScreenState
import io.github.beppe2880.opencodemobile.core.data.lock.VisibilityAppLock
import io.github.beppe2880.opencodemobile.core.data.mcp.RemoteMcpRepository
import io.github.beppe2880.opencodemobile.core.data.notice.PreferencesRemoteAccessNoticeRepository
import io.github.beppe2880.opencodemobile.core.data.server.LocalNetworks
import io.github.beppe2880.opencodemobile.core.data.server.ServerRoutes
import io.github.beppe2880.opencodemobile.core.data.server.StoredServerRepository
import io.github.beppe2880.opencodemobile.core.data.session.PreferencesMutedSessionRepository
import io.github.beppe2880.opencodemobile.core.data.session.PreferencesPinnedSessionRepository
import io.github.beppe2880.opencodemobile.core.data.session.PreferencesUnreadSessionRepository
import io.github.beppe2880.opencodemobile.core.data.session.RemoteSessionRepository
import io.github.beppe2880.opencodemobile.core.data.session.RemoteWorktreeRepository
import io.github.beppe2880.opencodemobile.core.data.settings.PreferencesSettingsRepository
import io.github.beppe2880.opencodemobile.core.data.share.StoredShareRepository
import io.github.beppe2880.opencodemobile.core.data.star.PreferencesGitHubStarRepository
import io.github.beppe2880.opencodemobile.core.data.stt.CloudSpeechToTextRepository
import io.github.beppe2880.opencodemobile.core.data.stt.appLanguage
import io.github.beppe2880.opencodemobile.core.data.terminal.RemoteTerminalRepository
import io.github.beppe2880.opencodemobile.core.data.update.GitHubUpdateRepository
import io.github.beppe2880.opencodemobile.core.data.update.GitHubWhatsNewRepository
import io.github.beppe2880.opencodemobile.core.data.vcs.RemoteVcsRepository
import io.github.beppe2880.opencodemobile.core.domain.AppLock
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.DraftRepository
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.FolderPreferences
import io.github.beppe2880.opencodemobile.core.domain.GitHubStarRepository
import io.github.beppe2880.opencodemobile.core.domain.IntegrationRepository
import io.github.beppe2880.opencodemobile.core.domain.McpRepository
import io.github.beppe2880.opencodemobile.core.domain.MutedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeThemeIds
import io.github.beppe2880.opencodemobile.core.domain.PinnedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.RemoteAccessNoticeRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionEventObserver
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ShareRepository
import io.github.beppe2880.opencodemobile.core.domain.SpeechToTextRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalRepository
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.UpdateRepository
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.domain.WhatsNewRepository
import io.github.beppe2880.opencodemobile.core.domain.WifiNetworks
import io.github.beppe2880.opencodemobile.core.domain.WorktreeRepository
import io.github.beppe2880.opencodemobile.core.network.GitHubReleases
import io.github.beppe2880.opencodemobile.core.network.SpeechToTextClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.binds
import org.koin.dsl.module

/** Qualifier of the process-wide [CoroutineScope] that owns shared connections. */
val AppScope = named("AppScope")

/** Qualifiers of the two non-sensitive key-value stores, provided by [platformDataModule]. */
internal val SettingsStore = named("settings")
internal val DraftsStore = named("drafts")

/** Qualifier of the secure store of speech-to-text API keys (EncryptedSharedPreferences / Keychain), never backed up. */
internal val SttKeysStore = named("stt_keys")

/** Qualifier of the absolute path of the media cache folder, inside the platform cache folder. */
internal val MediaCacheDir = named("media_cache_dir")

/**
 * Platform bindings: `OpenCodeClientFactory`, `ServerStore`, `CacheDatabaseHolder`, `AppVisibility`, `ScreenState`, `LockNetworks`, `LocalNetworks`,
 * `ServerDiscovery`, `NetworkMonitor`, `ShareStore`, `VoiceRecorder`, the [SettingsStore] /
 * [DraftsStore] / [SttKeysStore] [Settings] and the [MediaCacheDir] path.
 */
internal expect val platformDataModule: Module

val dataModule = module {
    includes(platformDataModule)
    single(AppScope) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single { OpenCodeClients(get(), get()) }

    single<MessageCache> {
        val database = get<CacheDatabaseHolder>()
        RoomMessageCache({ database.get().messages() })
    }
    single<ListCache> {
        val database = get<CacheDatabaseHolder>()
        RoomListCache({ database.get().lists() })
    }
    single {
        val database = get<CacheDatabaseHolder>()
        FileMediaCache(Path(get<String>(MediaCacheDir)), RoomMediaIndex { database.get().media() })
    }

    single {
        val messages = get<MessageCache>()
        val openTranscript = get<OpenTranscript>()
        val lists = get<ListCache>()
        val drafts = get<Settings>(DraftsStore)
        val settings = get<Settings>(SettingsStore)
        StoredServerRepository(
            store = get(),
            factory = get(),
            scope = get(AppScope),
            localNetworks = getOrNull() ?: LocalNetworks.Unknown,
            onRemoved = { serverId ->
                messages.clearServer(serverId)
                openTranscript.forgetServer(serverId)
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
    } binds arrayOf(ServerRepository::class, ServerRoutes::class)
    single<EventRepository> {
        // The app's modules may bind an observer; the data layer works without one.
        SseEventRepository(get(), get(), get(), get(), get(AppScope), lists = get(), routes = get(), observer = getOrNull() ?: SessionEventObserver.None)
    }
    single<SessionRepository> { RemoteSessionRepository(get(), get(), getOrNull() ?: SessionEventObserver.None) }
    single<WorktreeRepository> { RemoteWorktreeRepository(get(), get()) }
    single { OpenTranscript() }
    single<ChatRepository> { RemoteChatRepository(get(), get(), get(), open = get()) }
    single<CatalogRepository> { RemoteCatalogRepository(get()) }
    single<TerminalRepository> { RemoteTerminalRepository(get(), network = get()) }
    single<FileRepository> { RemoteFileRepository(get()) }
    single<McpRepository> { RemoteMcpRepository(get()) }
    single { BrowserOAuth(get(), get(SettingsStore), get<AppVisibility>().isVisible) }
    single<IntegrationRepository> { RemoteIntegrationRepository(get(), get(), get()) }
    single<VcsRepository> { RemoteVcsRepository(get()) }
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
    single<RemoteAccessNoticeRepository> { PreferencesRemoteAccessNoticeRepository(get(SettingsStore), get()) }
    single<WifiNetworks> { get<LockNetworks>() }
    single<AppLock> {
        val trust = LockTrust(get(), get(), get(), get())
        // The screen apart: some phones only pause the app when the screen turns off.
        VisibilityAppLock(get(), get<AppVisibility>().isVisible, get<ScreenState>().on, get(AppScope), trusted = trust::trusted)
    }
}
