package io.github.beppe2880.opencodemobile.feature.settings.assistant

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AppTextAction
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction
import io.github.beppe2880.opencodemobile.core.domain.SttProvider
import io.github.beppe2880.opencodemobile.core.domain.VoiceEngine
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.feature.settings.customize.APP_LOCK_OPTIONS
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.customize.UNLISTED_FIELDS
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

class SettingAccessTest {

    private val fields = AppSettings::class.java.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }

    private fun changedFields(a: AppSettings, b: AppSettings) = fields.filter { it.get(a) != it.get(b) }.map { it.name }.toSet()

    private fun SettingAccess.Editable.ids(): List<String> = when (val v = values) {
        is SettingValues.OneOf -> v.ids
        is SettingValues.Range -> (v.min..v.max step v.step).map { it.toString() } + v.extra
        is SettingValues.Several -> listOf(NONE, v.ids.first(), v.ids.take(2).joinToString(","), v.ids.reversed().joinToString(","))
    }

    /** A new AppSettings property fails here (and in SettingsCoverageTest) until the assistant offers or excludes it. */
    @Test
    fun `every setting is offered or excluded on purpose`() {
        val offered = SettingOption.entries.filter { it.editable != null }.flatMap { it.fields }.toSet()
        val excluded = SettingOption.entries.filter { it.editable == null }.flatMap { it.fields }.toSet()
        assertEquals(fields.map { it.name }.toSet() - UNLISTED_FIELDS, offered + excluded)
        assertEquals(emptySet<String>(), offered intersect excluded)
        assertEquals(
            setOf(
                "voiceEngine", "sttProvider", "sttBaseUrl", "sttModels", "terminalKeys", "notifications",
                "appLock", "appLockOnLeave", "appLockAfterMinutes", "appLockOnScreenOff", "appLockScreenOffMinutes",
                "appLockTrustedWifi", "appLockTrustLocalServer",
            ),
            excluded,
        )
    }

    @Test
    fun `security, credentials and permissions are excluded`() {
        fun excluded(why: Exclusion) = SettingOption.entries.filter { (it.access as? SettingAccess.Excluded)?.why == why }.toSet()
        assertEquals(APP_LOCK_OPTIONS.toSet(), excluded(Exclusion.Security))
        assertEquals(
            setOf(SettingOption.VoiceMode, SettingOption.VoiceProvider, SettingOption.VoiceModel, SettingOption.VoiceKey),
            excluded(Exclusion.Credentials),
        )
        assertEquals(setOf(SettingOption.Notifications, SettingOption.Language), excluded(Exclusion.System))
    }

    @Test
    fun `each value is written, read back and changes only the fields of its option`() {
        SettingOption.entries.forEach { option ->
            val access = option.editable ?: return@forEach
            val touched = mutableSetOf<String>()
            access.ids().forEach { id ->
                val written = access.write(AppSettings(), id)
                assertNotNull("$option $id", written)
                assertEquals("$option", id, access.read(written!!))
                assertTrue("$option $id", access.label(id).isNotEmpty())
                touched += changedFields(AppSettings(), written)
            }
            // The file of an imported font is only ever taken off.
            assertEquals("$option", option.fields.toSet() - "terminalFontFile", touched)
        }
    }

    @Test
    fun `values that are not allowed are refused`() {
        SettingOption.entries.forEach { option ->
            val access = option.editable ?: return@forEach
            listOf("", "nope", "TRUE", "1e9", "-5", "NaN", "null", "100%", "1.0", "999999999999").forEach {
                assertNull("$option $it", access.write(AppSettings(), it))
            }
        }
        assertNull(SettingOption.ChatTextSize.editable!!.write(AppSettings(), "101"))
        assertNull(SettingOption.ChatTextSize.editable!!.write(AppSettings(), "65"))
        assertNull(SettingOption.TextSize.editable!!.write(AppSettings(), "150"))
        assertNull(SettingOption.SessionShortcuts.editable!!.write(AppSettings(), "Pin,Pin"))
        assertNull(SettingOption.TerminalFont.editable!!.write(AppSettings(), CUSTOM))
    }

    /** Values set by hand that no id describes come back too. */
    @Test
    fun `restoring gives back exactly the value before`() {
        val before = secret.copy(listPaneFraction = 0.3712f, chatTextScale = 0.8123f, liveOutputIntervalMs = 1234, chatPromptHideIdleMs = 777)
        SettingOption.entries.forEach { option ->
            val access = option.editable ?: return@forEach
            access.ids().forEach { id ->
                val after = access.write(before, id)!!
                assertEquals("$option $id", before, access.restore(after, before))
            }
        }
    }

    @Test
    fun `secrets and excluded settings are never in the request`() = runTest {
        val texts = mutableListOf<UiText>()
        val catalog = settingsCatalog(secret, everything) { text -> text.toString().also { texts += text } }
        val schema = answerSchema(offeredOptions(secret, everything))
        val sent = assistantInstructions(catalog) + schema

        listOf("SECRET", "192.168", "http", "sk-").forEach { assertFalse(it, it in sent) }
        // Every text field of the settings holds a secret above: a new one has to be added there.
        val textual = fields.filter { f -> f.get(secret).let { it is String || it is Collection<*> || it is Map<*, *> } }.map { it.name }.toSet()
        assertEquals(
            setOf("terminalFontFile", "openCodeTheme", "sttModels", "sttBaseUrl", "terminalKeys", "appLockTrustedWifi", "sessionShortcuts", "selectionMenu"),
            textual,
        )

        val ids = catalog.lines().map { it.substringAfter("\"setting\":\"").substringBefore('"') }
        assertEquals(SettingOption.entries.filter { it.editable != null }.map { it.name }, ids)
        SettingOption.entries.filter { it.editable == null }.forEach {
            assertFalse("$it", "\"needs\":\"${it.name}\"" in catalog)
            assertFalse("$it", "\"${it.name}\"" in schema)
        }
        assertTrue("\"current\":\"custom\"" in catalog.lines().first { "\"TerminalFont\"" in it })
        assertTrue("\"current\":\"custom\"" in catalog.lines().first { "\"SelectionMenu\"" in it })
    }

    private val everything = SettingsDevice(ScreenCapabilities.Foldable, notifications = true, notificationsAllowed = true, updatedByStore = false)

    /** Something private wherever a setting can hold it. */
    private val secret = AppSettings(
        voiceEngine = VoiceEngine.Cloud,
        sttProvider = SttProvider.Custom,
        sttBaseUrl = "http://192.168.1.10:8000/SECRET",
        sttModels = mapOf(SttProvider.Custom to "sk-SECRET-model"),
        terminalFontFile = "SECRET-font",
        terminalKeys = listOf(listOf("SECRET-key")),
        openCodeTheme = "dracula",
        appLock = true,
        appLockTrustedWifi = listOf("SECRET-wifi"),
        selectionMenu = listOf(SelectionAction.Copy, AppTextAction("SECRET.app", "Translate")),
    )
}
