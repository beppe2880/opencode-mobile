package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_browse_files
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_pdf_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_pdf_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_pdf_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** The card of the PDF preview; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsPdf: List<FeatureCard> = listOf(
    FeatureCard(
        id = "pdf-preview",
        version = "0.28.0",
        icon = Icons.Outlined.PictureAsPdf,
        title = Res.string.tips_pdf_title,
        body = Res.string.tips_pdf_body,
        demoDescription = Res.string.tips_pdf_demo,
        author = "beppe2880",
        pullRequest = 544,
        demo = { PdfPreviewDemo(it) },
    ),
)

/** The paper of a PDF is white in every theme. */
private val paper = Color.White
private val ink = Color(0xFF9AA0A6)
private val chartColors = listOf(Color(0xFF7DB1F5), Color(0xFF63C6A5), Color(0xFFF2B05E), Color(0xFFE57F84))
private val chartHeights = listOf(0.45f, 0.7f, 0.55f, 0.95f)
private val PAGE_HEIGHT = 230.dp

/** report.pdf is tapped in the files, its pages scroll to the chart, and a double tap zooms in on it. */
@Composable
private fun PdfPreviewDemo(active: Boolean) {
    var open by remember { mutableStateOf(true) }
    val scroll = remember { Animatable(0f) }
    val zoom = remember { Animatable(1f) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(
        active,
        finalFrame = {
            open = true
            scroll.snapTo(0f)
            zoom.snapTo(1f)
            finger.hide()
        },
    ) {
        open = false
        scroll.snapTo(0f)
        zoom.snapTo(1f)
        delay(900)
        finger.show(targets.center("file") + Offset(0f, 160f))
        finger.moveTo(targets.center("file"))
        finger.tap()
        finger.hide()
        open = true
        delay(1100)
        scroll.animateTo(1f, tween(1000))
        delay(500)
        finger.show(targets.center("pages"))
        finger.tap()
        finger.tap()
        finger.hide()
        zoom.animateTo(2f, tween(400))
        delay(1700)
        zoom.animateTo(1f, tween(400))
        delay(700)
    }
    Box(Modifier.fillMaxSize().then(targets.root())) {
        if (open) {
            DemoPdf(scroll.value, zoom.value, targets)
        } else {
            Column(Modifier.fillMaxWidth()) {
                DemoTopBar(title = stringResource(UiRes.string.oc_browse_files), subtitle = "shop/docs")
                Box(targets.target("file")) { DemoGitRow(Icons.Outlined.PictureAsPdf, "report.pdf") }
                DemoGitRow(Icons.Outlined.PictureAsPdf, "menu.pdf")
                DemoGitRow(Icons.AutoMirrored.Outlined.Article, "README.md")
            }
        }
        finger.Draw()
    }
}

@Composable
private fun DemoPdf(scroll: Float, zoom: Float, targets: DemoTargets) {
    val c = OcTheme.colors
    Column(Modifier.fillMaxSize().background(c.bgBase)) {
        DemoTopBar(title = "report.pdf", subtitle = "docs/report.pdf") {
            Icon(Icons.Outlined.Share, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(20.dp))
            Icon(Icons.Outlined.MoreVert, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(20.dp))
        }
        Box(Modifier.fillMaxSize().background(c.bgDeep).clipToBounds().then(targets.target("pages")), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .wrapContentHeight(Alignment.Top, unbounded = true)
                    .graphicsLayer {
                        translationY = -scroll * (PAGE_HEIGHT + 8.dp).toPx()
                        scaleX = zoom
                        scaleY = zoom
                        // The chart, in the middle of the second page.
                        transformOrigin = TransformOrigin(0.5f, 0.75f)
                    },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DemoPage("Report 2026") { repeat(9) { DemoLineOfText(if (it % 4 == 3) 0.6f else 1f) } }
                DemoPage("Sales") {
                    Row(Modifier.fillMaxWidth().height(90.dp), Arrangement.spacedBy(12.dp), Alignment.Bottom) {
                        chartColors.forEachIndexed { index, color -> Spacer(Modifier.weight(1f).fillMaxHeight(chartHeights[index]).background(color)) }
                    }
                    repeat(4) { DemoLineOfText(if (it == 3) 0.6f else 1f) }
                }
            }
        }
    }
}

@Composable
private fun DemoPage(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().requiredHeight(PAGE_HEIGHT).background(paper).padding(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = Color(0xFF202124))
        content()
    }
}

@Composable
private fun DemoLineOfText(width: Float) = Spacer(Modifier.fillMaxWidth(width).height(5.dp).background(ink, RoundedCornerShape(2.dp)))
