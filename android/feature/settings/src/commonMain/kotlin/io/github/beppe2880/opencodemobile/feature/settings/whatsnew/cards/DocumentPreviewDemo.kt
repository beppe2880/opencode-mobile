package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.InsertDriveFile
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import kotlinx.coroutines.delay

private enum class DocumentStage { Table, Text, Archive }

private val sales = listOf(listOf("month", "orders", "total"), listOf("Oct", "412", "8,240"), listOf("Nov", "538", "11,020"), listOf("Dec", "701", "15,360"))
private val archived = listOf("report.docx" to "48 KB", "sales.csv" to "2 KB", "demo.mp4" to "24 MB")

/** A CSV file as a table and as its text, then the files of a ZIP archive. */
@Composable
internal fun DocumentPreviewDemo(active: Boolean) {
    var stage by remember { mutableStateOf(DocumentStage.Table) }
    DemoLoop(active, finalFrame = { stage = DocumentStage.Table }) {
        stage = DocumentStage.Table
        delay(2200)
        stage = DocumentStage.Text
        delay(1800)
        stage = DocumentStage.Archive
        delay(2400)
    }
    AnimatedContent(stage, transitionSpec = { fadeIn() togetherWith fadeOut() }) { shown ->
        Column(Modifier.fillMaxSize().background(OcTheme.colors.bgBase)) {
            DemoTopBar(if (shown == DocumentStage.Archive) "december.zip" else "sales.csv")
            when (shown) {
                DocumentStage.Table -> SalesTable()
                DocumentStage.Text -> Text(
                    sales.joinToString("\n") { row -> row.joinToString(",") { if (',' in it) "\"$it\"" else it } },
                    Modifier.padding(OcSpacing.lg),
                    style = OcTheme.code.code,
                    color = OcTheme.colors.textBase,
                )
                DocumentStage.Archive -> archived.forEach { (name, size) -> ArchivedFile(name, size) }
            }
        }
    }
}

@Composable
private fun SalesTable() {
    val c = OcTheme.colors
    sales.forEachIndexed { index, cells ->
        Row(Modifier.fillMaxWidth().background(if (index == 0) c.layer02 else c.bgBase).padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)) {
            cells.forEach { cell ->
                Text(
                    cell,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (index == 0) FontWeight.SemiBold else null,
                    color = c.textBase,
                )
            }
        }
        OcDivider()
    }
}

@Composable
private fun ArchivedFile(name: String, size: String) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Icon(Icons.Outlined.InsertDriveFile, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f)) { Text(name, style = MaterialTheme.typography.bodyMedium, color = c.textBase) }
        Text(size, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
    }
}
