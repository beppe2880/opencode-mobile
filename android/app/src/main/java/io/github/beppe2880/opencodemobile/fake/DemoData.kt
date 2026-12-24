package io.github.beppe2880.opencodemobile.fake

import android.content.Context
import androidx.lifecycle.ViewModel
import io.github.beppe2880.opencodemobile.appModule
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalFontRepository
import org.koin.android.ext.koin.androidContext
import org.koin.core.KoinApplication

/** Keeps the isolated demo alive across rotation, but never across an exit or process restart. */
class DemoData : ViewModel() {
    private var demo: DemoContainer? = null

    fun container(context: Context, realSettings: SettingsRepository? = null, realFonts: TerminalFontRepository? = null): KoinApplication =
        (demo ?: DemoContainer(listOf(appModule)) { androidContext(context.applicationContext) }.also { demo = it })
            .container(realSettings, realFonts)

    fun close() {
        demo?.close()
        demo = null
    }

    override fun onCleared() = close()
}
