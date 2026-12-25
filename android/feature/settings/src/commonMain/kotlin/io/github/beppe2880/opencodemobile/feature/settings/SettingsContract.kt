package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontFamily
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AttachedImageSize
import io.github.beppe2880.opencodemobile.core.domain.ChangedFileView
import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderStyle
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.ComposerReading
import io.github.beppe2880.opencodemobile.core.domain.FoldChat
import io.github.beppe2880.opencodemobile.core.domain.ImportedFont
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsStatus
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.SelectionApply
import io.github.beppe2880.opencodemobile.core.domain.SelectionMenuItem
import io.github.beppe2880.opencodemobile.core.domain.ServerLink
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.SessionListView
import io.github.beppe2880.opencodemobile.core.domain.SessionShortcut
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.SettingsStyle
import io.github.beppe2880.opencodemobile.core.domain.ShareOpens
import io.github.beppe2880.opencodemobile.core.domain.SttProvider
import io.github.beppe2880.opencodemobile.core.domain.SwipeSensitivity
import io.github.beppe2880.opencodemobile.core.domain.TerminalFont
import io.github.beppe2880.opencodemobile.core.domain.TextRole
import io.github.beppe2880.opencodemobile.core.domain.ThemeMode
import io.github.beppe2880.opencodemobile.core.domain.ToolMediaSize
import io.github.beppe2880.opencodemobile.core.domain.TranscriptionError
import io.github.beppe2880.opencodemobile.core.domain.UnfoldChat
import io.github.beppe2880.opencodemobile.core.domain.UnfoldedLayout
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import io.github.beppe2880.opencodemobile.core.domain.UpdateNoticeStyle
import io.github.beppe2880.opencodemobile.core.domain.VoiceEngine
import io.github.beppe2880.opencodemobile.core.domain.VoiceRecordingStyle
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontProblem
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.feature.settings.assistant.SettingAccess
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget

/** Build information provided by the app module. */
data class AppInfo(
    val versionName: String,
    val apiVersion: String,
    /** Where this platform's app is updated from. */
    val updateTarget: UpdateTarget,
    /** This build can run a server on the phone through OpenCode Runtime (the Android GitHub build). */
    val thisDevice: Boolean = false,
    /** This build offers its features in beta; without it they stay hidden, whatever was saved. */
    val betaAvailable: Boolean = false,
) {
    /** This build has something for [AppSettings.betaFeatures] to show: only then its switch appears. */
    val hasBetaFeatures: Boolean get() = betaAvailable && thisDevice

    /** What the build offers with [settings]: features in beta count only once they are turned on. */
    fun offered(settings: AppSettings): AppInfo = copy(thisDevice = hasBetaFeatures && settings.betaFeatures)
}

@Immutable
data class SettingsState(
    val servers: List<ServerProfile> = emptyList(),
    val activeServerId: String? = null,
    /** The active server rejected the saved credentials: it is selected but no longer signed in. */
    val signInExpired: Boolean = false,
    /** What refuses the active server is Cloudflare Access: its service token is to be renewed, not the sign-in. */
    val accessBlocked: Boolean = false,
    /** The saved servers connected now, with the version each reported. */
    val serverLinks: Map<String, ServerLink> = emptyMap(),
    val settings: AppSettings = AppSettings(),
    val serverVersion: String? = null,
    val serverVersionLoading: Boolean = false,
    val appVersion: String = "",
    val apiVersion: String = "",
    /** The build has features in beta, so About shows their switch. */
    val hasBetaFeatures: Boolean = false,
    /** Where this platform's app is updated from, for the update banner's preview. */
    val updateTarget: UpdateTarget = UpdateTarget.Android,
    val renaming: ServerProfile? = null,
    val removing: ServerProfile? = null,
    /** The server whose Cloudflare Access service token is being edited. */
    val editingAccess: ServerProfile? = null,
    /** The server is checking the new token. */
    val accessSaving: Boolean = false,
    val accessError: UiText? = null,
    /** Adding the current Wi-Fi network failed: not on Wi-Fi, or the system hid its name. */
    val wifiNameMissing: Boolean = false,
    /** The confirmation to reset every setting is open. */
    val resetting: Boolean = false,
    /** The category whose reset waits for a confirmation. */
    val resettingArea: SettingsArea? = null,
    /** What was tapped is behind Developer mode: asks to turn it on and go there. */
    val developerPrompt: DeveloperPrompt? = null,
    /** The system lets the app post notifications. */
    val notificationsAllowed: Boolean = true,
    /** The permission was denied: only the system settings can grant it now. */
    val notificationsBlocked: Boolean = false,
    /**
     * The open category: its page in the List style, its preview in the Preview style; null on
     * the first page. Wide windows show the first page beside it.
     */
    val area: SettingsArea? = null,
    /** The part of the preview whose options are in view. */
    val selected: SettingsPart? = null,
    /** The option a search result opened: highlighted on the page, or until another part is picked. */
    val focus: SettingOption? = null,
    /** The option a link opened: on its page even while Developer mode hides it, and Back returns to where the link was. */
    val linked: SettingOption? = null,
    /** Chat previews show the agent at work instead of a finished answer. */
    val running: Boolean = false,
    /** Text of the search field; categories and options matching it replace the categories. */
    val query: String = "",
    /** Speech-to-text providers with an API key saved on this device. */
    val sttKeys: Set<SttProvider> = emptySet(),
    /** The last "Test" of the cloud voice settings; null before one or after a change. */
    val sttTest: SttTest? = null,
    /** Models a provider listed when asked (OpenRouter); shown with the curated ones. */
    val sttListedModels: Map<SttProvider, List<String>> = emptyMap(),
    val sttModelsLoading: Boolean = false,
    /** "Star on GitHub" was opened in this run of the app: About thanks for it until a restart. */
    val starred: Boolean = false,
    /** The fonts imported for the terminal. */
    val importedFonts: List<ImportedFont> = emptyList(),
    /** The font the terminal uses now, with the file of an imported one; null until it is read. */
    val terminalFont: TerminalFont? = null,
    val nerdFonts: NerdFontsStatus = NerdFontsStatus.Missing,
    /** The file of the Nerd Fonts icons, to draw samples with; null until they are downloaded and read. */
    val nerdFontsFile: ByteArray? = null,
    /** A font picked from the phone, shown before it is imported. */
    val fontPreview: FontPreview? = null,
    val fontImporting: Boolean = false,
    /** Why the last file picked cannot be used. */
    val fontProblem: FontProblem? = null,
    val renamingFont: ImportedFont? = null,
    val removingFont: ImportedFont? = null,
    /** Fonts can be imported, renamed and removed here, not only chosen. */
    val managesFonts: Boolean = true,
) {
    /** Notifications are on and the system lets the app post them. */
    val notificationsOn: Boolean get() = settings.notifications && notificationsAllowed
}

/** A font about to be imported: its [bytes], and [family] to draw a sample with. */
class FontPreview(val name: String, val monospaced: Boolean, val bytes: ByteArray, val family: FontFamily?)

/** A Developer mode option found by search, or a [part] of a preview with only such options, tapped while Developer mode is off. */
data class DeveloperPrompt(val area: SettingsArea, val part: SettingsPart?, val option: SettingOption? = null)

/** Outcome of the speech-to-text "Test" button. */
sealed interface SttTest {
    data object Running : SttTest
    data object Passed : SttTest

    data class Failed(val error: TranscriptionError) : SttTest
}

sealed interface SettingsEvent {
    /** Back from the open category to the first page, or out of Settings from the first page. */
    data object Back : SettingsEvent

    /** Out of Settings even with a category open, as on wide windows that show both. */
    data object Leave : SettingsEvent
    data object AddServer : SettingsEvent
    data object OpenUsage : SettingsEvent

    /** "Ask AI", with a [request] to start from. */
    data class OpenAssistant(val request: String? = null) : SettingsEvent

    /** The release history of the app, from About. */
    data object OpenWhatsNew : SettingsEvent

    /** "Star on GitHub" in About: opens the repository of the app. */
    data object StarOnGitHub : SettingsEvent

    /** Opens a category, at [part] of its preview or at [option] (the part of [option] in the Preview style). */
    data class OpenArea(val area: SettingsArea, val part: SettingsPart? = null, val option: SettingOption? = null) : SettingsEvent
    data object CloseArea : SettingsEvent

    /** A part of the preview was tapped, or its options scrolled into view. */
    data class SelectPart(val part: SettingsPart) : SettingsEvent
    data class PreviewRunning(val running: Boolean) : SettingsEvent
    data class QueryChanged(val query: String) : SettingsEvent
    data class EditMarksChanged(val visible: Boolean) : SettingsEvent
    data class DeveloperModeChanged(val enabled: Boolean) : SettingsEvent

    /** Turns Developer mode on and opens what [SettingsState.developerPrompt] asks about. */
    data object ConfirmDeveloperMode : SettingsEvent
    data class SettingsStyleChanged(val style: SettingsStyle) : SettingsEvent

    /** The divider between preview and options was dragged, or a size was picked; 0 hides the preview. */
    data class PreviewFractionChanged(val fraction: Float) : SettingsEvent

    /** The terminal key bar goes back to its default keys. */
    data object ResetTerminalKeys : SettingsEvent
    data class SelectServer(val serverId: String, val returnToSessions: Boolean = false) : SettingsEvent

    /** How many saved servers stay connected at once, the active one included. */
    data class ConnectedServersChanged(val count: Int) : SettingsEvent
    data class RequestRename(val server: ServerProfile) : SettingsEvent
    data class ConfirmRename(val name: String) : SettingsEvent
    data class RequestRemove(val server: ServerProfile) : SettingsEvent

    /** Opens the Cloudflare Access service token of [server], to set, replace or remove it. */
    data class RequestAccess(val server: ServerProfile) : SettingsEvent

    /** [RequestAccess] for the saved server [serverId], from outside Settings. */
    data class EditAccess(val serverId: String) : SettingsEvent
    data class SaveAccess(val clientId: String, val clientSecret: String) : SettingsEvent
    data object RemoveAccess : SettingsEvent

    /** Opens the sign-in of [serverId] with its address filled in, to renew its credentials. */
    data class SignInAgain(val serverId: String) : SettingsEvent
    data object ConfirmRemove : SettingsEvent
    data object DismissDialog : SettingsEvent

    /** An option without an event of its own took the value with this id (see [SettingAccess.Editable]). */
    data class ValueChanged(val option: SettingOption, val value: String) : SettingsEvent
    data class ThemeChanged(val theme: ThemeMode) : SettingsEvent
    data class ShowReasoningChanged(val enabled: Boolean) : SettingsEvent
    data class ExpandToolsChanged(val enabled: Boolean) : SettingsEvent
    data class FollowRunningToolsChanged(val enabled: Boolean) : SettingsEvent
    data class LiveThinkingChanged(val enabled: Boolean) : SettingsEvent
    data class LiveShellChanged(val enabled: Boolean) : SettingsEvent
    data class LiveEditsChanged(val enabled: Boolean) : SettingsEvent
    data class LiveReadsChanged(val enabled: Boolean) : SettingsEvent
    data class LiveOtherChanged(val enabled: Boolean) : SettingsEvent
    data class ShowFullCommandsChanged(val enabled: Boolean) : SettingsEvent
    data class ToolMediaSizeChanged(val size: ToolMediaSize) : SettingsEvent
    data class AttachedImageSizeChanged(val size: AttachedImageSize) : SettingsEvent
    data class ShowToolDetailsChanged(val enabled: Boolean) : SettingsEvent
    data class TerminalOpenKeyboardChanged(val enabled: Boolean) : SettingsEvent
    data class TerminalFullscreenByDefaultChanged(val enabled: Boolean) : SettingsEvent
    data class SplitViewChanged(val enabled: Boolean) : SettingsEvent

    /** The share of the width taken by the list beside the chat; null for the default. */
    data class ListPaneFractionChanged(val fraction: Float?) : SettingsEvent
    data class ListPaneHandleChanged(val enabled: Boolean) : SettingsEvent
    data class BackShowsListChanged(val enabled: Boolean) : SettingsEvent
    data class UnfoldedLayoutChanged(val layout: UnfoldedLayout) : SettingsEvent
    data class UnfoldOpenChatChanged(val choice: UnfoldChat) : SettingsEvent
    data class FoldOpenChatChanged(val choice: FoldChat) : SettingsEvent
    data class ListSwipeChanged(val enabled: Boolean) : SettingsEvent
    data class OutputPreviewLinesChanged(val lines: Int) : SettingsEvent
    data class LiveOutputIntervalChanged(val millis: Long) : SettingsEvent
    data class KeepLiveStepsOpenChanged(val enabled: Boolean) : SettingsEvent
    data class TextScaleChanged(val role: TextRole, val scale: Float) : SettingsEvent

    /** The quick text size: every kind of text at once. */
    data class AllTextScaleChanged(val scale: Float) : SettingsEvent
    data class CodeFontChanged(val font: MonoFont) : SettingsEvent
    data class TerminalFontChanged(val font: MonoFont) : SettingsEvent

    /** An imported font picked for the terminal by its id. */
    data class ImportedFontSelected(val id: String) : SettingsEvent
    data object PickFont : SettingsEvent

    /** A file came back from the system's picker; without [bytes] it could not be read. */
    data class FontPicked(val name: String, val bytes: ByteArray?) : SettingsEvent

    /** Keeps the previewed font and uses it in the terminal. */
    data object ConfirmFont : SettingsEvent
    data class RequestRenameFont(val font: ImportedFont) : SettingsEvent
    data class ConfirmRenameFont(val name: String) : SettingsEvent
    data class RequestRemoveFont(val font: ImportedFont) : SettingsEvent
    data object ConfirmRemoveFont : SettingsEvent
    data object DownloadNerdFonts : SettingsEvent
    data object RemoveNerdFonts : SettingsEvent
    data object ResetText : SettingsEvent

    /** The OpenCode theme picked by its id; null for none (the app's own colors). */
    data class OpenCodeThemeChanged(val id: String?) : SettingsEvent
    data object RequestReset : SettingsEvent
    data object ConfirmReset : SettingsEvent

    /** Every option of [area] back to its default, the hidden ones too. */
    data class RequestResetArea(val area: SettingsArea) : SettingsEvent
    data object ConfirmResetArea : SettingsEvent
    data class ShowCostChanged(val enabled: Boolean) : SettingsEvent
    data class ChatHeaderLineChanged(val line: ChatHeaderLine) : SettingsEvent
    data class HeaderOpensChanged(val scope: ChangesScope) : SettingsEvent
    data class ChangedFileViewChanged(val view: ChangedFileView) : SettingsEvent
    data class ChatHeaderStyleChanged(val style: ChatHeaderStyle) : SettingsEvent
    data class ChatSwipeChanged(val swipe: ChatSwipe) : SettingsEvent
    data class SwipeSensitivityChanged(val sensitivity: SwipeSensitivity) : SettingsEvent
    data class ChatFastScrollChanged(val enabled: Boolean) : SettingsEvent
    data class ChatPromptToolbarChanged(val enabled: Boolean) : SettingsEvent
    data class PromptArrowsAtBottomChanged(val enabled: Boolean) : SettingsEvent
    data class PromptIndexChanged(val enabled: Boolean) : SettingsEvent
    data class PromptPositionChanged(val enabled: Boolean) : SettingsEvent
    data class PromptIndexEndChanged(val enabled: Boolean) : SettingsEvent
    data class PromptJumpLatestChanged(val enabled: Boolean) : SettingsEvent
    data class PromptHideIdleChanged(val enabled: Boolean) : SettingsEvent

    /** The wait before the toolbar's buttons hide, in milliseconds; kept to the offered range and steps. */
    data class PromptHideIdleDelayChanged(val ms: Long) : SettingsEvent
    data class CompactRunningChipsChanged(val enabled: Boolean) : SettingsEvent
    data class RunningInListChanged(val enabled: Boolean) : SettingsEvent
    data class ProjectCardsChanged(val enabled: Boolean) : SettingsEvent
    data class ConfirmStopChanged(val enabled: Boolean) : SettingsEvent
    data class UnreadSessionsChanged(val unread: UnreadSessions) : SettingsEvent
    data class SessionListViewChanged(val view: SessionListView) : SettingsEvent
    data class SessionAttentionChanged(val enabled: Boolean) : SettingsEvent
    data class SessionShortcutsChanged(val shortcuts: List<SessionShortcut>) : SettingsEvent
    data class SelectionMenuChanged(val items: List<SelectionMenuItem>) : SettingsEvent
    data class RunningChipsChanged(val enabled: Boolean) : SettingsEvent
    data class AgentColorOutlineChanged(val enabled: Boolean) : SettingsEvent
    data class HideKeyboardAfterSendChanged(val enabled: Boolean) : SettingsEvent
    data class ComposerReadingChanged(val reading: ComposerReading) : SettingsEvent
    data class FullScreenOnScrollChanged(val enabled: Boolean) : SettingsEvent
    data class OpenKeyboardAfterUndoChanged(val enabled: Boolean) : SettingsEvent
    data class DictationChanged(val enabled: Boolean) : SettingsEvent
    data class VoiceEngineChanged(val engine: VoiceEngine) : SettingsEvent
    data class SttProviderChanged(val provider: SttProvider) : SettingsEvent

    /** The model of the selected provider; blank goes back to its default. */
    data class SttModelChanged(val model: String) : SettingsEvent
    data class SttBaseUrlChanged(val url: String) : SettingsEvent
    data class SttLanguageHintChanged(val enabled: Boolean) : SettingsEvent
    data class VoiceRecordingStyleChanged(val style: VoiceRecordingStyle) : SettingsEvent
    data class VoiceHoldToRecordChanged(val enabled: Boolean) : SettingsEvent

    /** Stores [key] for the selected provider in secure storage; the field is cleared by the UI. */
    data class SaveSttKey(val key: String) : SettingsEvent
    data object RemoveSttKey : SettingsEvent
    data object TestStt : SettingsEvent
    data object LoadSttModels : SettingsEvent
    data class SelectionApplyChanged(val apply: SelectionApply) : SettingsEvent
    data class CloseModelPickerOnSelectChanged(val enabled: Boolean) : SettingsEvent
    data class NewChatModelChanged(val model: NewChatModel) : SettingsEvent
    data class ShowInShareMenuChanged(val enabled: Boolean) : SettingsEvent
    data class ShareOpensChanged(val opens: ShareOpens) : SettingsEvent
    data class GroupActivityChanged(val enabled: Boolean) : SettingsEvent
    data class GroupThoughtsChanged(val enabled: Boolean) : SettingsEvent
    data class QuestionsCollapsedChanged(val enabled: Boolean) : SettingsEvent
    data class PermissionsCollapsedChanged(val enabled: Boolean) : SettingsEvent
    data class NotificationsChanged(val enabled: Boolean) : SettingsEvent
    data class NotifyPermissionsChanged(val enabled: Boolean) : SettingsEvent
    data class NotifyQuestionsChanged(val enabled: Boolean) : SettingsEvent
    data class NotifyFinishedChanged(val enabled: Boolean) : SettingsEvent
    data class UpdateNoticeChanged(val style: UpdateNoticeStyle) : SettingsEvent
    data class WhatsNewButtonChanged(val enabled: Boolean) : SettingsEvent
    data class BetaFeaturesChanged(val enabled: Boolean) : SettingsEvent

    /** Sent once the user authenticated to turn it on; turning it off needs nothing. */
    data class AppLockChanged(val enabled: Boolean) : SettingsEvent

    /** Minutes away before the lock asks again after leaving the app; null never asks. */
    data class AppLockOnLeaveChanged(val minutes: Int?) : SettingsEvent

    /** Minutes with the screen off before the lock asks again; null never asks. */
    data class AppLockOnScreenOffChanged(val minutes: Int?) : SettingsEvent

    /** Adds the Wi-Fi network the phone is on (the location permission is already granted). */
    data object AddCurrentWifi : SettingsEvent
    data class RemoveTrustedWifi(val name: String) : SettingsEvent
    data class AppLockTrustLocalServerChanged(val enabled: Boolean) : SettingsEvent

    /** Notification access read from the system, or the result of the permission request. */
    data class NotificationAccess(val allowed: Boolean, val blocked: Boolean = false) : SettingsEvent
}

sealed interface SettingsEffect {
    /** Opens the system's file picker for a font. */
    data object PickFont : SettingsEffect
    data object NavigateBack : SettingsEffect
    data object OpenConnect : SettingsEffect
    data class SignInAgain(val serverId: String) : SettingsEffect

    /** The service token was saved, removed or left as it was. */
    data object AccessClosed : SettingsEffect
    data object OpenUsage : SettingsEffect
    data class OpenAssistant(val request: String?) : SettingsEffect
    data object OpenWhatsNew : SettingsEffect
    data class OpenUrl(val url: String) : SettingsEffect
    data object RequestNotificationPermission : SettingsEffect
    data object OpenNotificationSettings : SettingsEffect
}
