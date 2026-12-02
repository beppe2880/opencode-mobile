package com.selios.reend.components.field

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndFieldMotion
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.saira
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size

/* ──────────────────────────────────────────────────────────────────────────
 * Primitivas field-bloom. Derivan de las reglas fijas de endfield-ui y
 * completan el catálogo ReEnd (una sola gramática, sin jerarquía paralela).
 * ────────────────────────────────────────────────────────────────────────── */

/** Acentos de la tira tricolor (magenta / acento / menta). Solo dos sitios: 页顶 y detalle. */
private val TriA = Color(0xFFFF00F0)
private val TriC = Color(0xFF00FFA2)

/**
 * Tira tricolor de 3 dp. Aparece solo al pie de la primera pantalla de una visita y bajo
 * el título de una página de detalle. [entrance] la dibuja de izquierda a derecha
 * (600 ms, curva ease) para el arranque.
 */
@Composable
fun ReEndTriStrip(modifier: Modifier = Modifier, entrance: Boolean = false) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    var sweep by remember { mutableStateOf(if (entrance && !reduceMotion) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (sweep < 1f) sweep = 1f
    }
    val fraction by animateFloatAsState(
        targetValue = sweep,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else ReEndFieldMotion.SWEEP, easing = ReEndEasing.ease),
        label = "triSweep",
    )
    val brush = Brush.horizontalGradient(listOf(TriA, colors.primary, TriC))
    Box(modifier = modifier.height(3.dp).fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(3.dp)
                .background(brush),
        )
    }
}

/**
 * 眉标: etiqueta upper-case Saira 600 al 125 %, tracking 0.14 em, tinta secundaria.
 * Con [slash] el texto va precedido de `// `.
 */
@Composable
fun ReEndEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    slash: Boolean = false,
    color: Color? = null,
) {
    val colors = ReEndTheme.colors
    Text(
        text = if (slash) "// $text" else text,
        style = TextStyle(
            fontFamily = saira(600, 125f),
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 0.14.em,
        ),
        color = color ?: colors.textSecondary,
        modifier = modifier,
    )
}

/**
 * 中英成对: 眉标 inglés pequeño arriba, título bold debajo. Es el nombre de una
 * sección, pantalla o board. La cadena de arriba es la traducción directa del título.
 */
@Composable
fun ReEndPairTitle(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle? = null,
) {
    val colors = ReEndTheme.colors
    Column(modifier = modifier) {
        ReEndEyebrow(eyebrow, slash = true)
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            style = titleStyle ?: TextStyle(
                fontFamily = saira(700),
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                lineHeight = 22.sp * 1.45f,
            ),
            color = colors.textPrimary,
        )
    }
}

/**
 * 字段: datos reales separados por barra vertical. Números y fechas van en Saira al
 * 112 % con cifras tabulares. Cada cadena debe ser un dato real; nada de inventos.
 */
@Composable
fun ReEndFieldRow(
    fields: List<String>,
    modifier: Modifier = Modifier,
    color: Color? = null,
) {
    val colors = ReEndTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        fields.forEachIndexed { index, field ->
            if (index > 0) {
                Text("│", style = TextStyle(fontSize = 12.sp), color = colors.borderStrong)
            }
            Text(
                text = field,
                style = TextStyle(
                    fontFamily = saira(400, 112f),
                    fontSize = 13.sp,
                    lineHeight = 13.sp * 1.5f,
                    fontFeatureSettings = "tnum",
                ),
                color = color ?: colors.textSecondary,
            )
        }
    }
}

/**
 * 字标 de exhibición: línea sólida y línea hueca (trazo de 2 dp). Saira 800 al 125 %,
 * upper-case, caja 0.84. Solo la pantalla de arranque/conexión.
 */
@Composable
fun ReEndWordmark(
    solid: String,
    hollow: String,
    modifier: Modifier = Modifier,
    fontSize: androidx.compose.ui.unit.TextUnit = 48.sp,
) {
    val colors = ReEndTheme.colors
    val density = LocalDensity.current
    val strokePx = with(density) { 2.dp.toPx() }
    Column(modifier = modifier) {
        Text(
            text = solid.uppercase(),
            style = TextStyle(
                fontFamily = saira(800, 125f),
                fontWeight = FontWeight.ExtraBold,
                fontSize = fontSize,
                lineHeight = fontSize * 0.84f,
                letterSpacing = (-0.02).em,
            ),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = hollow.uppercase(),
            style = TextStyle(
                fontFamily = saira(800, 125f),
                fontWeight = FontWeight.ExtraBold,
                fontSize = fontSize,
                lineHeight = fontSize * 0.84f,
                letterSpacing = (-0.02).em,
                drawStyle = Stroke(width = strokePx, miter = 4f, join = StrokeJoin.Miter),
            ),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Fondo del 编号标签: tinta en claro; en oscuro baja a gris profundo (#3A3A3A). */
private fun tagBackground(colors: com.selios.reend.foundation.theme.ReEndColors): Color =
    if (colors.isDark) Color(0xFF3A3A3A) else colors.foreground

/**
 * 编号标签: etiqueta de tinta con texto claro y esquina inferior derecha cortada.
 * Con [current] el relleno es el acento (marca el elemento actual).
 */
@Composable
fun ReEndTagNo(
    number: String,
    modifier: Modifier = Modifier,
    current: Boolean = false,
) {
    val colors = ReEndTheme.colors
    val shape = CutCornerShape(bottomEnd = 7.dp)
    Text(
        text = number,
        style = TextStyle(
            fontFamily = saira(600, 112f),
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 0.06.em,
            fontFeatureSettings = "tnum",
        ),
        color = if (current) colors.primaryForeground else colors.popoverForeground,
        modifier = modifier
            .clip(shape)
            .background(if (current) colors.primary else tagBackground(colors))
            .padding(start = 8.dp, end = 12.dp, top = 3.dp, bottom = 3.dp),
    )
}

/**
 * 记录行: una fila de lista de lectura. Cuatro columnas reales — número / 字段 / título /
 * conteo — separadas por hairlines. Al pulsar cae una barra de posición de 4 dp en el
 * borde izquierdo y la fila entera se desplaza 6 dp (200 ms, curva snap).
 *
 * El contenedor que la envuelve debe ser papel o panel opacos.
 */
@Composable
fun ReEndRecordRow(
    title: String,
    modifier: Modifier = Modifier,
    number: String? = null,
    numberCurrent: Boolean = false,
    fields: List<String> = emptyList(),
    trailing: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = pressed && !reduceMotion
    val trace by animateFloatAsState(
        targetValue = if (press) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else ReEndFieldMotion.ROW, easing = ReEndEasing.snap),
        label = "recordTrace",
    )
    val shift by animateDpAsState(
        targetValue = if (press) ReEndFieldMotion.ROW_SHIFT_DP.dp else 0.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else ReEndFieldMotion.ROW, easing = ReEndEasing.snap),
        label = "recordShift",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (trace > 0f) {
                    drawRect(colors.trace, size = androidx.compose.ui.geometry.Size(ReEndFieldMotion.ROW_TRACE_DP.dp.toPx(), size.height * trace))
                }
            }
            .graphicsLayer { translationX = shift.toPx() }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (number != null) {
            ReEndTagNo(number, current = numberCurrent)
        }
        if (fields.isNotEmpty()) {
            Text(
                text = fields.joinToString(" │ "),
                style = TextStyle(
                    fontFamily = saira(400, 112f),
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = colors.textSecondary,
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            style = TextStyle(
                fontFamily = saira(500),
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                lineHeight = 16.sp * 1.5f,
            ),
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = TextStyle(
                    fontFamily = saira(400, 112f),
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = colors.textSecondary,
            )
        }
    }
}

/**
 * 筛选块: chip cuadrado con conteo. Seleccionado = relleno del acento con tinta encima.
 * Los chips de filtro envuelven en FlowRow; nunca en scroll horizontal.
 */
@Composable
fun ReEndFilterChip(
    label: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val shape = CutCornerShape(bottomEnd = 7.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.primary else colors.surface3)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(start = 10.dp, end = if (count != null) 10.dp else 14.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = TextStyle(fontFamily = saira(500), fontWeight = FontWeight.Medium, fontSize = 13.sp),
            color = if (selected) colors.primaryForeground else colors.textPrimary,
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = TextStyle(
                    fontFamily = saira(400, 112f),
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = if (selected) colors.primaryForeground else colors.textSecondary,
            )
        }
    }
}

/**
 * Búsqueda con prefijo `//`. Panel blanco, borde de 1 dp; al enfocar, la línea inferior
 * se convierte en una traza de 2 dp (tinta en claro, acento en oscuro). Alto ≥ 48 dp.
 */
@Composable
fun ReEndSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .height(48.dp)
            .background(colors.surface1)
            .border(1.dp, colors.border)
            .drawBehind {
                if (focused) {
                    drawRect(
                        colors.trace,
                        topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 2.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()),
                    )
                }
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "//",
            style = TextStyle(
                fontFamily = saira(600, 125f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                letterSpacing = 0.14.em,
            ),
            color = colors.textSecondary,
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty() && hint.isNotEmpty()) {
                Text(
                    text = hint,
                    style = TextStyle(fontFamily = Inter, fontSize = 16.sp),
                    color = colors.textPlaceholder,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(fontFamily = Inter, fontSize = 16.sp, color = colors.textPrimary),
                cursorBrush = SolidColor(colors.trace),
                interactionSource = interaction,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Botón de barra/tab: celda con 眉标 encima y etiqueta debajo. La celda actual lleva el
 * bloque entero de acento con la esquina inferior derecha cortada. En el tabbar el bloque
 * se mueve con curva mech de 280 ms entre celdas.
 */
data class ReEndTabSpec(
    val id: String,
    val eyebrow: String,
    val label: String,
)

@Composable
fun ReEndTabBar(
    items: List<ReEndTabSpec>,
    selectedId: String,
    onSelect: (ReEndTabSpec) -> Unit,
    modifier: Modifier = Modifier,
    /** Segmentos (densidad/período): el actual se rellena en tinta, no en acento. */
    inkCurrent: Boolean = false,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val selectedIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    // Bloque de posición actual: se desliza con mech (280 ms) sin rebotes ni ripples.
    val blockFraction by animateFloatAsState(
        targetValue = if (items.isEmpty()) 0f else selectedIndex.toFloat(),
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else ReEndFieldMotion.TAB_MOVE, easing = ReEndEasing.mech),
        label = "tabBlock",
    )
    BoxWithFraction(blockFraction = blockFraction, items = items, selectedId = selectedId, onSelect = onSelect, colors = colors, modifier = modifier, inkCurrent = inkCurrent)
}

/** Implementación del tabbar: bloque deslizante + etiquetas en Saira. */
@Composable
private fun BoxWithFraction(
    blockFraction: Float,
    items: List<ReEndTabSpec>,
    selectedId: String,
    onSelect: (ReEndTabSpec) -> Unit,
    colors: com.selios.reend.foundation.theme.ReEndColors,
    modifier: Modifier = Modifier,
    inkCurrent: Boolean = false,
) {
    val blockColor = if (inkCurrent) colors.foreground else colors.primary
    val onBlock = if (inkCurrent) colors.background else colors.primaryForeground
    val shape = CutCornerShape(bottomEnd = 8.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface1)
            .drawBehind {
                val cell = size.width / items.size.coerceAtLeast(1)
                drawRect(
                    blockColor,
                    topLeft = androidx.compose.ui.geometry.Offset(cell * blockFraction, 0f),
                    size = androidx.compose.ui.geometry.Size(cell, size.height),
                )
                drawLine(
                    colors.border,
                    start = androidx.compose.ui.geometry.Offset(0f, 0.5.dp.toPx()),
                    end = androidx.compose.ui.geometry.Offset(size.width, 0.5.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val selected = item.id == selectedId
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .clip(shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(item) },
                    )
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = item.eyebrow.uppercase(),
                        style = TextStyle(
                            fontFamily = saira(600, 125f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.14.em,
                        ),
                        color = if (selected) onBlock else colors.textSecondary,
                        maxLines = 1,
                    )
                    Text(
                        text = item.label,
                        style = TextStyle(
                            fontFamily = saira(600),
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = if (selected) onBlock else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Rail lateral para pantallas anchas (≥ 600 dp): la misma gramática del tabbar en
 * columna, celdas de altura completa, bloque entero del acento en la actual.
 */
@Composable
fun ReEndNavRail(
    items: List<ReEndTabSpec>,
    selectedId: String,
    onSelect: (ReEndTabSpec) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 96.dp,
) {
    val colors = ReEndTheme.colors
    val shape = CutCornerShape(bottomEnd = 8.dp)
    Column(
        modifier = modifier
            .width(width)
            .background(colors.surface1)
            .drawBehind {
                drawLine(
                    colors.border,
                    start = androidx.compose.ui.geometry.Offset(size.width - 0.5.dp.toPx(), 0f),
                    end = androidx.compose.ui.geometry.Offset(size.width - 0.5.dp.toPx(), size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            },
    ) {
        items.forEach { item ->
            val selected = item.id == selectedId
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clip(shape)
                    .background(if (selected) colors.primary else Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(item) },
                    )
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = item.eyebrow.uppercase(),
                    style = TextStyle(
                        fontFamily = saira(600, 125f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.14.em,
                    ),
                    color = if (selected) colors.primaryForeground else colors.textSecondary,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.label,
                    style = TextStyle(
                        fontFamily = saira(600),
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = if (selected) colors.primaryForeground else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Barra de comandos oscura (en ambos temas). El acento solo marca la sección actual:
 * un bloque pequeño con tinta encima. La navegación de consola vive aquí; sin listas
 * laterales.
 */
@Composable
fun ReEndCommandBar(
    brand: String,
    sections: List<ReEndTabSpec>,
    selectedId: String,
    onSelect: (ReEndTabSpec) -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val bar = if (colors.isDark) Color(0xFF141414) else colors.foreground
    val onBar = if (colors.isDark) colors.textPrimary else Color(0xFFF4F4F2)
    val mutedOnBar = if (colors.isDark) colors.textSecondary else Color(0xFF9A9A9A)
    val signal = colors.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bar)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CutCornerShape(bottomEnd = 4.dp))
                .background(signal),
        )
        Text(
            text = brand.uppercase(),
            style = TextStyle(
                fontFamily = saira(700, 125f),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 0.08.em,
            ),
            color = onBar,
        )
        Spacer(Modifier.width(8.dp))
        sections.forEach { section ->
            val selected = section.id == selectedId
            val cell = if (selected) {
                Modifier
                    .clip(CutCornerShape(bottomEnd = 4.dp))
                    .background(signal)
            } else {
                Modifier
            }
            Column(
                modifier = cell
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(section) },
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = section.label,
                    style = TextStyle(
                        fontFamily = saira(600),
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) colors.primaryForeground else onBar,
                )
                Text(
                    text = section.eyebrow.uppercase(),
                    style = TextStyle(
                        fontFamily = saira(500, 125f),
                        fontSize = 9.sp,
                        letterSpacing = 0.14.em,
                    ),
                    color = if (selected) colors.primaryForeground.copy(alpha = 0.8f) else mutedOnBar,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Banda de 斜线纹: franja de rayas de tinta (22 %). Cabeceras tras el título, sombra
 * dura de marcos y estado vacío. Nunca detrás de prosa.
 */
@Composable
fun ReEndHatchBand(
    modifier: Modifier = Modifier,
    height: Dp = 18.dp,
) {
    val colors = ReEndTheme.colors
    Box(
        modifier = modifier
            .height(height)
            .drawBehind {
                val step = 9.2.dp.toPx()
                val stroke = 1.5.dp.toPx()
                var x = -size.height
                while (x < size.width) {
                    androidx.compose.ui.geometry.Offset
                    drawLine(
                        color = colors.foreground.copy(alpha = 0.22f),
                        start = androidx.compose.ui.geometry.Offset(x, size.height),
                        end = androidx.compose.ui.geometry.Offset(x + size.height, 0f),
                        strokeWidth = stroke,
                    )
                    x += step
                }
            },
    )
}

/**
 * Progreso segmentado: 24 celdas, las encendidas van en acento, apagadas en chip.
 * Con progreso conocido muestra el porcentaje relleno a la izquierda (063 %); sin él,
 * un bloque de acento recorre la banda (el único bucle permitido: comunica "trabajando").
 */
@Composable
fun ReEndSegmentedProgress(
    progress: Float?,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    var position by remember { mutableStateOf(0f) }
    if (progress == null && !reduceMotion) {
        LaunchedEffect(Unit) {
            while (true) {
                kotlinx.coroutines.delay(60)
                position = (position + 0.01f) % 1f
            }
        }
    }
    val fill = progress ?: position
    Column(modifier = modifier) {
        if (label != null) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ReEndEyebrow(label)
                Spacer(Modifier.weight(1f))
                Text(
                    text = ((fill * 100).toInt()).toString().padStart(3, '0') + "%",
                    style = TextStyle(
                        fontFamily = saira(500, 112f),
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = colors.textSecondary,
                )
            }
            Spacer(Modifier.height(4.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val cells = 24
            repeat(cells) { index ->
                val threshold = (index + 0.5f) / cells
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(if (fill >= threshold) colors.primary else colors.surface3),
                )
            }
        }
    }
}

/**
 * 提示 bandera: panel blanco con borde de tinta y una banderita cuadrada del acento
 * delante. Se usa para errores y avisos; el rojo queda reservado para borrar.
 */
@Composable
fun ReEndNotice(
    text: String,
    modifier: Modifier = Modifier,
    flag: String = "!",
) {
    val colors = ReEndTheme.colors
    Row(
        modifier = modifier
            .background(colors.surface1)
            .border(1.dp, colors.foreground)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CutCornerShape(bottomEnd = 4.dp))
                .background(colors.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = flag,
                style = TextStyle(fontFamily = saira(700), fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = colors.primaryForeground,
            )
        }
        Text(
            text = text,
            style = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 14.sp * 1.5f),
            color = colors.textPrimary,
        )
    }
}
