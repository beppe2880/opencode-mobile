package com.selios.reend.components.signature

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndKeyframe
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndCutCornerShape
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween
import java.text.NumberFormat
import kotlin.math.roundToInt

/* ── Enums / tipos ─────────────────────────────────────────────────────────── */

enum class ReEndMissionStatus { Active, Completed, Failed, Pending, Classified }
enum class ReEndMissionPriority { Low, Medium, High, Critical }

enum class ReEndOperatorCardSize { Default, Compact }
enum class ReEndStatColor { Default, Success, Danger, Info }

enum class ReEndStatusBarVariant { Health, Energy, Shield, Experience }
enum class ReEndStatusBarSize { Sm, Md, Lg }

data class ReEndOperatorStat(
    val label: String,
    val value: Int,
    val max: Int? = null,
    val color: ReEndStatColor = ReEndStatColor.Default,
)

/* ── Helpers puros (testables) ────────────────────────────────────────────── */

internal fun clampProgress(value: Int): Int = value.coerceIn(0, 100)

internal fun clampRarity(value: Int): Int = value.coerceIn(1, 6)

internal fun filledSegments(value: Int, max: Int, segments: Int): Int {
    if (segments <= 0 || max <= 0) return 0
    val clamped = value.coerceIn(0, max)
    return (clamped.toFloat() / max.toFloat() * segments).roundToInt()
}

/* ── Decoraciones compartidas ─────────────────────────────────────────────── */

/** Esquinas en "L" (superior-izquierda e inferior-derecha) estilo HUD táctico. */
private fun DrawScope.drawCornerBrackets(color: Color) {
    val len = ReEndSpace.s5.toPx()
    val stroke = 2.dp.toPx()
    val inset = stroke / 2f
    drawLine(color, Offset(inset, len), Offset(inset, inset), strokeWidth = stroke)
    drawLine(color, Offset(inset, inset), Offset(len, inset), strokeWidth = stroke)
    drawLine(
        color,
        Offset(size.width - inset, size.height - len),
        Offset(size.width - inset, size.height - inset),
        strokeWidth = stroke,
    )
    drawLine(
        color,
        Offset(size.width - len, size.height - inset),
        Offset(size.width - inset, size.height - inset),
        strokeWidth = stroke,
    )
}

/** Solo la esquina superior-izquierda (OperatorCard). */
private fun DrawScope.drawTopLeftBracket(color: Color) {
    val len = ReEndSpace.s5.toPx()
    val stroke = 2.dp.toPx()
    val inset = stroke / 2f
    drawLine(color, Offset(inset, len), Offset(inset, inset), strokeWidth = stroke)
    drawLine(color, Offset(inset, inset), Offset(len, inset), strokeWidth = stroke)
}

/** Borde discontinuo (equivale a `border-dashed` del CSS). */
private fun Modifier.dashedBorder(color: Color): Modifier = drawWithContent {
    drawContent()
    val stroke = 1.dp.toPx()
    val dash = 6.dp.toPx()
    val path = Path().apply { addRect(Rect(0f, 0f, size.width, size.height)) }
    drawPath(path, color, style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))))
}

/** Chip de etiqueta mono en minúsculas (React aplica `uppercase`). */
@Composable
private fun TagChip(text: String) {
    val colors = ReEndTheme.colors
    Text(
        text = text.uppercase(),
        color = colors.mutedForeground.copy(alpha = 0.6f),
        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 9.sp, lineHeight = 13.5.sp, letterSpacing = 0.05.em),
        modifier = Modifier
            .border(1.dp, colors.border, RoundedCornerShape(0.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** `flex flex-wrap gap-1` — layout de chips con salto de línea real. */
@Composable
private fun WrapRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 4.dp,
    verticalSpacing: Dp = 4.dp,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val hSpace = horizontalSpacing.roundToPx()
        val vSpace = verticalSpacing.roundToPx()
        val maxWidth = constraints.maxWidth
        val placeables = measurables.map { it.measure(Constraints(maxWidth = maxWidth.coerceAtLeast(0))) }

        val placements = ArrayList<Pair<Int, Int>>(placeables.size)
        var x = 0
        var y = 0
        var lineHeight = 0
        var usedWidth = 0
        var lineStart = 0

        fun alignLine() {
            if (horizontalAlignment == Alignment.End && usedWidth < maxWidth) {
                val shift = maxWidth - usedWidth
                for (i in lineStart until placements.size) {
                    val p = placements[i]
                    placements[i] = (p.first + shift) to p.second
                }
            }
        }

        placeables.forEachIndexed { index, placeable ->
            if (x > 0 && x + placeable.width > maxWidth) {
                alignLine()
                x = 0
                y += lineHeight + vSpace
                lineHeight = 0
                usedWidth = 0
                lineStart = placements.size
            }
            if (x == 0) lineStart = placements.size
            placements.add(x to y)
            x += placeable.width + hSpace
            usedWidth = x - hSpace
            if (placeable.height > lineHeight) lineHeight = placeable.height
            if (index == placeables.lastIndex) alignLine()
        }

        val totalWidth = maxWidth
        val totalHeight = if (placeables.isEmpty()) 0 else y + lineHeight
        layout(totalWidth, totalHeight) {
            placeables.forEachIndexed { i, placeable ->
                val p = placements[i]
                placeable.place(p.first, p.second)
            }
        }
    }
}

/* ── MissionCard ──────────────────────────────────────────────────────────── */

private fun missionPriorityLabel(p: ReEndMissionPriority): String = when (p) {
    ReEndMissionPriority.Low -> "LOW"
    ReEndMissionPriority.Medium -> "MEDIUM"
    ReEndMissionPriority.High -> "HIGH"
    ReEndMissionPriority.Critical -> "CRITICAL"
}

private fun missionPriorityColor(colors: ReEndColors, p: ReEndMissionPriority): Color = when (p) {
    ReEndMissionPriority.Low -> colors.mutedForeground
    ReEndMissionPriority.Medium -> colors.blue
    ReEndMissionPriority.High -> colors.orange
    ReEndMissionPriority.Critical -> colors.destructive
}

private fun missionPriorityBorder(colors: ReEndColors, p: ReEndMissionPriority): Color = when (p) {
    ReEndMissionPriority.Low -> colors.border
    ReEndMissionPriority.Medium -> colors.blue.copy(alpha = 0.3f)
    ReEndMissionPriority.High -> colors.orange.copy(alpha = 0.4f)
    ReEndMissionPriority.Critical -> colors.destructive.copy(alpha = 0.5f)
}

private data class MissionStatusBadge(val label: String, val fg: Color, val border: Color, val bg: Color)

private fun missionStatusBadge(colors: ReEndColors, s: ReEndMissionStatus): MissionStatusBadge = when (s) {
    ReEndMissionStatus.Active ->
        MissionStatusBadge("ACTIVE", colors.green, colors.green.copy(alpha = 0.4f), colors.green.copy(alpha = 0.1f))
    ReEndMissionStatus.Completed ->
        MissionStatusBadge("COMPLETED", colors.mutedForeground, colors.border, colors.surface1)
    ReEndMissionStatus.Failed ->
        MissionStatusBadge("FAILED", colors.destructive, colors.destructive.copy(alpha = 0.4f), colors.destructive.copy(alpha = 0.1f))
    ReEndMissionStatus.Pending ->
        MissionStatusBadge("PENDING", colors.orange, colors.orange.copy(alpha = 0.4f), colors.orange.copy(alpha = 0.1f))
    ReEndMissionStatus.Classified ->
        MissionStatusBadge("CLASSIFIED", colors.primary, colors.primary.copy(alpha = 0.4f), colors.primary.copy(alpha = 0.1f))
}

/**
 * Tarjeta de misión portada de `MissionCard`.
 * Cabecera con prioridad/estado, cuerpo (título, id, descripción) y pie (progreso, fecha,
 * tags). Si es clicable eleva -2 dp y añade `shadow-lg` en hover (300 ms).
 */
@Composable
fun ReEndMissionCard(
    title: String,
    modifier: Modifier = Modifier,
    missionId: String? = null,
    description: String? = null,
    status: ReEndMissionStatus = ReEndMissionStatus.Active,
    priority: ReEndMissionPriority = ReEndMissionPriority.Medium,
    date: String? = null,
    progress: Int? = null,
    tags: List<String> = emptyList(),
    onClick: (() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val shape = RoundedCornerShape(0.dp)
    val badge = missionStatusBadge(colors, status)
    val opacity = when (status) {
        ReEndMissionStatus.Completed -> 0.7f
        ReEndMissionStatus.Failed -> 0.6f
        else -> 1f
    }
    val borderColor = when (status) {
        ReEndMissionStatus.Classified -> colors.primary.copy(alpha = 0.2f)
        else -> missionPriorityBorder(colors, priority)
    }
    val clamped = progress?.let { clampProgress(it) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val clickable = onClick != null

    val lift by animateDpAsState(
        targetValue = if (clickable && hovered) 2.dp else 0.dp,
        animationSpec = reEndTween(ReEndDuration.normal, easing = ReEndEasing.sharp),
        label = "mission-lift",
    )
    val elevation by animateDpAsState(
        targetValue = if (clickable && hovered) 10.dp else 0.dp,
        animationSpec = reEndTween(ReEndDuration.normal, easing = ReEndEasing.sharp),
        label = "mission-elevation",
    )
    val progressFraction by animateFloatAsState(
        targetValue = (clamped ?: 0) / 100f,
        animationSpec = reEndTween(ReEndDuration.slow, easing = ReEndEasing.sharp),
        label = "mission-progress",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = opacity
                translationY = -lift.toPx()
            }
            .then(
                if (priority == ReEndMissionPriority.Critical) {
                    Modifier.shadow(
                        elevation = 12.dp,
                        shape = shape,
                        ambientColor = colors.destructive.copy(alpha = 0.1f),
                        spotColor = colors.destructive.copy(alpha = 0.1f),
                    )
                } else {
                    Modifier
                },
            )
            .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape) else Modifier)
            .clip(shape)
            .background(colors.surface1)
            .then(
                if (status == ReEndMissionStatus.Pending) Modifier.dashedBorder(borderColor)
                else Modifier.border(1.dp, borderColor, shape),
            )
            .hoverable(interaction)
            .then(
                if (clickable) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Mission: $title",
                        onClick = { onClick() },
                    )
                } else {
                    Modifier
                },
            )
            .semantics { contentDescription = "Mission: $title" }
            // Las esquinas se pintan por encima del contenido (::before/::after).
            .drawWithContent {
                drawContent()
                drawCornerBrackets(colors.primary.copy(alpha = 0.4f))
            },
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface0)
                    .padding(horizontal = ReEndSpace.s4, vertical = 10.dp),
            ) {
                Text(
                    text = "◆ PRIORITY: ${missionPriorityLabel(priority)}",
                    color = missionPriorityColor(colors, priority),
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        letterSpacing = 0.1.em,
                    ),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = badge.label,
                    color = badge.fg,
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        letterSpacing = 0.1.em,
                    ),
                    modifier = Modifier
                        .border(1.dp, badge.border, RoundedCornerShape(0.dp))
                        .background(badge.bg)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ReEndSpace.s4)
                    .padding(top = ReEndSpace.s3, bottom = ReEndSpace.s2),
            ) {
                Text(
                    text = title.uppercase(),
                    color = colors.foreground,
                    style = TextStyle(
                        fontFamily = Orbitron,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 0.05.em,
                        lineHeight = 18.sp,
                    ),
                )
                if (!missionId.isNullOrEmpty()) {
                    Text(
                        text = "ID: $missionId",
                        color = colors.mutedForeground.copy(alpha = 0.6f),
                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, lineHeight = 16.5.sp),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (!description.isNullOrEmpty()) {
                    Text(
                        text = description,
                        color = colors.mutedForeground,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 21.sp),
                        modifier = Modifier.padding(top = ReEndSpace.s2),
                    )
                }
            }

            if (clamped != null || date != null || tags.isNotEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ReEndSpace.s4)
                        .padding(top = ReEndSpace.s1, bottom = ReEndSpace.s3),
                    verticalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
                ) {
                    if (clamped != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
                        ) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .background(colors.surface2)
                                    .semantics {
                                        contentDescription = "Mission progress"
                                        progressBarRangeInfo = ProgressBarRangeInfo(clamped.toFloat(), 0f..100f)
                                    },
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(progressFraction)
                                        .fillMaxHeight()
                                        .background(colors.primary),
                                )
                            }
                            Text(
                                text = "$clamped%",
                                color = colors.mutedForeground,
                                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp),
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(32.dp),
                            )
                        }
                    }
                    if (date != null || tags.isNotEmpty()) {
                        // `justify-between ... gap-2 flex-wrap`
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
                        ) {
                            if (date != null) {
                                Text(
                                    text = date,
                                    color = colors.mutedForeground.copy(alpha = 0.6f),
                                    style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, lineHeight = 16.5.sp),
                                )
                            }
                            if (tags.isNotEmpty()) {
                                WrapRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.End,
                                ) {
                                    tags.forEach { TagChip(it) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ── OperatorCard ─────────────────────────────────────────────────────────── */

private fun statFill(colors: ReEndColors, c: ReEndStatColor): Color = when (c) {
    ReEndStatColor.Default -> colors.primary
    ReEndStatColor.Success -> colors.green
    ReEndStatColor.Danger -> colors.destructive
    ReEndStatColor.Info -> colors.blue
}

private fun rarityStarColor(colors: ReEndColors, rarity: Int): Color = when (rarity) {
    1 -> colors.mutedForeground.copy(alpha = 0.6f)
    2 -> colors.green.copy(alpha = 0.7f)
    3 -> colors.blue.copy(alpha = 0.8f)
    4 -> colors.purple
    5 -> colors.orange
    6 -> colors.primary
    else -> colors.blue.copy(alpha = 0.8f)
}

@Composable
private fun RarityStars(rarity: Int, modifier: Modifier = Modifier) {
    val colors = ReEndTheme.colors
    val starColor = rarityStarColor(colors, rarity)
    val emptyColor = colors.mutedForeground.copy(alpha = 0.3f)
    val annotated = buildAnnotatedString {
        repeat(rarity) {
            pushStyle(SpanStyle(color = starColor))
            append("◆")
            pop()
        }
        repeat(6 - rarity) {
            pushStyle(SpanStyle(color = emptyColor))
            append("◇")
            pop()
        }
    }
    Text(
        text = annotated,
        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, lineHeight = 16.5.sp),
        modifier = modifier.semantics { contentDescription = "$rarity star${if (rarity != 1) "s" else ""}" },
    )
}

@Composable
private fun ClassBadge(label: String) {
    val colors = ReEndTheme.colors
    // TacticalBadge inline: clip-corner-sm = 8 dp (dos esquinas opuestas).
    val shape = ReEndClipCornerShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(shape)
            .background(colors.primary.copy(alpha = 0.1f))
            .border(1.dp, colors.primary.copy(alpha = 0.4f))
            .padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
        Text("◆", color = colors.primary, style = TextStyle(fontFamily = JetBrainsMono, fontSize = 6.sp))
        Text(
            text = label.uppercase(),
            color = colors.primary,
            style = TextStyle(
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                letterSpacing = 0.15.em,
            ),
        )
    }
}

@Composable
private fun OperatorAvatar(
    initials: String,
    avatarSize: Dp,
    fontSize: TextUnit,
    avatar: (@Composable BoxScope.() -> Unit)?,
) {
    val colors = ReEndTheme.colors
    val shape = ReEndCutCornerShape(cutSize = 8.dp, corner = ReEndCutCornerShape.Corner.TopRight)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(avatarSize).clip(shape).background(colors.surface2),
    ) {
        if (avatar != null) {
            avatar.invoke(this)
        } else {
            Text(
                text = initials,
                color = colors.primary,
                style = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = fontSize),
            )
        }
    }
}

@Composable
private fun OperatorStatRow(stat: ReEndOperatorStat) {
    val colors = ReEndTheme.colors
    val maxVal = stat.max ?: stat.value
    val pct = if (maxVal > 0) ((stat.value.toFloat() / maxVal) * 100f).coerceIn(0f, 100f) else 0f
    val fill = statFill(colors, stat.color)
    val fraction by animateFloatAsState(
        targetValue = pct / 100f,
        animationSpec = reEndTween(ReEndDuration.slow, easing = ReEndEasing.sharp),
        label = "stat-fill",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
    ) {
        Text(
            text = stat.label.uppercase(),
            color = colors.mutedForeground,
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp, letterSpacing = 0.05.em),
            modifier = Modifier.width(32.dp),
        )
        Box(Modifier.weight(1f).height(4.dp).background(colors.surface2)) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(fill))
        }
        Text(
            text = NumberFormat.getIntegerInstance().format(stat.value),
            color = colors.mutedForeground.copy(alpha = 0.7f),
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp),
            textAlign = TextAlign.End,
            modifier = Modifier.width(48.dp),
        )
    }
}

/**
 * Tarjeta de operador portada de `OperatorCard`.
 * Retrato vía slot [avatar]; si es `null` se muestra una caja con las iniciales.
 */
@Composable
fun ReEndSignatureOperatorCard(
    name: String,
    modifier: Modifier = Modifier,
    operatorClass: String? = null,
    rarity: Int = 3,
    initials: String? = null,
    faction: String? = null,
    tags: List<String> = emptyList(),
    stats: List<ReEndOperatorStat> = emptyList(),
    size: ReEndOperatorCardSize = ReEndOperatorCardSize.Default,
    avatar: (@Composable BoxScope.() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val clampedRarity = clampRarity(rarity)
    val shape = RoundedCornerShape(0.dp)
    val resolvedInitials = (initials ?: name.take(2)).uppercase()

    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surface1)
            .border(1.dp, colors.border, shape)
            .drawWithContent {
                drawContent()
                drawTopLeftBracket(colors.primary.copy(alpha = 0.4f))
            },
    ) {
        if (size == ReEndOperatorCardSize.Compact) {
            Row(
                Modifier.fillMaxWidth().padding(ReEndSpace.s3),
                horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
            ) {
                OperatorAvatar(resolvedInitials, 48.dp, 14.sp, avatar)
                Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
                    Text(
                        text = name.uppercase(),
                        color = colors.foreground,
                        style = TextStyle(
                            fontFamily = Orbitron,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 0.05.em,
                            // Sin `leading-*`: hereda 1.5 del body (19.5 px).
                            lineHeight = 19.5.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (operatorClass != null) {
                        Text(
                            text = "◆ ${operatorClass.uppercase()}",
                            color = colors.mutedForeground,
                            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    RarityStars(clampedRarity, Modifier.padding(top = 4.dp))
                }
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(ReEndSpace.s4)) {
                Row(horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s4)) {
                    OperatorAvatar(resolvedInitials, 80.dp, 20.sp, avatar)
                    Column(Modifier.weight(1f).padding(top = 4.dp)) {
                        Text(
                            text = name.uppercase(),
                            color = colors.foreground,
                            style = TextStyle(
                                fontFamily = Orbitron,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                letterSpacing = 0.05.em,
                                lineHeight = 20.sp,
                            ),
                        )
                        if (faction != null) {
                            Text(
                                text = faction.uppercase(),
                                color = colors.mutedForeground.copy(alpha = 0.6f),
                                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp, letterSpacing = 0.05.em),
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        if (operatorClass != null) {
                            // `mt-1.5`
                            Box(Modifier.padding(top = 6.dp)) { ClassBadge(operatorClass) }
                        }
                        // `mt-2`
                        RarityStars(clampedRarity, Modifier.padding(top = 8.dp))
                    }
                }
                // Cabecera `mb-3`, tags `mb-3`, stats `pt-2`.
                if (tags.isNotEmpty()) {
                    WrapRow(modifier = Modifier.padding(top = ReEndSpace.s3)) {
                        tags.forEach { TagChip(it) }
                    }
                    Spacer(Modifier.height(ReEndSpace.s3))
                } else {
                    Spacer(Modifier.height(ReEndSpace.s3))
                }
                if (stats.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth()) {
                        // `border-t` en el borde superior del bloque de stats (después
                        // del `mb-3` de la cabecera/tags), no tras 8 dp extra.
                        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
                            modifier = Modifier.padding(top = ReEndSpace.s2),
                        ) {
                            stats.forEach { OperatorStatRow(it) }
                        }
                    }
                }
            }
        }
    }
}

/* ── StatusBar ────────────────────────────────────────────────────────────── */

/**
 * Barra de estado segmentada portada de `StatusBar`.
 * En `Health` cambia a rojo/naranja cuando la proporción es crítica. Cada segmento
 * transiciona su color en 200 ms.
 */
@Composable
fun ReEndStatusBar(
    value: Int,
    modifier: Modifier = Modifier,
    max: Int = 100,
    segments: Int = 10,
    label: String? = null,
    showValue: Boolean = false,
    size: ReEndStatusBarSize = ReEndStatusBarSize.Md,
    variant: ReEndStatusBarVariant = ReEndStatusBarVariant.Health,
) {
    val colors = ReEndTheme.colors
    val clamped = value.coerceIn(0, max.coerceAtLeast(0))
    val ratio = if (max > 0) clamped.toFloat() / max.toFloat() else 0f
    val filled = filledSegments(value, max, segments)
    val segWidth = when (size) {
        ReEndStatusBarSize.Sm -> 12.dp
        ReEndStatusBarSize.Md -> 16.dp
        ReEndStatusBarSize.Lg -> 24.dp
    }
    val segHeight = when (size) {
        ReEndStatusBarSize.Sm -> 8.dp
        ReEndStatusBarSize.Md -> 12.dp
        ReEndStatusBarSize.Lg -> 16.dp
    }
    val baseFill = when (variant) {
        ReEndStatusBarVariant.Health -> colors.green
        ReEndStatusBarVariant.Energy -> colors.primary
        ReEndStatusBarVariant.Shield -> colors.blue
        ReEndStatusBarVariant.Experience -> colors.purple
    }
    val rangeEnd = max.toFloat().coerceAtLeast(1f)
    val variantLabel = when (variant) {
        ReEndStatusBarVariant.Health -> "health"
        ReEndStatusBarVariant.Energy -> "energy"
        ReEndStatusBarVariant.Shield -> "shield"
        ReEndStatusBarVariant.Experience -> "experience"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
        modifier = modifier.semantics {
            contentDescription = label ?: "$variantLabel bar"
            stateDescription = "$clamped of $max"
            progressBarRangeInfo = ProgressBarRangeInfo(clamped.toFloat(), 0f..rangeEnd)
        },
    ) {
        if (label != null) {
            Text(
                text = label.uppercase(),
                color = colors.mutedForeground,
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp, letterSpacing = 0.05.em),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(segments) { i ->
                val target = if (i >= filled) {
                    colors.surface2
                } else if (variant == ReEndStatusBarVariant.Health) {
                    when {
                        ratio <= 0.15f -> colors.destructive
                        ratio <= 0.3f -> colors.orange
                        else -> baseFill
                    }
                } else {
                    baseFill
                }
                val color by animateColorAsState(
                    targetValue = target,
                    animationSpec = reEndTween(ReEndKeyframe.FadeOut.durationMillis, easing = ReEndEasing.sharp),
                    label = "status-segment-$i",
                )
                Box(Modifier.size(segWidth, segHeight).background(color))
            }
        }
        if (showValue) {
            Text(
                text = "$clamped/$max",
                color = colors.mutedForeground,
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp, lineHeight = 15.sp),
                // gap-2 de la raíz + ml-1 del valor.
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}
