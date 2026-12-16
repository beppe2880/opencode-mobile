package io.github.beppe2880.opencodemobile.feature.settings.customize

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.UnfoldedLayout
import io.github.beppe2880.opencodemobile.core.domain.VoiceEngine
import io.github.beppe2880.opencodemobile.core.ui.platform.shareTargetSupported
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingOptionsTest {

    @Test
    fun everyAreaWithOptionsHasPartsAndEveryPartHasOptions() {
        // Servers and about have pages of their own but no options, so no preview.
        SettingsArea.entries.filter { it.options.isNotEmpty() }.forEach { assertTrue(SettingsPart.of(it).isNotEmpty(), "$it has no parts") }
        assertTrue(SettingsPart.of(SettingsArea.Servers).isEmpty() && SettingsPart.of(SettingsArea.About).isEmpty())
        SettingsPart.entries.forEach { assertTrue(it.options.isNotEmpty(), "$it has no options") }
    }

    @Test
    fun everyOptionIsInAPartAndOpensItsFirstOne() {
        assertEquals(SettingOption.entries.toSet(), SettingsPart.entries.flatMap { it.options }.toSet())
        assertEquals(SettingsPart.TextSize, SettingOption.TextSize.part)
        assertEquals(SettingsArea.Appearance, SettingOption.TextSize.area)
        // The OpenCode theme opens at the theme, and the messages it colors offer it too.
        assertEquals(SettingsPart.Theme, SettingOption.OpenCodeTheme.part)
        assertTrue(SettingOption.OpenCodeTheme in SettingsPart.Messages.options)
        assertEquals(SettingsPart.Thoughts, SettingOption.GroupActivity.part)
        assertEquals(SettingsArea.LiveActivity, SettingOption.LiveInterval.area)
        assertEquals(SettingsArea.LargeScreens, SettingOption.BackShowsList.area)
        assertEquals(SettingsPart.SplitView, SettingOption.BackShowsList.part)
        assertEquals(SettingsArea.LargeScreens, SettingsPart.SplitView.area)
        assertTrue(LARGE_SCREEN_OPTIONS.all { it.part == SettingsPart.SplitView && it.area == SettingsArea.LargeScreens })
        assertEquals(SettingsArea.Terminal, SettingOption.TerminalKeys.area)
    }

    @Test
    fun eachPartOffersOnlyItsOwnOptions() {
        assertEquals(listOf(SettingOption.HeaderLine, SettingOption.HeaderStyle, SettingOption.HeaderOpens), SettingsPart.Header.options)
        assertEquals(
            listOf(SettingOption.PermissionsCollapsed, SettingOption.QuestionsCollapsed, SettingOption.RunningChips),
            SettingsPart.PendingCards.options,
        )
        // The running chips sit above the composer like the pending cards, in the chat's category.
        assertEquals(SettingsPart.PendingCards, SettingOption.RunningChips.part)
        assertEquals(SettingsArea.Chat, SettingOption.RunningChips.area)
        assertEquals(
            listOf(SettingOption.AgentOutline, SettingOption.HideKeyboardAfterSend, SettingOption.OpenKeyboardAfterUndo, SettingOption.Dictation),
            SettingsPart.ComposerBox.options,
        )
        assertEquals(SettingsPart.VoiceInput, SettingOption.Dictation.part)
        assertEquals(SettingsPart.VoiceInput, SettingOption.VoiceKey.part)
        assertEquals(listOf(SettingOption.LiveShell, SettingOption.LiveInterval, SettingOption.OutputLines), SettingsPart.LiveShell.options)
        assertEquals(listOf(SettingOption.UpdateNotice, SettingOption.WhatsNewButton), SettingsPart.UpdateNotice.options)
        assertTrue(SettingsPart.Activity.options.containsAll(SettingsPart.Thoughts.options + SettingsPart.Tools.options))
        // The images read by the agent show under the tool rows, grouped or not.
        assertEquals(
            listOf(
                SettingOption.ExpandTools,
                SettingOption.ToolDetails,
                SettingOption.FullCommands,
                SettingOption.ToolMediaSize,
                SettingOption.OutputLines,
                SettingOption.GroupActivity,
            ),
            SettingsPart.Tools.options,
        )
        assertTrue(SettingOption.ToolMediaSize in SettingsPart.Activity.options)
        assertEquals(SettingsPart.Tools, SettingOption.ToolMediaSize.part)
        assertTrue(SettingOption.ToolMediaSize.appliesTo(AppSettings()))
    }

    @Test
    fun attachedImagesAreSetAtTheMessagesTheyShowAbove() {
        assertEquals(listOf("attachedImageSize"), SettingOption.AttachedImageSize.fields)
        assertEquals(SettingsPart.Messages, SettingOption.AttachedImageSize.part)
        assertEquals(SettingsArea.Chat, SettingOption.AttachedImageSize.area)
        assertEquals(null, SettingOption.AttachedImageSize.requires)
        assertTrue(SettingOption.AttachedImageSize.appliesTo(AppSettings()))
        assertTrue(SettingOption.AttachedImageSize.supported)
        assertTrue(SettingOption.AttachedImageSize.searchKeywords.containsAll(listOf("attachment", "image", "photo")))
        // The tool rows do not offer it.
        assertFalse(SettingOption.AttachedImageSize in SettingsPart.Tools.options + SettingsPart.Activity.options)
    }

    @Test
    fun optionsApplyOnlyWhenTheirSwitchIsOn() {
        val defaults = AppSettings()
        // Out of the box every option of this platform has an effect, but the cloud voice ones (phone dictation
        // is the default) and when the app lock asks again (the lock is off).
        val cloudVoice = VOICE_OPTIONS - SettingOption.Dictation - SettingOption.VoiceMode
        val offByDefault = cloudVoice + APP_LOCK_OPTIONS - SettingOption.AppLock
        assertTrue(SettingOption.entries.filter { it.supported && it !in offByDefault }.all { it.appliesTo(defaults) })
        assertTrue(offByDefault.none { it in APP_LOCK_OPTIONS && it.appliesTo(defaults) })
        assertTrue(APP_LOCK_OPTIONS.all { it.appliesTo(AppSettings(appLock = true)) })
        assertTrue(cloudVoice.none { it.appliesTo(defaults) })
        assertTrue(cloudVoice.all { it.appliesTo(AppSettings(voiceEngine = VoiceEngine.Cloud)) })
        assertFalse(SettingOption.VoiceMode.appliesTo(AppSettings(dictation = false)))
        assertFalse(SettingOption.VoiceKey.appliesTo(AppSettings(dictation = false, voiceEngine = VoiceEngine.Cloud)))
        assertFalse(SettingOption.ShareOpens.appliesTo(AppSettings(showInShareMenu = false)))
        assertFalse(SettingOption.HeaderStyle.appliesTo(AppSettings(chatHeaderLine = ChatHeaderLine.Folder)))
        assertTrue(SettingOption.HeaderStyle.appliesTo(defaults))
        assertFalse(SettingOption.LiveThinking.appliesTo(AppSettings(followRunningTools = false)))
        assertFalse(SettingOption.LiveInterval.appliesTo(AppSettings(liveShell = false)))
        assertFalse(SettingOption.BackShowsList.appliesTo(AppSettings(listPaneHandle = false)))
        // The chat list panel has no divider, width or fold and unfold moves; the swipe still opens it.
        val panel = AppSettings(unfoldedLayout = UnfoldedLayout.ListPanel)
        listOf(SettingOption.ListWidth, SettingOption.ListHandle, SettingOption.BackShowsList, SettingOption.UnfoldOpenChat, SettingOption.FoldOpenChat)
            .forEach { assertFalse(it.appliesTo(panel), "$it") }
        assertTrue(SettingOption.ListSwipe.appliesTo(panel) && SettingOption.UnfoldedLayout.appliesTo(panel))
        assertFalse(SettingOption.ListSwipe.appliesTo(AppSettings(splitView = false)))
        assertEquals(SettingOption.UnfoldedLayout, SettingOption.FoldOpenChat.requires)
        assertFalse(SettingOption.NotifyQuestions.appliesTo(defaults, notificationsOn = false))
        assertTrue(SettingOption.NotifyQuestions.appliesTo(defaults, notificationsOn = true))
    }

    @Test
    fun swipeSensitivityShowsOnlyWithTheChatListSwipe() {
        assertEquals(SettingOption.SwipeChats, SettingOption.SwipeSensitivity.requires)
        assertEquals(SettingsPart.SwipeChats, SettingOption.SwipeSensitivity.part)
        assertEquals(SettingsArea.Chat, SettingOption.SwipeSensitivity.area)
        assertTrue(SettingOption.SwipeSensitivity.appliesTo(AppSettings(chatSwipe = ChatSwipe.SessionDrawer)))
        assertFalse(SettingOption.SwipeSensitivity.appliesTo(AppSettings(chatSwipe = ChatSwipe.SwitchChats)))
        assertFalse(SettingOption.SwipeSensitivity.appliesTo(AppSettings(chatSwipe = ChatSwipe.Off)))
        assertTrue(SettingOption.SwipeSensitivity.searchKeywords.containsAll(listOf("swipe", "sensitivity", "gesture")))
    }

    @Test
    fun theFastScrollHandleIsAnOptInChatOptionOfTheMessages() {
        assertFalse(AppSettings().chatFastScroll)
        assertEquals(SettingsArea.Chat, SettingOption.ChatFastScroll.area)
        assertEquals(SettingsPart.Messages, SettingOption.ChatFastScroll.part)
        assertTrue(SettingOption.ChatFastScroll.appliesTo(AppSettings()))
        assertTrue(SettingOption.ChatFastScroll.searchKeywords.containsAll(listOf("scroll", "scrollbar")))
    }

    @Test
    fun sharingHasItsOwnCategoryIsReachedFromItsSheetAndOnlyWhereAppsCanShare() {
        assertEquals(SettingsArea.Sharing, SettingOption.ShareMenu.area)
        assertEquals(SettingsPart.ShareTarget, SettingOption.ShareMenu.part)
        assertTrue(SettingOption.ShareOpens in SettingsPart.NewChat.options)
        assertEquals(SettingOption.ShareMenu, SettingOption.ShareOpens.requires)
        assertEquals(shareTargetSupported, SettingOption.ShareMenu.supported)
        assertEquals(shareTargetSupported, SettingOption.ShareMenu.appliesTo(AppSettings()))
        assertTrue(SettingOption.NewChatModel.supported)
    }

    @Test
    fun dependentOptionsNameTheSwitchThatTurnsThemOn() {
        SettingOption.entries.filter { it.requires != null }.forEach { option ->
            val parent = option.requires!!
            assertTrue(SettingOption.entries.indexOf(parent) < SettingOption.entries.indexOf(option), "$option before $parent")
        }
        assertEquals(SettingOption.LiveShell, SettingOption.LiveInterval.requires)
        assertEquals(SettingOption.FollowRunning, SettingOption.LiveShell.requires)
    }

    @Test
    fun groupingDecidesWhichThinkingAndToolRowsThePreviewShows() {
        val grouped = AppSettings()
        assertTrue(SettingsPart.Activity.shownWith(grouped))
        assertFalse(SettingsPart.Thoughts.shownWith(grouped))
        assertFalse(SettingsPart.Tools.shownWith(grouped))
        val apart = AppSettings(groupActivity = false)
        assertTrue(SettingsPart.Thoughts.shownWith(apart) && SettingsPart.Tools.shownWith(apart))
        assertFalse(SettingsPart.Thoughts.shownWith(apart.copy(showReasoning = false)))
        assertTrue(SettingsPart.entries.filterNot { it in setOf(SettingsPart.Thoughts, SettingsPart.Tools, SettingsPart.Activity) }.all { it.shownWith(apart) })
    }
}
