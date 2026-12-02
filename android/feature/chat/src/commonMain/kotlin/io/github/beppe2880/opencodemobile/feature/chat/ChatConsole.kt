package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.field.ReEndEyebrow
import com.selios.reend.components.field.ReEndFieldRow
import com.selios.reend.components.field.ReEndTriStrip
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcPulsingDot
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing

private val CommandBarBg = Color(0xFF161616)
private val CommandBarFg = Color(0xFFEDEDED)
private val CommandBarMuted = Color(0xFFA3A3A3)

/**
 * Consola Ice Fase 1: barra comando oscura en ambos temas + tira 3px + cinta telemetría.
 * Solo layout, sin lógica nueva. Números siempre reales de [ChatState].
 */
@Composable
fun ChatConsoleHeader(
    state: ChatState,
    showBack: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val re = ReEndTheme.colors
    Column(modifier = modifier.fillMaxWidth().background(CommandBarBg).testTag("chat_console_header")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showBack) {
                OcIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    modifier = Modifier.testTag("chat_console_back"),
                )
            }
            Column(Modifier.weight(1f)) {
                ReEndEyebrow(
                    text = "SESSION",
                    slash = true,
                    color = CommandBarMuted,
                    modifier = Modifier.testTag("chat_console_eyebrow"),
                )
                Text(
                    text = sessionShortLabel(state),
                    style = TextStyle(
                        fontFamily = saira(700, 112f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                    ),
                    color = CommandBarFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("chat_console_title"),
                )
            }
            // Estado: LIVE / FONDO / ERROR — trace en oscuro = ice.
            val live = state.running && state.connection == ConnectionState.Connected
            val dotColor = when {
                live -> re.primary
                state.connection != ConnectionState.Connected -> re.destructive
                else -> CommandBarMuted
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (live) {
                    OcPulsingDot(dotColor, Modifier.testTag("chat_console_live_dot"))
                } else {
                    Box(Modifier.size(8.dp).background(dotColor).testTag("chat_console_state_dot"))
                }
                Text(
                    text = if (live) "LIVE" else state.connection.name.uppercase(),
                    style = TextStyle(
                        fontFamily = saira(600, 125f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.14.em,
                    ),
                    color = if (live) re.primary else CommandBarMuted,
                    modifier = Modifier.testTag("chat_console_state"),
                )
            }
        }
        // Telemetría real: pasos │ rama/archivos │ agente/modelo.
        ReEndFieldRow(
            fields = telemetryFields(state),
            color = CommandBarMuted,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp).testTag("chat_telemetry"),
        )
        ReEndTriStrip(modifier = Modifier.fillMaxWidth())
    }
}

/** Etiqueta corta real: No.XXXX + título o carpeta. Sin inventar números. */
private fun sessionShortLabel(state: ChatState): String {
    val no = state.sessionId.take(4).uppercase().ifEmpty { "----" }
    val title = state.title.ifBlank { state.directory.substringAfterLast("/").ifEmpty { "Sesión" } }
    return "No.$no │ $title"
}

private fun telemetryFields(state: ChatState): List<String> {
    val steps = "${state.items.size} PASOS"
    val vcs = state.vcs?.let {
        val branch = it.branch ?: "detached"
        "$branch │ ${it.files} ARCH"
    } ?: state.directory.substringAfterLast("/").takeIf { it.isNotEmpty() }?.let { "$it" } ?: "~"
    val agent = buildString {
        append(state.agent ?: "agent")
        state.modelLabel?.let { append(" / ${it.name}") }
    }
    return listOf(steps, vcs, agent)
}

/**
 * Ledger número para transcript: `001 │ TÚ` con trace lateral 4dp.
 * Corte = clicable, recto = no.
 */
data class LedgerMark(val number: Int, val label: String)

@Composable
fun ChatLedgerIndex(
    index: Int,
    label: String,
    modifier: Modifier = Modifier,
) {
    val re = ReEndTheme.colors
    Row(
        modifier = modifier.testTag("chat_ledger_${index}_$label"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(width = 4.dp, height = 18.dp).background(re.trace),
        )
        Text(
            text = index.toString().padStart(3, '0') + " │ " + label.uppercase(),
            style = TextStyle(
                fontFamily = saira(600, 112f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.08.em,
                fontFeatureSettings = "tnum",
            ),
            color = re.textSecondary,
            maxLines = 1,
        )
    }
}

/** Burbuja usuario consola: fill ice, corte abajo-derecha tight, texto tinta. */
fun iceUserBubbleShape() = CutCornerShape(
    topStart = 0.dp,
    topEnd = 0.dp,
    bottomEnd = 5.dp,
    bottomStart = 0.dp,
)

@Composable
fun ChatConsoleEmpty(
    directory: String,
    modifier: Modifier = Modifier,
) {
    val re = ReEndTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(16.dp).testTag("chat_console_empty"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ReEndEyebrow(text = "LISTO", slash = true, color = re.textSecondary)
        Text(
            text = "Describe la operación. El transcript aparecerá aquí como registro numerado.",
            style = TextStyle(fontSize = 15.sp, lineHeight = 24.sp),
            color = re.textPrimary,
        )
        Text(
            text = if (directory.isNotEmpty()) directory else "~",
            style = TextStyle(
                fontFamily = saira(400, 112f),
                fontSize = 13.sp,
                fontFeatureSettings = "tnum",
            ),
            color = re.textSecondary,
        )
    }
}
