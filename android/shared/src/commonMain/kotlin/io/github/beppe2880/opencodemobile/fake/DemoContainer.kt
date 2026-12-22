package io.github.beppe2880.opencodemobile.fake

import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalFontRepository
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/**
 * The isolated Koin container of the offline demo: sample data plus the app's ViewModels
 * ([appModules]). It lives until [close], never across an exit or a process restart.
 */
class DemoContainer(private val appModules: List<Module>, private val platform: KoinAppDeclaration = {}) {
    private var application: KoinApplication? = null

    /**
     * The demo's container; with [realSettings] (the live demo's edit mode) the settings are the
     * user's own, so what is changed in the demo is kept, while everything else stays sample data.
     */
    fun container(realSettings: SettingsRepository? = null, realFonts: TerminalFontRepository? = null): KoinApplication = application ?: koinApplication {
        platform()
        modules(listOf(fakeDataModule) + appModules)
        if (realSettings != null) modules(module { single<SettingsRepository> { realSettings } })
        // The settings may choose a font the user imported.
        if (realFonts != null) modules(module { single<TerminalFontRepository> { realFonts } })
    }.also { application = it }

    fun close() {
        application?.close()
        application = null
    }
}
