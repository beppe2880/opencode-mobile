package io.github.beppe2880.opencodemobile.feature.connect

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.field.ReEndEyebrow
import com.selios.reend.components.field.ReEndFieldRow
import com.selios.reend.components.field.ReEndNotice
import com.selios.reend.components.field.ReEndRecordRow
import com.selios.reend.components.field.ReEndTicker
import com.selios.reend.components.field.ReEndTickerItem
import com.selios.reend.components.field.ReEndTriStrip
import com.selios.reend.components.signature.ReEndTacticalPanel
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndFieldMotion
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.ReEndTopographicBackground
import com.selios.reend.foundation.theme.reEndHatch
import com.selios.reend.foundation.theme.saira
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcLogo
import io.github.beppe2880.opencodemobile.core.ui.components.OcPasswordField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegmentedControl
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextField
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_error_pairing
import io.github.beppe2880.opencodemobile.core.ui.sample.SampleData
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.connect.resources.Res
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_active
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_add_title
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_code_label
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_discover_again
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_discovered_hint
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_discovered_title
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_discovering
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_hint_body
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_hint_command
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_hint_title
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_manual
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_method_code
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_method_password
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_password_label
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_paste
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_probe_needs_pairing
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_probe_ok
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_saved_servers
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_scan
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_submit
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_subtitle
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_test
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_title
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_try_demo
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_try_demo_hint
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_url_label
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_url_placeholder
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_warning_public_http
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** Width from which the page breaks into the two-column showcase. */
private val ShowcaseBreakpoint = 900.dp

private val FrameShape = CutCornerShape(topStart = 52.dp, bottomEnd = 52.dp)

@Composable
fun ConnectScreen(
    state: ConnectState,
    onEvent: (ConnectEvent) -> Unit,
    onPaste: () -> Unit,
    modifier: Modifier = Modifier,
    showBack: Boolean = false,
    onBack: () -> Unit = {},
    onTryDemo: (() -> Unit)? = null,
    banner: @Composable () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    secretFocusRequester: FocusRequester = remember { FocusRequester() },
) {
    val urlFocusRequester = remember { FocusRequester() }
    val manualBoard = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    Scaffold(
        modifier = modifier,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars).imePadding()) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .windowInsetsPadding(WindowInsets.statusBars),
            contentAlignment = Alignment.TopCenter,
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= ShowcaseBreakpoint
                val fields = connectFields(state.url)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 1200.dp)
                        .align(Alignment.TopCenter)
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = OcSpacing.xl, vertical = OcSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.lg),
                ) {
                    if (showBack) {
                        OcIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(UiRes.string.oc_back),
                            onClick = onBack,
                            modifier = Modifier.padding(start = 0.dp).testTag("connect_back_button"),
                        )
                    }
                    banner()
                    ReEndTriStrip()
                    if (wide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xl),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Hero(
                                addMode = showBack,
                                fields = fields,
                                busy = state.busy,
                                onConnect = {
                                    if (state.canSubmit) {
                                        onEvent(ConnectEvent.Submit)
                                    } else {
                                        scope.launch {
                                            manualBoard.bringIntoView()
                                            runCatching {
                                                if (state.url.isBlank()) urlFocusRequester.requestFocus() else secretFocusRequester.requestFocus()
                                            }
                                        }
                                    }
                                },
                                onScan = { onEvent(ConnectEvent.OpenScanner) },
                                onPaste = onPaste,
                                modifier = Modifier.weight(1.4f),
                            )
                            SignalFrame(state = state, modifier = Modifier.weight(1f).height(320.dp))
                        }
                    } else {
                        Hero(
                            addMode = showBack,
                            fields = fields,
                            busy = state.busy,
                            onConnect = {
                                if (state.canSubmit) {
                                    onEvent(ConnectEvent.Submit)
                                } else {
                                    scope.launch {
                                        manualBoard.bringIntoView()
                                        runCatching {
                                            if (state.url.isBlank()) urlFocusRequester.requestFocus() else secretFocusRequester.requestFocus()
                                        }
                                    }
                                }
                            },
                            onScan = { onEvent(ConnectEvent.OpenScanner) },
                            onPaste = onPaste,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SignalFrame(state = state, modifier = Modifier.fillMaxWidth().height(288.dp))
                    }
                    if (state.discovering || state.newDiscovered.isNotEmpty()) {
                        DiscoveredServers(
                            urls = state.newDiscovered,
                            discovering = state.discovering,
                            enabled = !state.busy,
                            onSelect = { onEvent(ConnectEvent.UseDiscovered(it)) },
                            onRescan = { onEvent(ConnectEvent.Rediscover) },
                        )
                    }
                    PairHint()
                    ManualSection(
                        state = state,
                        onEvent = onEvent,
                        urlFocusRequester = urlFocusRequester,
                        secretFocusRequester = secretFocusRequester,
                        modifier = Modifier.bringIntoViewRequester(manualBoard),
                    )
                    if (state.servers.isNotEmpty()) {
                        SavedServersIndex(state.servers, state.activeServerId, onSelect = { onEvent(ConnectEvent.SelectServer(it)) })
                    }
                    if (wide && state.servers.isNotEmpty()) {
                        val numbered = state.servers.withIndex()
                            .associate { (index, server) -> (index + 1).toString().padStart(2, '0') to server }
                            .toList()
                        ReEndTicker(
                            items = numbered.takeLast(3).map { (number, server) ->
                                ReEndTickerItem(number = number, label = hostOf(server.baseUrl))
                            },
                            onClick = { item ->
                                numbered.firstOrNull { (number, _) -> number == item.number }?.second
                                    ?.let { onEvent(ConnectEvent.SelectServer(it.id)) }
                            },
                        )
                    }
                    if (onTryDemo != null) TryDemo(onClick = onTryDemo, enabled = true)
                }
            }
        }
        if (state.scannerOpen) {
            QrScannerOverlay(
                onResult = { onEvent(ConnectEvent.QrScanned(it)) },
                onClose = { onEvent(ConnectEvent.CloseScanner) },
            )
        }
    }
}

/**
 * The real protocol and host of the URL field, once it reads as a full address; empty while the
 * field is blank or not yet a valid address, so the row never shows a made-up server.
 */
internal fun connectFields(url: String): List<String> {
    val text = url.trim()
    if ("://" !in text) return emptyList()
    val scheme = text.substringBefore("://")
    if (!scheme.equals("http", ignoreCase = true) && !scheme.equals("https", ignoreCase = true)) return emptyList()
    val authority = text.substringAfter("://")
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore('#')
        .substringAfterLast('@')
    if (authority.isEmpty() || authority.any { it.isWhitespace() }) return emptyList()
    return listOf(scheme.uppercase(), authority)
}

/** `192.168.1.10:4096` for the rows of the saved-servers index. */
private fun hostOf(baseUrl: String): String = baseUrl.substringAfter("://").trimEnd('/')

/** The name of the selected local server, from the URL its profile points at. */
private fun activeHost(server: ServerProfile?): String? = server?.baseUrl?.let(::hostOf)

@Composable
private fun Hero(
    addMode: Boolean,
    fields: List<String>,
    busy: Boolean,
    onConnect: () -> Unit,
    onScan: () -> Unit,
    onPaste: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    Column(
        modifier = modifier.padding(top = if (addMode) 0.dp else OcSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        if (fields.isNotEmpty()) {
            ReEndFieldRow(fields)
        }
        if (addMode) {
            OcLogo(size = 48.dp)
        } else {
            ReEndEyebrow("Connect", slash = true)
            WordmarkDriveIn(solid = "OPENCODE", hollow = "MOBILE", reduceMotion = reduceMotion)
        }
        MarkerLine(stringResource(if (addMode) Res.string.connect_add_title else Res.string.connect_title))
        Text(
            text = stringResource(Res.string.connect_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = c.textMuted,
        )
        Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            // One primary action per group; the other ways in stay quiet.
            ReEndButton(
                onClick = onConnect,
                size = ReEndButtonSize.Lg,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("connect_entry_button"),
            ) {
                Text(stringResource(Res.string.connect_submit))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                ReEndButton(
                    onClick = onScan,
                    variant = ReEndButtonVariant.Secondary,
                    enabled = !busy,
                    modifier = Modifier.weight(1f).testTag("connect_scan_button"),
                ) {
                    Text(stringResource(Res.string.connect_scan))
                }
                ReEndButton(
                    onClick = onPaste,
                    variant = ReEndButtonVariant.Secondary,
                    enabled = !busy,
                    modifier = Modifier.weight(1f).testTag("connect_paste_button"),
                ) {
                    Text(stringResource(Res.string.connect_paste))
                }
            }
        }
    }
}

/** Signal block: the one sentence that says what this page does. */
@Composable
private fun MarkerLine(text: String, modifier: Modifier = Modifier) {
    val re = ReEndTheme.colors
    Box(
        modifier
            .clip(CutCornerShape(bottomEnd = 10.dp))
            .background(re.primary)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = saira(600),
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 20.sp * 1.35f,
            ),
            color = re.primaryForeground,
        )
    }
}

/**
 * The visual of the page: a cut frame with contour lines, a hard hatch shadow and the ink plate
 * that states where the app points right now.
 */
@Composable
private fun SignalFrame(state: ConnectState, modifier: Modifier = Modifier) {
    val re = ReEndTheme.colors
    Box(modifier) {
        Box(
            Modifier
                .matchParentSize()
                .offset(x = 8.dp, y = 8.dp)
                .reEndHatch(re.foreground, 0.22f),
        )
        Box(
            Modifier
                .matchParentSize()
                .clip(FrameShape)
                .background(re.surface1),
        ) {
            ReEndTopographicBackground(
                modifier = Modifier.fillMaxSize(),
                color = re.foreground.copy(alpha = 0.09f),
                interactive = false,
            ) {
                ServerPlate(state, Modifier.align(Alignment.BottomStart).padding(16.dp))
            }
        }
    }
}

/** The plate on the frame: the current connection state, or the pairing hint when there is none. */
@Composable
private fun ServerPlate(state: ConnectState, modifier: Modifier = Modifier) {
    val re = ReEndTheme.colors
    val active = state.servers.firstOrNull { it.id == state.activeServerId }
    val value = when (val probe = state.probe) {
        is ProbeResult.Reachable -> stringResource(Res.string.connect_probe_ok, probe.version)
        is ProbeResult.NeedsPairing -> stringResource(Res.string.connect_probe_needs_pairing)
        is ProbeResult.Failed -> probe.message.resolve()
        null -> activeHost(active) ?: stringResource(Res.string.connect_hint_title)
    }
    Column(
        modifier
            .background(re.foreground)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "SERVER",
            style = TextStyle(
                fontFamily = saira(600, 125f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.14.em,
            ),
            color = re.background.copy(alpha = 0.7f),
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = saira(600, 112f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 15.sp * 1.4f,
                fontFeatureSettings = "tnum",
            ),
            color = re.background,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Entrada del 字标: cada línea se revela de izquierda a derecha (curva mech); la hueca 140 ms después. */
@Composable
private fun WordmarkDriveIn(solid: String, hollow: String, reduceMotion: Boolean) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val density = LocalDensity.current
    val strokePx = with(density) { 2.dp.toPx() }
    val solidStyle = TextStyle(
        fontFamily = saira(800, 125f),
        fontWeight = FontWeight.ExtraBold,
        fontSize = 38.sp,
        lineHeight = 38.sp * 0.84f,
        letterSpacing = (-0.02).em,
    )
    val hollowStyle = TextStyle(
        fontFamily = saira(800, 125f),
        fontWeight = FontWeight.ExtraBold,
        fontSize = 38.sp,
        lineHeight = 38.sp * 0.84f,
        letterSpacing = (-0.02).em,
        drawStyle = Stroke(width = strokePx, miter = 4f, join = StrokeJoin.Miter),
    )
    Column(Modifier.semantics { heading() }) {
        WordmarkLine(solid.uppercase(), solidStyle, started, reduceMotion, delay = 0)
        WordmarkLine(hollow.uppercase(), hollowStyle, started, reduceMotion, delay = ReEndFieldMotion.DELAY_DRIVE)
    }
}

@Composable
private fun WordmarkLine(
    text: String,
    style: TextStyle,
    started: Boolean,
    reduceMotion: Boolean,
    delay: Int,
) {
    var begin by remember { mutableStateOf(false) }
    LaunchedEffect(started) {
        if (reduceMotion) {
            begin = true
        } else {
            kotlinx.coroutines.delay(delay.toLong())
            begin = started
        }
    }
    val fraction by animateFloatAsState(
        targetValue = if (begin) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else ReEndFieldMotion.DRIVE, easing = ReEndEasing.mech),
        label = "wordmarkLine",
    )
    val c = OcTheme.colors
    Box(Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = style,
            color = c.textBase,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (fraction < 1f) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        translationX = size.width * (1f - fraction)
                    }
                    .background(c.bgDeep),
            )
        }
    }
}

/** A quiet way in for people without a server yet, below every way to connect one. */
@Composable
private fun TryDemo(onClick: () -> Unit, enabled: Boolean) {
    val c = OcTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = OcSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Text(
            text = stringResource(Res.string.connect_try_demo_hint),
            style = MaterialTheme.typography.bodySmall,
            color = c.textMuted,
            textAlign = TextAlign.Center,
        )
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("connect_try_demo"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Outlined.Science,
                contentDescription = null,
                tint = if (enabled) c.textBase else c.textFaint,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(Res.string.connect_try_demo),
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) c.textBase else c.textFaint,
                textDecoration = TextDecoration.Underline,
            )
        }
    }
}

@Composable
private fun DiscoveredServers(
    urls: List<String>,
    discovering: Boolean,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    onRescan: () -> Unit,
) {
    val c = OcTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("connect_discovered"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.connect_discovered_title),
                style = MaterialTheme.typography.labelMedium,
                color = c.textMuted,
                modifier = Modifier.weight(1f),
            )
            if (discovering) {
                OcSpinner()
            } else {
                OcIconButton(
                    icon = Icons.Outlined.Refresh,
                    contentDescription = stringResource(Res.string.connect_discover_again),
                    onClick = onRescan,
                    modifier = Modifier.testTag("connect_discover_again"),
                )
            }
        }
        OcCard {
            if (urls.isEmpty()) {
                Text(
                    text = stringResource(Res.string.connect_discovering),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    modifier = Modifier.padding(OcSpacing.md),
                )
            }
            urls.forEachIndexed { index, url ->
                if (index > 0) OcDivider()
                OcListRow(
                    title = url.substringAfter("://"),
                    subtitle = stringResource(Res.string.connect_discovered_hint),
                    onClick = if (enabled) {
                        { onSelect(url) }
                    } else {
                        null
                    },
                    leading = { Icon(Icons.Outlined.Wifi, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp)) },
                    modifier = Modifier.testTag("connect_discovered_${url.substringAfter("://")}"),
                )
            }
        }
    }
}

/** Stands in for the command in connect_hint_body so it can be styled. */
private const val COMMAND_SLOT = "\u0000"

@Composable
private fun PairHint() {
    val c = OcTheme.colors
    OcCard(color = c.layer01) {
        Row(
            modifier = Modifier.padding(OcSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            Icon(Icons.Outlined.Terminal, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                Text(stringResource(Res.string.connect_hint_title), style = MaterialTheme.typography.titleSmall, color = c.textBase)
                // Non-breaking spaces keep the command on one line.
                val command = stringResource(Res.string.connect_hint_command).replace(' ', '\u00A0')
                val (before, after) = stringResource(Res.string.connect_hint_body, COMMAND_SLOT).split(COMMAND_SLOT, limit = 2)
                    .let { it.first() to it.getOrElse(1) { "" } }
                val commandStyle = SpanStyle(color = c.textBase, fontFamily = OcTheme.mono.code.fontFamily, fontWeight = FontWeight.Medium)
                Text(
                    text = buildAnnotatedString {
                        append(before)
                        withStyle(commandStyle) { append(command) }
                        append(after)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    modifier = Modifier.testTag("connect_hint_body"),
                )
            }
        }
    }
}

@Composable
private fun ManualSection(
    state: ConnectState,
    onEvent: (ConnectEvent) -> Unit,
    urlFocusRequester: FocusRequester,
    secretFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
        // Marco con corte y sombra de 斜线纹 dura: el formulario vive en un board opaco.
        // El título del board ya dice qué es; sin divisor repetido.
        Box(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .matchParentSize()
                    .offset(x = 8.dp, y = 8.dp)
                    .reEndHatch(c.textBase, 0.22f),
            )
            ReEndTacticalPanel(title = stringResource(Res.string.connect_manual)) {
                Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
                    OcTextField(
                        value = state.url,
                        onValueChange = { onEvent(ConnectEvent.UrlChanged(it)) },
                        label = stringResource(Res.string.connect_url_label),
                        placeholder = stringResource(Res.string.connect_url_placeholder),
                        error = state.urlError?.resolve(),
                        mono = true,
                        enabled = !state.submitting,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next, autoCorrectEnabled = false),
                        keyboardActions = KeyboardActions(onNext = { secretFocusRequester.requestFocus() }),
                        modifier = Modifier.focusRequester(urlFocusRequester).testTag("connect_url_field"),
                    )
                    val publicCleartext = remember(state.url) { isPublicCleartext(state.url) }
                    AnimatedVisibility(visible = publicCleartext) {
                        ReEndNotice(
                            text = stringResource(Res.string.connect_warning_public_http),
                            modifier = Modifier.fillMaxWidth().testTag("connect_cleartext_warning"),
                        )
                    }
                    OcSegmentedControl(
                        segments = listOf(
                            OcSegment(AuthMethod.PairingCode, stringResource(Res.string.connect_method_code), "connect_method_code"),
                            OcSegment(AuthMethod.Password, stringResource(Res.string.connect_method_password), "connect_method_password"),
                        ),
                        selected = state.method,
                        onSelect = { onEvent(ConnectEvent.MethodChanged(it)) },
                    )
                    val submit = KeyboardActions(onDone = { onEvent(ConnectEvent.Submit) })
                    when (state.method) {
                        AuthMethod.PairingCode -> OcTextField(
                            value = state.secret,
                            onValueChange = { onEvent(ConnectEvent.SecretChanged(it)) },
                            label = stringResource(Res.string.connect_code_label),
                            error = state.secretError?.resolve(),
                            mono = true,
                            enabled = !state.submitting,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = submit,
                            modifier = Modifier.focusRequester(secretFocusRequester).testTag("connect_code_field"),
                        )
                        AuthMethod.Password -> OcPasswordField(
                            value = state.secret,
                            onValueChange = { onEvent(ConnectEvent.SecretChanged(it)) },
                            label = stringResource(Res.string.connect_password_label),
                            error = state.secretError?.resolve(),
                            keyboardActions = submit,
                            modifier = Modifier.focusRequester(secretFocusRequester).testTag("connect_password_field"),
                        )
                    }
                    ProbeLine(state)
                    Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                        OcButton(
                            text = stringResource(Res.string.connect_test),
                            onClick = { onEvent(ConnectEvent.TestConnection) },
                            variant = OcButtonVariant.Secondary,
                            loading = state.probing,
                            enabled = !state.submitting && state.url.isNotBlank(),
                            modifier = Modifier.weight(1f).testTag("connect_test_button"),
                        )
                        // Una sola acción primaria en el grupo.
                        OcButton(
                            text = stringResource(Res.string.connect_submit),
                            onClick = { onEvent(ConnectEvent.Submit) },
                            loading = state.submitting,
                            enabled = state.canSubmit,
                            modifier = Modifier.weight(1f).testTag("connect_submit_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProbeLine(state: ConnectState) {
    val c = OcTheme.colors
    val errorText = state.submitError?.resolve()
        ?: (state.probe as? ProbeResult.Failed)?.message?.resolve()
    val okText = when (val probe = state.probe) {
        is ProbeResult.Reachable -> stringResource(Res.string.connect_probe_ok, probe.version)
        is ProbeResult.NeedsPairing -> stringResource(Res.string.connect_probe_needs_pairing)
        else -> null
    }
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        // Errores y avisos: bandera amarilla, nunca rojo. El rojo solo borra.
        if (errorText != null) {
            ReEndNotice(
                text = errorText,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("connect_probe_result"),
            )
        } else if (okText != null || state.probing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("connect_probe_result"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                if (state.probing) {
                    OcSpinner()
                } else {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = c.textBase, modifier = Modifier.size(16.dp))
                }
                Text(okText.orEmpty(), style = MaterialTheme.typography.bodySmall, color = c.textBase)
            }
        }
    }
}

/** The saved servers as the page index: number, address, name and the mark of the active one. */
@Composable
private fun SavedServersIndex(servers: List<ServerProfile>, activeId: String?, onSelect: (String) -> Unit) {
    val re = ReEndTheme.colors
    val active = stringResource(Res.string.connect_active)
    ReEndTacticalPanel(
        title = stringResource(Res.string.connect_saved_servers),
        modifier = Modifier.fillMaxWidth().testTag("connect_saved_servers"),
    ) {
        Column {
            servers.forEachIndexed { index, server ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(re.border))
                }
                ReEndRecordRow(
                    number = (index + 1).toString().padStart(2, '0'),
                    numberCurrent = server.id == activeId,
                    fields = listOf(hostOf(server.baseUrl)),
                    title = server.name,
                    trailing = if (server.id == activeId) active else null,
                    onClick = { onSelect(server.id) },
                    modifier = Modifier.testTag("connect_server_${server.id}"),
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun ConnectScreenPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        ConnectScreen(
            state = ConnectState(
                url = "http://192.168.1.10:4096",
                probe = ProbeResult.Reachable("2.0.27"),
                servers = SampleData.servers,
                activeServerId = SampleData.servers.first().id,
                discovered = listOf("http://192.168.1.42:4096"),
            ),
            onEvent = {},
            onPaste = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun ConnectScreenErrorPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        ConnectScreen(
            state = ConnectState(
                url = "localhost:4096",
                secret = "abc",
                secretError = io.github.beppe2880.opencodemobile.core.ui.text.UiText.Resource(UiRes.string.oc_error_pairing),
            ),
            onEvent = {},
            onPaste = {},
            showBack = true,
        )
    }
}
