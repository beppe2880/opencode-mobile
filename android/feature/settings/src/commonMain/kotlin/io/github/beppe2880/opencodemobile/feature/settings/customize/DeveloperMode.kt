package io.github.beppe2880.opencodemobile.feature.settings.customize

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.TEXT_SCALE_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.commonTextScale
import io.github.beppe2880.opencodemobile.core.domain.withTextScale
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities

/*
 * Settings shows the essential options; Developer mode, the switch at the bottom of its first page,
 * shows all of them. It never touches the values: a hidden option keeps the one it has.
 */

/**
 * The options most people need, always shown. Every other one, new options included, waits behind
 * Developer mode. An essential option never depends on one that is not.
 */
val ESSENTIAL_OPTIONS: Set<SettingOption> = setOf(
    SettingOption.Theme,
    SettingOption.OpenCodeTheme,
    SettingOption.TextSize,
    SettingOption.Language,
    SettingOption.ShowReasoning,
    SettingOption.ReplySources,
    SettingOption.GitHubOnlySources,
    SettingOption.SourcesOfferTime,
    SettingOption.SiteIcons,
    SettingOption.SwipeChats,
    SettingOption.ComposerReading,
    SettingOption.FollowRunning,
    SettingOption.LiveThinking,
    SettingOption.LiveEdits,
    SettingOption.LiveReads,
    SettingOption.NewChatModel,
    SettingOption.RunningInList,
    SettingOption.ProjectCards,
    SettingOption.ProjectIcons,
    SettingOption.SplitView,
    SettingOption.ShareMenu,
    SettingOption.TerminalKeys,
    SettingOption.TerminalKeyboard,
    SettingOption.TerminalFullscreen,
    SettingOption.Notifications,
    SettingOption.NotifyPermissions,
    SettingOption.NotifyQuestions,
    SettingOption.NotifyFinished,
    SettingOption.UpdateNotice,
) + VOICE_OPTIONS + APP_LOCK_OPTIONS

val SettingOption.essential: Boolean get() = this in ESSENTIAL_OPTIONS

/** Whether Settings lists the option: always when [essential], else only in Developer mode. */
fun SettingOption.listedWith(settings: AppSettings): Boolean = settings.developerMode || essential

/** Whether the option is on the page only because Developer mode is on. */
fun SettingOption.addedByDeveloperMode(settings: AppSettings): Boolean = settings.developerMode && !essential

/** Whether any option of this part of a preview is listed. */
fun SettingsPart.listedWith(settings: AppSettings): Boolean = options.any { it.listedWith(settings) }

/** The parts of the preview of [area] with options to show. */
fun listedParts(area: SettingsArea, settings: AppSettings, linked: SettingOption? = null): List<SettingsPart> =
    SettingsPart.of(area).filter { it.listedWith(settings) || it == linked?.part }

/** Whether the option has another value than its default. */
fun SettingOption.changedIn(settings: AppSettings): Boolean = settings.withDefault(this) != settings

/** The groups of the page of [area] with only the options most people need. */
fun essentialGroups(area: SettingsArea, settings: AppSettings, notificationsOn: Boolean, screen: ScreenCapabilities): List<OptionGroup> =
    visibleGroups(area, settings, notificationsOn, screen).keeping { it.essential }

/** What Developer mode opens on the page of [area], in the same groups. */
fun advancedGroups(area: SettingsArea, settings: AppSettings, notificationsOn: Boolean, screen: ScreenCapabilities): List<OptionGroup> =
    visibleGroups(area, settings.copy(developerMode = true), notificationsOn, screen).keeping { !it.essential }

internal fun List<OptionGroup>.keeping(keep: (SettingOption) -> Boolean): List<OptionGroup> =
    map { OptionGroup(it.title, it.options.filter(keep)) }.filter { it.options.isNotEmpty() }

/** The options the page of [area] shows only with Developer mode on, in its order. */
fun advancedOptions(area: SettingsArea, settings: AppSettings, notificationsOn: Boolean, screen: ScreenCapabilities): List<SettingOption> =
    advancedGroups(area, settings, notificationsOn, screen).flatMap { it.options }

/** The Developer mode options that differ from their defaults and have an effect on this device. */
fun changedAdvancedOptions(settings: AppSettings, screen: ScreenCapabilities): List<SettingOption> =
    SettingOption.entries.filter { !it.essential && it.availableOn(screen) && it.appliesTo(settings) && it.changedOnItsOwn(settings) }

/** The options of [area] a reset of the category changes, hidden ones included. */
fun changedOptions(area: SettingsArea, settings: AppSettings, screen: ScreenCapabilities): List<SettingOption> =
    area.options.filter { it.availableOn(screen) && it.changedOnItsOwn(settings) }

private val textSizes = setOf(SettingOption.ChatTextSize, SettingOption.CodeTextSize, SettingOption.TerminalTextSize, SettingOption.InterfaceTextSize)

/** [changedIn], except Developer mode, which hides options and is none of them, and the size of each kind of text while the quick text size, always in sight, shows it. */
private fun SettingOption.changedOnItsOwn(settings: AppSettings): Boolean =
    this != SettingOption.DeveloperMode && changedIn(settings) && !(this in textSizes && settings.commonTextScale in TEXT_SCALE_CHOICES)

private val defaults = AppSettings()

/** These settings with [option] back to its default; a test checks that it changes all of its fields and nothing else. */
fun AppSettings.withDefault(option: SettingOption): AppSettings = when (option) {
    SettingOption.Theme -> copy(theme = defaults.theme)
    SettingOption.OpenCodeTheme -> copy(openCodeTheme = defaults.openCodeTheme)
    SettingOption.TextSize -> withTextScale(1f)
    SettingOption.ChatTextSize -> copy(chatTextScale = defaults.chatTextScale)
    SettingOption.CodeTextSize -> copy(codeTextScale = defaults.codeTextScale)
    SettingOption.CodeFont -> copy(codeFont = defaults.codeFont)
    SettingOption.TerminalTextSize -> copy(terminalTextScale = defaults.terminalTextScale)
    SettingOption.TerminalFont -> copy(terminalFont = defaults.terminalFont, terminalFontFile = defaults.terminalFontFile)
    SettingOption.InterfaceTextSize -> copy(interfaceTextScale = defaults.interfaceTextScale)
    SettingOption.HeaderLine -> copy(chatHeaderLine = defaults.chatHeaderLine)
    SettingOption.HeaderStyle -> copy(chatHeaderStyle = defaults.chatHeaderStyle)
    SettingOption.HeaderOpens -> copy(headerOpens = defaults.headerOpens)
    SettingOption.ChangedFiles -> copy(changedFileView = defaults.changedFileView)
    SettingOption.ShowReasoning -> copy(showReasoning = defaults.showReasoning)
    SettingOption.GroupThoughts -> copy(groupThoughts = defaults.groupThoughts)
    SettingOption.GroupActivity -> copy(groupActivity = defaults.groupActivity)
    SettingOption.ExpandTools -> copy(expandToolsByDefault = defaults.expandToolsByDefault)
    SettingOption.ToolDetails -> copy(showToolDetails = defaults.showToolDetails)
    SettingOption.FullCommands -> copy(showFullCommands = defaults.showFullCommands)
    SettingOption.ToolMediaSize -> copy(toolMediaSize = defaults.toolMediaSize)
    SettingOption.AttachedImageSize -> copy(attachedImageSize = defaults.attachedImageSize)
    SettingOption.SelectionMenu -> copy(selectionMenu = defaults.selectionMenu)
    SettingOption.OutputLines -> copy(outputPreviewLines = defaults.outputPreviewLines)
    SettingOption.ShowCost -> copy(showCost = defaults.showCost)
    SettingOption.PermissionsCollapsed -> copy(permissionsCollapsed = defaults.permissionsCollapsed)
    SettingOption.QuestionsCollapsed -> copy(questionsCollapsed = defaults.questionsCollapsed)
    SettingOption.RunningChips -> copy(runningChips = defaults.runningChips)
    SettingOption.CompactRunningChips -> copy(compactRunningChips = defaults.compactRunningChips)
    SettingOption.ConfirmStop -> copy(confirmStopCommand = defaults.confirmStopCommand)
    SettingOption.FollowRunning -> copy(followRunningTools = defaults.followRunningTools)
    SettingOption.KeepLiveOpen -> copy(keepLiveStepsOpen = defaults.keepLiveStepsOpen)
    SettingOption.LiveThinking -> copy(liveThinking = defaults.liveThinking)
    SettingOption.LiveShell -> copy(liveShell = defaults.liveShell)
    SettingOption.LiveInterval -> copy(liveOutputIntervalMs = defaults.liveOutputIntervalMs)
    SettingOption.LiveEdits -> copy(liveEdits = defaults.liveEdits)
    SettingOption.LiveReads -> copy(liveReads = defaults.liveReads)
    SettingOption.LiveOther -> copy(liveOther = defaults.liveOther)
    SettingOption.AgentOutline -> copy(agentColorOutline = defaults.agentColorOutline)
    SettingOption.HideKeyboardAfterSend -> copy(hideKeyboardAfterSend = defaults.hideKeyboardAfterSend)
    SettingOption.ComposerReading -> copy(composerReading = defaults.composerReading)
    SettingOption.FullScreenOnScroll -> copy(fullScreenOnScroll = defaults.fullScreenOnScroll)
    SettingOption.OpenKeyboardAfterUndo -> copy(openKeyboardAfterUndo = defaults.openKeyboardAfterUndo)
    SettingOption.Dictation -> copy(dictation = defaults.dictation)
    SettingOption.VoiceMode -> copy(voiceEngine = defaults.voiceEngine)
    SettingOption.VoiceProvider -> copy(sttProvider = defaults.sttProvider, sttBaseUrl = defaults.sttBaseUrl)
    SettingOption.VoiceModel -> copy(sttModels = defaults.sttModels)
    SettingOption.VoiceLanguage -> copy(sttLanguageHint = defaults.sttLanguageHint)
    SettingOption.VoiceStyle -> copy(voiceRecordingStyle = defaults.voiceRecordingStyle)
    SettingOption.VoiceHold -> copy(voiceHoldToRecord = defaults.voiceHoldToRecord)
    SettingOption.SelectionApply -> copy(selectionApply = defaults.selectionApply)
    SettingOption.CloseModelPickerOnSelect -> copy(closeModelPickerOnSelect = defaults.closeModelPickerOnSelect)
    SettingOption.NewChatModel -> copy(newChatModel = defaults.newChatModel)
    SettingOption.ShareMenu -> copy(showInShareMenu = defaults.showInShareMenu)
    SettingOption.ShareOpens -> copy(shareOpens = defaults.shareOpens)
    SettingOption.RunningInList -> copy(showRunningWorkInList = defaults.showRunningWorkInList)
    SettingOption.ProjectCards -> copy(projectCards = defaults.projectCards)
    SettingOption.UnreadSessions -> copy(unreadSessions = defaults.unreadSessions)
    SettingOption.SessionAttention -> copy(sessionAttention = defaults.sessionAttention)
    SettingOption.SessionListView -> copy(sessionListView = defaults.sessionListView)
    SettingOption.SessionShortcuts -> copy(sessionShortcuts = defaults.sessionShortcuts)
    SettingOption.SwipeChats -> copy(chatSwipe = defaults.chatSwipe)
    SettingOption.SwipeSensitivity -> copy(swipeSensitivity = defaults.swipeSensitivity)
    SettingOption.ChatFastScroll -> copy(chatFastScroll = defaults.chatFastScroll)
    SettingOption.ChatPromptToolbar -> copy(chatPromptToolbar = defaults.chatPromptToolbar)
    SettingOption.PromptArrowsAtBottom -> copy(chatPromptArrowsAtBottom = defaults.chatPromptArrowsAtBottom)
    SettingOption.PromptIndex -> copy(chatPromptIndex = defaults.chatPromptIndex)
    SettingOption.PromptPosition -> copy(chatPromptPosition = defaults.chatPromptPosition)
    SettingOption.PromptIndexEnd -> copy(chatPromptIndexEnd = defaults.chatPromptIndexEnd)
    SettingOption.PromptJumpLatest -> copy(chatPromptJumpLatest = defaults.chatPromptJumpLatest)
    SettingOption.PromptHideIdle -> copy(chatPromptHideIdle = defaults.chatPromptHideIdle)
    SettingOption.PromptHideIdleDelay -> copy(chatPromptHideIdleMs = defaults.chatPromptHideIdleMs)
    SettingOption.SplitView -> copy(splitView = defaults.splitView)
    SettingOption.UnfoldedLayout -> copy(unfoldedLayout = defaults.unfoldedLayout)
    SettingOption.ListWidth -> copy(listPaneFraction = defaults.listPaneFraction)
    SettingOption.ListHandle -> copy(listPaneHandle = defaults.listPaneHandle)
    SettingOption.BackShowsList -> copy(backShowsList = defaults.backShowsList)
    SettingOption.UnfoldOpenChat -> copy(unfoldOpenChat = defaults.unfoldOpenChat)
    SettingOption.FoldOpenChat -> copy(foldOpenChat = defaults.foldOpenChat)
    SettingOption.ListSwipe -> copy(listSwipe = defaults.listSwipe)
    SettingOption.TerminalKeys -> copy(terminalKeys = defaults.terminalKeys)
    SettingOption.TerminalKeyboard -> copy(terminalOpenKeyboard = defaults.terminalOpenKeyboard)
    SettingOption.TerminalFullscreen -> copy(terminalFullscreenByDefault = defaults.terminalFullscreenByDefault)
    SettingOption.Notifications -> copy(notifications = defaults.notifications)
    SettingOption.NotifyPermissions -> copy(notifyPermissions = defaults.notifyPermissions)
    SettingOption.NotifyQuestions -> copy(notifyQuestions = defaults.notifyQuestions)
    SettingOption.NotifyFinished -> copy(notifyFinished = defaults.notifyFinished)
    SettingOption.UpdateNotice -> copy(updateNotice = defaults.updateNotice)
    SettingOption.WhatsNewButton -> copy(whatsNewButton = defaults.whatsNewButton)
    SettingOption.SettingsStyle -> copy(settingsStyle = defaults.settingsStyle)
    SettingOption.DeveloperMode -> copy(developerMode = defaults.developerMode)
    SettingOption.EditMarks -> copy(showEditMarks = defaults.showEditMarks)
    SettingOption.PreviewHeight -> copy(settingsPreviewFraction = defaults.settingsPreviewFraction)
    SettingOption.DiffLines -> copy(diffPreviewLines = defaults.diffPreviewLines)
    SettingOption.MediaFilter -> copy(mediaFilter = defaults.mediaFilter)
    SettingOption.WrapFileLines -> copy(wrapFileLines = defaults.wrapFileLines)
    SettingOption.ReplySources -> copy(replySources = defaults.replySources)
    SettingOption.GitHubOnlySources -> copy(gitHubOnlySources = defaults.gitHubOnlySources)
    SettingOption.SourcesOfferTime -> copy(sourcesOfferTime = defaults.sourcesOfferTime)
    SettingOption.SiteIcons -> copy(siteIcons = defaults.siteIcons)
    SettingOption.ProjectIcons -> copy(projectIcons = defaults.projectIcons)
    SettingOption.ShowHiddenFiles -> copy(showHiddenFiles = defaults.showHiddenFiles)
    SettingOption.JoinFolders -> copy(joinSingleFolders = defaults.joinSingleFolders)
    SettingOption.FastScrollHide -> copy(fastScrollHideMs = defaults.fastScrollHideMs)
    SettingOption.SendWhileBusy -> copy(sendWhileBusy = defaults.sendWhileBusy)
    SettingOption.ImageQuality -> copy(imageQuality = defaults.imageQuality)
    SettingOption.RecentModels -> copy(recentModels = defaults.recentModels)
    SettingOption.ProjectOrder -> copy(projectSort = defaults.projectSort)
    SettingOption.TemporaryProjects -> copy(showTemporaryProjects = defaults.showTemporaryProjects)
    SettingOption.WorktreeProjects -> copy(showWorktreeProjects = defaults.showWorktreeProjects)
    SettingOption.RecentFolders -> copy(recentFolders = defaults.recentFolders)
    SettingOption.VoiceLength -> copy(voiceMaxMinutes = defaults.voiceMaxMinutes)
    SettingOption.ProjectCardCount -> copy(maxProjectCards = defaults.maxProjectCards)
    SettingOption.SessionDates -> copy(sessionDates = defaults.sessionDates)
    SettingOption.OnlyUnread -> copy(onlyUnreadSessions = defaults.onlyUnreadSessions)
    SettingOption.ArchivedToo -> copy(archivedSessionsToo = defaults.archivedSessionsToo)
    SettingOption.AssistantSource -> copy(assistantSource = defaults.assistantSource)
    SettingOption.AssistantButton -> copy(assistantButton = defaults.assistantButton)
    SettingOption.ConnectedServers -> copy(connectedServers = defaults.connectedServers)
    SettingOption.UndoTime -> copy(undoSeconds = defaults.undoSeconds)
    SettingOption.WidgetSessions -> copy(widgetSessions = defaults.widgetSessions)
    SettingOption.UsagePeriod -> copy(usagePeriod = defaults.usagePeriod)
    SettingOption.UpdateInterval -> copy(updateCheckHours = defaults.updateCheckHours)
    SettingOption.AppLock -> copy(appLock = defaults.appLock)
    SettingOption.AppLockOnLeave -> copy(appLockOnLeave = defaults.appLockOnLeave, appLockAfterMinutes = defaults.appLockAfterMinutes)
    SettingOption.AppLockOnScreenOff -> copy(appLockOnScreenOff = defaults.appLockOnScreenOff, appLockScreenOffMinutes = defaults.appLockScreenOffMinutes)
    SettingOption.AppLockTrustedWifi -> copy(appLockTrustedWifi = defaults.appLockTrustedWifi)
    SettingOption.AppLockTrustLocalServer -> copy(appLockTrustLocalServer = defaults.appLockTrustLocalServer)
    // Kept outside the settings, in the system and the secure storage; the last one is only a button.
    SettingOption.Language, SettingOption.VoiceKey, SettingOption.ResetText -> this
}
