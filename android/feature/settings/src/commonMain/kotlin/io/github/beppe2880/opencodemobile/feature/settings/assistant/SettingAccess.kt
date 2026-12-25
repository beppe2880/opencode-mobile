package io.github.beppe2880.opencodemobile.feature.settings.assistant

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AppTextAction
import io.github.beppe2880.opencodemobile.core.domain.AssistantSource
import io.github.beppe2880.opencodemobile.core.domain.AttachedImageSize
import io.github.beppe2880.opencodemobile.core.domain.CONNECTED_SERVER_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.ChangedFileView
import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderStyle
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.ComposerReading
import io.github.beppe2880.opencodemobile.core.domain.DIFF_LINE_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.FAST_SCROLL_HIDE_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.FoldChat
import io.github.beppe2880.opencodemobile.core.domain.HEADER_OPENS_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.ImageQuality
import io.github.beppe2880.opencodemobile.core.domain.LIST_PANE_FRACTION_RANGE
import io.github.beppe2880.opencodemobile.core.domain.LIVE_INTERVAL_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.MediaFilter
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.OUTPUT_LINE_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.PROJECT_CARD_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.PROMPT_HIDE_IDLE_RANGE_MS
import io.github.beppe2880.opencodemobile.core.domain.PROMPT_HIDE_IDLE_STEP_MS
import io.github.beppe2880.opencodemobile.core.domain.ProjectSort
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.RECENT_COUNT_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction
import io.github.beppe2880.opencodemobile.core.domain.SelectionApply
import io.github.beppe2880.opencodemobile.core.domain.SessionDates
import io.github.beppe2880.opencodemobile.core.domain.SessionListView
import io.github.beppe2880.opencodemobile.core.domain.SessionShortcut
import io.github.beppe2880.opencodemobile.core.domain.SettingsStyle
import io.github.beppe2880.opencodemobile.core.domain.ShareOpens
import io.github.beppe2880.opencodemobile.core.domain.SourcesOfferTime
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
import io.github.beppe2880.opencodemobile.core.domain.VoiceRecordingStyle
import io.github.beppe2880.opencodemobile.core.domain.WIDGET_SESSION_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.commonTextScale
import io.github.beppe2880.opencodemobile.core.domain.textScale
import io.github.beppe2880.opencodemobile.core.domain.withTextScale
import io.github.beppe2880.opencodemobile.core.ui.platform.sessionNotificationsSupported
import io.github.beppe2880.opencodemobile.core.ui.selection.labelRes
import io.github.beppe2880.opencodemobile.core.ui.selection.supported
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.theme.OpenCodeThemes
import io.github.beppe2880.opencodemobile.feature.settings.customize.PreviewSize
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.customize.labelRes
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_source_agent
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_source_key
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_attached_image_size_thumbnails
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_changed_files_diff
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_changed_files_full
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_composer_reading_one_line
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_composer_reading_two_rows
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_fold_open_chat_keep
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_fold_open_chat_list
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_system
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_line_all
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_line_branch
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_line_folder
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_opens_folder
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_opens_session
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_style_full
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_style_icons
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_style_short
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_image_quality_compressed
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_image_quality_optimized
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_image_quality_original
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_media_all
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_media_audio
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_media_documents
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_media_images
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_media_links
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_media_videos
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_new_chat_model_last
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_new_chat_model_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_opencode_theme_none
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_project_order_name
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_project_order_recent
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_project_order_used
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_hide_idle_delay_value
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_refresh_fast
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_refresh_fastest
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_refresh_normal
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_refresh_slow
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_apply_next
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_apply_now
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_send_queue
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_send_steer
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_dates_any
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_list_view_all
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_list_view_attention
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_share_opens_choose
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_share_opens_new
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_shortcut_archive
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_shortcut_delete
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_shortcut_mute
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_shortcut_pin
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_shortcut_read
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_shortcut_rename
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_sources_offer_automatic
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_sources_offer_never
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_sources_offer_seconds
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_style_list
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_style_preview
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_off
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_on
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_text_custom
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_chats_drawer
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_chats_off
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_chats_switch
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_sensitivity_high
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_sensitivity_low
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_sensitivity_medium
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_default
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_size_value
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_media_size_hidden
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_media_size_large
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_media_size_medium
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_media_size_small
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfold_open_chat_beside
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfold_open_chat_full
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfolded_layout_panel
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfolded_layout_side
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unread_sessions_dot
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unread_sessions_group
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unread_sessions_off
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_style_compact
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_style_waveform
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_month
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_today
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_week
import org.jetbrains.compose.resources.StringResource
import kotlin.math.roundToInt

/** Why the assistant neither sees nor changes a setting. */
enum class Exclusion {
    /** The app lock: who can open the app is only decided by hand. */
    Security,

    /** API keys, the address and the account they belong to, and where the voice is sent. */
    Credentials,

    /** Needs a permission or a screen of the system. */
    System,

    /** A button or a layout made by hand, not a value to choose. */
    NotAValue,
}

/** What the assistant can do with a setting. */
sealed interface SettingAccess {
    data class Excluded(val why: Exclusion) : SettingAccess

    /**
     * A setting with [values] it can take, as short ids: the same ids go to the model, come back
     * from it and are checked before anything changes.
     */
    class Editable(
        val values: SettingValues,
        /** The id of the current value; one that is not in [values] when the user made it by hand. */
        val read: (AppSettings) -> String,
        /** The settings with the value of this id; null when the id is not an allowed value. */
        val write: (AppSettings, String) -> AppSettings?,
        /** The value of this id as Settings names it, in parts shown one after the other. */
        val label: (String) -> List<UiText>,
        /** The settings with exactly the value [from] has, whether or not it has an id: what Undo needs. */
        val restore: (settings: AppSettings, from: AppSettings) -> AppSettings,
    ) : SettingAccess
}

sealed interface SettingValues {
    data class OneOf(val ids: List<String>) : SettingValues

    /** Whole numbers from [min] to [max], [step] apart, in [unit]; [extra] are ids besides them. */
    data class Range(val min: Int, val max: Int, val step: Int, val unit: String, val extra: List<String> = emptyList()) : SettingValues {
        operator fun contains(value: Int): Boolean = value in min..max && (value - min) % step == 0
    }

    /** Any of [ids] without repeats, in order, separated by commas; [NONE] for none of them. */
    data class Several(val ids: List<String>) : SettingValues
}

internal const val NONE = "none"
internal const val DEFAULT = "default"

/** A value made by hand that has no id. What it is stays on the device: it can be the name of a file. */
internal const val CUSTOM = "custom"

/**
 * How the assistant reads and changes this setting. Exhaustive on purpose: a new [SettingOption]
 * does not compile until it is offered or excluded, and a test checks that each one changes
 * exactly its own fields.
 */
val SettingOption.access: SettingAccess
    get() = when (this) {
        SettingOption.Theme -> choice(ThemeMode.entries, { it.labelRes }, { it.theme }) { copy(theme = it) }
        SettingOption.OpenCodeTheme -> openCodeTheme
        SettingOption.TextSize -> percent(
            TextRole.entries.maxOf { it.range.start }..TextRole.entries.minOf { it.range.endInclusive },
            { it.commonTextScale },
            { settings, from -> TextRole.entries.fold(settings) { s, role -> s.withRawScale(role, from.textScale(role)) } },
        ) { withTextScale(it) }
        SettingOption.ChatTextSize -> textSize(TextRole.Chat)
        SettingOption.CodeTextSize -> textSize(TextRole.Code)
        SettingOption.CodeFont -> choice(MonoFont.entries, { it.name }, { it.uiLabel }, { it.codeFont }) { copy(codeFont = it) }
        SettingOption.TerminalTextSize -> textSize(TextRole.Terminal)
        SettingOption.TerminalFont -> terminalFont
        SettingOption.InterfaceTextSize -> textSize(TextRole.Interface)
        SettingOption.ResetText -> SettingAccess.Excluded(Exclusion.NotAValue)
        SettingOption.Language -> SettingAccess.Excluded(Exclusion.System)
        SettingOption.HeaderLine -> choice(
            ChatHeaderLine.entries,
            {
                when (it) {
                    ChatHeaderLine.FolderBranchFiles -> Res.string.settings_header_line_all
                    ChatHeaderLine.BranchFiles -> Res.string.settings_header_line_branch
                    ChatHeaderLine.Folder -> Res.string.settings_header_line_folder
                }
            },
            { it.chatHeaderLine },
        ) { copy(chatHeaderLine = it) }
        SettingOption.HeaderStyle -> choice(
            ChatHeaderStyle.entries,
            {
                when (it) {
                    ChatHeaderStyle.Icons -> Res.string.settings_header_style_icons
                    ChatHeaderStyle.Short -> Res.string.settings_header_style_short
                    ChatHeaderStyle.Full -> Res.string.settings_header_style_full
                }
            },
            { it.chatHeaderStyle },
        ) { copy(chatHeaderStyle = it) }
        SettingOption.HeaderOpens -> choice(
            HEADER_OPENS_CHOICES,
            { if (it == ChangesScope.Folder) Res.string.settings_header_opens_folder else Res.string.settings_header_opens_session },
            { it.headerOpens },
        ) { copy(headerOpens = it) }
        SettingOption.ChangedFiles -> choice(
            ChangedFileView.entries,
            {
                when (it) {
                    ChangedFileView.Diff -> Res.string.settings_changed_files_diff
                    ChangedFileView.FullFile -> Res.string.settings_changed_files_full
                }
            },
            { it.changedFileView },
        ) { copy(changedFileView = it) }
        SettingOption.ShowReasoning -> toggle({ it.showReasoning }) { copy(showReasoning = it) }
        SettingOption.GroupThoughts -> toggle({ it.groupThoughts }) { copy(groupThoughts = it) }
        SettingOption.GroupActivity -> toggle({ it.groupActivity }) { copy(groupActivity = it) }
        SettingOption.ExpandTools -> toggle({ it.expandToolsByDefault }) { copy(expandToolsByDefault = it) }
        SettingOption.ToolDetails -> toggle({ it.showToolDetails }) { copy(showToolDetails = it) }
        SettingOption.FullCommands -> toggle({ it.showFullCommands }) { copy(showFullCommands = it) }
        SettingOption.ToolMediaSize -> choice(
            ToolMediaSize.entries,
            {
                when (it) {
                    ToolMediaSize.Hidden -> Res.string.settings_tool_media_size_hidden
                    ToolMediaSize.Small -> Res.string.settings_tool_media_size_small
                    ToolMediaSize.Medium -> Res.string.settings_tool_media_size_medium
                    ToolMediaSize.Large -> Res.string.settings_tool_media_size_large
                }
            },
            { it.toolMediaSize },
        ) { copy(toolMediaSize = it) }
        SettingOption.AttachedImageSize -> choice(
            AttachedImageSize.entries,
            {
                when (it) {
                    AttachedImageSize.Thumbnails -> Res.string.settings_attached_image_size_thumbnails
                    AttachedImageSize.Small -> Res.string.settings_tool_media_size_small
                    AttachedImageSize.Medium -> Res.string.settings_tool_media_size_medium
                    AttachedImageSize.Large -> Res.string.settings_tool_media_size_large
                }
            },
            { it.attachedImageSize },
        ) { copy(attachedImageSize = it) }
        SettingOption.OutputLines -> choice(OUTPUT_LINE_CHOICES, { it.toString() }, { UiText.Raw(it.toString()) }, { it.outputPreviewLines }) {
            copy(outputPreviewLines = it)
        }
        SettingOption.ShowCost -> toggle({ it.showCost }) { copy(showCost = it) }
        SettingOption.PermissionsCollapsed -> toggle({ it.permissionsCollapsed }) { copy(permissionsCollapsed = it) }
        SettingOption.QuestionsCollapsed -> toggle({ it.questionsCollapsed }) { copy(questionsCollapsed = it) }
        SettingOption.RunningChips -> toggle({ it.runningChips }) { copy(runningChips = it) }
        SettingOption.CompactRunningChips -> toggle({ it.compactRunningChips }) { copy(compactRunningChips = it) }
        SettingOption.ConfirmStop -> toggle({ it.confirmStopCommand }) { copy(confirmStopCommand = it) }
        SettingOption.FollowRunning -> toggle({ it.followRunningTools }) { copy(followRunningTools = it) }
        SettingOption.KeepLiveOpen -> toggle({ it.keepLiveStepsOpen }) { copy(keepLiveStepsOpen = it) }
        SettingOption.LiveThinking -> toggle({ it.liveThinking }) { copy(liveThinking = it) }
        SettingOption.LiveShell -> toggle({ it.liveShell }) { copy(liveShell = it) }
        SettingOption.LiveInterval -> choice(
            LIVE_INTERVAL_CHOICES,
            { it.toString() },
            { UiText.Resource(LIVE_INTERVAL_LABELS[LIVE_INTERVAL_CHOICES.indexOf(it)]) },
            { it.liveOutputIntervalMs },
        ) { copy(liveOutputIntervalMs = it) }
        SettingOption.LiveEdits -> toggle({ it.liveEdits }) { copy(liveEdits = it) }
        SettingOption.LiveReads -> toggle({ it.liveReads }) { copy(liveReads = it) }
        SettingOption.LiveOther -> toggle({ it.liveOther }) { copy(liveOther = it) }
        SettingOption.AgentOutline -> toggle({ it.agentColorOutline }) { copy(agentColorOutline = it) }
        SettingOption.HideKeyboardAfterSend -> toggle({ it.hideKeyboardAfterSend }) { copy(hideKeyboardAfterSend = it) }
        SettingOption.ComposerReading -> choice(
            ComposerReading.entries,
            {
                when (it) {
                    ComposerReading.OneLine -> Res.string.settings_composer_reading_one_line
                    ComposerReading.TwoRows -> Res.string.settings_composer_reading_two_rows
                }
            },
            { it.composerReading },
        ) { copy(composerReading = it) }
        SettingOption.FullScreenOnScroll -> toggle({ it.fullScreenOnScroll }) { copy(fullScreenOnScroll = it) }
        SettingOption.OpenKeyboardAfterUndo -> toggle({ it.openKeyboardAfterUndo }) { copy(openKeyboardAfterUndo = it) }
        SettingOption.Dictation -> toggle({ it.dictation }) { copy(dictation = it) }
        SettingOption.VoiceMode, SettingOption.VoiceProvider, SettingOption.VoiceModel, SettingOption.VoiceKey,
        -> SettingAccess.Excluded(Exclusion.Credentials)
        SettingOption.VoiceLanguage -> toggle({ it.sttLanguageHint }) { copy(sttLanguageHint = it) }
        SettingOption.VoiceStyle -> choice(
            VoiceRecordingStyle.entries,
            {
                when (it) {
                    VoiceRecordingStyle.Waveform -> Res.string.settings_voice_style_waveform
                    VoiceRecordingStyle.Compact -> Res.string.settings_voice_style_compact
                }
            },
            { it.voiceRecordingStyle },
        ) { copy(voiceRecordingStyle = it) }
        SettingOption.VoiceHold -> toggle({ it.voiceHoldToRecord }) { copy(voiceHoldToRecord = it) }
        SettingOption.SelectionApply -> choice(
            SelectionApply.entries,
            {
                when (it) {
                    SelectionApply.NextMessage -> Res.string.settings_selection_apply_next
                    SelectionApply.Immediately -> Res.string.settings_selection_apply_now
                }
            },
            { it.selectionApply },
        ) { copy(selectionApply = it) }
        SettingOption.CloseModelPickerOnSelect -> toggle({ it.closeModelPickerOnSelect }) { copy(closeModelPickerOnSelect = it) }
        SettingOption.NewChatModel -> choice(
            NewChatModel.entries,
            {
                when (it) {
                    NewChatModel.LastUsed -> Res.string.settings_new_chat_model_last
                    NewChatModel.ServerDefault -> Res.string.settings_new_chat_model_server
                }
            },
            { it.newChatModel },
        ) { copy(newChatModel = it) }
        SettingOption.ShareMenu -> toggle({ it.showInShareMenu }) { copy(showInShareMenu = it) }
        SettingOption.ShareOpens -> choice(
            ShareOpens.entries,
            {
                when (it) {
                    ShareOpens.NewSession -> Res.string.settings_share_opens_new
                    ShareOpens.ChooseChat -> Res.string.settings_share_opens_choose
                }
            },
            { it.shareOpens },
        ) { copy(shareOpens = it) }
        SettingOption.RunningInList -> toggle({ it.showRunningWorkInList }) { copy(showRunningWorkInList = it) }
        SettingOption.ProjectCards -> toggle({ it.projectCards }) { copy(projectCards = it) }
        SettingOption.UnreadSessions -> choice(
            UnreadSessions.entries,
            {
                when (it) {
                    UnreadSessions.Off -> Res.string.settings_unread_sessions_off
                    UnreadSessions.Dot -> Res.string.settings_unread_sessions_dot
                    UnreadSessions.DotAndGroup -> Res.string.settings_unread_sessions_group
                }
            },
            { it.unreadSessions },
        ) { copy(unreadSessions = it) }
        SettingOption.SessionAttention -> toggle({ it.sessionAttention }) { copy(sessionAttention = it) }
        SettingOption.SessionListView -> choice(
            SessionListView.entries,
            {
                when (it) {
                    SessionListView.NeedsAttention -> Res.string.settings_session_list_view_attention
                    SessionListView.All -> Res.string.settings_session_list_view_all
                }
            },
            { it.sessionListView },
        ) { copy(sessionListView = it) }
        SettingOption.SessionShortcuts -> sessionShortcuts
        SettingOption.SelectionMenu -> selectionMenu
        SettingOption.SwipeChats -> choice(
            ChatSwipe.entries,
            {
                when (it) {
                    ChatSwipe.SwitchChats -> Res.string.settings_swipe_chats_switch
                    ChatSwipe.SessionDrawer -> Res.string.settings_swipe_chats_drawer
                    ChatSwipe.Off -> Res.string.settings_swipe_chats_off
                }
            },
            { it.chatSwipe },
        ) { copy(chatSwipe = it) }
        SettingOption.SwipeSensitivity -> choice(
            SwipeSensitivity.entries,
            {
                when (it) {
                    SwipeSensitivity.Low -> Res.string.settings_swipe_sensitivity_low
                    SwipeSensitivity.Medium -> Res.string.settings_swipe_sensitivity_medium
                    SwipeSensitivity.High -> Res.string.settings_swipe_sensitivity_high
                }
            },
            { it.swipeSensitivity },
        ) { copy(swipeSensitivity = it) }
        SettingOption.ChatFastScroll -> toggle({ it.chatFastScroll }) { copy(chatFastScroll = it) }
        SettingOption.ChatPromptToolbar -> toggle({ it.chatPromptToolbar }) { copy(chatPromptToolbar = it) }
        SettingOption.PromptArrowsAtBottom -> toggle({ it.chatPromptArrowsAtBottom }) { copy(chatPromptArrowsAtBottom = it) }
        SettingOption.PromptIndex -> toggle({ it.chatPromptIndex }) { copy(chatPromptIndex = it) }
        SettingOption.PromptPosition -> toggle({ it.chatPromptPosition }) { copy(chatPromptPosition = it) }
        SettingOption.PromptIndexEnd -> toggle({ it.chatPromptIndexEnd }) { copy(chatPromptIndexEnd = it) }
        SettingOption.PromptJumpLatest -> toggle({ it.chatPromptJumpLatest }) { copy(chatPromptJumpLatest = it) }
        SettingOption.PromptHideIdle -> toggle({ it.chatPromptHideIdle }) { copy(chatPromptHideIdle = it) }
        SettingOption.PromptHideIdleDelay -> hideIdleDelay
        SettingOption.SplitView -> toggle({ it.splitView }) { copy(splitView = it) }
        SettingOption.UnfoldedLayout -> choice(
            UnfoldedLayout.entries,
            {
                when (it) {
                    UnfoldedLayout.SideBySide -> Res.string.settings_unfolded_layout_side
                    UnfoldedLayout.ListPanel -> Res.string.settings_unfolded_layout_panel
                }
            },
            { it.unfoldedLayout },
        ) { copy(unfoldedLayout = it) }
        SettingOption.ListWidth -> listWidth
        SettingOption.ListHandle -> toggle({ it.listPaneHandle }) { copy(listPaneHandle = it) }
        SettingOption.BackShowsList -> toggle({ it.backShowsList }) { copy(backShowsList = it) }
        SettingOption.UnfoldOpenChat -> choice(
            UnfoldChat.entries,
            {
                when (it) {
                    UnfoldChat.BesideList -> Res.string.settings_unfold_open_chat_beside
                    UnfoldChat.FullScreen -> Res.string.settings_unfold_open_chat_full
                }
            },
            { it.unfoldOpenChat },
        ) { copy(unfoldOpenChat = it) }
        SettingOption.FoldOpenChat -> choice(
            FoldChat.entries,
            {
                when (it) {
                    FoldChat.KeepChat -> Res.string.settings_fold_open_chat_keep
                    FoldChat.ShowList -> Res.string.settings_fold_open_chat_list
                }
            },
            { it.foldOpenChat },
        ) { copy(foldOpenChat = it) }
        SettingOption.ListSwipe -> toggle({ it.listSwipe }) { copy(listSwipe = it) }
        // Its layout is edited key by key in the terminal: there is no value to pick, only one to lose.
        SettingOption.TerminalKeys -> SettingAccess.Excluded(Exclusion.NotAValue)
        SettingOption.TerminalKeyboard -> toggle({ it.terminalOpenKeyboard }) { copy(terminalOpenKeyboard = it) }
        SettingOption.TerminalFullscreen -> toggle({ it.terminalFullscreenByDefault }) { copy(terminalFullscreenByDefault = it) }
        // Turning them on asks for the system permission.
        SettingOption.Notifications -> SettingAccess.Excluded(Exclusion.System)
        SettingOption.NotifyPermissions -> toggle({ it.notifyPermissions }) { copy(notifyPermissions = it) }
        SettingOption.NotifyQuestions -> toggle({ it.notifyQuestions }) { copy(notifyQuestions = it) }
        SettingOption.NotifyFinished -> toggle({ it.notifyFinished }) { copy(notifyFinished = it) }
        SettingOption.UpdateNotice -> choice(UpdateNoticeStyle.entries, { it.labelRes }, { it.updateNotice }) { copy(updateNotice = it) }
        SettingOption.WhatsNewButton -> toggle({ it.whatsNewButton }) { copy(whatsNewButton = it) }
        SettingOption.SettingsStyle -> choice(
            SettingsStyle.entries,
            {
                when (it) {
                    SettingsStyle.List -> Res.string.settings_style_list
                    SettingsStyle.Preview -> Res.string.settings_style_preview
                }
            },
            { it.settingsStyle },
        ) { copy(settingsStyle = it) }
        SettingOption.DeveloperMode -> toggle({ it.developerMode }) { copy(developerMode = it) }
        SettingOption.EditMarks -> toggle({ it.showEditMarks }) { copy(showEditMarks = it) }
        SettingOption.PreviewHeight -> previewHeight
        SettingOption.DiffLines -> number(DIFF_LINE_CHOICES, { it.diffPreviewLines }) { copy(diffPreviewLines = it) }
        SettingOption.MediaFilter -> choice(
            MediaFilter.entries,
            {
                when (it) {
                    MediaFilter.All -> Res.string.settings_media_all
                    MediaFilter.Images -> Res.string.settings_media_images
                    MediaFilter.Videos -> Res.string.settings_media_videos
                    MediaFilter.Audio -> Res.string.settings_media_audio
                    MediaFilter.Documents -> Res.string.settings_media_documents
                    MediaFilter.Links -> Res.string.settings_media_links
                }
            },
            { it.mediaFilter },
        ) { copy(mediaFilter = it) }
        SettingOption.WrapFileLines -> toggle({ it.wrapFileLines }) { copy(wrapFileLines = it) }
        SettingOption.ReplySources -> toggle({ it.replySources }) { copy(replySources = it) }
        SettingOption.GitHubOnlySources -> toggle({ it.gitHubOnlySources }) { copy(gitHubOnlySources = it) }
        SettingOption.SourcesOfferTime -> choice(
            SourcesOfferTime.entries,
            { it.name },
            {
                when (it) {
                    SourcesOfferTime.Automatic -> UiText.Resource(Res.string.settings_sources_offer_automatic)
                    SourcesOfferTime.Never -> UiText.Resource(Res.string.settings_sources_offer_never)
                    else -> UiText.Resource(Res.string.settings_sources_offer_seconds, listOf((it.millis(0) / 1000).toInt()))
                }
            },
            { it.sourcesOfferTime },
        ) { copy(sourcesOfferTime = it) }
        SettingOption.SiteIcons -> toggle({ it.siteIcons }) { copy(siteIcons = it) }
        SettingOption.ProjectIcons -> toggle({ it.projectIcons }) { copy(projectIcons = it) }
        SettingOption.ShowHiddenFiles -> toggle({ it.showHiddenFiles }) { copy(showHiddenFiles = it) }
        SettingOption.JoinFolders -> toggle({ it.joinSingleFolders }) { copy(joinSingleFolders = it) }
        SettingOption.FastScrollHide -> choice(FAST_SCROLL_HIDE_CHOICES, { it.toString() }, ::secondsText, { it.fastScrollHideMs }) {
            copy(fastScrollHideMs = it)
        }
        SettingOption.SendWhileBusy -> choice(
            PromptDelivery.entries,
            {
                when (it) {
                    PromptDelivery.Steer -> Res.string.settings_send_steer
                    PromptDelivery.Queue -> Res.string.settings_send_queue
                }
            },
            { it.sendWhileBusy },
        ) { copy(sendWhileBusy = it) }
        SettingOption.ImageQuality -> choice(
            ImageQuality.entries,
            {
                when (it) {
                    ImageQuality.Original -> Res.string.settings_image_quality_original
                    ImageQuality.Optimized -> Res.string.settings_image_quality_optimized
                    ImageQuality.Compressed -> Res.string.settings_image_quality_compressed
                }
            },
            { it.imageQuality },
        ) { copy(imageQuality = it) }
        SettingOption.RecentModels -> number(RECENT_COUNT_CHOICES, { it.recentModels }) { copy(recentModels = it) }
        SettingOption.ProjectOrder -> choice(
            ProjectSort.entries,
            {
                when (it) {
                    ProjectSort.MostUsed -> Res.string.settings_project_order_used
                    ProjectSort.Recent -> Res.string.settings_project_order_recent
                    ProjectSort.Name -> Res.string.settings_project_order_name
                }
            },
            { it.projectSort },
        ) { copy(projectSort = it) }
        SettingOption.TemporaryProjects -> toggle({ it.showTemporaryProjects }) { copy(showTemporaryProjects = it) }
        SettingOption.WorktreeProjects -> toggle({ it.showWorktreeProjects }) { copy(showWorktreeProjects = it) }
        SettingOption.RecentFolders -> number(RECENT_COUNT_CHOICES, { it.recentFolders }) { copy(recentFolders = it) }
        SettingOption.VoiceLength -> number(VOICE_MINUTE_CHOICES, { it.voiceMaxMinutes }) { copy(voiceMaxMinutes = it) }
        SettingOption.ProjectCardCount -> number(PROJECT_CARD_CHOICES, { it.maxProjectCards }) { copy(maxProjectCards = it) }
        SettingOption.SessionDates -> choice(
            SessionDates.entries,
            {
                when (it) {
                    SessionDates.AnyTime -> Res.string.settings_session_dates_any
                    SessionDates.Today -> Res.string.usage_today
                    SessionDates.Last7Days -> Res.string.usage_week
                    SessionDates.Last30Days -> Res.string.usage_month
                }
            },
            { it.sessionDates },
        ) { copy(sessionDates = it) }
        SettingOption.OnlyUnread -> toggle({ it.onlyUnreadSessions }) { copy(onlyUnreadSessions = it) }
        SettingOption.ArchivedToo -> toggle({ it.archivedSessionsToo }) { copy(archivedSessionsToo = it) }
        SettingOption.AssistantSource -> choice(
            AssistantSource.entries,
            {
                when (it) {
                    AssistantSource.Agent -> Res.string.assistant_source_agent
                    AssistantSource.ApiKey -> Res.string.assistant_source_key
                }
            },
            { it.assistantSource },
        ) { copy(assistantSource = it) }
        SettingOption.AssistantButton -> toggle({ it.assistantButton }) { copy(assistantButton = it) }
        SettingOption.ConnectedServers -> number(CONNECTED_SERVER_CHOICES, { it.connectedServers }) { copy(connectedServers = it) }
        SettingOption.UndoTime -> number(UNDO_SECONDS_CHOICES, { it.undoSeconds }) { copy(undoSeconds = it) }
        SettingOption.WidgetSessions -> number(WIDGET_SESSION_CHOICES, { it.widgetSessions }) { copy(widgetSessions = it) }
        SettingOption.UsagePeriod -> choice(
            UsagePeriod.entries,
            {
                when (it) {
                    UsagePeriod.Today -> Res.string.usage_today
                    UsagePeriod.Week -> Res.string.usage_week
                    UsagePeriod.Month -> Res.string.usage_month
                }
            },
            { it.usagePeriod },
        ) { copy(usagePeriod = it) }
        SettingOption.UpdateInterval -> number(UPDATE_HOUR_CHOICES, { it.updateCheckHours }) { copy(updateCheckHours = it) }
        SettingOption.AppLock, SettingOption.AppLockOnLeave, SettingOption.AppLockOnScreenOff, SettingOption.AppLockTrustedWifi,
        SettingOption.AppLockTrustLocalServer,
        -> SettingAccess.Excluded(Exclusion.Security)
    }

val SettingOption.editable: SettingAccess.Editable? get() = access as? SettingAccess.Editable

private fun toggle(get: (AppSettings) -> Boolean, set: AppSettings.(Boolean) -> AppSettings): SettingAccess = choice(
    listOf(true, false),
    { it.toString() },
    { UiText.Resource(if (it) Res.string.settings_summary_on else Res.string.settings_summary_off) },
    get,
    set,
)

private fun <T : Enum<T>> choice(
    entries: List<T>,
    label: (T) -> StringResource,
    get: (AppSettings) -> T,
    set: AppSettings.(T) -> AppSettings,
): SettingAccess = choice(entries, { it.name }, { UiText.Resource(label(it)) }, get, set)

private fun <T> choice(
    entries: List<T>,
    id: (T) -> String,
    label: (T) -> UiText,
    get: (AppSettings) -> T,
    set: AppSettings.(T) -> AppSettings,
): SettingAccess = SettingAccess.Editable(
    values = SettingValues.OneOf(entries.map(id)),
    read = { settings -> id(get(settings)) },
    write = { settings, value -> entries.firstOrNull { id(it) == value }?.let { settings.set(it) } },
    label = { value -> listOf(entries.firstOrNull { id(it) == value }?.let(label) ?: UiText.Raw(value)) },
    restore = { settings, from -> settings.set(get(from)) },
)

private fun number(choices: List<Int>, get: (AppSettings) -> Int, set: AppSettings.(Int) -> AppSettings): SettingAccess =
    choice(choices, { it.toString() }, { UiText.Raw(it.toString()) }, get, set)

private const val PERCENT_STEP = 5
private const val PERCENT_UNIT = "percent"

private fun Float.percent(): Int = (this * 100).roundToInt()

private fun percentLabel(id: String): List<UiText> =
    listOf(
        id.toIntOrNull()?.let {
            UiText.Resource(Res.string.settings_text_size_value, listOf(it))
        } ?: UiText.Resource(Res.string.settings_summary_text_custom),
    )

private fun percent(
    range: ClosedFloatingPointRange<Float>,
    get: (AppSettings) -> Float?,
    restore: (AppSettings, AppSettings) -> AppSettings,
    set: AppSettings.(Float) -> AppSettings,
): SettingAccess {
    val values = SettingValues.Range(range.start.percent(), range.endInclusive.percent(), PERCENT_STEP, PERCENT_UNIT)
    return SettingAccess.Editable(
        values = values,
        read = { get(it)?.percent()?.toString() ?: CUSTOM },
        write = { settings, id -> id.toIntOrNull()?.takeIf { it in values }?.let { settings.set(it / 100f) } },
        label = ::percentLabel,
        restore = restore,
    )
}

private fun textSize(role: TextRole) =
    percent(role.range, { it.textScale(role) }, { settings, from -> settings.withRawScale(role, from.textScale(role)) }) { withTextScale(role, it) }

/** [withTextScale] without rounding to the offered steps: a restored size is exactly the one before. */
private fun AppSettings.withRawScale(role: TextRole, scale: Float): AppSettings = when (role) {
    TextRole.Chat -> copy(chatTextScale = scale)
    TextRole.Code -> copy(codeTextScale = scale)
    TextRole.Terminal -> copy(terminalTextScale = scale)
    TextRole.Interface -> copy(interfaceTextScale = scale)
}

private val MonoFont.uiLabel: UiText
    get() = when (this) {
        MonoFont.PlexMono -> UiText.Raw("IBM Plex")
        MonoFont.JetBrainsMono -> UiText.Raw("JetBrains")
        MonoFont.System -> UiText.Resource(Res.string.settings_font_system)
    }

private val terminalFont = SettingAccess.Editable(
    values = SettingValues.OneOf(MonoFont.entries.map { it.name }),
    // An imported font is a file of the user: only that there is one is said.
    read = { if (it.terminalFontFile != null) CUSTOM else it.terminalFont.name },
    write = { settings, id -> MonoFont.entries.firstOrNull { it.name == id }?.let { settings.copy(terminalFont = it, terminalFontFile = null) } },
    label = { id -> listOf(MonoFont.entries.firstOrNull { it.name == id }?.uiLabel ?: UiText.Resource(Res.string.settings_summary_text_custom)) },
    restore = { settings, from -> settings.copy(terminalFont = from.terminalFont, terminalFontFile = from.terminalFontFile) },
)

private val openCodeTheme = SettingAccess.Editable(
    values = SettingValues.OneOf(listOf(NONE) + OpenCodeThemes.all.map { it.id }),
    read = { it.openCodeTheme ?: NONE },
    write = { settings, id ->
        when {
            id == NONE -> settings.copy(openCodeTheme = null)
            OpenCodeThemes.byId(id) != null -> settings.copy(openCodeTheme = id)
            else -> null
        }
    },
    label = { id -> listOf(OpenCodeThemes.byId(id)?.let { UiText.Raw(it.displayName) } ?: UiText.Resource(Res.string.settings_opencode_theme_none)) },
    restore = { settings, from -> settings.copy(openCodeTheme = from.openCodeTheme) },
)

private fun secondsText(ms: Long): UiText {
    val tenths = (ms + 50) / 100
    return UiText.Resource(Res.string.settings_prompt_hide_idle_delay_value, listOf((tenths / 10).toString(), (tenths % 10).toString()))
}

/** The quick sizes of the preview; its divider, dragged by hand, can leave it at any other. */
private val previewHeight = SettingAccess.Editable(
    values = SettingValues.OneOf(listOf(DEFAULT) + PreviewSize.entries.map { it.name }),
    read = { settings ->
        val fraction = settings.settingsPreviewFraction
        if (fraction == null) DEFAULT else PreviewSize.entries.firstOrNull { it.fraction == fraction }?.name ?: CUSTOM
    },
    write = { settings, id ->
        if (id == DEFAULT) settings.copy(settingsPreviewFraction = null)
        else PreviewSize.entries.firstOrNull { it.name == id }?.let { settings.copy(settingsPreviewFraction = it.fraction) }
    },
    label = { id ->
        val size = PreviewSize.entries.firstOrNull { it.name == id }
        listOf(UiText.Resource(size?.label ?: if (id == DEFAULT) Res.string.settings_text_default else Res.string.settings_summary_text_custom))
    },
    restore = { settings, from -> settings.copy(settingsPreviewFraction = from.settingsPreviewFraction) },
)

private val hideIdleValues = SettingValues.Range(
    PROMPT_HIDE_IDLE_RANGE_MS.first.toInt(),
    PROMPT_HIDE_IDLE_RANGE_MS.last.toInt(),
    PROMPT_HIDE_IDLE_STEP_MS.toInt(),
    "milliseconds",
)

private val hideIdleDelay = SettingAccess.Editable(
    values = hideIdleValues,
    read = { it.chatPromptHideIdleMs.toString() },
    write = { settings, id -> id.toIntOrNull()?.takeIf { it in hideIdleValues }?.let { settings.copy(chatPromptHideIdleMs = it.toLong()) } },
    label = { id -> listOf(secondsText(id.toLongOrNull() ?: 0)) },
    restore = { settings, from -> settings.copy(chatPromptHideIdleMs = from.chatPromptHideIdleMs) },
)

private val listWidthValues = SettingValues.Range(
    LIST_PANE_FRACTION_RANGE.start.percent(),
    LIST_PANE_FRACTION_RANGE.endInclusive.percent(),
    PERCENT_STEP,
    PERCENT_UNIT,
    extra = listOf(DEFAULT),
)

private val listWidth = SettingAccess.Editable(
    values = listWidthValues,
    read = { it.listPaneFraction?.percent()?.toString() ?: DEFAULT },
    write = { settings, id ->
        if (id == DEFAULT) settings.copy(listPaneFraction = null)
        else id.toIntOrNull()?.takeIf { it in listWidthValues }?.let { settings.copy(listPaneFraction = it / 100f) }
    },
    label = { id -> if (id == DEFAULT) listOf(UiText.Resource(Res.string.settings_text_default)) else percentLabel(id) },
    restore = { settings, from -> settings.copy(listPaneFraction = from.listPaneFraction) },
)

/** The shortcuts Settings offers here: muting needs session notifications. */
private val shortcuts = SessionShortcut.entries.filter { it != SessionShortcut.Mute || sessionNotificationsSupported }

private fun shortcutsOf(id: String): List<SessionShortcut>? {
    if (id == NONE) return emptyList()
    val picked = id.split(',').map { name -> shortcuts.firstOrNull { it.name == name.trim() } ?: return null }
    return picked.takeIf { it.distinct().size == it.size }
}

private val sessionShortcuts = SettingAccess.Editable(
    values = SettingValues.Several(shortcuts.map { it.name }),
    read = { settings -> settings.sessionShortcuts.filter { it in shortcuts }.joinToString(",") { it.name }.ifEmpty { NONE } },
    write = { settings, id -> shortcutsOf(id)?.let { settings.copy(sessionShortcuts = it) } },
    label = { id -> shortcutsOf(id).orEmpty().map { UiText.Resource(it.labelRes) }.ifEmpty { listOf(UiText.Resource(Res.string.settings_summary_off)) } },
    restore = { settings, from -> settings.copy(sessionShortcuts = from.sessionShortcuts) },
)

/** What the device cannot do is not offered: Look Up is on iOS, the actions of other apps on Android. */
private val selectionActions = SelectionAction.entries.filter { it.supported }

private fun selectionMenuOf(id: String): List<SelectionAction>? {
    if (id == NONE) return emptyList()
    val picked = id.split(',').map { name -> selectionActions.firstOrNull { it.id == name.trim() } ?: return null }
    return picked.takeIf { it.distinct().size == it.size }
}

/** Apps picked one by one read as [CUSTOM]: which ones are installed stays on the device. */
private val selectionMenu = SettingAccess.Editable(
    values = SettingValues.Several(selectionActions.map { it.id }),
    read = { settings ->
        val items = settings.selectionMenu
        if (items.any { it is AppTextAction }) CUSTOM else items.filter { it in selectionActions }.joinToString(",") { it.id }.ifEmpty { NONE }
    },
    write = { settings, id -> selectionMenuOf(id)?.let { settings.copy(selectionMenu = it) } },
    label = { id ->
        if (id == CUSTOM) listOf(UiText.Resource(Res.string.settings_summary_text_custom))
        else selectionMenuOf(id).orEmpty().map { UiText.Resource(it.labelRes) }.ifEmpty { listOf(UiText.Resource(Res.string.settings_summary_off)) }
    },
    restore = { settings, from -> settings.copy(selectionMenu = from.selectionMenu) },
)

private val SessionShortcut.labelRes: StringResource
    get() = when (this) {
        SessionShortcut.Pin -> Res.string.settings_shortcut_pin
        SessionShortcut.Read -> Res.string.settings_shortcut_read
        SessionShortcut.Mute -> Res.string.settings_shortcut_mute
        SessionShortcut.Archive -> Res.string.settings_shortcut_archive
        SessionShortcut.Rename -> Res.string.settings_shortcut_rename
        SessionShortcut.Delete -> Res.string.settings_shortcut_delete
    }

private val LIVE_INTERVAL_LABELS =
    listOf(Res.string.settings_refresh_fastest, Res.string.settings_refresh_fast, Res.string.settings_refresh_normal, Res.string.settings_refresh_slow)
