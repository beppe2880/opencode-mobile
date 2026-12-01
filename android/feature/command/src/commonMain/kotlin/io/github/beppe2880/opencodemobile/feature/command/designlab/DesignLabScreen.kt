package io.github.beppe2880.opencodemobile.feature.command.designlab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.content.ReEndCodeBlock
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.core.ReEndProgress
import com.selios.reend.components.core.ReEndProgressVariant
import com.selios.reend.components.signature.ReEndCoordinateTag
import com.selios.reend.components.signature.ReEndDataStream
import com.selios.reend.components.signature.ReEndHoloCard
import com.selios.reend.components.signature.ReEndMissionCard
import com.selios.reend.components.signature.ReEndMissionPriority
import com.selios.reend.components.signature.ReEndMissionStatus
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndRadarChart
import com.selios.reend.components.signature.ReEndRadarDataPoint
import com.selios.reend.components.signature.ReEndScanDivider
import com.selios.reend.components.signature.ReEndStatusBar
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.components.signature.ReEndTacticalBadgeVariant
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndTheme
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import io.github.beppe2880.opencodemobile.feature.command.CommandStrings
import org.jetbrains.compose.resources.stringResource

@Composable
fun DesignLabScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    var selected by remember { mutableStateOf<CatalogEntry?>(null) }
    TacticalBackdrop(modifier = modifier.fillMaxSize(), interactive = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = stringResource(CommandStrings.labOverline),
                        color = colors.primary,
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.18.sp,
                        ),
                    )
                    Text(
                        text = stringResource(CommandStrings.labTitle),
                        color = colors.foreground,
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = Orbitron,
                            fontWeight = FontWeight.Bold,
                            fontSize = 28.sp,
                        ),
                    )
                    Text(
                        text = stringResource(CommandStrings.labCount, ReEndCatalog.TOTAL),
                        color = colors.mutedForeground,
                        style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp),
                    )
                }
                ReEndButton(
                    onClick = { if (selected != null) selected = null else onBack() },
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Sm,
                ) {
                    Text(stringResource(CommandStrings.labBack), style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp))
                }
            }
            val current = selected
            if (current != null) {
                ComponentPreview(current)
            } else {
                ReEndScanDivider(label = stringResource(CommandStrings.labSignature))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReEndCoordinateTag(label = "LAT", value = "37.7749", unit = "N")
                    ReEndCoordinateTag(label = "LON", value = "122.4194", unit = "W")
                    ReEndTacticalBadge(variant = ReEndTacticalBadgeVariant.Success) { Text(stringResource(CommandStrings.labOnline)) }
                    ReEndTacticalBadge(variant = ReEndTacticalBadgeVariant.Warning) { Text(stringResource(CommandStrings.labCaution)) }
                }
                ReEndTacticalPanel(title = stringResource(CommandStrings.labSignaturePreview), status = ReEndPanelStatus.Online) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReEndStatusBar(value = 72, label = "CONTEXT", showValue = true)
                        ReEndProgress(value = 64, variant = ReEndProgressVariant.Default)
                        ReEndMissionCard(
                            title = stringResource(CommandStrings.labOperationTitle),
                            missionId = "OP-001",
                            description = stringResource(CommandStrings.labOperationDescription),
                            status = ReEndMissionStatus.Active,
                            priority = ReEndMissionPriority.Critical,
                            progress = 72,
                            tags = listOf("BUILD", "UI"),
                        )
                        ReEndHoloCard(
                            title = stringResource(CommandStrings.labHarnessNode),
                            subtitle = "OPENCODE // V2",
                            value = stringResource(CommandStrings.labReady),
                        )
                        ReEndRadarChart(
                            axes = listOf(
                                com.selios.reend.components.signature.ReEndRadarAxis("AGENTS"),
                                com.selios.reend.components.signature.ReEndRadarAxis("MODELS"),
                                com.selios.reend.components.signature.ReEndRadarAxis("MCP"),
                                com.selios.reend.components.signature.ReEndRadarAxis("JOBS"),
                            ),
                            data = listOf(
                                ReEndRadarDataPoint("AGENTS", 80f),
                                ReEndRadarDataPoint("MODELS", 65f),
                                ReEndRadarDataPoint("MCP", 40f),
                                ReEndRadarDataPoint("JOBS", 55f),
                            ),
                            size = 220.dp,
                        )
                        ReEndDataStream(modifier = Modifier.fillMaxWidth().height(110.dp), speed = 4)
                    }
                }
                ReEndScanDivider(label = stringResource(CommandStrings.labContent))
                ReEndTacticalPanel(title = stringResource(CommandStrings.labCodeTerminal), status = ReEndPanelStatus.Online) {
                    ReEndCodeBlock(
                        code = "fun deploy(harness: Harness) {\n  harness.connect()\n  println(\"READY\")\n}",
                        language = "kotlin",
                        title = "Deploy.kt",
                        showLineNumbers = true,
                    )
                }
                ReEndScanDivider(label = stringResource(CommandStrings.labCatalog))
                ReEndCatalog.entries.groupBy { it.group }.forEach { (group, entries) ->
                    ReEndTacticalPanel(title = group.uppercase(), status = ReEndPanelStatus.Online) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            entries.forEach { entry ->
                                Text(
                                    text = entry.name,
                                    color = colors.mutedForeground,
                                    style = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
                                    modifier = Modifier
                                        .background(colors.surface2)
                                        .clickable { selected = entry }
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
