package com.selios.reend.components.utility

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Clave por defecto, equivalente a `storageKey = "ef-theme"` del ThemeSwitcher web. */
const val REEND_THEME_STORAGE_KEY: String = "ef-theme"

/** Nombre del archivo de SharedPreferences usado por [ReEndSharedPreferencesThemeStore]. */
const val REEND_THEME_PREFERENCES_NAME: String = "reend-theme"

internal fun resolveReEndThemeIsLight(saved: String?, defaultIsLight: Boolean): Boolean =
    when (saved) {
        "light" -> true
        "dark" -> false
        else -> defaultIsLight
    }

internal fun reEndThemeStorageValue(isLight: Boolean): String = if (isLight) "light" else "dark"

/** Abstracción mínima de persistencia, sustituible en tests o por otra implementación. */
interface ReEndThemePreferenceStore {
    fun read(key: String): String?
    fun write(key: String, value: String)
}

/** Persistencia con [SharedPreferences] (equivalente nativo de `localStorage`). */
class ReEndSharedPreferencesThemeStore(
    private val preferences: SharedPreferences,
) : ReEndThemePreferenceStore {

    constructor(
        context: Context,
        preferencesName: String = REEND_THEME_PREFERENCES_NAME,
    ) : this(context.applicationContext.getSharedPreferences(preferencesName, Context.MODE_PRIVATE))

    override fun read(key: String): String? =
        runCatching { preferences.getString(key, null) }.getOrNull()

    override fun write(key: String, value: String) {
        preferences.edit().putString(key, value).apply()
    }
}

/**
 * Preferencia de tema opcionalmente persistida.
 *
 * Es un estado estable de Compose: [isLight] se puede leer directamente y
 * [setIsLight]/[toggle] actualizan el estado y, si [isPersisted], SharedPreferences.
 */
@Stable
class ReEndThemePreference internal constructor(
    initialIsLight: Boolean,
    private val store: ReEndThemePreferenceStore?,
    private val storageKey: String,
) {
    var isLight by mutableStateOf(initialIsLight)
        private set

    /** `true` si los cambios se escriben en un almacén persistente. */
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
 * Recuerda la preferencia de tema y, opcionalmente, la persiste en SharedPreferences.
 *
 * Reemplaza el estado controlado del `ThemeSwitcher` web:
 * ```kotlin
 * val theme = rememberReEndThemePreference()
 * ReEndTheme(darkTheme = !theme.isLight) {
 *     ReEndThemeSwitcher(preference = theme)
 * }
 * ```
 *
 * @param storageKey clave de persistencia (`ef-theme` por defecto).
 * @param defaultIsLight valor cuando no hay preferencia guardada.
 * @param persist `false` desactiva la escritura/lectura y deja el estado en memoria.
 * @param store almacén alternativo; si es `null` y [persist] es `true` se usa SharedPreferences.
 */
@Composable
fun rememberReEndThemePreference(
    storageKey: String = REEND_THEME_STORAGE_KEY,
    defaultIsLight: Boolean = false,
    persist: Boolean = true,
    store: ReEndThemePreferenceStore? = null,
): ReEndThemePreference {
    val context = LocalContext.current
    val resolvedStore = remember(persist, store, context) {
        when {
            !persist -> null
            store != null -> store
            else -> ReEndSharedPreferencesThemeStore(context)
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
