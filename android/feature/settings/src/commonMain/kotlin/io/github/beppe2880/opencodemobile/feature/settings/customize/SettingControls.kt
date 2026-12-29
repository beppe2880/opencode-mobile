package io.github.beppe2880.opencodemobile.feature.settings.customize

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AttachedImageSize
import io.github.beppe2880.opencodemobile.core.domain.ChangedFileView
import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderStyle
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.ComposerReading
import io.github.beppe2880.opencodemobile.core.domain.DEFAULT_LIST_PANE_FRACTION
import io.github.beppe2880.opencodemobile.core.domain.FoldChat
import io.github.beppe2880.opencodemobile.core.domain.LIST_PANE_FRACTION_RANGE
import io.github.beppe2880.opencodemobile.core.domain.LIVE_INTERVAL_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.OUTPUT_LINE_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.PROMPT_HIDE_IDLE_RANGE_MS
import io.github.beppe2880.opencodemobile.core.domain.PROMPT_HIDE_IDLE_STEP_MS
import io.github.beppe2880.opencodemobile.core.domain.SelectionApply
import io.github.beppe2880.opencodemobile.core.domain.SessionListView
import io.github.beppe2880.opencodemobile.core.domain.SettingsStyle
import io.github.beppe2880.opencodemobile.core.domain.ShareOpens
import io.github.beppe2880.opencodemobile.core.domain.SwipeSensitivity
import io.github.beppe2880.opencodemobile.core.domain.TEXT_SCALE_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.TextRole
import io.github.beppe2880.opencodemobile.core.domain.ThemeMode
import io.github.beppe2880.opencodemobile.core.domain.ToolMediaSize
import io.github.beppe2880.opencodemobile.core.domain.UnfoldChat
import io.github.beppe2880.opencodemobile.core.domain.UnfoldedLayout
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import io.github.beppe2880.opencodemobile.core.domain.UpdateNoticeStyle
import io.github.beppe2880.opencodemobile.core.domain.VoiceEngine
import io.github.beppe2880.opencodemobile.core.domain.commonTextScale
import io.github.beppe2880.opencodemobile.core.domain.promptHideIdleMs
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSliderRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcSwitchRow
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.ChoiceRow
import io.github.beppe2880.opencodemobile.feature.settings.SettingInfo
import io.github.beppe2880.opencodemobile.feature.settings.SettingTitle
import io.github.beppe2880.opencodemobile.feature.settings.SettingsEvent
import io.github.beppe2880.opencodemobile.feature.settings.SettingsState
import io.github.beppe2880.opencodemobile.feature.settings.assistant.SettingValues
import io.github.beppe2880.opencodemobile.feature.settings.assistant.access
import io.github.beppe2880.opencodemobile.feature.settings.assistant.editable
import io.github.beppe2880.opencodemobile.feature.settings.rememberOpenAppLanguage
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_agent_outline
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_agent_outline_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_local_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_local_server_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_on_leave
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_on_leave_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_on_screen_off
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_on_screen_off_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_wifi
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_wifi_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_archived_too
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_archived_too_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_assistant_button
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_assistant_button_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_assistant_source
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_assistant_source_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_attached_image_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_attached_image_size_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_attached_image_size_thumbnails
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_back_shows_list
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_back_shows_list_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_changed_files
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_changed_files_diff
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_changed_files_full
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_changed_files_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_chat_fast_scroll
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_chat_fast_scroll_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_chat_prompt_toolbar
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_chat_prompt_toolbar_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_chat_text_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_chat_text_size_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_close_model_picker
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_close_model_picker_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_code_font
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_code_font_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_code_text_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_code_text_size_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_compact_running_chips
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_compact_running_chips_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_composer_reading
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_composer_reading_one_line
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_composer_reading_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_composer_reading_two_rows
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_confirm_stop
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_confirm_stop_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_connected_servers
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_connected_servers_short
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_dictation
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_dictation_cloud_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_dictation_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_diff_lines
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_diff_lines_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_edit_marks
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_edit_marks_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_expand_tools
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_expand_tools_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_fast_scroll_hide
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_fast_scroll_hide_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_fold_open_chat
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_fold_open_chat_keep
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_fold_open_chat_list
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_fold_open_chat_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_follow_running
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_follow_running_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_full_commands
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_full_commands_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_full_screen_on_scroll
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_full_screen_on_scroll_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_github_only_sources
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_github_only_sources_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_activity
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_activity_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_thoughts
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_thoughts_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_line
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_line_all
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_line_all_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_line_branch
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_line_branch_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_line_folder
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_line_folder_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_opens
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_opens_folder
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_opens_session
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_opens_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_style
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_style_full
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_style_full_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_style_icons
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_style_icons_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_style_short
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_header_style_short_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_hide_keyboard_after_send
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_hide_keyboard_after_send_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_image_quality
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_image_quality_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_interface_text_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_interface_text_size_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_join_folders
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_join_folders_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_keep_live_open
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_keep_live_open_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_language
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_language_name
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_language_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_layout
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_layout_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_list_handle
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_list_handle_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_list_swipe
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_list_swipe_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_list_width
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_list_width_reset
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_list_width_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_list_width_value
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_edits
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_edits_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_interval
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_interval_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_other
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_other_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_reads
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_reads_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_shell
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_shell_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_thinking
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_thinking_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_media_filter
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_media_filter_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_new_chat_model
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_new_chat_model_last
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_new_chat_model_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_new_chat_model_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_notify_finished
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_notify_finished_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_notify_permissions
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_notify_permissions_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_notify_questions
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_notify_questions_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_only_unread
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_only_unread_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_open_keyboard_after_undo
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_open_keyboard_after_undo_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_opencode_theme
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_opencode_theme_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_output_lines
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_output_lines_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_permissions_collapsed
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_permissions_collapsed_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_preview_divider
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_preview_height_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_project_card_count
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_project_card_count_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_project_cards
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_project_cards_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_project_icons
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_project_icons_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_project_order
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_project_order_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_arrows_bottom
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_arrows_bottom_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_hide_idle
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_hide_idle_delay
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_hide_idle_delay_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_hide_idle_delay_value
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_hide_idle_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_index
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_index_end
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_index_end_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_index_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_jump_latest
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_jump_latest_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_position
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_prompt_position_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_questions_collapsed
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_questions_collapsed_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_recent_folders
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_recent_folders_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_recent_models
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_recent_models_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_refresh_fast
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_refresh_fastest
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_refresh_normal
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_refresh_slow
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reply_sources
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reply_sources_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset_text
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset_text_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_running_chips
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_running_chips_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_running_in_list
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_running_in_list_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_apply
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_apply_next
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_apply_now
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_apply_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_menu
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_menu_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_send_while_busy
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_send_while_busy_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_attention
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_attention_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_dates
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_dates_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_list_view
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_list_view_all
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_list_view_all_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_list_view_attention
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_list_view_attention_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_notifications
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_notifications_blocked
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_notifications_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_shortcuts
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_session_shortcuts_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_share_menu
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_share_menu_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_share_opens
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_share_opens_choose
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_share_opens_choose_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_share_opens_new
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_share_opens_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_cost
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_cost_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_hidden_files
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_hidden_files_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_reasoning
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_reasoning_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_site_icons
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_site_icons_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_sources_offer
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_sources_offer_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_split_view
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_split_view_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_chats
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_chats_drawer
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_chats_drawer_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_chats_off
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_chats_off_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_chats_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_chats_switch
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_sensitivity
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_sensitivity_high
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_sensitivity_high_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_sensitivity_low
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_sensitivity_low_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_sensitivity_medium
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_swipe_sensitivity_medium_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_temporary_projects
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_temporary_projects_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_terminal_font
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_terminal_font_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_terminal_fullscreen
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_terminal_fullscreen_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_terminal_keyboard
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_terminal_keyboard_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_terminal_keys
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_terminal_keys_reset
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_terminal_keys_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_terminal_text_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_terminal_text_size_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_size_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_theme
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_theme_dark
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_theme_light
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_theme_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_theme_system
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_details
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_details_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_media_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_media_size_hidden
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_media_size_large
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_media_size_medium
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_media_size_small
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_tool_media_size_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_undo_time
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_undo_time_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfold_open_chat
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfold_open_chat_beside
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfold_open_chat_full
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfold_open_chat_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfolded_layout
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfolded_layout_panel
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfolded_layout_panel_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfolded_layout_side
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfolded_layout_side_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unfolded_layout_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unread_sessions
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unread_sessions_dot
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unread_sessions_dot_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unread_sessions_group
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unread_sessions_group_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unread_sessions_off
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unread_sessions_off_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_from_store
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_from_store_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_interval
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_interval_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_notice
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_notice_banner
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_notice_banner_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_notice_off
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_notice_off_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_notice_window
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_update_notice_window_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_usage_period
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_usage_period_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_hold
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_hold_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_key
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_key_search
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_language
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_language_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_length
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_length_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_mode
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_mode_cloud
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_mode_cloud_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_mode_system
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_mode_system_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_model
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_model_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_provider
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_provider_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_style
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_voice_style_waveform_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_whats_new_button
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_whats_new_button_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_widget_sessions
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_widget_sessions_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_worktree_projects
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_worktree_projects_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_wrap_file_lines
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_wrap_file_lines_sub
import io.github.beppe2880.opencodemobile.feature.settings.text
import io.github.beppe2880.opencodemobile.feature.settings.update.LocalUpdateCheck
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** The name of the option, as its control and search show it. */
internal val SettingOption.titleRes: StringResource
    get() = when (this) {
        SettingOption.Theme -> Res.string.settings_theme
        SettingOption.TextSize -> Res.string.settings_text_size
        SettingOption.ChatTextSize -> Res.string.settings_chat_text_size
        SettingOption.CodeTextSize -> Res.string.settings_code_text_size
        SettingOption.CodeFont -> Res.string.settings_code_font
        SettingOption.TerminalTextSize -> Res.string.settings_terminal_text_size
        SettingOption.TerminalFont -> Res.string.settings_terminal_font
        SettingOption.InterfaceTextSize -> Res.string.settings_interface_text_size
        SettingOption.ResetText -> Res.string.settings_reset_text
        SettingOption.Language -> Res.string.settings_language
        SettingOption.OpenCodeTheme -> Res.string.settings_opencode_theme
        SettingOption.HeaderLine -> Res.string.settings_header_line
        SettingOption.HeaderStyle -> Res.string.settings_header_style
        SettingOption.HeaderOpens -> Res.string.settings_header_opens
        SettingOption.ChangedFiles -> Res.string.settings_changed_files
        SettingOption.ShowReasoning -> Res.string.settings_show_reasoning
        SettingOption.GroupThoughts -> Res.string.settings_group_thoughts
        SettingOption.GroupActivity -> Res.string.settings_group_activity
        SettingOption.ExpandTools -> Res.string.settings_expand_tools
        SettingOption.ToolDetails -> Res.string.settings_tool_details
        SettingOption.FullCommands -> Res.string.settings_full_commands
        SettingOption.ToolMediaSize -> Res.string.settings_tool_media_size
        SettingOption.AttachedImageSize -> Res.string.settings_attached_image_size
        SettingOption.SelectionMenu -> Res.string.settings_selection_menu
        SettingOption.OutputLines -> Res.string.settings_output_lines
        SettingOption.ShowCost -> Res.string.settings_show_cost
        SettingOption.PermissionsCollapsed -> Res.string.settings_permissions_collapsed
        SettingOption.QuestionsCollapsed -> Res.string.settings_questions_collapsed
        SettingOption.RunningChips -> Res.string.settings_running_chips
        SettingOption.CompactRunningChips -> Res.string.settings_compact_running_chips
        SettingOption.ConfirmStop -> Res.string.settings_confirm_stop
        SettingOption.FollowRunning -> Res.string.settings_follow_running
        SettingOption.KeepLiveOpen -> Res.string.settings_keep_live_open
        SettingOption.LiveThinking -> Res.string.settings_live_thinking
        SettingOption.LiveShell -> Res.string.settings_live_shell
        SettingOption.LiveInterval -> Res.string.settings_live_interval
        SettingOption.LiveEdits -> Res.string.settings_live_edits
        SettingOption.LiveReads -> Res.string.settings_live_reads
        SettingOption.LiveOther -> Res.string.settings_live_other
        SettingOption.AgentOutline -> Res.string.settings_agent_outline
        SettingOption.HideKeyboardAfterSend -> Res.string.settings_hide_keyboard_after_send
        SettingOption.ComposerReading -> Res.string.settings_composer_reading
        SettingOption.FullScreenOnScroll -> Res.string.settings_full_screen_on_scroll
        SettingOption.OpenKeyboardAfterUndo -> Res.string.settings_open_keyboard_after_undo
        SettingOption.Dictation -> Res.string.settings_dictation
        SettingOption.VoiceMode -> Res.string.settings_voice_mode
        SettingOption.VoiceProvider -> Res.string.settings_voice_provider
        SettingOption.VoiceModel -> Res.string.settings_voice_model
        SettingOption.VoiceKey -> Res.string.settings_voice_key
        SettingOption.VoiceLanguage -> Res.string.settings_voice_language
        SettingOption.VoiceStyle -> Res.string.settings_voice_style
        SettingOption.VoiceHold -> Res.string.settings_voice_hold
        SettingOption.SelectionApply -> Res.string.settings_selection_apply
        SettingOption.CloseModelPickerOnSelect -> Res.string.settings_close_model_picker
        SettingOption.NewChatModel -> Res.string.settings_new_chat_model
        SettingOption.ShareMenu -> Res.string.settings_share_menu
        SettingOption.ShareOpens -> Res.string.settings_share_opens
        SettingOption.RunningInList -> Res.string.settings_running_in_list
        SettingOption.ProjectCards -> Res.string.settings_project_cards
        SettingOption.UnreadSessions -> Res.string.settings_unread_sessions
        SettingOption.SessionAttention -> Res.string.settings_session_attention
        SettingOption.SessionListView -> Res.string.settings_session_list_view
        SettingOption.SessionShortcuts -> Res.string.settings_session_shortcuts
        SettingOption.SwipeChats -> Res.string.settings_swipe_chats
        SettingOption.SwipeSensitivity -> Res.string.settings_swipe_sensitivity
        SettingOption.ChatFastScroll -> Res.string.settings_chat_fast_scroll
        SettingOption.ChatPromptToolbar -> Res.string.settings_chat_prompt_toolbar
        SettingOption.PromptArrowsAtBottom -> Res.string.settings_prompt_arrows_bottom
        SettingOption.PromptIndex -> Res.string.settings_prompt_index
        SettingOption.PromptPosition -> Res.string.settings_prompt_position
        SettingOption.PromptIndexEnd -> Res.string.settings_prompt_index_end
        SettingOption.PromptJumpLatest -> Res.string.settings_prompt_jump_latest
        SettingOption.PromptHideIdle -> Res.string.settings_prompt_hide_idle
        SettingOption.PromptHideIdleDelay -> Res.string.settings_prompt_hide_idle_delay
        SettingOption.SplitView -> Res.string.settings_split_view
        SettingOption.ListWidth -> Res.string.settings_list_width
        SettingOption.ListHandle -> Res.string.settings_list_handle
        SettingOption.BackShowsList -> Res.string.settings_back_shows_list
        SettingOption.UnfoldedLayout -> Res.string.settings_unfolded_layout
        SettingOption.UnfoldOpenChat -> Res.string.settings_unfold_open_chat
        SettingOption.FoldOpenChat -> Res.string.settings_fold_open_chat
        SettingOption.ListSwipe -> Res.string.settings_list_swipe
        SettingOption.TerminalKeys -> Res.string.settings_terminal_keys
        SettingOption.TerminalKeyboard -> Res.string.settings_terminal_keyboard
        SettingOption.TerminalFullscreen -> Res.string.settings_terminal_fullscreen
        SettingOption.Notifications -> Res.string.settings_session_notifications
        SettingOption.NotifyPermissions -> Res.string.settings_notify_permissions
        SettingOption.NotifyQuestions -> Res.string.settings_notify_questions
        SettingOption.NotifyFinished -> Res.string.settings_notify_finished
        SettingOption.UpdateNotice -> Res.string.settings_update_notice
        SettingOption.SettingsStyle -> Res.string.settings_layout
        SettingOption.DeveloperMode -> Res.string.settings_developer_mode
        SettingOption.EditMarks -> Res.string.settings_edit_marks
        SettingOption.PreviewHeight -> Res.string.settings_preview_divider
        SettingOption.DiffLines -> Res.string.settings_diff_lines
        SettingOption.MediaFilter -> Res.string.settings_media_filter
        SettingOption.WrapFileLines -> Res.string.settings_wrap_file_lines
        SettingOption.ReplySources -> Res.string.settings_reply_sources
        SettingOption.GitHubOnlySources -> Res.string.settings_github_only_sources
        SettingOption.SourcesOfferTime -> Res.string.settings_sources_offer
        SettingOption.SiteIcons -> Res.string.settings_site_icons
        SettingOption.ProjectIcons -> Res.string.settings_project_icons
        SettingOption.ShowHiddenFiles -> Res.string.settings_show_hidden_files
        SettingOption.JoinFolders -> Res.string.settings_join_folders
        SettingOption.FastScrollHide -> Res.string.settings_fast_scroll_hide
        SettingOption.SendWhileBusy -> Res.string.settings_send_while_busy
        SettingOption.ImageQuality -> Res.string.settings_image_quality
        SettingOption.RecentModels -> Res.string.settings_recent_models
        SettingOption.ProjectOrder -> Res.string.settings_project_order
        SettingOption.TemporaryProjects -> Res.string.settings_temporary_projects
        SettingOption.WorktreeProjects -> Res.string.settings_worktree_projects
        SettingOption.RecentFolders -> Res.string.settings_recent_folders
        SettingOption.VoiceLength -> Res.string.settings_voice_length
        SettingOption.ProjectCardCount -> Res.string.settings_project_card_count
        SettingOption.SessionDates -> Res.string.settings_session_dates
        SettingOption.OnlyUnread -> Res.string.settings_only_unread
        SettingOption.ArchivedToo -> Res.string.settings_archived_too
        SettingOption.AssistantSource -> Res.string.settings_assistant_source
        SettingOption.AssistantButton -> Res.string.settings_assistant_button
        SettingOption.ConnectedServers -> Res.string.settings_connected_servers
        SettingOption.UndoTime -> Res.string.settings_undo_time
        SettingOption.WidgetSessions -> Res.string.settings_widget_sessions
        SettingOption.UsagePeriod -> Res.string.settings_usage_period
        SettingOption.UpdateInterval -> Res.string.settings_update_interval
        SettingOption.AppLock -> Res.string.settings_app_lock
        SettingOption.AppLockOnLeave -> Res.string.settings_app_lock_on_leave
        SettingOption.AppLockOnScreenOff -> Res.string.settings_app_lock_on_screen_off
        SettingOption.AppLockTrustedWifi -> Res.string.settings_app_lock_wifi
        SettingOption.AppLockTrustLocalServer -> Res.string.settings_app_lock_local_server
        SettingOption.WhatsNewButton -> Res.string.settings_whats_new_button
    }

/** What the option does, for search; the controls may show a variant for the current value. */
internal val SettingOption.descriptionRes: StringResource
    get() = when (this) {
        SettingOption.Theme -> Res.string.settings_theme_sub
        SettingOption.TextSize -> Res.string.settings_text_size_sub
        SettingOption.ChatTextSize -> Res.string.settings_chat_text_size_sub
        SettingOption.CodeTextSize -> Res.string.settings_code_text_size_sub
        SettingOption.CodeFont -> Res.string.settings_code_font_sub
        SettingOption.TerminalTextSize -> Res.string.settings_terminal_text_size_sub
        SettingOption.TerminalFont -> Res.string.settings_terminal_font_sub
        SettingOption.InterfaceTextSize -> Res.string.settings_interface_text_size_sub
        SettingOption.ResetText -> Res.string.settings_reset_text_sub
        SettingOption.Language -> Res.string.settings_language_sub
        SettingOption.OpenCodeTheme -> Res.string.settings_opencode_theme_sub
        SettingOption.HeaderLine -> Res.string.settings_header_line_all_sub
        SettingOption.HeaderStyle -> Res.string.settings_header_style_icons_sub
        SettingOption.HeaderOpens -> Res.string.settings_header_opens_sub
        SettingOption.ChangedFiles -> Res.string.settings_changed_files_sub
        SettingOption.ShowReasoning -> Res.string.settings_show_reasoning_sub
        SettingOption.GroupThoughts -> Res.string.settings_group_thoughts_sub
        SettingOption.GroupActivity -> Res.string.settings_group_activity_sub
        SettingOption.ExpandTools -> Res.string.settings_expand_tools_sub
        SettingOption.ToolDetails -> Res.string.settings_tool_details_sub
        SettingOption.FullCommands -> Res.string.settings_full_commands_sub
        SettingOption.ToolMediaSize -> Res.string.settings_tool_media_size_sub
        SettingOption.AttachedImageSize -> Res.string.settings_attached_image_size_sub
        SettingOption.SelectionMenu -> Res.string.settings_selection_menu_sub
        SettingOption.OutputLines -> Res.string.settings_output_lines_sub
        SettingOption.ShowCost -> Res.string.settings_show_cost_sub
        SettingOption.PermissionsCollapsed -> Res.string.settings_permissions_collapsed_sub
        SettingOption.QuestionsCollapsed -> Res.string.settings_questions_collapsed_sub
        SettingOption.RunningChips -> Res.string.settings_running_chips_sub
        SettingOption.CompactRunningChips -> Res.string.settings_compact_running_chips_sub
        SettingOption.ConfirmStop -> Res.string.settings_confirm_stop_sub
        SettingOption.FollowRunning -> Res.string.settings_follow_running_sub
        SettingOption.KeepLiveOpen -> Res.string.settings_keep_live_open_sub
        SettingOption.LiveThinking -> Res.string.settings_live_thinking_sub
        SettingOption.LiveShell -> Res.string.settings_live_shell_sub
        SettingOption.LiveInterval -> Res.string.settings_live_interval_sub
        SettingOption.LiveEdits -> Res.string.settings_live_edits_sub
        SettingOption.LiveReads -> Res.string.settings_live_reads_sub
        SettingOption.LiveOther -> Res.string.settings_live_other_sub
        SettingOption.AgentOutline -> Res.string.settings_agent_outline_sub
        SettingOption.HideKeyboardAfterSend -> Res.string.settings_hide_keyboard_after_send_sub
        SettingOption.ComposerReading -> Res.string.settings_composer_reading_sub
        SettingOption.FullScreenOnScroll -> Res.string.settings_full_screen_on_scroll_sub
        SettingOption.OpenKeyboardAfterUndo -> Res.string.settings_open_keyboard_after_undo_sub
        SettingOption.Dictation -> Res.string.settings_dictation_sub
        SettingOption.VoiceMode -> Res.string.settings_voice_mode_cloud_sub
        SettingOption.VoiceProvider -> Res.string.settings_voice_provider_sub
        SettingOption.VoiceModel -> Res.string.settings_voice_model_sub
        SettingOption.VoiceKey -> Res.string.settings_voice_key_search
        SettingOption.VoiceLanguage -> Res.string.settings_voice_language_sub
        SettingOption.VoiceStyle -> Res.string.settings_voice_style_waveform_sub
        SettingOption.VoiceHold -> Res.string.settings_voice_hold_sub
        SettingOption.SelectionApply -> Res.string.settings_selection_apply_sub
        SettingOption.CloseModelPickerOnSelect -> Res.string.settings_close_model_picker_sub
        SettingOption.NewChatModel -> Res.string.settings_new_chat_model_sub
        SettingOption.ShareMenu -> Res.string.settings_share_menu_sub
        SettingOption.ShareOpens -> Res.string.settings_share_opens_sub
        SettingOption.RunningInList -> Res.string.settings_running_in_list_sub
        SettingOption.ProjectCards -> Res.string.settings_project_cards_sub
        SettingOption.UnreadSessions -> Res.string.settings_unread_sessions_group_sub
        SettingOption.SessionAttention -> Res.string.settings_session_attention_sub
        SettingOption.SessionListView -> Res.string.settings_session_list_view_attention_sub
        SettingOption.SessionShortcuts -> Res.string.settings_session_shortcuts_sub
        SettingOption.SwipeChats -> Res.string.settings_swipe_chats_sub
        SettingOption.SwipeSensitivity -> Res.string.settings_swipe_sensitivity_medium_sub
        SettingOption.ChatFastScroll -> Res.string.settings_chat_fast_scroll_sub
        SettingOption.ChatPromptToolbar -> Res.string.settings_chat_prompt_toolbar_sub
        SettingOption.PromptArrowsAtBottom -> Res.string.settings_prompt_arrows_bottom_sub
        SettingOption.PromptIndex -> Res.string.settings_prompt_index_sub
        SettingOption.PromptPosition -> Res.string.settings_prompt_position_sub
        SettingOption.PromptIndexEnd -> Res.string.settings_prompt_index_end_sub
        SettingOption.PromptJumpLatest -> Res.string.settings_prompt_jump_latest_sub
        SettingOption.PromptHideIdle -> Res.string.settings_prompt_hide_idle_sub
        SettingOption.PromptHideIdleDelay -> Res.string.settings_prompt_hide_idle_delay_sub
        SettingOption.SplitView -> Res.string.settings_split_view_sub
        SettingOption.ListWidth -> Res.string.settings_list_width_sub
        SettingOption.ListHandle -> Res.string.settings_list_handle_sub
        SettingOption.BackShowsList -> Res.string.settings_back_shows_list_sub
        SettingOption.UnfoldedLayout -> Res.string.settings_unfolded_layout_sub
        SettingOption.UnfoldOpenChat -> Res.string.settings_unfold_open_chat_sub
        SettingOption.FoldOpenChat -> Res.string.settings_fold_open_chat_sub
        SettingOption.ListSwipe -> Res.string.settings_list_swipe_sub
        SettingOption.TerminalKeys -> Res.string.settings_terminal_keys_sub
        SettingOption.TerminalKeyboard -> Res.string.settings_terminal_keyboard_sub
        SettingOption.TerminalFullscreen -> Res.string.settings_terminal_fullscreen_sub
        SettingOption.Notifications -> Res.string.settings_session_notifications_sub
        SettingOption.NotifyPermissions -> Res.string.settings_notify_permissions_sub
        SettingOption.NotifyQuestions -> Res.string.settings_notify_questions_sub
        SettingOption.NotifyFinished -> Res.string.settings_notify_finished_sub
        SettingOption.UpdateNotice -> Res.string.settings_update_notice_window_sub
        SettingOption.SettingsStyle -> Res.string.settings_layout_sub
        SettingOption.DeveloperMode -> Res.string.settings_developer_mode_sub
        SettingOption.EditMarks -> Res.string.settings_edit_marks_sub
        SettingOption.PreviewHeight -> Res.string.settings_preview_height_sub
        SettingOption.DiffLines -> Res.string.settings_diff_lines_sub
        SettingOption.MediaFilter -> Res.string.settings_media_filter_sub
        SettingOption.WrapFileLines -> Res.string.settings_wrap_file_lines_sub
        SettingOption.ReplySources -> Res.string.settings_reply_sources_sub
        SettingOption.GitHubOnlySources -> Res.string.settings_github_only_sources_sub
        SettingOption.SourcesOfferTime -> Res.string.settings_sources_offer_sub
        SettingOption.SiteIcons -> Res.string.settings_site_icons_sub
        SettingOption.ProjectIcons -> Res.string.settings_project_icons_sub
        SettingOption.ShowHiddenFiles -> Res.string.settings_show_hidden_files_sub
        SettingOption.JoinFolders -> Res.string.settings_join_folders_sub
        SettingOption.FastScrollHide -> Res.string.settings_fast_scroll_hide_sub
        SettingOption.SendWhileBusy -> Res.string.settings_send_while_busy_sub
        SettingOption.ImageQuality -> Res.string.settings_image_quality_sub
        SettingOption.RecentModels -> Res.string.settings_recent_models_sub
        SettingOption.ProjectOrder -> Res.string.settings_project_order_sub
        SettingOption.TemporaryProjects -> Res.string.settings_temporary_projects_sub
        SettingOption.WorktreeProjects -> Res.string.settings_worktree_projects_sub
        SettingOption.RecentFolders -> Res.string.settings_recent_folders_sub
        SettingOption.VoiceLength -> Res.string.settings_voice_length_sub
        SettingOption.ProjectCardCount -> Res.string.settings_project_card_count_sub
        SettingOption.SessionDates -> Res.string.settings_session_dates_sub
        SettingOption.OnlyUnread -> Res.string.settings_only_unread_sub
        SettingOption.ArchivedToo -> Res.string.settings_archived_too_sub
        SettingOption.AssistantSource -> Res.string.settings_assistant_source_sub
        SettingOption.AssistantButton -> Res.string.settings_assistant_button_sub
        SettingOption.ConnectedServers -> Res.string.settings_connected_servers_short
        SettingOption.UndoTime -> Res.string.settings_undo_time_sub
        SettingOption.WidgetSessions -> Res.string.settings_widget_sessions_sub
        SettingOption.UsagePeriod -> Res.string.settings_usage_period_sub
        SettingOption.UpdateInterval -> Res.string.settings_update_interval_sub
        SettingOption.AppLock -> Res.string.settings_app_lock_sub
        SettingOption.AppLockOnLeave -> Res.string.settings_app_lock_on_leave_sub
        SettingOption.AppLockOnScreenOff -> Res.string.settings_app_lock_on_screen_off_sub
        SettingOption.AppLockTrustedWifi -> Res.string.settings_app_lock_wifi_sub
        SettingOption.AppLockTrustLocalServer -> Res.string.settings_app_lock_local_server_sub
        SettingOption.WhatsNewButton -> Res.string.settings_whats_new_button_sub
    }

/** Keep descriptions searchable even when the title and available choices already explain the control. */
private val SettingOption.needsHelp: Boolean
    get() = when (this) {
        SettingOption.ShowReasoning, SettingOption.ShowCost, SettingOption.AgentOutline,
        SettingOption.LiveThinking, SettingOption.LiveShell, SettingOption.LiveEdits, SettingOption.LiveReads,
        SettingOption.TerminalKeyboard, SettingOption.TerminalFullscreen, SettingOption.CloseModelPickerOnSelect,
        SettingOption.NotifyQuestions, SettingOption.WhatsNewButton,
        SettingOption.GroupThoughts, SettingOption.ExpandTools, SettingOption.ConfirmStop,
        SettingOption.HideKeyboardAfterSend, SettingOption.OpenKeyboardAfterUndo, SettingOption.RunningInList,
        SettingOption.PromptIndex, SettingOption.PromptPosition, SettingOption.PromptIndexEnd,
        SettingOption.PromptArrowsAtBottom, SettingOption.SplitView, SettingOption.BackShowsList,
        SettingOption.WrapFileLines, SettingOption.FastScrollHide, SettingOption.RecentModels,
        SettingOption.ProjectOrder, SettingOption.TemporaryProjects, SettingOption.RecentFolders,
        SettingOption.ProjectCardCount, SettingOption.OnlyUnread, SettingOption.ArchivedToo,
        SettingOption.WidgetSessions, SettingOption.UpdateInterval, SettingOption.PreviewHeight,
        -> false
        else -> true
    }

/** The switch, choice or slider of [option]; [onEvent] receives the same events everywhere in Settings. */
@Composable
internal fun SettingOptionControl(option: SettingOption, state: SettingsState, onEvent: (SettingsEvent) -> Unit, modifier: Modifier = Modifier) {
    val settings = state.settings
    val title = stringResource(option.titleRes)
    val subtitle = stringResource(option.descriptionRes)
    val tag = "settings_${option.tag}"
    fun switch(checked: Boolean, event: (Boolean) -> SettingsEvent, sub: String = subtitle, warning: String? = null): @Composable () -> Unit = {
        SettingInfo(title, sub.takeIf { option.needsHelp && warning == null }, tag) { info ->
            OcSwitchRow(
                title = title,
                subtitle = warning,
                titleAction = info,
                checked = checked,
                onCheckedChange = { onEvent(event(it)) },
                modifier = modifier.testTag("${tag}_switch"),
            )
        }
    }
    when (option) {
        SettingOption.Theme -> ChoiceRow(
            title = title,
            subtitle = null,
            choices = listOf(
                OcSegment(ThemeMode.System, stringResource(Res.string.settings_theme_system), "settings_theme_system"),
                OcSegment(ThemeMode.Light, stringResource(Res.string.settings_theme_light), "settings_theme_light"),
                OcSegment(ThemeMode.Dark, stringResource(Res.string.settings_theme_dark), "settings_theme_dark"),
            ),
            selected = settings.theme,
            onSelect = { onEvent(SettingsEvent.ThemeChanged(it)) },
        )
        SettingOption.TextSize -> ChoiceRow(
            title = title,
            subtitle = subtitle,
            choices = TEXT_SCALE_CHOICES.mapIndexed { i, scale -> OcSegment(scale, stringResource(TEXT_SIZE_LABELS[i]), "settings_text_size_$i") },
            // None when the kinds of text differ, or share a size in between.
            selected = settings.commonTextScale ?: Float.NaN,
            onSelect = { onEvent(SettingsEvent.AllTextScaleChanged(it)) },
        )
        SettingOption.ChatTextSize -> TextSizeControl(TextRole.Chat, title, settings, onEvent, tag, modifier)
        SettingOption.CodeTextSize -> TextSizeControl(TextRole.Code, title, settings, onEvent, tag, modifier)
        SettingOption.TerminalTextSize -> TextSizeControl(TextRole.Terminal, title, settings, onEvent, tag, modifier)
        SettingOption.InterfaceTextSize -> TextSizeControl(TextRole.Interface, title, settings, onEvent, tag, modifier)
        SettingOption.CodeFont -> MonoFontControl(title, settings.codeFont, { onEvent(SettingsEvent.CodeFontChanged(it)) }, tag)
        SettingOption.TerminalFont -> TerminalFontControl(title, state, onEvent, tag)
        SettingOption.ResetText -> ResetTextControl(title, subtitle, settings, onEvent, tag)
        SettingOption.Language -> OcListRow(
            title = title,
            onClick = rememberOpenAppLanguage(),
            trailing = {
                Text(stringResource(Res.string.settings_language_name), style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textMuted)
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = OcTheme.colors.iconMuted, modifier = Modifier.size(18.dp))
            },
            modifier = modifier.testTag(tag),
        )
        SettingOption.OpenCodeTheme -> OpenCodeThemeControl(title, subtitle, settings.openCodeTheme, onEvent, modifier)
        SettingOption.HeaderLine -> ChoiceRow(
            title = title,
            subtitle = stringResource(
                when (settings.chatHeaderLine) {
                    ChatHeaderLine.FolderBranchFiles -> Res.string.settings_header_line_all_sub
                    ChatHeaderLine.BranchFiles -> Res.string.settings_header_line_branch_sub
                    ChatHeaderLine.Folder -> Res.string.settings_header_line_folder_sub
                },
            ),
            choices = listOf(
                OcSegment(ChatHeaderLine.FolderBranchFiles, stringResource(Res.string.settings_header_line_all), "settings_header_line_all"),
                OcSegment(ChatHeaderLine.BranchFiles, stringResource(Res.string.settings_header_line_branch), "settings_header_line_branch"),
                OcSegment(ChatHeaderLine.Folder, stringResource(Res.string.settings_header_line_folder), "settings_header_line_folder"),
            ),
            selected = settings.chatHeaderLine,
            onSelect = { onEvent(SettingsEvent.ChatHeaderLineChanged(it)) },
        )
        SettingOption.HeaderStyle -> ChoiceRow(
            title = title,
            subtitle = stringResource(
                when (settings.chatHeaderStyle) {
                    ChatHeaderStyle.Icons -> Res.string.settings_header_style_icons_sub
                    ChatHeaderStyle.Short -> Res.string.settings_header_style_short_sub
                    ChatHeaderStyle.Full -> Res.string.settings_header_style_full_sub
                },
            ),
            choices = listOf(
                OcSegment(ChatHeaderStyle.Icons, stringResource(Res.string.settings_header_style_icons), "settings_header_style_icons"),
                OcSegment(ChatHeaderStyle.Short, stringResource(Res.string.settings_header_style_short), "settings_header_style_short"),
                OcSegment(ChatHeaderStyle.Full, stringResource(Res.string.settings_header_style_full), "settings_header_style_full"),
            ),
            selected = settings.chatHeaderStyle,
            onSelect = { onEvent(SettingsEvent.ChatHeaderStyleChanged(it)) },
        )
        SettingOption.HeaderOpens -> ChoiceRow(
            title = title,
            subtitle = null,
            choices = listOf(
                OcSegment(ChangesScope.Folder, stringResource(Res.string.settings_header_opens_folder), "settings_header_opens_folder"),
                OcSegment(ChangesScope.Session, stringResource(Res.string.settings_header_opens_session), "settings_header_opens_session"),
            ),
            selected = settings.headerOpens,
            onSelect = { onEvent(SettingsEvent.HeaderOpensChanged(it)) },
        )
        SettingOption.ChangedFiles -> ChoiceRow(
            title = title,
            subtitle = subtitle,
            choices = listOf(
                OcSegment(ChangedFileView.Diff, stringResource(Res.string.settings_changed_files_diff), "settings_changed_files_diff"),
                OcSegment(ChangedFileView.FullFile, stringResource(Res.string.settings_changed_files_full), "settings_changed_files_full"),
            ),
            selected = settings.changedFileView,
            onSelect = { onEvent(SettingsEvent.ChangedFileViewChanged(it)) },
        )
        SettingOption.ShowReasoning -> switch(settings.showReasoning, SettingsEvent::ShowReasoningChanged)()
        SettingOption.GroupThoughts -> switch(settings.groupThoughts, SettingsEvent::GroupThoughtsChanged)()
        SettingOption.GroupActivity -> switch(settings.groupActivity, SettingsEvent::GroupActivityChanged)()
        SettingOption.ExpandTools -> switch(settings.expandToolsByDefault, SettingsEvent::ExpandToolsChanged)()
        SettingOption.ToolDetails -> switch(settings.showToolDetails, SettingsEvent::ShowToolDetailsChanged)()
        SettingOption.FullCommands -> switch(settings.showFullCommands, SettingsEvent::ShowFullCommandsChanged)()
        SettingOption.ToolMediaSize -> ChoiceRow(
            title = title,
            subtitle = subtitle,
            choices = listOf(
                OcSegment(ToolMediaSize.Hidden, stringResource(Res.string.settings_tool_media_size_hidden), "settings_tool_media_size_hidden"),
                OcSegment(ToolMediaSize.Small, stringResource(Res.string.settings_tool_media_size_small), "settings_tool_media_size_small"),
                OcSegment(ToolMediaSize.Medium, stringResource(Res.string.settings_tool_media_size_medium), "settings_tool_media_size_medium"),
                OcSegment(ToolMediaSize.Large, stringResource(Res.string.settings_tool_media_size_large), "settings_tool_media_size_large"),
            ),
            selected = settings.toolMediaSize,
            onSelect = { onEvent(SettingsEvent.ToolMediaSizeChanged(it)) },
        )
        // The sizes, and so their names, are those of the images read by the agent.
        SettingOption.AttachedImageSize -> ChoiceRow(
            title = title,
            subtitle = subtitle,
            choices = listOf(
                OcSegment(
                    AttachedImageSize.Thumbnails,
                    stringResource(Res.string.settings_attached_image_size_thumbnails),
                    "settings_attached_image_size_thumbnails",
                ),
                OcSegment(AttachedImageSize.Small, stringResource(Res.string.settings_tool_media_size_small), "settings_attached_image_size_small"),
                OcSegment(AttachedImageSize.Medium, stringResource(Res.string.settings_tool_media_size_medium), "settings_attached_image_size_medium"),
                OcSegment(AttachedImageSize.Large, stringResource(Res.string.settings_tool_media_size_large), "settings_attached_image_size_large"),
            ),
            selected = settings.attachedImageSize,
            onSelect = { onEvent(SettingsEvent.AttachedImageSizeChanged(it)) },
        )
        SettingOption.OutputLines -> ChoiceRow(
            title = title,
            subtitle = subtitle,
            choices = OUTPUT_LINE_CHOICES.map { OcSegment(it, it.toString(), "settings_output_lines_$it") },
            selected = settings.outputPreviewLines,
            onSelect = { onEvent(SettingsEvent.OutputPreviewLinesChanged(it)) },
        )
        SettingOption.ShowCost -> switch(settings.showCost, SettingsEvent::ShowCostChanged)()
        SettingOption.PermissionsCollapsed -> switch(settings.permissionsCollapsed, SettingsEvent::PermissionsCollapsedChanged)()
        SettingOption.QuestionsCollapsed -> switch(settings.questionsCollapsed, SettingsEvent::QuestionsCollapsedChanged)()
        SettingOption.RunningChips -> switch(settings.runningChips, SettingsEvent::RunningChipsChanged)()
        SettingOption.CompactRunningChips -> switch(settings.compactRunningChips, SettingsEvent::CompactRunningChipsChanged)()
        SettingOption.SessionAttention -> switch(settings.sessionAttention, SettingsEvent::SessionAttentionChanged)()
        SettingOption.ConfirmStop -> switch(settings.confirmStopCommand, SettingsEvent::ConfirmStopChanged)()
        SettingOption.FollowRunning -> switch(settings.followRunningTools, SettingsEvent::FollowRunningToolsChanged)()
        SettingOption.KeepLiveOpen -> switch(settings.keepLiveStepsOpen, SettingsEvent::KeepLiveStepsOpenChanged)()
        SettingOption.LiveThinking -> switch(settings.liveThinking, SettingsEvent::LiveThinkingChanged)()
        SettingOption.LiveShell -> switch(settings.liveShell, SettingsEvent::LiveShellChanged)()
        SettingOption.LiveInterval -> {
            val speeds = listOf(
                Res.string.settings_refresh_fastest,
                Res.string.settings_refresh_fast,
                Res.string.settings_refresh_normal,
                Res.string.settings_refresh_slow,
            )
            ChoiceRow(
                title = title,
                subtitle = subtitle,
                choices = LIVE_INTERVAL_CHOICES.mapIndexed { i, ms -> OcSegment(ms, stringResource(speeds[i]), "settings_live_interval_$ms") },
                selected = settings.liveOutputIntervalMs,
                onSelect = { onEvent(SettingsEvent.LiveOutputIntervalChanged(it)) },
            )
        }
        SettingOption.LiveEdits -> switch(settings.liveEdits, SettingsEvent::LiveEditsChanged)()
        SettingOption.LiveReads -> switch(settings.liveReads, SettingsEvent::LiveReadsChanged)()
        SettingOption.LiveOther -> switch(settings.liveOther, SettingsEvent::LiveOtherChanged)()
        SettingOption.AgentOutline -> switch(settings.agentColorOutline, SettingsEvent::AgentColorOutlineChanged)()
        SettingOption.HideKeyboardAfterSend -> switch(settings.hideKeyboardAfterSend, SettingsEvent::HideKeyboardAfterSendChanged)()
        SettingOption.ComposerReading -> ChoiceRow(
            title = title,
            subtitle = subtitle,
            choices = listOf(
                OcSegment(ComposerReading.OneLine, stringResource(Res.string.settings_composer_reading_one_line), "settings_composer_reading_one_line"),
                OcSegment(ComposerReading.TwoRows, stringResource(Res.string.settings_composer_reading_two_rows), "settings_composer_reading_two_rows"),
            ),
            selected = settings.composerReading,
            onSelect = { onEvent(SettingsEvent.ComposerReadingChanged(it)) },
        )
        SettingOption.FullScreenOnScroll -> switch(settings.fullScreenOnScroll, SettingsEvent::FullScreenOnScrollChanged)()
        SettingOption.OpenKeyboardAfterUndo -> switch(settings.openKeyboardAfterUndo, SettingsEvent::OpenKeyboardAfterUndoChanged)()
        SettingOption.Dictation -> switch(
            settings.dictation,
            SettingsEvent::DictationChanged,
            if (settings.voiceEngine == VoiceEngine.Cloud) stringResource(Res.string.settings_dictation_cloud_sub) else subtitle,
        )()
        SettingOption.VoiceMode -> ChoiceRow(
            title = title,
            showInline = settings.voiceEngine == VoiceEngine.Cloud,
            subtitle = stringResource(
                when (settings.voiceEngine) {
                    VoiceEngine.System -> Res.string.settings_voice_mode_system_sub
                    VoiceEngine.Cloud -> Res.string.settings_voice_mode_cloud_sub
                },
            ),
            choices = listOf(
                OcSegment(VoiceEngine.System, stringResource(Res.string.settings_voice_mode_system), "settings_voice_mode_system"),
                OcSegment(VoiceEngine.Cloud, stringResource(Res.string.settings_voice_mode_cloud), "settings_voice_mode_cloud"),
            ),
            selected = settings.voiceEngine,
            onSelect = { onEvent(SettingsEvent.VoiceEngineChanged(it)) },
        )
        SettingOption.VoiceProvider -> VoiceProviderControl(title, subtitle, state, onEvent, modifier)
        SettingOption.VoiceModel -> VoiceModelControl(title, subtitle, state, onEvent, modifier)
        SettingOption.VoiceKey -> VoiceKeyControl(title, state, onEvent, modifier)
        SettingOption.VoiceLanguage -> switch(settings.sttLanguageHint, SettingsEvent::SttLanguageHintChanged)()
        SettingOption.VoiceStyle -> VoiceStyleControl(title, settings, onEvent)
        SettingOption.VoiceHold -> switch(settings.voiceHoldToRecord, SettingsEvent::VoiceHoldToRecordChanged)()
        SettingOption.CloseModelPickerOnSelect -> switch(settings.closeModelPickerOnSelect, SettingsEvent::CloseModelPickerOnSelectChanged)()
        SettingOption.SelectionApply -> ChoiceRow(
            title = title,
            subtitle = subtitle,
            choices = listOf(
                OcSegment(SelectionApply.NextMessage, stringResource(Res.string.settings_selection_apply_next), "settings_selection_apply_next"),
                OcSegment(SelectionApply.Immediately, stringResource(Res.string.settings_selection_apply_now), "settings_selection_apply_now"),
            ),
            selected = settings.selectionApply,
            onSelect = { onEvent(SettingsEvent.SelectionApplyChanged(it)) },
        )
        SettingOption.NewChatModel -> ChoiceRow(
            title = title,
            subtitle = null,
            choices = listOf(
                OcSegment(NewChatModel.LastUsed, stringResource(Res.string.settings_new_chat_model_last), "settings_new_chat_model_last"),
                OcSegment(NewChatModel.ServerDefault, stringResource(Res.string.settings_new_chat_model_server), "settings_new_chat_model_server"),
            ),
            selected = settings.newChatModel,
            onSelect = { onEvent(SettingsEvent.NewChatModelChanged(it)) },
        )
        SettingOption.ShareMenu -> switch(settings.showInShareMenu, SettingsEvent::ShowInShareMenuChanged)()
        SettingOption.ShareOpens -> ChoiceRow(
            title = title,
            subtitle = stringResource(
                when (settings.shareOpens) {
                    ShareOpens.NewSession -> Res.string.settings_share_opens_sub
                    ShareOpens.ChooseChat -> Res.string.settings_share_opens_choose_sub
                },
            ),
            choices = listOf(
                OcSegment(ShareOpens.NewSession, stringResource(Res.string.settings_share_opens_new), "settings_share_opens_new"),
                OcSegment(ShareOpens.ChooseChat, stringResource(Res.string.settings_share_opens_choose), "settings_share_opens_choose"),
            ),
            selected = settings.shareOpens,
            onSelect = { onEvent(SettingsEvent.ShareOpensChanged(it)) },
        )
        SettingOption.RunningInList -> switch(settings.showRunningWorkInList, SettingsEvent::RunningInListChanged)()
        SettingOption.ProjectCards -> switch(settings.projectCards, SettingsEvent::ProjectCardsChanged)()
        SettingOption.SelectionMenu -> SelectionMenuControl(
            title = title,
            subtitle = subtitle,
            items = settings.selectionMenu,
            open = state.focus == option,
            // In the list its group is what opens and closes.
            collapsible = settings.settingsStyle != SettingsStyle.List,
            onChange = { onEvent(SettingsEvent.SelectionMenuChanged(it)) },
            modifier = modifier.testTag(tag),
        )
        SettingOption.SessionShortcuts -> SessionShortcutsControl(
            title = title,
            subtitle = subtitle,
            shortcuts = settings.sessionShortcuts,
            unreadEnabled = settings.unreadSessions != UnreadSessions.Off,
            onChange = { onEvent(SettingsEvent.SessionShortcutsChanged(it)) },
            modifier = modifier.testTag(tag),
        )
        SettingOption.UnreadSessions -> ChoiceRow(
            title = title,
            subtitle = stringResource(
                when (settings.unreadSessions) {
                    UnreadSessions.Off -> Res.string.settings_unread_sessions_off_sub
                    UnreadSessions.Dot -> Res.string.settings_unread_sessions_dot_sub
                    UnreadSessions.DotAndGroup -> Res.string.settings_unread_sessions_group_sub
                },
            ),
            choices = listOf(
                OcSegment(UnreadSessions.Off, stringResource(Res.string.settings_unread_sessions_off), "settings_unread_sessions_off"),
                OcSegment(UnreadSessions.Dot, stringResource(Res.string.settings_unread_sessions_dot), "settings_unread_sessions_dot"),
                OcSegment(UnreadSessions.DotAndGroup, stringResource(Res.string.settings_unread_sessions_group), "settings_unread_sessions_group"),
            ),
            selected = settings.unreadSessions,
            onSelect = { onEvent(SettingsEvent.UnreadSessionsChanged(it)) },
        )
        SettingOption.SessionListView -> ChoiceRow(
            title = title,
            subtitle = stringResource(
                when (settings.sessionListView) {
                    SessionListView.NeedsAttention -> Res.string.settings_session_list_view_attention_sub
                    SessionListView.All -> Res.string.settings_session_list_view_all_sub
                },
            ),
            choices = listOf(
                OcSegment(
                    SessionListView.NeedsAttention,
                    stringResource(Res.string.settings_session_list_view_attention),
                    "settings_session_list_view_attention",
                ),
                OcSegment(SessionListView.All, stringResource(Res.string.settings_session_list_view_all), "settings_session_list_view_all"),
            ),
            selected = settings.sessionListView,
            onSelect = { onEvent(SettingsEvent.SessionListViewChanged(it)) },
        )
        SettingOption.SwipeChats -> ChoiceRow(
            title = title,
            subtitle = stringResource(
                when (settings.chatSwipe) {
                    ChatSwipe.SwitchChats -> Res.string.settings_swipe_chats_sub
                    ChatSwipe.SessionDrawer -> Res.string.settings_swipe_chats_drawer_sub
                    ChatSwipe.Off -> Res.string.settings_swipe_chats_off_sub
                },
            ),
            choices = listOf(
                OcSegment(ChatSwipe.SessionDrawer, stringResource(Res.string.settings_swipe_chats_drawer), "settings_swipe_chats_drawer"),
                OcSegment(ChatSwipe.SwitchChats, stringResource(Res.string.settings_swipe_chats_switch), "settings_swipe_chats_next_previous"),
                OcSegment(ChatSwipe.Off, stringResource(Res.string.settings_swipe_chats_off), "settings_swipe_chats_off"),
            ),
            selected = settings.chatSwipe,
            onSelect = { onEvent(SettingsEvent.ChatSwipeChanged(it)) },
        )
        SettingOption.SwipeSensitivity -> ChoiceRow(
            title = title,
            subtitle = stringResource(
                when (settings.swipeSensitivity) {
                    SwipeSensitivity.Low -> Res.string.settings_swipe_sensitivity_low_sub
                    SwipeSensitivity.Medium -> Res.string.settings_swipe_sensitivity_medium_sub
                    SwipeSensitivity.High -> Res.string.settings_swipe_sensitivity_high_sub
                },
            ),
            choices = listOf(
                OcSegment(SwipeSensitivity.Low, stringResource(Res.string.settings_swipe_sensitivity_low), "settings_swipe_sensitivity_low"),
                OcSegment(SwipeSensitivity.Medium, stringResource(Res.string.settings_swipe_sensitivity_medium), "settings_swipe_sensitivity_medium"),
                OcSegment(SwipeSensitivity.High, stringResource(Res.string.settings_swipe_sensitivity_high), "settings_swipe_sensitivity_high"),
            ),
            selected = settings.swipeSensitivity,
            onSelect = { onEvent(SettingsEvent.SwipeSensitivityChanged(it)) },
        )
        SettingOption.ChatFastScroll -> switch(settings.chatFastScroll, SettingsEvent::ChatFastScrollChanged)()
        SettingOption.ChatPromptToolbar -> switch(settings.chatPromptToolbar, SettingsEvent::ChatPromptToolbarChanged)()
        SettingOption.PromptArrowsAtBottom -> switch(settings.chatPromptArrowsAtBottom, SettingsEvent::PromptArrowsAtBottomChanged)()
        SettingOption.PromptIndex -> switch(settings.chatPromptIndex, SettingsEvent::PromptIndexChanged)()
        SettingOption.PromptPosition -> switch(settings.chatPromptPosition, SettingsEvent::PromptPositionChanged)()
        SettingOption.PromptIndexEnd -> switch(settings.chatPromptIndexEnd, SettingsEvent::PromptIndexEndChanged)()
        SettingOption.PromptJumpLatest -> switch(settings.chatPromptJumpLatest, SettingsEvent::PromptJumpLatestChanged)()
        SettingOption.PromptHideIdle -> switch(settings.chatPromptHideIdle, SettingsEvent::PromptHideIdleChanged)()
        SettingOption.PromptHideIdleDelay -> {
            val ms = promptHideIdleMs(settings.chatPromptHideIdleMs)
            OcSliderRow(
                title = title,
                // In seconds, a tenth at a time.
                value = ms / 1_000f,
                onValueChange = { onEvent(SettingsEvent.PromptHideIdleDelayChanged((it * 1_000).roundToLong())) },
                valueRange = PROMPT_HIDE_IDLE_RANGE_MS.first / 1_000f..PROMPT_HIDE_IDLE_RANGE_MS.last / 1_000f,
                steps = ((PROMPT_HIDE_IDLE_RANGE_MS.last - PROMPT_HIDE_IDLE_RANGE_MS.first) / PROMPT_HIDE_IDLE_STEP_MS).toInt() - 1,
                valueLabel = secondsLabel(ms),
                modifier = modifier.testTag("settings_chat_prompt_hide_idle_delay_slider"),
            )
        }
        SettingOption.SplitView -> switch(settings.splitView, SettingsEvent::SplitViewChanged)()
        SettingOption.ListWidth -> androidx.compose.foundation.layout.Column(modifier) {
            val fraction = settings.listPaneFraction ?: DEFAULT_LIST_PANE_FRACTION
            OcSliderRow(
                title = title,
                value = fraction.coerceIn(LIST_PANE_FRACTION_RANGE),
                onValueChange = { onEvent(SettingsEvent.ListPaneFractionChanged(it)) },
                valueRange = LIST_PANE_FRACTION_RANGE,
                // 5% steps.
                steps = ((LIST_PANE_FRACTION_RANGE.endInclusive - LIST_PANE_FRACTION_RANGE.start) * 20).roundToInt() - 1,
                valueLabel = stringResource(Res.string.settings_list_width_value, (fraction * 100).roundToInt()),
                modifier = Modifier.testTag("settings_list_width_slider"),
            )
            // Also changed by dragging the divider; the default follows the window width within bounds.
            OcButton(
                text = stringResource(Res.string.settings_list_width_reset),
                onClick = { onEvent(SettingsEvent.ListPaneFractionChanged(null)) },
                variant = OcButtonVariant.Secondary,
                compact = true,
                enabled = settings.listPaneFraction != null,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(end = OcSpacing.sm, bottom = OcSpacing.sm)
                    .testTag("settings_list_width_reset"),
            )
        }
        SettingOption.UnfoldedLayout -> ChoiceRow(
            title = title,
            subtitle = stringResource(
                when (settings.unfoldedLayout) {
                    UnfoldedLayout.SideBySide -> Res.string.settings_unfolded_layout_side_sub
                    UnfoldedLayout.ListPanel -> Res.string.settings_unfolded_layout_panel_sub
                },
            ),
            choices = listOf(
                OcSegment(UnfoldedLayout.SideBySide, stringResource(Res.string.settings_unfolded_layout_side), "settings_unfolded_layout_side"),
                OcSegment(UnfoldedLayout.ListPanel, stringResource(Res.string.settings_unfolded_layout_panel), "settings_unfolded_layout_panel"),
            ),
            selected = settings.unfoldedLayout,
            onSelect = { onEvent(SettingsEvent.UnfoldedLayoutChanged(it)) },
        )
        SettingOption.UnfoldOpenChat -> ChoiceRow(
            title = title,
            subtitle = null,
            choices = listOf(
                OcSegment(UnfoldChat.BesideList, stringResource(Res.string.settings_unfold_open_chat_beside), "settings_unfold_open_chat_beside"),
                OcSegment(UnfoldChat.FullScreen, stringResource(Res.string.settings_unfold_open_chat_full), "settings_unfold_open_chat_full"),
            ),
            selected = settings.unfoldOpenChat,
            onSelect = { onEvent(SettingsEvent.UnfoldOpenChatChanged(it)) },
        )
        SettingOption.FoldOpenChat -> ChoiceRow(
            title = title,
            subtitle = null,
            choices = listOf(
                OcSegment(FoldChat.KeepChat, stringResource(Res.string.settings_fold_open_chat_keep), "settings_fold_open_chat_keep"),
                OcSegment(FoldChat.ShowList, stringResource(Res.string.settings_fold_open_chat_list), "settings_fold_open_chat_list"),
            ),
            selected = settings.foldOpenChat,
            onSelect = { onEvent(SettingsEvent.FoldOpenChatChanged(it)) },
        )
        SettingOption.ListHandle -> switch(settings.listPaneHandle, SettingsEvent::ListPaneHandleChanged)()
        SettingOption.BackShowsList -> switch(settings.backShowsList, SettingsEvent::BackShowsListChanged)()
        SettingOption.ListSwipe -> switch(settings.listSwipe, SettingsEvent::ListSwipeChanged)()
        SettingOption.TerminalKeys -> SettingInfo(title, subtitle, tag) { info ->
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(start = OcSpacing.lg, end = OcSpacing.sm, top = OcSpacing.sm, bottom = OcSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textBase)
                info?.invoke()
                OcButton(
                    text = stringResource(Res.string.settings_terminal_keys_reset),
                    onClick = { onEvent(SettingsEvent.ResetTerminalKeys) },
                    variant = OcButtonVariant.Secondary,
                    compact = true,
                    enabled = settings.terminalKeys != null,
                    modifier = Modifier.testTag("settings_terminal_keys_reset"),
                )
            }
        }
        SettingOption.TerminalKeyboard -> switch(settings.terminalOpenKeyboard, SettingsEvent::TerminalOpenKeyboardChanged)()
        SettingOption.TerminalFullscreen -> switch(settings.terminalFullscreenByDefault, SettingsEvent::TerminalFullscreenByDefaultChanged)()
        SettingOption.Notifications -> {
            val blocked = state.notificationsBlocked && !state.notificationsAllowed
            switch(
                settings.notifications && state.notificationsAllowed,
                SettingsEvent::NotificationsChanged,
                warning = if (blocked) stringResource(Res.string.settings_session_notifications_blocked) else null,
            )()
        }
        SettingOption.NotifyPermissions -> switch(settings.notifyPermissions, SettingsEvent::NotifyPermissionsChanged)()
        SettingOption.NotifyQuestions -> switch(settings.notifyQuestions, SettingsEvent::NotifyQuestionsChanged)()
        SettingOption.NotifyFinished -> switch(settings.notifyFinished, SettingsEvent::NotifyFinishedChanged)()
        // Google Play updates its build on its own: nothing to choose or check here.
        SettingOption.UpdateNotice -> if (state.updateTarget.updatedByStore) {
            androidx.compose.foundation.layout.Column(
                modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)
                    .testTag("settings_update_from_store"),
            ) {
                Text(stringResource(Res.string.settings_update_from_store), style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textBase)
                Text(stringResource(Res.string.settings_update_from_store_sub), style = MaterialTheme.typography.bodySmall, color = OcTheme.colors.textMuted)
            }
        } else {
            androidx.compose.foundation.layout.Column(modifier) {
                ChoiceRow(
                    title = title,
                    subtitle = stringResource(
                        when (settings.updateNotice) {
                            UpdateNoticeStyle.Window -> Res.string.settings_update_notice_window_sub
                            UpdateNoticeStyle.Banner -> Res.string.settings_update_notice_banner_sub
                            UpdateNoticeStyle.Off -> Res.string.settings_update_notice_off_sub
                        },
                    ),
                    choices = listOf(
                        OcSegment(UpdateNoticeStyle.Window, stringResource(Res.string.settings_update_notice_window), "settings_update_notice_window"),
                        OcSegment(UpdateNoticeStyle.Banner, stringResource(Res.string.settings_update_notice_banner), "settings_update_notice_banner"),
                        OcSegment(UpdateNoticeStyle.Off, stringResource(Res.string.settings_update_notice_off), "settings_update_notice_off"),
                    ),
                    selected = settings.updateNotice,
                    onSelect = { onEvent(SettingsEvent.UpdateNoticeChanged(it)) },
                )
                // Also with Off: that only stops the automatic checks.
                LocalUpdateCheck.current?.invoke()
            }
        }
        SettingOption.WhatsNewButton -> switch(settings.whatsNewButton, SettingsEvent::WhatsNewButtonChanged)()
        SettingOption.SettingsStyle, SettingOption.DeveloperMode, SettingOption.EditMarks, SettingOption.PreviewHeight,
        SettingOption.DiffLines, SettingOption.MediaFilter, SettingOption.WrapFileLines, SettingOption.FastScrollHide,
        SettingOption.ShowHiddenFiles, SettingOption.JoinFolders, SettingOption.ProjectIcons,
        SettingOption.ReplySources, SettingOption.GitHubOnlySources, SettingOption.SourcesOfferTime, SettingOption.SiteIcons,
        SettingOption.SendWhileBusy, SettingOption.ImageQuality, SettingOption.RecentModels, SettingOption.ProjectOrder,
        SettingOption.TemporaryProjects, SettingOption.WorktreeProjects, SettingOption.RecentFolders, SettingOption.VoiceLength,
        SettingOption.ProjectCardCount, SettingOption.SessionDates, SettingOption.OnlyUnread, SettingOption.ArchivedToo,
        SettingOption.AssistantSource, SettingOption.AssistantButton, SettingOption.ConnectedServers, SettingOption.UndoTime,
        SettingOption.WidgetSessions, SettingOption.UsagePeriod, SettingOption.UpdateInterval,
        -> ValuesControl(option, title, subtitle.takeIf { option.needsHelp }, settings, onEvent, tag, modifier)
        SettingOption.AppLock -> AppLockControl(title, subtitle, settings.appLock, onEvent, modifier.testTag("${tag}_switch"))
        SettingOption.AppLockOnLeave -> AppLockAgainControl(
            title = title,
            subtitle = subtitle,
            minutes = settings.appLockAfterMinutes.takeIf { settings.appLockOnLeave },
            tag = tag,
            modifier = modifier,
        ) { onEvent(SettingsEvent.AppLockOnLeaveChanged(it)) }
        SettingOption.AppLockOnScreenOff -> AppLockAgainControl(
            title = title,
            subtitle = subtitle,
            minutes = settings.appLockScreenOffMinutes.takeIf { settings.appLockOnScreenOff },
            tag = tag,
            modifier = modifier,
        ) { onEvent(SettingsEvent.AppLockOnScreenOffChanged(it)) }
        SettingOption.AppLockTrustedWifi -> TrustedWifiControl(title, subtitle, settings.appLockTrustedWifi, state.wifiNameMissing, onEvent)
        SettingOption.AppLockTrustLocalServer -> switch(settings.appLockTrustLocalServer, SettingsEvent::AppLockTrustLocalServerChanged, warning = subtitle)()
    }
}

/**
 * The switch or choice of an option drawn from the values it can take ([access]), the same ones
 * Ask AI picks from. Names too long for one row of segments become chips.
 */
@Composable
private fun ValuesControl(
    option: SettingOption,
    title: String,
    subtitle: String?,
    settings: AppSettings,
    onEvent: (SettingsEvent) -> Unit,
    tag: String,
    modifier: Modifier,
) {
    val access = option.editable ?: return
    val ids = (access.values as? SettingValues.OneOf ?: return).ids
    val selected = access.read(settings)
    fun pick(id: String) = onEvent(SettingsEvent.ValueChanged(option, id))
    if (ids == listOf(true.toString(), false.toString())) {
        SettingInfo(title, subtitle, tag) { info ->
            OcSwitchRow(
                title = title,
                titleAction = info,
                checked = selected.toBoolean(),
                onCheckedChange = { pick(it.toString()) },
                modifier = modifier.testTag("${tag}_switch"),
            )
        }
        return
    }
    val names = ids.map { id -> access.label(id).map { it.text() }.joinToString(" ") }
    fun tagOf(id: String) = "${tag}_${id.lowercase()}"
    if (names.maxOf { it.length } * names.size <= SEGMENTS_MAX_LENGTH) {
        ChoiceRow(title, subtitle, ids.mapIndexed { i, id -> OcSegment(id, names[i], tagOf(id)) }, selected, ::pick)
        return
    }
    androidx.compose.foundation.layout.Column(
        modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        SettingTitle(title, subtitle, tag)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            ids.forEachIndexed { i, id -> OcChip(names[i], selected = id == selected, onClick = { pick(id) }, modifier = Modifier.testTag(tagOf(id))) }
        }
    }
}

/** Characters a row of segments, all of the same width, has room for. */
private const val SEGMENTS_MAX_LENGTH = 40

/** Test tags keep the names the settings list used before the previews. */
private val SettingOption.tag: String
    get() = when (this) {
        SettingOption.OpenCodeTheme -> "opencode_theme"
        SettingOption.ChatTextSize -> "chat_text_size"
        SettingOption.CodeTextSize -> "code_text_size"
        SettingOption.CodeFont -> "code_font"
        SettingOption.TerminalTextSize -> "terminal_text_size"
        SettingOption.TerminalFont -> "terminal_font"
        SettingOption.InterfaceTextSize -> "interface_text_size"
        SettingOption.ResetText -> "reset_text"
        SettingOption.ShowReasoning -> "show_reasoning"
        SettingOption.GroupThoughts -> "group_thoughts"
        SettingOption.GroupActivity -> "group_activity"
        SettingOption.ExpandTools -> "expand_tools"
        SettingOption.ToolDetails -> "tool_details"
        SettingOption.FullCommands -> "full_commands"
        SettingOption.ToolMediaSize -> "tool_media_size"
        SettingOption.AttachedImageSize -> "attached_image_size"
        SettingOption.SelectionMenu -> "selection_menu"
        SettingOption.ShowCost -> "show_cost"
        SettingOption.WhatsNewButton -> "whats_new_button"
        SettingOption.PermissionsCollapsed -> "permissions_collapsed"
        SettingOption.QuestionsCollapsed -> "questions_collapsed"
        SettingOption.RunningChips -> "running_chips"
        SettingOption.CompactRunningChips -> "compact_running_chips"
        SettingOption.ConfirmStop -> "confirm_stop"
        SettingOption.FollowRunning -> "follow_running"
        SettingOption.KeepLiveOpen -> "keep_live_open"
        SettingOption.LiveThinking -> "live_thinking"
        SettingOption.LiveShell -> "live_shell"
        SettingOption.LiveEdits -> "live_edits"
        SettingOption.LiveReads -> "live_reads"
        SettingOption.LiveOther -> "live_other"
        SettingOption.AgentOutline -> "agent_outline"
        SettingOption.HideKeyboardAfterSend -> "hide_keyboard_after_send"
        SettingOption.ComposerReading -> "composer_reading"
        SettingOption.FullScreenOnScroll -> "full_screen_on_scroll"
        SettingOption.OpenKeyboardAfterUndo -> "open_keyboard_after_undo"
        SettingOption.Dictation -> "dictation"
        SettingOption.VoiceMode -> "voice_mode"
        SettingOption.VoiceProvider -> "voice_provider"
        SettingOption.VoiceModel -> "voice_model"
        SettingOption.VoiceKey -> "voice_key"
        SettingOption.VoiceLanguage -> "voice_language"
        SettingOption.VoiceStyle -> "voice_style"
        SettingOption.VoiceHold -> "voice_hold"
        SettingOption.RunningInList -> "running_in_list"
        SettingOption.ProjectCards -> "project_cards"
        SettingOption.UnreadSessions -> "unread_sessions"
        SettingOption.SessionAttention -> "session_attention"
        SettingOption.SessionListView -> "session_list_view"
        SettingOption.SessionShortcuts -> "session_shortcuts"
        SettingOption.ShareMenu -> "share_menu"
        SettingOption.SwipeChats -> "swipe_chats"
        SettingOption.SwipeSensitivity -> "swipe_sensitivity"
        SettingOption.ChatFastScroll -> "chat_fast_scroll"
        SettingOption.ChatPromptToolbar -> "chat_prompt_toolbar"
        SettingOption.PromptArrowsAtBottom -> "chat_prompt_arrows_bottom"
        SettingOption.PromptIndex -> "chat_prompt_index"
        SettingOption.PromptPosition -> "chat_prompt_position_option"
        SettingOption.PromptIndexEnd -> "chat_prompt_index_end"
        SettingOption.PromptJumpLatest -> "chat_prompt_jump_latest"
        SettingOption.PromptHideIdle -> "chat_prompt_hide_idle"
        SettingOption.PromptHideIdleDelay -> "chat_prompt_hide_idle_delay"
        SettingOption.SplitView -> "split_view"
        SettingOption.ListHandle -> "list_handle"
        SettingOption.BackShowsList -> "back_shows_list"
        SettingOption.UnfoldedLayout -> "unfolded_layout"
        SettingOption.UnfoldOpenChat -> "unfold_open_chat"
        SettingOption.FoldOpenChat -> "fold_open_chat"
        SettingOption.ListSwipe -> "list_swipe"
        SettingOption.TerminalKeyboard -> "terminal_keyboard"
        SettingOption.TerminalFullscreen -> "terminal_fullscreen"
        SettingOption.Notifications -> "notifications"
        SettingOption.NotifyPermissions -> "notify_permissions"
        SettingOption.NotifyQuestions -> "notify_questions"
        SettingOption.NotifyFinished -> "notify_finished"
        SettingOption.SettingsStyle -> "settings_layout"
        SettingOption.DeveloperMode -> "developer_mode_option"
        SettingOption.EditMarks -> "edit_marks"
        SettingOption.PreviewHeight -> "preview_height"
        SettingOption.DiffLines -> "diff_lines"
        SettingOption.MediaFilter -> "media_filter"
        SettingOption.WrapFileLines -> "wrap_file_lines"
        SettingOption.ReplySources -> "reply_sources"
        SettingOption.GitHubOnlySources -> "github_only_sources"
        SettingOption.SourcesOfferTime -> "sources_offer"
        SettingOption.SiteIcons -> "site_icons"
        SettingOption.ProjectIcons -> "project_icons"
        SettingOption.ShowHiddenFiles -> "show_hidden_files"
        SettingOption.JoinFolders -> "join_folders"
        SettingOption.FastScrollHide -> "fast_scroll_hide"
        SettingOption.SendWhileBusy -> "send_while_busy"
        SettingOption.ImageQuality -> "image_quality"
        SettingOption.RecentModels -> "recent_models"
        SettingOption.ProjectOrder -> "project_order"
        SettingOption.TemporaryProjects -> "temporary_projects"
        SettingOption.WorktreeProjects -> "worktree_projects"
        SettingOption.RecentFolders -> "recent_folders"
        SettingOption.VoiceLength -> "voice_length"
        SettingOption.ProjectCardCount -> "project_card_count"
        SettingOption.SessionDates -> "session_dates"
        SettingOption.OnlyUnread -> "only_unread"
        SettingOption.ArchivedToo -> "archived_too"
        SettingOption.AssistantSource -> "assistant_source"
        SettingOption.AssistantButton -> "assistant_button"
        SettingOption.ConnectedServers -> "connected_servers_option"
        SettingOption.UndoTime -> "undo_time"
        SettingOption.WidgetSessions -> "widget_sessions"
        SettingOption.UsagePeriod -> "usage_period_option"
        SettingOption.UpdateInterval -> "update_interval"
        SettingOption.AppLock -> "app_lock"
        SettingOption.AppLockOnLeave -> "app_lock_on_leave"
        SettingOption.AppLockOnScreenOff -> "app_lock_on_screen_off"
        SettingOption.AppLockTrustedWifi -> "app_lock_wifi"
        SettingOption.AppLockTrustLocalServer -> "app_lock_local_server"
        else -> name.lowercase()
    }

/** [ms] in seconds with one decimal, written the way the language writes decimals. */
@Composable
internal fun secondsLabel(ms: Long): String {
    val tenths = (ms + 50) / 100
    return stringResource(Res.string.settings_prompt_hide_idle_delay_value, formatInteger(tenths / 10), formatInteger(tenths % 10))
}
