package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.SessionListView
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegmentedControl
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_empty_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_empty_project_message
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_empty_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_show_all
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_start
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_start_description
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_view_all
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_view_attention
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_view_attention_count
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_clear_filters
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Needs attention or All, always in sight above the list, with the count of what needs the user;
 * the quick review starts from here while something does.
 */
@Composable
internal fun AttentionBar(
    state: SessionsState,
    onEvent: (SessionsEvent) -> Unit,
    enabled: Boolean,
    reviewable: Boolean,
) {
    val count = state.attentionCount
    val attention = if (count > 0) {
        stringResource(Res.string.review_queue_view_attention_count, count)
    } else {
        stringResource(Res.string.review_queue_view_attention)
    }
    val review = reviewable && count > 0
    val segments = @Composable { modifier: Modifier ->
        OcSegmentedControl(
            segments = listOf(
                OcSegment(SessionListView.NeedsAttention, attention, "sessions_view_attention"),
                OcSegment(SessionListView.All, stringResource(Res.string.review_queue_view_all), "sessions_view_all"),
            ),
            selected = state.listView,
            onSelect = { view -> if (enabled) onEvent(SessionsEvent.SetListView(view)) },
            modifier = modifier,
        )
    }
    val reviewButton = @Composable { modifier: Modifier ->
        val description = pluralStringResource(Res.plurals.review_queue_start_description, count, count)
        OcButton(
            text = stringResource(Res.string.review_queue_start),
            onClick = { onEvent(SessionsEvent.StartReview) },
            enabled = enabled,
            compact = true,
            leadingIcon = Icons.Outlined.ViewCarousel,
            modifier = modifier
                .semantics { contentDescription = description }
                .testTag("sessions_review_button"),
        )
    }
    BoxWithConstraints {
        val measurer = rememberTextMeasurer()
        val style = MaterialTheme.typography.labelLarge
        val density = LocalDensity.current
        // Both segments are as wide as the longer label; the button needs its label, icon and padding.
        val segment = with(density) { measurer.measure(attention, style, maxLines = 1).size.width.toDp() } + SegmentPadding
        val button = with(density) { measurer.measure(stringResource(Res.string.review_queue_start), style, maxLines = 1).size.width.toDp() } +
            ReviewButtonChrome
        val fits = segment * 2 + (if (review) button + OcSpacing.sm else 0.dp) <= maxWidth
        if (fits || !review) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                segments(Modifier.weight(1f))
                if (review) reviewButton(Modifier)
            }
        } else {
            // Narrow (the list beside a chat, large text): the button goes under the choice, nothing is cut.
            Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                segments(Modifier)
                reviewButton(Modifier.fillMaxWidth())
            }
        }
    }
}

/** Padding of a segment's label and of the control around it. */
private val SegmentPadding = 24.dp

/** A compact button's icon, gap and padding around its label. */
private val ReviewButtonChrome = 18.dp + 8.dp + 24.dp + 4.dp

/**
 * Nothing needs the user: said plainly, with the way to every session one tap away, so an empty
 * view never looks like the sessions are gone.
 */
@Composable
internal fun AttentionEmpty(state: SessionsState, onEvent: (SessionsEvent) -> Unit) {
    OcEmptyState(
        icon = Icons.Outlined.TaskAlt,
        title = stringResource(Res.string.review_queue_empty_title),
        message = stringResource(
            if (state.directoryFilter != null) Res.string.review_queue_empty_project_message else Res.string.review_queue_empty_message,
        ),
        modifier = Modifier.testTag("sessions_attention_empty"),
        action = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                OcButton(
                    text = stringResource(Res.string.review_queue_show_all),
                    onClick = { onEvent(SessionsEvent.SetListView(SessionListView.All)) },
                    modifier = Modifier.testTag("sessions_attention_show_all"),
                )
                if (state.filters.isActive) {
                    OcButton(
                        text = stringResource(Res.string.sessions_clear_filters),
                        onClick = { onEvent(SessionsEvent.ResetFilters) },
                        variant = OcButtonVariant.Secondary,
                        compact = true,
                        modifier = Modifier.testTag("sessions_empty_clear_filters"),
                    )
                }
            }
        },
    )
}
