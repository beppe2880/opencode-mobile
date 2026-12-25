package io.github.beppe2880.opencodemobile.feature.settings.customize

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import io.github.beppe2880.opencodemobile.core.domain.UpdateNoticeStyle
import io.github.beppe2880.opencodemobile.core.domain.VoiceEngine
import io.github.beppe2880.opencodemobile.core.domain.listBesideChat
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import io.github.beppe2880.opencodemobile.core.ui.platform.shareTargetSupported
import io.github.beppe2880.opencodemobile.core.ui.platform.wifiNameSupported
import io.github.beppe2880.opencodemobile.feature.settings.appLanguageSettingsSupported

/**
 * One control of Settings. [fields] are the [AppSettings] properties it changes (a test checks
 * that every property has one); [requires] is the switch that must be on for it to apply.
 */
enum class SettingOption(val fields: List<String>, val requires: SettingOption? = null) {
    Theme(listOf("theme")),
    OpenCodeTheme(listOf("openCodeTheme")),

    /** The quick size of every kind of text; the ones after it set each on its own ([TEXT_OPTIONS]). */
    TextSize(listOf("chatTextScale", "codeTextScale", "terminalTextScale", "interfaceTextScale")),
    ChatTextSize(listOf("chatTextScale")),
    CodeTextSize(listOf("codeTextScale")),
    CodeFont(listOf("codeFont")),
    TerminalTextSize(listOf("terminalTextScale")),
    TerminalFont(listOf("terminalFont", "terminalFontFile")),
    InterfaceTextSize(listOf("interfaceTextScale")),

    /** Default sizes and fonts; changes the properties of the options above. */
    ResetText(emptyList()),

    /** Chosen in the system settings of the app, which keep it. */
    Language(emptyList()),
    HeaderLine(listOf("chatHeaderLine")),
    HeaderStyle(listOf("chatHeaderStyle")),
    HeaderOpens(listOf("headerOpens")),
    ChangedFiles(listOf("changedFileView")),
    ShowReasoning(listOf("showReasoning")),
    GroupThoughts(listOf("groupThoughts")),
    GroupActivity(listOf("groupActivity")),
    ExpandTools(listOf("expandToolsByDefault")),
    ToolDetails(listOf("showToolDetails")),
    FullCommands(listOf("showFullCommands")),
    ToolMediaSize(listOf("toolMediaSize")),
    AttachedImageSize(listOf("attachedImageSize")),
    SelectionMenu(listOf("selectionMenu")),
    OutputLines(listOf("outputPreviewLines")),
    ShowCost(listOf("showCost")),
    PermissionsCollapsed(listOf("permissionsCollapsed")),
    QuestionsCollapsed(listOf("questionsCollapsed")),
    RunningChips(listOf("runningChips")),
    CompactRunningChips(listOf("compactRunningChips"), requires = RunningChips),
    ConfirmStop(listOf("confirmStopCommand")),
    FollowRunning(listOf("followRunningTools")),
    KeepLiveOpen(listOf("keepLiveStepsOpen"), requires = FollowRunning),
    LiveThinking(listOf("liveThinking"), requires = FollowRunning),
    LiveShell(listOf("liveShell"), requires = FollowRunning),
    LiveInterval(listOf("liveOutputIntervalMs"), requires = LiveShell),
    LiveEdits(listOf("liveEdits"), requires = FollowRunning),
    LiveReads(listOf("liveReads"), requires = FollowRunning),
    LiveOther(listOf("liveOther"), requires = FollowRunning),
    AgentOutline(listOf("agentColorOutline")),
    HideKeyboardAfterSend(listOf("hideKeyboardAfterSend")),
    ComposerReading(listOf("composerReading")),
    FullScreenOnScroll(listOf("fullScreenOnScroll")),
    OpenKeyboardAfterUndo(listOf("openKeyboardAfterUndo")),
    Dictation(listOf("dictation")),
    VoiceMode(listOf("voiceEngine"), requires = Dictation),
    VoiceProvider(listOf("sttProvider", "sttBaseUrl"), requires = VoiceMode),
    VoiceModel(listOf("sttModels"), requires = VoiceMode),

    /** The provider's API key, kept in secure storage rather than in the settings. */
    VoiceKey(emptyList(), requires = VoiceMode),
    VoiceLanguage(listOf("sttLanguageHint"), requires = VoiceMode),
    VoiceStyle(listOf("voiceRecordingStyle"), requires = VoiceMode),
    VoiceHold(listOf("voiceHoldToRecord"), requires = VoiceMode),
    SelectionApply(listOf("selectionApply")),
    CloseModelPickerOnSelect(listOf("closeModelPickerOnSelect")),
    NewChatModel(listOf("newChatModel")),
    ShareMenu(listOf("showInShareMenu")),
    ShareOpens(listOf("shareOpens"), requires = ShareMenu),
    RunningInList(listOf("showRunningWorkInList")),
    ProjectCards(listOf("projectCards")),
    UnreadSessions(listOf("unreadSessions")),
    SessionAttention(listOf("sessionAttention")),
    SessionListView(listOf("sessionListView"), requires = SessionAttention),
    SessionShortcuts(listOf("sessionShortcuts")),
    SwipeChats(listOf("chatSwipe")),

    /** Only with the chat list swipe ([ChatSwipe.SessionDrawer]). */
    SwipeSensitivity(listOf("swipeSensitivity"), requires = SwipeChats),
    ChatFastScroll(listOf("chatFastScroll")),
    ChatPromptToolbar(listOf("chatPromptToolbar")),
    PromptArrowsAtBottom(listOf("chatPromptArrowsAtBottom"), requires = ChatPromptToolbar),
    PromptIndex(listOf("chatPromptIndex"), requires = ChatPromptToolbar),
    PromptPosition(listOf("chatPromptPosition"), requires = PromptIndex),
    PromptIndexEnd(listOf("chatPromptIndexEnd"), requires = PromptIndex),
    PromptJumpLatest(listOf("chatPromptJumpLatest"), requires = ChatPromptToolbar),
    PromptHideIdle(listOf("chatPromptHideIdle"), requires = ChatPromptToolbar),
    PromptHideIdleDelay(listOf("chatPromptHideIdleMs"), requires = PromptHideIdle),
    SplitView(listOf("splitView")),

    /** Its panel choice turns off the options of the list beside the chat. */
    UnfoldedLayout(listOf("unfoldedLayout"), requires = SplitView),
    ListWidth(listOf("listPaneFraction"), requires = UnfoldedLayout),
    ListHandle(listOf("listPaneHandle"), requires = UnfoldedLayout),
    BackShowsList(listOf("backShowsList"), requires = ListHandle),
    UnfoldOpenChat(listOf("unfoldOpenChat"), requires = UnfoldedLayout),
    FoldOpenChat(listOf("foldOpenChat"), requires = UnfoldedLayout),
    ListSwipe(listOf("listSwipe"), requires = SplitView),
    TerminalKeys(listOf("terminalKeys")),
    TerminalKeyboard(listOf("terminalOpenKeyboard")),
    TerminalFullscreen(listOf("terminalFullscreenByDefault")),
    Notifications(listOf("notifications")),
    NotifyPermissions(listOf("notifyPermissions"), requires = Notifications),
    NotifyQuestions(listOf("notifyQuestions"), requires = Notifications),
    NotifyFinished(listOf("notifyFinished"), requires = Notifications),
    UpdateNotice(listOf("updateNotice")),
    WhatsNewButton(listOf("whatsNewButton")),
    SettingsStyle(listOf("settingsStyle")),
    DeveloperMode(listOf("developerMode")),
    EditMarks(listOf("showEditMarks")),
    PreviewHeight(listOf("settingsPreviewFraction")),
    DiffLines(listOf("diffPreviewLines")),
    MediaFilter(listOf("mediaFilter")),
    WrapFileLines(listOf("wrapFileLines")),
    ShowHiddenFiles(listOf("showHiddenFiles")),
    ProjectIcons(listOf("projectIcons")),
    ReplySources(listOf("replySources")),
    GitHubOnlySources(listOf("gitHubOnlySources"), requires = ReplySources),
    SourcesOfferTime(listOf("sourcesOfferTime"), requires = ReplySources),
    SiteIcons(listOf("siteIcons")),
    JoinFolders(listOf("joinSingleFolders")),
    FastScrollHide(listOf("fastScrollHideMs"), requires = ChatFastScroll),
    SendWhileBusy(listOf("sendWhileBusy")),
    ImageQuality(listOf("imageQuality")),
    RecentModels(listOf("recentModels")),
    ProjectOrder(listOf("projectSort")),
    TemporaryProjects(listOf("showTemporaryProjects")),
    WorktreeProjects(listOf("showWorktreeProjects")),
    RecentFolders(listOf("recentFolders")),
    VoiceLength(listOf("voiceMaxMinutes"), requires = VoiceMode),
    ProjectCardCount(listOf("maxProjectCards"), requires = ProjectCards),
    SessionDates(listOf("sessionDates")),
    OnlyUnread(listOf("onlyUnreadSessions")),
    ArchivedToo(listOf("archivedSessionsToo")),
    AssistantSource(listOf("assistantSource")),
    AssistantButton(listOf("assistantButton")),
    ConnectedServers(listOf("connectedServers")),
    UndoTime(listOf("undoSeconds")),
    WidgetSessions(listOf("widgetSessions")),
    UsagePeriod(listOf("usagePeriod")),
    UpdateInterval(listOf("updateCheckHours")),
    AppLock(listOf("appLock")),

    /** One choice: never, right away, or after some minutes in other apps. */
    AppLockOnLeave(listOf("appLockOnLeave", "appLockAfterMinutes"), requires = AppLock),
    AppLockOnScreenOff(listOf("appLockOnScreenOff", "appLockScreenOffMinutes"), requires = AppLock),

    /** Android only: the name of the Wi-Fi network needs the location permission there. */
    AppLockTrustedWifi(listOf("appLockTrustedWifi"), requires = AppLock),
    AppLockTrustLocalServer(listOf("appLockTrustLocalServer"), requires = AppLock),
    ;

    /** The first part of its [area] that offers this option: where the Preview style opens it. */
    val part: SettingsPart get() = SettingsPart.of(area).first { this in it.options }
}

/** Properties no option changes: the one-time notifications explanation, and the beta features, which have their switch in About. */
internal val UNLISTED_FIELDS = setOf("notificationsIntroShown", "betaFeatures")

/** Every option of this part of a preview, applying or not. */
val SettingsPart.options: List<SettingOption>
    get() = when (this) {
        SettingsPart.Theme -> listOf(SettingOption.Theme, SettingOption.OpenCodeTheme, SettingOption.Language) + SETTINGS_PAGE_OPTIONS
        // The theme also colors the markdown of answers.
        SettingsPart.TextSize -> listOf(SettingOption.TextSize) + TEXT_OPTIONS + SettingOption.OpenCodeTheme
        // Browse files opens from the menu of the header.
        SettingsPart.Header -> listOf(
            SettingOption.HeaderLine,
            SettingOption.HeaderStyle,
            SettingOption.HeaderOpens,
            SettingOption.ChangedFiles,
            SettingOption.WrapFileLines,
            SettingOption.ShowHiddenFiles,
            SettingOption.JoinFolders,
        )
        // The images attached to a prompt show above its bubble, on the scale of those the agent reads.
        // The handle that moves through the messages shows on the edge of the transcript.
        SettingsPart.Messages -> listOf(
            SettingOption.SelectionMenu,
            SettingOption.ChatTextSize,
            SettingOption.CodeTextSize,
            SettingOption.CodeFont,
            SettingOption.OpenCodeTheme,
            SettingOption.AttachedImageSize,
            SettingOption.MediaFilter,
            SettingOption.ChatFastScroll,
            SettingOption.FastScrollHide,
        )
        SettingsPart.Thoughts -> listOf(SettingOption.ShowReasoning, SettingOption.GroupThoughts, SettingOption.GroupActivity)
        SettingsPart.Tools -> listOf(
            SettingOption.ExpandTools,
            SettingOption.ToolDetails,
            SettingOption.FullCommands,
            SettingOption.ToolMediaSize,
            SettingOption.OutputLines,
            SettingOption.DiffLines,
            SettingOption.GroupActivity,
        )
        SettingsPart.Activity -> listOf(
            SettingOption.GroupActivity,
            SettingOption.ShowReasoning,
            SettingOption.GroupThoughts,
            SettingOption.ExpandTools,
            SettingOption.ToolDetails,
            SettingOption.FullCommands,
            SettingOption.ToolMediaSize,
            SettingOption.OutputLines,
            SettingOption.DiffLines,
        )
        SettingsPart.Footer -> listOf(
            SettingOption.ReplySources,
            SettingOption.GitHubOnlySources,
            SettingOption.SourcesOfferTime,
            SettingOption.SiteIcons,
            SettingOption.ShowCost,
        )
        // Everything above the composer: the pending cards and the running chips.
        SettingsPart.PendingCards -> listOf(
            SettingOption.PermissionsCollapsed,
            SettingOption.QuestionsCollapsed,
            SettingOption.RunningChips,
            SettingOption.CompactRunningChips,
        ) + NAVIGATION_TOOLBAR_OPTIONS
        SettingsPart.RunningLine -> listOf(SettingOption.ConfirmStop)
        SettingsPart.LiveStep -> listOf(SettingOption.FollowRunning, SettingOption.KeepLiveOpen)
        SettingsPart.LiveThinking -> listOf(SettingOption.LiveThinking)
        SettingsPart.LiveShell -> listOf(SettingOption.LiveShell, SettingOption.LiveInterval, SettingOption.OutputLines)
        SettingsPart.LiveEdits -> listOf(SettingOption.LiveEdits, SettingOption.DiffLines)
        SettingsPart.LiveReads -> listOf(SettingOption.LiveReads)
        SettingsPart.LiveOther -> listOf(SettingOption.LiveOther)
        SettingsPart.ComposerBox -> listOf(
            SettingOption.AgentOutline,
            SettingOption.HideKeyboardAfterSend,
            SettingOption.OpenKeyboardAfterUndo,
            SettingOption.ComposerReading,
            SettingOption.FullScreenOnScroll,
            SettingOption.SendWhileBusy,
            SettingOption.ImageQuality,
            SettingOption.Dictation,
        )
        SettingsPart.VoiceInput -> VOICE_OPTIONS
        SettingsPart.SelectionTiming -> listOf(
            SettingOption.SelectionApply,
            SettingOption.CloseModelPickerOnSelect,
            SettingOption.RecentModels,
            SettingOption.AgentOutline,
        )
        // Sharing from other apps opens the new chat sheet: the live demo reaches sharing there.
        SettingsPart.NewChat -> listOf(SettingOption.NewChatModel) + NEW_SESSION_OPTIONS + listOf(SettingOption.ShareMenu, SettingOption.ShareOpens)
        SettingsPart.ShareTarget -> listOf(SettingOption.ShareMenu, SettingOption.ShareOpens)
        // The running work the rows count, and stopping it.
        SettingsPart.SessionRows -> listOf(
            SettingOption.RunningInList,
            SettingOption.ProjectCards,
            SettingOption.ProjectCardCount,
            SettingOption.ProjectIcons,
            SettingOption.UnreadSessions,
            SettingOption.SessionAttention,
            SettingOption.SessionListView,
            SettingOption.SessionShortcuts,
            SettingOption.ConfirmStop,
        ) + LIST_START_OPTIONS + SESSION_LIMIT_OPTIONS + ASSISTANT_OPTIONS
        SettingsPart.SwipeChats -> listOf(SettingOption.SwipeChats, SettingOption.SwipeSensitivity)
        SettingsPart.SplitView -> LARGE_SCREEN_OPTIONS
        SettingsPart.KeyBar -> listOf(SettingOption.TerminalKeys, SettingOption.TerminalKeyboard)
        SettingsPart.TerminalKeyboard -> listOf(SettingOption.TerminalKeyboard)
        SettingsPart.TerminalFullscreen -> listOf(SettingOption.TerminalFullscreen, SettingOption.TerminalTextSize, SettingOption.TerminalFont)
        SettingsPart.NotificationShade -> listOf(SettingOption.Notifications)
        SettingsPart.PermissionNotification -> listOf(SettingOption.NotifyPermissions)
        SettingsPart.QuestionNotification -> listOf(SettingOption.NotifyQuestions)
        SettingsPart.FinishedNotification -> listOf(SettingOption.NotifyFinished)
        SettingsPart.UpdateNotice -> listOf(SettingOption.UpdateNotice, SettingOption.UpdateInterval, SettingOption.WhatsNewButton)
        SettingsPart.LockScreen -> APP_LOCK_OPTIONS
    }

/** The size and font of each kind of text, in the order Settings lists them: one group, for who wants more than the quick size. */
val TEXT_OPTIONS: List<SettingOption> = listOf(
    SettingOption.ChatTextSize,
    SettingOption.CodeTextSize,
    SettingOption.CodeFont,
    SettingOption.TerminalTextSize,
    SettingOption.TerminalFont,
    SettingOption.InterfaceTextSize,
    SettingOption.ResetText,
)

/** The prompt toolbar and what it shows, in the order Settings lists them; the preview of the navigation shows them all. */
val NAVIGATION_TOOLBAR_OPTIONS: List<SettingOption> = listOf(
    SettingOption.ChatPromptToolbar,
    SettingOption.PromptArrowsAtBottom,
    SettingOption.PromptIndex,
    SettingOption.PromptPosition,
    SettingOption.PromptIndexEnd,
    SettingOption.PromptJumpLatest,
    SettingOption.PromptHideIdle,
    SettingOption.PromptHideIdleDelay,
)

/** The app lock, when it asks again and where it does not, in the order Settings lists them. */
val APP_LOCK_OPTIONS: List<SettingOption> = listOf(
    SettingOption.AppLock,
    SettingOption.AppLockOnLeave,
    SettingOption.AppLockOnScreenOff,
    SettingOption.AppLockTrustedWifi,
    SettingOption.AppLockTrustLocalServer,
)

/** The microphone and what turns the voice into text, in the order Settings lists them. */
val VOICE_OPTIONS: List<SettingOption> = listOf(
    SettingOption.Dictation,
    SettingOption.VoiceMode,
    SettingOption.VoiceProvider,
    SettingOption.VoiceModel,
    SettingOption.VoiceKey,
    SettingOption.VoiceLanguage,
    SettingOption.VoiceStyle,
    SettingOption.VoiceHold,
    SettingOption.VoiceLength,
)

/** How Settings itself looks. */
val SETTINGS_PAGE_OPTIONS: List<SettingOption> =
    listOf(SettingOption.SettingsStyle, SettingOption.DeveloperMode, SettingOption.EditMarks, SettingOption.PreviewHeight)

/** What the New session sheet lists. */
val NEW_SESSION_OPTIONS: List<SettingOption> =
    listOf(SettingOption.ProjectOrder, SettingOption.TemporaryProjects, SettingOption.WorktreeProjects, SettingOption.RecentFolders)

/** The filters the session list starts with. */
val LIST_START_OPTIONS: List<SettingOption> = listOf(SettingOption.SessionDates, SettingOption.OnlyUnread, SettingOption.ArchivedToo)

/** How many sessions and servers are kept in sight, and for how long. */
val SESSION_LIMIT_OPTIONS: List<SettingOption> =
    listOf(SettingOption.ConnectedServers, SettingOption.UndoTime, SettingOption.WidgetSessions, SettingOption.UsagePeriod)

val ASSISTANT_OPTIONS: List<SettingOption> = listOf(SettingOption.AssistantSource, SettingOption.AssistantButton)

/** The list beside the chat, folding and unfolding, the divider and the swipe, in the order Settings lists them. */
val LARGE_SCREEN_OPTIONS: List<SettingOption> = listOf(
    SettingOption.SplitView,
    SettingOption.UnfoldedLayout,
    SettingOption.ListWidth,
    SettingOption.UnfoldOpenChat,
    SettingOption.FoldOpenChat,
    SettingOption.ListHandle,
    SettingOption.BackShowsList,
    SettingOption.ListSwipe,
)

/**
 * Whether the option changes anything with [settings]: a folder path alone has no style (the
 * initial Diff tab applies to the Diff button, so it stays), and the kinds of a switched off feature are hidden. [notificationsOn] is the
 * notification switch together with the system permission.
 */
fun SettingOption.appliesTo(settings: AppSettings, notificationsOn: Boolean = settings.notifications): Boolean = when (this) {
    SettingOption.HeaderStyle -> settings.chatHeaderLine != ChatHeaderLine.Folder
    SettingOption.KeepLiveOpen, SettingOption.LiveThinking, SettingOption.LiveShell, SettingOption.LiveEdits,
    SettingOption.LiveReads, SettingOption.LiveOther,
    -> settings.followRunningTools
    SettingOption.LiveInterval -> settings.followRunningTools && settings.liveShell
    SettingOption.CompactRunningChips -> settings.runningChips
    SettingOption.ProjectCardCount -> settings.projectCards
    SettingOption.FastScrollHide -> settings.chatFastScroll
    SettingOption.OnlyUnread -> settings.unreadSessions != UnreadSessions.Off
    SettingOption.UpdateInterval -> settings.updateNotice != UpdateNoticeStyle.Off
    SettingOption.SessionListView -> settings.sessionAttention
    SettingOption.PromptArrowsAtBottom, SettingOption.PromptIndex, SettingOption.PromptJumpLatest, SettingOption.PromptHideIdle,
    -> settings.chatPromptToolbar
    SettingOption.PromptPosition, SettingOption.PromptIndexEnd -> settings.chatPromptToolbar && settings.chatPromptIndex
    SettingOption.PromptHideIdleDelay -> settings.chatPromptToolbar && settings.chatPromptHideIdle
    SettingOption.UnfoldedLayout, SettingOption.ListSwipe -> settings.splitView
    SettingOption.ListWidth, SettingOption.ListHandle, SettingOption.UnfoldOpenChat, SettingOption.FoldOpenChat -> settings.listBesideChat
    SettingOption.BackShowsList -> settings.listBesideChat && settings.listPaneHandle
    SettingOption.NotifyPermissions, SettingOption.NotifyQuestions, SettingOption.NotifyFinished -> notificationsOn
    SettingOption.VoiceMode -> settings.dictation
    SettingOption.VoiceProvider, SettingOption.VoiceModel, SettingOption.VoiceKey, SettingOption.VoiceLanguage,
    SettingOption.VoiceStyle, SettingOption.VoiceHold, SettingOption.VoiceLength,
    ->
        settings.dictation && settings.voiceEngine == VoiceEngine.Cloud
    SettingOption.ShareMenu -> supported
    SettingOption.ShareOpens -> supported && settings.showInShareMenu
    SettingOption.SwipeSensitivity -> settings.chatSwipe == ChatSwipe.SessionDrawer
    SettingOption.AppLockOnLeave, SettingOption.AppLockOnScreenOff, SettingOption.AppLockTrustedWifi,
    SettingOption.AppLockTrustLocalServer,
    -> settings.appLock
    else -> true
}

/** Words search also finds the option by in every language, besides its translated texts. */
internal val SettingOption.searchKeywords: List<String>
    get() = when (this) {
        SettingOption.Language -> listOf("language", "locale", "translation", "english")
        SettingOption.ChangedFiles -> listOf("diff", "file", "browse", "git", "changes", "source", "full")
        SettingOption.LiveEdits -> listOf("diff", "edit", "write", "patch")
        SettingOption.LiveReads -> listOf("read", "grep", "glob", "list", "search")
        SettingOption.OpenCodeTheme -> listOf("theme", "colors", "opencode", "markdown")
        SettingOption.TextSize -> listOf("font", "text", "size", "zoom", "scale", "bigger", "smaller")
        SettingOption.ChatTextSize -> listOf("font", "text", "size", "zoom", "scale", "message", "prompt", "answer")
        SettingOption.CodeTextSize -> listOf("font", "text", "size", "zoom", "scale", "diff", "monospace")
        SettingOption.TerminalTextSize -> listOf("font", "text", "size", "zoom", "scale", "shell", "monospace")
        SettingOption.InterfaceTextSize -> listOf("font", "text", "size", "zoom", "scale", "ui", "menu", "list")
        SettingOption.CodeFont -> listOf("font", "typeface", "monospace", "ibm plex mono", "jetbrains mono", "diff")
        SettingOption.TerminalFont ->
            listOf("font", "typeface", "monospace", "ibm plex mono", "jetbrains mono", "shell", "import", "ttf", "otf", "nerd font", "icons", "powerline")
        SettingOption.ResetText -> listOf("font", "text", "size", "default", "reset")
        SettingOption.ToolMediaSize -> listOf("screenshot", "image", "picture", "preview")
        SettingOption.AttachedImageSize -> listOf("attachment", "image", "picture", "photo", "screenshot", "thumbnail", "size")
        SettingOption.SelectionMenu ->
            listOf("select", "text", "copy", "ask", "share", "speak", "read aloud", "translate", "look up", "dictionary", "long press", "menu")
        SettingOption.CloseModelPickerOnSelect -> listOf("model", "picker", "reasoning", "default", "close")
        SettingOption.HideKeyboardAfterSend -> listOf("keyboard", "send", "hide", "close", "focus")
        SettingOption.ComposerReading -> listOf("compact", "shrink", "one line", "two rows", "keyboard", "message box", "composer", "space")
        SettingOption.FullScreenOnScroll -> listOf("full screen", "fullscreen", "immersive", "header", "hide", "scroll", "space")
        SettingOption.OpenKeyboardAfterUndo -> listOf("keyboard", "undo", "revert", "open", "focus", "composer")
        SettingOption.SwipeChats -> listOf("swipe", "gesture", "drawer", "sidebar")
        SettingOption.SplitView, SettingOption.UnfoldedLayout -> listOf("split", "tablet", "foldable", "wide", "sidebar")
        SettingOption.UnfoldOpenChat, SettingOption.FoldOpenChat -> listOf("fold", "unfold", "foldable", "split")
        SettingOption.ListSwipe -> listOf("swipe", "gesture", "sidebar", "split")
        SettingOption.SwipeSensitivity -> listOf("swipe", "sensitivity", "gesture", "drawer", "threshold")
        SettingOption.ChatFastScroll -> listOf("scroll", "scrollbar", "fast scroll", "handle", "thumb", "drag", "top", "jump")
        SettingOption.CompactRunningChips -> listOf("running", "chips", "shells", "agents", "subagents", "counters", "compact", "icons")
        SettingOption.ChatPromptToolbar -> listOf("prompt", "previous", "next", "toolbar", "navigation", "latest", "jump")
        SettingOption.PromptArrowsAtBottom -> listOf("arrows", "previous", "next", "prompt", "bottom", "latest")
        SettingOption.PromptIndex -> listOf("prompt", "list", "index", "all prompts")
        SettingOption.PromptPosition -> listOf("prompt", "number", "position", "count")
        SettingOption.PromptIndexEnd -> listOf("prompt", "list", "right", "end", "left", "side", "position")
        SettingOption.PromptJumpLatest -> listOf("latest", "bottom", "jump", "new messages", "down")
        SettingOption.PromptHideIdle -> listOf("hide", "idle", "auto", "arrows", "buttons", "toolbar")
        SettingOption.PromptHideIdleDelay -> listOf("delay", "seconds", "time", "hide", "idle", "wait")
        SettingOption.UnreadSessions -> listOf("unread", "read", "dot", "group", "viewed")
        SettingOption.SessionAttention -> listOf("attention", "needs attention", "all", "review", "plain", "waiting", "filter")
        SettingOption.SessionListView -> listOf("attention", "waiting", "permission", "question", "unread", "all", "review", "filter")
        SettingOption.ProjectCards -> listOf("project", "filter", "cards", "chips", "folder")
        SettingOption.ReplySources -> listOf("sources", "links", "references", "citations", "websites", "hide all")
        SettingOption.GitHubOnlySources -> listOf("sources", "links", "github", "issue", "pull request", "hide")
        SettingOption.SourcesOfferTime -> listOf("sources", "hide all", "undo", "seconds", "time", "automatic", "delay")
        SettingOption.SiteIcons -> listOf("favicon", "website", "icon", "download", "privacy", "link", "github", "title")
        SettingOption.ProjectIcons -> listOf("project", "icon", "logo", "favicon", "avatar", "letter", "picture")
        SettingOption.SessionShortcuts -> listOf("bulk", "selection", "toolbar", "overflow", "shortcuts", "pin", "rename", "delete")
        // "Check for updates" is under this choice.
        SettingOption.UpdateNotice -> listOf("check", "update", "version", "release", "changelog")
        SettingOption.WhatsNewButton -> listOf("tips", "whats new", "features", "changelog", "button")
        SettingOption.AppLock -> listOf("lock", "security", "privacy", "biometric", "face id", "touch id", "fingerprint", "passcode", "pin")
        SettingOption.AppLockOnLeave -> listOf("lock", "timeout", "leave", "background", "minutes", "away")
        SettingOption.AppLockOnScreenOff -> listOf("lock", "screen", "off", "sleep", "minutes")
        SettingOption.AppLockTrustedWifi -> listOf("lock", "wifi", "wi-fi", "network", "trusted", "home", "ssid")
        SettingOption.AppLockTrustLocalServer -> listOf("lock", "lan", "local", "network", "server", "trusted", "home")
        SettingOption.SettingsStyle -> listOf("settings", "list", "preview", "style")
        SettingOption.DeveloperMode -> listOf("advanced", "developer", "expert")
        SettingOption.EditMarks -> listOf("pencil", "edit", "preview", "outline")
        SettingOption.PreviewHeight -> listOf("preview", "height", "size")
        SettingOption.DiffLines -> listOf("diff", "lines", "show more", "patch")
        SettingOption.MediaFilter -> listOf("gallery", "media", "images", "videos", "links")
        SettingOption.WrapFileLines -> listOf("wrap", "long lines", "file", "viewer", "scroll")
        SettingOption.ShowHiddenFiles -> listOf("hidden", "dotfiles", "gitignore", "ignored", "node_modules", "browse", "files")
        SettingOption.JoinFolders -> listOf("compact", "folders", "join", "single", "package", "path", "browse", "files")
        SettingOption.FastScrollHide -> listOf("scroll", "handle", "hide", "delay", "seconds")
        SettingOption.SendWhileBusy -> listOf("steer", "queue", "send", "busy", "running", "wait")
        SettingOption.ImageQuality -> listOf("attachment", "photo", "original", "compressed", "optimized")
        SettingOption.RecentModels -> listOf("recent", "model", "picker")
        SettingOption.ProjectOrder -> listOf("project", "sort", "order", "new session")
        SettingOption.TemporaryProjects -> listOf("project", "temporary", "tmp", "folder")
        SettingOption.WorktreeProjects -> listOf("project", "worktree", "git")
        SettingOption.RecentFolders -> listOf("recent", "folder", "browser")
        SettingOption.VoiceLength -> listOf("recording", "minutes", "limit", "microphone")
        SettingOption.ProjectCardCount -> listOf("project", "cards", "how many", "limit")
        SettingOption.SessionDates -> listOf("filter", "date", "today", "days", "old")
        SettingOption.OnlyUnread -> listOf("filter", "unread", "new")
        SettingOption.ArchivedToo -> listOf("filter", "archive", "archived")
        SettingOption.AssistantSource -> listOf("ai", "agent", "api key", "assistant")
        SettingOption.AssistantButton -> listOf("ai", "personalize", "button", "assistant")
        SettingOption.ConnectedServers -> listOf("server", "connection", "battery")
        SettingOption.UndoTime -> listOf("undo", "archive", "seconds", "snackbar")
        SettingOption.WidgetSessions -> listOf("widget", "home screen")
        SettingOption.UsagePeriod -> listOf("usage", "statistics", "cost", "tokens", "days")
        SettingOption.UpdateInterval -> listOf("update", "check", "hours")
        else -> emptyList()
    }

/** Whether the option exists on this platform: nothing can be shared to the iOS app yet, nor can it read the Wi-Fi name. */
val SettingOption.supported: Boolean
    get() = when (this) {
        SettingOption.ShareMenu, SettingOption.ShareOpens -> shareTargetSupported
        SettingOption.Language -> appLanguageSettingsSupported
        SettingOption.AppLockTrustedWifi -> wifiNameSupported
        else -> true
    }

/** What folding and unfolding do with an open chat: only foldables have them. */
val FOLDING_OPTIONS: List<SettingOption> = listOf(SettingOption.UnfoldOpenChat, SettingOption.FoldOpenChat)

/**
 * Whether the option can be shown on this device: it exists on this platform ([supported]), the
 * large screen ones where the app can get a wide window, and those about folding on foldables.
 */
fun SettingOption.availableOn(screen: ScreenCapabilities): Boolean {
    if (!supported) return false
    return when (this) {
        in FOLDING_OPTIONS -> screen.foldable
        in LARGE_SCREEN_OPTIONS -> screen.largeScreen
        else -> true
    }
}

/**
 * Whether the preview shows this part with [settings]: grouped thinking and tools make one row,
 * and hidden reasoning has no row. Its options stay reachable to bring it back.
 */
fun SettingsPart.shownWith(settings: AppSettings): Boolean = when (this) {
    SettingsPart.Thoughts -> settings.showReasoning && !settings.groupActivity
    SettingsPart.Tools -> !settings.groupActivity
    SettingsPart.Activity -> settings.groupActivity
    else -> true
}

/**
 * The parts the real screens mark for the live demo's edit mode (with `Modifier.editable`), and
 * so the options it reaches. The others have no element of their own on the real screens: the
 * theme and swiping concern whole screens, running steps and notifications only exist while an
 * agent works or the app is in the background. Their options stay in the list and the previews.
 */
val EDIT_MODE_PARTS: List<SettingsPart> = listOf(
    SettingsPart.Header,
    SettingsPart.RunningLine,
    SettingsPart.Messages,
    SettingsPart.Thoughts,
    SettingsPart.Tools,
    SettingsPart.Activity,
    SettingsPart.Footer,
    SettingsPart.PendingCards,
    SettingsPart.ComposerBox,
    SettingsPart.VoiceInput,
    SettingsPart.SelectionTiming,
    SettingsPart.SessionRows,
    SettingsPart.NewChat,
    SettingsPart.SplitView,
    SettingsPart.UpdateNotice,
    SettingsPart.KeyBar,
    SettingsPart.TerminalFullscreen,
)
