package io.github.beppe2880.opencodemobile.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.DEFAULT_LIST_PANE_FRACTION
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ShareRepository
import io.github.beppe2880.opencodemobile.core.domain.SharedContent
import io.github.beppe2880.opencodemobile.core.ui.components.LocalEditMode
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcSharedContent
import io.github.beppe2880.opencodemobile.core.ui.components.editable
import io.github.beppe2880.opencodemobile.core.ui.markdown.FenceContent
import io.github.beppe2880.opencodemobile.core.ui.markdown.LocalFenceContent
import io.github.beppe2880.opencodemobile.core.ui.platform.OcBackHandler
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberReducedMotion
import io.github.beppe2880.opencodemobile.core.ui.selection.LocalOpenSelectionSettings
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.ChatRoute
import io.github.beppe2880.opencodemobile.feature.chat.SessionDrawerPull
import io.github.beppe2880.opencodemobile.feature.chat.ViewedFile
import io.github.beppe2880.opencodemobile.feature.chat.drawerSettlesOpen
import io.github.beppe2880.opencodemobile.feature.chat.drawerTuning
import io.github.beppe2880.opencodemobile.feature.connect.ConnectRoute
import io.github.beppe2880.opencodemobile.feature.files.FileBrowserRoute
import io.github.beppe2880.opencodemobile.feature.files.FileBrowserTarget
import io.github.beppe2880.opencodemobile.feature.files.FileTarget
import io.github.beppe2880.opencodemobile.feature.files.FileViewerRoute
import io.github.beppe2880.opencodemobile.feature.files.foldersBetween
import io.github.beppe2880.opencodemobile.feature.sessions.SessionsRoute
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.ServersRoute
import io.github.beppe2880.opencodemobile.feature.settings.SettingsRoute
import io.github.beppe2880.opencodemobile.feature.settings.assistant.AssistantRoute
import io.github.beppe2880.opencodemobile.feature.settings.assistant.AssistantShortcutRoute
import io.github.beppe2880.opencodemobile.feature.settings.assistant.AssistantStart
import io.github.beppe2880.opencodemobile.feature.settings.assistant.SETTINGS_FENCE
import io.github.beppe2880.opencodemobile.feature.settings.assistant.SettingsProposalCard
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.notice.RemoteAccessBannerRoute
import io.github.beppe2880.opencodemobile.feature.settings.notice.ThisDeviceBannerRoute
import io.github.beppe2880.opencodemobile.feature.settings.star.GitHubStarBannerRoute
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateNoticeRoute
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateNoticeSample
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateSheetRoute
import io.github.beppe2880.opencodemobile.feature.settings.usage.UsageRoute
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureRoute
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.TipsRoute
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.VersionRoute
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.WhatsNewButtonRoute
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.WhatsNewRoute
import io.github.beppe2880.opencodemobile.feature.terminal.TerminalRoute
import io.github.beppe2880.opencodemobile.shared.resources.Res
import io.github.beppe2880.opencodemobile.shared.resources.app_hide_sessions
import io.github.beppe2880.opencodemobile.shared.resources.app_select_session
import io.github.beppe2880.opencodemobile.shared.resources.app_select_session_message
import io.github.beppe2880.opencodemobile.shared.resources.app_session_drawer
import io.github.beppe2880.opencodemobile.shared.resources.app_share_discard
import io.github.beppe2880.opencodemobile.shared.resources.app_share_needs_server
import io.github.beppe2880.opencodemobile.shared.resources.app_show_sessions
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Connect: a first server, another one ([addServer]), or a new sign-in to the saved server [signInServerId]. */
@Serializable
data class ConnectDestination(val addServer: Boolean = false, val signInServerId: String? = null)

@Serializable
data object SessionsDestination

@Serializable
data class ChatDestination(val sessionId: String)

/** Settings, on the first page, at the category named [area] (a [SettingsArea] name) or at [option] (a [SettingOption] name). */
@Serializable
data class SettingsDestination(val area: String? = null, val option: String? = null)

/** The saved servers, asking at once for the Cloudflare Access service token of [accessServerId] when set. */
@Serializable
data class ServersDestination(val accessServerId: String? = null)

@Serializable
data object UsageDestination

/** "Ask AI": [request] is what to start from, [proposal] the answer of an agent to review. */
@Serializable
data class AssistantDestination(val request: String? = null, val proposal: String? = null)

/** The release history of the app, from the button above the session list or from Settings. */
@Serializable
data object WhatsNewDestination

/** Every change of every release, opened from the tips page. */
@Serializable
data object ChangelogDestination

/** The new features of one version. */
@Serializable
data class VersionDestination(val version: String)

/** The page of one new feature, by its id. */
@Serializable
data class FeatureDestination(val id: String)

@Serializable
data class TerminalDestination(
    val directory: String,
    /** Claude Code's sign-in instead of a shell. */
    val login: Boolean = false,
)

@Serializable
data class FileDestination(
    val directory: String,
    val path: String,
    /** The name of the file's [FileChangeKind] when it was opened as a changed file. */
    val change: String? = null,
    /** The file on this device, when it was read already: a [io.github.beppe2880.opencodemobile.core.domain.CachedMedia] URI. */
    val content: String? = null,
    val name: String? = null,
) {
    constructor(file: ViewedFile) : this(file.directory, file.path, content = file.content, name = file.name)
}

@Serializable
data class FileBrowserDestination(val directory: String, val folder: String = "")

/**
 * Width at which Sessions and Chat are shown side by side: medium windows and up, so unfolded
 * foldables (about 670-820 dp) get both panes, not only tablets.
 */
private val ListDetailMinWidth = 600.dp

/** By default the list takes [DEFAULT_LIST_PANE_FRACTION] of the width, between the bounds, leaving the chat the most room. */
private val ListPaneDefaultMinWidth = 280.dp
private val ListPaneDefaultMaxWidth = 360.dp

/** Bounds when the list is resized by dragging the handle; dropping it narrower hides it. */
private val ListPaneMinWidth = 240.dp
private val ChatMinWidth = 320.dp

@Composable
fun AppNavHost(
    hasActiveServer: Boolean,
    modifier: Modifier = Modifier,
    openSessionId: String? = null,
    onSessionOpened: () -> Unit = {},
    /** Opens the new session sheet over the session list (widget button). */
    openNewSession: Boolean = false,
    onNewSessionOpened: () -> Unit = {},
    onTryDemo: (() -> Unit)? = null,
    onConnectServer: (() -> Unit)? = null,
    isDemo: Boolean = false,
    /** Opens the offline demo in edit mode to change settings on the real screens; null where there is none. */
    onCustomizeInDemo: (() -> Unit)? = null,
    /** Opens Settings over the session list once (back from the live demo), at [openSettingsArea] if set. */
    openSettings: Boolean = false,
    openSettingsArea: SettingsArea? = null,
    onSettingsOpened: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    val start: Any = if (hasActiveServer) SessionsDestination else ConnectDestination()
    val scope = rememberCoroutineScope()
    val servers = koinInject<ServerRepository>()
    val signInAgain: (String) -> Unit = { serverId ->
        navController.navigate(ConnectDestination(addServer = true, signInServerId = serverId)) { launchSingleTop = true }
    }
    val events = koinInject<EventRepository>()
    // Only the active server has a connection that can be rejected. Behind a Cloudflare Access refusal
    // the sign-in may still be good: only the service token is asked for.
    val signInToActive: () -> Unit = {
        servers.activeServer.value?.id?.let { id ->
            if (events.connection.value == ConnectionState.AccessBlocked) {
                navController.navigate(ServersDestination(accessServerId = id)) { launchSingleTop = true }
            } else {
                signInAgain(id)
            }
        }
    }

    // Losing the active server (removed in Settings) always returns to Connect with a clean stack.
    LaunchedEffect(hasActiveServer) {
        if (!hasActiveServer && navController.currentDestination?.hasRoute<ConnectDestination>() != true) {
            navController.navigate(ConnectDestination()) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
    }

    // A tapped notification opens its chat above the session list, replacing other screens.
    LaunchedEffect(openSessionId, hasActiveServer) {
        if (openSessionId == null || !hasActiveServer) return@LaunchedEffect
        navController.navigate(ChatDestination(openSessionId)) {
            popUpTo<SessionsDestination>()
        }
        onSessionOpened()
    }

    LaunchedEffect(openSettings, hasActiveServer) {
        if (!openSettings || !hasActiveServer) return@LaunchedEffect
        navController.navigate(SettingsDestination(openSettingsArea?.name)) {
            popUpTo<SessionsDestination>()
        }
        onSettingsOpened()
    }

    // Content shared from another app: the session list opens the new session sheet or the
    // chat choice for it, so it comes to the front. Without a server, Connect shows it waiting.
    val shares = koinInject<ShareRepository>()
    val share by shares.pending.collectAsStateWithLifecycle()
    val shareToPlace = share?.takeIf { it.sessionId == null }?.id
    LaunchedEffect(shareToPlace, hasActiveServer) {
        if (shareToPlace == null || !hasActiveServer || isDemo) return@LaunchedEffect
        navController.popBackStack(SessionsDestination, inclusive = false)
    }

    // Handed to the session list, which opens its sheet and clears it.
    var pendingNewSession by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openNewSession, hasActiveServer) {
        if (!openNewSession || !hasActiveServer) return@LaunchedEffect
        navController.popBackStack(SessionsDestination, inclusive = false)
        pendingNewSession = true
        onNewSessionOpened()
    }

    // A chat opened full screen while the window was narrow (a folded foldable) moves beside the
    // list when the window becomes wide again, as if it had been selected there, unless Settings
    // keep it full screen. The list keeps whether it was hidden; screens above that chat stay until they close.
    val appSettings by koinInject<SettingsRepository>().settings.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    var width by remember { mutableStateOf<Dp?>(null) }
    val split = width?.let { appSettings.showsSplit(it >= ListDetailMinWidth) }
    var wasSplit by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var waitingForChat by rememberSaveable { mutableStateOf(false) }
    // Handed to the session list, which selects it and clears it.
    var pendingSelection by rememberSaveable { mutableStateOf<String?>(null) }
    val topEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(split, topEntry) {
        val now = split ?: return@LaunchedEffect
        val widened = now && wasSplit == false
        wasSplit = now
        val top = navController.currentBackStackEntry ?: return@LaunchedEffect
        val step = splitStep(now, widened, waitingForChat, top.route(), navController.previousBackStackEntry?.route(), appSettings.unfoldOpenChat)
        waitingForChat = step.waiting
        step.selectChat?.let {
            pendingSelection = it
            navController.popBackStack(SessionsDestination, inclusive = false)
        }
    }

    val reducedMotion = rememberReducedMotion()
    val transitions = remember(reducedMotion) { navTransitions(reducedMotion) }
    // The changes to the app an agent proposes in a chat.
    val fences = remember(navController) {
        mapOf<String, FenceContent>(
            SETTINGS_FENCE to { source, closed ->
                SettingsProposalCard(source, closed, settingsPreviews, onReview = {
                    navController.navigate(AssistantDestination(proposal = it)) { launchSingleTop = true }
                })
            },
        )
    }
    val openSelectionSettings = remember(navController) {
        { navController.navigate(SettingsDestination(option = SettingOption.SelectionMenu.name)) { launchSingleTop = true } }
    }
    CompositionLocalProvider(LocalFenceContent provides fences, LocalOpenSelectionSettings provides openSelectionSettings) {
        NavHost(
            navController = navController,
            startDestination = start,
            modifier = modifier.onSizeChanged { width = with(density) { it.width.toDp() } },
            enterTransition = transitions.enter,
            exitTransition = transitions.exit,
            popEnterTransition = transitions.popEnter,
            popExitTransition = transitions.popExit,
            predictivePopEnterTransition = transitions.swipeEnter,
            predictivePopExitTransition = transitions.swipeExit,
        ) {
            composable<ConnectDestination> { entry ->
                val args = entry.toRoute<ConnectDestination>()
                ConnectRoute(
                    // Only for a first connection: "Add server" from Settings is for real servers.
                    onTryDemo = onTryDemo.takeUnless { args.addServer },
                    showBack = args.addServer,
                    onBack = { navController.popBackStack() },
                    signInServerId = args.signInServerId,
                    banner = {
                        share?.let { pending ->
                            if (!isDemo) SharedWaitingForServer(pending.content, onDiscard = { scope.launch { shares.discard() } })
                        }
                    },
                    onConnected = {
                        if (args.signInServerId != null) {
                            // Back where the sign-in was asked for, now signed in.
                            navController.popBackStack()
                        } else if (args.addServer) {
                            navController.popBackStack(SessionsDestination, inclusive = false)
                        } else {
                            navController.navigate(SessionsDestination) {
                                popUpTo<ConnectDestination> { inclusive = true }
                            }
                        }
                    },
                )
            }
            composable<SessionsDestination> {
                SessionsListDetail(
                    demo = isDemo,
                    onOpenChatFullScreen = navController::openChat,
                    onOpenSettings = { navController.navigate(SettingsDestination()) },
                    // Rapid taps should still leave one page to pop when returning to Sessions.
                    onOpenServers = { navController.navigate(ServersDestination()) { launchSingleTop = true } },
                    onUseThisDevice = { navController.navigate(ConnectDestination(addServer = true)) { launchSingleTop = true } },
                    onOpenWhatsNew = navController::openWhatsNew,
                    onOpenAssistant = { navController.navigate(AssistantDestination()) { launchSingleTop = true } },
                    openNewSession = pendingNewSession,
                    onNewSessionOpened = { pendingNewSession = false },
                    selectSession = pendingSelection,
                    onSessionSelected = { pendingSelection = null },
                    onOpenTerminal = { navController.navigate(TerminalDestination(it)) },
                    onOpenTerminalLogin = { navController.navigate(TerminalDestination(it, login = true)) },
                    onOpenFile = { navController.navigate(FileDestination(it)) { launchSingleTop = true } },
                    onBrowseFiles = { navController.navigate(FileBrowserDestination(it)) { launchSingleTop = true } },
                    onSignInAgain = signInToActive,
                )
            }
            // A session switch replaces the same surface. Cross-fading both copies briefly
            // dims the entire chat and overlays the previous conversation on the new one.
            composable<ChatDestination>(
                enterTransition = { if (initialState.destination.hasRoute<ChatDestination>()) EnterTransition.None else null },
                exitTransition = { if (targetState.destination.hasRoute<ChatDestination>()) ExitTransition.None else null },
            ) { entry ->
                val args = entry.toRoute<ChatDestination>()
                val switchSession: (String) -> Unit = {
                    // Replaces this chat, so Back still returns to the session list.
                    navController.navigate(ChatDestination(it)) {
                        popUpTo<ChatDestination> { inclusive = true }
                    }
                }
                // Shares the list's ViewModel with the session list below in the back stack.
                val sessionsEntry = remember(entry) { runCatching { navController.getBackStackEntry(SessionsDestination) }.getOrNull() }
                val swipeSensitivity = koinInject<SettingsRepository>().settings.collectAsStateWithLifecycle().value.swipeSensitivity
                // Always there, so the chat stays in place when the swipe setting changes: the chat
                // pulls the drawer only while its live settings choose it, or on wide windows showing
                // the chat list panel instead of the list beside the chat.
                SessionDrawerHost(
                    currentSessionId = args.sessionId,
                    sessionsOwner = sessionsEntry,
                    demo = isDemo,
                    sensitivity = swipeSensitivity,
                    onOpenChat = switchSession,
                    onOpenSettings = { navController.navigate(SettingsDestination()) },
                ) { drawer ->
                    ChatRoute(
                        sessionId = args.sessionId,
                        onBack = { navController.popBackStack() },
                        onOpenSession = navController::openChat,
                        onOpenTerminal = { navController.navigate(TerminalDestination(it)) },
                        onOpenTerminalLogin = { navController.navigate(TerminalDestination(it, login = true)) },
                        onOpenFile = { navController.navigate(FileDestination(it)) { launchSingleTop = true } },
                        onBrowseFiles = { navController.navigate(FileBrowserDestination(it)) { launchSingleTop = true } },
                        onSwitchSession = switchSession,
                        sessionDrawer = drawer,
                        // Reads the window width state here, so the choice follows folding and unfolding.
                        drawerSwipe = appSettings.swipeShowsList(width?.let { it >= ListDetailMinWidth } == true),
                        onSignInAgain = signInToActive,
                    )
                }
            }
            composable<SettingsDestination> { entry ->
                val args = entry.toRoute<SettingsDestination>()
                SettingsRoute(
                    initialArea = SettingsArea.entries.firstOrNull { it.name == args.area },
                    initialOption = SettingOption.entries.firstOrNull { it.name == args.option },
                    demo = isDemo,
                    onBack = { navController.popBackStack() },
                    onAddServer = onConnectServer ?: { navController.navigate(ConnectDestination(addServer = true)) },
                    onOpenUsage = { navController.navigate(UsageDestination) },
                    onOpenWhatsNew = navController::openWhatsNew,
                    onOpenAssistant = { navController.navigate(AssistantDestination(it)) { launchSingleTop = true } },
                    preview = settingsPreviews,
                    onOpenLiveDemo = onCustomizeInDemo,
                    onSignInAgain = signInAgain,
                )
            }
            composable<ServersDestination> { entry ->
                ServersRoute(
                    accessServerId = entry.toRoute<ServersDestination>().accessServerId,
                    // Back to the list or the chat the token was asked from.
                    onAccessClosed = { navController.popBackStack() },
                    demo = isDemo,
                    onBack = { navController.popBackStack(SessionsDestination, inclusive = false) },
                    onAddServer = onConnectServer ?: { navController.navigate(ConnectDestination(addServer = true)) },
                    onSignInAgain = signInAgain,
                )
            }
            composable<AssistantDestination> { entry ->
                val args = entry.toRoute<AssistantDestination>()
                AssistantRoute(
                    start = AssistantStart(args.request, args.proposal, isDemo),
                    onBack = { navController.popBackStack() },
                    // The chat takes the place of this page: Back returns to where it was opened.
                    onOpenChat = { navController.navigate(ChatDestination(it)) { popUpTo<AssistantDestination> { inclusive = true } } },
                    composer = assistantComposer,
                    preview = settingsPreviews,
                )
            }
            composable<UsageDestination> {
                UsageRoute(onBack = { navController.popBackStack() })
            }
            composable<WhatsNewDestination> {
                TipsRoute(
                    onBack = { navController.popBackStack() },
                    onOpenChangelog = { navController.navigate(ChangelogDestination) },
                    onOpenVersion = { navController.navigate(VersionDestination(it)) },
                    onOpenFeature = { navController.navigate(FeatureDestination(it)) },
                )
            }
            composable<ChangelogDestination> {
                WhatsNewRoute(onBack = { navController.popBackStack() })
            }
            composable<VersionDestination> { entry ->
                VersionRoute(
                    version = entry.toRoute<VersionDestination>().version,
                    onBack = { navController.popBackStack() },
                    onOpenFeature = { navController.navigate(FeatureDestination(it)) },
                )
            }
            composable<FeatureDestination> { entry ->
                FeatureRoute(id = entry.toRoute<FeatureDestination>().id, onBack = { navController.popBackStack() })
            }
            composable<TerminalDestination> { entry ->
                val args = entry.toRoute<TerminalDestination>()
                TerminalRoute(directory = args.directory, onBack = { navController.popBackStack() }, login = args.login)
            }
            composable<FileDestination> { entry ->
                val args = entry.toRoute<FileDestination>()
                FileViewerRoute(
                    target = FileTarget(
                        args.directory,
                        args.path,
                        FileChangeKind.entries.firstOrNull { it.name == args.change },
                        args.content,
                        args.name,
                    ),
                    onBack = { navController.popBackStack() },
                )
            }
            composable<FileBrowserDestination> { entry ->
                val args = entry.toRoute<FileBrowserDestination>()
                FileBrowserRoute(
                    target = FileBrowserTarget(args.directory, args.folder),
                    onBack = { navController.popBackStack() },
                    onClose = { navController.popBackStack(FileBrowserDestination(args.directory), inclusive = true) },
                    onOpenFolder = { folder ->
                        if (navController.currentBackStackEntry == entry) {
                            // A joined row passes several folders: each goes on the back stack, for Back and the breadcrumbs.
                            foldersBetween(args.folder, folder).forEach { navController.navigate(FileBrowserDestination(args.directory, it)) }
                        }
                    },
                    onOpenFile = { path, change ->
                        navController.navigate(FileDestination(args.directory, path, change?.name)) { launchSingleTop = true }
                    },
                    onOpenAncestor = { folder -> navController.popBackStack(FileBrowserDestination(args.directory, folder), inclusive = false) },
                )
            }
        }
    }
}

/**
 * Pushes the chat of [sessionId] unless it is already on top: a repeated tap (or a second
 * effect delivered during the transition) would otherwise stack it twice, needing an extra Back.
 */
private fun NavController.openChat(sessionId: String) {
    val top = currentBackStackEntry
    if (top?.destination?.hasRoute<ChatDestination>() == true && top.toRoute<ChatDestination>().sessionId == sessionId) return
    navigate(ChatDestination(sessionId))
}

/** Pushes the What's New page unless it is already on top (a repeated tap during the transition). */
private fun NavController.openWhatsNew() {
    if (currentBackStackEntry?.destination?.hasRoute<WhatsNewDestination>() == true) return
    navigate(WhatsNewDestination)
}

/** The buttons above the session list, on a line each when they do not fit beside each other; each can be hidden. */
@Composable
private fun ListShortcuts(onOpenWhatsNew: () -> Unit, onOpenAssistant: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        WhatsNewButtonRoute(onOpen = onOpenWhatsNew)
        AssistantShortcutRoute(onOpen = onOpenAssistant)
    }
}

/** The route of this entry for [splitStep]: the list, a chat, Connect, or another screen. */
private fun NavBackStackEntry.route(): Any = when {
    destination.hasRoute<SessionsDestination>() -> SessionsDestination
    destination.hasRoute<ChatDestination>() -> toRoute<ChatDestination>()
    destination.hasRoute<ConnectDestination>() -> toRoute<ConnectDestination>()
    else -> destination
}

/**
 * Phone: sessions list only. Expanded width (unless turned off in Settings): list + chat detail
 * side by side. Tapping the handle on the divider hides the list to give the chat the whole
 * width; dragging it resizes the list, and the share of the width is saved. With the list swipe
 * ([io.github.beppe2880.opencodemobile.core.domain.AppSettings.listSwipe]) the chat's swipe hides
 * and shows the list instead, following the finger, whatever the chat swipe choice, and the handle
 * only resizes it. Back shows a hidden list again (unless turned off in Settings) before it leaves
 * the app. With the chat list panel chosen for wide windows, this is the phone layout.
 */
@Composable
private fun SessionsListDetail(
    demo: Boolean,
    onOpenChatFullScreen: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenServers: () -> Unit,
    /** Opens the connect screen, to run a server on this phone. */
    onUseThisDevice: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenTerminal: (String) -> Unit,
    onOpenTerminalLogin: (String) -> Unit,
    onOpenFile: (ViewedFile) -> Unit,
    onBrowseFiles: (String) -> Unit,
    openNewSession: Boolean,
    onNewSessionOpened: () -> Unit,
    /** A chat to select beside the list (moved there from full screen when the window widened). */
    selectSession: String?,
    onSessionSelected: () -> Unit,
    onSignInAgain: () -> Unit,
) {
    val settingsRepository = koinInject<SettingsRepository>()
    val appSettings by settingsRepository.settings.collectAsStateWithLifecycle()
    val activeServerId = koinInject<ServerRepository>().activeServer.collectAsStateWithLifecycle().value?.id
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    // The server [selected] belongs to: after switching servers the chat pane starts empty.
    var selectedServerId by rememberSaveable { mutableStateOf<String?>(null) }
    val select: (String?) -> Unit = {
        selected = it
        selectedServerId = activeServerId
    }
    LaunchedEffect(selectSession) {
        if (selectSession == null) return@LaunchedEffect
        select(selectSession)
        onSessionSelected()
    }
    // Shown at once, before the effect above stores it, so the old selection never flashes.
    val current = selectSession ?: selected?.takeIf { selectedServerId == activeServerId }
    var listHidden by rememberSaveable { mutableStateOf(false) }
    // Outside the list, which may scroll the banner slot away; the demos never look for updates.
    if (!demo) UpdateSheetRoute()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val split = appSettings.showsSplit(maxWidth >= ListDetailMinWidth)
        // When the window narrows (a foldable folded) the chat beside the list goes full screen
        // above it, so Back returns to the list, or closes, as chosen in Settings; turning the
        // list beside the chat off in Settings does neither.
        var wasSplit by rememberSaveable { mutableStateOf(split) }
        LaunchedEffect(split) {
            when (foldStep(wasSplit, split, chatOpen = current != null, appSettings)) {
                FoldStep.OpenFullScreen -> current?.let(onOpenChatFullScreen)
                FoldStep.CloseChat -> select(null)
                FoldStep.None -> Unit
            }
            wasSplit = split
        }
        if (!split) {
            SessionsRoute(
                onOpenChat = onOpenChatFullScreen,
                onOpenSettings = onOpenSettings,
                onOpenServers = onOpenServers,
                openNewSession = openNewSession,
                onNewSessionOpened = onNewSessionOpened,
                banner = { UpdateBanner(onUseThisDevice) },
                headerTop = { ListShortcuts(onOpenWhatsNew, onOpenAssistant) },
                demo = demo,
                onSignInAgain = onSignInAgain,
            )
        } else {
            val windowWidth = maxWidth
            val maxListWidth = (windowWidth - ChatMinWidth).coerceAtLeast(ListPaneMinWidth)
            // Applied at once on release; the saved value catches up through the settings flow.
            var fraction by remember(appSettings.listPaneFraction) { mutableStateOf(appSettings.listPaneFraction) }
            val shownWidth = fraction?.let { (windowWidth * it).coerceIn(ListPaneMinWidth, maxListWidth) }
                ?: (windowWidth * DEFAULT_LIST_PANE_FRACTION).coerceIn(ListPaneDefaultMinWidth, ListPaneDefaultMaxWidth)
            // With the list swipe, the chat's swipe hides and shows the list instead of the
            // handle's button, whatever the chat swipe choice; the handle is left only for resizing it.
            val swipeToggles = appSettings.swipeShowsList(wide = true)
            // Without the handle, or the chat swiping it, there is no way to bring a hidden list back.
            val hidden = listHidden && (appSettings.listPaneHandle || (swipeToggles && current != null))
            val target = if (hidden) 0.dp else shownWidth
            val animatedWidth = remember { Animatable(target, Dp.VectorConverter) }
            var dragWidth by remember { mutableStateOf<Dp?>(null) }
            val motion = OcTheme.motion
            LaunchedEffect(target) {
                // Already on its way there, settling a swipe with the finger's velocity.
                if (animatedWidth.isRunning && animatedWidth.targetValue == target) return@LaunchedEffect
                if (motion.reduced) animatedWidth.snapTo(target) else animatedWidth.animateTo(target)
            }
            val listWidth = dragWidth ?: animatedWidth.value
            val scope = rememberCoroutineScope()
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val density = LocalDensity.current
            // Registered before the panes, so handlers inside the chat still get Back first.
            OcBackHandler(enabled = hidden && appSettings.backShowsList) { listHidden = false }
            val currentShownWidth by rememberUpdatedState(shownWidth)
            val currentTuning by rememberUpdatedState(appSettings.swipeSensitivity.drawerTuning)
            // The chat's swipe moves the list with the finger, both ways, up to its chosen width,
            // and settles it shown or hidden like the chat list drawer on phones.
            val swipeList = remember(density) {
                object : SessionDrawerPull {
                    /** Whether the drag in progress started with the list shown. */
                    private var fromShown = false

                    override fun drag(delta: Float) {
                        val from = dragWidth ?: animatedWidth.value
                        if (dragWidth == null) fromShown = from >= currentShownWidth / 2
                        dragWidth = (from + with(density) { delta.toDp() }).coerceIn(0.dp, currentShownWidth)
                    }

                    override fun release(velocity: Float) {
                        val dropped = dragWidth ?: return
                        val shown = currentShownWidth
                        val tuning = currentTuning
                        val show = drawerSettlesOpen(
                            position = dropped.value,
                            width = shown.value,
                            velocity = with(density) { velocity.toDp() }.value,
                            flingVelocity = tuning.flingVelocity.value,
                            settleShare = tuning.settleShare,
                            fromOpen = fromShown,
                        )
                        val settled = if (show) shown else 0.dp
                        scope.launch {
                            // Continues from where the finger left the list, without a jump.
                            animatedWidth.snapTo(dropped)
                            dragWidth = null
                            listHidden = !show
                            animatedWidth.animateTo(
                                settled,
                                spring(stiffness = DRAWER_SETTLE_STIFFNESS, visibilityThreshold = Dp.VisibilityThreshold),
                                initialVelocity = with(density) { velocity.toDp() },
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxSize()) {
                // Kept composed while hidden, so the list keeps its scroll position.
                SessionsRoute(
                    onOpenChat = select,
                    onOpenSettings = onOpenSettings,
                    onOpenServers = onOpenServers,
                    selectedSessionId = current,
                    openNewSession = openNewSession,
                    onNewSessionOpened = {
                        listHidden = false
                        onNewSessionOpened()
                    },
                    modifier = Modifier.width(listWidth).fillMaxHeight().clipToBounds(),
                    banner = { UpdateBanner(onUseThisDevice) },
                    headerTop = { ListShortcuts(onOpenWhatsNew, onOpenAssistant) },
                    demo = demo,
                    onSignInAgain = onSignInAgain,
                )
                VerticalDivider(color = OcTheme.colors.borderBase)
                if (current != null) {
                    // A new chat starts a new composition: state remembered for the previous one,
                    // such as the composer's text field, must not send its edits to that chat.
                    key(current) {
                        ChatRoute(
                            sessionId = current,
                            onBack = { select(null) },
                            showBack = false,
                            onOpenSession = onOpenChatFullScreen,
                            onOpenTerminal = onOpenTerminal,
                            onOpenTerminalLogin = onOpenTerminalLogin,
                            onOpenFile = onOpenFile,
                            onBrowseFiles = onBrowseFiles,
                            onSwitchSession = select,
                            // The list is beside the chat: the swipe hides it or pulls it back.
                            sessionDrawer = swipeList.takeIf { swipeToggles },
                            drawerSwipe = swipeToggles,
                            modifier = Modifier.weight(1f),
                            onSignInAgain = onSignInAgain,
                        )
                    }
                } else {
                    Box(
                        Modifier.weight(1f).fillMaxHeight().background(OcTheme.colors.bgBase),
                        contentAlignment = Alignment.Center,
                    ) {
                        OcEmptyState(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            title = stringResource(Res.string.app_select_session),
                            message = stringResource(Res.string.app_select_session_message),
                        )
                    }
                }
            }
            // Drawn over both panes so it can straddle the divider and still receive taps.
            if (appSettings.listPaneHandle) ListPaneHandle(
                listHidden = hidden,
                onToggle = { listHidden = !listHidden },
                resizeOnly = swipeToggles,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (listWidth - HandleWidth / 2).coerceAtLeast(0.dp))
                    .pointerInput(windowWidth, rtl) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragWidth = animatedWidth.value },
                            onDragCancel = { dragWidth = null },
                            onDragEnd = {
                                val dropped = dragWidth ?: return@detectHorizontalDragGestures
                                scope.launch {
                                    // Continue from where the finger left the list, without a jump.
                                    animatedWidth.snapTo(dropped)
                                    dragWidth = null
                                    if (dropped < ListPaneMinWidth / 2) {
                                        listHidden = true
                                    } else {
                                        listHidden = false
                                        val chosen = dropped.coerceIn(ListPaneMinWidth, maxListWidth) / windowWidth
                                        fraction = chosen
                                        settingsRepository.update { it.copy(listPaneFraction = chosen) }
                                    }
                                }
                            },
                        ) { change, amount ->
                            change.consume()
                            val delta = with(density) { amount.toDp() } * if (rtl) -1f else 1f
                            dragWidth = ((dragWidth ?: animatedWidth.value) + delta).coerceIn(0.dp, maxListWidth)
                        }
                    },
            )
        }
    }
}

/**
 * The handle on the divider: dragging it resizes the list, tapping its arrow hides or shows it.
 * When [resizeOnly] (the chat's swipe hides and shows the list) it is a plain grip, and screen
 * readers hide or show the list through its actions.
 */
@Composable
private fun ListPaneHandle(listHidden: Boolean, onToggle: () -> Unit, resizeOnly: Boolean, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    if (resizeOnly) {
        val label = stringResource(Res.string.app_session_drawer)
        val action = stringResource(if (listHidden) Res.string.app_show_sessions else Res.string.app_hide_sessions)
        val currentOnToggle by rememberUpdatedState(onToggle)
        Surface(
            shape = RoundedCornerShape(OcRadius.md),
            color = c.layer02,
            border = BorderStroke(1.dp, c.borderBase),
            modifier = modifier
                .size(width = HandleWidth, height = 48.dp)
                .editable(SettingsPart.SplitView, LocalEditMode.current)
                .semantics {
                    contentDescription = label
                    customActions = listOf(
                        CustomAccessibilityAction(action) {
                            currentOnToggle()
                            true
                        },
                    )
                }
                .testTag("sessions_pane_handle"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.DragIndicator, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(18.dp))
            }
        }
        return
    }
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(OcRadius.md),
        color = c.layer02,
        border = BorderStroke(1.dp, c.borderBase),
        modifier = modifier.size(width = HandleWidth, height = 48.dp).editable(SettingsPart.SplitView, LocalEditMode.current).testTag("sessions_pane_toggle"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (listHidden) Icons.AutoMirrored.Outlined.KeyboardArrowRight else Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = stringResource(if (listHidden) Res.string.app_show_sessions else Res.string.app_hide_sessions),
                tint = c.iconBase,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private val HandleWidth = 24.dp

/**
 * The banner of a new app release, under the search of the session list, above the sessions;
 * tapping it opens the update sheet ([UpdateSheetRoute]). The live demo never looks for releases:
 * it shows a sample of the notice instead, to reach its options. Below it, the GitHub star invitation.
 */
@Composable
private fun UpdateBanner(onUseThisDevice: () -> Unit) {
    val editMode = LocalEditMode.current
    // The list header above already leaves a gap.
    val modifier = Modifier.padding(start = OcSpacing.gutter, end = OcSpacing.gutter, bottom = OcSpacing.md).editable(SettingsPart.UpdateNotice, editMode)
    if (editMode != null) {
        val style = koinInject<SettingsRepository>().settings.collectAsStateWithLifecycle().value.updateNotice
        UpdateNoticeSample(style, koinInject<AppInfo>().updateTarget, modifier, compact = true)
    } else {
        UpdateNoticeRoute(modifier)
        // Until it is set up or closed; only builds that can run a server on the phone.
        ThisDeviceBannerRoute(onUseThisDevice, Modifier.padding(start = OcSpacing.gutter, end = OcSpacing.gutter, bottom = OcSpacing.md))
        // Once, for people who used the app before remote access; never in the demo's edit mode.
        RemoteAccessBannerRoute(Modifier.padding(start = OcSpacing.gutter, end = OcSpacing.gutter, bottom = OcSpacing.md))
        // Once, after a while of use; never in the demo's edit mode.
        GitHubStarBannerRoute(Modifier.padding(start = OcSpacing.gutter, end = OcSpacing.gutter, bottom = OcSpacing.md))
    }
}

/** On Connect: content shared from another app waits until a server is connected. */
@Composable
private fun SharedWaitingForServer(content: SharedContent, onDiscard: () -> Unit) {
    OcSharedContent(content = content, message = stringResource(Res.string.app_share_needs_server), modifier = Modifier.testTag("connect_shared")) {
        OcButton(
            text = stringResource(Res.string.app_share_discard),
            onClick = onDiscard,
            variant = OcButtonVariant.Ghost,
            compact = true,
            modifier = Modifier.align(Alignment.End).testTag("connect_shared_discard"),
        )
    }
}
