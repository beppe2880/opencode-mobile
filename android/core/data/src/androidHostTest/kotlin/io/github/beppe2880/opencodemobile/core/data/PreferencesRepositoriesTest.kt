package io.github.beppe2880.opencodemobile.core.data

import com.russhwolf.settings.SharedPreferencesSettings
import io.github.beppe2880.opencodemobile.core.data.catalog.PreferencesFolderPreferences
import io.github.beppe2880.opencodemobile.core.data.catalog.PreferencesRecentMentionRepository
import io.github.beppe2880.opencodemobile.core.data.catalog.PreferencesRecentModelRepository
import io.github.beppe2880.opencodemobile.core.data.draft.PreferencesDraftRepository
import io.github.beppe2880.opencodemobile.core.data.server.StoredServers
import io.github.beppe2880.opencodemobile.core.data.settings.PreferencesSettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AppTextAction
import io.github.beppe2880.opencodemobile.core.domain.AssistantSource
import io.github.beppe2880.opencodemobile.core.domain.AttachedImageSize
import io.github.beppe2880.opencodemobile.core.domain.ChangedFileView
import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderStyle
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.ComposerReading
import io.github.beppe2880.opencodemobile.core.domain.FoldChat
import io.github.beppe2880.opencodemobile.core.domain.ImageQuality
import io.github.beppe2880.opencodemobile.core.domain.MediaFilter
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeThemeIds
import io.github.beppe2880.opencodemobile.core.domain.ProjectListOptions
import io.github.beppe2880.opencodemobile.core.domain.ProjectSort
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.RECENT_FOLDERS
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction
import io.github.beppe2880.opencodemobile.core.domain.SelectionApply
import io.github.beppe2880.opencodemobile.core.domain.SessionDates
import io.github.beppe2880.opencodemobile.core.domain.SessionListView
import io.github.beppe2880.opencodemobile.core.domain.SessionShortcut
import io.github.beppe2880.opencodemobile.core.domain.SettingsStyle
import io.github.beppe2880.opencodemobile.core.domain.ShareOpens
import io.github.beppe2880.opencodemobile.core.domain.SourcesOfferTime
import io.github.beppe2880.opencodemobile.core.domain.SttProvider
import io.github.beppe2880.opencodemobile.core.domain.SwipeSensitivity
import io.github.beppe2880.opencodemobile.core.domain.ThemeMode
import io.github.beppe2880.opencodemobile.core.domain.ToolMediaSize
import io.github.beppe2880.opencodemobile.core.domain.UnfoldChat
import io.github.beppe2880.opencodemobile.core.domain.UnfoldedLayout
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import io.github.beppe2880.opencodemobile.core.domain.UpdateNoticeStyle
import io.github.beppe2880.opencodemobile.core.domain.UsagePeriod
import io.github.beppe2880.opencodemobile.core.domain.VoiceEngine
import io.github.beppe2880.opencodemobile.core.domain.VoiceRecordingStyle
import io.github.beppe2880.opencodemobile.core.domain.projectListOptions
import io.github.beppe2880.opencodemobile.core.domain.sttModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferencesRepositoriesTest {

    /** The themes this test pretends to ship. */
    private val knownThemes = OpenCodeThemeIds { it in setOf("opencode", "dracula", "tokyonight") }

    @Test
    fun `session shortcuts preserve priority and distinguish empty from missing`() = runBlocking {
        val prefs = SharedPreferencesSettings(InMemoryPreferences())
        fun repository() = PreferencesSettingsRepository(prefs)
        assertEquals(SessionShortcut.defaults, repository().settings.value.sessionShortcuts)

        val shortcuts = listOf(SessionShortcut.Delete, SessionShortcut.Rename, SessionShortcut.Pin)
        repository().update { it.copy(sessionShortcuts = shortcuts) }
        assertEquals(shortcuts, repository().settings.value.sessionShortcuts)

        prefs.putString("session_shortcuts", "Delete,Unknown,Rename,Delete,Pin")
        assertEquals(shortcuts, repository().settings.value.sessionShortcuts)

        repository().update { it.copy(sessionShortcuts = emptyList()) }
        assertEquals(emptyList<SessionShortcut>(), repository().settings.value.sessionShortcuts)
    }

    @Test
    fun `the selection menu keeps its order and the apps named in it`() = runBlocking {
        val prefs = SharedPreferencesSettings(InMemoryPreferences())
        fun repository() = PreferencesSettingsRepository(prefs)
        assertEquals(SelectionAction.defaults, repository().settings.value.selectionMenu)
        listOf(listOf(SelectionAction.Speak, AppTextAction("com.translate", ".Tap"), SelectionAction.Copy), emptyList()).forEach { menu ->
            repository().update { it.copy(selectionMenu = menu) }
            assertEquals(menu, repository().settings.value.selectionMenu)
        }
    }

    @Test
    fun `voice input settings keep system dictation until changed and drop unknown values`() = runBlocking {
        // An install from before cloud voice input has only the switch.
        val old = InMemoryPreferences()
        old.edit().putBoolean("dictation", false).commit()
        val upgraded = PreferencesSettingsRepository(SharedPreferencesSettings(old)).settings.value
        assertEquals(false, upgraded.dictation)
        assertEquals(VoiceEngine.System, upgraded.voiceEngine)
        assertEquals(SttProvider.OpenRouter, upgraded.sttProvider)
        assertEquals("openai/whisper-large-v3-turbo", upgraded.sttModel())

        val prefs = InMemoryPreferences()
        prefs.edit()
            .putString("voice_engine", "Neural")
            .putString("stt_provider", "Deepgram")
            .putString("stt_model_OpenAI", "   ")
            .putString("stt_model_Groq", "whisper-large-v3")
            .putString("voice_recording_style", "Bars")
            .commit()
        val read = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value
        assertEquals(VoiceEngine.System, read.voiceEngine)
        assertEquals(SttProvider.OpenRouter, read.sttProvider)
        assertEquals(mapOf(SttProvider.Groq to "whisper-large-v3"), read.sttModels)
        assertEquals("gpt-4o-mini-transcribe", read.sttModel(SttProvider.OpenAI))
        // The waveform recorder without hold to record, unless chosen.
        assertEquals(VoiceRecordingStyle.Waveform, read.voiceRecordingStyle)
        assertFalse(read.voiceHoldToRecord)
        assertEquals(VoiceRecordingStyle.Waveform, upgraded.voiceRecordingStyle)

        // Going back to a provider's default removes its stored model.
        val repository = PreferencesSettingsRepository(SharedPreferencesSettings(prefs))
        repository.update { it.copy(sttModels = emptyMap()) }
        assertFalse(prefs.contains("stt_model_Groq"))
    }

    @Test
    fun `settings survive a restart and missing keys keep their defaults`() = runBlocking {
        val prefs = InMemoryPreferences()
        val keys = listOf(listOf("esc", "ctrl"), listOf("text:wq\u001f\u001b:wq\r"))
        val changed = AppSettings(
            theme = ThemeMode.Dark,
            showCost = false,
            replySources = false,
            gitHubOnlySources = false,
            sourcesOfferTime = SourcesOfferTime.Long,
            siteIcons = false,
            chatHeaderLine = ChatHeaderLine.BranchFiles,
            chatHeaderStyle = ChatHeaderStyle.Full,
            headerOpens = ChangesScope.Session,
            changedFileView = ChangedFileView.FullFile,
            groupActivity = false,
            groupThoughts = false,
            showRunningWorkInList = false,
            projectCards = false,
            projectIcons = false,
            confirmStopCommand = false,
            unreadSessions = UnreadSessions.Off,
            sessionListView = SessionListView.All,
            sessionAttention = true,
            runningChips = false,
            hideKeyboardAfterSend = false,
            composerReading = ComposerReading.TwoRows,
            fullScreenOnScroll = true,
            openKeyboardAfterUndo = false,
            questionsCollapsed = true,
            permissionsCollapsed = true,
            terminalKeys = keys,
            outputPreviewLines = 24,
            liveOutputIntervalMs = 3_000,
            keepLiveStepsOpen = true,
            chatFastScroll = false,
            chatPromptToolbar = false,
            chatPromptArrowsAtBottom = true,
            chatPromptIndex = false,
            chatPromptPosition = false,
            chatPromptIndexEnd = false,
            chatPromptJumpLatest = false,
            chatPromptHideIdle = true,
            chatPromptHideIdleMs = 2_500,
            compactRunningChips = false,
            chatTextScale = 1.15f,
            codeTextScale = 0.85f,
            terminalTextScale = 1.4f,
            interfaceTextScale = 0.9f,
            codeFont = MonoFont.JetBrainsMono,
            terminalFont = MonoFont.System,
            terminalFontFile = "font",
            openCodeTheme = "tokyonight",
            terminalOpenKeyboard = false,
            terminalFullscreenByDefault = true,
            splitView = false,
            listPaneFraction = 0.35f,
            listPaneHandle = false,
            selectionApply = SelectionApply.Immediately,
            closeModelPickerOnSelect = false,
            newChatModel = NewChatModel.ServerDefault,
            updateNotice = UpdateNoticeStyle.Banner,
            whatsNewButton = false,
            betaFeatures = true,
            showInShareMenu = false,
            shareOpens = ShareOpens.ChooseChat,
            backShowsList = false,
            unfoldedLayout = UnfoldedLayout.ListPanel,
            unfoldOpenChat = UnfoldChat.FullScreen,
            foldOpenChat = FoldChat.ShowList,
            listSwipe = false,
            showEditMarks = false,
            settingsStyle = SettingsStyle.Preview,
            developerMode = true,
            settingsPreviewFraction = 0.25f,
            voiceEngine = VoiceEngine.Cloud,
            sttProvider = SttProvider.Custom,
            sttModels = mapOf(SttProvider.Groq to "whisper-large-v3", SttProvider.Custom to "Systran/faster-whisper-small"),
            sttBaseUrl = "http://192.168.1.10:8000/v1",
            sttLanguageHint = true,
            voiceRecordingStyle = VoiceRecordingStyle.Compact,
            voiceHoldToRecord = true,
            toolMediaSize = ToolMediaSize.Large,
            attachedImageSize = AttachedImageSize.Thumbnails,
            chatSwipe = ChatSwipe.SessionDrawer,
            swipeSensitivity = SwipeSensitivity.High,
            connectedServers = 1,
            projectSort = ProjectSort.Recent,
            showTemporaryProjects = true,
            showWorktreeProjects = true,
            assistantSource = AssistantSource.ApiKey,
            assistantButton = false,
            sendWhileBusy = PromptDelivery.Queue,
            imageQuality = ImageQuality.Original,
            wrapFileLines = false,
            showHiddenFiles = true,
            joinSingleFolders = false,
            usagePeriod = UsagePeriod.Month,
            sessionDates = SessionDates.Last7Days,
            onlyUnreadSessions = true,
            archivedSessionsToo = true,
            mediaFilter = MediaFilter.Links,
            diffPreviewLines = 150,
            maxProjectCards = 3,
            undoSeconds = 10,
            fastScrollHideMs = 3_000,
            voiceMaxMinutes = 10,
            recentModels = 10,
            recentFolders = 3,
            widgetSessions = 4,
            updateCheckHours = 24,
        )
        PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { changed }

        val reopened = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value

        assertEquals(changed, reopened)
        assertEquals(false, prefs.values["running_chips"])
        assertEquals(false, prefs.values["close_model_picker_on_select"])
        assertTrue(AppSettings().closeModelPickerOnSelect)
        assertEquals(false, prefs.values["hide_keyboard_after_send"])
        assertTrue(AppSettings().hideKeyboardAfterSend)
        assertEquals("TwoRows", prefs.values["composer_reading"])
        assertEquals(ComposerReading.OneLine, AppSettings().composerReading)
        assertEquals(true, prefs.values["full_screen_on_scroll"])
        assertFalse(AppSettings().fullScreenOnScroll)
        assertEquals(false, prefs.values["open_keyboard_after_undo"])
        assertTrue(AppSettings().openKeyboardAfterUndo)
        assertEquals(AppSettings(), PreferencesSettingsRepository(SharedPreferencesSettings(InMemoryPreferences())).settings.value)
    }

    @Test
    fun `the former chat text size stays for messages and their code only`() = runBlocking {
        val prefs = InMemoryPreferences()
        fun settings() = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value
        prefs.edit().putFloat("chat_text_scale", 1.3f).commit()
        assertEquals(AppSettings(chatTextScale = 1.3f, codeTextScale = 1.3f), settings())

        // Once saved, code no longer follows the chat.
        PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { it.copy(chatTextScale = 0.85f) }
        assertEquals(AppSettings(chatTextScale = 0.85f, codeTextScale = 1.3f), settings())

        prefs.edit().putFloat("interface_text_scale", 4f).putFloat("terminal_text_scale", 1.12f).putString("code_font", "Comic").commit()
        assertEquals(1f, settings().interfaceTextScale)
        assertEquals(1.1f, settings().terminalTextScale)
        assertEquals(MonoFont.PlexMono, settings().codeFont)
    }

    @Test
    fun `the OpenCode theme starts as none and is kept once chosen`() = runBlocking {
        val prefs = InMemoryPreferences()
        fun theme() = PreferencesSettingsRepository(SharedPreferencesSettings(prefs), knownThemes).settings.value.openCodeTheme
        assertNull(theme())

        PreferencesSettingsRepository(SharedPreferencesSettings(prefs), knownThemes).update { it.copy(openCodeTheme = "dracula") }
        assertEquals("dracula", prefs.values["opencode_theme"])
        assertEquals("dracula", theme())

        PreferencesSettingsRepository(SharedPreferencesSettings(prefs), knownThemes).update { it.copy(openCodeTheme = null) }
        assertFalse(prefs.contains("opencode_theme"))
        assertNull(theme())
    }

    @Test
    fun `the former colored markdown switch becomes the OpenCode theme`() = runBlocking {
        fun themeWith(edit: (android.content.SharedPreferences.Editor) -> Unit): String? {
            val prefs = InMemoryPreferences()
            prefs.edit().also(edit).commit()
            return PreferencesSettingsRepository(SharedPreferencesSettings(prefs), knownThemes).settings.value.openCodeTheme
        }
        assertEquals("opencode", themeWith { it.putBoolean("colored_markdown", true) })
        assertNull(themeWith { it.putBoolean("colored_markdown", false) })
        // Once chosen, the theme wins over the former switch.
        assertEquals("dracula", themeWith { it.putBoolean("colored_markdown", true).putString("opencode_theme", "dracula") })

        // The first write drops the switch: choosing None then stays None.
        val prefs = InMemoryPreferences()
        prefs.edit().putBoolean("colored_markdown", true).commit()
        PreferencesSettingsRepository(SharedPreferencesSettings(prefs), knownThemes).update { it.copy(openCodeTheme = null) }
        assertFalse(prefs.contains("colored_markdown"))
        assertNull(PreferencesSettingsRepository(SharedPreferencesSettings(prefs), knownThemes).settings.value.openCodeTheme)
    }

    @Test
    fun `hiding the prompt buttons starts off with 800 ms, keeps a saved choice and repairs bad waits`() = runBlocking {
        val prefs = InMemoryPreferences()
        fun settings() = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value
        assertFalse(settings().chatPromptHideIdle)
        assertEquals(800L, settings().chatPromptHideIdleMs)

        PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { it.copy(chatPromptHideIdle = true) }
        assertTrue(settings().chatPromptHideIdle)

        PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { it.copy(chatPromptHideIdleMs = 1_500) }
        assertEquals(1_500L, settings().chatPromptHideIdleMs)
        prefs.edit().putLong("chat_prompt_hide_idle_ms", 99_000).commit()
        assertEquals(5_000L, settings().chatPromptHideIdleMs)
        prefs.edit().putLong("chat_prompt_hide_idle_ms", 1_234).commit()
        assertEquals(1_200L, settings().chatPromptHideIdleMs)
    }

    @Test
    fun `the bottom row defaults change once for stored old defaults and keep other choices`() = runBlocking {
        fun open(prefs: InMemoryPreferences) = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value

        // Stored by an earlier version with the old defaults: worded chips, resting buttons.
        val untouched = InMemoryPreferences()
        untouched.edit().putBoolean("compact_running_chips", false).putBoolean("chat_prompt_hide_idle", true).commit()
        open(untouched).let {
            assertTrue(it.compactRunningChips)
            assertFalse(it.chatPromptHideIdle)
        }

        // Values that differ from the old defaults were chosen: kept.
        val chosen = InMemoryPreferences()
        chosen.edit().putBoolean("compact_running_chips", true).putBoolean("chat_prompt_hide_idle", false)
            .putBoolean("chat_prompt_arrows_bottom", false).commit()
        open(chosen).let {
            assertTrue(it.compactRunningChips)
            assertFalse(it.chatPromptHideIdle)
            assertFalse(it.chatPromptArrowsAtBottom)
        }

        // Migrated once: a choice made afterwards, even the old default, stays.
        PreferencesSettingsRepository(SharedPreferencesSettings(untouched)).update { it.copy(compactRunningChips = false, chatPromptHideIdle = true) }
        open(untouched).let {
            assertFalse(it.compactRunningChips)
            assertTrue(it.chatPromptHideIdle)
        }
    }

    @Test
    fun `the arrows leave the latest message once also for who had the earlier defaults migrated`() = runBlocking {
        fun open(prefs: InMemoryPreferences) = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value

        val prefs = InMemoryPreferences()
        prefs.edit().putInt("bottom_row_defaults", 1).putBoolean("chat_prompt_arrows_bottom", true)
            .putBoolean("compact_running_chips", false).commit()
        open(prefs).let {
            assertFalse(it.chatPromptArrowsAtBottom)
            // Chosen after the first migration: kept.
            assertFalse(it.compactRunningChips)
        }

        PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { it.copy(chatPromptArrowsAtBottom = true) }
        assertTrue(open(prefs).chatPromptArrowsAtBottom)
    }

    @Test
    fun `the keyboard closes after sending once also for who had the earlier defaults migrated`() = runBlocking {
        val prefs = InMemoryPreferences()
        // Arrows at the bottom were chosen after their own migration: kept.
        prefs.edit().putInt("bottom_row_defaults", 2).putBoolean("hide_keyboard_after_send", false)
            .putBoolean("chat_prompt_arrows_bottom", true).commit()

        val repository = PreferencesSettingsRepository(SharedPreferencesSettings(prefs))
        assertTrue(repository.settings.value.hideKeyboardAfterSend)
        assertTrue(repository.settings.value.chatPromptArrowsAtBottom)

        repository.update { it.copy(hideKeyboardAfterSend = false) }
        assertFalse(PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value.hideKeyboardAfterSend)
    }

    @Test
    fun `needs attention starts off once for every install and keeps a later choice`() = runBlocking {
        fun open(prefs: InMemoryPreferences) = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value

        // Turned on by an earlier version: off once.
        val enabled = InMemoryPreferences()
        enabled.edit().putBoolean("session_attention", true).putString("session_list_view", "NeedsAttention").commit()
        assertFalse(open(enabled).sessionAttention)
        assertFalse(open(enabled).sessionAttention)

        // A fresh install starts off too.
        assertFalse(open(InMemoryPreferences()).sessionAttention)

        // Turned on again after the reset: it stays on, also across restarts.
        PreferencesSettingsRepository(SharedPreferencesSettings(enabled)).update { it.copy(sessionAttention = true) }
        assertTrue(open(enabled).sessionAttention)
        assertTrue(open(enabled).sessionAttention)
        assertEquals(SessionListView.NeedsAttention, open(enabled).sessionListView)
    }

    @Test
    fun `images read by the agent start at medium and keep every choice`() = runBlocking {
        val prefs = InMemoryPreferences()
        fun size() = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value.toolMediaSize
        assertEquals(ToolMediaSize.Medium, size())

        for (choice in ToolMediaSize.entries) {
            PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { it.copy(toolMediaSize = choice) }
            assertEquals(choice.name, prefs.values["tool_media_size"])
            assertEquals(choice, size())
        }

        prefs.edit().putString("tool_media_size", "Huge").commit()
        assertEquals(ToolMediaSize.Medium, size())
    }

    @Test
    fun `attached images start at medium like the images read by the agent and keep every choice`() = runBlocking {
        val prefs = InMemoryPreferences()
        fun size() = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value.attachedImageSize
        assertEquals(AttachedImageSize.Medium, size())
        assertEquals(AppSettings().toolMediaSize.name, AppSettings().attachedImageSize.name)

        for (choice in AttachedImageSize.entries) {
            PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { it.copy(attachedImageSize = choice) }
            assertEquals(choice.name, prefs.values["attached_image_size"])
            assertEquals(choice, size())
        }

        prefs.edit().putString("attached_image_size", "Huge").commit()
        assertEquals(AttachedImageSize.Medium, size())
    }

    @Test
    fun `swipe sensitivity starts at medium and keeps every choice`() = runBlocking {
        val prefs = InMemoryPreferences()
        fun sensitivity() = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value.swipeSensitivity
        assertEquals(SwipeSensitivity.Medium, sensitivity())

        for (choice in SwipeSensitivity.entries) {
            PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { it.copy(swipeSensitivity = choice) }
            assertEquals(choice.name, prefs.values["swipe_sensitivity"])
            assertEquals(choice, sensitivity())
        }

        prefs.edit().putString("swipe_sensitivity", "Extreme").commit()
        assertEquals(SwipeSensitivity.Medium, sensitivity())
    }

    @Test
    fun `a theme no longer shipped reads as none`() {
        val prefs = InMemoryPreferences()
        prefs.edit().putString("opencode_theme", "retired").commit()
        assertNull(PreferencesSettingsRepository(SharedPreferencesSettings(prefs), knownThemes).settings.value.openCodeTheme)
    }

    @Test
    fun `stored values outside the choices fall back to the defaults`() {
        val prefs = InMemoryPreferences()
        prefs.edit()
            .putInt("output_preview_lines", 7)
            .putLong("live_output_interval_ms", 1)
            .putFloat("chat_text_scale", 4f)
            .putString("selection_apply", "Later")
            .putString("chat_header_line", "Everything")
            .putString("chat_header_style", "Emoji")
            // Only the folder and the session can be opened from the header.
            .putString("chat_header_opens", "LastTurn")
            .putString("settings_style", "Cards")
            .putString("share_opens", "Ask")
            .putFloat("settings_preview_fraction", 3f)
            .putString("update_notice", "Popup")
            .putString("tool_media_size", "Huge")
            .putString("attached_image_size", "Huge")
            .putString("unfolded_layout", "Stacked")
            .putString("unfold_open_chat", "Maybe")
            .putString("fold_open_chat", "Close")
            .putString("swipe_sensitivity", "Extreme")
            .commit()

        val settings = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value

        assertEquals(AppSettings(), settings)
    }

    @Test
    fun `the former update switch becomes the update notice`() = runBlocking {
        fun noticeWith(edit: (android.content.SharedPreferences.Editor) -> Unit): UpdateNoticeStyle {
            val prefs = InMemoryPreferences()
            prefs.edit().also(edit).commit()
            return PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value.updateNotice
        }
        assertEquals(UpdateNoticeStyle.Off, noticeWith { it.putBoolean("check_for_updates", false) })
        assertEquals(UpdateNoticeStyle.Window, noticeWith { it.putBoolean("check_for_updates", true) })
        assertEquals(UpdateNoticeStyle.Window, noticeWith { })
        // Once chosen, the choice wins over the former switch.
        assertEquals(UpdateNoticeStyle.Banner, noticeWith { it.putBoolean("check_for_updates", false).putString("update_notice", "Banner") })

        // Older versions of the app still read the switch.
        val prefs = InMemoryPreferences()
        PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { it.copy(updateNotice = UpdateNoticeStyle.Off) }
        assertEquals(false, prefs.values["check_for_updates"])
        PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { it.copy(updateNotice = UpdateNoticeStyle.Banner) }
        assertEquals(true, prefs.values["check_for_updates"])
    }

    @Test
    fun `the former swipe switch becomes the swipe choice`() = runBlocking {
        fun swipeWith(edit: (android.content.SharedPreferences.Editor) -> Unit): ChatSwipe {
            val prefs = InMemoryPreferences()
            prefs.edit().also(edit).commit()
            return PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value.chatSwipe
        }
        // The chat list is the default, also for whoever had the switch on; off stays off.
        assertEquals(ChatSwipe.SessionDrawer, swipeWith { it.putBoolean("swipe_between_chats", true) })
        assertEquals(ChatSwipe.Off, swipeWith { it.putBoolean("swipe_between_chats", false) })
        assertEquals(ChatSwipe.SessionDrawer, swipeWith { })
        // Once chosen, the choice wins over the former switch; an unknown one falls back.
        assertEquals(ChatSwipe.SwitchChats, swipeWith { it.putBoolean("swipe_between_chats", false).putString("chat_swipe", "SwitchChats") })
        assertEquals(ChatSwipe.SessionDrawer, swipeWith { it.putString("chat_swipe", "Pager") })

        val prefs = InMemoryPreferences()
        for (choice in ChatSwipe.entries) {
            PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { it.copy(chatSwipe = choice) }
            assertEquals(choice.name, prefs.values["chat_swipe"])
            // Older versions of the app still read the switch.
            assertEquals(choice != ChatSwipe.Off, prefs.values["swipe_between_chats"])
            assertEquals(choice, PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value.chatSwipe)
        }
    }

    @Test
    fun `foldable settings keep today's behaviour until changed and are stored under their own keys`() = runBlocking {
        val defaults = AppSettings()
        assertEquals(UnfoldedLayout.SideBySide, defaults.unfoldedLayout)
        assertEquals(UnfoldChat.BesideList, defaults.unfoldOpenChat)
        assertEquals(FoldChat.KeepChat, defaults.foldOpenChat)
        assertTrue(defaults.listSwipe)

        val prefs = InMemoryPreferences()
        // Installs from before the category keep the list options where they were stored.
        prefs.edit().putBoolean("split_view", false).putBoolean("list_pane_handle", false).putFloat("list_pane_fraction", 0.3f).commit()
        val upgraded = PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value
        assertEquals(defaults.copy(splitView = false, listPaneHandle = false, listPaneFraction = 0.3f), upgraded)

        PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update {
            it.copy(unfoldedLayout = UnfoldedLayout.ListPanel, unfoldOpenChat = UnfoldChat.FullScreen, foldOpenChat = FoldChat.ShowList, listSwipe = false)
        }
        assertEquals("ListPanel", prefs.values["unfolded_layout"])
        assertEquals("FullScreen", prefs.values["unfold_open_chat"])
        assertEquals("ShowList", prefs.values["fold_open_chat"])
        assertEquals(false, prefs.values["list_swipe"])

        // Reset to default removes the saved width.
        PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).update { it.copy(listPaneFraction = null) }
        assertFalse(prefs.contains("list_pane_fraction"))
        assertNull(PreferencesSettingsRepository(SharedPreferencesSettings(prefs)).settings.value.listPaneFraction)
    }

    @Test
    fun `drafts are kept per server and session and cleared when blank`() {
        val prefs = InMemoryPreferences()
        val store = FakeServerStore(StoredServers(listOf(profile("s1", "http://a"), profile("s2", "http://b")), activeId = "s1"))
        val drafts = PreferencesDraftRepository(SharedPreferencesSettings(prefs), TestGraph(store).clients)

        drafts.save("ses_1", "half a thought")
        assertEquals("half a thought", drafts.load("ses_1"))
        assertEquals("", drafts.load("ses_2"))

        // Another server never sees the first one's drafts.
        val other = PreferencesDraftRepository(
            SharedPreferencesSettings(prefs),
            TestGraph(FakeServerStore(store.stored.copy(activeId = "s2"))).clients,
        )
        assertEquals("", other.load("ses_1"))

        drafts.save("ses_1", "  ")
        assertFalse(prefs.values.keys.any { it.endsWith("ses_1") })
    }

    @Test
    fun `recent models are kept per server, newest first, and cleared with the server`() {
        val prefs = InMemoryPreferences()
        val store = FakeServerStore(StoredServers(listOf(profile("s1", "http://a"), profile("s2", "http://b")), activeId = "s1"))
        val recents = PreferencesRecentModelRepository(SharedPreferencesSettings(prefs), TestGraph(store).clients)
        val haiku = ModelRef("haiku", "anthropic")
        val sonnet = ModelRef("sonnet", "anthropic", "high")

        recents.used(haiku)
        recents.used(sonnet)
        recents.used(haiku.copy(variant = "low"))
        assertEquals(listOf(haiku.copy(variant = "low"), sonnet), recents.recent())

        val other = PreferencesRecentModelRepository(
            SharedPreferencesSettings(prefs),
            TestGraph(FakeServerStore(store.stored.copy(activeId = "s2"))).clients,
        )
        assertEquals(emptyList<ModelRef>(), other.recent())

        PreferencesRecentModelRepository.clearServer(SharedPreferencesSettings(prefs), "s1")
        assertEquals(emptyList<ModelRef>(), recents.recent())
    }

    @Test
    fun `favorite models are kept per server without variants and cleared with the server`() {
        val prefs = InMemoryPreferences()
        val store = FakeServerStore(StoredServers(listOf(profile("s1", "http://a"), profile("s2", "http://b")), activeId = "s1"))
        val favorites = PreferencesRecentModelRepository(SharedPreferencesSettings(prefs), TestGraph(store).clients)
        val haiku = ModelRef("haiku", "anthropic")
        val sonnet = ModelRef("sonnet", "anthropic")

        favorites.setFavorite(sonnet.copy(variant = "high"), true)
        favorites.setFavorite(haiku, true)
        favorites.setFavorite(sonnet.copy(variant = "low"), true)
        assertEquals(listOf(sonnet, haiku), favorites.favorites())
        favorites.setFavorite(haiku.copy(variant = "max"), false)
        assertEquals(listOf(sonnet), favorites.favorites())

        val other = PreferencesRecentModelRepository(
            SharedPreferencesSettings(prefs),
            TestGraph(FakeServerStore(store.stored.copy(activeId = "s2"))).clients,
        )
        assertEquals(emptyList<ModelRef>(), other.favorites())

        PreferencesRecentModelRepository.clearServer(SharedPreferencesSettings(prefs), "s1")
        assertEquals(emptyList<ModelRef>(), favorites.favorites())
    }

    @Test
    fun `recent mentions are kept per server and folder, newest first, and cleared with the server`() {
        val prefs = SharedPreferencesSettings(InMemoryPreferences())
        val recents = PreferencesRecentMentionRepository(prefs)

        recents.used("s1", "/repo/", "agent:explore")
        recents.used("s1", "/repo", "session:ses_1")
        recents.used("s1", "/repo", "agent:explore")
        recents.used("s1", "/other", "file:README.md")
        recents.used("s2", "/repo", "skill:pdf")
        assertEquals(listOf("agent:explore", "session:ses_1"), recents.recent("s1", "/repo"))
        assertEquals(listOf("file:README.md"), PreferencesRecentMentionRepository(prefs).recent("s1", "/other"))
        assertEquals(listOf("skill:pdf"), recents.recent("s2", "/repo"))

        (1..12).forEach { recents.used("s1", "/repo", "file:$it") }
        assertEquals((12 downTo 5).map { "file:$it" }, recents.recent("s1", "/repo"))

        PreferencesRecentMentionRepository.clearServer(prefs, "s1")
        assertEquals(emptyList<String>(), recents.recent("s1", "/repo"))
        assertEquals(listOf("skill:pdf"), recents.recent("s2", "/repo"))
    }

    @Test
    fun `hidden project directories persist per server and can be unhidden`() {
        val prefs = SharedPreferencesSettings(InMemoryPreferences())
        val folders = PreferencesFolderPreferences(prefs)
        assertEquals(emptySet<String>(), folders.hiddenDirectories("s1"))

        folders.setDirectoryHidden("s1", "/p", true)
        folders.setDirectoryHidden("s1", "/q", true)
        folders.setDirectoryHidden("s1", "/p", true)
        folders.setDirectoryHidden("s2", "/p", true)
        val restored = PreferencesFolderPreferences(prefs)
        assertEquals(setOf("/p", "/q"), restored.hiddenDirectories("s1"))
        restored.setDirectoryHidden("s1", "/p", false)
        assertEquals(setOf("/q"), folders.hiddenDirectories("s1"))
        assertEquals(setOf("/p"), folders.hiddenDirectories("s2"))
    }

    @Test
    fun `picked folders persist per server with deduplication and a limit of twenty`() {
        val prefs = SharedPreferencesSettings(InMemoryPreferences())
        val folders = PreferencesFolderPreferences(prefs)
        assertEquals(emptyList<String>(), folders.recentFolders("s1"))
        (1..RECENT_FOLDERS + 1).forEach { folders.folderPicked("s1", "/folder/$it") }
        folders.folderPicked("s1", "/folder/3")
        folders.folderPicked("s2", "/other")

        val restored = PreferencesFolderPreferences(prefs)
        val kept = listOf("/folder/3") + (RECENT_FOLDERS + 1 downTo 2).filter { it != 3 }.map { "/folder/$it" }
        assertEquals(kept, restored.recentFolders("s1"))
        assertEquals(listOf("/other"), restored.recentFolders("s2"))
    }

    @Test
    fun `malformed folder preferences read as empty and oversized recent lists are bounded`() {
        val prefs = SharedPreferencesSettings(InMemoryPreferences())
        val folders = PreferencesFolderPreferences(prefs)
        prefs.putString("hidden_projects/s1", "not json")
        prefs.putString("recent_folders/s1", "[null]")
        assertEquals(emptySet<String>(), folders.hiddenDirectories("s1"))
        assertEquals(emptyList<String>(), folders.recentFolders("s1"))
        folders.setDirectoryHidden("s1", "/p", true)
        folders.folderPicked("s1", "/work")
        assertEquals(setOf("/p"), folders.hiddenDirectories("s1"))
        assertEquals(listOf("/work"), folders.recentFolders("s1"))

        prefs.putString("recent_folders/s1", """["/a","/b","/a","/c","/d","/e","/f"]""")
        assertEquals(listOf("/a", "/b", "/c", "/d", "/e", "/f"), folders.recentFolders("s1"))
    }

    @Test
    fun `the project list of the server used last becomes the one of every server`() = runBlocking {
        val prefs = SharedPreferencesSettings(InMemoryPreferences())
        listOf("s1" to ProjectSort.Recent, "s2" to ProjectSort.Name).forEach { (server, sort) ->
            prefs.putString("project_sort/$server", sort.name)
            prefs.putBoolean("project_show_temporary/$server", server == "s2")
            prefs.putBoolean("project_show_worktrees/$server", false)
        }
        prefs.putString("recent_servers", "gone\ns2\ns1")
        val repository = PreferencesSettingsRepository(prefs)
        assertEquals(ProjectListOptions(ProjectSort.Name, showTemporary = true), repository.settings.value.projectListOptions)

        // Once: a later choice is not taken back.
        repository.update { it.copy(projectSort = ProjectSort.MostUsed, showTemporaryProjects = false) }
        assertEquals(ProjectListOptions(), PreferencesSettingsRepository(prefs).settings.value.projectListOptions)
    }

    @Test
    fun `choices once kept outside the settings carry over`() {
        val prefs = SharedPreferencesSettings(InMemoryPreferences())
        assertTrue(PreferencesSettingsRepository(prefs).settings.value.assistantButton)
        prefs.putInt("connected_servers", 5)
        prefs.putString("assistant_source", "ApiKey")
        prefs.putBoolean("assistant_shortcut_hidden", true)
        val settings = PreferencesSettingsRepository(prefs).settings.value
        assertEquals(Triple(5, AssistantSource.ApiKey, false), Triple(settings.connectedServers, settings.assistantSource, settings.assistantButton))
    }

    @Test
    fun `removing a server clears only its folder preferences`() {
        val prefs = SharedPreferencesSettings(InMemoryPreferences())
        val folders = PreferencesFolderPreferences(prefs)
        listOf("s1", "s2").forEach {
            folders.setDirectoryHidden(it, "/p", true)
            folders.folderPicked(it, "/work")
        }

        PreferencesFolderPreferences.clearServer(prefs, "s1")

        assertEquals(emptySet<String>(), folders.hiddenDirectories("s1"))
        assertEquals(emptyList<String>(), folders.recentFolders("s1"))
        assertEquals(setOf("/p"), folders.hiddenDirectories("s2"))
        assertEquals(listOf("/work"), folders.recentFolders("s2"))
    }

    @Test
    fun `corrupt or malformed recent models read as none`() {
        val prefs = InMemoryPreferences()
        val store = FakeServerStore(StoredServers(listOf(profile("s1", "http://a")), activeId = "s1"))
        val recents = PreferencesRecentModelRepository(SharedPreferencesSettings(prefs), TestGraph(store).clients)

        prefs.edit().putString("recent_models/s1", "not json").commit()
        assertEquals(emptyList<ModelRef>(), recents.recent())

        prefs.edit().putString("recent_models/s1", "[[\"anthropic\"],[null,\"x\",null],[\"anthropic\",\"haiku\",null]]").commit()
        assertEquals(listOf(ModelRef("haiku", "anthropic")), recents.recent())

        recents.used(ModelRef("opus", "anthropic"))
        assertEquals(listOf(ModelRef("opus", "anthropic"), ModelRef("haiku", "anthropic")), recents.recent())
    }
}
