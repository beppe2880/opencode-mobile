package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.TerminalFont
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.terminalAnsi
import io.github.beppe2880.opencodemobile.feature.settings.customize.rememberSymbols
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nerd_fonts_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nerd_fonts_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nerd_fonts_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay

/** The card of the terminal icons and imported fonts; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsNerdFonts: List<FeatureCard> = listOf(
    FeatureCard(
        id = "terminal-nerd-fonts",
        version = "0.28.0",
        icon = Icons.Outlined.Terminal,
        title = Res.string.tips_nerd_fonts_title,
        body = Res.string.tips_nerd_fonts_body,
        demoDescription = Res.string.tips_nerd_fonts_demo,
        author = "beppe2880",
        pullRequest = PULL_REQUEST,
        demo = { NerdFontsDemo(it) },
    ),
)

private const val PULL_REQUEST = 519

private class DemoFile(val icon: String, val color: Int, val name: String)

private val FILES = listOf(
    DemoFile("\uF07B", 4, "src"),
    DemoFile("\uE718", 2, "server.js"),
    DemoFile("\uE73C", 3, "train.py"),
    DemoFile("\uE7A8", 1, "main.rs"),
    DemoFile("\uE73E", 6, "README.md"),
)

/** The files of a folder with empty boxes, whose icons then appear one by one, and the powerline bar. */
@Composable
private fun NerdFontsDemo(active: Boolean) {
    val c = OcTheme.colors
    val ansi = c.terminalAnsi
    val last = FILES.size + 1
    var step by remember { mutableIntStateOf(last) }
    val symbols = rememberSymbols(PlexMono, key = Unit)
    DemoLoop(active, finalFrame = { step = last }) {
        step = 0
        delay(1500)
        while (step < last) {
            step++
            delay(220)
        }
        delay(3200)
    }
    Column(Modifier.fillMaxSize().background(c.bgDeep)) {
        DemoTopBar("Terminal", subtitle = "~/code/shop")
        Box(Modifier.padding(OcSpacing.md)) {
            Text(
                buildAnnotatedString {
                    val icon = SpanStyle(fontFamily = symbols)
                    withStyle(SpanStyle(color = ansi[2])) { append("$ ") }
                    append("eza --icons\n")
                    FILES.forEachIndexed { i, file ->
                        if (step > i && symbols != null) {
                            withStyle(icon.copy(color = ansi[file.color])) { append(file.icon) }
                        } else {
                            withStyle(SpanStyle(color = c.textFaint)) { append("▯") }
                        }
                        append(" ${file.name}\n")
                    }
                    append("\n")
                    val bar = step == last && symbols != null
                    fun separator(
                        style: SpanStyle,
                    ) = if (bar) withStyle(style) { append("\uE0B0") } else withStyle(SpanStyle(color = c.textFaint)) { append("▯") }
                    withStyle(SpanStyle(background = ansi[4], color = c.bgBase)) { append(" NORMAL ") }
                    separator(icon.copy(background = c.layer03, color = ansi[4]))
                    withStyle(SpanStyle(background = c.layer03)) { append(" main ") }
                    separator(icon.copy(color = c.layer03))
                },
                style = OcTheme.mono.code,
                color = c.textBase,
                softWrap = false,
            )
        }
    }
}

private val PlexMono = TerminalFont.Bundled(MonoFont.PlexMono)
