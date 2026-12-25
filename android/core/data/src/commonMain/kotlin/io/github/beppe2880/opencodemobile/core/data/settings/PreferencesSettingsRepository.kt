package io.github.beppe2880.opencodemobile.core.data.settings

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.data.catalog.PreferencesFolderPreferences
import io.github.beppe2880.opencodemobile.core.domain.APP_LOCK_MAX_MINUTES
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AssistantSource
import io.github.beppe2880.opencodemobile.core.domain.AttachedImageSize
import io.github.beppe2880.opencodemobile.core.domain.CONNECTED_SERVER_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.ChangedFileView
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderStyle
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.ComposerReading
import io.github.beppe2880.opencodemobile.core.domain.DIFF_LINE_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.FAST_SCROLL_HIDE_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.FoldChat
import io.github.beppe2880.opencodemobile.core.domain.HEADER_OPENS_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.ImageQuality
import io.github.beppe2880.opencodemobile.core.domain.LIVE_INTERVAL_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.MediaFilter
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.OUTPUT_LINE_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeThemeIds
import io.github.beppe2880.opencodemobile.core.domain.PROJECT_CARD_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.ProjectSort
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.RECENT_COUNT_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.SelectionApply
import io.github.beppe2880.opencodemobile.core.domain.SelectionMenuItem
import io.github.beppe2880.opencodemobile.core.domain.SessionDates
import io.github.beppe2880.opencodemobile.core.domain.SessionListView
import io.github.beppe2880.opencodemobile.core.domain.SessionShortcut
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsStyle
import io.github.beppe2880.opencodemobile.core.domain.ShareOpens
import io.github.beppe2880.opencodemobile.core.domain.SourcesOfferTime
import io.github.beppe2880.opencodemobile.core.domain.SttProvider
import io.github.beppe2880.opencodemobile.core.domain.SwipeSensitivity
import io.github.beppe2880.opencodemobile.core.domain.TextRole
import io.github.beppe2880.opencodemobile.core.domain.ThemeMode
import io.github.beppe2880.opencodemobile.core.domain.ToolMediaSize
import io.github.beppe2880.opencodemobile.core.domain.UNDO_SECONDS_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.UPDATE_HOUR_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.UnfoldChat
import io.github.beppe2880.opencodemobile.core.domain.UnfoldedLayout
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import io.github.beppe2880.opencodemobile.core.domain.UpdateNoticeStyle
import io.github.beppe2880.opencodemobile.core.domain.UsagePeriod
import io.github.beppe2880.opencodemobile.core.domain.VOICE_MINUTE_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.VoiceEngine
import io.github.beppe2880.opencodemobile.core.domain.VoiceRecordingStyle
import io.github.beppe2880.opencodemobile.core.domain.WIDGET_SESSION_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.promptHideIdleMs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Non-sensitive UI preferences. Unknown stored values fall back to [AppSettings] defaults;
 * [themes] tells the OpenCode themes that still exist.
 */
internal class PreferencesSettingsRepository(
    private val prefs: Settings,
    private val themes: OpenCodeThemeIds = OpenCodeThemeIds { true },
) : SettingsRepository {

    private val mutex = Mutex()

    private val _settings = MutableStateFlow(
        run {
            migrateBottomRowDefaults()
            resetSessionAttention()
            migrateProjectList()
            read()
        },
    )
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override suspend fun update(transform: (AppSettings) -> AppSettings) = mutex.withLock {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.putString(KEY_THEME, next.theme.name)
        prefs.putBoolean(KEY_SHOW_REASONING, next.showReasoning)
        prefs.putBoolean(KEY_EXPAND_TOOLS, next.expandToolsByDefault)
        prefs.putBoolean(KEY_FOLLOW_RUNNING, next.followRunningTools)
        prefs.putBoolean(KEY_LIVE_THINKING, next.liveThinking)
        prefs.putBoolean(KEY_LIVE_SHELL, next.liveShell)
        prefs.putBoolean(KEY_LIVE_EDITS, next.liveEdits)
        prefs.putBoolean(KEY_LIVE_READS, next.liveReads)
        prefs.putBoolean(KEY_LIVE_OTHER, next.liveOther)
        prefs.putBoolean(KEY_FULL_COMMANDS, next.showFullCommands)
        prefs.putBoolean(KEY_TOOL_DETAILS, next.showToolDetails)
        prefs.putString(KEY_TOOL_MEDIA_SIZE, next.toolMediaSize.name)
        prefs.putString(KEY_ATTACHED_IMAGE_SIZE, next.attachedImageSize.name)
        prefs.putInt(KEY_OUTPUT_LINES, next.outputPreviewLines)
        prefs.putLong(KEY_LIVE_INTERVAL, next.liveOutputIntervalMs)
        prefs.putBoolean(KEY_KEEP_LIVE_OPEN, next.keepLiveStepsOpen)
        prefs.putFloat(KEY_TEXT_SCALE, next.chatTextScale)
        prefs.putFloat(KEY_CODE_TEXT_SCALE, next.codeTextScale)
        prefs.putFloat(KEY_TERMINAL_TEXT_SCALE, next.terminalTextScale)
        prefs.putFloat(KEY_INTERFACE_TEXT_SCALE, next.interfaceTextScale)
        prefs.putString(KEY_CODE_FONT, next.codeFont.name)
        prefs.putString(KEY_TERMINAL_FONT, next.terminalFont.name)
        val fontFile = next.terminalFontFile
        if (fontFile == null) prefs.remove(KEY_TERMINAL_FONT_FILE) else prefs.putString(KEY_TERMINAL_FONT_FILE, fontFile)
        val openCodeTheme = next.openCodeTheme
        if (openCodeTheme == null) prefs.remove(KEY_OPENCODE_THEME) else prefs.putString(KEY_OPENCODE_THEME, openCodeTheme)
        // Read once into the theme; a choice of None must not bring it back.
        prefs.remove(KEY_COLORED_MARKDOWN)
        prefs.putBoolean(KEY_SHOW_COST, next.showCost)
        prefs.putBoolean(KEY_REPLY_SOURCES, next.replySources)
        prefs.putBoolean(KEY_GITHUB_ONLY_SOURCES, next.gitHubOnlySources)
        prefs.putString(KEY_SOURCES_OFFER_TIME, next.sourcesOfferTime.name)
        prefs.putBoolean(KEY_SITE_ICONS, next.siteIcons)
        prefs.putString(KEY_HEADER_LINE, next.chatHeaderLine.name)
        prefs.putString(KEY_HEADER_OPENS, next.headerOpens.name)
        prefs.putString(KEY_CHANGED_FILE_VIEW, next.changedFileView.name)
        prefs.putString(KEY_HEADER_STYLE, next.chatHeaderStyle.name)
        prefs.putString(KEY_CHAT_SWIPE, next.chatSwipe.name)
        // Kept for older versions of the app, which only had the switch.
        prefs.putBoolean(KEY_SWIPE_CHATS, next.chatSwipe != ChatSwipe.Off)
        prefs.putString(KEY_SWIPE_SENSITIVITY, next.swipeSensitivity.name)
        prefs.putBoolean(KEY_CHAT_FAST_SCROLL, next.chatFastScroll)
        prefs.putBoolean(KEY_CHAT_PROMPT_TOOLBAR, next.chatPromptToolbar)
        prefs.putBoolean(KEY_CHAT_PROMPT_ARROWS_BOTTOM, next.chatPromptArrowsAtBottom)
        prefs.putBoolean(KEY_CHAT_PROMPT_INDEX, next.chatPromptIndex)
        prefs.putBoolean(KEY_CHAT_PROMPT_POSITION, next.chatPromptPosition)
        prefs.putBoolean(KEY_CHAT_PROMPT_INDEX_END, next.chatPromptIndexEnd)
        prefs.putBoolean(KEY_CHAT_PROMPT_JUMP_LATEST, next.chatPromptJumpLatest)
        prefs.putBoolean(KEY_CHAT_PROMPT_HIDE_IDLE, next.chatPromptHideIdle)
        prefs.putLong(KEY_CHAT_PROMPT_HIDE_IDLE_MS, promptHideIdleMs(next.chatPromptHideIdleMs))
        prefs.putBoolean(KEY_RUNNING_IN_LIST, next.showRunningWorkInList)
        prefs.putBoolean(KEY_PROJECT_CARDS, next.projectCards)
        prefs.putBoolean(KEY_PROJECT_ICONS, next.projectIcons)
        prefs.putBoolean(KEY_CONFIRM_STOP, next.confirmStopCommand)
        prefs.putString(KEY_UNREAD_SESSIONS, next.unreadSessions.name)
        prefs.putString(KEY_SESSION_LIST_VIEW, next.sessionListView.name)
        prefs.putBoolean(KEY_SESSION_ATTENTION, next.sessionAttention)
        prefs.putString(KEY_SESSION_SHORTCUTS, next.sessionShortcuts.joinToString(",") { it.name })
        prefs.putString(KEY_SELECTION_MENU, next.selectionMenu.joinToString(",") { it.id })
        prefs.putBoolean(KEY_RUNNING_CHIPS, next.runningChips)
        prefs.putBoolean(KEY_COMPACT_RUNNING_CHIPS, next.compactRunningChips)
        prefs.putBoolean(KEY_AGENT_OUTLINE, next.agentColorOutline)
        prefs.putBoolean(KEY_HIDE_KEYBOARD_AFTER_SEND, next.hideKeyboardAfterSend)
        prefs.putString(KEY_COMPOSER_READING, next.composerReading.name)
        prefs.putBoolean(KEY_FULL_SCREEN_ON_SCROLL, next.fullScreenOnScroll)
        prefs.putBoolean(KEY_OPEN_KEYBOARD_AFTER_UNDO, next.openKeyboardAfterUndo)
        prefs.putBoolean(KEY_DICTATION, next.dictation)
        prefs.putString(KEY_VOICE_ENGINE, next.voiceEngine.name)
        prefs.putString(KEY_STT_PROVIDER, next.sttProvider.name)
        SttProvider.entries.forEach { provider ->
            val model = next.sttModels[provider]?.trim()
            if (model.isNullOrEmpty()) prefs.remove(KEY_STT_MODEL + provider.name) else prefs.putString(KEY_STT_MODEL + provider.name, model)
        }
        prefs.putString(KEY_STT_BASE_URL, next.sttBaseUrl)
        prefs.putBoolean(KEY_STT_LANGUAGE, next.sttLanguageHint)
        prefs.putString(KEY_VOICE_STYLE, next.voiceRecordingStyle.name)
        prefs.putBoolean(KEY_VOICE_HOLD, next.voiceHoldToRecord)
        prefs.putString(KEY_SELECTION_APPLY, next.selectionApply.name)
        prefs.putBoolean(KEY_CLOSE_MODEL_PICKER, next.closeModelPickerOnSelect)
        prefs.putString(KEY_NEW_CHAT_MODEL, next.newChatModel.name)
        prefs.putBoolean(KEY_SHARE_MENU, next.showInShareMenu)
        prefs.putString(KEY_SHARE_OPENS, next.shareOpens.name)
        prefs.putBoolean(KEY_GROUP_ACTIVITY, next.groupActivity)
        prefs.putBoolean(KEY_GROUP_THOUGHTS, next.groupThoughts)
        prefs.putBoolean(KEY_QUESTIONS_COLLAPSED, next.questionsCollapsed)
        prefs.putBoolean(KEY_PERMISSIONS_COLLAPSED, next.permissionsCollapsed)
        prefs.putBoolean(KEY_NOTIFICATIONS, next.notifications)
        prefs.putBoolean(KEY_NOTIFY_PERMISSIONS, next.notifyPermissions)
        prefs.putBoolean(KEY_NOTIFY_QUESTIONS, next.notifyQuestions)
        prefs.putBoolean(KEY_NOTIFY_FINISHED, next.notifyFinished)
        prefs.putBoolean(KEY_NOTIFICATIONS_INTRO, next.notificationsIntroShown)
        val keys = next.terminalKeys
        if (keys == null) prefs.remove(KEY_TERMINAL_KEYS) else prefs.putString(KEY_TERMINAL_KEYS, Json.encodeToString(KeyRows, keys))
        prefs.putBoolean(KEY_TERMINAL_KEYBOARD, next.terminalOpenKeyboard)
        prefs.putBoolean(KEY_TERMINAL_FULLSCREEN, next.terminalFullscreenByDefault)
        prefs.putBoolean(KEY_SPLIT_VIEW, next.splitView)
        prefs.putBoolean(KEY_LIST_PANE_HANDLE, next.listPaneHandle)
        prefs.putBoolean(KEY_BACK_SHOWS_LIST, next.backShowsList)
        prefs.putString(KEY_UNFOLDED_LAYOUT, next.unfoldedLayout.name)
        prefs.putString(KEY_UNFOLD_OPEN_CHAT, next.unfoldOpenChat.name)
        prefs.putString(KEY_FOLD_OPEN_CHAT, next.foldOpenChat.name)
        prefs.putBoolean(KEY_LIST_SWIPE, next.listSwipe)
        val fraction = next.listPaneFraction
        if (fraction == null) prefs.remove(KEY_LIST_PANE_FRACTION) else prefs.putFloat(KEY_LIST_PANE_FRACTION, fraction)
        prefs.putString(KEY_UPDATE_NOTICE, next.updateNotice.name)
        // Kept for older versions of the app, which only had the switch.
        prefs.putBoolean(KEY_CHECK_UPDATES, next.updateNotice != UpdateNoticeStyle.Off)
        prefs.putBoolean(KEY_WHATS_NEW_BUTTON, next.whatsNewButton)
        prefs.putBoolean(KEY_BETA_FEATURES, next.betaFeatures)
        prefs.putBoolean(KEY_EDIT_MARKS, next.showEditMarks)
        prefs.putString(KEY_SETTINGS_STYLE, next.settingsStyle.name)
        prefs.putBoolean(KEY_NERD_MODE, next.developerMode)
        val previewFraction = next.settingsPreviewFraction
        if (previewFraction == null) prefs.remove(KEY_PREVIEW_FRACTION) else prefs.putFloat(KEY_PREVIEW_FRACTION, previewFraction)
        prefs.putBoolean(KEY_APP_LOCK, next.appLock)
        prefs.putInt(KEY_APP_LOCK_MINUTES, next.appLockAfterMinutes)
        prefs.putBoolean(KEY_APP_LOCK_ON_LEAVE, next.appLockOnLeave)
        prefs.putBoolean(KEY_APP_LOCK_ON_SCREEN_OFF, next.appLockOnScreenOff)
        prefs.putInt(KEY_APP_LOCK_SCREEN_OFF_MINUTES, next.appLockScreenOffMinutes)
        prefs.putString(KEY_APP_LOCK_TRUSTED_WIFI, Json.encodeToString(ListSerializer(String.serializer()), next.appLockTrustedWifi))
        prefs.putBoolean(KEY_APP_LOCK_TRUST_LOCAL_SERVER, next.appLockTrustLocalServer)
        prefs.putString(KEY_PROJECT_SORT, next.projectSort.name)
        prefs.putString(KEY_ASSISTANT_SOURCE, next.assistantSource.name)
        prefs.putString(KEY_SEND_WHILE_BUSY, next.sendWhileBusy.name)
        prefs.putString(KEY_IMAGE_QUALITY, next.imageQuality.name)
        prefs.putString(KEY_USAGE_PERIOD, next.usagePeriod.name)
        prefs.putString(KEY_SESSION_DATES, next.sessionDates.name)
        prefs.putString(KEY_MEDIA_FILTER, next.mediaFilter.name)
        prefs.putBoolean(KEY_TEMPORARY_PROJECTS, next.showTemporaryProjects)
        prefs.putBoolean(KEY_WORKTREE_PROJECTS, next.showWorktreeProjects)
        prefs.putBoolean(KEY_WRAP_FILE_LINES, next.wrapFileLines)
        prefs.putBoolean(KEY_SHOW_HIDDEN_FILES, next.showHiddenFiles)
        prefs.putBoolean(KEY_JOIN_SINGLE_FOLDERS, next.joinSingleFolders)
        prefs.putBoolean(KEY_ONLY_UNREAD, next.onlyUnreadSessions)
        prefs.putBoolean(KEY_ARCHIVED_TOO, next.archivedSessionsToo)
        prefs.putInt(KEY_CONNECTED_SERVERS, next.connectedServers)
        prefs.putInt(KEY_DIFF_LINES, next.diffPreviewLines)
        prefs.putInt(KEY_MAX_PROJECT_CARDS, next.maxProjectCards)
        prefs.putInt(KEY_UNDO_SECONDS, next.undoSeconds)
        prefs.putInt(KEY_VOICE_MINUTES, next.voiceMaxMinutes)
        prefs.putInt(KEY_RECENT_MODELS, next.recentModels)
        prefs.putInt(KEY_RECENT_FOLDERS, next.recentFolders)
        prefs.putInt(KEY_WIDGET_SESSIONS, next.widgetSessions)
        prefs.putInt(KEY_UPDATE_HOURS, next.updateCheckHours)
        prefs.putLong(KEY_FAST_SCROLL_HIDE, next.fastScrollHideMs)
        prefs.putBoolean(KEY_ASSISTANT_HIDDEN, !next.assistantButton)
    }

    /**
     * Every write stores every key, so a stored old default cannot tell a choice from a default: when
     * a default changes it is taken as never touched and goes back to the new one, once; any other
     * stored value is kept. Version 1: the running chips became icons and the prompt buttons stopped
     * resting. Version 2: the arrows leave the latest message, where the row above the box took room.
     * Version 3: a sent message closes the keyboard.
     */
    private fun migrateBottomRowDefaults() {
        val from = prefs.getInt(KEY_BOTTOM_ROW_DEFAULTS, 0)
        if (from >= BOTTOM_ROW_DEFAULTS_VERSION) return
        if (from < 1) {
            if (prefs.getBooleanOrNull(KEY_COMPACT_RUNNING_CHIPS) == false) prefs.remove(KEY_COMPACT_RUNNING_CHIPS)
            if (prefs.getBooleanOrNull(KEY_CHAT_PROMPT_HIDE_IDLE) == true) prefs.remove(KEY_CHAT_PROMPT_HIDE_IDLE)
        }
        if (from < 2 && prefs.getBooleanOrNull(KEY_CHAT_PROMPT_ARROWS_BOTTOM) == true) prefs.remove(KEY_CHAT_PROMPT_ARROWS_BOTTOM)
        if (prefs.getBooleanOrNull(KEY_HIDE_KEYBOARD_AFTER_SEND) == false) prefs.remove(KEY_HIDE_KEYBOARD_AFTER_SEND)
        prefs.putInt(KEY_BOTTOM_ROW_DEFAULTS, BOTTOM_ROW_DEFAULTS_VERSION)
    }

    /**
     * Needs attention and All stays hidden until its design is settled (#477). Builds that showed it
     * by default stored it as on, so every install starts with it off once; a later choice is kept.
     */
    private fun resetSessionAttention() {
        if (prefs.getInt(KEY_SESSION_ATTENTION_RESET, 0) >= SESSION_ATTENTION_RESET_VERSION) return
        prefs.remove(KEY_SESSION_ATTENTION)
        prefs.putInt(KEY_SESSION_ATTENTION_RESET, SESSION_ATTENTION_RESET_VERSION)
    }

    /**
     * How projects are listed was chosen on each server. The choice made on the server used last,
     * or else on any other, becomes the one of them all.
     */
    private fun migrateProjectList() {
        if (prefs.hasKey(KEY_PROJECT_SORT)) return
        val chosen = prefs.keys.filter { it.startsWith(PreferencesFolderPreferences.SORT_PREFIX) }
            .map { it.removePrefix(PreferencesFolderPreferences.SORT_PREFIX) }.sorted()
        val used = prefs.getStringOrNull(KEY_RECENT_SERVERS)?.split('\n').orEmpty()
        val server = used.firstOrNull { it in chosen } ?: chosen.firstOrNull() ?: return
        prefs.getStringOrNull(PreferencesFolderPreferences.SORT_PREFIX + server)?.let { prefs.putString(KEY_PROJECT_SORT, it) }
        prefs.putBoolean(KEY_TEMPORARY_PROJECTS, prefs.getBoolean(PreferencesFolderPreferences.SHOW_TEMPORARY_PREFIX + server, false))
        prefs.putBoolean(KEY_WORKTREE_PROJECTS, prefs.getBoolean(PreferencesFolderPreferences.SHOW_WORKTREES_PREFIX + server, false))
    }

    private fun <T : Enum<T>> choice(key: String, entries: List<T>, default: T): T =
        prefs.getStringOrNull(key)?.let { name -> entries.firstOrNull { it.name == name } } ?: default

    private fun count(key: String, choices: List<Int>, default: Int): Int = prefs.getInt(key, default).takeIf { it in choices } ?: default

    private fun textScale(role: TextRole, key: String): Float = prefs.getFloatOrNull(key)?.takeIf { it in role.range }?.let(role::scale) ?: 1f

    private fun read(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            theme = ThemeMode.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_THEME) } ?: defaults.theme,
            showReasoning = prefs.getBoolean(KEY_SHOW_REASONING, defaults.showReasoning),
            expandToolsByDefault = prefs.getBoolean(KEY_EXPAND_TOOLS, defaults.expandToolsByDefault),
            followRunningTools = prefs.getBoolean(KEY_FOLLOW_RUNNING, defaults.followRunningTools),
            liveThinking = prefs.getBoolean(KEY_LIVE_THINKING, defaults.liveThinking),
            liveShell = prefs.getBoolean(KEY_LIVE_SHELL, defaults.liveShell),
            liveEdits = prefs.getBoolean(KEY_LIVE_EDITS, defaults.liveEdits),
            liveReads = prefs.getBoolean(KEY_LIVE_READS, defaults.liveReads),
            liveOther = prefs.getBoolean(KEY_LIVE_OTHER, defaults.liveOther),
            showFullCommands = prefs.getBoolean(KEY_FULL_COMMANDS, defaults.showFullCommands),
            showToolDetails = prefs.getBoolean(KEY_TOOL_DETAILS, defaults.showToolDetails),
            toolMediaSize = ToolMediaSize.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_TOOL_MEDIA_SIZE) } ?: defaults.toolMediaSize,
            attachedImageSize = AttachedImageSize.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_ATTACHED_IMAGE_SIZE) }
                ?: defaults.attachedImageSize,
            outputPreviewLines = prefs.getInt(KEY_OUTPUT_LINES, defaults.outputPreviewLines)
                .takeIf { it in OUTPUT_LINE_CHOICES } ?: defaults.outputPreviewLines,
            liveOutputIntervalMs = prefs.getLong(KEY_LIVE_INTERVAL, defaults.liveOutputIntervalMs)
                .takeIf { it in LIVE_INTERVAL_CHOICES } ?: defaults.liveOutputIntervalMs,
            keepLiveStepsOpen = prefs.getBoolean(KEY_KEEP_LIVE_OPEN, defaults.keepLiveStepsOpen),
            chatTextScale = textScale(TextRole.Chat, KEY_TEXT_SCALE),
            // Before the separate sizes the chat size also applied to its code: it keeps it.
            codeTextScale = textScale(TextRole.Code, if (prefs.hasKey(KEY_CODE_TEXT_SCALE)) KEY_CODE_TEXT_SCALE else KEY_TEXT_SCALE),
            terminalTextScale = textScale(TextRole.Terminal, KEY_TERMINAL_TEXT_SCALE),
            interfaceTextScale = textScale(TextRole.Interface, KEY_INTERFACE_TEXT_SCALE),
            codeFont = MonoFont.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_CODE_FONT) } ?: defaults.codeFont,
            terminalFont = MonoFont.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_TERMINAL_FONT) } ?: defaults.terminalFont,
            terminalFontFile = prefs.getStringOrNull(KEY_TERMINAL_FONT_FILE),
            // Before the themes there was a "Colored markdown" switch, which used the OpenCode theme.
            openCodeTheme = (prefs.getStringOrNull(KEY_OPENCODE_THEME) ?: OPENCODE_THEME.takeIf { prefs.getBoolean(KEY_COLORED_MARKDOWN, false) })
                ?.takeIf { it in themes },
            showCost = prefs.getBoolean(KEY_SHOW_COST, defaults.showCost),
            replySources = prefs.getBoolean(KEY_REPLY_SOURCES, defaults.replySources),
            gitHubOnlySources = prefs.getBoolean(KEY_GITHUB_ONLY_SOURCES, defaults.gitHubOnlySources),
            sourcesOfferTime = choice(KEY_SOURCES_OFFER_TIME, SourcesOfferTime.entries, defaults.sourcesOfferTime),
            siteIcons = prefs.getBoolean(KEY_SITE_ICONS, defaults.siteIcons),
            chatHeaderLine = ChatHeaderLine.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_HEADER_LINE) } ?: defaults.chatHeaderLine,
            chatHeaderStyle = ChatHeaderStyle.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_HEADER_STYLE) } ?: defaults.chatHeaderStyle,
            headerOpens = HEADER_OPENS_CHOICES.firstOrNull { it.name == prefs.getStringOrNull(KEY_HEADER_OPENS) } ?: defaults.headerOpens,
            changedFileView = ChangedFileView.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_CHANGED_FILE_VIEW) } ?: defaults.changedFileView,
            chatSwipe = ChatSwipe.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_CHAT_SWIPE) }
                // Before the choice there was a switch: off stays off.
                ?: if (prefs.getBooleanOrNull(KEY_SWIPE_CHATS) == false) ChatSwipe.Off else defaults.chatSwipe,
            swipeSensitivity = SwipeSensitivity.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_SWIPE_SENSITIVITY) }
                ?: defaults.swipeSensitivity,
            chatFastScroll = prefs.getBoolean(KEY_CHAT_FAST_SCROLL, defaults.chatFastScroll),
            chatPromptToolbar = prefs.getBoolean(KEY_CHAT_PROMPT_TOOLBAR, defaults.chatPromptToolbar),
            chatPromptArrowsAtBottom = prefs.getBoolean(KEY_CHAT_PROMPT_ARROWS_BOTTOM, defaults.chatPromptArrowsAtBottom),
            chatPromptIndex = prefs.getBoolean(KEY_CHAT_PROMPT_INDEX, defaults.chatPromptIndex),
            chatPromptPosition = prefs.getBoolean(KEY_CHAT_PROMPT_POSITION, defaults.chatPromptPosition),
            chatPromptIndexEnd = prefs.getBoolean(KEY_CHAT_PROMPT_INDEX_END, defaults.chatPromptIndexEnd),
            chatPromptJumpLatest = prefs.getBoolean(KEY_CHAT_PROMPT_JUMP_LATEST, defaults.chatPromptJumpLatest),
            chatPromptHideIdle = prefs.getBoolean(KEY_CHAT_PROMPT_HIDE_IDLE, defaults.chatPromptHideIdle),
            // A value out of range or off a step (edited, or from another version) becomes the nearest offered.
            chatPromptHideIdleMs = promptHideIdleMs(prefs.getLong(KEY_CHAT_PROMPT_HIDE_IDLE_MS, defaults.chatPromptHideIdleMs)),
            showRunningWorkInList = prefs.getBoolean(KEY_RUNNING_IN_LIST, defaults.showRunningWorkInList),
            projectCards = prefs.getBoolean(KEY_PROJECT_CARDS, defaults.projectCards),
            projectIcons = prefs.getBoolean(KEY_PROJECT_ICONS, defaults.projectIcons),
            confirmStopCommand = prefs.getBoolean(KEY_CONFIRM_STOP, defaults.confirmStopCommand),
            unreadSessions = UnreadSessions.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_UNREAD_SESSIONS) }
                ?: defaults.unreadSessions,
            sessionListView = SessionListView.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_SESSION_LIST_VIEW) }
                ?: defaults.sessionListView,
            sessionAttention = prefs.getBoolean(KEY_SESSION_ATTENTION, defaults.sessionAttention),
            sessionShortcuts = prefs.getStringOrNull(KEY_SESSION_SHORTCUTS)?.split(',')
                ?.mapNotNull { name -> SessionShortcut.entries.firstOrNull { it.name == name } }
                ?.distinct() ?: defaults.sessionShortcuts,
            selectionMenu = prefs.getStringOrNull(KEY_SELECTION_MENU)?.split(',')
                ?.mapNotNull(SelectionMenuItem::of)
                ?.distinct() ?: defaults.selectionMenu,
            runningChips = prefs.getBoolean(KEY_RUNNING_CHIPS, defaults.runningChips),
            compactRunningChips = prefs.getBoolean(KEY_COMPACT_RUNNING_CHIPS, defaults.compactRunningChips),
            agentColorOutline = prefs.getBoolean(KEY_AGENT_OUTLINE, defaults.agentColorOutline),
            hideKeyboardAfterSend = prefs.getBoolean(KEY_HIDE_KEYBOARD_AFTER_SEND, defaults.hideKeyboardAfterSend),
            composerReading = ComposerReading.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_COMPOSER_READING) }
                ?: defaults.composerReading,
            fullScreenOnScroll = prefs.getBoolean(KEY_FULL_SCREEN_ON_SCROLL, defaults.fullScreenOnScroll),
            openKeyboardAfterUndo = prefs.getBoolean(KEY_OPEN_KEYBOARD_AFTER_UNDO, defaults.openKeyboardAfterUndo),
            dictation = prefs.getBoolean(KEY_DICTATION, defaults.dictation),
            voiceEngine = VoiceEngine.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_VOICE_ENGINE) } ?: defaults.voiceEngine,
            sttProvider = SttProvider.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_STT_PROVIDER) } ?: defaults.sttProvider,
            sttModels = SttProvider.entries.mapNotNull { provider ->
                prefs.getStringOrNull(KEY_STT_MODEL + provider.name)?.trim()?.takeIf { it.isNotEmpty() }?.let { provider to it }
            }.toMap(),
            sttBaseUrl = prefs.getString(KEY_STT_BASE_URL, defaults.sttBaseUrl),
            sttLanguageHint = prefs.getBoolean(KEY_STT_LANGUAGE, defaults.sttLanguageHint),
            voiceRecordingStyle = VoiceRecordingStyle.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_VOICE_STYLE) }
                ?: defaults.voiceRecordingStyle,
            voiceHoldToRecord = prefs.getBoolean(KEY_VOICE_HOLD, defaults.voiceHoldToRecord),
            selectionApply = SelectionApply.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_SELECTION_APPLY) }
                ?: defaults.selectionApply,
            closeModelPickerOnSelect = prefs.getBoolean(KEY_CLOSE_MODEL_PICKER, defaults.closeModelPickerOnSelect),
            newChatModel = NewChatModel.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_NEW_CHAT_MODEL) }
                ?: defaults.newChatModel,
            showInShareMenu = prefs.getBoolean(KEY_SHARE_MENU, defaults.showInShareMenu),
            shareOpens = ShareOpens.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_SHARE_OPENS) } ?: defaults.shareOpens,
            groupActivity = prefs.getBoolean(KEY_GROUP_ACTIVITY, defaults.groupActivity),
            groupThoughts = prefs.getBoolean(KEY_GROUP_THOUGHTS, defaults.groupThoughts),
            questionsCollapsed = prefs.getBoolean(KEY_QUESTIONS_COLLAPSED, defaults.questionsCollapsed),
            permissionsCollapsed = prefs.getBoolean(KEY_PERMISSIONS_COLLAPSED, defaults.permissionsCollapsed),
            notifications = prefs.getBoolean(KEY_NOTIFICATIONS, defaults.notifications),
            notifyPermissions = prefs.getBoolean(KEY_NOTIFY_PERMISSIONS, defaults.notifyPermissions),
            notifyQuestions = prefs.getBoolean(KEY_NOTIFY_QUESTIONS, defaults.notifyQuestions),
            notifyFinished = prefs.getBoolean(KEY_NOTIFY_FINISHED, defaults.notifyFinished),
            notificationsIntroShown = prefs.getBoolean(KEY_NOTIFICATIONS_INTRO, defaults.notificationsIntroShown),
            terminalOpenKeyboard = prefs.getBoolean(KEY_TERMINAL_KEYBOARD, defaults.terminalOpenKeyboard),
            terminalFullscreenByDefault = prefs.getBoolean(KEY_TERMINAL_FULLSCREEN, defaults.terminalFullscreenByDefault),
            splitView = prefs.getBoolean(KEY_SPLIT_VIEW, defaults.splitView),
            listPaneHandle = prefs.getBoolean(KEY_LIST_PANE_HANDLE, defaults.listPaneHandle),
            updateNotice = UpdateNoticeStyle.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_UPDATE_NOTICE) }
                // Before the choice there was a switch: off stays off.
                ?: if (prefs.getBooleanOrNull(KEY_CHECK_UPDATES) == false) UpdateNoticeStyle.Off else defaults.updateNotice,
            whatsNewButton = prefs.getBoolean(KEY_WHATS_NEW_BUTTON, defaults.whatsNewButton),
            betaFeatures = prefs.getBoolean(KEY_BETA_FEATURES, defaults.betaFeatures),
            backShowsList = prefs.getBoolean(KEY_BACK_SHOWS_LIST, defaults.backShowsList),
            unfoldedLayout = UnfoldedLayout.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_UNFOLDED_LAYOUT) } ?: defaults.unfoldedLayout,
            unfoldOpenChat = UnfoldChat.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_UNFOLD_OPEN_CHAT) } ?: defaults.unfoldOpenChat,
            foldOpenChat = FoldChat.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_FOLD_OPEN_CHAT) } ?: defaults.foldOpenChat,
            listSwipe = prefs.getBoolean(KEY_LIST_SWIPE, defaults.listSwipe),
            showEditMarks = prefs.getBoolean(KEY_EDIT_MARKS, defaults.showEditMarks),
            settingsStyle = SettingsStyle.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_SETTINGS_STYLE) } ?: defaults.settingsStyle,
            developerMode = prefs.getBoolean(KEY_NERD_MODE, defaults.developerMode),
            settingsPreviewFraction = prefs.getFloatOrNull(KEY_PREVIEW_FRACTION)?.takeIf { it in 0f..1f },
            appLock = prefs.getBoolean(KEY_APP_LOCK, defaults.appLock),
            appLockAfterMinutes = prefs.getInt(KEY_APP_LOCK_MINUTES, defaults.appLockAfterMinutes)
                .takeIf { it in 0..APP_LOCK_MAX_MINUTES } ?: defaults.appLockAfterMinutes,
            appLockOnLeave = prefs.getBoolean(KEY_APP_LOCK_ON_LEAVE, defaults.appLockOnLeave),
            appLockOnScreenOff = prefs.getBoolean(KEY_APP_LOCK_ON_SCREEN_OFF, defaults.appLockOnScreenOff),
            appLockScreenOffMinutes = prefs.getInt(KEY_APP_LOCK_SCREEN_OFF_MINUTES, defaults.appLockScreenOffMinutes)
                .takeIf { it in 0..APP_LOCK_MAX_MINUTES } ?: defaults.appLockScreenOffMinutes,
            appLockTrustedWifi = prefs.getStringOrNull(KEY_APP_LOCK_TRUSTED_WIFI)?.let { stored ->
                try {
                    Json.decodeFromString(ListSerializer(String.serializer()), stored).distinct()
                } catch (_: IllegalArgumentException) {
                    null
                }
            } ?: defaults.appLockTrustedWifi,
            appLockTrustLocalServer = prefs.getBoolean(KEY_APP_LOCK_TRUST_LOCAL_SERVER, defaults.appLockTrustLocalServer),
            projectSort = choice(KEY_PROJECT_SORT, ProjectSort.entries, defaults.projectSort),
            assistantSource = choice(KEY_ASSISTANT_SOURCE, AssistantSource.entries, defaults.assistantSource),
            sendWhileBusy = choice(KEY_SEND_WHILE_BUSY, PromptDelivery.entries, defaults.sendWhileBusy),
            imageQuality = choice(KEY_IMAGE_QUALITY, ImageQuality.entries, defaults.imageQuality),
            usagePeriod = choice(KEY_USAGE_PERIOD, UsagePeriod.entries, defaults.usagePeriod),
            sessionDates = choice(KEY_SESSION_DATES, SessionDates.entries, defaults.sessionDates),
            mediaFilter = choice(KEY_MEDIA_FILTER, MediaFilter.entries, defaults.mediaFilter),
            showTemporaryProjects = prefs.getBoolean(KEY_TEMPORARY_PROJECTS, defaults.showTemporaryProjects),
            showWorktreeProjects = prefs.getBoolean(KEY_WORKTREE_PROJECTS, defaults.showWorktreeProjects),
            wrapFileLines = prefs.getBoolean(KEY_WRAP_FILE_LINES, defaults.wrapFileLines),
            showHiddenFiles = prefs.getBoolean(KEY_SHOW_HIDDEN_FILES, defaults.showHiddenFiles),
            joinSingleFolders = prefs.getBoolean(KEY_JOIN_SINGLE_FOLDERS, defaults.joinSingleFolders),
            onlyUnreadSessions = prefs.getBoolean(KEY_ONLY_UNREAD, defaults.onlyUnreadSessions),
            archivedSessionsToo = prefs.getBoolean(KEY_ARCHIVED_TOO, defaults.archivedSessionsToo),
            connectedServers = count(KEY_CONNECTED_SERVERS, CONNECTED_SERVER_CHOICES, defaults.connectedServers),
            diffPreviewLines = count(KEY_DIFF_LINES, DIFF_LINE_CHOICES, defaults.diffPreviewLines),
            maxProjectCards = count(KEY_MAX_PROJECT_CARDS, PROJECT_CARD_CHOICES, defaults.maxProjectCards),
            undoSeconds = count(KEY_UNDO_SECONDS, UNDO_SECONDS_CHOICES, defaults.undoSeconds),
            voiceMaxMinutes = count(KEY_VOICE_MINUTES, VOICE_MINUTE_CHOICES, defaults.voiceMaxMinutes),
            recentModels = count(KEY_RECENT_MODELS, RECENT_COUNT_CHOICES, defaults.recentModels),
            recentFolders = count(KEY_RECENT_FOLDERS, RECENT_COUNT_CHOICES, defaults.recentFolders),
            widgetSessions = count(KEY_WIDGET_SESSIONS, WIDGET_SESSION_CHOICES, defaults.widgetSessions),
            updateCheckHours = count(KEY_UPDATE_HOURS, UPDATE_HOUR_CHOICES, defaults.updateCheckHours),
            fastScrollHideMs = prefs.getLong(KEY_FAST_SCROLL_HIDE, defaults.fastScrollHideMs)
                .takeIf { it in FAST_SCROLL_HIDE_CHOICES } ?: defaults.fastScrollHideMs,
            assistantButton = !prefs.getBoolean(KEY_ASSISTANT_HIDDEN, !defaults.assistantButton),
            listPaneFraction = prefs.getFloatOrNull(KEY_LIST_PANE_FRACTION)?.takeIf { it in 0.05f..0.95f },
            terminalKeys = prefs.getStringOrNull(KEY_TERMINAL_KEYS)?.let { stored ->
                try {
                    Json.decodeFromString(KeyRows, stored)
                } catch (_: IllegalArgumentException) {
                    null
                }
            },
        )
    }

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_SHOW_REASONING = "show_reasoning"
        const val KEY_EXPAND_TOOLS = "expand_tools_by_default"
        const val KEY_FOLLOW_RUNNING = "follow_running_tools"
        const val KEY_LIVE_THINKING = "live_thinking"
        const val KEY_LIVE_SHELL = "live_shell"
        const val KEY_LIVE_EDITS = "live_edits"
        const val KEY_LIVE_READS = "live_reads"
        const val KEY_LIVE_OTHER = "live_other"
        const val KEY_FULL_COMMANDS = "show_full_commands"
        const val KEY_TOOL_DETAILS = "show_tool_details"
        const val KEY_TOOL_MEDIA_SIZE = "tool_media_size"
        const val KEY_ATTACHED_IMAGE_SIZE = "attached_image_size"
        const val KEY_OUTPUT_LINES = "output_preview_lines"
        const val KEY_LIVE_INTERVAL = "live_output_interval_ms"
        const val KEY_KEEP_LIVE_OPEN = "keep_live_steps_open"
        const val KEY_TEXT_SCALE = "chat_text_scale"
        const val KEY_CODE_TEXT_SCALE = "code_text_scale"
        const val KEY_TERMINAL_TEXT_SCALE = "terminal_text_scale"
        const val KEY_INTERFACE_TEXT_SCALE = "interface_text_scale"
        const val KEY_CODE_FONT = "code_font"
        const val KEY_TERMINAL_FONT = "terminal_font"
        const val KEY_TERMINAL_FONT_FILE = "terminal_font_file"
        const val KEY_OPENCODE_THEME = "opencode_theme"

        /** The former "Colored markdown" switch; true reads as [OPENCODE_THEME] until a theme is written. */
        const val KEY_COLORED_MARKDOWN = "colored_markdown"

        /** Id of OpenCode's default theme, the colors of the former switch. */
        const val OPENCODE_THEME = "opencode"
        const val KEY_SHOW_COST = "show_cost"
        const val KEY_REPLY_SOURCES = "reply_sources"
        const val KEY_GITHUB_ONLY_SOURCES = "github_only_sources"
        const val KEY_SOURCES_OFFER_TIME = "sources_offer_time"
        const val KEY_SITE_ICONS = "site_icons"
        const val KEY_HEADER_LINE = "chat_header_line"
        const val KEY_HEADER_OPENS = "chat_header_opens"
        const val KEY_CHANGED_FILE_VIEW = "changed_file_view"
        const val KEY_HEADER_STYLE = "chat_header_style"

        /** The former "Swipe between chats" switch; false reads as [ChatSwipe.Off] until a choice is written. */
        const val KEY_SWIPE_CHATS = "swipe_between_chats"
        const val KEY_CHAT_SWIPE = "chat_swipe"
        const val KEY_SWIPE_SENSITIVITY = "swipe_sensitivity"
        const val KEY_CHAT_FAST_SCROLL = "chat_fast_scroll"
        const val KEY_CHAT_PROMPT_TOOLBAR = "chat_prompt_toolbar"
        const val KEY_CHAT_PROMPT_ARROWS_BOTTOM = "chat_prompt_arrows_bottom"
        const val KEY_CHAT_PROMPT_INDEX = "chat_prompt_index"
        const val KEY_CHAT_PROMPT_POSITION = "chat_prompt_position"
        const val KEY_CHAT_PROMPT_INDEX_END = "chat_prompt_index_end"
        const val KEY_CHAT_PROMPT_JUMP_LATEST = "chat_prompt_jump_latest"
        const val KEY_CHAT_PROMPT_HIDE_IDLE = "chat_prompt_hide_idle"
        const val KEY_CHAT_PROMPT_HIDE_IDLE_MS = "chat_prompt_hide_idle_ms"
        const val KEY_COMPACT_RUNNING_CHIPS = "compact_running_chips"
        const val KEY_BOTTOM_ROW_DEFAULTS = "bottom_row_defaults"
        const val BOTTOM_ROW_DEFAULTS_VERSION = 3
        const val KEY_RUNNING_IN_LIST = "show_running_work_in_list"
        const val KEY_PROJECT_CARDS = "project_cards"
        const val KEY_PROJECT_ICONS = "project_icons"
        const val KEY_CONFIRM_STOP = "confirm_stop_command"
        const val KEY_UNREAD_SESSIONS = "unread_sessions"
        const val KEY_SESSION_LIST_VIEW = "session_list_view"
        const val KEY_SESSION_ATTENTION = "session_attention"
        const val KEY_SESSION_ATTENTION_RESET = "session_attention_reset"
        const val SESSION_ATTENTION_RESET_VERSION = 1
        const val KEY_SESSION_SHORTCUTS = "session_shortcuts"
        const val KEY_SELECTION_MENU = "selection_menu"
        const val KEY_RUNNING_CHIPS = "running_chips"
        const val KEY_AGENT_OUTLINE = "agent_color_outline"
        const val KEY_HIDE_KEYBOARD_AFTER_SEND = "hide_keyboard_after_send"
        const val KEY_COMPOSER_READING = "composer_reading"
        const val KEY_FULL_SCREEN_ON_SCROLL = "full_screen_on_scroll"
        const val KEY_OPEN_KEYBOARD_AFTER_UNDO = "open_keyboard_after_undo"
        const val KEY_DICTATION = "dictation"
        const val KEY_VOICE_ENGINE = "voice_engine"
        const val KEY_STT_PROVIDER = "stt_provider"

        /** Followed by the provider's name, one key per provider. */
        const val KEY_STT_MODEL = "stt_model_"
        const val KEY_STT_BASE_URL = "stt_base_url"
        const val KEY_STT_LANGUAGE = "stt_language_hint"
        const val KEY_VOICE_STYLE = "voice_recording_style"
        const val KEY_VOICE_HOLD = "voice_hold_to_record"
        const val KEY_SELECTION_APPLY = "selection_apply"
        const val KEY_CLOSE_MODEL_PICKER = "close_model_picker_on_select"
        const val KEY_NEW_CHAT_MODEL = "new_chat_model"
        const val KEY_SHARE_MENU = "show_in_share_menu"
        const val KEY_SHARE_OPENS = "share_opens"
        const val KEY_GROUP_ACTIVITY = "group_activity"
        const val KEY_GROUP_THOUGHTS = "group_thoughts"
        const val KEY_QUESTIONS_COLLAPSED = "questions_collapsed"
        const val KEY_PERMISSIONS_COLLAPSED = "permissions_collapsed"
        const val KEY_NOTIFICATIONS = "notifications"
        const val KEY_NOTIFY_PERMISSIONS = "notify_permissions"
        const val KEY_NOTIFY_QUESTIONS = "notify_questions"
        const val KEY_NOTIFY_FINISHED = "notify_finished"
        const val KEY_NOTIFICATIONS_INTRO = "notifications_intro_shown"
        const val KEY_TERMINAL_KEYS = "terminal_keys"
        const val KEY_TERMINAL_KEYBOARD = "terminal_open_keyboard"
        const val KEY_TERMINAL_FULLSCREEN = "terminal_fullscreen"
        const val KEY_SPLIT_VIEW = "split_view"
        const val KEY_LIST_PANE_FRACTION = "list_pane_fraction"
        const val KEY_LIST_PANE_HANDLE = "list_pane_handle"
        const val KEY_CHECK_UPDATES = "check_for_updates"
        const val KEY_UPDATE_NOTICE = "update_notice"
        const val KEY_WHATS_NEW_BUTTON = "whats_new_button"
        const val KEY_BETA_FEATURES = "beta_features"
        const val KEY_APP_LOCK = "app_lock"
        const val KEY_APP_LOCK_MINUTES = "app_lock_after_minutes"
        const val KEY_APP_LOCK_ON_LEAVE = "app_lock_on_leave"
        const val KEY_APP_LOCK_ON_SCREEN_OFF = "app_lock_on_screen_off"
        const val KEY_APP_LOCK_SCREEN_OFF_MINUTES = "app_lock_screen_off_minutes"
        const val KEY_APP_LOCK_TRUSTED_WIFI = "app_lock_trusted_wifi"
        const val KEY_APP_LOCK_TRUST_LOCAL_SERVER = "app_lock_trust_local_server"
        const val KEY_BACK_SHOWS_LIST = "back_shows_list"
        const val KEY_UNFOLDED_LAYOUT = "unfolded_layout"
        const val KEY_UNFOLD_OPEN_CHAT = "unfold_open_chat"
        const val KEY_FOLD_OPEN_CHAT = "fold_open_chat"
        const val KEY_LIST_SWIPE = "list_swipe"
        const val KEY_EDIT_MARKS = "settings_edit_marks"
        const val KEY_SETTINGS_STYLE = "settings_style"
        const val KEY_NERD_MODE = "settings_developer_mode"
        const val KEY_PREVIEW_FRACTION = "settings_preview_fraction"
        const val KEY_PROJECT_SORT = "project_sort"
        const val KEY_ASSISTANT_SOURCE = "assistant_source"
        const val KEY_SEND_WHILE_BUSY = "send_while_busy"
        const val KEY_IMAGE_QUALITY = "image_quality"
        const val KEY_USAGE_PERIOD = "usage_period"
        const val KEY_SESSION_DATES = "session_dates"
        const val KEY_MEDIA_FILTER = "media_filter"
        const val KEY_TEMPORARY_PROJECTS = "project_show_temporary"
        const val KEY_WORKTREE_PROJECTS = "project_show_worktrees"
        const val KEY_WRAP_FILE_LINES = "wrap_file_lines"
        const val KEY_SHOW_HIDDEN_FILES = "show_hidden_files"
        const val KEY_JOIN_SINGLE_FOLDERS = "join_single_folders"
        const val KEY_ONLY_UNREAD = "only_unread_sessions"
        const val KEY_ARCHIVED_TOO = "archived_sessions_too"
        const val KEY_CONNECTED_SERVERS = "connected_servers"
        const val KEY_DIFF_LINES = "diff_preview_lines"
        const val KEY_MAX_PROJECT_CARDS = "max_project_cards"
        const val KEY_UNDO_SECONDS = "undo_seconds"
        const val KEY_VOICE_MINUTES = "voice_max_minutes"
        const val KEY_RECENT_MODELS = "recent_models"
        const val KEY_RECENT_FOLDERS = "recent_folders"
        const val KEY_WIDGET_SESSIONS = "widget_sessions"
        const val KEY_UPDATE_HOURS = "update_check_hours"
        const val KEY_FAST_SCROLL_HIDE = "fast_scroll_hide_ms"

        /** True once the X of the button was tapped. */
        const val KEY_ASSISTANT_HIDDEN = "assistant_shortcut_hidden"
        const val KEY_RECENT_SERVERS = "recent_servers"
        val KeyRows = ListSerializer(ListSerializer(String.serializer()))
    }
}
