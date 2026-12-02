package io.github.beppe2880.opencodemobile.feature.settings.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.field.ReEndNotice
import com.selios.reend.components.field.ReEndPageHeader
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import io.github.beppe2880.opencodemobile.core.domain.AppRelease
import io.github.beppe2880.opencodemobile.core.domain.AppVersion
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcErrorState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSkeleton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_retry
import io.github.beppe2880.opencodemobile.core.ui.text.formatMediumDate
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcStateColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.feature_section_changelog
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_check_failed
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_download
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_install
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_release_notes
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_version
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_also_includes
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_empty
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_empty_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_error
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_installed
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_installed_version
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_no_notes
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_offline
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_open_change
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_refresh
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_type_fixed
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_type_new
import io.github.beppe2880.opencodemobile.feature.settings.resources.whats_new_type_other
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateAction
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateActionKind
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** Width of the date ledger on the left of every day, rail included. */
private val DateWidth = 92.dp

/** Space before the date so the timeline rail and its dots stay in the clear. */
private val DateInset = 20.dp

/** The line runs through the middle of the dots, in the date column. */
private val RailCenter = 8.dp

/** Height of the date's first line, which the dot is centred on. */
private val DotCenter = 8.dp

/**
 * The release history as a timeline of days, newest first: a date column on the left, the last
 * version published that day and its changes as New, Fixed and Other on a board.
 */
@Composable
fun WhatsNewScreen(state: WhatsNewState, onEvent: (WhatsNewEvent) -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Scaffold(
        modifier = modifier.testTag("whats_new_page"),
        containerColor = c.bgDeep,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ReEndPageHeader(
                eyebrow = "Releases",
                title = stringResource(Res.string.feature_section_changelog),
                fields = listOfNotNull(state.installedVersion.takeIf { it.isNotBlank() }),
                back = { onEvent(WhatsNewEvent.Back) },
                backTestTag = "whats_new_back_button",
                actions = {
                    when {
                        // Without days the placeholders already say it is loading.
                        state.loading && state.days.isNotEmpty() -> OcSpinner(Modifier.padding(end = OcSpacing.lg))
                        !state.loading -> OcIconButton(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = stringResource(Res.string.whats_new_refresh),
                            onClick = { onEvent(WhatsNewEvent.Refresh) },
                            modifier = Modifier.testTag("whats_new_refresh_button"),
                        )
                    }
                },
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    // Wide windows keep the lines at a readable length, in the middle.
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxSize().testTag("whats_new_list"),
                    contentPadding = PaddingValues(
                        start = OcSpacing.gutter,
                        end = OcSpacing.gutter,
                        top = OcSpacing.lg,
                        bottom = OcSpacing.xxl + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    ),
                ) {
                    when {
                        state.days.isNotEmpty() -> {
                            if (state.failed) item(key = "offline", contentType = "notice") { OfflineNotice(onRetry = { onEvent(WhatsNewEvent.Refresh) }) }
                            itemsIndexed(state.days, key = { _, day -> day.date.toString() }, contentType = { _, _ -> "day" }) { index, day ->
                                Day(
                                    day = day,
                                    first = index == 0,
                                    last = index == state.days.lastIndex,
                                    installedVersion = state.installedVersion,
                                    update = state.update,
                                    onEvent = onEvent,
                                )
                            }
                        }
                        state.loading -> items(3, key = { "skeleton$it" }, contentType = { "skeleton" }) { DaySkeleton() }
                        state.failed -> item(key = "error") {
                            OcErrorState(
                                title = stringResource(Res.string.whats_new_error),
                                message = stringResource(Res.string.update_check_failed),
                                onRetry = { onEvent(WhatsNewEvent.Refresh) },
                                modifier = Modifier.testTag("whats_new_error"),
                                retryTestTag = "whats_new_retry_button",
                            )
                        }
                        else -> item(key = "empty") {
                            OcEmptyState(
                                icon = Icons.Outlined.NewReleases,
                                title = stringResource(Res.string.whats_new_empty),
                                message = stringResource(Res.string.whats_new_empty_message),
                                modifier = Modifier.testTag("whats_new_empty"),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * One day of the timeline: its date in the left ledger column, a dot on the line and, on the right,
 * the version published that day with its changes on a board and the update action.
 */
@Composable
private fun Day(
    day: WhatsNewDay,
    first: Boolean,
    last: Boolean,
    installedVersion: String,
    update: UpdateAction?,
    onEvent: (WhatsNewEvent) -> Unit,
) {
    val c = OcTheme.colors
    val re = ReEndTheme.colors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val line = re.borderStrong
    val halo = c.bgDeep
    // Ink dots; the day that has an update carries the trace accent, the installed one marks "here".
    val dot = when {
        day.updateAvailable -> re.primary
        day.installed -> re.trace
        else -> re.foreground
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val x = RailCenter.toPx().let { if (rtl) size.width - it else it }
                val y = DotCenter.toPx()
                // The line joins the dots: it starts at the first one and ends at the last.
                drawLine(line, Offset(x, if (first) y else 0f), Offset(x, if (last) y else size.height), strokeWidth = 1.dp.toPx())
                drawCircle(halo, radius = 7.dp.toPx(), center = Offset(x, y))
                drawCircle(dot, radius = 4.dp.toPx(), center = Offset(x, y))
            }
            .testTag("whats_new_day_${day.date}"),
    ) {
        DateColumn(day.date, Modifier.width(DateWidth).padding(start = DateInset, end = OcSpacing.sm, bottom = OcSpacing.xl))
        Column(
            Modifier.weight(1f).padding(bottom = OcSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            DayHeader(day, installedVersion)
            if (day.alsoIncludes.isNotEmpty()) {
                Text(
                    stringResource(Res.string.whats_new_also_includes, day.alsoIncludes.joinToString(", ")),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    modifier = Modifier.testTag("whats_new_also_${day.date}"),
                )
            }
            // The day's changes on a square board of the field-bloom grammar.
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(re.surface1)
                    .border(1.dp, re.border),
            ) {
                if (day.groups.isEmpty()) {
                    Text(
                        stringResource(Res.string.whats_new_no_notes),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                        modifier = Modifier.padding(OcSpacing.lg),
                    )
                }
                day.groups.forEachIndexed { index, group ->
                    if (index > 0) OcDivider()
                    ChangeGroup(group, tagPrefix = "whats_new_change_${day.date}", onEvent = onEvent)
                }
            }
            if (day.updateAvailable && update != null) {
                OcButton(
                    text = stringResource(
                        when (update.kind) {
                            UpdateActionKind.Download -> Res.string.update_download
                            UpdateActionKind.ReleaseNotes -> Res.string.update_release_notes
                            UpdateActionKind.Store -> Res.string.update_install
                        },
                    ),
                    onClick = { onEvent(WhatsNewEvent.Update) },
                    // One call to action: the newest day stands out, the days between follow quietly.
                    variant = if (first) OcButtonVariant.Primary else OcButtonVariant.Secondary,
                    leadingIcon = if (update.kind == UpdateActionKind.ReleaseNotes) null else Icons.Outlined.Download,
                    compact = true,
                    modifier = Modifier.testTag("whats_new_update_${day.date}"),
                )
            }
        }
    }
}

/** The date ledger on the left of a day: the date, then nothing else made up. */
@Composable
private fun DateColumn(date: LocalDate, modifier: Modifier = Modifier) {
    val re = ReEndTheme.colors
    val text = remember(date) { formatMediumDate(date) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = saira(600),
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 12.sp * 1.35f,
                color = re.textPrimary,
            ),
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** The version of the day as a pill and the mark of the installed version. */
@Composable
private fun DayHeader(day: WhatsNewDay, installedVersion: String) {
    val c = OcTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        VersionPill(day.version, highlighted = day.updateAvailable)
        if (day.installed) {
            // Another version of the same day may be the installed one.
            val same = AppVersion.parse(day.version) == AppVersion.parse(installedVersion)
            val installed = if (same) {
                stringResource(Res.string.whats_new_installed)
            } else {
                stringResource(Res.string.whats_new_installed_version, installedVersion)
            }
            OcBadge(
                text = installed,
                colors = c.success,
                modifier = Modifier.testTag("whats_new_installed"),
            )
        }
    }
}

@Composable
private fun VersionPill(version: String, highlighted: Boolean) {
    val c = OcTheme.colors
    val colors = if (highlighted) c.info else OcStateColors(fg = c.textMuted, bg = c.layer02, border = c.borderBase)
    val description = stringResource(Res.string.update_sheet_version, version)
    Text(
        "v$version",
        // Versions read left to right in every language.
        style = OcTheme.mono.label.copy(textDirection = TextDirection.Ltr),
        color = colors.fg,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(colors.bg)
            .border(1.dp, colors.border, RoundedCornerShape(percent = 50))
            .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xxs)
            .clearAndSetSemantics { contentDescription = description },
    )
}

/** The changes of one type under its coloured label. */
@Composable
private fun ChangeGroup(group: WhatsNewGroup, tagPrefix: String, onEvent: (WhatsNewEvent) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = OcSpacing.sm)) {
        TypeLabel(group.type, Modifier.padding(start = OcSpacing.lg, end = OcSpacing.lg, top = OcSpacing.xs, bottom = OcSpacing.xs))
        group.changes.forEachIndexed { index, change ->
            ChangeRow(change, tag = "${tagPrefix}_${group.type.name.lowercase()}_$index", onEvent = onEvent)
        }
    }
}

@Composable
private fun TypeLabel(type: ChangeType, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val colors = when (type) {
        ChangeType.New -> c.success
        ChangeType.Fixed -> c.info
        ChangeType.Other -> OcStateColors(fg = c.textMuted, bg = c.layer02, border = c.borderBase)
    }
    val icon: ImageVector = when (type) {
        ChangeType.New -> Icons.Outlined.AutoAwesome
        ChangeType.Fixed -> Icons.Outlined.BugReport
        ChangeType.Other -> Icons.Outlined.Tune
    }
    val label = stringResource(
        when (type) {
            ChangeType.New -> Res.string.whats_new_type_new
            ChangeType.Fixed -> Res.string.whats_new_type_fixed
            ChangeType.Other -> Res.string.whats_new_type_other
        },
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(OcRadius.sm))
            .background(colors.bg)
            .border(1.dp, colors.border, RoundedCornerShape(OcRadius.sm))
            .padding(horizontal = OcSpacing.sm, vertical = 3.dp)
            .semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Icon(icon, contentDescription = null, tint = colors.fg, modifier = Modifier.size(12.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.fg)
    }
}

/** A change with its scope as a small label; with a link, tapping it opens the issue or pull request. */
@Composable
private fun ChangeRow(change: WhatsNewChange, tag: String, onEvent: (WhatsNewEvent) -> Unit) {
    val c = OcTheme.colors
    val url = change.url
    val open = stringResource(Res.string.whats_new_open_change)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (url != null) {
                    Modifier.clickable(onClickLabel = open, role = Role.Button) { onEvent(WhatsNewEvent.OpenChange(url)) }.heightIn(min = 48.dp)
                } else {
                    Modifier.heightIn(min = 36.dp)
                },
            )
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Text(change.text, style = MaterialTheme.typography.bodyMedium, color = c.textBase, modifier = Modifier.weight(1f))
        change.scope?.let { ScopeLabel(it) }
        if (url != null) {
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(14.dp))
        }
    }
}

/** The part of the app a change concerns (`chat`, `sessions`), as written in the release notes. */
@Composable
private fun ScopeLabel(scope: String) {
    val c = OcTheme.colors
    Text(
        scope,
        style = OcTheme.mono.label,
        color = c.textMuted,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(OcRadius.xs))
            .background(c.layer02)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** Above the kept releases when GitHub could not be reached. */
@Composable
private fun OfflineNotice(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = OcSpacing.lg)
            .testTag("whats_new_offline"),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        // A yellow flag, not a red state: the offline notice is a banner with a retry.
        ReEndNotice(
            text = stringResource(Res.string.whats_new_offline),
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        )
        OcButton(
            text = stringResource(UiRes.string.oc_retry),
            onClick = onRetry,
            variant = OcButtonVariant.Ghost,
            compact = true,
            modifier = Modifier.testTag("whats_new_retry_button"),
        )
    }
}

@Composable
private fun DaySkeleton() {
    Row(Modifier.fillMaxWidth().padding(bottom = OcSpacing.xl).clearAndSetSemantics { }) {
        Column(Modifier.width(DateWidth).padding(start = DateInset)) {
            OcSkeleton(Modifier.width(80.dp).height(14.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            OcSkeleton(Modifier.width(120.dp).height(16.dp))
            OcSkeleton(Modifier.fillMaxWidth().height(132.dp), RoundedCornerShape(OcRadius.lg))
        }
    }
}

@PreviewLightDark
@Composable
private fun WhatsNewScreenPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        val issue = "https://github.com/beppe2880/opencode-mobile/issues/1"
        val release = AppRelease("0.10.0", "https://github.com/beppe2880/opencode-mobile/releases/tag/v0.10.0")
        WhatsNewScreen(
            state = WhatsNewState(
                loading = false,
                installedVersion = "0.9.0",
                update = UpdateTarget.Android.actionFor(release),
                days = listOf(
                    WhatsNewDay(
                        date = LocalDate(2026, 11, 10),
                        version = "0.10.0",
                        groups = listOf(
                            WhatsNewGroup(
                                ChangeType.New,
                                listOf(
                                    WhatsNewChange("See what changed in every release", "settings", issue),
                                    WhatsNewChange("Pick a project from the list header", "sessions", issue),
                                ),
                            ),
                            WhatsNewGroup(ChangeType.Fixed, listOf(WhatsNewChange("Keep the model chip in sight while typing", "chat", issue))),
                        ),
                        updateAvailable = true,
                    ),
                    WhatsNewDay(
                        date = LocalDate(2026, 10, 27),
                        version = "0.9.0",
                        groups = listOf(
                            WhatsNewGroup(ChangeType.New, listOf(WhatsNewChange("Follow the agent's work live", "chat", issue))),
                            WhatsNewGroup(ChangeType.Fixed, listOf(WhatsNewChange("Restore touch scrolling in the terminal", "terminal", issue))),
                            WhatsNewGroup(ChangeType.Other, listOf(WhatsNewChange("Faster start"))),
                        ),
                        installed = true,
                    ),
                ),
            ),
            onEvent = {},
        )
    }
}
