package io.github.beppe2880.opencodemobile.core.data.di

import android.content.Context
import android.content.pm.ApplicationInfo
import android.net.ConnectivityManager
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import io.github.beppe2880.opencodemobile.core.data.cache.FileMediaCache
import io.github.beppe2880.opencodemobile.core.data.cache.cacheDatabase
import io.github.beppe2880.opencodemobile.core.data.events.AppVisibility
import io.github.beppe2880.opencodemobile.core.data.events.ConnectivityNetworkMonitor
import io.github.beppe2880.opencodemobile.core.data.events.DataSaver
import io.github.beppe2880.opencodemobile.core.data.events.MeteredDataSaver
import io.github.beppe2880.opencodemobile.core.data.events.NetworkMonitor
import io.github.beppe2880.opencodemobile.core.data.events.ProcessLifecycleVisibility
import io.github.beppe2880.opencodemobile.core.data.integration.AndroidOAuthPlatform
import io.github.beppe2880.opencodemobile.core.data.integration.OAuthPlatform
import io.github.beppe2880.opencodemobile.core.data.lock.AndroidLockNetworks
import io.github.beppe2880.opencodemobile.core.data.lock.LockNetworks
import io.github.beppe2880.opencodemobile.core.data.lock.PowerScreenState
import io.github.beppe2880.opencodemobile.core.data.lock.ScreenState
import io.github.beppe2880.opencodemobile.core.data.server.EncryptedServerStore
import io.github.beppe2880.opencodemobile.core.data.server.LanServerDiscovery
import io.github.beppe2880.opencodemobile.core.data.server.LocalNetworks
import io.github.beppe2880.opencodemobile.core.data.server.ServerStore
import io.github.beppe2880.opencodemobile.core.data.server.encryptedPreferences
import io.github.beppe2880.opencodemobile.core.data.share.FileShareStore
import io.github.beppe2880.opencodemobile.core.data.share.ShareStore
import io.github.beppe2880.opencodemobile.core.data.stt.AudioRecordVoiceRecorder
import io.github.beppe2880.opencodemobile.core.data.stt.BackgroundRecording
import io.github.beppe2880.opencodemobile.core.data.terminal.StoredTerminalFonts
import io.github.beppe2880.opencodemobile.core.domain.ServerDiscovery
import io.github.beppe2880.opencodemobile.core.domain.VoiceRecorder
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClientFactory
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import java.io.File

internal actual val platformDataModule: Module = module {
    single<OAuthPlatform> { AndroidOAuthPlatform() }
    single {
        val debuggable = androidContext().applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        OpenCodeClientFactory(debugLogging = debuggable)
    }
    single<ServerStore> { EncryptedServerStore(androidContext()) }
    single<AppVisibility> { ProcessLifecycleVisibility() }
    single<ScreenState> { PowerScreenState(androidContext()) }
    single { cacheDatabase(androidContext()) }
    // In the cache folder: "Clear cache" removes the images, not the servers.
    single(MediaCacheDir) { File(androidContext().cacheDir, FileMediaCache.DIRECTORY).absolutePath }
    single(LinkInfoDir) { File(androidContext().cacheDir, "links").absolutePath }
    single<DataSaver> { MeteredDataSaver(androidContext().getSystemService(ConnectivityManager::class.java)) }
    single(TerminalFontsDir) { File(androidContext().noBackupFilesDir, StoredTerminalFonts.DIRECTORY).absolutePath }
    single<LockNetworks> { AndroidLockNetworks(androidContext()) }
    single { LanServerDiscovery(androidContext().getSystemService(ConnectivityManager::class.java)) } binds
        arrayOf(ServerDiscovery::class, LocalNetworks::class)
    single<NetworkMonitor> { ConnectivityNetworkMonitor(androidContext().getSystemService(ConnectivityManager::class.java)) }
    single<Settings>(SettingsStore) { SharedPreferencesSettings(androidContext().getSharedPreferences("settings", Context.MODE_PRIVATE)) }
    // What another app shared, until it is used: private and never backed up.
    single<ShareStore> { FileShareStore(File(androidContext().noBackupFilesDir, "share")) }
    single<Settings>(DraftsStore) { SharedPreferencesSettings(androidContext().getSharedPreferences("drafts", Context.MODE_PRIVATE)) }
    // Speech-to-text API keys: encrypted with a Keystore key like the server passwords, never backed up.
    single<Settings>(SttKeysStore) { SharedPreferencesSettings(encryptedPreferences(androidContext(), "opencode_stt_keys")) }
    // The app binds BackgroundRecording to keep recordings going in the background.
    single<VoiceRecorder> { AudioRecordVoiceRecorder(getOrNull<BackgroundRecording>()) }
}
