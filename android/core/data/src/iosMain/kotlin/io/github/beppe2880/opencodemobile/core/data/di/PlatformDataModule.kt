package io.github.beppe2880.opencodemobile.core.data.di

import com.russhwolf.settings.KeychainSettings
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.data.cache.FileMediaCache
import io.github.beppe2880.opencodemobile.core.data.cache.cacheDatabase
import io.github.beppe2880.opencodemobile.core.data.events.AppVisibility
import io.github.beppe2880.opencodemobile.core.data.events.ApplicationStateVisibility
import io.github.beppe2880.opencodemobile.core.data.events.DataSaver
import io.github.beppe2880.opencodemobile.core.data.events.LowDataModeSaver
import io.github.beppe2880.opencodemobile.core.data.events.NetworkMonitor
import io.github.beppe2880.opencodemobile.core.data.events.PathNetworkMonitor
import io.github.beppe2880.opencodemobile.core.data.integration.OAuthPlatform
import io.github.beppe2880.opencodemobile.core.data.integration.UnsupportedOAuthPlatform
import io.github.beppe2880.opencodemobile.core.data.lock.AlwaysOnScreenState
import io.github.beppe2880.opencodemobile.core.data.lock.InterfaceLockNetworks
import io.github.beppe2880.opencodemobile.core.data.lock.LockNetworks
import io.github.beppe2880.opencodemobile.core.data.lock.ScreenState
import io.github.beppe2880.opencodemobile.core.data.server.InterfaceServerDiscovery
import io.github.beppe2880.opencodemobile.core.data.server.KeychainServerStore
import io.github.beppe2880.opencodemobile.core.data.server.LocalNetworks
import io.github.beppe2880.opencodemobile.core.data.server.ServerStore
import io.github.beppe2880.opencodemobile.core.data.share.MemoryShareStore
import io.github.beppe2880.opencodemobile.core.data.share.ShareStore
import io.github.beppe2880.opencodemobile.core.data.stt.AvVoiceRecorder
import io.github.beppe2880.opencodemobile.core.data.terminal.StoredTerminalFonts
import io.github.beppe2880.opencodemobile.core.domain.ServerDiscovery
import io.github.beppe2880.opencodemobile.core.domain.VoiceRecorder
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClientFactory
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import kotlin.experimental.ExperimentalNativeApi

@OptIn(ExperimentalNativeApi::class)
internal actual val platformDataModule: Module = module {
    single<OAuthPlatform> { UnsupportedOAuthPlatform() }
    single { OpenCodeClientFactory(debugLogging = Platform.isDebugBinary) }
    single<ServerStore> { KeychainServerStore() }
    single<AppVisibility> { ApplicationStateVisibility() }
    single<ScreenState> { AlwaysOnScreenState() }
    single { cacheDatabase() }
    // In Caches, like the transcripts: the system may purge it, and images are fetched again.
    single(MediaCacheDir) {
        val caches = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String
        "$caches/${FileMediaCache.DIRECTORY}"
    }
    single(LinkInfoDir) {
        val caches = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String
        "$caches/links"
    }
    single<DataSaver> { LowDataModeSaver() }
    // Application Support: kept until the app is deleted, unlike Caches.
    single(TerminalFontsDir) {
        val support = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String
        "$support/${StoredTerminalFonts.DIRECTORY}"
    }
    single<LockNetworks> { InterfaceLockNetworks() }
    single { InterfaceServerDiscovery() } binds arrayOf(ServerDiscovery::class, LocalNetworks::class)
    single<NetworkMonitor> { PathNetworkMonitor() }
    single<Settings>(SettingsStore) { NSUserDefaultsSettings(NSUserDefaults(suiteName = "settings")) }
    // Nothing can be shared to the iOS app yet (no share extension).
    single<ShareStore> { MemoryShareStore() }
    single<Settings>(DraftsStore) { NSUserDefaultsSettings(NSUserDefaults(suiteName = "drafts")) }
    // Speech-to-text API keys, in this app's Keychain like the server passwords.
    single<Settings>(SttKeysStore) { KeychainSettings(service = "io.github.beppe2880.opencodemobile.stt") }
    single<VoiceRecorder> { AvVoiceRecorder() }
}
