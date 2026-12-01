package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.ReEndTopographicBackground
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_reend_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_reend_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_reend_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group L: the ReEnd tactical redesign. */
internal val tipsCardsL: List<FeatureCard> = listOf(
    FeatureCard(
        id = "reend-tactical",
        version = "2.0.0",
        icon = Icons.Outlined.Radar,
        title = Res.string.tips_l_reend_title,
        body = Res.string.tips_l_reend_body,
        demoDescription = Res.string.tips_l_reend_demo,
        author = "beppe2880",
        pullRequest = null,
        demo = { ReEndTacticalDemo() },
    ),
)

@Composable
private fun ReEndTacticalDemo() {
    val colors = ReEndTheme.colors
    ReEndTopographicBackground(
        modifier = Modifier.fillMaxSize(),
        color = colors.primary.copy(alpha = 0.35f),
        interactive = false,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "COMMAND DECK",
                    color = colors.primary,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = Orbitron,
                        fontSize = androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    ),
                )
                ReEndTacticalBadge { Text("READY") }
            }
        }
    }
}
