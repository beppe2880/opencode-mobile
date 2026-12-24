package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.CONNECTED_SERVER_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.DEFAULT_LIST_PANE_FRACTION
import io.github.beppe2880.opencodemobile.core.domain.LIST_PANE_FRACTION_RANGE
import io.github.beppe2880.opencodemobile.core.domain.LIVE_INTERVAL_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.SelectionApply
import io.github.beppe2880.opencodemobile.core.domain.ServerLink
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRoute
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.SettingsStyle
import io.github.beppe2880.opencodemobile.core.domain.ThemeMode
import io.github.beppe2880.opencodemobile.core.domain.isThisDevice
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcConfirmDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegmentedControl
import io.github.beppe2880.opencodemobile.core.ui.components.OcSliderRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcSwitchRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextInputDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcThumbnail
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.components.PartPreview
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.platform.OcBackHandler
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberScreenCapabilities
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_access_enter_token
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_sign_in_again
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_sign_in_expired_title
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_this_device_not_running
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_this_device_open
import io.github.beppe2880.opencodemobile.core.ui.sample.SampleData
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.text.label
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaPreview
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaPreviewContent
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaScreen
import io.github.beppe2880.opencodemobile.feature.settings.customize.DeveloperModeCard
import io.github.beppe2880.opencodemobile.feature.settings.customize.DeveloperModeDialog
import io.github.beppe2880.opencodemobile.feature.settings.customize.ProvideTerminalFont
import io.github.beppe2880.opencodemobile.feature.settings.customize.ResetAreaDialog
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOptionControl
import io.github.beppe2880.opencodemobile.feature.settings.customize.TerminalFontDialogs
import io.github.beppe2880.opencodemobile.feature.settings.customize.area
import io.github.beppe2880.opencodemobile.feature.settings.customize.areaDescription
import io.github.beppe2880.opencodemobile.feature.settings.customize.descriptionRes
import io.github.beppe2880.opencodemobile.feature.settings.customize.findableIn
import io.github.beppe2880.opencodemobile.feature.settings.customize.group
import io.github.beppe2880.opencodemobile.feature.settings.customize.listedWith
import io.github.beppe2880.opencodemobile.feature.settings.customize.matchesSearch
import io.github.beppe2880.opencodemobile.feature.settings.customize.searchAreas
import io.github.beppe2880.opencodemobile.feature.settings.customize.searchKeywords
import io.github.beppe2880.opencodemobile.feature.settings.customize.searchOptions
import io.github.beppe2880.opencodemobile.feature.settings.customize.titleRes
import io.github.beppe2880.opencodemobile.feature.settings.customize.visibleAreas
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_entry_search
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_entry_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.github_star_button
import io.github.beppe2880.opencodemobile.feature.settings.resources.github_star_thanks
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_about
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_access_badge
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_access_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_active
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_add_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_api_version
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_version
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_areas
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_beta_features
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_beta_features_on
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_beta_features_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_connected
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_connected_servers
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_connected_servers_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_demo_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_demo_server_hint
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_github_star_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_live_demo_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_paired
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_password
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_remove
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_remove_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_remove_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_rename
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_rename_label
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_rename_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset_confirm
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset_section
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_route_local
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_route_remote
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_save
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_search
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_search_empty
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_search_result
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_server_actions
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_server_version
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_servers
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_style_list
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_style_preview
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_switch
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_unknown
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_usage
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_usage_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_version_short
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_settings_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_title
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
fun SettingsScreen(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    preview: AreaPreviewContent,
    modifier: Modifier = Modifier,
    showNotifications: Boolean = notificationsSupported,
    /** The offline demo: one demo entry instead of the saved servers. */
    demo: Boolean = false,
    /** Opens the offline demo to change settings on its real screens; null where there is none (iOS, the demo itself). */
    onOpenLiveDemo: (() -> Unit)? = null,
    /** Whether this device folds or can give the app a wide window: phones have no large screen options. */
    screen: ScreenCapabilities = rememberScreenCapabilities(),
) {
    // The samples and previews of the terminal are drawn with its imported font too.
    ProvideTerminalFont(state.terminalFont) {
        SettingsPages(state, onEvent, preview, modifier, showNotifications, demo, onOpenLiveDemo, screen)
    }
    TerminalFontDialogs(state, onEvent)
}

@Composable
private fun SettingsPages(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    preview: AreaPreviewContent,
    modifier: Modifier,
    showNotifications: Boolean,
    demo: Boolean,
    onOpenLiveDemo: (() -> Unit)?,
    screen: ScreenCapabilities,
) {
    val areas = visibleAreas(showNotifications, screen)
    val list = state.settings.settingsStyle == SettingsStyle.List
    // Hoisted above the pages, so Back from a category finds the first page where it was left.
    val homeState = rememberLazyListState()
    BoxWithConstraints(modifier) {
        val wide = maxWidth >= ListDetailMinWidth
        // The large screen options only do something where the app can show the chat beside the list.
        val wideWindow = isWideWindow()
        val home: @Composable (selected: SettingsArea?, onBack: () -> Unit, homeModifier: Modifier) -> Unit = { selected, onBack, homeModifier ->
            SettingsHome(state, onEvent, preview, areas, screen, demo, onOpenLiveDemo, homeState, selected, onBack, homeModifier)
        }
        if (list && wide) {
            // Categories on the left, the open one (or the first) on the right; Back leaves Settings.
            val shown = state.area ?: areas.first()
            val paneWidth = (maxWidth * 0.4f).coerceIn(ListPaneMinWidth, ListPaneMaxWidth)
            Row(Modifier.fillMaxSize()) {
                home(shown, { onEvent(SettingsEvent.Leave) }, Modifier.width(paneWidth).fillMaxHeight())
                VerticalDivider(color = OcTheme.colors.borderBase)
                CategoryScreen(shown, state, onEvent, showBack = false, wide = wideWindow, screen = screen, demo = demo, modifier = Modifier.weight(1f))
            }
        } else {
            OcBackHandler(enabled = state.area != null) { onEvent(SettingsEvent.CloseArea) }
            val motion = OcTheme.motion
            AnimatedContent(targetState = state.area, transitionSpec = { motion.page() }, label = "settings_area") { area ->
                when {
                    area == null -> home(null, { onEvent(SettingsEvent.Back) }, Modifier)
                    // Servers and about have no preview: both styles show their page.
                    !list && SettingsPart.of(area).isNotEmpty() -> AreaScreen(state, onEvent, preview, screen)
                    else -> CategoryScreen(area, state, onEvent, showBack = true, wide = wideWindow, screen = screen, demo = demo)
                }
            }
        }
    }
    ServerDialogs(state, onEvent)
    if (state.resetting) {
        OcConfirmDialog(
            title = stringResource(Res.string.settings_reset_title),
            text = stringResource(Res.string.settings_reset_message),
            confirmLabel = stringResource(Res.string.settings_reset_confirm),
            destructive = true,
            onConfirm = { onEvent(SettingsEvent.ConfirmReset) },
            onDismiss = { onEvent(SettingsEvent.DismissDialog) },
            testTagPrefix = "settings_reset",
        )
    }
    state.resettingArea?.let { ResetAreaDialog(it, state, screen, onEvent) }
    state.developerPrompt?.let { DeveloperModeDialog(it, onEvent) }
}

@Composable
internal fun ServerDialogs(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    state.renaming?.let { server ->
        OcTextInputDialog(
            title = stringResource(Res.string.settings_rename_title),
            initialValue = server.name,
            confirmLabel = stringResource(Res.string.settings_save),
            label = stringResource(Res.string.settings_rename_label),
            onConfirm = { onEvent(SettingsEvent.ConfirmRename(it)) },
            onDismiss = { onEvent(SettingsEvent.DismissDialog) },
            testTagPrefix = "settings_rename",
        )
    }
    state.editingAccess?.let { server ->
        ServerAccessDialog(
            server = server,
            saving = state.accessSaving,
            error = state.accessError,
            onSave = { id, secret -> onEvent(SettingsEvent.SaveAccess(id, secret)) },
            onRemove = { onEvent(SettingsEvent.RemoveAccess) },
            onDismiss = { onEvent(SettingsEvent.DismissDialog) },
        )
    }
    state.removing?.let { server ->
        OcConfirmDialog(
            title = stringResource(Res.string.settings_remove_title),
            text = stringResource(Res.string.settings_remove_message, server.name),
            confirmLabel = stringResource(Res.string.settings_remove),
            destructive = true,
            onConfirm = { onEvent(SettingsEvent.ConfirmRemove) },
            onDismiss = { onEvent(SettingsEvent.DismissDialog) },
            testTagPrefix = "settings_remove",
        )
    }
}

/** From this width the List style shows the categories beside the open one, like the session list beside the chat. */
private val ListDetailMinWidth = 600.dp

/** Bounds of the width of the categories beside the open one, which gets the rest. */
private val ListPaneMinWidth = 280.dp
private val ListPaneMaxWidth = 360.dp

/** Matches the width at which the app shows the chat beside the session list. */
private val SplitViewMinWidth = 600.dp

/** Whether the app window is wide enough for the chat beside the session list (an unfolded foldable, a tablet). */
@Composable
internal fun isWideWindow(): Boolean = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= SplitViewMinWidth

/**
 * The first screen of Settings, in the style the user picked at its top, with a search for any
 * category or option under it: in the List style one row per category with its current values;
 * in the Preview style the categories with a live miniature of their preview, then servers,
 * usage, reset and versions. Both offer the live demo where there is one.
 */
@Composable
private fun SettingsHome(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    preview: AreaPreviewContent,
    areas: List<SettingsArea>,
    screen: ScreenCapabilities,
    demo: Boolean,
    onOpenLiveDemo: (() -> Unit)?,
    listState: LazyListState,
    /** The category open beside the list on wide windows. */
    selected: SettingsArea?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = state.settings.settingsStyle == SettingsStyle.List
    val c = OcTheme.colors
    Scaffold(
        modifier = modifier,
        containerColor = c.bgDeep,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            OcTopBar(
                title = stringResource(Res.string.settings_title),
                leading = {
                    OcIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(UiRes.string.oc_back),
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button"),
                    )
                },
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            val width = minOf(maxWidth, 840.dp)
            val columns = ((width - OcSpacing.gutter * 2) / AreaCardMinWidth).toInt().coerceIn(2, 4)
            val previewed = areas.filter { SettingsPart.of(it).isNotEmpty() }
            val results = searchResults(state.query, areas, state.settings, screen)
            LazyColumn(
                state = listState,
                modifier = Modifier.widthIn(max = if (list) 640.dp else 840.dp).fillMaxSize().testTag("settings_list"),
                contentPadding = PaddingValues(
                    start = OcSpacing.gutter,
                    end = OcSpacing.gutter,
                    top = OcSpacing.lg,
                    bottom = OcSpacing.xxl + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                if (state.settings.developerMode) item(key = "style") { StylePicker(state.settings.settingsStyle, onEvent, onOpenLiveDemo) }
                item(key = "search") {
                    OcSearchField(
                        value = state.query,
                        onValueChange = { onEvent(SettingsEvent.QueryChanged(it)) },
                        placeholder = stringResource(Res.string.settings_search),
                        modifier = Modifier.padding(bottom = OcSpacing.sm).testTag("settings_search_field"),
                    )
                }
                if (results == null || results.isEmpty()) item(key = "assistant") { AssistantEntry(state.query.trim(), onEvent) }
                if (results != null) {
                    if (results.isEmpty()) {
                        item(key = "no_results") {
                            Text(
                                stringResource(Res.string.settings_search_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textMuted,
                                modifier = Modifier.padding(OcSpacing.lg),
                            )
                        }
                    } else {
                        item(key = "results") { SearchResults(results, state.settings, screen, onEvent) }
                    }
                    return@LazyColumn
                }
                if (list) {
                    categoryRows(areas, state, onEvent, demo, selected)
                    item(key = "developer_mode") { DeveloperModeCard(state.settings, screen, onEvent) }
                    return@LazyColumn
                }
                item(key = "areas_title") { SectionTitle(stringResource(Res.string.settings_areas)) }
                previewed.chunked(columns).forEachIndexed { row, chunk ->
                    item(key = "areas_$row") {
                        Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                            chunk.forEach { area -> AreaCard(area, state, preview, onEvent, Modifier.weight(1f)) }
                            repeat(columns - chunk.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                item(key = "servers") { ServersSection(state, onEvent, demo) }
                if (state.activeServerId != null) item(key = "usage") { UsageSection(onEvent) }
                item(key = "reset") { ResetSection(onEvent) }
                item(key = "about") { AboutSection(state, onEvent, showUpdateNotice = false, demo = demo) }
                item(key = "developer_mode") { DeveloperModeCard(state.settings, screen, onEvent) }
            }
        }
    }
}

private val AreaCardMinWidth = 168.dp

/** "Ask AI", carrying along a search that found nothing. */
@Composable
private fun AssistantEntry(query: String, onEvent: (SettingsEvent) -> Unit) {
    val c = OcTheme.colors
    OcCard(Modifier.padding(bottom = OcSpacing.sm)) {
        OcListRow(
            title = if (query.isEmpty()) stringResource(Res.string.assistant_title) else stringResource(Res.string.assistant_entry_search, query),
            subtitle = stringResource(Res.string.assistant_entry_sub),
            titleMaxLines = 2,
            subtitleMaxLines = 2,
            onClick = { onEvent(SettingsEvent.OpenAssistant(query.ifEmpty { null })) },
            leading = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = c.textAccent) },
            trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.iconMuted) },
            modifier = Modifier.testTag("settings_assistant_row"),
        )
    }
}

/**
 * How Settings looks: the list or the previews, kept for next time, and the live demo where the
 * real screens can be changed in place.
 */
@Composable
private fun StylePicker(style: SettingsStyle, onEvent: (SettingsEvent) -> Unit, onOpenLiveDemo: (() -> Unit)?) {
    Column(Modifier.padding(bottom = OcSpacing.lg), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        OcSegmentedControl(
            segments = listOf(
                OcSegment(SettingsStyle.List, stringResource(Res.string.settings_style_list), "settings_style_list"),
                OcSegment(SettingsStyle.Preview, stringResource(Res.string.settings_style_preview), "settings_style_preview"),
            ),
            selected = style,
            onSelect = { onEvent(SettingsEvent.SettingsStyleChanged(it)) },
        )
        if (onOpenLiveDemo != null) {
            OcCard {
                OcListRow(
                    title = stringResource(Res.string.settings_live_demo),
                    subtitle = stringResource(Res.string.settings_live_demo_sub),
                    onClick = onOpenLiveDemo,
                    leading = { Icon(Icons.Outlined.TouchApp, contentDescription = null, tint = OcTheme.colors.textAccent) },
                    trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = OcTheme.colors.iconMuted) },
                    modifier = Modifier.testTag("settings_live_demo"),
                )
            }
        }
    }
}

/** What a search found: categories by name or description, then options, and the switch of Developer mode itself. */
private class SearchHits(val areas: List<SettingsArea>, val options: List<SettingOption>, val developerMode: Boolean) {
    fun isEmpty() = areas.isEmpty() && options.isEmpty() && !developerMode
}

/**
 * Categories and options matching [query] among [areas], or null while the query is blank.
 * Options of this device ([screen]) are found by their title, description, category, group (List)
 * and part (Preview); the large screen ones also on narrow windows, where their page says when they apply.
 */
@Composable
private fun searchResults(query: String, areas: List<SettingsArea>, settings: AppSettings, screen: ScreenCapabilities): SearchHits? {
    if (query.isBlank()) return null
    val areaNames = areas.associateWith { it.label() }
    val areaDescriptions = areas.associateWith { areaDescription(it, settings) }
    val titles = SettingOption.entries.associateWith { stringResource(it.titleRes) }
    val descriptions = SettingOption.entries.associateWith { option ->
        listOfNotNull(
            stringResource(option.descriptionRes),
            option.part.label(),
            option.area.label(),
            option.group.title?.let { stringResource(it) },
        ).plus(option.searchKeywords).joinToString(" ")
    }
    return SearchHits(
        areas = searchAreas(query, areas, { areaNames.getValue(it) }, { areaDescriptions.getValue(it) }),
        options = searchOptions(query, { titles.getValue(it) }, { descriptions.getValue(it) })
            .filter { it.findableIn(areas, screen) },
        developerMode = matchesSearch(query, stringResource(Res.string.settings_developer_mode) + " " + stringResource(Res.string.settings_developer_mode_sub)),
    )
}

@Composable
private fun SearchResults(results: SearchHits, settings: AppSettings, screen: ScreenCapabilities, onEvent: (SettingsEvent) -> Unit) {
    val c = OcTheme.colors
    val list = settings.settingsStyle == SettingsStyle.List
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
        if (results.developerMode) DeveloperModeCard(settings, screen, onEvent)
        if (results.areas.isNotEmpty()) {
            OcCard {
                results.areas.forEachIndexed { i, area ->
                    if (i > 0) OcDivider()
                    OcListRow(
                        title = area.label(),
                        subtitle = areaDescription(area, settings),
                        onClick = { onEvent(SettingsEvent.OpenArea(area)) },
                        leading = { Icon(area.icon, contentDescription = null, tint = c.iconMuted) },
                        trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.iconMuted) },
                        modifier = Modifier.testTag("settings_result_area_${area.name.lowercase()}"),
                    )
                }
            }
        }
        if (results.options.isNotEmpty()) {
            OcCard {
                results.options.forEachIndexed { i, option ->
                    if (i > 0) OcDivider()
                    // Where the option is: its category and the group of its page, or the part of the preview.
                    val place = if (list) option.group.title?.let { stringResource(it) } else option.part.label()
                    OcListRow(
                        title = stringResource(option.titleRes),
                        subtitle = place?.let { stringResource(Res.string.settings_search_result, option.area.label(), it) } ?: option.area.label(),
                        onClick = { onEvent(SettingsEvent.OpenArea(option.area, option = option)) },
                        trailing = {
                            // Hidden for now: the tap offers to turn Developer mode on.
                            if (!option.listedWith(settings)) OcBadge(stringResource(Res.string.settings_developer_mode), c.info)
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.iconMuted)
                        },
                        modifier = Modifier.testTag("settings_result_${option.name.lowercase()}"),
                    )
                }
            }
        }
    }
}

/** A group of settings: a live miniature of its preview, its name and what it covers. */
@Composable
private fun AreaCard(area: SettingsArea, state: SettingsState, preview: AreaPreviewContent, onEvent: (SettingsEvent) -> Unit, modifier: Modifier) {
    val c = OcTheme.colors
    val name = area.label()
    OcCard(
        onClick = { onEvent(SettingsEvent.OpenArea(area)) },
        modifier = modifier.testTag("settings_area_${area.name.lowercase()}"),
    ) {
        OcThumbnail(
            scale = THUMBNAIL_SCALE,
            modifier = Modifier.fillMaxWidth().height(112.dp).background(c.bgBase),
        ) {
            Column {
                AreaPreview(area, PartPreview(state.settings, marks = false, still = true), preview, updateTarget = state.updateTarget)
            }
        }
        OcDivider()
        Column(Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = c.textBase, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                areaDescription(area, state.settings),
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Miniatures are drawn at this scale: a phone-wide preview fits a card of half a phone. */
private const val THUMBNAIL_SCALE = 0.42f

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        color = OcTheme.colors.textMuted,
        modifier = Modifier.padding(start = OcSpacing.xs, top = OcSpacing.xs).semantics { heading() },
    )
}

@Composable
internal fun Section(title: String?, content: @Composable () -> Unit) {
    Column(Modifier.padding(bottom = OcSpacing.lg), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = OcTheme.colors.textMuted,
                modifier = Modifier.padding(start = OcSpacing.xs).semantics { heading() },
            )
        }
        content()
    }
}

@Composable
internal fun ServersSection(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    demo: Boolean,
    titled: Boolean = true,
    selectActiveServer: Boolean = false,
) {
    val c = OcTheme.colors
    Section(if (titled) stringResource(Res.string.settings_servers) else null) {
        OcCard {
            if (demo) {
                OcListRow(
                    title = stringResource(Res.string.settings_demo_server),
                    subtitle = stringResource(Res.string.settings_demo_server_hint),
                    leading = { Icon(Icons.Outlined.Science, null, tint = c.iconMuted, modifier = Modifier.size(20.dp)) },
                    modifier = Modifier.testTag("settings_demo_server"),
                )
                OcDivider()
            } else {
                state.servers.forEach { server ->
                    val active = server.id == state.activeServerId
                    ServerRow(
                        server,
                        active,
                        selectActiveServer,
                        onEvent,
                        signInExpired = active && state.signInExpired,
                        accessBlocked = active && state.accessBlocked,
                        link = state.serverLinks[server.id],
                    )
                    OcDivider()
                }
            }
            OcListRow(
                title = stringResource(Res.string.settings_add_server),
                titleColor = c.textAccent,
                onClick = { onEvent(SettingsEvent.AddServer) },
                leading = { Icon(Icons.Outlined.Add, null, tint = c.textAccent, modifier = Modifier.size(20.dp)) },
                modifier = Modifier.testTag("settings_add_server_button"),
            )
        }
        // With one server there is nothing else to keep connected.
        if (!demo && state.servers.size > 1) {
            OcCard(Modifier.padding(top = OcSpacing.md).testTag("settings_connected_servers")) {
                ChoiceRow(
                    title = stringResource(Res.string.settings_connected_servers),
                    subtitle = stringResource(Res.string.settings_connected_servers_sub),
                    choices = CONNECTED_SERVER_CHOICES.map { OcSegment(it, formatInteger(it.toLong()), "settings_connected_servers_$it") },
                    selected = state.settings.connectedServers,
                    onSelect = { onEvent(SettingsEvent.ConnectedServersChanged(it)) },
                )
            }
        }
    }
}

@Composable
private fun ServerRow(
    server: ServerProfile,
    active: Boolean,
    selectActiveServer: Boolean,
    onEvent: (SettingsEvent) -> Unit,
    /** Selected but no longer signed in: shown as such, with the way to sign in again. */
    signInExpired: Boolean = false,
    /** With [signInExpired]: Cloudflare Access refuses it, so its service token is what to renew. */
    accessBlocked: Boolean = false,
    /** Its live connection, when it has one: connected servers are marked, with their version. */
    link: ServerLink? = null,
) {
    val c = OcTheme.colors
    var menu by rememberSaveable(server.id) { mutableStateOf(false) }
    // The server on this phone has no sign-in: its way out is its status, Start and Stop.
    val local = server.isThisDevice
    val renew = stringResource(if (local) UiRes.string.oc_this_device_open else UiRes.string.oc_sign_in_again)
    val kind = stringResource(if (server.credential == CredentialKind.Password) Res.string.settings_password else Res.string.settings_paired) +
        if (server.usesCloudflareAccess) " · " + stringResource(Res.string.settings_access_badge) else ""
    val route = server.route?.let { stringResource(if (it == ServerRoute.Remote) Res.string.settings_route_remote else Res.string.settings_route_local) }
    // Servers may run different versions: each says its own.
    val version = link?.version?.let { stringResource(Res.string.settings_version_short, it) }
    OcListRow(
        title = server.name,
        // The route goes first: the address after it may be cut off.
        subtitle = (if (route == null) listOfNotNull(server.baseUrl, kind, version) else listOfNotNull(route, kind, version, server.baseUrl))
            .joinToString(" · "),
        monoSubtitle = true,
        onClick = { if (!active || selectActiveServer) onEvent(SettingsEvent.SelectServer(server.id)) },
        leading = { OcProjectAvatar(server.name, size = 28.dp) },
        trailing = {
            if (signInExpired) {
                if (local) {
                    OcBadge(stringResource(UiRes.string.oc_this_device_not_running), c.warning, Modifier.testTag("settings_server_expired_${server.id}"))
                } else {
                    val refusal = if (accessBlocked) Res.string.settings_access_title else UiRes.string.oc_sign_in_expired_title
                    OcBadge(stringResource(refusal), c.danger, Modifier.testTag("settings_server_expired_${server.id}"))
                }
            } else if (active) {
                OcBadge(stringResource(Res.string.settings_active), c.success)
            } else if (link?.connection == ConnectionState.Connected) {
                OcBadge(stringResource(Res.string.settings_connected), c.info, Modifier.testTag("settings_server_connected_${server.id}"))
            }
            Box {
                OcIconButton(
                    icon = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(Res.string.settings_server_actions),
                    onClick = { menu = true },
                    tint = c.iconMuted,
                    modifier = Modifier.testTag("settings_server_menu_${server.id}"),
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = c.bgBase, modifier = Modifier.exposeTestTags()) {
                    // First: renewing the credentials is the way out of a rejected sign-in.
                    DropdownMenuItem(
                        text = { Text(renew) },
                        onClick = { menu = false; onEvent(SettingsEvent.SignInAgain(server.id)) },
                        modifier = Modifier.testTag("settings_server_sign_in_${server.id}"),
                    )
                    if (!active) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.settings_switch)) },
                            onClick = { menu = false; onEvent(SettingsEvent.SelectServer(server.id)) },
                            modifier = Modifier.testTag("settings_server_switch_${server.id}"),
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.settings_rename)) },
                        onClick = { menu = false; onEvent(SettingsEvent.RequestRename(server)) },
                        modifier = Modifier.testTag("settings_server_rename_${server.id}"),
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.settings_access_title)) },
                        onClick = { menu = false; onEvent(SettingsEvent.RequestAccess(server)) },
                        modifier = Modifier.testTag("settings_server_access_${server.id}"),
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.settings_remove), color = c.danger.fg) },
                        onClick = { menu = false; onEvent(SettingsEvent.RequestRemove(server)) },
                        modifier = Modifier.testTag("settings_server_remove_${server.id}"),
                    )
                }
            }
        },
        modifier = Modifier.testTag("settings_server_${server.id}"),
    )
    if (signInExpired) {
        OcButton(
            text = if (accessBlocked) stringResource(UiRes.string.oc_access_enter_token) else renew,
            onClick = { onEvent(if (accessBlocked) SettingsEvent.RequestAccess(server) else SettingsEvent.SignInAgain(server.id)) },
            leadingIcon = if (local) Icons.Outlined.PhoneAndroid else Icons.Outlined.Key,
            compact = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = OcSpacing.lg, end = OcSpacing.lg, bottom = OcSpacing.md)
                .testTag("settings_server_sign_in_again_${server.id}"),
        )
    }
}

@Composable
internal fun UsageSection(onEvent: (SettingsEvent) -> Unit) {
    Section(stringResource(Res.string.usage_title)) {
        OcCard {
            OcListRow(
                title = stringResource(Res.string.settings_usage),
                subtitle = stringResource(Res.string.settings_usage_sub),
                onClick = { onEvent(SettingsEvent.OpenUsage) },
                leading = { Icon(Icons.Outlined.QueryStats, contentDescription = null, tint = OcTheme.colors.iconMuted) },
                trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = OcTheme.colors.iconMuted) },
                modifier = Modifier.testTag("settings_usage_row"),
            )
        }
    }
}

/** A title and subtitle with a segmented choice under them, inside a card. */
@Composable
internal fun <T> ChoiceRow(title: String, subtitle: String, choices: List<OcSegment<T>>, selected: T, onSelect: (T) -> Unit) {
    val c = OcTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textBase)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        OcSegmentedControl(segments = choices, selected = selected, onSelect = onSelect)
    }
}

@Composable
internal fun ResetSection(onEvent: (SettingsEvent) -> Unit) {
    Section(stringResource(Res.string.settings_reset_section)) {
        OcButton(
            text = stringResource(Res.string.settings_reset),
            onClick = { onEvent(SettingsEvent.RequestReset) },
            variant = OcButtonVariant.Secondary,
            modifier = Modifier.fillMaxWidth().testTag("settings_reset_button"),
        )
    }
}

@Composable
internal fun AboutSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit, showUpdateNotice: Boolean, demo: Boolean) {
    val c = OcTheme.colors
    Section(stringResource(Res.string.settings_about)) {
        OcCard {
            AboutRow(stringResource(Res.string.settings_app_version), state.appVersion)
            OcDivider()
            OcListRow(
                title = stringResource(Res.string.settings_server_version),
                trailing = {
                    if (state.serverVersionLoading) {
                        OcSpinner()
                    } else {
                        Text(state.serverVersion ?: stringResource(Res.string.settings_unknown), style = OcTheme.mono.codeSmall, color = c.textMuted)
                    }
                },
                modifier = Modifier.testTag("settings_server_version"),
            )
            OcDivider()
            AboutRow(stringResource(Res.string.settings_api_version), state.apiVersion)
            OcDivider()
            OcListRow(
                title = stringResource(Res.string.whats_new_title),
                subtitle = stringResource(Res.string.whats_new_settings_sub),
                onClick = { onEvent(SettingsEvent.OpenWhatsNew) },
                trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.iconMuted) },
                modifier = Modifier.testTag("settings_whats_new_row"),
            )
            OcDivider()
            OcListRow(
                title = stringResource(Res.string.github_star_button),
                subtitle = stringResource(if (state.starred) Res.string.github_star_thanks else Res.string.settings_github_star_sub),
                onClick = { onEvent(SettingsEvent.StarOnGitHub) },
                leading = { Icon(Icons.Outlined.StarOutline, contentDescription = null, tint = c.textAccent) },
                trailing = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("settings_github_star_row"),
            )
            if (showUpdateNotice) {
                OcDivider()
                SettingOptionControl(SettingOption.UpdateNotice, state, onEvent)
            }
            // The demo's sample data has no beta features.
            if (state.hasBetaFeatures && !demo) {
                OcDivider()
                val on = state.settings.betaFeatures
                OcSwitchRow(
                    title = stringResource(Res.string.settings_beta_features),
                    subtitle = stringResource(if (on) Res.string.settings_beta_features_on else Res.string.settings_beta_features_sub),
                    checked = on,
                    onCheckedChange = { onEvent(SettingsEvent.BetaFeaturesChanged(it)) },
                    modifier = Modifier.testTag("settings_beta_features_switch"),
                )
            }
        }
    }
}

@Composable
private fun AboutRow(title: String, value: String) {
    OcListRow(
        title = title,
        trailing = { Text(value, style = OcTheme.mono.codeSmall, color = OcTheme.colors.textMuted) },
    )
}

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        SettingsScreen(
            state = SettingsState(
                servers = SampleData.servers,
                activeServerId = SampleData.servers.first().id,
                serverVersion = "2.0.27",
                appVersion = "dev",
                apiVersion = "2.0.27",
            ),
            onEvent = {},
            preview = { _, _, modifier -> Box(modifier) },
        )
    }
}
