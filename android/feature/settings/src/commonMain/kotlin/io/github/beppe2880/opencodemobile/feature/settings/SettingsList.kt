package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.selios.reend.components.field.ReEndNotice
import com.selios.reend.components.signature.ReEndTacticalPanel
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.label
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.customize.IndexEyebrow
import io.github.beppe2880.opencodemobile.feature.settings.customize.IndexRow
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOptionControl
import io.github.beppe2880.opencodemobile.feature.settings.customize.anchor
import io.github.beppe2880.opencodemobile.feature.settings.customize.area
import io.github.beppe2880.opencodemobile.feature.settings.customize.depthIn
import io.github.beppe2880.opencodemobile.feature.settings.customize.description
import io.github.beppe2880.opencodemobile.feature.settings.customize.summary
import io.github.beppe2880.opencodemobile.feature.settings.customize.visibleGroups
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_about
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_areas
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_large_screens_narrow
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_servers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/*
 * The List style: a first page with one row per category and its current values, and a page per
 * category with its options in groups, the dependent ones nested under the option they need.
 */

/** The categories as rows of the first page, in three index groups: servers (with usage under them), the app, then updates and about. */
internal fun LazyListScope.categoryRows(
    areas: List<SettingsArea>,
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    demo: Boolean,
    /** The category shown beside the list on wide windows. */
    selected: SettingsArea?,
) {
    val groups = listOf<Pair<List<SettingsArea>, StringResource>>(
        areas.filter { it == SettingsArea.Servers } to Res.string.settings_servers,
        areas.filter { it != SettingsArea.Servers && it != SettingsArea.Updates && it != SettingsArea.About } to Res.string.settings_areas,
        areas.filter { it == SettingsArea.Updates || it == SettingsArea.About } to Res.string.settings_about,
    ).filter { it.first.isNotEmpty() }
    groups.forEachIndexed { i, entry ->
        val group = entry.first
        val title = entry.second
        item(key = "categories_$i") {
            Column(Modifier.padding(bottom = OcSpacing.sm)) {
                IndexEyebrow(stringResource(title))
                group.forEach { area ->
                    CategoryRow(area, state, onEvent, demo, selected = area == selected)
                }
            }
        }
        // Usage stays on the first page, right under the servers, as before the categories.
        if (group.first() == SettingsArea.Servers && state.activeServerId != null) {
            item(key = "usage") { UsageSection(onEvent) }
        }
    }
}

@Composable
private fun CategoryRow(area: SettingsArea, state: SettingsState, onEvent: (SettingsEvent) -> Unit, demo: Boolean, selected: Boolean) {
    val values = summary(area, state, demo).map { it.text() }
    IndexRow(
        title = area.label(),
        description = values.joinToString(" · ").ifEmpty { stringResource(area.description) },
        onClick = { onEvent(SettingsEvent.OpenArea(area)) },
        selected = selected,
        modifier = Modifier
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
                    SettingsArea.Servers -> ServersSection(state, onEvent, demo, titled = false)
                    SettingsArea.About -> {
                        AboutSection(state, onEvent, showUpdateNotice = false)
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
    Column(Modifier.onGloballyPositioned { page = it }) {
        if (area == SettingsArea.LargeScreens) LargeScreensNotice(screen, wide, Modifier.padding(bottom = OcSpacing.lg))
        visibleGroups(area, state.settings, state.notificationsOn, screen).forEach { group ->
            val content: @Composable () -> Unit = {
                group.options.forEachIndexed { i, option ->
                    val indent = NestIndent * option.depthIn(group)
                    // A nested option's divider starts at its indent, so it reads as part of its parent.
                    val focused = option == target
                    Column(
                        Modifier
                            .then(
                                if (focused) {
                                    Modifier.onGloballyPositioned { placed = it }
                                } else {
                                    Modifier
                                },
                            )
                            .background(if (focused) c.info.bg.copy(alpha = c.info.bg.alpha * highlight.value) else Color.Transparent)
                            .padding(start = indent)
                            .testTag("settings_option_${option.name.lowercase()}"),
                    ) {
                        SettingOptionControl(option, state, onEvent)
                        // Hairline between the option rows of the group.
                        if (i < group.options.lastIndex) {
                            Box(
                                Modifier
                                    .padding(start = indent + 16.dp)
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(c.borderBase),
                            )
                        }
                    }
                }
            }
            val title = group.title
            if (title != null) {
                Column(Modifier.padding(bottom = OcSpacing.lg)) {
                    ReEndTacticalPanel(
                        title = stringResource(title).uppercase(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        content()
                    }
                }
            } else {
                Column(Modifier.padding(bottom = OcSpacing.lg)) { content() }
            }
        }
    }
}

/** On a narrow window that unfolding would not widen (a tablet in split screen): the large screen options wait for a wide one. */
@Composable
internal fun NarrowWindowNote(modifier: Modifier = Modifier) {
    ReEndNotice(
        text = stringResource(Res.string.settings_large_screens_narrow),
        modifier = modifier.fillMaxWidth().testTag("settings_large_screens_note"),
    )
}

/** Indent of an option under the one it depends on, per level. */
private val NestIndent = OcSpacing.lg

private const val HIGHLIGHT_HOLD_MS = 1200L
private const val HIGHLIGHT_FADE_MS = 1200
