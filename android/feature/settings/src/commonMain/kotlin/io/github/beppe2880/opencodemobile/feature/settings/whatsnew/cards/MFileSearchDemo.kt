package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_files_folder
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_files_other
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_files_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FileSearchDemo(active: Boolean) {
    val term = "README"
    var query by remember { mutableStateOf("") }
    DemoLoop(active, finalFrame = { query = term }) {
        query = ""
        delay(700)
        for (letter in term) {
            query += letter
            delay(140)
        }
        delay(2200)
    }
    val colors = OcTheme.colors
    Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        OcSearchField(query, {}, stringResource(Res.string.tips_m_files_title))
        Text(stringResource(Res.string.tips_m_files_folder), color = colors.textAccent, style = MaterialTheme.typography.labelLarge)
        if (query.isEmpty()) Text("LICENSE", color = colors.textBase)
        Text("README.md", color = colors.textBase)
        if (query == term) {
            Text(stringResource(Res.string.tips_m_files_other), color = colors.textAccent, style = MaterialTheme.typography.labelLarge)
            Text("docs/README.md", color = colors.textBase)
            Text("app/README.md", color = colors.textBase)
        }
    }
}
