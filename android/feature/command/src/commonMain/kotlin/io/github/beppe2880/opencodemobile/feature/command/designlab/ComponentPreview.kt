package io.github.beppe2880.opencodemobile.feature.command.designlab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.content.ReEndCodeBlock
import com.selios.reend.components.core.ReEndAvatar
import com.selios.reend.components.core.ReEndAvatarStatus
import com.selios.reend.components.core.ReEndBadge
import com.selios.reend.components.core.ReEndBadgeVariant
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.core.ReEndCard
import com.selios.reend.components.core.ReEndCardBody
import com.selios.reend.components.core.ReEndCardDescription
import com.selios.reend.components.core.ReEndCardFooter
import com.selios.reend.components.core.ReEndCardMeta
import com.selios.reend.components.core.ReEndCardTitle
import com.selios.reend.components.core.ReEndCountUpText
import com.selios.reend.components.core.ReEndProgress
import com.selios.reend.components.core.ReEndProgressVariant
import com.selios.reend.components.data.ReEndAreaChart
import com.selios.reend.components.data.ReEndBarChart
import com.selios.reend.components.data.ReEndDonutChart
import com.selios.reend.components.data.ReEndLineChart
import com.selios.reend.components.data.ReEndPieChart
import com.selios.reend.components.data.ReEndStat
import com.selios.reend.components.data.ReEndTimeline
import com.selios.reend.components.data.ReEndTrend
import com.selios.reend.components.feedback.ReEndAlert
import com.selios.reend.components.feedback.ReEndAlertVariant
import com.selios.reend.components.feedback.ReEndDialog
import com.selios.reend.components.feedback.ReEndLoadingDots
import com.selios.reend.components.inputs.ReEndCheckbox
import com.selios.reend.components.inputs.ReEndDatePicker
import com.selios.reend.components.inputs.ReEndInput
import com.selios.reend.components.inputs.ReEndNumberInput
import com.selios.reend.components.inputs.ReEndOtpInput
import com.selios.reend.components.inputs.ReEndRating
import com.selios.reend.components.inputs.ReEndSelect
import com.selios.reend.components.inputs.ReEndSelectItem
import com.selios.reend.components.inputs.ReEndSwitch
import com.selios.reend.components.inputs.ReEndTextarea
import com.selios.reend.components.navigation.ReEndAccordion
import com.selios.reend.components.navigation.ReEndAccordionContent
import com.selios.reend.components.navigation.ReEndAccordionItem
import com.selios.reend.components.navigation.ReEndAccordionTrigger
import com.selios.reend.components.navigation.ReEndBreadcrumb
import com.selios.reend.components.navigation.ReEndBreadcrumbItem
import com.selios.reend.components.navigation.ReEndStep
import com.selios.reend.components.navigation.ReEndStepper
import com.selios.reend.components.navigation.ReEndTabs
import com.selios.reend.components.navigation.ReEndTabsContent
import com.selios.reend.components.navigation.ReEndTabsList
import com.selios.reend.components.navigation.ReEndTabsTrigger
import com.selios.reend.components.overlay.ReEndCommandGroup
import com.selios.reend.components.overlay.ReEndCommandItem
import com.selios.reend.components.overlay.ReEndCommandPalette
import com.selios.reend.components.signature.ReEndCoordinateTag
import com.selios.reend.components.signature.ReEndDataStream
import com.selios.reend.components.signature.ReEndHoloCard
import com.selios.reend.components.signature.ReEndMissionCard
import com.selios.reend.components.signature.ReEndMissionPriority
import com.selios.reend.components.signature.ReEndMissionStatus
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndRadarChart
import com.selios.reend.components.signature.ReEndRadarDataPoint
import com.selios.reend.components.signature.ReEndStatusBar
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.components.signature.ReEndTacticalBadgeVariant
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.components.utility.ReEndCopyClipboard
import com.selios.reend.components.utility.ReEndHighlightText
import com.selios.reend.components.utility.ReEndSpoilerBlock
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme

/**
 * Live preview for a catalogue entry. Every public symbol resolves to a group demo; common
 * primitives have a dedicated, interactive preview.
 */
@Composable
fun ComponentPreview(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val name = entry.name
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "${entry.group.uppercase()} // $name",
            color = ReEndTheme.colors.primary,
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.1.sp,
            ),
        )
        when {
            name.startsWith("ReEndButton") || name == "ReEndDiamondSpinner" -> ButtonsDemo()
            name.startsWith("ReEndBadge") -> BadgesDemo()
            name.startsWith("ReEndAvatar") -> AvatarsDemo()
            name.startsWith("ReEndProgress") || name.startsWith("ReEndCountUp") -> ProgressDemo()
            name.startsWith("ReEndCard") || name == "ReEndLinkCard" || name == "ReEndOperatorCard" -> CardDemo()
            entry.group == "inputs" -> InputsDemo()
            entry.group == "data" -> DataDemo(name)
            entry.group == "feedback" -> FeedbackDemo()
            entry.group == "navigation" -> NavigationDemo()
            entry.group == "overlay" -> OverlayDemo()
            entry.group == "signature" -> SignatureDemo()
            entry.group == "content" -> ContentDemo()
            entry.group == "gesture" -> GestureDemo()
            entry.group == "utility" -> UtilityDemo()
            entry.group == "patterns" -> PatternsDemo()
            name.startsWith("ReEndTopo") || entry.group == "theme" -> ThemeDemo()
            else -> GroupDemo(name)
        }
    }
}

@Composable
private fun ButtonsDemo() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReEndButton(onClick = {}, variant = ReEndButtonVariant.Primary) { Text("PRIMARY") }
            ReEndButton(onClick = {}, variant = ReEndButtonVariant.Secondary) { Text("SECONDARY") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReEndButton(onClick = {}, variant = ReEndButtonVariant.Ghost) { Text("GHOST") }
            ReEndButton(onClick = {}, variant = ReEndButtonVariant.Danger) { Text("DANGER") }
        }
        com.selios.reend.components.core.ReEndDiamondSpinner()
    }
}

@Composable
private fun BadgesDemo() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReEndBadge(variant = ReEndBadgeVariant.Success) { Text("ONLINE") }
        ReEndBadge(variant = ReEndBadgeVariant.Warning) { Text("WARNING") }
        ReEndBadge(variant = ReEndBadgeVariant.Danger) { Text("FAILED") }
    }
}

@Composable
private fun AvatarsDemo() {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        ReEndAvatar(initials = "RD", status = ReEndAvatarStatus.Online)
        ReEndAvatar(initials = "OP", status = ReEndAvatarStatus.Busy)
        ReEndAvatar(initials = "OC", status = ReEndAvatarStatus.Offline)
    }
}

@Composable
private fun ProgressDemo() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReEndProgress(value = 64, showLabel = true)
        ReEndProgress(value = 88, variant = ReEndProgressVariant.Success)
        ReEndCountUpText(to = 194, style = androidx.compose.ui.text.TextStyle(fontFamily = Orbitron, fontSize = 32.sp))
    }
}

@Composable
private fun CardDemo() {
    ReEndCard {
        ReEndCardBody {
            ReEndCardMeta("MISSION // 001")
            ReEndCardTitle("TACTICAL CARD")
            ReEndCardDescription("A clip-corner surface with header, body and footer.")
            ReEndCardFooter {
                ReEndButton(onClick = {}, size = ReEndButtonSize.Sm, variant = ReEndButtonVariant.Ghost) { Text("OPEN") }
            }
        }
    }
}

@Composable
private fun InputsDemo() {
    var text by remember { mutableStateOf("OPENCODE") }
    var expanded by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(true) }
    var rating by remember { mutableStateOf(4) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReEndInput(value = text, onValueChange = { text = it }, placeholder = "Callsign")
        ReEndTextarea(value = "Tactical notes", onValueChange = {}, placeholder = "Notes")
        ReEndSelect(expanded = expanded, onExpandedChange = { expanded = it }, selectedText = "ALPHA") {
            ReEndSelectItem("ALPHA", { expanded = false }, selected = true)
            ReEndSelectItem("BETA", { expanded = false })
        }
        ReEndNumberInput(value = 3f, onChange = {})
        ReEndOtpInput(value = "123", onChange = {})
        ReEndDatePicker(value = "2026-12-01", onChange = {})
        ReEndRating(value = rating, onChange = { rating = it })
        ReEndCheckbox(checked = checked, onCheckedChange = { checked = it }, label = "CHECKBOX")
        ReEndSwitch(checked = checked, onCheckedChange = { checked = it }, label = "SWITCH")
    }
}

@Composable
private fun DataDemo(name: String) {
    val values = listOf(12f, 28f, 20f, 44f, 36f, 58f, 48f)
    when {
        name.startsWith("ReEndArea") -> ReEndAreaChart(
            values = values, modifier = Modifier.fillMaxWidth().height(160.dp),
            labels = values.indices.map {
                "D$it"
            },
        )
        name.startsWith("ReEndBar") -> ReEndBarChart(values = values, modifier = Modifier.fillMaxWidth().height(160.dp))
        name.startsWith("ReEndLine") -> ReEndLineChart(values = values, modifier = Modifier.fillMaxWidth().height(160.dp))
        name.startsWith("ReEndPie") -> ReEndPieChart(values = listOf(30f, 20f, 50f), labels = listOf("A", "B", "C"))
        name.startsWith("ReEndDonut") -> ReEndDonutChart(values = listOf(30f, 20f, 50f), labels = listOf("A", "B", "C"))
        name.startsWith("ReEndRadar") -> RadarDemo()
        name.startsWith("ReEndTimeline") -> ReEndTimeline(
            items = listOf(
                com.selios.reend.components.data.ReEndTimelineItemSpec(
                    date = "09:00",
                    title = "UPLINK",
                    description = "Connected",
                    status = com.selios.reend.components.data.ReEndTimelineStatus.Complete,
                ),
                com.selios.reend.components.data.ReEndTimelineItemSpec(
                    date = "09:04",
                    title = "SCAN",
                    description = "Registry loaded",
                    status = com.selios.reend.components.data.ReEndTimelineStatus.Current,
                ),
            ),
        )
        else -> ReEndStat(value = "194", label = "SYMBOLS", trend = ReEndTrend.Up)
    }
}

@Composable
private fun RadarDemo() {
    ReEndRadarChart(
        data = listOf(
            ReEndRadarDataPoint("AGENTS", 80f),
            ReEndRadarDataPoint("MODELS", 65f),
            ReEndRadarDataPoint("MCP", 40f),
            ReEndRadarDataPoint("JOBS", 55f),
        ),
        size = 220.dp,
    )
}

@Composable
private fun FeedbackDemo() {
    var dialog by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReEndAlert(variant = ReEndAlertVariant.Info, title = "SYSTEM") { Text("Telemetry channel online.") }
        ReEndLoadingDots()
        ReEndButton(onClick = { dialog = true }, variant = ReEndButtonVariant.Secondary) { Text("OPEN DIALOG") }
    }
    if (dialog) {
        ReEndDialog(onDismissRequest = { dialog = false }, title = "CONFIRM", text = "Execute tactical action?") {
            ReEndButton(onClick = { dialog = false }) { Text("CONFIRM") }
        }
    }
}

@Composable
private fun NavigationDemo() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReEndTabs(initialIndex = 0) {
            ReEndTabsList {
                ReEndTabsTrigger { Text("OPS") }
                ReEndTabsTrigger { Text("LOGS") }
            }
            ReEndTabsContent { Text("Operations content") }
            ReEndTabsContent { Text("Log content") }
        }
        ReEndAccordion {
            ReEndAccordionItem {
                ReEndAccordionTrigger { Text("ACCORDION ITEM") }
                ReEndAccordionContent { Text("Expanded content") }
            }
        }
        ReEndStepper(steps = listOf(ReEndStep("SCAN"), ReEndStep("SYNC"), ReEndStep("READY")), currentStep = 1)
        ReEndBreadcrumb(items = listOf(ReEndBreadcrumbItem("OPS"), ReEndBreadcrumbItem("SESSION"), ReEndBreadcrumbItem("CHAT")))
    }
}

@Composable
private fun OverlayDemo() {
    var open by remember { mutableStateOf(false) }
    ReEndButton(onClick = { open = true }) { Text("OPEN COMMAND PALETTE") }
    ReEndCommandPalette(
        open = open,
        onOpenChange = { open = it },
        onSelect = { open = false },
        groups = listOf(
            ReEndCommandGroup(
                label = "ACTIONS",
                items = listOf(
                    ReEndCommandItem("open", "Open operation", onSelect = { open = false }),
                    ReEndCommandItem("sync", "Sync telemetry", onSelect = { open = false }),
                ),
            ),
        ),
    )
}

@Composable
private fun SignatureDemo() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReEndCoordinateTag(label = "LAT", value = "37.7749", unit = "N")
            ReEndTacticalBadge(variant = ReEndTacticalBadgeVariant.Success) { Text("ONLINE") }
        }
        ReEndStatusBar(value = 72, label = "CONTEXT", showValue = true)
        ReEndMissionCard(
            title = "Operation ReEnd",
            missionId = "OP-001",
            description = "Tactical interface migration",
            status = ReEndMissionStatus.Active,
            priority = ReEndMissionPriority.Critical,
            progress = 72,
            tags = listOf("BUILD", "UI"),
        )
        ReEndTacticalPanel(title = "SIGNAL", status = ReEndPanelStatus.Online) {
            ReEndHoloCard(title = "HARNESS NODE", subtitle = "OPENCODE // V2", value = "READY")
        }
        ReEndDataStream(modifier = Modifier.fillMaxWidth().height(110.dp), speed = 4)
    }
}

@Composable
private fun ContentDemo() {
    ReEndCodeBlock(
        code = "fun deploy(harness: Harness) {\n  harness.connect()\n  println(\"READY\")\n}",
        language = "kotlin",
        title = "Deploy.kt",
        showLineNumbers = true,
    )
}

@Composable
private fun GestureDemo() {
    com.selios.reend.components.gesture.ReEndCarousel(itemCount = 3, modifier = Modifier.fillMaxWidth().height(120.dp)) { index ->
        ReEndTacticalPanel(title = "SLIDE ${index + 1}", status = ReEndPanelStatus.Online) {
            Text("Swipe or use the arrows", color = ReEndTheme.colors.mutedForeground)
        }
    }
}

@Composable
private fun UtilityDemo() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReEndHighlightText(text = "ReEnd tactical search highlight", query = "tactical")
        ReEndSpoilerBlock(title = "CLASSIFIED") { Text("Hidden tactical content") }
        ReEndCopyClipboard(text = "opencode-mobile")
    }
}

@Composable
private fun PatternsDemo() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        com.selios.reend.patterns.ReEndFeatureCard(
            title = "FEATURE CARD",
            description = "Pattern-level tactical surface.",
            badge = "NEW",
        )
        com.selios.reend.patterns.ReEndSection(title = "SECTION", overline = "PATTERNS") {
            Text("Grouped pattern content", color = ReEndTheme.colors.mutedForeground)
        }
        com.selios.reend.patterns.ReEndFab(onClick = {}, label = "DEPLOY")
    }
}

@Composable
private fun ThemeDemo() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("ReEnd tokens", color = ReEndTheme.colors.foreground, style = androidx.compose.ui.text.TextStyle(fontFamily = Orbitron, fontSize = 18.sp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                ReEndTheme.colors.primary,
                ReEndTheme.colors.lime,
                ReEndTheme.colors.blue,
                ReEndTheme.colors.green,
                ReEndTheme.colors.destructive,
            ).forEach { color ->
                androidx.compose.foundation.layout.Box(
                    Modifier
                        .height(28.dp)
                        .fillMaxWidth(0.18f)
                        .background(color),
                )
            }
        }
        com.selios.reend.foundation.theme.ReEndTopographicBackground(
            modifier = Modifier.fillMaxWidth().height(120.dp),
            interactive = false,
        )
    }
}

@Composable
private fun GroupDemo(name: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "$name is part of this group; the preview shows the surrounding compound.",
            color = ReEndTheme.colors.mutedForeground,
            style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
        )
        ReEndButton(onClick = {}) { Text("INTERACTIVE GROUP DEMO") }
        ReEndProgress(value = 50, showLabel = true)
    }
}
