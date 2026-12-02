package io.github.beppe2880.opencodemobile.feature.settings

import io.github.beppe2880.opencodemobile.core.domain.APP_LOCK_MAX_MINUTES
import io.github.beppe2880.opencodemobile.core.domain.AppSettings

/** [this] changed by a settings switch or choice; null for events that are not a setting. */
internal fun AppSettings.updatedBy(event: SettingsEvent): AppSettings? = when (event) {
    is SettingsEvent.ThemeChanged -> copy(theme = event.theme)
    is SettingsEvent.ShowReasoningChanged -> copy(showReasoning = event.enabled)
    is SettingsEvent.ExpandToolsChanged -> copy(expandToolsByDefault = event.enabled)
    is SettingsEvent.FollowRunningToolsChanged -> copy(followRunningTools = event.enabled)
    is SettingsEvent.LiveThinkingChanged -> copy(liveThinking = event.enabled)
    is SettingsEvent.LiveShellChanged -> copy(liveShell = event.enabled)
    is SettingsEvent.LiveEditsChanged -> copy(liveEdits = event.enabled)
    is SettingsEvent.LiveReadsChanged -> copy(liveReads = event.enabled)
    is SettingsEvent.LiveOtherChanged -> copy(liveOther = event.enabled)
    is SettingsEvent.ShowFullCommandsChanged -> copy(showFullCommands = event.enabled)
    is SettingsEvent.ShowToolDetailsChanged -> copy(showToolDetails = event.enabled)
    is SettingsEvent.ToolMediaSizeChanged -> copy(toolMediaSize = event.size)
    is SettingsEvent.AttachedImageSizeChanged -> copy(attachedImageSize = event.size)
    is SettingsEvent.TerminalOpenKeyboardChanged -> copy(terminalOpenKeyboard = event.enabled)
    is SettingsEvent.TerminalFullscreenByDefaultChanged -> copy(terminalFullscreenByDefault = event.enabled)
    is SettingsEvent.SplitViewChanged -> copy(splitView = event.enabled)
    is SettingsEvent.ListPaneFractionChanged -> copy(listPaneFraction = event.fraction)
    is SettingsEvent.ListPaneHandleChanged -> copy(listPaneHandle = event.enabled)
    is SettingsEvent.BackShowsListChanged -> copy(backShowsList = event.enabled)
    is SettingsEvent.UnfoldedLayoutChanged -> copy(unfoldedLayout = event.layout)
    is SettingsEvent.UnfoldOpenChatChanged -> copy(unfoldOpenChat = event.choice)
    is SettingsEvent.FoldOpenChatChanged -> copy(foldOpenChat = event.choice)
    is SettingsEvent.ListSwipeChanged -> copy(listSwipe = event.enabled)
    is SettingsEvent.OutputPreviewLinesChanged -> copy(outputPreviewLines = event.lines)
    is SettingsEvent.LiveOutputIntervalChanged -> copy(liveOutputIntervalMs = event.millis)
    is SettingsEvent.KeepLiveStepsOpenChanged -> copy(keepLiveStepsOpen = event.enabled)
    is SettingsEvent.ChatTextScaleChanged -> copy(chatTextScale = event.scale)
    is SettingsEvent.OpenCodeThemeChanged -> copy(openCodeTheme = event.id)
    is SettingsEvent.ShowCostChanged -> copy(showCost = event.enabled)
    is SettingsEvent.ChatHeaderLineChanged -> copy(chatHeaderLine = event.line)
    is SettingsEvent.HeaderOpensChanged -> copy(headerOpens = event.scope)
    is SettingsEvent.ChatHeaderStyleChanged -> copy(chatHeaderStyle = event.style)
    is SettingsEvent.ChatSwipeChanged -> copy(chatSwipe = event.swipe)
    is SettingsEvent.SwipeSensitivityChanged -> copy(swipeSensitivity = event.sensitivity)
    is SettingsEvent.RunningInListChanged -> copy(showRunningWorkInList = event.enabled)
    is SettingsEvent.ConfirmStopChanged -> copy(confirmStopCommand = event.enabled)
    is SettingsEvent.UnreadSessionsChanged -> copy(unreadSessions = event.unread)
    is SettingsEvent.SessionShortcutsChanged -> copy(sessionShortcuts = event.shortcuts.distinct())
    is SettingsEvent.RunningChipsChanged -> copy(runningChips = event.enabled)
    is SettingsEvent.AgentColorOutlineChanged -> copy(agentColorOutline = event.enabled)
    is SettingsEvent.HideKeyboardAfterSendChanged -> copy(hideKeyboardAfterSend = event.enabled)
    is SettingsEvent.DictationChanged -> copy(dictation = event.enabled)
    is SettingsEvent.VoiceEngineChanged -> copy(voiceEngine = event.engine)
    is SettingsEvent.SttProviderChanged -> copy(sttProvider = event.provider)
    is SettingsEvent.SttModelChanged -> copy(
        sttModels = if (event.model.isBlank()) sttModels - sttProvider else sttModels + (sttProvider to event.model.trim()),
    )
    is SettingsEvent.SttBaseUrlChanged -> copy(sttBaseUrl = event.url.trim())
    is SettingsEvent.SttLanguageHintChanged -> copy(sttLanguageHint = event.enabled)
    is SettingsEvent.VoiceRecordingStyleChanged -> copy(voiceRecordingStyle = event.style)
    is SettingsEvent.VoiceHoldToRecordChanged -> copy(voiceHoldToRecord = event.enabled)
    is SettingsEvent.SelectionApplyChanged -> copy(selectionApply = event.apply)
    is SettingsEvent.CloseModelPickerOnSelectChanged -> copy(closeModelPickerOnSelect = event.enabled)
    is SettingsEvent.NewChatModelChanged -> copy(newChatModel = event.model)
    is SettingsEvent.ShowInShareMenuChanged -> copy(showInShareMenu = event.enabled)
    is SettingsEvent.ShareOpensChanged -> copy(shareOpens = event.opens)
    is SettingsEvent.GroupActivityChanged -> copy(groupActivity = event.enabled)
    is SettingsEvent.GroupThoughtsChanged -> copy(groupThoughts = event.enabled)
    is SettingsEvent.QuestionsCollapsedChanged -> copy(questionsCollapsed = event.enabled)
    is SettingsEvent.PermissionsCollapsedChanged -> copy(permissionsCollapsed = event.enabled)
    is SettingsEvent.NotifyPermissionsChanged -> copy(notifyPermissions = event.enabled)
    is SettingsEvent.NotifyQuestionsChanged -> copy(notifyQuestions = event.enabled)
    is SettingsEvent.NotifyFinishedChanged -> copy(notifyFinished = event.enabled)
    is SettingsEvent.UpdateNoticeChanged -> copy(updateNotice = event.style)
    is SettingsEvent.WhatsNewButtonChanged -> copy(whatsNewButton = event.enabled)
    is SettingsEvent.AppLockChanged -> copy(appLock = event.enabled)
    is SettingsEvent.AppLockOnLeaveChanged -> copy(
        appLockOnLeave = event.minutes != null,
        appLockAfterMinutes = event.minutes?.coerceIn(0, APP_LOCK_MAX_MINUTES) ?: appLockAfterMinutes,
    )
    is SettingsEvent.AppLockOnScreenOffChanged -> copy(
        appLockOnScreenOff = event.minutes != null,
        appLockScreenOffMinutes = event.minutes?.coerceIn(0, APP_LOCK_MAX_MINUTES) ?: appLockScreenOffMinutes,
    )
    is SettingsEvent.RemoveTrustedWifi -> copy(appLockTrustedWifi = appLockTrustedWifi - event.name)
    is SettingsEvent.AppLockTrustLocalServerChanged -> copy(appLockTrustLocalServer = event.enabled)
    is SettingsEvent.EditMarksChanged -> copy(showEditMarks = event.visible)
    SettingsEvent.ResetTerminalKeys -> copy(terminalKeys = null)
    is SettingsEvent.SettingsStyleChanged -> copy(settingsStyle = event.style)
    is SettingsEvent.PreviewFractionChanged -> copy(settingsPreviewFraction = event.fraction)
    else -> null
}
