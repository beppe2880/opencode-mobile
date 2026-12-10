package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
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
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_list_assistant
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_list_sheet
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_list_you
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_prompt
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_query
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_reply
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * The list of matches: a tap on the count of the search bar opens a sheet with every match (who
 * wrote it and the match marked in its text); a tap on the oldest shows it in the chat.
 */
@Composable
internal fun ChatSearchListDemo(active: Boolean) {
    val c = OcTheme.colors
    val query = stringResource(Res.string.tips_m_chat_search_query)
    val texts = listOf(
        stringResource(Res.string.tips_m_chat_search_prompt),
        stringResource(Res.string.tips_m_chat_search_answer),
        stringResource(Res.string.tips_m_chat_search_reply),
    )
    val labels = listOf(
        stringResource(Res.string.tips_m_chat_search_list_you),
        stringResource(Res.string.tips_m_chat_search_list_assistant),
        stringResource(Res.string.tips_m_chat_search_list_assistant),
    )
    val needle = searchFold(query)
    val matches = remember(texts, needle) {
        texts.indices.reversed().flatMap { t -> searchRanges(texts[t], needle).indices.reversed().map { t to it } }
    }
    var current by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf(true) }
    var pressed by remember { mutableStateOf(false) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        finger.hide()
        current = 0
        open = true
    }) {
        open = false
        current = 0
        delay(900)
        finger.show(targets.center("count") + Offset(-60f, 140f))
        finger.moveTo(targets.center("count"))
        pressed = true
        finger.tap()
        pressed = false
        open = true
        delay(1100)
        finger.moveTo(targets.center("oldest"))
        finger.tap()
        open = false
        current = matches.lastIndex
        finger.hide()
        delay(2400)
    }
    val (matchStyle, currentStyle) = rememberSearchHighlightStyles()
    Box(Modifier.fillMaxSize().then(targets.root())) {
        ChatSearchScene(query, texts, matches, current, pressed, countModifier = targets.target("count"))
        AnimatedVisibility(
            visible = open,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(c.bgBase, RoundedCornerShape(topStart = OcRadius.lg, topEnd = OcRadius.lg))
                    .border(1.dp, c.borderBase, RoundedCornerShape(topStart = OcRadius.lg, topEnd = OcRadius.lg))
                    .padding(vertical = OcSpacing.sm),
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs)) {
                    Text(stringResource(Res.string.tips_m_chat_search_list_sheet), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Text(matches.size.toString(), style = MaterialTheme.typography.labelMedium, color = c.textMuted)
                }
                matches.forEachIndexed { index, (text, occurrence) ->
                    val shown = index == current
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(if (shown) c.layer02 else Color.Transparent)
                            .then(if (index == matches.lastIndex) targets.target("oldest") else Modifier)
                            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(labels[text], style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                        Text(
                            highlighted(texts[text], TextHighlight(needle, occurrence, matchStyle, if (shown) currentStyle else matchStyle)),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textBase,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        finger.Draw()
    }
}
