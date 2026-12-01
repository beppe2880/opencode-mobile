package com.selios.reend.patterns

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.core.ReEndCollectionAxis
import com.selios.reend.components.core.reEndCollection
import com.selios.reend.components.core.reEndCollectionContainer
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.inputs.ReEndInput
import com.selios.reend.components.inputs.ReEndInputSize
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndBreakpoint
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

// ─── Modelo ──────────────────────────────────────────────────────────────────

/**
 * Comentario con respuestas anidadas.
 *
 * [likes] es el conteo total mostrado (incluye el “me gusta” del usuario actual);
 * [liked] solo controla el color/estado de la acción. [timeLabel] es texto ya
 * localizado por el host (por ejemplo “2 hours ago”); el componente no formatea
 * fechas para no duplicar la capa de i18n.
 */
@Immutable
data class ReEndComment(
    val id: String,
    val author: String,
    val timeLabel: String,
    val body: String,
    val likes: Int = 0,
    val liked: Boolean = false,
    val replies: List<ReEndComment> = emptyList(),
    val initials: String? = null,
)

/** Nodo aplanado listo para pintar, con su profundidad visual (0 = raíz). */
@Immutable
internal data class ReEndCommentNode(
    val comment: ReEndComment,
    val depth: Int,
)

// ─── Lógica pura (testable) ──────────────────────────────────────────────────

/**
 * Aplana el árbol en orden de lectura (padre, respuestas y luego hermanos).
 *
 * [maxDepth] limita la profundidad de los hijos que se incluyen: `0` deja solo las
 * raíces, `4` permite cuatro niveles. El valor se recorta a `>= 0`.
 */
internal fun reEndFlattenComments(
    comments: List<ReEndComment>,
    maxDepth: Int = Int.MAX_VALUE,
): List<ReEndCommentNode> {
    val limit = maxDepth.coerceAtLeast(0)
    val result = mutableListOf<ReEndCommentNode>()

    fun visit(items: List<ReEndComment>, depth: Int) {
        items.forEach { comment ->
            result += ReEndCommentNode(comment, depth)
            if (depth < limit) visit(comment.replies, depth + 1)
        }
    }

    visit(comments, 0)
    return result
}

/** Total de comentarios incluyendo todas las respuestas. */
internal fun reEndCommentCount(comments: List<ReEndComment>): Int =
    comments.sumOf { 1 + reEndCommentCount(it.replies) }

/**
 * Indentación de un comentario anidado.
 *
 * La web usa 32 px por nivel y reduce a 16 px en móvil; además limita los niveles
 * visuales a cuatro (0..3) para no comer el ancho del contenido.
 */
internal fun reEndCommentIndent(depth: Int, compact: Boolean): Dp {
    val level = depth.coerceIn(0, 3)
    if (level == 0) return 0.dp
    val step = if (compact) 16.dp else 32.dp
    return step * level
}

/** Texto de la acción de “me gusta”, con el diamante canónico. */
internal fun reEndCommentLikeLabel(likes: Int): String = "◆ ${likes.coerceAtLeast(0)}"

/** Descripción accesible de la acción de “me gusta” según el estado. */
internal fun reEndCommentLikeActionLabel(author: String, liked: Boolean): String =
    if (liked) "Unlike comment by $author" else "Like comment by $author"

// ─── Componente ──────────────────────────────────────────────────────────────

/**
 * Lista de comentarios anidados portada de `PatternsSection` (`#comments`).
 *
 * ## Anatomía
 *
 * Avatar cuadrado de 32 dp con glifo `◆` (o [avatar] custom), autor en Orbitron
 * 12 sp bold mayúsculas, tiempo relativo en 10 sp, cuerpo Inter 13 sp y acciones
 * `◆ {likes}` / `REPLY`. Las respuestas se indentan con una línea vertical de 1 dp.
 *
 * ## Accesibilidad
 *
 * La lista publica información de colección (“N elementos”) y cada comentario su
 * posición. Las acciones son botones con `onClickLabel` descriptivo; el avatar por
 * defecto es decorativo. No se trunca el cuerpo: el host decide si añade “ver más”.
 *
 * ## Responsive y tokens
 *
 * La indentación se reduce de 32 dp a 16 dp por debajo de 640 dp. Todos los colores
 * salen de [ReEndTheme]; las transiciones de hover respetan [ReEndTheme.reduceMotion].
 *
 * @param comments árbol de comentarios en orden.
 * @param onLike callback con el id del comentario; `null` deja el contador estático.
 * @param onReply callback con el id del comentario; `null` oculta la acción REPLY.
 * @param avatar slot opcional para reemplazar el avatar por defecto.
 * @param composer slot opcional (normalmente [ReEndCommentInput]) sobre la lista.
 * @param maxDepth profundidad máxima de respuestas que se pintan.
 * @param emptyLabel texto cuando no hay comentarios.
 */
@Composable
fun ReEndComments(
    modifier: Modifier = Modifier,
    comments: List<ReEndComment>,
    onLike: ((commentId: String) -> Unit)? = null,
    onReply: ((commentId: String) -> Unit)? = null,
    avatar: (@Composable (ReEndComment) -> Unit)? = null,
    composer: (@Composable () -> Unit)? = null,
    maxDepth: Int = 4,
    emptyLabel: String = "No comments yet.",
) {
    val colors = ReEndTheme.colors
    val nodes = remember(comments, maxDepth) { reEndFlattenComments(comments, maxDepth) }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val compact = maxWidth < ReEndBreakpoint.tablet

        Column(modifier = Modifier.fillMaxWidth()) {
            if (composer != null) {
                composer()
                Spacer(Modifier.heightIn(min = ReEndSpace.s4))
            }

            if (nodes.isEmpty()) {
                Text(
                    text = emptyLabel,
                    style = ReEndTheme.typography.bodySm,
                    color = colors.mutedForeground,
                    modifier = Modifier.padding(vertical = ReEndSpace.s4),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .reEndCollectionContainer(
                            count = nodes.size,
                            axis = ReEndCollectionAxis.Vertical,
                        ),
                    verticalArrangement = Arrangement.spacedBy(ReEndSpace.s4),
                ) {
                    nodes.forEachIndexed { index, node ->
                        ReEndCommentRow(
                            node = node,
                            index = index,
                            total = nodes.size,
                            compact = compact,
                            onLike = onLike,
                            onReply = onReply,
                            avatar = avatar,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReEndCommentRow(
    node: ReEndCommentNode,
    index: Int,
    total: Int,
    compact: Boolean,
    onLike: ((String) -> Unit)?,
    onReply: ((String) -> Unit)?,
    avatar: (@Composable (ReEndComment) -> Unit)?,
) {
    val colors = ReEndTheme.colors
    val comment = node.comment
    val indent = reEndCommentIndent(node.depth, compact)
    val nested = node.depth > 0
    val contentStart = if (compact) ReEndSpace.s3 else ReEndSpace.s4

    val nestedModifier = if (nested) {
        Modifier
            .padding(start = indent)
            .drawBehind {
                drawLine(
                    color = colors.border,
                    start = Offset(0f, 0f),
                    end = Offset(0f, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(start = contentStart)
    } else {
        Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(nestedModifier)
            .reEndCollection(
                index = index,
                count = total,
                axis = ReEndCollectionAxis.Vertical,
            ),
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
        verticalAlignment = Alignment.Top,
    ) {
        if (avatar != null) {
            avatar(comment)
        } else {
            ReEndCommentAvatar(comment)
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
            ) {
                Text(
                    text = comment.author.uppercase(),
                    style = TextStyle(
                        fontFamily = Orbitron,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.08f.em,
                    ),
                    color = colors.foreground,
                )
                Text(
                    text = comment.timeLabel,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                    ),
                    color = colors.mutedForeground,
                )
            }

            Text(
                text = comment.body,
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 13.sp,
                    lineHeight = 21.sp,
                ),
                color = colors.mutedForeground,
                modifier = Modifier.padding(top = ReEndSpace.s1),
            )

            if (onLike != null || onReply != null) {
                Row(
                    modifier = Modifier.padding(top = ReEndSpace.s2),
                    horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onLike != null) {
                        ReEndCommentAction(
                            label = reEndCommentLikeLabel(comment.likes),
                            onClickLabel = reEndCommentLikeActionLabel(comment.author, comment.liked),
                            active = comment.liked,
                            onClick = { onLike(comment.id) },
                        )
                    } else {
                        Text(
                            text = reEndCommentLikeLabel(comment.likes),
                            style = commentActionStyle(),
                            color = if (comment.liked) colors.primary else colors.mutedForeground,
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .padding(vertical = ReEndSpace.s3),
                        )
                    }

                    if (onReply != null) {
                        ReEndCommentAction(
                            label = "REPLY",
                            onClickLabel = "Reply to ${comment.author}",
                            active = false,
                            onClick = { onReply(comment.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReEndCommentAvatar(comment: ReEndComment) {
    val colors = ReEndTheme.colors
    Box(
        modifier = Modifier
            .size(32.dp)
            .background(colors.surface2)
            .border(1.dp, colors.border)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        val initials = comment.initials?.trim()?.takeIf { it.isNotEmpty() }
        Text(
            text = initials?.uppercase() ?: "◆",
            style = TextStyle(
                fontFamily = Orbitron,
                fontSize = if (initials == null) 10.sp else 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = colors.primary,
        )
    }
}

@Composable
private fun ReEndCommentAction(
    label: String,
    onClickLabel: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val color by animateColorAsState(
        targetValue = if (active || hovered) colors.primary else colors.mutedForeground,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "commentActionColor",
    )

    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .reEndFocusVisible(
                interactionSource = interaction,
                shape = RoundedCornerShape(0.dp),
                color = colors.primary,
                inset = true,
            )
            .hoverable(interaction)
            .reEndHandCursor()
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = onClickLabel,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = commentActionStyle(),
            color = color,
            modifier = Modifier.padding(vertical = ReEndSpace.s3),
        )
    }
}

@Composable
private fun commentActionStyle(): TextStyle {
    val colors = ReEndTheme.colors
    return TextStyle(
        fontFamily = Orbitron,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.05f.em,
        color = colors.mutedForeground,
    )
}

// ─── Input de comentario ─────────────────────────────────────────────────────

/**
 * Compositor controlado de comentarios.
 *
 * Usa [ReEndInput] (mono 14 sp) con acción de IME “Send” y un botón primario.
 * El botón se deshabilita mientras [value] está vacío. En anchos menores de 360 dp
 * el botón pasa debajo del campo para conservar el ancho útil.
 *
 * @param value texto actual.
 * @param onValueChange cambio de texto.
 * @param onSubmit envío (botón o IME Send).
 * @param placeholder placeholder del campo.
 * @param submitLabel etiqueta del botón (se pinta en mayúsculas).
 * @param enabled deshabilita campo y botón.
 * @param replyingTo autor al que se responde; muestra una cabecera contextual.
 * @param onCancelReply limpia el contexto de respuesta.
 */
@Composable
fun ReEndCommentInput(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Write a comment…",
    submitLabel: String = "POST",
    enabled: Boolean = true,
    replyingTo: String? = null,
    onCancelReply: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
    keyboardActions: KeyboardActions = KeyboardActions(
        onSend = { if (value.isNotBlank() && enabled) onSubmit() },
    ),
) {
    val colors = ReEndTheme.colors
    val canSubmit = enabled && value.isNotBlank()

    Column(modifier = modifier.fillMaxWidth()) {
        if (replyingTo != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = ReEndSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
            ) {
                Text(
                    text = "REPLYING TO ${replyingTo.uppercase()}",
                    style = TextStyle(
                        fontFamily = Orbitron,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.08f.em,
                    ),
                    color = colors.primary,
                    modifier = Modifier.weight(1f),
                )
                if (onCancelReply != null) {
                    Text(
                        text = "CANCEL",
                        style = TextStyle(
                            fontFamily = Orbitron,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            letterSpacing = 0.05f.em,
                        ),
                        color = colors.mutedForeground,
                        modifier = Modifier
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Cancel reply",
                                onClick = onCancelReply,
                            )
                            .padding(ReEndSpace.s2),
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stacked = maxWidth < 360.dp
            val field: @Composable () -> Unit = {
                ReEndInput(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    size = ReEndInputSize.Md,
                    enabled = enabled,
                    placeholder = placeholder,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                )
            }
            val button: @Composable () -> Unit = {
                ReEndButton(
                    onClick = onSubmit,
                    enabled = canSubmit,
                    variant = ReEndButtonVariant.Primary,
                    size = ReEndButtonSize.Md,
                    modifier = if (stacked) Modifier.fillMaxWidth() else Modifier,
                ) {
                    Text(text = submitLabel.uppercase())
                }
            }

            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(ReEndSpace.s2)) {
                    field()
                    button()
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
                ) {
                    Box(modifier = Modifier.weight(1f)) { field() }
                    button()
                }
            }
        }
    }
}
