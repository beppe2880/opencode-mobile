package io.github.beppe2880.opencodemobile.core.data.github

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.domain.GitHubNoticePreferences

internal class StoredGitHubNoticePreferences(private val prefs: Settings) : GitHubNoticePreferences {
    override var dismissed: Boolean
        get() = prefs.getBoolean(KEY, false)
        set(value) = prefs.putBoolean(KEY, value)

    private companion object {
        const val KEY = "github_notice_dismissed"
    }
}
