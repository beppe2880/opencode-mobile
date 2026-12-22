package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Html
import androidx.compose.material.icons.outlined.Javascript
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.terminalAnsi
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nerd_fonts_download
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nerd_fonts_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nerd_fonts_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nerd_fonts_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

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
        pullRequest = 525,
        demo = { NerdFontsDemo(it) },
    ),
)

private class DemoFile(val icon: ImageVector, val color: Int, val name: String)

private val FILES = listOf(
    DemoFile(Icons.Outlined.Folder, 4, "src"),
    DemoFile(Icons.Outlined.Javascript, 3, "app.js"),
    DemoFile(Icons.Outlined.Html, 1, "index.html"),
    DemoFile(Icons.Outlined.DataObject, 2, "package.json"),
)

/** The finger taps Download in the offer above the terminal, and the empty boxes turn into icons. */
@Composable
private fun NerdFontsDemo(active: Boolean) {
    val c = OcTheme.colors
    val ansi = c.terminalAnsi
    var icons by remember { mutableStateOf(true) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = { icons = true; finger.hide() }) {
        icons = false
        delay(1400)
        val button = targets.center("download")
        finger.show(button + Offset(0f, 160f))
        finger.moveTo(button)
        finger.tap()
        icons = true
        finger.hide()
        delay(3200)
    }
    Box(targets.root().fillMaxSize().background(c.bgDeep)) {
        Column {
            AnimatedVisibility(!icons) {
                Row(
                    Modifier.fillMaxWidth().background(c.layer02).padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
                ) {
                    Text("Nerd Fonts", style = MaterialTheme.typography.titleSmall, color = c.textBase, modifier = Modifier.weight(1f))
                    OcButton(
                        text = stringResource(Res.string.settings_nerd_fonts_download),
                        onClick = {},
                        compact = true,
                        modifier = targets.target("download"),
                    )
                }
            }
            Column(Modifier.padding(OcSpacing.md)) {
                Line { DemoText("$ ", ansi[2]); DemoText("eza --icons") }
                FILES.forEach { file ->
                    Line {
                        Glyph(icons) { Icon(file.icon, contentDescription = null, tint = ansi[file.color], modifier = Modifier.size(14.dp)) }
                        DemoText(" ${file.name}")
                    }
                }
                Row(Modifier.padding(top = OcSpacing.md).height(LINE_HEIGHT)) {
                    DemoText(" NORMAL ", c.bgBase, Modifier.fillMaxHeight().background(ansi[4]))
                    Glyph(icons, c.layer03) { Separator(ansi[4]) }
                    DemoText(" main ", modifier = Modifier.fillMaxHeight().background(c.layer03))
                    Glyph(icons) { Separator(c.layer03) }
                }
            }
        }
        finger.Draw()
    }
}

private val LINE_HEIGHT = 20.dp

@Composable
private fun Line(
    content: @Composable RowScope.() -> Unit,
) = Row(Modifier.height(LINE_HEIGHT), verticalAlignment = Alignment.CenterVertically, content = content)

@Composable
private fun DemoText(text: String, color: Color = OcTheme.colors.textBase, modifier: Modifier = Modifier) =
    Text(text, style = OcTheme.mono.code, color = color, softWrap = false, modifier = modifier)

/** A character of Nerd Fonts, drawn by [icon]: the app does not have the font until it is downloaded. */
@Composable
private fun Glyph(shown: Boolean, background: Color = Color.Transparent, icon: @Composable () -> Unit) {
    Box(Modifier.width(14.dp).height(LINE_HEIGHT).background(background), contentAlignment = Alignment.Center) {
        if (shown) icon() else DemoText("▯", OcTheme.colors.textFaint)
    }
}

@Composable
private fun Separator(color: Color) = Canvas(Modifier.fillMaxSize()) {
    val triangle = Path().apply {
        lineTo(size.width, size.height / 2)
        lineTo(0f, size.height)
        close()
    }
    drawPath(triangle, color)
}
