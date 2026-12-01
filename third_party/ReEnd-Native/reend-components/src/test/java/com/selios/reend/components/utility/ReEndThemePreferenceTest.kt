package com.selios.reend.components.utility

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndThemePreferenceTest {

    @Test
    fun resolve_readsSavedLightAndDark() {
        assertTrue(resolveReEndThemeIsLight("light", defaultIsLight = false))
        assertFalse(resolveReEndThemeIsLight("dark", defaultIsLight = true))
    }

    @Test
    fun resolve_usesDefaultWhenMissingOrUnknown() {
        assertTrue(resolveReEndThemeIsLight(null, defaultIsLight = true))
        assertFalse(resolveReEndThemeIsLight(null, defaultIsLight = false))
        assertTrue(resolveReEndThemeIsLight("sepia", defaultIsLight = true))
    }

    @Test
    fun storageValue_matchesWebLocalStorage() {
        assertEquals("light", reEndThemeStorageValue(true))
        assertEquals("dark", reEndThemeStorageValue(false))
    }

    @Test
    fun preference_persistsOnlyWhenStoreProvided() {
        val fake = FakeStore()
        val persisted = ReEndThemePreference(
            initialIsLight = false,
            store = fake,
            storageKey = "ef-theme",
        )
        assertTrue(persisted.isPersisted)
        persisted.toggle()
        assertTrue(persisted.isLight)
        assertEquals("light", fake.values["ef-theme"])

        persisted.setIsLight(false)
        assertEquals("dark", fake.values["ef-theme"])

        val inMemory = ReEndThemePreference(
            initialIsLight = true,
            store = null,
            storageKey = "ef-theme",
        )
        assertFalse(inMemory.isPersisted)
        inMemory.toggle()
        assertFalse(inMemory.isLight)
    }

    private class FakeStore : ReEndThemePreferenceStore {
        val values = mutableMapOf<String, String>()
        override fun read(key: String): String? = values[key]
        override fun write(key: String, value: String) {
            values[key] = value
        }
    }
}
