package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.ui.text.font.FontFamily
import io.github.beppe2880.opencodemobile.core.domain.APP_REPOSITORY_URL
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AttachedImageSize
import io.github.beppe2880.opencodemobile.core.domain.ChangedFileView
import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderStyle
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.CloudflareAccess
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.DEFAULT_CONNECTED_SERVERS
import io.github.beppe2880.opencodemobile.core.domain.FoldChat
import io.github.beppe2880.opencodemobile.core.domain.GitHubStarChoice
import io.github.beppe2880.opencodemobile.core.domain.GitHubStarRepository
import io.github.beppe2880.opencodemobile.core.domain.GitHubStarState
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.SelectionApply
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerLink
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsStyle
import io.github.beppe2880.opencodemobile.core.domain.ShareOpens
import io.github.beppe2880.opencodemobile.core.domain.SpeechToTextRepository
import io.github.beppe2880.opencodemobile.core.domain.SttProvider
import io.github.beppe2880.opencodemobile.core.domain.SwipeSensitivity
import io.github.beppe2880.opencodemobile.core.domain.TerminalFont
import io.github.beppe2880.opencodemobile.core.domain.TerminalFontRepository
import io.github.beppe2880.opencodemobile.core.domain.TextRole
import io.github.beppe2880.opencodemobile.core.domain.ThemeMode
import io.github.beppe2880.opencodemobile.core.domain.ToolMediaSize
import io.github.beppe2880.opencodemobile.core.domain.TranscriptionError
import io.github.beppe2880.opencodemobile.core.domain.UnfoldChat
import io.github.beppe2880.opencodemobile.core.domain.UnfoldedLayout
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import io.github.beppe2880.opencodemobile.core.domain.UpdateNoticeStyle
import io.github.beppe2880.opencodemobile.core.domain.VoiceClip
import io.github.beppe2880.opencodemobile.core.domain.VoiceEngine
import io.github.beppe2880.opencodemobile.core.domain.VoiceRecordingStyle
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontProblem
import io.github.beppe2880.opencodemobile.core.domain.sttModel
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.customize.area
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

private val PLEX = File("../../core/ui/src/commonMain/composeResources/font/plex_mono_regular.ttf").readBytes()

class SettingsViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val servers = FakeServers()
    private val settings = FakeSettings()
    private val stt = FakeStt()
    private val star = FakeGitHubStar()
    private fun vm() = SettingsViewModel(servers, settings, AppInfo("1.0", "2.0.27", UpdateTarget.Android), stt, star)

    @Test
    fun `exposes servers, versions and settings`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals(2, state.servers.size)
        assertEquals("a", state.activeServerId)
        assertEquals("2.0.27-server", state.serverVersion)
        assertEquals("1.0", state.appVersion)
        assertEquals("2.0.27", state.apiVersion)
    }

    @Test
    fun `a picked font is previewed, imported, used and removed`() = runTest(main.testDispatcher) {
        val fonts = TerminalFontRepository.InMemory()
        val vm = fontsVm(fonts)
        vm.onEvent(SettingsEvent.FontPicked("font.ttf", PLEX))
        val preview = vm.state.first { it.fontPreview != null }.fontPreview!!
        assertEquals("IBM Plex Mono", preview.name)
        assertTrue(preview.monospaced)
        assertTrue(fonts.fonts.value.isEmpty())

        vm.onEvent(SettingsEvent.ConfirmFont)
        advanceUntilIdle()
        val font = fonts.fonts.value.single()
        assertNull(vm.state.value.fontPreview)
        assertEquals(font.id, settings.settings.value.terminalFontFile)
        assertTrue(vm.state.value.terminalFont is TerminalFont.Imported)

        vm.onEvent(SettingsEvent.RequestRenameFont(font))
        vm.onEvent(SettingsEvent.ConfirmRenameFont(" Work "))
        advanceUntilIdle()
        assertEquals("Work", vm.state.value.importedFonts.single().name)

        vm.onEvent(SettingsEvent.RequestRemoveFont(font))
        vm.onEvent(SettingsEvent.ConfirmRemoveFont)
        advanceUntilIdle()
        assertTrue(vm.state.value.importedFonts.isEmpty())
        assertNull(settings.settings.value.terminalFontFile)
        assertEquals(TerminalFont.Bundled(MonoFont.PlexMono), vm.state.value.terminalFont)
    }

    @Test
    fun `a file that cannot be a font says why`() = runTest(main.testDispatcher) {
        suspend fun SettingsViewModel.problemOf(bytes: ByteArray?): FontProblem? {
            onEvent(SettingsEvent.FontPicked("font.ttf", bytes))
            return state.first { it.fontProblem != null }.fontProblem.also { onEvent(SettingsEvent.DismissDialog) }
        }
        val vm = fontsVm()
        assertEquals(FontProblem.Unreadable, vm.problemOf(null))
        assertEquals(FontProblem.Unsupported, vm.problemOf(ByteArray(10)))
        assertEquals(FontProblem.Unsupported, fontsVm(family = { null }).problemOf(PLEX))
        assertNull(vm.state.value.fontPreview)
    }

    private fun fontsVm(fonts: TerminalFontRepository = TerminalFontRepository.InMemory(), family: (ByteArray) -> FontFamily? = { FontFamily.Monospace }) =
        SettingsViewModel(servers, settings, AppInfo("1.0", "2.0.27", UpdateTarget.Android), stt, star, fonts = fonts, fontFamily = family)

    @Test
    fun `a rejected sign-in marks the active server and offers to sign in again`() = runTest(main.testDispatcher) {
        val connection = MutableStateFlow(ConnectionState.Connected)
        val vm = SettingsViewModel(servers, settings, AppInfo("1.0", "2.0.27", UpdateTarget.Android), stt, star, connection = connection)
        advanceUntilIdle()
        assertEquals(false, vm.state.value.signInExpired)

        connection.value = ConnectionState.Unauthorized
        advanceUntilIdle()
        assertEquals(true, vm.state.value.signInExpired)

        vm.onEvent(SettingsEvent.SignInAgain("a"))
        assertEquals(SettingsEffect.SignInAgain("a"), vm.effect.first())

        connection.value = ConnectionState.Reconnecting
        advanceUntilIdle()
        assertEquals(false, vm.state.value.signInExpired)
    }

    @Test
    fun `a Cloudflare Access refusal asks for the service token and keeps the server and its sign-in`() = runTest(main.testDispatcher) {
        val connection = MutableStateFlow(ConnectionState.AccessBlocked)
        val reconnected = mutableListOf<String>()
        val vm = SettingsViewModel(
            servers, settings, AppInfo("1.0", "2.0.27", UpdateTarget.Android), stt, star,
            connection = connection, reconnect = reconnected::add,
        )
        val before = servers.servers.value
        advanceUntilIdle()
        assertTrue(vm.state.value.accessBlocked)

        vm.onEvent(SettingsEvent.EditAccess("a"))
        advanceUntilIdle()
        assertEquals("a", vm.state.value.editingAccess?.id)

        servers.headersResult = Result.failure(OpenCodeError.AccessBlocked())
        vm.onEvent(SettingsEvent.SaveAccess("id.access", "wrong"))
        advanceUntilIdle()
        assertNotNull(vm.state.value.accessError)
        assertEquals("a", vm.state.value.editingAccess?.id)
        assertEquals(before, servers.servers.value)

        servers.headersResult = Result.success(Unit)
        vm.onEvent(SettingsEvent.SaveAccess("id.access", "right"))
        advanceUntilIdle()
        assertEquals(SettingsEffect.AccessClosed, vm.effect.first())
        assertNull(vm.state.value.editingAccess)
        assertEquals(listOf("a"), reconnected)
        val token = CloudflareAccess.headers("id.access", "right")
        assertEquals(before.map { if (it.id == "a") it.copy(headers = token) else it }, servers.servers.value)

        // The server's own refusal is about the sign-in again.
        connection.value = ConnectionState.Unauthorized
        advanceUntilIdle()
        assertTrue(vm.state.value.signInExpired)
        assertFalse(vm.state.value.accessBlocked)
    }

    @Test
    fun `leaving the service token as it was closes it without a change`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.EditAccess("a"))
        advanceUntilIdle()

        vm.onEvent(SettingsEvent.DismissDialog)

        assertEquals(SettingsEffect.AccessClosed, vm.effect.first())
        assertNull(vm.state.value.editingAccess)
        assertTrue(servers.servers.value.none { it.usesCloudflareAccess })
    }

    @Test
    fun `how many servers stay connected is chosen here and connected servers show their version`() = runTest(main.testDispatcher) {
        val links = MutableStateFlow(mapOf("b" to ServerLink(ConnectionState.Connected, "1.14.0")))
        val vm = SettingsViewModel(servers, settings, AppInfo("1.0", "2.0.27", UpdateTarget.Android), stt, star, links = links)
        advanceUntilIdle()
        assertEquals(DEFAULT_CONNECTED_SERVERS, vm.state.value.settings.connectedServers)
        assertEquals("1.14.0", vm.state.value.serverLinks.getValue("b").version)

        vm.onEvent(SettingsEvent.ConnectedServersChanged(1))
        advanceUntilIdle()

        assertEquals(1, settings.settings.value.connectedServers)
        assertEquals(1, vm.state.value.settings.connectedServers)
    }

    @Test
    fun `a value picked from those of an option is kept and resetting its category leaves Developer mode on`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.DeveloperModeChanged(true))
        vm.onEvent(SettingsEvent.ValueChanged(SettingOption.PreviewHeight, "Small"))
        vm.onEvent(SettingsEvent.ValueChanged(SettingOption.UndoTime, "10"))
        vm.onEvent(SettingsEvent.ValueChanged(SettingOption.UndoTime, "11"))
        advanceUntilIdle()
        assertEquals(0.25f, settings.settings.value.settingsPreviewFraction)
        assertEquals(10, settings.settings.value.undoSeconds)

        vm.onEvent(SettingsEvent.RequestResetArea(SettingsArea.Appearance))
        vm.onEvent(SettingsEvent.ConfirmResetArea)
        advanceUntilIdle()
        assertNull(settings.settings.value.settingsPreviewFraction)
        assertTrue(settings.settings.value.developerMode)
    }

    @Test
    fun `theme and toggles are persisted`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.ThemeChanged(ThemeMode.Dark))
        vm.onEvent(SettingsEvent.ShowReasoningChanged(false))
        vm.onEvent(SettingsEvent.ExpandToolsChanged(true))
        vm.onEvent(SettingsEvent.ShowCostChanged(false))
        vm.onEvent(SettingsEvent.ChatHeaderLineChanged(ChatHeaderLine.BranchFiles))
        vm.onEvent(SettingsEvent.HeaderOpensChanged(ChangesScope.Session))
        vm.onEvent(SettingsEvent.ChangedFileViewChanged(ChangedFileView.FullFile))
        vm.onEvent(SettingsEvent.ChatHeaderStyleChanged(ChatHeaderStyle.Short))
        vm.onEvent(SettingsEvent.ChatSwipeChanged(ChatSwipe.SessionDrawer))
        vm.onEvent(SettingsEvent.SwipeSensitivityChanged(SwipeSensitivity.Low))
        vm.onEvent(SettingsEvent.RunningInListChanged(false))
        vm.onEvent(SettingsEvent.ProjectCardsChanged(false))
        vm.onEvent(SettingsEvent.ConfirmStopChanged(false))
        vm.onEvent(SettingsEvent.UnreadSessionsChanged(UnreadSessions.Dot))
        vm.onEvent(SettingsEvent.RunningChipsChanged(false))
        vm.onEvent(SettingsEvent.AgentColorOutlineChanged(false))
        vm.onEvent(SettingsEvent.HideKeyboardAfterSendChanged(false))
        vm.onEvent(SettingsEvent.OpenKeyboardAfterUndoChanged(false))
        vm.onEvent(SettingsEvent.GroupActivityChanged(false))
        vm.onEvent(SettingsEvent.GroupThoughtsChanged(false))
        vm.onEvent(SettingsEvent.QuestionsCollapsedChanged(true))
        vm.onEvent(SettingsEvent.PermissionsCollapsedChanged(true))
        vm.onEvent(SettingsEvent.DictationChanged(false))
        vm.onEvent(SettingsEvent.FollowRunningToolsChanged(false))
        vm.onEvent(SettingsEvent.ShowFullCommandsChanged(true))
        vm.onEvent(SettingsEvent.ShowToolDetailsChanged(false))
        vm.onEvent(SettingsEvent.ToolMediaSizeChanged(ToolMediaSize.Small))
        vm.onEvent(SettingsEvent.AttachedImageSizeChanged(AttachedImageSize.Large))
        vm.onEvent(SettingsEvent.TerminalOpenKeyboardChanged(false))
        vm.onEvent(SettingsEvent.TerminalFullscreenByDefaultChanged(true))
        vm.onEvent(SettingsEvent.OutputPreviewLinesChanged(24))
        vm.onEvent(SettingsEvent.LiveOutputIntervalChanged(1_500))
        vm.onEvent(SettingsEvent.KeepLiveStepsOpenChanged(true))
        vm.onEvent(SettingsEvent.AllTextScaleChanged(1.15f))
        vm.onEvent(SettingsEvent.TextScaleChanged(TextRole.Chat, 0.85f))
        vm.onEvent(SettingsEvent.TextScaleChanged(TextRole.Terminal, 1.4f))
        vm.onEvent(SettingsEvent.CodeFontChanged(MonoFont.JetBrainsMono))
        vm.onEvent(SettingsEvent.TerminalFontChanged(MonoFont.System))
        vm.onEvent(SettingsEvent.OpenCodeThemeChanged("opencode"))
        vm.onEvent(SettingsEvent.LiveThinkingChanged(false))
        vm.onEvent(SettingsEvent.LiveShellChanged(false))
        vm.onEvent(SettingsEvent.LiveEditsChanged(false))
        vm.onEvent(SettingsEvent.LiveReadsChanged(true))
        vm.onEvent(SettingsEvent.LiveOtherChanged(true))
        vm.onEvent(SettingsEvent.SelectionApplyChanged(SelectionApply.Immediately))
        vm.onEvent(SettingsEvent.CloseModelPickerOnSelectChanged(false))
        vm.onEvent(SettingsEvent.NewChatModelChanged(NewChatModel.ServerDefault))
        vm.onEvent(SettingsEvent.UpdateNoticeChanged(UpdateNoticeStyle.Banner))
        vm.onEvent(SettingsEvent.WhatsNewButtonChanged(false))
        vm.onEvent(SettingsEvent.ShowInShareMenuChanged(false))
        vm.onEvent(SettingsEvent.ShareOpensChanged(ShareOpens.ChooseChat))
        vm.onEvent(SettingsEvent.BackShowsListChanged(false))
        vm.onEvent(SettingsEvent.UnfoldedLayoutChanged(UnfoldedLayout.ListPanel))
        vm.onEvent(SettingsEvent.UnfoldOpenChatChanged(UnfoldChat.FullScreen))
        vm.onEvent(SettingsEvent.FoldOpenChatChanged(FoldChat.ShowList))
        vm.onEvent(SettingsEvent.ListSwipeChanged(false))
        vm.onEvent(SettingsEvent.ListPaneFractionChanged(0.5f))
        // Reset to default.
        vm.onEvent(SettingsEvent.ListPaneFractionChanged(null))
        advanceUntilIdle()

        assertEquals(
            AppSettings(
                ThemeMode.Dark,
                showReasoning = false,
                expandToolsByDefault = true,
                followRunningTools = false,
                liveThinking = false,
                liveShell = false,
                liveEdits = false,
                liveReads = true,
                liveOther = true,
                showFullCommands = true,
                showToolDetails = false,
                toolMediaSize = ToolMediaSize.Small,
                attachedImageSize = AttachedImageSize.Large,
                terminalOpenKeyboard = false,
                terminalFullscreenByDefault = true,
                outputPreviewLines = 24,
                liveOutputIntervalMs = 1_500,
                keepLiveStepsOpen = true,
                chatTextScale = 0.85f,
                codeTextScale = 1.15f,
                terminalTextScale = 1.4f,
                interfaceTextScale = 1.15f,
                codeFont = MonoFont.JetBrainsMono,
                terminalFont = MonoFont.System,
                openCodeTheme = "opencode",
                showCost = false,
                chatHeaderLine = ChatHeaderLine.BranchFiles,
                headerOpens = ChangesScope.Session,
                changedFileView = ChangedFileView.FullFile,
                chatHeaderStyle = ChatHeaderStyle.Short,
                chatSwipe = ChatSwipe.SessionDrawer,
                swipeSensitivity = SwipeSensitivity.Low,
                showRunningWorkInList = false,
                projectCards = false,
                confirmStopCommand = false,
                unreadSessions = UnreadSessions.Dot,
                runningChips = false,
                agentColorOutline = false,
                hideKeyboardAfterSend = false,
                openKeyboardAfterUndo = false,
                dictation = false,
                selectionApply = SelectionApply.Immediately,
                closeModelPickerOnSelect = false,
                newChatModel = NewChatModel.ServerDefault,
                showInShareMenu = false,
                shareOpens = ShareOpens.ChooseChat,
                groupActivity = false,
                groupThoughts = false,
                questionsCollapsed = true,
                permissionsCollapsed = true,
                updateNotice = UpdateNoticeStyle.Banner,
                whatsNewButton = false,
                backShowsList = false,
                unfoldedLayout = UnfoldedLayout.ListPanel,
                unfoldOpenChat = UnfoldChat.FullScreen,
                foldOpenChat = FoldChat.ShowList,
                listSwipe = false,
            ),
            settings.settings.value,
        )
        assertEquals(settings.settings.value, vm.state.value.settings)
    }

    @Test
    fun `beta features are off by default and only where the build offers any`() = runTest(main.testDispatcher) {
        val vm = SettingsViewModel(servers, settings, AppInfo("1.0", "2.0.27", UpdateTarget.Android, thisDevice = true, betaAvailable = true), stt, star)
        advanceUntilIdle()
        assertTrue(vm.state.value.hasBetaFeatures)
        assertFalse(vm.state.value.settings.betaFeatures)
        val hidden = AppInfo("1.0", "2.0.27", UpdateTarget.Android, thisDevice = true)
        assertFalse(SettingsViewModel(servers, settings, hidden, stt, star).state.value.hasBetaFeatures)
        assertFalse(vm().state.value.hasBetaFeatures)

        vm.onEvent(SettingsEvent.BetaFeaturesChanged(true))
        advanceUntilIdle()
        assertTrue(settings.settings.value.betaFeatures)
    }

    @Test
    fun `the OpenCode theme is none by default and goes back to none`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertNull(vm.state.value.settings.openCodeTheme)

        vm.onEvent(SettingsEvent.OpenCodeThemeChanged("dracula"))
        advanceUntilIdle()
        assertEquals("dracula", settings.settings.value.openCodeTheme)
        assertEquals("dracula", vm.state.value.settings.openCodeTheme)

        vm.onEvent(SettingsEvent.OpenCodeThemeChanged(null))
        advanceUntilIdle()
        assertNull(settings.settings.value.openCodeTheme)
    }

    @Test
    fun `notifications turn on only once the permission is granted`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(notifications = false)
        val vm = vm()
        vm.onEvent(SettingsEvent.NotificationAccess(allowed = false))
        val effect = async { vm.effect.first() }
        vm.onEvent(SettingsEvent.NotificationsChanged(true))
        advanceUntilIdle()
        assertEquals(SettingsEffect.RequestNotificationPermission, effect.await())
        assertFalse(settings.settings.value.notifications)

        vm.onEvent(SettingsEvent.NotificationAccess(allowed = true))
        advanceUntilIdle()
        assertTrue(settings.settings.value.notifications)

        vm.onEvent(SettingsEvent.NotificationsChanged(false))
        advanceUntilIdle()
        assertFalse(settings.settings.value.notifications)
    }

    @Test
    fun `a denied permission sends the next attempt to the system settings`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(notifications = false)
        val vm = vm()
        vm.onEvent(SettingsEvent.NotificationAccess(allowed = false))
        vm.onEvent(SettingsEvent.NotificationsChanged(true))
        assertEquals(SettingsEffect.RequestNotificationPermission, vm.effect.first())
        vm.onEvent(SettingsEvent.NotificationAccess(allowed = false, blocked = true))
        advanceUntilIdle()
        assertTrue(vm.state.value.notificationsBlocked)
        assertFalse(settings.settings.value.notifications)

        vm.onEvent(SettingsEvent.NotificationsChanged(true))
        assertEquals(SettingsEffect.OpenNotificationSettings, vm.effect.first())
    }

    @Test
    fun `allowing notifications elsewhere does not turn them on`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(notifications = false)
        val vm = vm()
        vm.onEvent(SettingsEvent.NotificationAccess(allowed = false))
        vm.onEvent(SettingsEvent.NotificationAccess(allowed = true))
        advanceUntilIdle()
        assertFalse(settings.settings.value.notifications)
    }

    @Test
    fun `remove requires confirmation`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val target = vm.state.value.servers.last()
        vm.onEvent(SettingsEvent.RequestRemove(target))
        assertEquals(target, vm.state.value.removing)
        vm.onEvent(SettingsEvent.ConfirmRemove)
        advanceUntilIdle()

        assertNull(vm.state.value.removing)
        assertEquals(listOf("a"), vm.state.value.servers.map { it.id })
    }

    @Test
    fun `reset needs confirmation and keeps intros and terminal keys`() = runTest(main.testDispatcher) {
        val keys = listOf(listOf("esc"))
        settings.settings.value = AppSettings(
            theme = ThemeMode.Dark,
            outputPreviewLines = 50,
            chatTextScale = 1.3f,
            notificationsIntroShown = true,
            terminalKeys = keys,
        )
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(SettingsEvent.RequestReset)
        assertTrue(vm.state.value.resetting)
        vm.onEvent(SettingsEvent.DismissDialog)
        advanceUntilIdle()
        assertFalse(vm.state.value.resetting)
        assertEquals(ThemeMode.Dark, settings.settings.value.theme)

        vm.onEvent(SettingsEvent.RequestReset)
        vm.onEvent(SettingsEvent.ConfirmReset)
        advanceUntilIdle()

        assertFalse(vm.state.value.resetting)
        assertEquals(AppSettings(notificationsIntroShown = true, terminalKeys = keys), settings.settings.value)
    }

    @Test
    fun `rename trims and ignores blank names`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SettingsEvent.RequestRename(vm.state.value.servers.first()))
        vm.onEvent(SettingsEvent.ConfirmRename("  Laptop "))
        advanceUntilIdle()
        assertEquals("Laptop", vm.state.value.servers.first().name)
    }

    @Test
    fun `an area opens at its first part and Back closes it before leaving`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.OpenArea(SettingsArea.Chat))
        assertEquals(SettingsArea.Chat, vm.state.value.area)
        // The first part with something to show: the header only has Developer mode options.
        assertEquals(SettingsPart.Messages, vm.state.value.selected)

        vm.onEvent(SettingsEvent.Back)
        assertNull(vm.state.value.area)
        assertNull(vm.state.value.selected)

        vm.onEvent(SettingsEvent.Back)
        assertEquals(SettingsEffect.NavigateBack, vm.effect.first())
    }

    @Test
    fun `star on GitHub opens the repository and thanks for it`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertFalse(vm.state.value.starred)
        vm.onEvent(SettingsEvent.StarOnGitHub)
        assertEquals(SettingsEffect.OpenUrl(APP_REPOSITORY_URL), vm.effect.first())
        advanceUntilIdle()
        assertTrue(vm.state.value.starred)
    }

    @Test
    fun `a search result opens its area at its part with the option in focus`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(developerMode = true)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SettingsEvent.QueryChanged("refresh"))
        assertEquals("refresh", vm.state.value.query)

        val option = SettingOption.LiveInterval
        vm.onEvent(SettingsEvent.OpenArea(option.area, option.part, option))
        assertEquals(SettingsArea.LiveActivity, vm.state.value.area)
        assertEquals(SettingsPart.LiveShell, vm.state.value.selected)
        assertEquals(option, vm.state.value.focus)

        // Picking another part clears the focus.
        vm.onEvent(SettingsEvent.SelectPart(SettingsPart.LiveEdits))
        assertEquals(SettingsPart.LiveEdits, vm.state.value.selected)
        assertNull(vm.state.value.focus)
    }

    @Test
    fun `a search result opens its category with the option in focus`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.QueryChanged("api key"))
        vm.onEvent(SettingsEvent.OpenArea(SettingOption.VoiceKey.area, option = SettingOption.VoiceKey))
        assertEquals(SettingsArea.VoiceInput, vm.state.value.area)
        assertEquals(SettingsPart.VoiceInput, vm.state.value.selected)
        assertEquals(SettingOption.VoiceKey, vm.state.value.focus)

        // Back returns to the first page with the search kept; opening a category by its row has no focus.
        vm.onEvent(SettingsEvent.Back)
        assertNull(vm.state.value.area)
        assertNull(vm.state.value.focus)
        assertEquals("api key", vm.state.value.query)
        vm.onEvent(SettingsEvent.OpenArea(SettingsArea.Servers))
        assertEquals(SettingsArea.Servers, vm.state.value.area)
        assertNull(vm.state.value.selected)
        assertNull(vm.state.value.focus)
    }

    @Test
    fun `a link opens its category first and Leave exits even with a category open`() = runTest(main.testDispatcher) {
        val vm = SettingsViewModel(servers, settings, AppInfo("1.0", "2.0.27", UpdateTarget.Android), stt, star, initialArea = SettingsArea.Composer)
        assertEquals(SettingsArea.Composer, vm.state.value.area)
        assertEquals(SettingsPart.ComposerBox, vm.state.value.selected)

        vm.onEvent(SettingsEvent.Leave)
        assertEquals(SettingsEffect.NavigateBack, vm.effect.first())
        assertEquals(SettingsArea.Composer, vm.state.value.area)
    }

    @Test
    fun `a link to an option points at it and Back returns to where the link was`() = runTest(main.testDispatcher) {
        fun linked() = SettingsViewModel(
            servers, settings, AppInfo("1.0", "2.0.27", UpdateTarget.Android), stt, star, initialOption = SettingOption.SelectionMenu,
        )
        val vm = linked()
        assertEquals(SettingsArea.Chat, vm.state.value.area)
        assertEquals(SettingOption.SelectionMenu, vm.state.value.focus)
        // Without asking for Developer mode, which hides it.
        assertEquals(SettingOption.SelectionMenu, vm.state.value.linked)
        assertNull(vm.state.value.developerPrompt)
        vm.onEvent(SettingsEvent.CloseArea)
        assertEquals(SettingsEffect.NavigateBack, vm.effect.first())

        // Moving on to another category makes it a visit like any other.
        val moved = linked()
        moved.onEvent(SettingsEvent.OpenArea(SettingsArea.Composer))
        moved.onEvent(SettingsEvent.CloseArea)
        assertNull(moved.state.value.area)
    }

    @Test
    fun `a hidden search result offers Developer mode and opens once accepted`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(showCost = false)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SettingsEvent.OpenArea(SettingsArea.Chat, option = SettingOption.ShowCost))
        assertNull(vm.state.value.area)
        assertEquals(SettingOption.ShowCost, vm.state.value.developerPrompt?.option)

        vm.onEvent(SettingsEvent.DismissDialog)
        advanceUntilIdle()
        assertNull(vm.state.value.developerPrompt)
        assertFalse(settings.settings.value.developerMode)

        vm.onEvent(SettingsEvent.OpenArea(SettingsArea.Chat, option = SettingOption.ShowCost))
        vm.onEvent(SettingsEvent.ConfirmDeveloperMode)
        advanceUntilIdle()
        assertNull(vm.state.value.developerPrompt)
        assertEquals(SettingsArea.Chat, vm.state.value.area)
        assertEquals(SettingOption.ShowCost, vm.state.value.focus)
        // Only what Settings shows changed.
        assertEquals(AppSettings(showCost = false, developerMode = true), settings.settings.value)
        vm.onEvent(SettingsEvent.DeveloperModeChanged(false))
        advanceUntilIdle()
        assertEquals(AppSettings(showCost = false), settings.settings.value)
    }

    @Test
    fun `a preview part with only hidden options offers Developer mode`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SettingsEvent.OpenArea(SettingsArea.Chat))
        vm.onEvent(SettingsEvent.SelectPart(SettingsPart.Header))
        assertEquals(SettingsPart.Messages, vm.state.value.selected)
        assertEquals(SettingsPart.Header, vm.state.value.developerPrompt?.part)
        vm.onEvent(SettingsEvent.ConfirmDeveloperMode)
        advanceUntilIdle()
        assertEquals(SettingsPart.Header, vm.state.value.selected)
    }

    @Test
    fun `a category is reset once confirmed, hidden options included`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(showCost = false, showReasoning = false, agentColorOutline = false)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SettingsEvent.RequestResetArea(SettingsArea.Chat))
        assertEquals(SettingsArea.Chat, vm.state.value.resettingArea)
        vm.onEvent(SettingsEvent.ConfirmResetArea)
        advanceUntilIdle()
        assertNull(vm.state.value.resettingArea)
        assertEquals(AppSettings(agentColorOutline = false), settings.settings.value)
    }

    @Test
    fun `a part of another area opens that area`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.OpenArea(SettingsArea.Chat))
        vm.onEvent(SettingsEvent.SelectPart(SettingsPart.ComposerBox))
        assertEquals(SettingsArea.Composer, vm.state.value.area)
        assertEquals(SettingsPart.ComposerBox, vm.state.value.selected)
    }

    @Test
    fun `preview toggles, edit marks and the key bar reset`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(terminalKeys = listOf(listOf("esc")))
        val vm = vm()
        vm.onEvent(SettingsEvent.PreviewRunning(true))
        assertTrue(vm.state.value.running)

        vm.onEvent(SettingsEvent.EditMarksChanged(false))
        vm.onEvent(SettingsEvent.ResetTerminalKeys)
        advanceUntilIdle()

        assertFalse(settings.settings.value.showEditMarks)
        assertNull(settings.settings.value.terminalKeys)
        assertFalse(vm.state.value.settings.showEditMarks)
    }

    @Test
    fun `the settings style and the preview size are kept`() = runTest(main.testDispatcher) {
        val vm = vm()
        assertEquals(SettingsStyle.List, vm.state.value.settings.settingsStyle)

        vm.onEvent(SettingsEvent.SettingsStyleChanged(SettingsStyle.Preview))
        vm.onEvent(SettingsEvent.PreviewFractionChanged(0f))
        advanceUntilIdle()

        assertEquals(SettingsStyle.Preview, settings.settings.value.settingsStyle)
        assertEquals(0f, settings.settings.value.settingsPreviewFraction)
        assertEquals(SettingsStyle.Preview, vm.state.value.settings.settingsStyle)

        vm.onEvent(SettingsEvent.SettingsStyleChanged(SettingsStyle.List))
        advanceUntilIdle()
        assertEquals(SettingsStyle.List, settings.settings.value.settingsStyle)
    }

    @Test
    fun `cloud voice choices are saved, a blank model goes back to the default`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.VoiceEngineChanged(VoiceEngine.Cloud))
        vm.onEvent(SettingsEvent.SttProviderChanged(SttProvider.Custom))
        vm.onEvent(SettingsEvent.SttBaseUrlChanged(" http://192.168.1.10:8000/v1 "))
        vm.onEvent(SettingsEvent.SttModelChanged(" Systran/faster-whisper-small "))
        vm.onEvent(SettingsEvent.SttLanguageHintChanged(true))
        vm.onEvent(SettingsEvent.VoiceRecordingStyleChanged(VoiceRecordingStyle.Compact))
        vm.onEvent(SettingsEvent.VoiceHoldToRecordChanged(true))
        advanceUntilIdle()

        val saved = settings.settings.value
        assertEquals(VoiceEngine.Cloud, saved.voiceEngine)
        assertEquals(SttProvider.Custom, saved.sttProvider)
        assertEquals("http://192.168.1.10:8000/v1", saved.sttBaseUrl)
        assertEquals(mapOf(SttProvider.Custom to "Systran/faster-whisper-small"), saved.sttModels)
        assertTrue(saved.sttLanguageHint)
        assertEquals(VoiceRecordingStyle.Compact, saved.voiceRecordingStyle)
        assertTrue(saved.voiceHoldToRecord)

        // Each provider keeps its own model.
        vm.onEvent(SettingsEvent.SttProviderChanged(SttProvider.OpenAI))
        vm.onEvent(SettingsEvent.SttModelChanged("whisper-1"))
        vm.onEvent(SettingsEvent.SttModelChanged(""))
        advanceUntilIdle()
        assertEquals(mapOf(SttProvider.Custom to "Systran/faster-whisper-small"), settings.settings.value.sttModels)
        assertEquals("gpt-4o-mini-transcribe", settings.settings.value.sttModel())
    }

    @Test
    fun `api keys are saved for the chosen provider and only their presence is shown`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(voiceEngine = VoiceEngine.Cloud, sttProvider = SttProvider.Groq)
        val vm = vm()
        vm.onEvent(SettingsEvent.SaveSttKey("gsk-secret"))
        advanceUntilIdle()

        assertEquals(mapOf(SttProvider.Groq to "gsk-secret"), stt.keys)
        assertEquals(setOf(SttProvider.Groq), vm.state.value.sttKeys)
        assertFalse(vm.state.value.toString().contains("gsk-secret"))

        vm.onEvent(SettingsEvent.RemoveSttKey)
        advanceUntilIdle()
        assertEquals(emptySet<SttProvider>(), vm.state.value.sttKeys)
    }

    @Test
    fun `test reports success or the failure, and a change clears it`() = runTest(main.testDispatcher) {
        val vm = vm()
        stt.testResult = Result.failure(TranscriptionError.Unauthorized())
        vm.onEvent(SettingsEvent.TestStt)
        assertEquals(SttTest.Running, vm.state.value.sttTest)
        advanceUntilIdle()
        assertTrue((vm.state.value.sttTest as SttTest.Failed).error is TranscriptionError.Unauthorized)

        stt.testResult = Result.success(Unit)
        vm.onEvent(SettingsEvent.TestStt)
        advanceUntilIdle()
        assertEquals(SttTest.Passed, vm.state.value.sttTest)

        vm.onEvent(SettingsEvent.SttModelChanged("openai/whisper-large-v3"))
        advanceUntilIdle()
        assertNull(vm.state.value.sttTest)
    }

    @Test
    fun `models listed by the provider are kept per provider`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.LoadSttModels)
        assertTrue(vm.state.value.sttModelsLoading)
        advanceUntilIdle()

        assertFalse(vm.state.value.sttModelsLoading)
        assertEquals(mapOf(SttProvider.OpenRouter to listOf("openai/whisper-1")), vm.state.value.sttListedModels)
    }

    @Test
    fun `selecting a different server in the Sessions picker activates it before leaving`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.SelectServer("b", returnToSessions = true))
        assertEquals(SettingsEffect.NavigateBack, vm.effect.first())
        assertEquals("b", servers.activeServer.value?.id)
    }

    @Test
    fun `selecting the active server in the Sessions picker also leaves`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.SelectServer("a", returnToSessions = true))
        assertEquals(SettingsEffect.NavigateBack, vm.effect.first())
        assertEquals("a", servers.activeServer.value?.id)
    }

    @Test
    fun `selecting a server from Settings does not navigate away`() = runTest(main.testDispatcher) {
        val vm = vm()
        val effect = async { vm.effect.first() }
        vm.onEvent(SettingsEvent.SelectServer("b"))
        advanceUntilIdle()
        assertEquals("b", vm.state.value.activeServerId)
        assertFalse(effect.isCompleted)
        effect.cancel()
    }

    @Test
    fun `add server opens connect`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.AddServer)
        assertEquals(SettingsEffect.OpenConnect, vm.effect.first())
    }

    @Test
    fun `the whats new row in about opens the release history`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(SettingsEvent.OpenWhatsNew)
        assertEquals(SettingsEffect.OpenWhatsNew, vm.effect.first())
    }
}

internal class FakeServers : ServerRepository {
    private fun p(id: String) = ServerProfile(id, "Server $id", "http://$id", secret = "x", credential = CredentialKind.Password, addedAt = 0)
    override val servers = MutableStateFlow(listOf(p("a"), p("b")))
    override val activeServer = MutableStateFlow<ServerProfile?>(p("a"))
    override suspend fun probe(baseUrl: String, password: String?) = Result.success(ServerInfo("2.0.27-server", emptyList()))
    override suspend fun pair(baseUrl: String, code: String, name: String?) = Result.success(p("c"))
    override suspend fun addWithPassword(baseUrl: String, password: String, name: String?) = Result.success(p("c"))
    override suspend fun activate(serverId: String) {
        activeServer.value = servers.value.first { it.id == serverId }
    }
    var headersResult: Result<Unit> = Result.success(Unit)
    override suspend fun setHeaders(serverId: String, headers: Map<String, String>): Result<Unit> = headersResult.onSuccess {
        servers.value = servers.value.map { if (it.id == serverId) it.copy(headers = headers) else it }
    }
    override suspend fun rename(serverId: String, name: String) {
        servers.value = servers.value.map { if (it.id == serverId) it.copy(name = name) else it }
    }
    override suspend fun remove(serverId: String) {
        servers.value = servers.value.filterNot { it.id == serverId }
    }
}

internal class FakeStt : SpeechToTextRepository {
    val keys = mutableMapOf<SttProvider, String>()
    var testResult: Result<Unit> = Result.success(Unit)
    override val savedKeys = MutableStateFlow<Set<SttProvider>>(emptySet())
    override suspend fun saveKey(provider: SttProvider, key: String) {
        keys[provider] = key
        savedKeys.value = keys.keys.toSet()
    }
    override suspend fun removeKey(provider: SttProvider) {
        keys.remove(provider)
        savedKeys.value = keys.keys.toSet()
    }
    override suspend fun transcribe(clip: VoiceClip) = Result.success("")
    override suspend fun test() = testResult
    override suspend fun listModels(provider: SttProvider) = Result.success(listOf("openai/whisper-1"))
}

internal class FakeGitHubStar : GitHubStarRepository {
    var uses = 0
    override val state = MutableStateFlow(GitHubStarState())
    fun showBanner() {
        state.value = state.value.copy(bannerVisible = true)
    }
    override suspend fun recordUse() {
        uses++
    }
    override suspend fun starred() {
        state.value = state.value.copy(choice = GitHubStarChoice.Starred, thanked = true)
    }
    override suspend fun dismissBanner() {
        val choice = state.value.choice.takeIf { it == GitHubStarChoice.Starred } ?: GitHubStarChoice.Dismissed
        state.value = state.value.copy(choice = choice, bannerVisible = false)
    }
}

internal class FakeSettings : SettingsRepository {
    override val settings = MutableStateFlow(AppSettings())
    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        settings.value = transform(settings.value)
    }
}
