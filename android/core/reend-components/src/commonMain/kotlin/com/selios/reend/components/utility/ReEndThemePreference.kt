package com.selios.reend.components.utility

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Default key, equivalent to the web ThemeSwitcher's `storageKey = "ef-theme"`. */
const val REEND_THEME_STORAGE_KEY: String = "ef-theme"

internal fun resolveReEndThemeIsLight(saved: String?, defaultIsLight: Boolean): Boolean =
    when (saved) {
        "light" -> true
        "dark" -> false
        else -> defaultIsLight
    }

internal fun reEndThemeStorageValue(isLight: Boolean): String = if (isLight) "light" else "dark"

/** Minimal persistence abstraction, replaceable in tests or by another implementation. */
interface ReEndThemePreferenceStore {
    fun read(key: String): String?
    fun write(key: String, value: String)
}

/** In-memory store used by the multiplatform library; the host app owns durable settings. */
class ReEndInMemoryThemeStore : ReEndThemePreferenceStore {
    private val values = mutableMapOf<String, String>()
    override fun read(key: String): String? = values[key]
    override fun write(key: String, value: String) { values[key] = value }
}

/**
 * Optional, persisted theme preference. It is a stable Compose state: [isLight] can be
 * read directly and [setIsLight]/[toggle] update it.
 */
@Stable
class ReEndThemePreference internal constructor(
    initialIsLight: Boolean,
    private val store: ReEndThemePreferenceStore?,
    private val storageKey: String,
) {
    var isLight by mutableStateOf(initialIsLight)
        private set

    /** `true` if changes are written to a persistent store. */
    val isPersisted: Boolean get() = store != null

    fun setIsLight(isLight: Boolean) {
        if (this.isLight == isLight) return
        this.isLight = isLight
        store?.write(storageKey, reEndThemeStorageValue(isLight))
    }

    fun toggle() {
        setIsLight(!isLight)
    }
}

/**
 * Remembers the theme preference. With [persist] enabled and no [store], an in-memory
 * store is used; the app can pass its own settings store.
 */
@Composable
fun rememberReEndThemePreference(
    storageKey: String = REEND_THEME_STORAGE_KEY,
    defaultIsLight: Boolean = false,
    persist: Boolean = true,
    store: ReEndThemePreferenceStore? = null,
): ReEndThemePreference {
    val resolvedStore = remember(persist, store) {
        when {
            !persist -> null
            store != null -> store
            else -> ReEndInMemoryThemeStore()
        }
    }
    return remember(storageKey, resolvedStore, defaultIsLight) {
        ReEndThemePreference(
            initialIsLight = resolveReEndThemeIsLight(
                saved = resolvedStore?.read(storageKey),
                defaultIsLight = defaultIsLight,
            ),
            store = resolvedStore,
            storageKey = storageKey,
        )
    }
}
