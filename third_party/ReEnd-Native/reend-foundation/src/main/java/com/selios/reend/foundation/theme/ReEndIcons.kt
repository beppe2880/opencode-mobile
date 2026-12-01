package com.selios.reend.foundation.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Iconos vectoriales equivalentes a los de `lucide-react` que usa la web.
 *
 * **Compatibilidad:** este objeto se conserva para no romper imports existentes. El set
 * canónico y completo vive en `com.selios.reend.components.icons.ReEndIcons`
 * (`reend-components`); los componentes usan ese set.
 *
 * La geometría replica lucide (viewport 24×24, trazo 2, extremos y uniones
 * redondeados). El color del trazo es negro; `Icon(tint = …)` lo recolorea,
 * igual que hace el `currentColor` de lucide.
 */
@Deprecated(
    message = "Set base histórico. Usa com.selios.reend.components.icons.ReEndIcons.",
    replaceWith = ReplaceWith(
        expression = "ReEndIcons",
        imports = ["com.selios.reend.components.icons.ReEndIcons"],
    ),
)
object ReEndIcons {

    /** lucide `sun`: círculo de radio 4 y ocho rayos. */
    val Sun: ImageVector by lazy {
        lucideIcon("Sun") {
            // Círculo central.
            moveTo(12f, 8f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16f, 12f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 16f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 8f, 12f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 8f)
            close()
            // Rayos (12 2v2, 12 20v2, 4.93 4.93 1.41 1.41, 17.66 17.66 1.41 1.41,
            // 2 12h2, 20 12h2, 6.34 17.66 -1.41 1.41, 19.07 4.93 -1.41 1.41).
            moveTo(12f, 2f); lineTo(12f, 4f)
            moveTo(12f, 20f); lineTo(12f, 22f)
            moveTo(4.93f, 4.93f); lineTo(6.34f, 6.34f)
            moveTo(17.66f, 17.66f); lineTo(19.07f, 19.07f)
            moveTo(2f, 12f); lineTo(4f, 12f)
            moveTo(20f, 12f); lineTo(22f, 12f)
            moveTo(6.34f, 17.66f); lineTo(4.93f, 19.07f)
            moveTo(19.07f, 4.93f); lineTo(17.66f, 6.34f)
        }
    }

    /** lucide `moon`: medialuna `M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z`. */
    val Moon: ImageVector by lazy {
        lucideIcon("Moon") {
            moveTo(12f, 3f)
            arcToRelative(6f, 6f, 0f, isMoreThanHalf = false, isPositiveArc = false, dx1 = 9f, dy1 = 9f)
            arcToRelative(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = -9f, dy1 = -9f)
            close()
        }
    }

    /** lucide `x`: aspa de 12×12 (`M18 6 6 18` y `m6 6 12 12`). */
    val X: ImageVector by lazy {
        lucideIcon("X") {
            moveTo(18f, 6f); lineTo(6f, 18f)
            moveTo(6f, 6f); lineTo(18f, 18f)
        }
    }
}

private fun lucideIcon(
    name: String,
    block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block,
    )
}.build()
