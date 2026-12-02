package com.selios.reend.components.field

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sqrt

/* ──────────────────────────────────────────────────────────────────────────
 * Estructuras de página field-bloom: 阅读页 (lectura), 控制台 (consola).
 * Derivan de las reglas de endfield-ui; completan el catálogo ReEnd.
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Cabecera de página fusionada: barra de retorno (bloque cortado), 眉标 + título y
 * campos reales en la misma línea, acciones a la derecha, hairline inferior.
 *
 * Sustituye la doble cabecera (barra del servidor + título): el estado vive en los
 * campos, no en un segundo título.
 */
@Composable
fun ReEndPageHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    fields: List<String> = emptyList(),
    back: (() -> Unit)? = null,
    backTestTag: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    compact: Boolean = false,
) {
    val colors = ReEndTheme.colors
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val narrow = maxWidth < 480.dp
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = if (compact || narrow) 8.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (narrow) 8.dp else 12.dp),
            ) {
                if (back != null) {
                    Box(
                        modifier = Modifier
                            .size(if (narrow) 32.dp else 36.dp)
                            .clip(CutCornerShape(bottomEnd = 8.dp))
                            .border(1.dp, colors.borderStrong, CutCornerShape(bottomEnd = 8.dp))
                            .then(if (backTestTag != null) Modifier.testTag(backTestTag) else Modifier)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = back,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "‹",
                            style = TextStyle(fontFamily = saira(500), fontSize = 18.sp),
                            color = colors.textPrimary,
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    if (!narrow) {
                        ReEndEyebrow(eyebrow, slash = true)
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(
                        text = title,
                        style = TextStyle(
                            fontFamily = saira(700),
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact || narrow) 18.sp else 22.sp,
                            lineHeight = if (compact || narrow) 22.sp else 26.sp,
                        ),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!narrow && fields.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        ReEndFieldRow(fields)
                    }
                }
                if (actions != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (narrow) 4.dp else 8.dp),
                        content = actions,
                    )
                }
            }
            // En anchos de pane, los campos van en su propia línea: nunca se apilan en
            // una columna de letras al comprimirse contra las acciones.
            if (narrow && fields.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                ) {
                    ReEndFieldRow(fields, modifier = Modifier.weight(1f))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
        }
    }
}

/**
 * 阅读页: hoja de lectura (~640 dp) alineada a la izquierda, índice lateral opcional
 * (240 dp, ≥ 1100 dp) y margen de datos (280 dp, ≥ 1100 dp; debajo de la hoja entre
 * 600 y 1099). El contenido de la hoja lo aporta cada pantalla y mantiene su scroll.
 */
@Composable
fun ReEndReadingPage(
    modifier: Modifier = Modifier,
    sideIndex: (@Composable () -> Unit)? = null,
    margin: (@Composable () -> Unit)? = null,
    sheet: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 1100.dp
        val medium = maxWidth >= 600.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                if (sideIndex != null) {
                    Box(Modifier.width(240.dp).fillMaxSize()) { sideIndex() }
                }
                Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) { sheet() }
                if (margin != null) {
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        Column(Modifier.padding(24.dp)) { margin() }
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { sheet() }
                if (medium && margin != null) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { margin() }
                }
            }
        }
    }
}

/** Fila del ledger: etiqueta en Inter secundaria, valor en Saira tabular; hairline. */
data class ReEndLedgerEntry(
    val label: String,
    val value: String,
    val attention: Boolean = false,
)

/**
 * Ledger de margen: pares etiqueta│valor con datos reales, hairlines y el acento como
 * relleno cuando un valor requiere atención. Nunca inventa cifras.
 */
@Composable
fun ReEndLedger(
    title: String,
    entries: List<ReEndLedgerEntry>,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    Column(modifier.fillMaxWidth()) {
        ReEndEyebrow("$title", slash = true)
        Spacer(Modifier.height(8.dp))
        entries.forEach { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawLine(
                            colors.border,
                            start = Offset(0f, size.height - 0.5.dp.toPx()),
                            end = Offset(size.width, size.height - 0.5.dp.toPx()),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.label,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp),
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = entry.value,
                    style = TextStyle(
                        fontFamily = saira(500, 112f),
                        fontSize = 13.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (entry.attention) colors.primaryForeground else colors.textPrimary,
                    modifier = Modifier
                        .background(if (entry.attention) colors.primary else Color.Transparent)
                        .padding(horizontal = if (entry.attention) 6.dp else 0.dp, vertical = if (entry.attention) 2.dp else 0.dp),
                )
            }
        }
    }
}

/**
 * Índice lateral (阅读页): lista vertical con bloque de acento en la entrada actual.
 * Cada entrada es una fila de 48 dp con etiqueta y conteo opcional.
 */
data class ReEndIndexEntry(val id: String, val label: String, val count: String? = null)

@Composable
fun ReEndSideIndex(
    entries: List<ReEndIndexEntry>,
    selectedId: String,
    onSelect: (ReEndIndexEntry) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Index",
) {
    val colors = ReEndTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(vertical = 16.dp),
    ) {
        ReEndEyebrow(title, slash = true, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(12.dp))
        entries.forEach { entry ->
            val selected = entry.id == selectedId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CutCornerShape(bottomEnd = 8.dp))
                    .background(if (selected) colors.primary else Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(entry) },
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.label,
                    style = TextStyle(
                        fontFamily = saira(600),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp,
                    ),
                    color = if (selected) colors.primaryForeground else colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (entry.count != null) {
                    Text(
                        text = entry.count,
                        style = TextStyle(
                            fontFamily = saira(500, 112f),
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (selected) colors.primaryForeground else colors.textSecondary,
                    )
                }
            }
        }
    }
}

/** Entrada del ticker inferior: número + texto; el número va en bloque de acento. */
data class ReEndTickerItem(val number: String, val label: String)

/**
 * Ticker de 页底: banda de tinta con las entradas numeradas en bloques de acento.
 * Es una fila desplazable (no un bucle automático): el usuario decide cuándo moverse.
 */
@Composable
fun ReEndTicker(
    items: List<ReEndTickerItem>,
    modifier: Modifier = Modifier,
    onClick: ((ReEndTickerItem) -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.foreground)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items.forEach { item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { onClick(item) },
                        )
                    } else {
                        Modifier
                    },
                ),
            ) {
                Text(
                    text = item.number,
                    style = TextStyle(
                        fontFamily = saira(700, 112f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = colors.primaryForeground,
                    modifier = Modifier
                        .clip(CutCornerShape(bottomEnd = 4.dp))
                        .background(colors.primary)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Text(
                    text = item.label,
                    style = TextStyle(fontFamily = saira(500), fontSize = 13.sp),
                    color = colors.background,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Board de trabajo 3:2: dos paneles a la derecha/izquierda (3 y 2 partes). Bajo 720 dp
 * se apilan. Es la unidad de la parte baja de la consola.
 */
@Composable
fun ReEndWorkBoard(
    primary: @Composable () -> Unit,
    secondary: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth >= 720.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.weight(3f)) { primary() }
                Box(Modifier.weight(2f)) { secondary() }
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                primary()
                secondary()
            }
        }
    }
}

/** Segmento del disco de consola. Los datos son reales; no hay segmento sin dato. */
data class ReEndDialSegment(
    val id: String,
    val label: String,
    val value: String,
    val unit: String? = null,
    val alert: Boolean = false,
)

/**
 * Disco segmentado de consola: N bloques en anillo alrededor de un centro con el dato
 * del segmento actual. El segmento actual es tinta sólida; los que requieren atención
 * llevan relleno del acento; el resto, chip. Tocar un segmento lo selecciona.
 */
@Composable
fun ReEndSegmentedDial(
    segments: List<ReEndDialSegment>,
    selectedId: String,
    onSelect: (ReEndDialSegment) -> Unit,
    modifier: Modifier = Modifier,
    centerLabel: String? = null,
    size: Dp = 240.dp,
) {
    if (segments.isEmpty()) return
    val colors = ReEndTheme.colors
    val selected = segments.firstOrNull { it.id == selectedId } ?: segments.first()
    val count = segments.size
    val sweep = 360f / count
    var lastTapIndex = remember { -1 }
    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "${selected.label}: ${selected.value}" }
            .pointerInput(segments, selectedId) {
                detectTapGestures { offset ->
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f
                    val dx = offset.x - cx
                    val dy = offset.y - cy
                    val radius = sqrt(dx * dx + dy * dy)
                    val inner = this.size.width * 0.28f
                    if (radius < inner) return@detectTapGestures
                    val angle = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat() + 360f) % 360f
                    val index = (((angle + 90f) % 360f) / sweep).toInt() % count
                    lastTapIndex = index
                    onSelect(segments[index])
                }
            }
            .drawBehind {
                val outer = this.size.minDimension / 2f - 2.dp.toPx()
                val thickness = 26.dp.toPx()
                val radius = outer - thickness / 2f
                segments.forEachIndexed { index, segment ->
                    val start = -90f + index * sweep + 1.5f
                    val isSelected = segment.id == selected.id
                    val fill = when {
                        isSelected -> colors.foreground
                        segment.alert -> colors.primary
                        else -> colors.surface3
                    }
                    drawArc(
                        color = fill,
                        startAngle = start,
                        sweepAngle = sweep - 3f,
                        useCenter = false,
                        topLeft = Offset(this.size.width / 2f - radius, this.size.height / 2f - radius),
                        size = Size(radius * 2, radius * 2),
                        style = Stroke(width = thickness, cap = StrokeCap.Butt),
                    )
                    // Marca de tinta en el borde exterior del segmento actual.
                    if (isSelected) {
                        drawArc(
                            color = colors.trace,
                            startAngle = start,
                            sweepAngle = sweep - 3f,
                            useCenter = false,
                            topLeft = Offset(this.size.width / 2f - radius - thickness / 2f - 4.dp.toPx(), this.size.height / 2f - radius - thickness / 2f - 4.dp.toPx()),
                            size = Size((radius + thickness / 2f + 4.dp.toPx()) * 2, (radius + thickness / 2f + 4.dp.toPx()) * 2),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = selected.value,
                style = TextStyle(
                    fontFamily = saira(800, 112f),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 34.sp,
                    lineHeight = 34.sp * 0.9f,
                    fontFeatureSettings = "tnum",
                ),
                color = colors.textPrimary,
            )
            if (selected.unit != null) {
                Text(
                    text = selected.unit.uppercase(),
                    style = TextStyle(
                        fontFamily = saira(600, 125f),
                        fontSize = 10.sp,
                        letterSpacing = 0.14.em,
                    ),
                    color = colors.textSecondary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = (centerLabel ?: selected.label).uppercase(),
                style = TextStyle(
                    fontFamily = saira(600, 125f),
                    fontSize = 10.sp,
                    letterSpacing = 0.14.em,
                ),
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
