package io.github.beppe2880.opencodemobile.core.data.notice

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceNoticePreferences

internal class StoredThisDeviceNoticePreferences(private val prefs: Settings) : ThisDeviceNoticePreferences {
    override var dismissed: Boolean
        get() = prefs.getBoolean(KEY, false)
        set(value) = prefs.putBoolean(KEY, value)

    private companion object {
        const val KEY = "this_device_notice_dismissed"
    }
}
