package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.content.ReEndCodeBlock
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.data.ReEndList
import com.selios.reend.components.data.ReEndListItem
import com.selios.reend.components.field.ReEndPageHeader
import com.selios.reend.components.field.ReEndWorkBoard
import com.selios.reend.components.inputs.ReEndInput
import com.selios.reend.components.signature.ReEndPanelStatus
import com.selios.reend.components.signature.ReEndTacticalBadge
import com.selios.reend.components.signature.ReEndTacticalBadgeVariant
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.components.signature.ReEndWarningBanner
import com.selios.reend.components.signature.ReEndWarningLevel
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import io.github.beppe2880.opencodemobile.core.domain.WebSearchResults
import io.github.beppe2880.opencodemobile.core.ui.components.TacticalBackdrop
import org.jetbrains.compose.resources.stringResource

/**
 * Studio — console subpage: merged header with the real model, underline tabs, the
 * parameters board (form ledger) and 3:2 boards for providers/results and voice.
 */
@Composable
fun StudioScreen(
    state: StudioState,
    onEvent: (StudioEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    TacticalBackdrop(
        modifier = modifier.fillMaxSize(),
        interactive = true,
        neural = state.busy,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()),
        ) {
            ReEndPageHeader(
                eyebrow = stringResource(CommandStrings.studioEyebrow),
                title = stringResource(CommandStrings.studioTitle),
                fields = listOf(
                    state.model.ifBlank { "—" },
                    state.tab.name.uppercase(),
                ),
                back = { onEvent(StudioEvent.Back) },
                backTestTag = "studio_back",
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PowerIn(0) { StudioTabs(state, onEvent) }
                state.error?.let {
                    ReEndWarningBanner(level = ReEndWarningLevel.Alert) { Text(it.resolve()) }
                }
                PowerIn(1) { ModelAndPrompt(state, onEvent, showAspect = state.tab == StudioTab.Image || state.tab == StudioTab.Video) }
                PowerIn(2) {
                    when (state.tab) {
                        StudioTab.Text -> TextTab(state, onEvent)
                        StudioTab.Image -> ImageTab(state, onEvent)
                        StudioTab.Video -> VideoTab(state, onEvent)
                        StudioTab.Search -> SearchTab(state, onEvent)
                        StudioTab.Voice -> VoiceTab(state, onEvent)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun StudioTabs(state: StudioState, onEvent: (StudioEvent) -> Unit) {
    CommandUnderlineTabs(
        options = StudioTab.entries.map { tab -> CommandTabOption(tab.name.lowercase(), tab.name.uppercase()) },
        selectedId = state.tab.name.lowercase(),
        onSelect = { option ->
            StudioTab.entries.firstOrNull { it.name.lowercase() == option.id }?.let { onEvent(StudioEvent.SelectTab(it)) }
        },
        tagPrefix = "studio",
    )
}

@Composable
private fun ModelAndPrompt(state: StudioState, onEvent: (StudioEvent) -> Unit, showAspect: Boolean) {
    ReEndTacticalPanel(title = "PARAMETERS", status = ReEndPanelStatus.Online) {
        CommandFormLedger(
            rows = buildList {
                add(
                    CommandFormRow(stringResource(CommandStrings.fieldModel)) {
                        ReEndInput(
                            value = state.model,
                            onValueChange = { onEvent(StudioEvent.ModelChanged(it)) },
                            placeholder = stringResource(CommandStrings.fieldModel),
                        )
                    },
                )
                add(
                    CommandFormRow(stringResource(CommandStrings.fieldPrompt)) {
                        ReEndInput(
                            value = state.prompt,
                            onValueChange = { onEvent(StudioEvent.PromptChanged(it)) },
                            placeholder = stringResource(CommandStrings.fieldPrompt),
                        )
                    },
                )
                if (showAspect) {
                    add(
                        CommandFormRow(stringResource(CommandStrings.fieldAspect)) {
                            ReEndInput(
                                value = state.aspect,
                                onValueChange = { onEvent(StudioEvent.AspectChanged(it)) },
                                placeholder = "16:9",
                            )
                        },
                    )
                }
            },
        )
    }
}

@Composable
private fun TextTab(state: StudioState, onEvent: (StudioEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ButtonBusy(busy = state.busy) {
            ReEndButton(
                onClick = { onEvent(StudioEvent.GenerateText) },
                size = ReEndButtonSize.Sm,
                loading = state.busy,
                modifier = Modifier.testTag("studio_generate_text"),
            ) { Text("GENERATE TEXT") }
        }
        if (state.textResult.isNotBlank()) {
            ReEndTacticalPanel(title = "RESPONSE", status = ReEndPanelStatus.Online) {
                ReEndCodeBlock(
                    code = state.textResult,
                    language = "markdown",
                    title = "response.md",
                    showLineNumbers = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ImageTab(state: StudioState, onEvent: (StudioEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ButtonBusy(busy = state.busy) {
            ReEndButton(
                onClick = { onEvent(StudioEvent.GenerateImage) },
                size = ReEndButtonSize.Sm,
                loading = state.busy,
                modifier = Modifier.testTag("studio_generate_image"),
            ) { Text("GENERATE IMAGE") }
        }
        state.images?.let { images ->
            ReEndTacticalPanel(title = "IMAGES / ${images.files.size}", status = ReEndPanelStatus.Online) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    images.cost?.let { Text("cost $it", color = ReEndTheme.colors.mutedForeground) }
                    images.files.forEach { file ->
                        Text(
                            text = "${file.id} · ${file.mime.orEmpty()}",
                            color = ReEndTheme.colors.foreground,
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                        )
                        Text(
                            text = file.path.take(120),
                            color = ReEndTheme.colors.mutedForeground,
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoTab(state: StudioState, onEvent: (StudioEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ButtonBusy(busy = state.busy) {
                ReEndButton(
                    onClick = { onEvent(StudioEvent.GenerateVideo) },
                    size = ReEndButtonSize.Sm,
                    loading = state.busy,
                    modifier = Modifier.testTag("studio_generate_video"),
                ) { Text("GENERATE VIDEO") }
            }
            ReEndButton(
                onClick = { onEvent(StudioEvent.RefreshVideo) },
                variant = ReEndButtonVariant.Secondary,
                size = ReEndButtonSize.Sm,
                enabled = state.video != null && !state.busy,
            ) { Text("REFRESH") }
        }
        state.video?.let { job ->
            ReEndTacticalPanel(title = "VIDEO JOB", status = ReEndPanelStatus.Scanning) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = job.id,
                        color = ReEndTheme.colors.foreground,
                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                    )
                    ReEndTacticalBadge(
                        variant = if (job.status == "error") ReEndTacticalBadgeVariant.Warning else ReEndTacticalBadgeVariant.Info,
                    ) { Text(job.status.uppercase()) }
                    job.path?.let {
                        Text(it, color = ReEndTheme.colors.mutedForeground, style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTab(state: StudioState, onEvent: (StudioEvent) -> Unit) {
    val results = state.searchResults
    if (results == null) {
        SearchProvidersBoard(state, onEvent)
    } else {
        ReEndWorkBoard(
            primary = { SearchProvidersBoard(state, onEvent) },
            secondary = { SearchResultsBoard(results) },
        )
    }
}

@Composable
private fun SearchProvidersBoard(state: StudioState, onEvent: (StudioEvent) -> Unit) {
    ReEndTacticalPanel(title = "PROVIDERS", status = ReEndPanelStatus.Online, modifier = Modifier.testTag("studio_providers_list")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.searchProviders.isEmpty()) {
                Text("No web search providers.", color = ReEndTheme.colors.mutedForeground)
            }
            state.searchProviders.chunked(3).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { provider ->
                        ReEndButton(
                            onClick = { onEvent(StudioEvent.SelectProvider(provider.id)) },
                            variant = if (state.searchProviderId == provider.id) ReEndButtonVariant.Primary else ReEndButtonVariant.Secondary,
                            size = ReEndButtonSize.Sm,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = provider.name.uppercase(),
                                color = if (state.searchProviderId == provider.id) {
                                    ReEndTheme.colors.background
                                } else {
                                    ReEndTheme.colors.foreground
                                },
                                style = sairaTabStyle(),
                            )
                        }
                    }
                }
            }
            CommandFormLedger(
                rows = listOf(
                    CommandFormRow(stringResource(CommandStrings.fieldQuery)) {
                        ReEndInput(
                            value = state.searchQuery,
                            onValueChange = { onEvent(StudioEvent.SearchQueryChanged(it)) },
                            placeholder = stringResource(CommandStrings.fieldQuery),
                        )
                    },
                ),
            )
            ButtonBusy(busy = state.busy) {
                ReEndButton(
                    onClick = { onEvent(StudioEvent.RunSearch) },
                    size = ReEndButtonSize.Sm,
                    loading = state.busy,
                    modifier = Modifier.testTag("studio_search"),
                ) { Text("SEARCH") }
            }
        }
    }
}

@Composable
private fun SearchResultsBoard(results: WebSearchResults) {
    ReEndTacticalPanel(title = "RESULTS / ${results.hits.size}", status = ReEndPanelStatus.Online) {
        ReEndList(count = results.hits.size) {
            results.hits.forEach { hit ->
                ReEndListItem {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = hit.title.orEmpty().ifBlank { hit.url.orEmpty() },
                            color = ReEndTheme.colors.textPrimary,
                            style = TextStyle(fontFamily = saira(700), fontWeight = FontWeight.Bold, fontSize = 12.sp),
                        )
                        hit.url?.let {
                            Text(it, color = ReEndTheme.colors.primary, style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp))
                        }
                        hit.snippet?.let {
                            Text(
                                text = it.take(180),
                                color = ReEndTheme.colors.mutedForeground,
                                style = TextStyle(fontSize = 10.sp, lineHeight = 10.sp * 1.5f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceTab(state: StudioState, onEvent: (StudioEvent) -> Unit) {
    val transport = state.voiceSession
    if (transport == null) {
        VoiceEnginesBoard(state, onEvent)
    } else {
        ReEndWorkBoard(
            primary = { VoiceEnginesBoard(state, onEvent) },
            secondary = { VoiceTransportBoard(transport) },
        )
    }
}

@Composable
private fun VoiceEnginesBoard(state: StudioState, onEvent: (StudioEvent) -> Unit) {
    ReEndTacticalPanel(
        title = "VOICE ENGINES / ${state.voiceEngines.size}",
        status = ReEndPanelStatus.Online,
        modifier = Modifier.testTag("studio_voice_list"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (state.voiceEngines.isEmpty()) {
                Text("No server voice engines.", color = ReEndTheme.colors.mutedForeground)
            }
            state.voiceEngines.forEach { engine ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = engine.name.uppercase(),
                            color = ReEndTheme.colors.textPrimary,
                            style = TextStyle(fontFamily = saira(700), fontWeight = FontWeight.Bold, fontSize = 12.sp),
                        )
                        Text(
                            text = "${engine.provider} · ${engine.model} · ${engine.transports.joinToString("/")}",
                            color = ReEndTheme.colors.mutedForeground,
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp),
                        )
                    }
                    if (!engine.available) {
                        ReEndTacticalBadge(variant = ReEndTacticalBadgeVariant.Warning) { Text("UNAVAILABLE") }
                    } else {
                        ReEndButton(
                            onClick = { onEvent(StudioEvent.SelectVoice(engine.model)) },
                            variant = if (state.selectedVoice == engine.model) ReEndButtonVariant.Primary else ReEndButtonVariant.Secondary,
                            size = ReEndButtonSize.Sm,
                        ) { Text(if (state.selectedVoice == engine.model) "SELECTED" else "SELECT") }
                    }
                }
            }
            ReEndButton(
                onClick = { onEvent(StudioEvent.StartVoice) },
                size = ReEndButtonSize.Sm,
                enabled = state.selectedVoice != null && !state.busy,
                modifier = Modifier.testTag("studio_open_session"),
            ) { Text("OPEN SESSION") }
        }
    }
}

@Composable
private fun VoiceTransportBoard(descriptor: String) {
    ReEndTacticalPanel(title = "TRANSPORT", status = ReEndPanelStatus.Online) {
        ReEndCodeBlock(
            code = descriptor,
            language = "json",
            title = "transport.json",
            showLineNumbers = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
