package io.github.beppe2880.opencodemobile.feature.settings.customize

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.DEFAULT_LIST_PANE_FRACTION
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.SelectionApply
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.ShareOpens
import io.github.beppe2880.opencodemobile.core.domain.SttProvider
import io.github.beppe2880.opencodemobile.core.domain.TEXT_SCALE_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.ThemeMode
import io.github.beppe2880.opencodemobile.core.domain.UnfoldedLayout
import io.github.beppe2880.opencodemobile.core.domain.UpdateNoticeStyle
import io.github.beppe2880.opencodemobile.core.domain.VoiceEngine
import io.github.beppe2880.opencodemobile.core.domain.commonTextScale
import io.github.beppe2880.opencodemobile.core.domain.sttModel
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import io.github.beppe2880.opencodemobile.core.ui.platform.shareTargetSupported
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_browse_files
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_part_header
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_part_pending
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.theme.OpenCodeThemes
import io.github.beppe2880.opencodemobile.feature.settings.SettingsState
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_agent_outline
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_about_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_appearance_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_chat_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_composer_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_large_screens_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_live_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_notifications_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_security_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_servers_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_sessions_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_sharing_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_terminal_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_updates_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_area_voice_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_demo_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_agent_model
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_app_lock_trusted
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_app_lock_when
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_cloud
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_divider
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_folding
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_gestures
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_layout
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_limits
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_list_start
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_navigation
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_new_session
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_output
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_selection
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_settings
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_text
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_transcript
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_edits
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_other
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_reads
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_shell
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_thinking
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_new_chat_model_last
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_new_chat_model_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_notify_finished
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_notify_permissions
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_notify_questions
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_apply_next
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_apply_now
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_share_opens_choose
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_share_opens_new
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_app_lock_always
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_app_lock_launch
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_app_lock_leave
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_app_lock_local_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_app_lock_minutes
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_app_lock_screen_off
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_app_lock_wifi
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_apply
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_blocked
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_confirm_stop
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_cost
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_custom_keys
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_fast_scroll
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_fullscreen
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_grouped
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_keyboard
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_list_width
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_new_chats
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_no_key
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_no_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_notice
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_off
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_on
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_reasoning
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_running
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_server_version
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_share_menu
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_split
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_swipe
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_swipe_drawer
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_text_custom
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_summary_version
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_default
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_large
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_largest
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_small
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_theme_dark
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_theme_light
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_theme_system
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfolded_layout_panel
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_from_store
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_notice_banner
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_notice_off
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_notice_window
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_custom
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_mode_cloud
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_mode_system
import org.jetbrains.compose.resources.StringResource
import kotlin.math.roundToInt
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/*
 * The categories of Settings, shared by both styles and the live demo: every [SettingOption]
 * belongs to exactly one [SettingsArea], listed here in the groups of its page in the List
 * style. The Preview style opens the same area at a [io.github.beppe2880.opencodemobile.core.domain.SettingsPart]
 * of it that offers the option (a test checks that one does).
 */

/** Options shown together under an optional [title] on a category page. */
class OptionGroup(val title: StringResource?, val options: List<SettingOption>)

/** The groups of options of this category's page, in order; empty for servers and about. */
val SettingsArea.groups: List<OptionGroup>
    get() = when (this) {
        SettingsArea.Servers, SettingsArea.About -> emptyList()
        SettingsArea.Appearance -> listOf(
            OptionGroup(null, listOf(SettingOption.Theme, SettingOption.OpenCodeTheme, SettingOption.TextSize, SettingOption.Language)),
            OptionGroup(Res.string.settings_group_text, TEXT_OPTIONS),
            OptionGroup(Res.string.settings_group_settings, SETTINGS_PAGE_OPTIONS),
        )
        SettingsArea.Chat -> listOf(
            OptionGroup(
                Res.string.settings_group_transcript,
                listOf(
                    SettingOption.ShowReasoning,
                    SettingOption.GroupThoughts,
                    SettingOption.GroupActivity,
                    SettingOption.ExpandTools,
                    SettingOption.ToolDetails,
                    SettingOption.FullCommands,
                    SettingOption.ToolMediaSize,
                    SettingOption.AttachedImageSize,
                    SettingOption.MediaFilter,
                    SettingOption.ReplySources,
                    SettingOption.GitHubOnlySources,
                    SettingOption.SourcesOfferTime,
                    SettingOption.SiteIcons,
                    SettingOption.ShowCost,
                ),
            ),
            OptionGroup(Res.string.settings_group_selection, listOf(SettingOption.SelectionMenu)),
            // Moving through the chat and what runs, together with their live preview (NavigationPreview).
            OptionGroup(
                Res.string.settings_group_navigation,
                NAVIGATION_TOOLBAR_OPTIONS +
                    listOf(SettingOption.RunningChips, SettingOption.CompactRunningChips, SettingOption.ChatFastScroll, SettingOption.FastScrollHide),
            ),
            OptionGroup(UiRes.string.oc_part_header, listOf(SettingOption.HeaderLine, SettingOption.HeaderStyle, SettingOption.HeaderOpens)),
            OptionGroup(
                UiRes.string.oc_browse_files,
                listOf(SettingOption.ChangedFiles, SettingOption.WrapFileLines, SettingOption.ShowHiddenFiles, SettingOption.JoinFolders),
            ),
            OptionGroup(UiRes.string.oc_part_pending, listOf(SettingOption.QuestionsCollapsed, SettingOption.PermissionsCollapsed)),
            OptionGroup(Res.string.settings_group_gestures, listOf(SettingOption.SwipeChats, SettingOption.SwipeSensitivity)),
        )
        SettingsArea.LiveActivity -> listOf(
            OptionGroup(
                null,
                listOf(
                    SettingOption.FollowRunning,
                    SettingOption.LiveThinking,
                    SettingOption.LiveShell,
                    SettingOption.LiveInterval,
                    SettingOption.LiveEdits,
                    SettingOption.LiveReads,
                    SettingOption.LiveOther,
                    SettingOption.KeepLiveOpen,
                ),
            ),
            OptionGroup(Res.string.settings_group_output, listOf(SettingOption.OutputLines, SettingOption.DiffLines)),
        )
        SettingsArea.Composer -> listOf(
            OptionGroup(
                null,
                listOf(
                    SettingOption.AgentOutline,
                    SettingOption.HideKeyboardAfterSend,
                    SettingOption.OpenKeyboardAfterUndo,
                    SettingOption.ComposerReading,
                    SettingOption.FullScreenOnScroll,
                    SettingOption.SendWhileBusy,
                    SettingOption.ImageQuality,
                ),
            ),
            OptionGroup(
                Res.string.settings_group_agent_model,
                listOf(SettingOption.SelectionApply, SettingOption.CloseModelPickerOnSelect, SettingOption.RecentModels, SettingOption.NewChatModel),
            ),
            OptionGroup(Res.string.settings_group_new_session, NEW_SESSION_OPTIONS),
        )
        SettingsArea.VoiceInput -> listOf(
            OptionGroup(null, listOf(SettingOption.Dictation, SettingOption.VoiceMode)),
            OptionGroup(
                Res.string.settings_group_cloud,
                listOf(
                    SettingOption.VoiceProvider,
                    SettingOption.VoiceModel,
                    SettingOption.VoiceKey,
                    SettingOption.VoiceLanguage,
                    SettingOption.VoiceStyle,
                    SettingOption.VoiceHold,
                    SettingOption.VoiceLength,
                ),
            ),
        )
        SettingsArea.Sessions -> listOf(
            OptionGroup(
                null,
                listOf(
                    SettingOption.RunningInList,
                    SettingOption.ProjectCards,
                    SettingOption.ProjectCardCount,
                    SettingOption.ProjectIcons,
                    SettingOption.UnreadSessions,
                    SettingOption.SessionAttention,
                    SettingOption.SessionListView,
                    SettingOption.SessionShortcuts,
                    SettingOption.ConfirmStop,
                ),
            ),
            OptionGroup(Res.string.settings_group_list_start, LIST_START_OPTIONS),
            OptionGroup(Res.string.settings_group_limits, SESSION_LIMIT_OPTIONS),
            OptionGroup(Res.string.assistant_title, ASSISTANT_OPTIONS),
        )
        SettingsArea.LargeScreens -> listOf(
            OptionGroup(Res.string.settings_group_layout, listOf(SettingOption.SplitView, SettingOption.UnfoldedLayout, SettingOption.ListWidth)),
            OptionGroup(Res.string.settings_group_folding, listOf(SettingOption.UnfoldOpenChat, SettingOption.FoldOpenChat)),
            OptionGroup(Res.string.settings_group_divider, listOf(SettingOption.ListHandle, SettingOption.BackShowsList, SettingOption.ListSwipe)),
        )
        SettingsArea.Sharing -> listOf(OptionGroup(null, listOf(SettingOption.ShareMenu, SettingOption.ShareOpens)))
        SettingsArea.Notifications -> listOf(
            OptionGroup(
                null,
                listOf(SettingOption.Notifications, SettingOption.NotifyPermissions, SettingOption.NotifyQuestions, SettingOption.NotifyFinished),
            ),
        )
        SettingsArea.Terminal -> listOf(
            OptionGroup(null, listOf(SettingOption.TerminalKeys, SettingOption.TerminalKeyboard, SettingOption.TerminalFullscreen)),
        )
        SettingsArea.Security -> listOf(
            OptionGroup(null, listOf(SettingOption.AppLock)),
            OptionGroup(
                Res.string.settings_group_app_lock_when,
                listOf(SettingOption.AppLockOnLeave, SettingOption.AppLockOnScreenOff),
            ),
            OptionGroup(Res.string.settings_group_app_lock_trusted, listOf(SettingOption.AppLockTrustedWifi, SettingOption.AppLockTrustLocalServer)),
        )
        SettingsArea.Updates -> listOf(OptionGroup(null, listOf(SettingOption.UpdateNotice, SettingOption.UpdateInterval, SettingOption.WhatsNewButton)))
    }

/** Every option of this category, in page order. */
val SettingsArea.options: List<SettingOption> get() = groups.flatMap { it.options }

/** The category whose page lists this option. */
val SettingOption.area: SettingsArea get() = SettingsArea.entries.first { this in it.options }

/** The group of its category's page that lists this option. */
val SettingOption.group: OptionGroup get() = area.groups.first { this in it.options }

/**
 * The option this one is nested under on its page: the switch it [requires], or the choice that
 * hides it (a folder path alone has no header style).
 */
val SettingOption.parent: SettingOption?
    get() = requires ?: when (this) {
        SettingOption.HeaderStyle -> SettingOption.HeaderLine
        SettingOption.UpdateInterval -> SettingOption.UpdateNotice
        else -> null
    }

/** How deep the option is nested under its parents within [group]. */
fun SettingOption.depthIn(group: OptionGroup): Int = generateSequence(parent) { it.parent }.takeWhile { it in group.options }.count()

/**
 * The categories this device has, in order: sharing to the app only exists on Android,
 * notifications where [notifications] are supported, and foldable and large screens where the
 * [screen] can give the app a wide window (a foldable even while folded, a tablet), not on phones.
 */
fun visibleAreas(notifications: Boolean, screen: ScreenCapabilities, sharing: Boolean = shareTargetSupported): List<SettingsArea> =
    SettingsArea.entries.filter { area ->
        when (area) {
            SettingsArea.Notifications -> notifications
            SettingsArea.Sharing -> sharing
            SettingsArea.LargeScreens -> screen.largeScreen
            else -> true
        }
    }

/**
 * The groups of [area] as its page shows them with the current settings: only the options this
 * device has (see [availableOn]) and Settings lists (see [listedWith]) that apply (dependent ones appear under their parent once it
 * allows them) and the groups left with any. The large screen options show on narrow windows too,
 * to be set before unfolding.
 */
fun visibleGroups(area: SettingsArea, settings: AppSettings, notificationsOn: Boolean, screen: ScreenCapabilities): List<OptionGroup> =
    area.groups.mapNotNull { group ->
        val shown = group.options.filter { it.listedWith(settings) && it.availableOn(screen) && it.appliesTo(settings, notificationsOn) }
        if (shown.isEmpty()) null else OptionGroup(group.title, shown)
    }

/** Whether a search can offer the option: in one of the categories shown, [areas], and on this device. */
fun SettingOption.findableIn(areas: List<SettingsArea>, screen: ScreenCapabilities): Boolean = area in areas && availableOn(screen)

/**
 * Where to point at [option] on its page: the option itself when it is shown, or else the
 * nearest parent that is, which brings it back.
 */
fun SettingOption.anchor(settings: AppSettings, notificationsOn: Boolean): SettingOption =
    generateSequence(this) { it.parent }.firstOrNull { it.appliesTo(settings, notificationsOn) } ?: this

/** What the category covers, on its card in the Preview style and for search. */
val SettingsArea.description: StringResource
    get() = when (this) {
        SettingsArea.Servers -> Res.string.settings_area_servers_sub
        SettingsArea.Appearance -> Res.string.settings_area_appearance_sub
        SettingsArea.Chat -> Res.string.settings_area_chat_sub
        SettingsArea.LiveActivity -> Res.string.settings_area_live_sub
        SettingsArea.Composer -> Res.string.settings_area_composer_sub
        SettingsArea.VoiceInput -> Res.string.settings_area_voice_sub
        SettingsArea.Sessions -> Res.string.settings_area_sessions_sub
        SettingsArea.LargeScreens -> Res.string.settings_area_large_screens_sub
        SettingsArea.Sharing -> Res.string.settings_area_sharing_sub
        SettingsArea.Terminal -> Res.string.settings_area_terminal_sub
        SettingsArea.Notifications -> Res.string.settings_area_notifications_sub
        SettingsArea.Security -> Res.string.settings_area_security_sub
        SettingsArea.Updates -> Res.string.settings_area_updates_sub
        SettingsArea.About -> Res.string.settings_area_about_sub
    }

/**
 * The current values of [area] in a few words, joined into one line by its row on the first
 * page; empty when there is nothing to say, and the row shows [description] instead. The values
 * of the options behind Developer mode only show with it on.
 */
fun summary(area: SettingsArea, state: SettingsState, demo: Boolean = false): List<UiText> {
    val s = state.settings
    fun res(id: StringResource, vararg args: Any) = UiText.Resource(id, args.toList())
    fun on(vararg features: Pair<Boolean, StringResource>) = features.filter { it.first }.map { res(it.second) }
    return when (area) {
        SettingsArea.Servers -> when {
            demo -> listOf(res(Res.string.settings_demo_server))
            state.servers.isEmpty() -> listOf(res(Res.string.settings_summary_no_server))
            // The active server first, then the others.
            else -> state.servers.sortedByDescending { it.id == state.activeServerId }.map { UiText.Raw(it.name) }
        }
        SettingsArea.Appearance -> listOfNotNull(
            res(s.theme.labelRes),
            OpenCodeThemes.byId(s.openCodeTheme)?.let { UiText.Raw(it.displayName) },
            res(s.commonTextScale?.let(::textSizeLabel) ?: Res.string.settings_summary_text_custom),
        )
        SettingsArea.Chat -> on(
            s.showReasoning to Res.string.settings_summary_reasoning,
            (s.developerMode && s.groupActivity) to Res.string.settings_summary_grouped,
            (s.developerMode && s.showCost) to Res.string.settings_summary_cost,
            (s.chatSwipe == ChatSwipe.SwitchChats) to Res.string.settings_summary_swipe,
            (s.chatSwipe == ChatSwipe.SessionDrawer) to Res.string.settings_summary_swipe_drawer,
            (s.developerMode && s.chatFastScroll) to Res.string.settings_summary_fast_scroll,
        )
        SettingsArea.LiveActivity -> if (!s.followRunningTools) {
            listOf(res(Res.string.settings_summary_off))
        } else {
            on(
                s.liveThinking to Res.string.settings_live_thinking,
                (s.developerMode && s.liveShell) to Res.string.settings_live_shell,
                s.liveEdits to Res.string.settings_live_edits,
                s.liveReads to Res.string.settings_live_reads,
                (s.developerMode && s.liveOther) to Res.string.settings_live_other,
            ).ifEmpty { listOf(res(Res.string.settings_summary_on)) }
        }
        SettingsArea.Composer -> on((s.developerMode && s.agentColorOutline) to Res.string.settings_agent_outline) + listOfNotNull(
            res(
                Res.string.settings_summary_apply,
                res(if (s.selectionApply == SelectionApply.NextMessage) Res.string.settings_selection_apply_next else Res.string.settings_selection_apply_now),
            ).takeIf { s.developerMode },
            res(
                Res.string.settings_summary_new_chats,
                res(if (s.newChatModel == NewChatModel.LastUsed) Res.string.settings_new_chat_model_last else Res.string.settings_new_chat_model_server),
            ),
        )
        SettingsArea.VoiceInput -> when {
            !s.dictation -> listOf(res(Res.string.settings_summary_off))
            s.voiceEngine == VoiceEngine.System -> listOf(res(Res.string.settings_voice_mode_system))
            else -> listOfNotNull(
                res(Res.string.settings_voice_mode_cloud),
                if (s.sttProvider == SttProvider.Custom) res(Res.string.settings_voice_custom) else UiText.Raw(s.sttProvider.label),
                UiText.Raw(s.sttModel()),
                if (s.sttProvider != SttProvider.Custom && s.sttProvider !in state.sttKeys) res(Res.string.settings_summary_no_key) else null,
            )
        }
        SettingsArea.Sessions -> on(
            s.showRunningWorkInList to Res.string.settings_summary_running,
            (s.developerMode && s.confirmStopCommand) to Res.string.settings_summary_confirm_stop,
        )
        SettingsArea.LargeScreens -> when {
            !s.splitView -> listOf(res(Res.string.settings_summary_off))
            s.unfoldedLayout == UnfoldedLayout.ListPanel -> listOf(res(Res.string.settings_unfolded_layout_panel))
            else -> listOfNotNull(
                res(Res.string.settings_summary_split),
                res(Res.string.settings_summary_list_width, ((s.listPaneFraction ?: DEFAULT_LIST_PANE_FRACTION) * 100).roundToInt()).takeIf { s.developerMode },
            )
        }
        SettingsArea.Sharing -> if (!s.showInShareMenu) {
            listOf(res(Res.string.settings_summary_off))
        } else {
            listOfNotNull(
                res(Res.string.settings_summary_share_menu),
                res(if (s.shareOpens == ShareOpens.NewSession) Res.string.settings_share_opens_new else Res.string.settings_share_opens_choose).takeIf {
                    s.developerMode
                },
            )
        }
        SettingsArea.Notifications -> when {
            state.notificationsBlocked && !state.notificationsAllowed -> listOf(res(Res.string.settings_summary_blocked))
            !state.notificationsOn -> listOf(res(Res.string.settings_summary_off))
            else -> on(
                s.notifyPermissions to Res.string.settings_notify_permissions,
                s.notifyQuestions to Res.string.settings_notify_questions,
                s.notifyFinished to Res.string.settings_notify_finished,
            ).ifEmpty { listOf(res(Res.string.settings_summary_on)) }
        }
        SettingsArea.Terminal -> on(
            (s.terminalKeys != null) to Res.string.settings_summary_custom_keys,
            s.terminalOpenKeyboard to Res.string.settings_summary_keyboard,
            s.terminalFullscreenByDefault to Res.string.settings_summary_fullscreen,
        )
        SettingsArea.Security -> if (!s.appLock) {
            listOf(res(Res.string.settings_summary_off))
        } else {
            fun minutes(
                value: Int,
            ) = if (value == 0) res(Res.string.settings_summary_app_lock_always) else res(Res.string.settings_summary_app_lock_minutes, value)
            listOfNotNull(
                if (s.appLockOnLeave) res(Res.string.settings_summary_app_lock_leave, minutes(s.appLockAfterMinutes)) else null,
                if (s.appLockOnScreenOff) res(Res.string.settings_summary_app_lock_screen_off, minutes(s.appLockScreenOffMinutes)) else null,
                if (s.appLockTrustedWifi.isNotEmpty()) {
                    UiText.Plural(Res.plurals.settings_summary_app_lock_wifi, s.appLockTrustedWifi.size, listOf(s.appLockTrustedWifi.size))
                } else {
                    null
                },
                if (s.appLockTrustLocalServer) res(Res.string.settings_summary_app_lock_local_server) else null,
            ).ifEmpty { listOf(res(Res.string.settings_summary_app_lock_launch)) }
        }
        SettingsArea.Updates -> if (state.updateTarget.updatedByStore) {
            listOf(res(Res.string.settings_update_from_store))
        } else {
            listOf(res(Res.string.settings_summary_notice, res(s.updateNotice.labelRes)))
        }
        SettingsArea.About -> listOfNotNull(
            res(Res.string.settings_summary_version, state.appVersion),
            state.serverVersion?.let { res(Res.string.settings_summary_server_version, it) },
        )
    }
}

internal val ThemeMode.labelRes: StringResource
    get() = when (this) {
        ThemeMode.System -> Res.string.settings_theme_system
        ThemeMode.Light -> Res.string.settings_theme_light
        ThemeMode.Dark -> Res.string.settings_theme_dark
    }

/** The name of the quick text size [scale], as its choice shows it; null for sizes in between. */
internal fun textSizeLabel(scale: Float): StringResource? = TEXT_SIZE_LABELS.getOrNull(TEXT_SCALE_CHOICES.indexOf(scale))

internal val TEXT_SIZE_LABELS =
    listOf(Res.string.settings_text_small, Res.string.settings_text_default, Res.string.settings_text_large, Res.string.settings_text_largest)

internal val UpdateNoticeStyle.labelRes: StringResource
    get() = when (this) {
        UpdateNoticeStyle.Window -> Res.string.settings_update_notice_window
        UpdateNoticeStyle.Banner -> Res.string.settings_update_notice_banner
        UpdateNoticeStyle.Off -> Res.string.settings_update_notice_off
    }
