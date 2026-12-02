package io.github.beppe2880.opencodemobile.feature.command

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.field.ReEndHatchBand
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira

/*
 * Console chrome shared by the command screens: the underline tab row, the two-column
 * form ledger, the board leader line drawn toward the dial and the hatch empty state.
 */

/** One underline tab: id for state, label already localized by the caller. */
internal data class CommandTabOption(val id: String, val label: String)

/**
 * Tab row in the field grammar: Saira labels, the current tab marked with a 2 dp ink
 * underline and a bold label. Scrolls horizontally instead of wrapping. The row and each
 * tab keep the module's stable test tags (`<prefix>_tabs`, `<prefix>_tab_<id>`).
 */
@Composable
internal fun CommandUnderlineTabs(
    options: List<CommandTabOption>,
    selectedId: String,
    onSelect: (CommandTabOption) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag(tagPrefix + "_tabs"),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        options.forEach { option ->
            val selected = option.id == selectedId
            Box(
                modifier = Modifier
                    .clip(CutCornerShape(bottomEnd = 6.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(option) },
                    )
                    .drawBehind {
                        if (selected) {
                            drawRect(
                                color = colors.foreground,
                                topLeft = Offset(0f, size.height - 2.dp.toPx()),
                                size = Size(size.width, 2.dp.toPx()),
                            )
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag(tagPrefix + "_tab_" + option.id.lowercase()),
            ) {
                Text(
                    text = option.label,
                    style = TextStyle(
                        fontFamily = saira(600),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp,
                        letterSpacing = 0.04.em,
                    ),
                    color = if (selected) colors.textPrimary else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** One labeled control inside a [CommandFormLedger]. */
internal data class CommandFormRow(
    val label: String,
    val control: @Composable () -> Unit,
)

/**
 * Form ledger: labels on the left and controls on the right when the width allows
 * (≥ 600 dp); stacked label-above-control below. Rows are separated by hairlines and
 * the whole ledger sits inside a board.
 */
@Composable
internal fun CommandFormLedger(
    rows: List<CommandFormRow>,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val twoColumn = maxWidth >= 600.dp
        if (twoColumn) {
            Column(modifier = Modifier.fillMaxWidth()) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                drawLine(
                                    color = colors.border,
                                    start = Offset(0f, size.height - 0.5.dp.toPx()),
                                    end = Offset(size.width, size.height - 0.5.dp.toPx()),
                                    strokeWidth = 1.dp.toPx(),
                                )
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = row.label,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.sp),
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Box(Modifier.weight(2f)) { row.control() }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rows.forEach { row ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = row.label,
                            style = TextStyle(fontFamily = Inter, fontSize = 11.sp),
                            color = colors.textSecondary,
                        )
                        row.control()
                    }
                }
            }
        }
    }
}

/** Which side of a console board faces the central dial. */
internal enum class CommandBoardEdge { Start, End }

/**
 * Board chrome for the console row: a 2 dp signal frame when the board is the current
 * dial selection and, on wide layouts, a 1 dp leader line running from the dial-facing
 * edge plus an accent tab that mirrors the panel cut toward the centre.
 */
@Composable
internal fun CommandBoardOverlay(
    edge: CommandBoardEdge,
    leader: Boolean,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val colors = ReEndTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (highlighted) {
                    drawRect(color = colors.primary, style = Stroke(width = 2.dp.toPx()))
                }
                if (leader) {
                    val y = size.height * 0.22f
                    val length = 12.dp.toPx()
                    val startX = if (edge == CommandBoardEdge.End) size.width - length else 0f
                    val endX = if (edge == CommandBoardEdge.End) size.width else length
                    drawLine(
                        color = colors.trace,
                        start = Offset(startX, y),
                        end = Offset(endX, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    val tabWidth = 16.dp.toPx()
                    val tabX = if (edge == CommandBoardEdge.End) size.width - tabWidth else 0f
                    drawRect(
                        color = colors.primary,
                        topLeft = Offset(tabX, 5.dp.toPx()),
                        size = Size(tabWidth, 3.dp.toPx()),
                    )
                }
            },
    )
}

/**
 * Compact console board: a [com.selios.reend.components.signature.ReEndTacticalPanel] with
 * the dial overlay drawn above its chrome.
 */
@Composable
internal fun CommandConsoleBoard(
    edge: CommandBoardEdge,
    leader: Boolean,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    panel: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxWidth().then(modifier)) {
        panel()
        CommandBoardOverlay(
            edge = edge,
            leader = leader,
            highlighted = highlighted,
            modifier = Modifier.matchParentSize(),
        )
    }
}

/** Empty state: hatched band with the sentence set on an opaque paper chip. */
@Composable
internal fun CommandHatchEmpty(text: String, modifier: Modifier = Modifier) {
    val colors = ReEndTheme.colors
    Box(modifier = modifier.fillMaxWidth()) {
        ReEndHatchBand(modifier = Modifier.matchParentSize(), height = 56.dp)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .background(colors.surface1)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = text,
                color = colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 13.sp * 1.5f),
            )
        }
    }
}
