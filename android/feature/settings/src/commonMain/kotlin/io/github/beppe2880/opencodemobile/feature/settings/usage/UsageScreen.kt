package io.github.beppe2880.opencodemobile.feature.settings.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndCountUpText
import com.selios.reend.components.data.ReEndStat
import com.selios.reend.components.field.ReEndNotice
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import io.github.beppe2880.opencodemobile.core.domain.DailyActivity
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.ModelUsage
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.UsageStats
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSkeleton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_retry
import io.github.beppe2880.opencodemobile.core.ui.text.formatCost
import io.github.beppe2880.opencodemobile.core.ui.text.formatInteger
import io.github.beppe2880.opencodemobile.core.ui.text.formatMediumDate
import io.github.beppe2880.opencodemobile.core.ui.text.formatTokens
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.customize.FieldSegmentedControl
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_active_days
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_activity
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_activity_description
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_cached
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_cost
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_empty
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_empty_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_error
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_input
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_model_steps
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_models
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_month
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_output
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_prompts
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_sessions
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_steps
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_streak
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_today
import io.github.beppe2880.opencodemobile.feature.settings.resources.usage_week
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
fun UsageScreen(state: UsageState, onEvent: (UsageEvent) -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Scaffold(
        modifier = modifier,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            OcTopBar(
                title = stringResource(Res.string.usage_title),
                leading = {
                    OcIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(UiRes.string.oc_back),
                        onClick = { onEvent(UsageEvent.Back) },
                        modifier = Modifier.testTag("usage_back_button"),
                    )
                },
                actions = { if (state.loading && state.stats != null) OcSpinner(Modifier.padding(end = OcSpacing.lg)) },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().testTag("usage_list"),
                contentPadding = PaddingValues(
                    start = OcSpacing.gutter,
                    end = OcSpacing.gutter,
                    top = OcSpacing.lg,
                    bottom = OcSpacing.xxl + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
            ) {
                item(key = "period") {
                    FieldSegmentedControl(
                        segments = listOf(
                            OcSegment(UsagePeriod.Today, stringResource(Res.string.usage_today), "usage_period_today"),
                            OcSegment(UsagePeriod.Week, stringResource(Res.string.usage_week), "usage_period_week"),
                            OcSegment(UsagePeriod.Month, stringResource(Res.string.usage_month), "usage_period_month"),
                        ),
                        selected = state.period,
                        onSelect = { onEvent(UsageEvent.SelectPeriod(it)) },
                    )
                }
                val stats = state.stats
                when {
                    stats == null && state.error != null -> item(key = "error") {
                        // A yellow flag, not a red state: the error is a notice with a retry.
                        Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                            ReEndNotice(
                                text = stringResource(Res.string.usage_error),
                                modifier = Modifier.fillMaxWidth().testTag("usage_error"),
                            )
                            Text(state.error.resolve(), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                            OcButton(
                                text = stringResource(UiRes.string.oc_retry),
                                onClick = { onEvent(UsageEvent.Retry) },
                                variant = OcButtonVariant.Secondary,
                                modifier = Modifier.testTag("usage_retry_button"),
                            )
                        }
                    }
                    stats == null -> items(3, key = { "skeleton$it" }) {
                        OcSkeleton(Modifier.fillMaxWidth().height(96.dp), RoundedCornerShape(OcRadius.lg))
                    }
                    stats.steps == 0L -> item(key = "empty") {
                        OcEmptyState(
                            icon = Icons.Outlined.QueryStats,
                            title = stringResource(Res.string.usage_empty),
                            message = stringResource(Res.string.usage_empty_message),
                            modifier = Modifier.testTag("usage_empty"),
                        )
                    }
                    else -> {
                        item(key = "summary") { Summary(stats) }
                        if (state.period != UsagePeriod.Today) item(key = "activity") { Activity(stats.activity, state.period) }
                        item(key = "models") { Models(stats, state.modelNames) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Summary(stats: UsageStats) {
    val re = ReEndTheme.colors
    ReEndTacticalPanel(
        title = stringResource(Res.string.usage_title).uppercase(),
        modifier = Modifier.fillMaxWidth().testTag("usage_summary"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
            ReEndStat(
                value = formatCost(stats.cost).ifEmpty { "$0" },
                label = stringResource(Res.string.usage_cost),
                modifier = Modifier.fillMaxWidth().testTag("usage_cost"),
                description = if (stats.activeDays > 1) {
                    pluralStringResource(Res.plurals.usage_active_days, stats.activeDays.toInt(), stats.activeDays.toInt()) +
                        if (stats.streak > 1) " · " + pluralStringResource(Res.plurals.usage_streak, stats.streak.toInt(), stats.streak.toInt()) else ""
                } else {
                    null
                },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                CountUpFigure(stringResource(Res.string.usage_prompts), stats.prompts, Modifier.weight(1f))
                CountUpFigure(stringResource(Res.string.usage_sessions), stats.sessions, Modifier.weight(1f))
                CountUpFigure(stringResource(Res.string.usage_steps), stats.steps, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                Figure(
                    stringResource(Res.string.usage_input),
                    formatTokens(stats.tokens.input + stats.tokens.cacheRead + stats.tokens.cacheWrite),
                    Modifier.weight(1f),
                )
                Figure(stringResource(Res.string.usage_output), formatTokens(stats.tokens.output + stats.tokens.reasoning), Modifier.weight(1f))
                Figure(
                    stringResource(Res.string.usage_cached),
                    cachedShare(stats.tokens)?.let { "$it%" } ?: "–",
                    Modifier.weight(1f),
                )
            }
        }
    }
}

/** Share of the input read from the provider cache, which is what keeps long sessions cheap. */
private fun cachedShare(tokens: TokenUsage): Int? {
    val input = tokens.input + tokens.cacheRead + tokens.cacheWrite
    return if (input == 0L) null else (tokens.cacheRead * 100 / input).toInt()
}

/** A big figure that counts up (gated by reduced motion inside ReEndCountUpText). */
@Composable
private fun CountUpFigure(label: String, value: Long, modifier: Modifier = Modifier) {
    val re = ReEndTheme.colors
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(
            label.uppercase(),
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = saira(600, 125f),
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.14.em,
            ),
            color = re.mutedForeground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        ReEndCountUpText(
            to = value,
            format = { formatInteger(it.toLong()) },
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = saira(800, 112f),
                fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                fontSize = 28.sp,
                lineHeight = 28.sp,
                fontFeatureSettings = "tnum",
                color = re.textPrimary,
            ),
        )
    }
}

@Composable
private fun Figure(label: String, value: String, modifier: Modifier = Modifier) {
    val re = ReEndTheme.colors
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(
            label.uppercase(),
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = saira(600, 125f),
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.14.em,
            ),
            color = re.mutedForeground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            value,
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = saira(600, 112f),
                fontSize = 15.sp,
                lineHeight = 15.sp * 1.4f,
                fontFeatureSettings = "tnum",
            ),
            color = re.textPrimary,
            maxLines = 1,
        )
    }
}

/** One bar per day; the chart is announced as a sentence instead of bar by bar. */
@Composable
private fun Activity(days: List<DailyActivity>, period: UsagePeriod) {
    val c = OcTheme.colors
    val re = ReEndTheme.colors
    val max = days.maxOfOrNull { it.steps }?.takeIf { it > 0 } ?: return
    val busiest = days.maxBy { it.steps }
    val description = stringResource(Res.string.usage_activity_description, dayLabel(busiest.date, long = true), busiest.steps)
    ReEndTacticalPanel(
        title = stringResource(Res.string.usage_activity).uppercase(),
        modifier = Modifier.fillMaxWidth().testTag("usage_activity"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = description },
                horizontalArrangement = Arrangement.spacedBy(if (period == UsagePeriod.Week) OcSpacing.sm else 2.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                days.forEach { day ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight((day.steps.toFloat() / max).coerceAtLeast(if (day.steps > 0) 0.03f else 0f))
                                // Theme-aware ink bars, the busiest day on the trace; no red, no green.
                                .background(if (day == busiest) re.trace else re.foreground.copy(alpha = 0.30f)),
                        )
                    }
                }
            }
            if (period == UsagePeriod.Week) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                    days.forEach { day ->
                        Text(
                            dayLabel(day.date, long = false),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textFaint,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            } else if (days.size > 1) {
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        dayLabel(days.first().date, long = true),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textFaint,
                        modifier = Modifier.weight(1f),
                    )
                    Text(dayLabel(days.last().date, long = true), style = MaterialTheme.typography.labelSmall, color = c.textFaint)
                }
            }
        }
    }
}

/** `Mon` (short) or `Oct 12` (long) in the device language; the raw date when it does not parse. */
private fun dayLabel(date: String, long: Boolean): String = runCatching {
    val day = LocalDate.parse(date)
    if (long) formatMediumDate(day) else formatShortDayName(day)
}.getOrDefault(date)

@Composable
private fun Models(stats: UsageStats, names: Map<String, ModelName>) {
    val c = OcTheme.colors
    val re = ReEndTheme.colors
    // Subscription models report no cost: they are compared by steps instead.
    val byCost = stats.cost > 0
    val total = if (byCost) stats.cost else stats.steps.toDouble()
    ReEndTacticalPanel(
        title = stringResource(Res.string.usage_models).uppercase(),
        modifier = Modifier.fillMaxWidth().testTag("usage_models"),
    ) {
        Column {
            stats.models.forEachIndexed { index, usage ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(re.border))
                }
                val name = names[usage.model.key] ?: ModelName(usage.model.id, usage.model.providerId)
                val share = if (total > 0) ((if (byCost) usage.cost else usage.steps.toDouble()) / total).toFloat() else 0f
                Column(
                    Modifier.fillMaxWidth().padding(vertical = OcSpacing.sm).testTag("usage_model_${usage.model.key}"),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                        Column(Modifier.weight(1f)) {
                            Text(name.name, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                name.provider + " · " + pluralStringResource(Res.plurals.usage_model_steps, usage.steps.toInt(), formatInteger(usage.steps)),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(formatCost(usage.cost).ifEmpty { "–" }, style = OcTheme.mono.code, color = c.textBase)
                    }
                    // Share bar: accent fill on the chip track; no red, no green.
                    Box(Modifier.fillMaxWidth().height(4.dp).background(re.surface3)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(share.coerceIn(0f, 1f)).background(re.primary))
                    }
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun UsageScreenPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        UsageScreen(
            state = UsageState(
                loading = false,
                stats = UsageStats(
                    sessions = 44, subagents = 19, prompts = 681, steps = 6697, cost = 617.94,
                    tokens = TokenUsage(input = 1_340_828, output = 4_330_765, reasoning = 382_391, cacheRead = 1_731_115_320, cacheWrite = 37_389_482),
                    activeDays = 7, streak = 7,
                    activity = listOf(1614L, 1336, 974, 1595, 284, 631, 263).mapIndexed { i, s -> DailyActivity("2026-10-1${2 + i}", s) },
                    models = listOf(
                        ModelUsage(ModelRef("claude-opus-5-5", "anthropic"), 6502, 617.37, TokenUsage()),
                        ModelUsage(ModelRef("deepseek-v4.1-flash", "opencode-go"), 81, 0.21, TokenUsage()),
                    ),
                ),
            ),
            onEvent = {},
        )
    }
}
