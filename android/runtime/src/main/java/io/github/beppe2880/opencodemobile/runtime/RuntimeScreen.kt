package io.github.beppe2880.opencodemobile.runtime

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcContentWidth
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcLogo
import io.github.beppe2880.opencodemobile.core.ui.components.OcPulsingDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme

data class RuntimeScreenState(
    val status: RuntimeStatus = RuntimeStatus.Stopped,
    val engine: RuntimeEngine = RuntimeEngine.NATIVE,
    val phase: DebianPhase = DebianPhase.Idle,
    val nativeBundled: Boolean = true,
    val debianUsable: Boolean = false,
    /** Why Debian cannot be chosen, or null. */
    @StringRes val debianNote: Int? = null,
    val debianBytes: Long = 0,
    val claude: ClaudeAgentState = ClaudeAgentState.Missing,
    val claudeCopied: Boolean = false,
    val claudeSkipped: Boolean = false,
    val clientInstalled: Boolean = true,
    /** The Debian files are unpacked and match the add-on. */
    val debianInstalled: Boolean = false,
    val nativeChosen: Boolean = false,
) {
    /** The guided setup: Debian first, then Claude Agent unless the user passes. Never against a choice of the native engine. */
    val setup: Boolean
        get() = !nativeChosen && status != RuntimeStatus.Unavailable &&
            (!debianInstalled || (claude != ClaudeAgentState.Installed && !claudeSkipped))
}

class RuntimeActions(
    val start: () -> Unit = {},
    val stop: () -> Unit = {},
    val openClient: () -> Unit = {},
    val selectEngine: (RuntimeEngine) -> Unit = {},
    val removeDebian: () -> Unit = {},
    val downloadDebian: () -> Unit = {},
    val installDebian: () -> Unit = {},
    val skipClaude: () -> Unit = {},
    val installClaude: () -> Unit = {},
    val cancelClaude: () -> Unit = {},
    val removeClaude: () -> Unit = {},
    val copyLogin: () -> Unit = {},
)

@Composable
fun RuntimeScreen(state: RuntimeScreenState, actions: RuntimeActions) {
    Column(
        Modifier
            .fillMaxSize()
            .background(OcTheme.colors.bgBase)
            .exposeTestTags()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        OcContentWidth {
            Column(Modifier.padding(OcSpacing.gutter), verticalArrangement = Arrangement.spacedBy(OcSpacing.lg)) {
                Header()
                if (state.setup) SetupCard(state, actions)
                StatusCard(state, actions)
                EngineCard(state, actions)
                if (!state.setup) ClaudeCard(state, actions)
                NotesCard()
            }
        }
    }
}

@Composable
private fun Header() {
    Row(
        Modifier.padding(vertical = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        OcLogo(size = 44.dp)
        Column {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = OcTheme.colors.textBase,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.runtime_subtitle), style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textMuted)
        }
    }
}

/** What to do first, one step at a time: Debian, then Claude Agent as an option. */
@Composable
private fun SetupCard(state: RuntimeScreenState, actions: RuntimeActions) {
    OcCard(Modifier.fillMaxWidth().testTag("runtime_setup"), borderColor = OcTheme.colors.bgAccent) {
        Column(Modifier.padding(OcSpacing.lg).animateContentSize(), verticalArrangement = Arrangement.spacedBy(OcSpacing.lg)) {
            CardTitle(stringResource(R.string.runtime_setup_title))
            SetupStep(
                number = 1,
                title = stringResource(if (state.debianInstalled) R.string.runtime_setup_debian_done else R.string.runtime_setup_debian),
                done = state.debianInstalled,
                active = !state.debianInstalled,
            ) {
                val installing = state.engine == RuntimeEngine.DEBIAN && state.status == RuntimeStatus.Starting
                val subtitle = when {
                    state.debianInstalled -> null
                    state.debianUsable -> R.string.runtime_setup_debian_sub
                    state.debianNote == R.string.runtime_debian_not_installed -> R.string.runtime_setup_debian_get
                    else -> state.debianNote
                }
                subtitle?.let { StepText(stringResource(it)) }
                Preparation(state.phase)
                if (state.debianInstalled || installing) return@SetupStep
                if (state.debianUsable) {
                    OcButton(
                        stringResource(R.string.runtime_setup_debian),
                        actions.installDebian,
                        Modifier.fillMaxWidth().testTag("runtime_setup_debian"),
                        leadingIcon = Icons.Outlined.Download,
                    )
                } else {
                    OcButton(
                        stringResource(R.string.runtime_setup_download),
                        actions.downloadDebian,
                        Modifier.fillMaxWidth().testTag("runtime_setup_download"),
                        leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                    )
                }
            }
            SetupStep(
                number = 2,
                title = stringResource(R.string.runtime_setup_claude),
                done = false,
                active = state.debianInstalled,
                badge = { OcBadge(stringResource(R.string.runtime_optional), OcTheme.colors.info) },
            ) {
                if (state.debianInstalled) {
                    ClaudeInstall(state, actions, onSkip = actions.skipClaude)
                } else {
                    StepText(stringResource(R.string.runtime_setup_claude_wait))
                }
            }
        }
    }
}

@Composable
private fun StepText(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = OcTheme.colors.textMuted)

@Composable
private fun SetupStep(
    number: Int,
    title: String,
    done: Boolean,
    active: Boolean,
    badge: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = OcTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
        if (done) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = c.success.fg, modifier = Modifier.size(26.dp))
        } else {
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(if (active) c.bgAccent else c.layer03),
                contentAlignment = Alignment.Center,
            ) {
                Text("$number", style = MaterialTheme.typography.labelMedium, color = if (active) c.onAccent else c.textMuted)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Row(
                Modifier.heightIn(min = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = if (active || done) c.textBase else c.textMuted,
                    modifier = Modifier.weight(1f),
                )
                badge()
            }
            content()
        }
    }
}

@Composable
private fun StatusCard(state: RuntimeScreenState, actions: RuntimeActions) {
    val c = OcTheme.colors
    val status = state.status
    // During the setup its next step is the main action.
    val mainAction = if (state.setup) OcButtonVariant.Secondary else OcButtonVariant.Primary
    val busy = status == RuntimeStatus.Starting || status == RuntimeStatus.Stopping
    val dot = when (status) {
        is RuntimeStatus.Running -> c.success.fg
        RuntimeStatus.Starting, RuntimeStatus.Stopping -> c.warning.fg
        RuntimeStatus.Error -> c.danger.fg
        RuntimeStatus.Stopped, RuntimeStatus.Unavailable -> c.textFaint
    }
    OcCard(Modifier.fillMaxWidth(), color = c.layer01) {
        Column(Modifier.padding(OcSpacing.lg).animateContentSize(), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
            Row(
                Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
            ) {
                OcPulsingDot(dot, size = 12.dp, pulsing = busy)
                Column(Modifier.weight(1f)) {
                    Text(
                        if (status is RuntimeStatus.Running) stringResource(R.string.runtime_state_running_short) else statusText(LocalContext.current, status),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.textBase,
                        modifier = Modifier.testTag("runtime_state"),
                    )
                    when (status) {
                        is RuntimeStatus.Running -> stringResource(R.string.runtime_running_detail, status.port)
                        RuntimeStatus.Stopped -> stringResource(R.string.runtime_stopped_detail)
                        else -> null
                    }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.textMuted) }
                }
            }
            if (!state.setup) Preparation(state.phase)
            when (status) {
                is RuntimeStatus.Running -> {
                    if (state.clientInstalled) {
                        OcButton(
                            stringResource(R.string.runtime_open_client),
                            actions.openClient,
                            Modifier.fillMaxWidth().testTag("runtime_open_client"),
                            variant = mainAction,
                            leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                        )
                    }
                    StopButton(actions)
                }
                RuntimeStatus.Starting -> StopButton(actions)
                RuntimeStatus.Stopped, RuntimeStatus.Error -> OcButton(
                    stringResource(R.string.runtime_start),
                    actions.start,
                    Modifier.fillMaxWidth().testTag("runtime_start"),
                    variant = mainAction,
                    leadingIcon = Icons.Outlined.PlayArrow,
                )
                RuntimeStatus.Stopping, RuntimeStatus.Unavailable -> Unit
            }
        }
    }
}

@Composable
private fun StopButton(actions: RuntimeActions) = OcButton(
    stringResource(R.string.runtime_stop),
    actions.stop,
    Modifier.fillMaxWidth().testTag("runtime_stop"),
    variant = OcButtonVariant.Secondary,
    leadingIcon = Icons.Outlined.Stop,
)

/** The first start of Debian, or why it could not start. */
@Composable
private fun Preparation(phase: DebianPhase) {
    val c = OcTheme.colors
    val text = when (phase) {
        DebianPhase.Idle -> return
        is DebianPhase.Copying -> phase.percent?.let { stringResource(R.string.runtime_debian_copying, it) }
            ?: stringResource(R.string.runtime_debian_copying_unknown)
        DebianPhase.Extracting -> stringResource(R.string.runtime_debian_extracting)
        DebianPhase.Unavailable -> stringResource(R.string.runtime_debian_unavailable)
        DebianPhase.NoSpace -> stringResource(R.string.runtime_debian_no_space)
        DebianPhase.Damaged -> stringResource(R.string.runtime_debian_damaged)
    }
    val working = phase is DebianPhase.Copying || phase == DebianPhase.Extracting
    Column(Modifier.testTag("runtime_detail"), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        if (working) Progress((phase as? DebianPhase.Copying)?.percent?.div(100f))
        Text(text, style = MaterialTheme.typography.bodySmall, color = if (working) c.textMuted else c.danger.fg)
    }
}

@Composable
private fun Progress(fraction: Float?) {
    val c = OcTheme.colors
    val modifier = Modifier.fillMaxWidth()
    if (fraction == null) {
        LinearProgressIndicator(modifier, color = c.bgAccent, trackColor = c.layer03)
    } else {
        LinearProgressIndicator(progress = { fraction }, modifier = modifier, color = c.bgAccent, trackColor = c.layer03)
    }
}

@Composable
private fun CardTitle(text: String, badge: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        Text(
            text,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = OcTheme.colors.textBase,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        badge()
    }
}

@Composable
private fun EngineCard(state: RuntimeScreenState, actions: RuntimeActions) {
    val c = OcTheme.colors
    val context = LocalContext.current
    OcCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(OcSpacing.lg), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
            CardTitle(stringResource(R.string.runtime_engine_title))
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                EngineOption(
                    title = stringResource(R.string.runtime_engine_debian),
                    subtitle = stringResource(state.debianNote ?: R.string.runtime_engine_debian_sub),
                    selected = state.engine == RuntimeEngine.DEBIAN,
                    enabled = state.debianUsable,
                    recommended = true,
                    tag = "runtime_engine_debian",
                    onSelect = { actions.selectEngine(RuntimeEngine.DEBIAN) },
                )
                EngineOption(
                    title = stringResource(R.string.runtime_engine_native),
                    subtitle = stringResource(R.string.runtime_engine_native_sub),
                    selected = state.engine == RuntimeEngine.NATIVE,
                    enabled = state.nativeBundled,
                    recommended = false,
                    tag = "runtime_engine_native",
                    onSelect = { actions.selectEngine(RuntimeEngine.NATIVE) },
                )
            }
            Text(stringResource(R.string.runtime_engine_switch_note), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            if (state.debianBytes > 0) {
                OcDivider()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                    Text(
                        stringResource(R.string.runtime_debian_usage, Formatter.formatShortFileSize(context, state.debianBytes)),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                        modifier = Modifier.weight(1f).testTag("runtime_debian_usage"),
                    )
                    OcButton(
                        stringResource(R.string.runtime_debian_remove),
                        actions.removeDebian,
                        Modifier.testTag("runtime_debian_remove"),
                        variant = OcButtonVariant.Secondary,
                        // The files stay while Debian may be using them.
                        enabled = state.status == RuntimeStatus.Stopped || state.status == RuntimeStatus.Error || state.engine != RuntimeEngine.DEBIAN,
                        compact = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun EngineOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    recommended: Boolean,
    tag: String,
    onSelect: () -> Unit,
) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.lg)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) c.layer02 else c.bgBase)
            .border(1.dp, if (selected) c.bgAccent else c.borderBase, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .testTag(tag)
            .padding(OcSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(selectedColor = c.bgAccent, unselectedColor = c.iconMuted),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OcSpacing.xxs)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = if (enabled) c.textBase else c.textFaint)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        if (recommended) OcBadge(stringResource(R.string.runtime_recommended), c.success)
    }
}

@Composable
private fun ClaudeCard(state: RuntimeScreenState, actions: RuntimeActions) {
    val c = OcTheme.colors
    val claude = state.claude
    OcCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(OcSpacing.lg).animateContentSize().testTag("runtime_claude"),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            CardTitle(stringResource(R.string.runtime_claude_title)) {
                if (claude == ClaudeAgentState.Installed) {
                    OcBadge(stringResource(R.string.runtime_installed), c.success)
                } else {
                    OcBadge(stringResource(R.string.runtime_optional), c.info)
                }
            }
            if (claude == ClaudeAgentState.Installed) ClaudeInstalled(state, actions) else ClaudeInstall(state, actions)
        }
    }
}

/** Offers the download and follows it; [onSkip] lets the guided setup end without it. */
@Composable
private fun ColumnScope.ClaudeInstall(state: RuntimeScreenState, actions: RuntimeActions, onSkip: (() -> Unit)? = null) {
    val c = OcTheme.colors
    when (val claude = state.claude) {
        ClaudeAgentState.Missing, ClaudeAgentState.Failed, ClaudeAgentState.NoSpace -> {
            Text(stringResource(R.string.runtime_claude_missing), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            if (claude != ClaudeAgentState.Missing) {
                Text(
                    stringResource(if (claude == ClaudeAgentState.Failed) R.string.runtime_claude_failed else R.string.runtime_claude_no_space),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.danger.fg,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("runtime_claude_error"),
                )
            }
            OcButton(
                stringResource(R.string.runtime_claude_install),
                actions.installClaude,
                Modifier.fillMaxWidth().testTag("runtime_claude_install"),
                variant = if (onSkip != null) OcButtonVariant.Primary else OcButtonVariant.Secondary,
                // Claude Code is a glibc program: it runs only in Debian.
                enabled = state.engine == RuntimeEngine.DEBIAN,
                leadingIcon = Icons.Outlined.Download,
            )
            if (onSkip != null) {
                OcButton(
                    stringResource(R.string.runtime_setup_skip),
                    onSkip,
                    Modifier.fillMaxWidth().testTag("runtime_setup_skip"),
                    variant = OcButtonVariant.Ghost,
                )
            }
        }
        is ClaudeAgentState.Downloading -> ClaudeProgress(claude, actions)
        ClaudeAgentState.Installing -> {
            Progress(null)
            ClaudeStep(stringResource(R.string.runtime_claude_finishing))
        }
        ClaudeAgentState.Installed -> Unit
    }
}

@Composable
private fun ClaudeStep(text: String) = Row(
    Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("runtime_claude_progress"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
) {
    OcSpinner()
    Text(text, style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textBase)
}

@Composable
private fun ClaudeProgress(state: ClaudeAgentState.Downloading, actions: RuntimeActions) {
    val context = LocalContext.current
    Progress(if (state.total > 0) state.received.toFloat() / state.total else null)
    ClaudeStep(stringResource(if (state.total > 0) R.string.runtime_claude_downloading else R.string.runtime_claude_connecting))
    if (state.total > 0) {
        val amount = { bytes: Long -> Formatter.formatShortFileSize(context, bytes) }
        Text(
            stringResource(R.string.runtime_claude_amount, amount(state.received), amount(state.total), (state.received * 100 / state.total).toInt()),
            style = MaterialTheme.typography.titleMedium,
            color = OcTheme.colors.textBase,
            modifier = Modifier.testTag("runtime_claude_amount"),
        )
    }
    Text(stringResource(R.string.runtime_claude_keep_open), style = MaterialTheme.typography.bodySmall, color = OcTheme.colors.textMuted)
    OcButton(
        stringResource(android.R.string.cancel),
        actions.cancelClaude,
        Modifier.fillMaxWidth().testTag("runtime_claude_cancel"),
        variant = OcButtonVariant.Secondary,
    )
}

@Composable
private fun ClaudeInstalled(state: RuntimeScreenState, actions: RuntimeActions) {
    val c = OcTheme.colors
    if (state.status == RuntimeStatus.Starting) {
        ClaudeStep(stringResource(R.string.runtime_claude_restarting))
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = c.success.fg, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.runtime_claude_ready), style = MaterialTheme.typography.bodyMedium, color = c.textBase)
    }
    NumberedStep(1, stringResource(R.string.runtime_claude_step_login))
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OcRadius.md))
            .background(c.layer02)
            .padding(start = OcSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(CLAUDE_LOGIN, style = OcTheme.mono.code, color = c.textBase, modifier = Modifier.weight(1f))
        OcButton(
            stringResource(if (state.claudeCopied) R.string.runtime_copied else R.string.runtime_copy),
            actions.copyLogin,
            Modifier.testTag("runtime_claude_copy"),
            variant = OcButtonVariant.Ghost,
            leadingIcon = Icons.Outlined.ContentCopy,
            compact = true,
        )
    }
    NumberedStep(2, stringResource(R.string.runtime_claude_step_connect))
    OcButton(
        stringResource(R.string.runtime_claude_remove),
        actions.removeClaude,
        Modifier.testTag("runtime_claude_remove"),
        variant = OcButtonVariant.Secondary,
        compact = true,
    )
}

@Composable
private fun NumberedStep(number: Int, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
    Text("$number.", style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textFaint)
    Text(text, style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textMuted)
}

@Composable
private fun NotesCard() {
    val c = OcTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    OcCard(Modifier.fillMaxWidth()) {
        Column(Modifier.animateContentSize()) {
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }.testTag("runtime_notes").padding(OcSpacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.runtime_notes_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textBase,
                    modifier = Modifier.weight(1f),
                )
                Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = c.iconMuted)
            }
            // What can be lost is always visible.
            Column(
                Modifier.padding(start = OcSpacing.lg, end = OcSpacing.lg, bottom = OcSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
            ) {
                val notes = listOf(R.string.runtime_data_note) +
                    if (open) listOf(R.string.runtime_limits_note, R.string.runtime_debian_dns_note, R.string.runtime_intro) else emptyList()
                notes.forEach { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = c.textMuted) }
            }
        }
    }
}

const val CLAUDE_LOGIN = "claude auth login"

@PreviewLightDark
@Composable
private fun RuntimeScreenPreview() {
    OcTheme {
        RuntimeScreen(
            RuntimeScreenState(
                status = RuntimeStatus.Running(41_873, ""),
                engine = RuntimeEngine.DEBIAN,
                debianUsable = true,
                debianBytes = 463_000_000,
                claude = ClaudeAgentState.Downloading(62_000_000, 120_000_000),
            ),
            RuntimeActions(),
        )
    }
}
