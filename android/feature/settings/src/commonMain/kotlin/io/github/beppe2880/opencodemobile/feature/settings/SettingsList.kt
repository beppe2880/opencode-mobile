package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TabletAndroid
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberReducedMotion
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.label
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaDeveloperMode
import io.github.beppe2880.opencodemobile.feature.settings.customize.DeveloperMark
import io.github.beppe2880.opencodemobile.feature.settings.customize.NavigationPreview
import io.github.beppe2880.opencodemobile.feature.settings.customize.OptionGroup
import io.github.beppe2880.opencodemobile.feature.settings.customize.ResetAreaButton
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOptionControl
import io.github.beppe2880.opencodemobile.feature.settings.customize.addedByDeveloperMode
import io.github.beppe2880.opencodemobile.feature.settings.customize.advancedGroups
import io.github.beppe2880.opencodemobile.feature.settings.customize.advancedOptions
import io.github.beppe2880.opencodemobile.feature.settings.customize.anchor
import io.github.beppe2880.opencodemobile.feature.settings.customize.area
import io.github.beppe2880.opencodemobile.feature.settings.customize.areaDescription
import io.github.beppe2880.opencodemobile.feature.settings.customize.depthIn
import io.github.beppe2880.opencodemobile.feature.settings.customize.essential
import io.github.beppe2880.opencodemobile.feature.settings.customize.essentialGroups
import io.github.beppe2880.opencodemobile.feature.settings.customize.keeping
import io.github.beppe2880.opencodemobile.feature.settings.customize.summary
import io.github.beppe2880.opencodemobile.feature.settings.customize.titleRes
import io.github.beppe2880.opencodemobile.feature.settings.customize.visibleGroups
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_group_navigation
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_large_screens_narrow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/*
 * The List style: a first page with one row per category, and a page per
 * category with its options in groups, the dependent ones nested under the option they need.
 */

/** The categories as rows of the first page, in three cards: servers (with usage under them), the app, then updates and about. */
internal fun LazyListScope.categoryRows(
    areas: List<SettingsArea>,
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    demo: Boolean,
    /** The category shown beside the list on wide windows. */
    selected: SettingsArea?,
) {
    val cards = listOf(
        areas.filter { it == SettingsArea.Servers },
        areas.filter { it != SettingsArea.Servers && it != SettingsArea.Updates && it != SettingsArea.About },
        areas.filter { it == SettingsArea.Updates || it == SettingsArea.About },
    ).filter { it.isNotEmpty() }
    cards.forEachIndexed { i, card ->
        item(key = "categories_$i") {
            OcCard(Modifier.padding(bottom = OcSpacing.sm)) {
                card.forEachIndexed { j, area ->
                    if (j > 0) OcDivider()
                    CategoryRow(area, state, onEvent, demo, selected = area == selected)
                }
            }
        }
        // Usage stays on the first page, right under the servers, as before the categories.
        if (card.first() == SettingsArea.Servers && state.activeServerId != null) {
            item(key = "usage") { UsageSection(onEvent) }
        }
    }
}

@Composable
private fun CategoryRow(area: SettingsArea, state: SettingsState, onEvent: (SettingsEvent) -> Unit, demo: Boolean, selected: Boolean) {
    val c = OcTheme.colors
    val status = when (area) {
        SettingsArea.Servers, SettingsArea.Updates -> summary(area, state, demo).map { it.text() }.joinToString(" · ").ifEmpty { null }
        else -> null
    }
    OcListRow(
        title = area.label(),
        subtitle = status,
        titleMaxLines = 2,
        onClick = { onEvent(SettingsEvent.OpenArea(area)) },
        leading = { Icon(area.icon, contentDescription = null, tint = if (selected) c.textAccent else c.iconMuted) },
        trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.iconMuted) },
        modifier = Modifier
            .background(if (selected) c.layer02 else Color.Transparent)
            .semantics { this.selected = selected }
            .testTag("settings_category_${area.name.lowercase()}"),
    )
}

/** Resolves nested texts too: a value inside a phrase, like the model in "New chats: …". */
@Composable
internal fun UiText.text(): String = when (this) {
    is UiText.Raw -> value
    is UiText.Resource -> stringResource(id, *args.map { if (it is UiText) it.text() else it }.toTypedArray())
    is UiText.Plural -> pluralStringResource(id, quantity, *args.map { if (it is UiText) it.text() else it }.toTypedArray())
}

internal val SettingsArea.icon: ImageVector
    get() = when (this) {
        SettingsArea.Servers -> Icons.Outlined.Dns
        SettingsArea.Appearance -> Icons.Outlined.Palette
        SettingsArea.Chat -> Icons.Outlined.ChatBubbleOutline
        SettingsArea.LiveActivity -> Icons.Outlined.Bolt
        SettingsArea.Composer -> Icons.Outlined.EditNote
        SettingsArea.VoiceInput -> Icons.Outlined.Mic
        SettingsArea.Sessions -> Icons.AutoMirrored.Outlined.ViewList
        SettingsArea.LargeScreens -> Icons.Outlined.TabletAndroid
        SettingsArea.Sharing -> Icons.Outlined.Share
        SettingsArea.Notifications -> Icons.Outlined.Notifications
        SettingsArea.Terminal -> Icons.Outlined.Terminal
        SettingsArea.Security -> Icons.Outlined.Lock
        SettingsArea.Updates -> Icons.Outlined.SystemUpdate
        SettingsArea.About -> Icons.Outlined.Info
    }

/**
 * The page of a category. [showBack] is false beside the first page on wide windows, where Back
 * leaves Settings. A search result's option is scrolled into view and briefly highlighted, or the
 * option that brings it back when its parent hides it.
 */
@Composable
internal fun CategoryScreen(
    area: SettingsArea,
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    showBack: Boolean,
    wide: Boolean,
    screen: ScreenCapabilities,
    demo: Boolean,
    modifier: Modifier = Modifier,
    selectActiveServer: Boolean = false,
) {
    val c = OcTheme.colors
    val scroll = rememberScrollState()
    Scaffold(
        modifier = modifier,
        containerColor = c.bgDeep,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            OcTopBar(
                title = area.label(),
                leading = if (showBack) {
                    {
                        OcIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(UiRes.string.oc_back),
                            onClick = { onEvent(SettingsEvent.CloseArea) },
                            modifier = Modifier.testTag("category_back_button"),
                        )
                    }
                } else {
                    null
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = OcSpacing.gutter, end = OcSpacing.gutter, top = OcSpacing.lg, bottom = OcSpacing.xxl)
                    .testTag("category_${area.name.lowercase()}"),
            ) {
                when (area) {
                    SettingsArea.Servers -> ServersSection(state, onEvent, demo, titled = false, selectActiveServer = selectActiveServer)
                    SettingsArea.About -> {
                        AboutSection(state, onEvent, showUpdateNotice = false, demo = demo)
                        ResetSection(onEvent)
                    }
                    else -> CategoryOptions(area, state, onEvent, wide, screen, scroll)
                }
            }
        }
    }
}

@Composable
private fun CategoryOptions(
    area: SettingsArea,
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    wide: Boolean,
    screen: ScreenCapabilities,
    scroll: ScrollState,
) {
    val c = OcTheme.colors
    val target = state.focus?.takeIf { it.area == area }?.anchor(state.settings, state.notificationsOn)
    val highlight = remember(target) { Animatable(if (target != null) 1f else 0f) }
    // The options and the target, once laid out: where the target is below the top of the options.
    var page by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var placed by remember(target) { mutableStateOf<LayoutCoordinates?>(null) }
    val margin = with(LocalDensity.current) { OcSpacing.xl.toPx() }
    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        val top = snapshotFlow { page?.let { p -> placed?.let { p.localPositionOf(it, Offset.Zero).y } } }.filterNotNull().first()
        // Near the top of the page, with its group title in sight.
        scroll.animateScrollTo((top - margin).roundToInt().coerceAtLeast(0))
        delay(HIGHLIGHT_HOLD_MS)
        highlight.animateTo(0f, tween(HIGHLIGHT_FADE_MS))
    }
    val options: @Composable (OptionGroup) -> Unit = { group ->
        // The navigation's live preview, above the switches it follows.
        val navigation = group.title == Res.string.settings_group_navigation
        if (navigation) NavigationPreview(state.settings)
        group.options.forEachIndexed { i, option ->
            key(option) {
                val indent = NestIndent * option.depthIn(group)
                val focused = option == target
                // A nested option's divider starts at its indent, so it reads as part of its parent.
                if (i > 0 || navigation) OcDivider(Modifier.padding(start = indent))
                Box(
                    Modifier
                        .then(if (focused) Modifier.onGloballyPositioned { placed = it } else Modifier)
                        .background(if (focused) c.info.bg.copy(alpha = c.info.bg.alpha * highlight.value) else Color.Transparent)
                        .padding(start = indent)
                        .testTag("settings_option_${option.name.lowercase()}"),
                ) {
                    SettingOptionControl(option, state, onEvent)
                }
            }
        }
    }
    val developer = state.settings.developerMode
    val advanced = advancedGroups(area, state.settings, state.notificationsOn, screen)
    Column(Modifier.onGloballyPositioned { page = it }) {
        AreaDeveloperMode(area, state, screen, onEvent, modifier = Modifier.padding(bottom = OcSpacing.lg)) {
            AnimatedVisibility(visible = developer, enter = OcTheme.motion.expand(), exit = OcTheme.motion.collapse()) {
                Column(Modifier.background(c.bgBase)) {
                    advanced.forEach { group ->
                        key(group.title) {
                            OcDivider()
                            // A page with a single group has nothing to choose from.
                            if (advanced.size == 1) options(group) else AdvancedGroup(
                                group,
                                group.title?.let {
                                    stringResource(it)
                                } ?: area.label(),
                                open = target in group.options,
                            ) { options(group) }
                        }
                    }
                }
            }
            // A link shows its option even while Developer mode is off, alone.
            val linked = advanced.keeping { it == state.linked }
            if (!developer) Column(Modifier.background(c.bgBase)) {
                linked.forEach { group ->
                    OcDivider()
                    options(group)
                }
            }
        }
        if (area == SettingsArea.LargeScreens) LargeScreensNotice(screen, wide, Modifier.padding(bottom = OcSpacing.lg))
        essentialGroups(area, state.settings, state.notificationsOn, screen).forEach { group ->
            key(group.title) {
                val title = group.title
                val content: @Composable () -> Unit = { OcCard { options(group) } }
                if (title != null) Section(stringResource(title), content) else Column(Modifier.padding(bottom = OcSpacing.lg)) { content() }
            }
        }
        ResetAreaButton(area, state.settings, screen, onEvent)
    }
}

/** A part of what Developer mode opens: its name and what is in it; a tap shows the options. */
@Composable
private fun AdvancedGroup(group: OptionGroup, title: String, open: Boolean, content: @Composable () -> Unit) {
    var expanded by rememberSaveable(open) { mutableStateOf(open) }
    OcListRow(
        title = title,
        titleMaxLines = 2,
        modifier = Modifier
            .semantics { if (expanded) collapse { expanded = false; true } else expand { expanded = true; true } }
            .testTag("settings_developer_${group.options.first().name.lowercase()}"),
        onClick = { expanded = !expanded },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                Text(group.options.size.toString(), style = MaterialTheme.typography.labelMedium, color = OcTheme.colors.textMuted)
                Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
            }
        },
    )
    AnimatedVisibility(visible = expanded, enter = OcTheme.motion.expand(), exit = OcTheme.motion.collapse()) {
        Column {
            OcDivider()
            content()
        }
    }
}

/** On a narrow window that unfolding would not widen (a tablet in split screen): the large screen options wait for a wide one. */
@Composable
internal fun NarrowWindowNote(modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(c.layer01, RoundedCornerShape(OcRadius.lg))
            .padding(OcSpacing.md)
            .testTag("settings_large_screens_note"),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(18.dp))
        Text(stringResource(Res.string.settings_large_screens_narrow), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
    }
}

/** Indent of an option under the one it depends on, per level. */
private val NestIndent = OcSpacing.lg

private const val HIGHLIGHT_HOLD_MS = 1200L
private const val HIGHLIGHT_FADE_MS = 1200
