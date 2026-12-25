package io.github.beppe2880.opencodemobile.feature.settings.customize

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.VoiceEngine
import io.github.beppe2880.opencodemobile.core.domain.reset
import io.github.beppe2880.opencodemobile.core.domain.withTextScale
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeveloperModeTest {

    private val developer = AppSettings(developerMode = true)

    private fun listed(area: SettingsArea, settings: AppSettings) =
        visibleGroups(area, settings, notificationsOn = true, ScreenCapabilities.Foldable).flatMap { it.options }

    @Test
    fun developerModeStartsOffAndSurvivesAReset() {
        assertFalse(AppSettings().developerMode)
        assertTrue(AppSettings(developerMode = true, showCost = false).reset().developerMode)
    }

    /** The lists approved in the issue (#507). */
    @Test
    fun theEssentialsOfEachCategory() {
        val essentials = SettingsArea.entries.associateWith { area -> area.options.filter { it.essential } }
        assertEquals(
            listOf(SettingOption.Theme, SettingOption.OpenCodeTheme, SettingOption.TextSize, SettingOption.Language),
            essentials[SettingsArea.Appearance],
        )
        assertEquals(
            listOf(
                SettingOption.ShowReasoning,
                SettingOption.ReplySources,
                SettingOption.GitHubOnlySources,
                SettingOption.SourcesOfferTime,
                SettingOption.SiteIcons,
                SettingOption.SwipeChats,
            ),
            essentials[SettingsArea.Chat],
        )
        assertEquals(
            listOf(SettingOption.FollowRunning, SettingOption.LiveThinking, SettingOption.LiveEdits, SettingOption.LiveReads),
            essentials[SettingsArea.LiveActivity],
        )
        assertEquals(listOf(SettingOption.ComposerReading, SettingOption.NewChatModel), essentials[SettingsArea.Composer])
        assertEquals(listOf(SettingOption.RunningInList, SettingOption.ProjectCards, SettingOption.ProjectIcons), essentials[SettingsArea.Sessions])
        assertEquals(listOf(SettingOption.SplitView), essentials[SettingsArea.LargeScreens])
        assertEquals(listOf(SettingOption.ShareMenu), essentials[SettingsArea.Sharing])
        assertEquals(listOf(SettingOption.UpdateNotice), essentials[SettingsArea.Updates])
        // Shown whole.
        listOf(SettingsArea.VoiceInput, SettingsArea.Terminal, SettingsArea.Notifications, SettingsArea.Security).forEach {
            assertEquals(it.options, essentials[it], "$it")
        }
    }

    @Test
    fun onlyTheOptionsDeveloperModeAddsAreMarked() {
        val on = AppSettings(developerMode = true)
        assertTrue(SettingOption.ShowCost.addedByDeveloperMode(on))
        assertFalse(SettingOption.ShowReasoning.addedByDeveloperMode(on))
        assertTrue(SettingOption.entries.none { it.addedByDeveloperMode(AppSettings()) })
    }

    @Test
    fun anEssentialOptionNeverNeedsAHiddenOne() {
        ESSENTIAL_OPTIONS.forEach { option -> option.parent?.let { assertTrue(it.essential, "$option needs $it") } }
    }

    @Test
    fun pagesListTheAdvancedOptionsOnlyInDeveloperMode() {
        SettingsArea.entries.forEach { area ->
            assertTrue(listed(area, AppSettings()).all { it.essential }, "$area")
            assertTrue(listed(area, developer).containsAll(listed(area, AppSettings())), "$area")
        }
        assertTrue(SettingOption.FullScreenOnScroll in listed(SettingsArea.Composer, developer))
        assertTrue(SettingOption.ShowCost in listed(SettingsArea.Chat, developer))
    }

    @Test
    fun developerModeOpensTheAdvancedOptionsInTheirGroups() {
        val groups = advancedGroups(SettingsArea.Chat, AppSettings(), notificationsOn = true, ScreenCapabilities.Phone)
        assertTrue(groups.size > 1)
        assertEquals(listOf(listOf(SettingOption.SelectionMenu)), groups.map { it.options }.filter { SettingOption.SelectionMenu in it })
        val essentials = essentialGroups(SettingsArea.Chat, developer, notificationsOn = true, ScreenCapabilities.Phone).flatMap { it.options }
        assertTrue(essentials.all { it.essential })
        assertEquals(listed(SettingsArea.Chat, AppSettings()), essentials)
    }

    /** What the end of each page counts while Developer mode is off. */
    @Test
    fun aSectionCountsTheOptionsItWouldReveal() {
        SettingsArea.entries.forEach { area ->
            val advanced = advancedOptions(area, AppSettings(), notificationsOn = true, ScreenCapabilities.Foldable)
            assertEquals(listed(area, developer) - listed(area, AppSettings()).toSet(), advanced, "$area")
            // The same with it on, where it can be turned off.
            assertEquals(advanced, advancedOptions(area, developer, notificationsOn = true, ScreenCapabilities.Foldable), "$area")
        }
        listOf(SettingsArea.Servers, SettingsArea.VoiceInput, SettingsArea.Terminal, SettingsArea.Security, SettingsArea.About).forEach {
            assertTrue(advancedOptions(it, AppSettings(), notificationsOn = true, ScreenCapabilities.Phone).isEmpty(), "$it")
        }
    }

    @Test
    fun noCategoryIsLeftEmpty() {
        SettingsArea.entries.filter { it.options.isNotEmpty() }.forEach { area ->
            assertTrue(area.options.any { it.essential }, "$area")
            assertTrue(listedParts(area, AppSettings()).isNotEmpty(), "$area")
            assertEquals(SettingsPart.of(area), listedParts(area, developer))
        }
        assertFalse(SettingsPart.Header in listedParts(SettingsArea.Chat, AppSettings()))
    }

    @Test
    fun changedOptionsAreCountedOnlyWhereTheyWork() {
        val phone = ScreenCapabilities.Phone
        assertTrue(changedAdvancedOptions(AppSettings(), phone).isEmpty())
        // Essential options are in sight: they do not count.
        assertTrue(changedAdvancedOptions(AppSettings(showReasoning = false, voiceEngine = VoiceEngine.Cloud), phone).isEmpty())
        assertEquals(listOf(SettingOption.ShowCost), changedAdvancedOptions(AppSettings(showCost = false), phone))
        // Nothing to say about the list beside the chat on a phone, or about the wait of buttons that do not hide.
        assertTrue(changedAdvancedOptions(AppSettings(listSwipe = false, chatPromptHideIdleMs = 2_000), phone).isEmpty())
        assertEquals(listOf(SettingOption.ListSwipe), changedAdvancedOptions(AppSettings(listSwipe = false), ScreenCapabilities.Foldable))
    }

    @Test
    fun textSizesCountOnlyWhenTheQuickSizeCannotShowThem() {
        val phone = ScreenCapabilities.Phone
        assertTrue(changedAdvancedOptions(AppSettings().withTextScale(1.15f), phone).isEmpty())
        assertEquals(
            listOf(SettingOption.TextSize),
            changedOptions(SettingsArea.Appearance, AppSettings().withTextScale(1.15f), phone),
        )
        val mixed = AppSettings(codeTextScale = 0.8f, terminalFont = MonoFont.System)
        assertEquals(listOf(SettingOption.CodeTextSize, SettingOption.TerminalFont), changedAdvancedOptions(mixed, phone))
        assertEquals(AppSettings(), SettingsArea.Appearance.options.fold(mixed, AppSettings::withDefault))
        // The same size for all, but between two quick choices.
        assertEquals(4, changedAdvancedOptions(AppSettings().withTextScale(0.95f), phone).size)
    }

    @Test
    fun aCategoryGoesBackToItsDefaultsAlone() {
        val changed = AppSettings(showCost = false, showReasoning = false, agentColorOutline = false)
        assertEquals(
            setOf(SettingOption.ShowCost, SettingOption.ShowReasoning),
            changedOptions(SettingsArea.Chat, changed, ScreenCapabilities.Phone).toSet(),
        )
        assertEquals(AppSettings(agentColorOutline = false), SettingsArea.Chat.options.fold(changed, AppSettings::withDefault))
    }
}
