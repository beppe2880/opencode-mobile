package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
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
import com.selios.reend.components.field.ReEndEyebrow
import com.selios.reend.components.field.ReEndFilterChip
import com.selios.reend.components.field.ReEndIndexEntry
import com.selios.reend.components.field.ReEndLedger
import com.selios.reend.components.field.ReEndLedgerEntry
import com.selios.reend.components.field.ReEndReadingPage
import com.selios.reend.components.field.ReEndSearchField
import com.selios.reend.components.field.ReEndSideIndex
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.DEFAULT_LIST_PANE_FRACTION
import io.github.beppe2880.opencodemobile.core.domain.LIST_PANE_FRACTION_RANGE
import io.github.beppe2880.opencodemobile.core.domain.LIVE_INTERVAL_CHOICES
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.SelectionApply
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.SettingsStyle
import io.github.beppe2880.opencodemobile.core.domain.ThemeMode
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcConfirmDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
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
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.sample.SampleData
import io.github.beppe2880.opencodemobile.core.ui.text.label
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaPreview
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaPreviewContent
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaScreen
import io.github.beppe2880.opencodemobile.feature.settings.customize.FieldSegmentedControl
import io.github.beppe2880.opencodemobile.feature.settings.customize.IndexEyebrow
import io.github.beppe2880.opencodemobile.feature.settings.customize.IndexRow
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOptionControl
import io.github.beppe2880.opencodemobile.feature.settings.customize.area
import io.github.beppe2880.opencodemobile.feature.settings.customize.description
import io.github.beppe2880.opencodemobile.feature.settings.customize.descriptionRes
import io.github.beppe2880.opencodemobile.feature.settings.customize.findableIn
import io.github.beppe2880.opencodemobile.feature.settings.customize.group
import io.github.beppe2880.opencodemobile.feature.settings.customize.searchAreas
import io.github.beppe2880.opencodemobile.feature.settings.customize.searchKeywords
import io.github.beppe2880.opencodemobile.feature.settings.customize.searchOptions
import io.github.beppe2880.opencodemobile.feature.settings.customize.titleRes
import io.github.beppe2880.opencodemobile.feature.settings.customize.visibleAreas
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.github_star_button
import io.github.beppe2880.opencodemobile.feature.settings.resources.github_star_thanks
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_about
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_active
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_add_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_api_version
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_version
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_areas
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_demo_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_demo_server_hint
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_github_star_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_ledger_server_url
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
    val areas = visibleAreas(showNotifications, screen)
    val list = state.settings.settingsStyle == SettingsStyle.List
    // Hoisted above the pages, so Back from a category finds the first page where it was left.
    val homeState = rememberLazyListState()
    BoxWithConstraints(modifier) {
        // 阅读页 de tres columnas: from 1100 dp the index, the sheet and the margin stay apart;
        // between 600 and 1099 the index becomes a wrapping chip row above the sheet.
        val threeColumn = maxWidth >= ReadingPageMinWidth
        val medium = maxWidth >= ListDetailMinWidth
        // The large screen options only do something where the app can show the chat beside the list.
        val wideWindow = isWideWindow()
        OcBackHandler(enabled = state.area != null) { onEvent(SettingsEvent.CloseArea) }
        AnimatedContent(targetState = state.area, label = "settings_area") { area ->
            when {
                area == null -> SettingsHome(
                    state = state,
                    onEvent = onEvent,
                    preview = preview,
                    areas = areas,
                    screen = screen,
                    demo = demo,
                    onOpenLiveDemo = onOpenLiveDemo,
                    listState = homeState,
                    showIndexChips = medium && !threeColumn,
                    onBack = { onEvent(SettingsEvent.Back) },
                    modifier = Modifier,
                )
                // Servers and about have no preview: both styles show their page.
                !list && SettingsPart.of(area).isNotEmpty() -> AreaScreen(state, onEvent, preview, screen)
                else -> CategoryScreen(area, state, onEvent, showBack = true, wide = wideWindow, screen = screen, demo = demo)
            }
        }
    }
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

/** From this width the reading page keeps its index column and its margin ledger. */
private val ReadingPageMinWidth = 1100.dp

/** The chip row stands in for the index column from this width up. */
private val ListDetailMinWidth = 600.dp

/** Matches the width at which the app shows the chat beside the session list. */
private val SplitViewMinWidth = 600.dp

/** Whether the app window is wide enough for the chat beside the session list (an unfolded foldable, a tablet). */
@Composable
internal fun isWideWindow(): Boolean = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= SplitViewMinWidth

/**
 * The first screen of Settings as a 阅读页: the real categories in the side index (a wrapping
 * chip row between 600 and 1099 dp), the index rows and search in the sheet, and the app and
 * server facts in the margin ledger. The List/Preview choice stays as the sheet's density
 * control, and the search, servers, usage, reset and about rows keep their places.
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
    /** Between 600 and 1099 dp: the index is a wrapping chip row above the sheet. */
    showIndexChips: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = state.settings.settingsStyle == SettingsStyle.List
    val c = OcTheme.colors
    val previewed = areas.filter { SettingsPart.of(it).isNotEmpty() }
    val results = searchResults(state.query, areas, screen)
    Scaffold(
        modifier = modifier,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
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
        ReEndReadingPage(
            modifier = Modifier.fillMaxSize().padding(padding),
            sideIndex = { SettingsIndex(areas, state, onEvent) },
            margin = { SettingsLedger(state) },
            sheet = {
                LazyColumn(
                    state = listState,
                    // Opaque paper sheet: the prose never reads over the backdrop contours.
                    modifier = Modifier.fillMaxSize()
                        .background(ReEndTheme.colors.background)
                        .testTag("settings_list"),
                    contentPadding = PaddingValues(
                        start = OcSpacing.gutter,
                        end = OcSpacing.gutter,
                        top = OcSpacing.lg,
                        bottom = OcSpacing.xxl + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    if (showIndexChips) {
                        item(key = "index_chips") {
                            SettingsIndexChips(areas, state, onEvent, Modifier.padding(bottom = OcSpacing.sm))
                        }
                    }
                    item(key = "style") { StylePicker(state.settings.settingsStyle, onEvent, onOpenLiveDemo) }
                    item(key = "search") {
                        ReEndSearchField(
                            value = state.query,
                            onValueChange = { onEvent(SettingsEvent.QueryChanged(it)) },
                            hint = stringResource(Res.string.settings_search),
                            modifier = Modifier.padding(bottom = OcSpacing.sm).testTag("settings_search_field"),
                        )
                    }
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
                            item(key = "results") { SearchResults(results, list, onEvent) }
                        }
                        return@LazyColumn
                    }
                    if (list) {
                        categoryRows(areas, state, onEvent, demo, state.area)
                        return@LazyColumn
                    }
                    item(key = "areas_title") { IndexEyebrow(stringResource(Res.string.settings_areas)) }
                    previewed.forEach { area ->
                        item(key = "areas_${area.name}") { AreaIndexEntry(area, state, preview, onEvent) }
                    }
                    item(key = "servers") { ServersSection(state, onEvent, demo) }
                    if (state.activeServerId != null) item(key = "usage") { UsageSection(onEvent) }
                    item(key = "reset") { ResetSection(onEvent) }
                    item(key = "about") { AboutSection(state, onEvent, showUpdateNotice = false) }
                }
            },
        )
    }
}

/** One real entry of the settings index: a category or the Usage screen, with a count when known. */
private data class SettingsIndexItem(
    val id: String,
    val label: String,
    val count: String?,
    /** Null opens the Usage screen. */
    val area: SettingsArea?,
)

/** The index items of this device, in page order: servers, usage under them, then the app. */
@Composable
private fun settingsIndexItems(areas: List<SettingsArea>, state: SettingsState): List<SettingsIndexItem> = buildList {
    areas.forEach { area ->
        val count = if (area == SettingsArea.Servers) state.servers.size.takeIf { it > 0 }?.toString() else null
        add(SettingsIndexItem(area.name, area.label(), count, area))
        if (area == SettingsArea.Servers && state.activeServerId != null) {
            add(SettingsIndexItem("usage", stringResource(Res.string.settings_usage), null, null))
        }
    }
}

/** The wide reading page's index column: real categories, with the open one marked. */
@Composable
private fun SettingsIndex(areas: List<SettingsArea>, state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    val items = settingsIndexItems(areas, state)
    ReEndSideIndex(
        entries = items.map { ReEndIndexEntry(it.id, it.label, it.count) },
        selectedId = state.area?.name.orEmpty(),
        onSelect = { entry ->
            val item = items.firstOrNull { it.id == entry.id } ?: return@ReEndSideIndex
            if (item.area == null) onEvent(SettingsEvent.OpenUsage) else onEvent(SettingsEvent.OpenArea(item.area))
        },
        title = "Index",
    )
}

/** Between 600 and 1099 dp the index wraps above the sheet; every chip opens its category. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsIndexChips(
    areas: List<SettingsArea>,
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = settingsIndexItems(areas, state)
    FlowRow(
        modifier = modifier.fillMaxWidth().testTag("settings_index_chips"),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        items.forEach { item ->
            ReEndFilterChip(
                label = item.label,
                count = item.count?.toIntOrNull(),
                selected = state.area?.name == item.id,
                onClick = { if (item.area == null) onEvent(SettingsEvent.OpenUsage) else onEvent(SettingsEvent.OpenArea(item.area)) },
            )
        }
    }
}

/** The margin ledger: app and server facts that are already on this device; nothing invented. */
@Composable
private fun SettingsLedger(state: SettingsState) {
    val appLabel = stringResource(Res.string.settings_app_version)
    val serverVersionLabel = stringResource(Res.string.settings_server_version)
    val serverUrlLabel = stringResource(Res.string.settings_ledger_server_url)
    val serversLabel = stringResource(Res.string.settings_servers)
    val active = state.servers.firstOrNull { it.id == state.activeServerId }
    val entries = buildList {
        if (state.appVersion.isNotEmpty()) add(ReEndLedgerEntry(appLabel, state.appVersion))
        state.serverVersion?.takeIf { it.isNotEmpty() }?.let { add(ReEndLedgerEntry(serverVersionLabel, it)) }
        active?.baseUrl?.takeIf { it.isNotEmpty() }?.let { add(ReEndLedgerEntry(serverUrlLabel, it)) }
        if (state.servers.isNotEmpty()) add(ReEndLedgerEntry(serversLabel, state.servers.size.toString()))
    }
    if (entries.isNotEmpty()) ReEndLedger(title = "LEDGER", entries = entries)
}

/** The width of the compact preview strip of an index row. */
private val AreaStripWidth = 120.dp

/**
 * A category of the Preview style as a row of the index: name, description, chevron, with the
 * miniature of its preview as a compact strip under the label. The list reads as rows first.
 */
@Composable
private fun AreaIndexEntry(area: SettingsArea, state: SettingsState, preview: AreaPreviewContent, onEvent: (SettingsEvent) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        IndexRow(
            title = area.label(),
            description = stringResource(area.description),
            onClick = { onEvent(SettingsEvent.OpenArea(area)) },
            modifier = Modifier.testTag("settings_area_${area.name.lowercase()}"),
        )
        OcThumbnail(
            scale = THUMBNAIL_SCALE,
            modifier = Modifier
                .padding(start = 4.dp, bottom = OcSpacing.sm)
                .width(AreaStripWidth)
                .height(64.dp)
                .background(OcTheme.colors.bgBase),
        ) {
            Column { AreaPreview(area, PartPreview(state.settings, marks = false, still = true), preview, updateTarget = state.updateTarget) }
        }
    }
}

/**
 * How Settings looks: the list or the previews, kept for next time, and the live demo where the
 * real screens can be changed in place.
 */
@Composable
private fun StylePicker(style: SettingsStyle, onEvent: (SettingsEvent) -> Unit, onOpenLiveDemo: (() -> Unit)?) {
    Column(Modifier.padding(bottom = OcSpacing.lg), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        FieldSegmentedControl(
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

/** What a search found: categories by name or description, then options. */
private class SearchHits(val areas: List<SettingsArea>, val options: List<SettingOption>) {
    fun isEmpty() = areas.isEmpty() && options.isEmpty()
}

/**
 * Categories and options matching [query] among [areas], or null while the query is blank.
 * Options of this device ([screen]) are found by their title, description, category, group (List)
 * and part (Preview); the large screen ones also on narrow windows, where their page says when they apply.
 */
@Composable
private fun searchResults(query: String, areas: List<SettingsArea>, screen: ScreenCapabilities): SearchHits? {
    if (query.isBlank()) return null
    val areaNames = areas.associateWith { it.label() }
    val areaDescriptions = areas.associateWith { stringResource(it.description) }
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
    )
}

@Composable
private fun SearchResults(results: SearchHits, list: Boolean, onEvent: (SettingsEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
        if (results.areas.isNotEmpty()) {
            Column {
                results.areas.forEach { area ->
                    IndexRow(
                        title = area.label(),
                        description = stringResource(area.description),
                        onClick = { onEvent(SettingsEvent.OpenArea(area)) },
                        modifier = Modifier.testTag("settings_result_area_${area.name.lowercase()}"),
                    )
                }
            }
        }
        if (results.options.isNotEmpty()) {
            Column {
                results.options.forEach { option ->
                    // Where the option is: its category and the group of its page, or the part of the preview.
                    val place = if (list) option.group.title?.let { stringResource(it) } else option.part.label()
                    IndexRow(
                        title = stringResource(option.titleRes),
                        description = place?.let { stringResource(Res.string.settings_search_result, option.area.label(), it) }
                            ?: option.area.label(),
                        onClick = { onEvent(SettingsEvent.OpenArea(option.area, option = option)) },
                        modifier = Modifier.testTag("settings_result_${option.name.lowercase()}"),
                    )
                }
            }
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
internal fun ServersSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit, demo: Boolean) {
    val c = OcTheme.colors
    ReEndTacticalPanel(
        title = stringResource(Res.string.settings_servers),
        modifier = Modifier.fillMaxWidth().padding(bottom = OcSpacing.lg),
    ) {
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
                ServerRow(server, active = server.id == state.activeServerId, onEvent = onEvent)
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
}

@Composable
private fun ServerRow(server: ServerProfile, active: Boolean, onEvent: (SettingsEvent) -> Unit) {
    val c = OcTheme.colors
    var menu by rememberSaveable(server.id) { mutableStateOf(false) }
    val kind = stringResource(if (server.credential == CredentialKind.Password) Res.string.settings_password else Res.string.settings_paired)
    OcListRow(
        title = server.name,
        subtitle = "${server.baseUrl} · $kind",
        monoSubtitle = true,
        onClick = { if (!active) onEvent(SettingsEvent.SelectServer(server.id)) },
        leading = { OcProjectAvatar(server.name, size = 28.dp) },
        trailing = {
            if (active) OcBadge(stringResource(Res.string.settings_active), c.success)
            Box {
                OcIconButton(
                    icon = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(Res.string.settings_server_actions),
                    onClick = { menu = true },
                    tint = c.iconMuted,
                    modifier = Modifier.testTag("settings_server_menu_${server.id}"),
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = c.bgBase, modifier = Modifier.exposeTestTags()) {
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
                        text = { Text(stringResource(Res.string.settings_remove), color = c.danger.fg) },
                        onClick = { menu = false; onEvent(SettingsEvent.RequestRemove(server)) },
                        modifier = Modifier.testTag("settings_server_remove_${server.id}"),
                    )
                }
            }
        },
        modifier = Modifier.testTag("settings_server_${server.id}"),
    )
}

@Composable
internal fun UsageSection(onEvent: (SettingsEvent) -> Unit) {
    ReEndTacticalPanel(
        title = stringResource(Res.string.usage_title),
        modifier = Modifier.fillMaxWidth().padding(bottom = OcSpacing.lg),
    ) {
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
        FieldSegmentedControl(segments = choices, selected = selected, onSelect = onSelect)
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
internal fun AboutSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit, showUpdateNotice: Boolean) {
    val c = OcTheme.colors
    ReEndTacticalPanel(
        title = stringResource(Res.string.settings_about),
        modifier = Modifier.fillMaxWidth().padding(bottom = OcSpacing.lg),
    ) {
        Column {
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
