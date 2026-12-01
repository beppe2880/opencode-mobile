package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.ReEndTopographicBackground
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_parity_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_parity_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_parity_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group M: CLI/API parity screens. */
internal val tipsCardsM: List<FeatureCard> = listOf(
    FeatureCard(
        id = "cli-parity",
        version = "2.1.0",
        icon = Icons.Outlined.Dashboard,
        title = Res.string.tips_m_parity_title,
        body = Res.string.tips_m_parity_body,
        demoDescription = Res.string.tips_m_parity_demo,
        author = "beppe2880",
        pullRequest = null,
        demo = { CliParityDemo() },
    ),
)

@Composable
private fun CliParityDemo() {
    val colors = ReEndTheme.colors
    ReEndTopographicBackground(
        modifier = Modifier.fillMaxSize(),
        color = colors.primary.copy(alpha = 0.25f),
        interactive = false,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "OPERATION BRIEF",
                color = colors.primary,
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = Orbitron,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                ),
            )
            ReEndTacticalPanel(title = "TELEMETRY", status = ReEndPanelStatus.Online) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("AGENT", color = colors.mutedForeground, fontSize = 9.sp)
                        Text("build", color = colors.foreground, fontSize = 10.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TOKENS", color = colors.mutedForeground, fontSize = 9.sp)
                        Text("12k", color = colors.foreground, fontSize = 10.sp)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ReEndTacticalBadge { Text("BRIEF") }
                ReEndTacticalBadge { Text("APPROVALS") }
                ReEndTacticalBadge { Text("STUDIO") }
            }
            Text(
                text = "WORKSPACE · AUTOMATIONS · DIAGNOSTICS",
                color = colors.mutedForeground,
                style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
            )
        }
    }
}
