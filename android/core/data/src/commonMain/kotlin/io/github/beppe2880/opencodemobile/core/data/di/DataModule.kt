package io.github.beppe2880.opencodemobile.core.data.di

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.assistant.KeyedAssistantRepository
import io.github.beppe2880.opencodemobile.core.data.assistant.removeAssistantKeys
import io.github.beppe2880.opencodemobile.core.data.cache.CacheDatabaseHolder
import io.github.beppe2880.opencodemobile.core.data.cache.FileMediaCache
import io.github.beppe2880.opencodemobile.core.data.cache.FolderListingCache
import io.github.beppe2880.opencodemobile.core.data.cache.ListCache
import io.github.beppe2880.opencodemobile.core.data.cache.MessageCache
import io.github.beppe2880.opencodemobile.core.data.cache.RoomFolderListingCache
import io.github.beppe2880.opencodemobile.core.data.cache.RoomListCache
import io.github.beppe2880.opencodemobile.core.data.cache.RoomMediaIndex
import io.github.beppe2880.opencodemobile.core.data.cache.RoomMessageCache
import io.github.beppe2880.opencodemobile.core.data.cache.RoomSessionStore
import io.github.beppe2880.opencodemobile.core.data.cache.SessionStore
import io.github.beppe2880.opencodemobile.core.data.catalog.PreferencesFolderPreferences
import io.github.beppe2880.opencodemobile.core.data.catalog.PreferencesRecentMentionRepository
import io.github.beppe2880.opencodemobile.core.data.catalog.PreferencesRecentModelRepository
import io.github.beppe2880.opencodemobile.core.data.catalog.RemoteCatalogRepository
import io.github.beppe2880.opencodemobile.core.data.chat.OpenTranscript
import io.github.beppe2880.opencodemobile.core.data.chat.RemoteChatRepository
import io.github.beppe2880.opencodemobile.core.data.draft.PreferencesDraftRepository
import io.github.beppe2880.opencodemobile.core.data.events.AppVisibility
import io.github.beppe2880.opencodemobile.core.data.events.DataSaver
import io.github.beppe2880.opencodemobile.core.data.events.SseEventRepository
import io.github.beppe2880.opencodemobile.core.data.files.RemoteFileRepository
import io.github.beppe2880.opencodemobile.core.data.github.RemoteGitHubRepository
import io.github.beppe2880.opencodemobile.core.data.github.StoredGitHubNoticePreferences
import io.github.beppe2880.opencodemobile.core.data.integration.BrowserOAuth
import io.github.beppe2880.opencodemobile.core.data.integration.RemoteIntegrationRepository
import io.github.beppe2880.opencodemobile.core.data.links.PublicLinkInfoRepository
import io.github.beppe2880.opencodemobile.core.data.lock.LockNetworks
import io.github.beppe2880.opencodemobile.core.data.lock.LockTrust
import io.github.beppe2880.opencodemobile.core.data.lock.ScreenState
import io.github.beppe2880.opencodemobile.core.data.lock.VisibilityAppLock
import io.github.beppe2880.opencodemobile.core.data.mcp.RemoteMcpRepository
import io.github.beppe2880.opencodemobile.core.data.media.RemoteSessionMediaRepository
import io.github.beppe2880.opencodemobile.core.data.notice.PreferencesRemoteAccessNoticeRepository
import io.github.beppe2880.opencodemobile.core.data.notice.StoredThisDeviceNoticePreferences
import io.github.beppe2880.opencodemobile.core.data.server.LocalNetworks
import io.github.beppe2880.opencodemobile.core.data.server.PreferencesConnectedServers
import io.github.beppe2880.opencodemobile.core.data.server.ServerRoutes
import io.github.beppe2880.opencodemobile.core.data.server.StoredServerRepository
import io.github.beppe2880.opencodemobile.core.data.session.PreferencesMutedSessionRepository
import io.github.beppe2880.opencodemobile.core.data.session.PreferencesPinnedSessionRepository
import io.github.beppe2880.opencodemobile.core.data.session.PreferencesSourcesVisibilityRepository
import io.github.beppe2880.opencodemobile.core.data.session.PreferencesUnreadSessionRepository
import io.github.beppe2880.opencodemobile.core.data.session.RemoteSessionRepository
import io.github.beppe2880.opencodemobile.core.data.session.RemoteWorktreeRepository
import io.github.beppe2880.opencodemobile.core.data.settings.PreferencesSettingsRepository
import io.github.beppe2880.opencodemobile.core.data.share.StoredShareRepository
import io.github.beppe2880.opencodemobile.core.data.star.PreferencesGitHubStarRepository
import io.github.beppe2880.opencodemobile.core.data.state.RemoteSessionReads
import io.github.beppe2880.opencodemobile.core.data.state.SessionProjection
import io.github.beppe2880.opencodemobile.core.data.state.SessionWriter
import io.github.beppe2880.opencodemobile.core.data.state.SharedSessionState
import io.github.beppe2880.opencodemobile.core.data.state.SingleFlight
import io.github.beppe2880.opencodemobile.core.data.stt.CloudSpeechToTextRepository
import io.github.beppe2880.opencodemobile.core.data.stt.appLanguage
import io.github.beppe2880.opencodemobile.core.data.terminal.DownloadedNerdFonts
import io.github.beppe2880.opencodemobile.core.data.terminal.RemoteTerminalRepository
import io.github.beppe2880.opencodemobile.core.data.terminal.StoredTerminalFonts
import io.github.beppe2880.opencodemobile.core.data.update.GitHubUpdateRepository
import io.github.beppe2880.opencodemobile.core.data.update.GitHubWhatsNewRepository
import io.github.beppe2880.opencodemobile.core.data.vcs.RemoteVcsRepository
import io.github.beppe2880.opencodemobile.core.domain.AppLock
import io.github.beppe2880.opencodemobile.core.domain.AssistantRepository
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.ConnectedServersRepository
import io.github.beppe2880.opencodemobile.core.domain.DraftRepository
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.FolderPreferences
import io.github.beppe2880.opencodemobile.core.domain.GitHubNoticePreferences
import io.github.beppe2880.opencodemobile.core.domain.GitHubRepository
import io.github.beppe2880.opencodemobile.core.domain.GitHubStarRepository
import io.github.beppe2880.opencodemobile.core.domain.IntegrationRepository
import io.github.beppe2880.opencodemobile.core.domain.LinkInfoRepository
import io.github.beppe2880.opencodemobile.core.domain.McpRepository
import io.github.beppe2880.opencodemobile.core.domain.MutedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeThemeIds
import io.github.beppe2880.opencodemobile.core.domain.PinnedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.PublicImageLoader
import io.github.beppe2880.opencodemobile.core.domain.RecentMentionRepository
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.RemoteAccessNoticeRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionEventObserver
import io.github.beppe2880.opencodemobile.core.domain.SessionMediaRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionStateRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ShareRepository
import io.github.beppe2880.opencodemobile.core.domain.SourcesVisibilityRepository
import io.github.beppe2880.opencodemobile.core.domain.SpeechToTextRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalFontRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalRepository
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceNoticePreferences
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.UpdateChannel
import io.github.beppe2880.opencodemobile.core.domain.UpdateRepository
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.domain.WhatsNewRepository
import io.github.beppe2880.opencodemobile.core.domain.WifiNetworks
import io.github.beppe2880.opencodemobile.core.domain.WorktreeRepository
import io.github.beppe2880.opencodemobile.core.network.AssistantClient
import io.github.beppe2880.opencodemobile.core.network.AssistantEndpoints
import io.github.beppe2880.opencodemobile.core.network.GitHubReleases
import io.github.beppe2880.opencodemobile.core.network.PublicFileClient
import io.github.beppe2880.opencodemobile.core.network.PublicImageClient
import io.github.beppe2880.opencodemobile.core.network.PublicLinkClient
import io.github.beppe2880.opencodemobile.core.network.SpeechToTextClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module

/** Qualifier of the process-wide [CoroutineScope] that owns shared connections. */
val AppScope = named("AppScope")

/** Qualifiers of the two non-sensitive key-value stores, provided by [platformDataModule]. */
internal val SettingsStore = named("settings")
internal val DraftsStore = named("drafts")

/** Qualifier of the secure store of API keys, for speech-to-text and the settings assistant (EncryptedSharedPreferences / Keychain), never backed up. */
internal val SttKeysStore = named("stt_keys")

/** Qualifier of the absolute path of the media cache folder, inside the platform cache folder. */
internal val MediaCacheDir = named("media_cache_dir")

/** Qualifier of the absolute path of the folder of site icons and link titles, inside the platform cache folder. */
internal val LinkInfoDir = named("link_info_dir")

/** Qualifier of the absolute path of the folder of imported terminal fonts, in the app's private storage. */
internal val TerminalFontsDir = named("terminal_fonts_dir")

/**
 * Platform bindings: `OpenCodeClientFactory`, `ServerStore`, `CacheDatabaseHolder`, `AppVisibility`, `ScreenState`, `LockNetworks`, `LocalNetworks`,
 * `ServerDiscovery`, `NetworkMonitor`, `ShareStore`, `VoiceRecorder`, the [SettingsStore] /
 * [DraftsStore] / [SttKeysStore] [Settings] and the [MediaCacheDir] and [TerminalFontsDir] paths.
 */
internal expect val platformDataModule: Module

val dataModule = module {
    includes(platformDataModule)
    single(AppScope) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single {
        val projection = get<SessionProjection>()
        OpenCodeClients(get(), get(), onReplaced = projection::connectionChanged)
    }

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
    single<SessionStore> {
        val database = get<CacheDatabaseHolder>()
        RoomSessionStore({ database.get().sessions() })
    }
    // The shared session state: one projection in memory, written to the store a little after it changes.
    single { SessionWriter(get(), get(AppScope)) }
    single {
        val writer = get<SessionWriter>()
        // The saved servers are asked when a server is touched, not now: their repository is told of this state.
        val servers by lazy { get<ServerRepository>() }
        val saved = { id: String -> !servers.loaded.value || servers.servers.value.any { it.id == id } }
        SessionProjection(writes = writer, isSaved = saved).also { writer.snapshots = it }
    }
    single { SingleFlight(get(AppScope)) }
    single {
        SharedSessionState(
            projection = get(),
            reads = RemoteSessionReads(get(), get()),
            servers = get(),
            visible = get<AppVisibility>().isVisible,
            scope = get(AppScope),
            writer = get(),
        ).also { it.start() }
    } bind SessionStateRepository::class

    single {
        val messages = get<MessageCache>()
        val openTranscript = get<OpenTranscript>()
        val lists = get<ListCache>()
        val folders = get<FolderListingCache>()
        val projection = get<SessionProjection>()
        val writer = get<SessionWriter>()
        val drafts = get<Settings>(DraftsStore)
        val settings = get<Settings>(SettingsStore)
        StoredServerRepository(
            store = get(),
            factory = get(),
            scope = get(AppScope),
            localNetworks = getOrNull() ?: LocalNetworks.Unknown,
            // Calls still running with the dropped password are cut, not left to finish on a stale port.
            onLeaseDropped = { serverId -> get<OpenCodeClients>().forget(serverId) },
            onRemoved = { serverId ->
                messages.clearServer(serverId)
                openTranscript.forgetServer(serverId)
                lists.clearServer(serverId)
                folders.clearServer(serverId)
                // Memory first: an answer still on its way for this server then commits and stores nothing.
                projection.forgetServer(serverId)
                writer.clearServer(serverId)
                get<OpenCodeClients>().forget(serverId)
                withContext(Dispatchers.IO) {
                    PreferencesDraftRepository.clearServer(drafts, serverId)
                    PreferencesRecentModelRepository.clearServer(settings, serverId)
                    PreferencesRecentMentionRepository.clearServer(settings, serverId)
                    PreferencesFolderPreferences.clearServer(settings, serverId)
                    PreferencesPinnedSessionRepository.clearServer(settings, serverId)
                    PreferencesMutedSessionRepository.clearServer(settings, serverId)
                    PreferencesUnreadSessionRepository.clearServer(settings, serverId)
                    PreferencesSourcesVisibilityRepository.clearServer(settings, serverId)
                }
            },
        )
    } binds arrayOf(ServerRepository::class, ServerRoutes::class)
    single<ConnectedServersRepository> { PreferencesConnectedServers(get(SettingsStore), get(), get(), get(AppScope)) }
    single<EventRepository> {
        val connected = get<ConnectedServersRepository>()
        // The app's modules may bind an observer; the data layer works without one.
        SseEventRepository(
            get(), get(), get(), get(), get(AppScope),
            lists = get(), routes = get(), observer = getOrNull() ?: SessionEventObserver.None, projection = get(),
            limit = connected.limit, recent = connected.recent,
        )
    }
    single {
        RemoteSessionRepository(
            get(), get(), getOrNull() ?: SessionEventObserver.None,
            store = get(), projection = get(), flights = get(), writer = get(),
        )
    } bind SessionRepository::class
    single<WorktreeRepository> { RemoteWorktreeRepository(get(), get()) }
    single { OpenTranscript() }
    single { RemoteChatRepository(get(), get(), get(), open = get(), projection = get(), flights = get()) } bind ChatRepository::class
    single<CatalogRepository> { RemoteCatalogRepository(get(), saved = get()) }
    single<TerminalRepository> { RemoteTerminalRepository(get(), network = get()) }
    single<TerminalFontRepository> { StoredTerminalFonts(Path(get<String>(TerminalFontsDir)), get(SettingsStore)) }
    single<NerdFontsRepository> {
        val files = PublicFileClient()
        DownloadedNerdFonts(Path(get<String>(TerminalFontsDir), DownloadedNerdFonts.DIRECTORY), get(SettingsStore), get(AppScope)) { url ->
            files.download(url, maxBytes = NerdFontsRepository.DOWNLOAD_BYTES.toLong())
        }
    }
    single<FolderListingCache> {
        val database = get<CacheDatabaseHolder>()
        RoomFolderListingCache({ database.get().folders() })
    }
    single<FileRepository> { RemoteFileRepository(get(), get(), get()) }
    single<SessionMediaRepository> { RemoteSessionMediaRepository(get(), get(), get()) }
    single<McpRepository> { RemoteMcpRepository(get()) }
    single { BrowserOAuth(get(), get(SettingsStore), get<AppVisibility>().isVisible) }
    single<GitHubRepository> { RemoteGitHubRepository(get()) }
    single<GitHubNoticePreferences> { StoredGitHubNoticePreferences(get(SettingsStore)) }
    single<IntegrationRepository> { RemoteIntegrationRepository(get(), get(), get()) }
    single<VcsRepository> { RemoteVcsRepository(get()) }
    // The theme catalog is in core:ui; the app's modules provide it.
    single<SettingsRepository> {
        val prefs = get<Settings>(SettingsStore)
        removeAssistantKeys(get(SttKeysStore), prefs)
        PreferencesSettingsRepository(prefs, get<OpenCodeThemeIds>())
    }
    single<DraftRepository> { PreferencesDraftRepository(get(DraftsStore), get()) }
    single<RecentModelRepository> { PreferencesRecentModelRepository(get(SettingsStore), get()) }
    single<RecentMentionRepository> { PreferencesRecentMentionRepository(get(SettingsStore)) }
    single<FolderPreferences> { PreferencesFolderPreferences(get(SettingsStore)) }
    single<PinnedSessionRepository> { PreferencesPinnedSessionRepository(get(SettingsStore), get()) }
    single<MutedSessionRepository> { PreferencesMutedSessionRepository(get(SettingsStore), get(), get(AppScope)) }
    single<SourcesVisibilityRepository> { PreferencesSourcesVisibilityRepository(get(SettingsStore), get(), get(AppScope)) }
    single<LinkInfoRepository> {
        val settings = get<SettingsRepository>()
        val servers = get<ServerRepository>()
        val dataSaver = get<DataSaver>()
        PublicLinkInfoRepository(
            directory = Path(get<String>(LinkInfoDir)),
            get = PublicLinkClient()::get,
            allowed = { settings.settings.value.siteIcons && servers.loaded.value && !dataSaver.isOn() },
            ownServers = { servers.servers.value.flatMap { listOf(it.baseUrl) + it.addresses + it.networkRoutes.values } },
            scope = get(AppScope),
        )
    }
    single<UnreadSessionRepository> { PreferencesUnreadSessionRepository(get(SettingsStore), get()) }
    single<ShareRepository> { StoredShareRepository(get(), get(AppScope)) }
    single<SpeechToTextRepository> { CloudSpeechToTextRepository(get(SttKeysStore), get(), SpeechToTextClient(), ::appLanguage) }
    // Debug builds may bind a stand-in of the providers (tools/fake-ai-providers).
    single<AssistantRepository> {
        KeyedAssistantRepository(
            keys = get(SttKeysStore),
            prefs = get(SettingsStore),
            client = AssistantClient(getOrNull<AssistantEndpoints>() ?: AssistantEndpoints.Official),
            dictation = get<SpeechToTextRepository>().savedKeys,
            scope = get(AppScope),
        )
    }
    single<UpdateRepository> {
        val releases = GitHubReleases()
        val settings = get<SettingsRepository>()
        GitHubUpdateRepository(
            fetchReleases = { channel ->
                when (channel) {
                    UpdateChannel.Stable -> releases.recent()
                    UpdateChannel.Nightly -> releases.nightly()
                }
            },
            prefs = get(SettingsStore),
            intervalMs = { settings.settings.value.updateCheckHours * 60L * 60 * 1000 },
        )
    }
    single<WhatsNewRepository> {
        val releases = GitHubReleases()
        GitHubWhatsNewRepository(releases::history, get(SettingsStore))
    }
    single<PublicImageLoader> { PublicImageClient() }
    single<GitHubStarRepository> { PreferencesGitHubStarRepository(get(SettingsStore)) }
    single<RemoteAccessNoticeRepository> { PreferencesRemoteAccessNoticeRepository(get(SettingsStore), get()) }
    single<ThisDeviceNoticePreferences> { StoredThisDeviceNoticePreferences(get(SettingsStore)) }
    single<WifiNetworks> { get<LockNetworks>() }
    single<AppLock> {
        val trust = LockTrust(get(), get(), get(), get())
        // The screen apart: some phones only pause the app when the screen turns off.
        VisibilityAppLock(get(), get<AppVisibility>().isVisible, get<ScreenState>().on, get(AppScope), trusted = trust::trusted)
    }
}
