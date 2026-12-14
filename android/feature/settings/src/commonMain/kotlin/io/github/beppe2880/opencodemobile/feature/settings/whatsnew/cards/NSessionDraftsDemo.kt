package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcSectionHeader
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_session_drafts_preview
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_session_drafts_text
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoComposer
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private const val SLOT = "\u0000"

/** A message is typed in the composer and left unsent; back in the list, the row shows it as a draft. */
@Composable
internal fun SessionDraftsDemo(active: Boolean) {
    val c = OcTheme.colors
    val text = stringResource(Res.string.tips_n_session_drafts_text)
    var typed by remember { mutableIntStateOf(text.length) }
    var inList by remember { mutableStateOf(true) }
    DemoLoop(
        active,
        finalFrame = {
            typed = text.length
            inList = true
        },
    ) {
        inList = false
        typed = 0
        delay(600)
        while (typed < text.length) {
            typed++
            delay(45)
        }
        delay(900)
        inList = true
        delay(2600)
    }
    val (before, after) = stringResource(Res.string.tips_n_session_drafts_preview, SLOT).split(SLOT, limit = 2)
        .let { it.first() to it.getOrElse(1) { "" } }
    Box(Modifier.fillMaxSize().background(c.bgDeep)) {
        Column(Modifier.fillMaxSize().padding(top = OcSpacing.xs)) {
            OcSectionHeader("Today", Modifier.padding(horizontal = OcSpacing.md))
            DemoSessionRow("Fix flaky RSS test", "blog", "2m")
            AnimatedVisibility(inList, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = c.warning.fg, fontWeight = FontWeight.SemiBold)) { append(before) }
                        append(text)
                        withStyle(SpanStyle(color = c.warning.fg, fontWeight = FontWeight.SemiBold)) { append(after) }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // Under the title: past the row padding, the project initial and the gap.
                    modifier = Modifier.padding(start = 46.dp, end = OcSpacing.md).padding(bottom = OcSpacing.xs),
                )
            }
            DemoSessionRow("Tidy shell aliases", "dotfiles", "1h")
        }
        AnimatedVisibility(
            !inList,
            modifier = Modifier.padding(OcSpacing.sm),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                DemoComposer(text = text.take(typed))
            }
        }
    }
}
