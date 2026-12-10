package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.text.TextHighlight
import io.github.beppe2880.opencodemobile.core.ui.text.highlighted
import io.github.beppe2880.opencodemobile.core.ui.text.rememberSearchHighlightStyles
import io.github.beppe2880.opencodemobile.core.ui.text.searchFold
import io.github.beppe2880.opencodemobile.core.ui.text.searchRanges
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_answer
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_prompt
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_query
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_reply
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * "Search in chat": the query is typed into the bar that replaced the title, every match lights
 * up, and the arrows next to the count step from the newest match to older ones.
 */
@Composable
internal fun ChatSearchDemo(active: Boolean) {
    val query = stringResource(Res.string.tips_m_chat_search_query)
    val texts = listOf(
        stringResource(Res.string.tips_m_chat_search_prompt),
        stringResource(Res.string.tips_m_chat_search_answer),
        stringResource(Res.string.tips_m_chat_search_reply),
    )
    val needle = searchFold(query)
    // Matches newest first, like the app: (text, occurrence in it).
    val matches = remember(texts, needle) {
        texts.indices.reversed().flatMap { t -> searchRanges(texts[t], needle).indices.reversed().map { t to it } }
    }
    var typed by remember { mutableIntStateOf(query.length) }
    var current by remember { mutableIntStateOf(0) }
    var stepped by remember { mutableStateOf(false) }
    DemoLoop(active, finalFrame = {
        typed = query.length
        current = 0
    }) {
        typed = 0
        current = 0
        delay(700)
        while (typed < query.length) {
            typed++
            delay(140)
        }
        delay(1200)
        repeat(matches.size - 1) {
            stepped = true
            current++
            delay(1300)
            stepped = false
        }
        delay(1800)
    }
    ChatSearchScene(query.take(typed), texts, matches, current, stepped)
}

/** The chat of the search demos: [query] typed in the search bar, and the [texts] it searches. */
@Composable
internal fun ChatSearchScene(
    query: String,
    texts: List<String>,
    matches: List<Pair<Int, Int>>,
    current: Int,
    countPressed: Boolean,
    modifier: Modifier = Modifier,
    countModifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    val searching = searchFold(query).length >= 2
    val (match, currentMatch) = rememberSearchHighlightStyles()
    Column(modifier.fillMaxSize().background(c.bgBase)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = OcSpacing.sm, vertical = OcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = c.iconBase, modifier = Modifier.size(18.dp))
            Row(
                Modifier.weight(1f).background(c.layer02, RoundedCornerShape(OcRadius.md)).padding(horizontal = OcSpacing.sm, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                Icon(Icons.Outlined.Search, null, tint = c.iconMuted, modifier = Modifier.size(14.dp))
                Text(query, style = MaterialTheme.typography.bodySmall, color = c.textBase)
            }
            if (searching) {
                Text(
                    "${current + 1} / ${matches.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textBase,
                    modifier = countModifier
                        .border(1.dp, if (countPressed) c.borderStrong else Color.Transparent, RoundedCornerShape(OcRadius.sm))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            Icon(Icons.Outlined.KeyboardArrowUp, null, tint = if (searching) c.iconBase else c.iconMuted, modifier = Modifier.size(16.dp))
            Icon(Icons.Outlined.KeyboardArrowDown, null, tint = if (searching) c.iconBase else c.iconMuted, modifier = Modifier.size(16.dp))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxSize().padding(OcSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.Bottom),
            ) {
                texts.forEachIndexed { index, text ->
                    val shown = matches.getOrNull(current)
                    val highlight = if (searching) {
                        TextHighlight(searchFold(query), if (shown?.first == index) shown.second else -1, match, currentMatch)
                    } else {
                        null
                    }
                    val styled = highlighted(text, highlight)
                    if (index == 0) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Text(
                                styled,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.userBubbleText,
                                modifier = Modifier.background(c.userBubbleBg, RoundedCornerShape(OcRadius.lg)).padding(OcSpacing.sm),
                            )
                        }
                    } else {
                        Text(styled, style = MaterialTheme.typography.bodySmall, color = c.textBase)
                    }
                }
            }
        }
    }
}
