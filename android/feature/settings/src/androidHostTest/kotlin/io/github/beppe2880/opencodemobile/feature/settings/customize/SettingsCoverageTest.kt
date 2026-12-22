package io.github.beppe2880.opencodemobile.feature.settings.customize

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Modifier

class SettingsCoverageTest {

    /** A new [AppSettings] property fails here until an option (and so a preview part) changes it. */
    @Test
    fun `every setting can be changed from a preview`() {
        val properties = AppSettings::class.java.declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) }
            .map { it.name }
            .toSet()
        val covered = SettingOption.entries.flatMap { it.fields }.toSet()
        assertEquals(emptySet<String>(), properties - covered - UNLISTED_FIELDS)
        // No option names a property that does not exist.
        assertEquals(emptySet<String>(), covered + UNLISTED_FIELDS - properties)
    }

    /** Going back to the default touches the fields of the option, all of them and no other. */
    @Test
    fun `the default of an option changes exactly its fields`() {
        val fields = AppSettings::class.java.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
        SettingOption.entries.forEach { option ->
            // Every field differs from its default, so each one put back shows.
            val changed = AppSettings()
            fields.forEach { it.set(changed, otherThan(it.get(changed), it.type)) }
            val before = fields.associate { it.name to it.get(changed) }
            val after = changed.withDefault(option)
            val touched = fields.filter { it.get(after) != before[it.name] }
            assertEquals("$option", option.fields.toSet(), touched.map { it.name }.toSet())
            assertEquals("$option", touched.map { it.get(AppSettings()) }, touched.map { it.get(after) })
        }
    }

    private fun otherThan(value: Any?, type: Class<*>): Any? = when {
        value is Boolean -> !value
        value is Int -> value + 1
        value is Long -> value + 1
        value is Float -> value + 1f
        value is String -> value + "x"
        value is Enum<*> -> value.javaClass.enumConstants!!.first { it != value }
        value is Map<*, *> -> mapOf("x" to "x")
        value is List<*> -> value + "x"
        value == null && type == java.lang.Float::class.java -> 0.5f
        value == null && type == String::class.java -> "x"
        value == null && type == List::class.java -> listOf("x")
        else -> error("no other value for $type")
    }
}
