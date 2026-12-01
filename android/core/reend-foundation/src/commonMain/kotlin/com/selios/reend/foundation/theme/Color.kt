package com.selios.reend.foundation.theme

import androidx.compose.ui.graphics.Color

/**
 * Convierte HSL (usado por los tokens de ReEnd) a [Color].
 *
 * El CSS de ReEnd usa el formato `H S% L%` (hue 0-360, sat/light 0-100).
 * Algunos tokens añaden alpha explícito (`/ 0.06`).
 */
fun hsl(h: Float, s: Float, l: Float, a: Float = 1f): Color {
    val hh = ((h % 360f) + 360f) % 360f / 360f
    val ss = s / 100f
    val ll = l / 100f
    if (ss == 0f) return Color(ll, ll, ll, a)
    val q = if (ll < 0.5f) ll * (1f + ss) else ll + ss - ll * ss
    val p = 2f * ll - q

    fun channel(t: Float): Float {
        var tt = t
        if (tt < 0f) tt += 1f
        if (tt > 1f) tt -= 1f
        return when {
            tt < 1f / 6f -> p + (q - p) * 6f * tt
            tt < 1f / 2f -> q
            tt < 2f / 3f -> p + (q - p) * (2f / 3f - tt) * 6f
            else -> p
        }
    }
    return Color(channel(hh + 1f / 3f), channel(hh), channel(hh - 1f / 3f), a)
}

/** Convierte un token HSL `"H S% L%"` (opcionalmente `"H S% L% / A"`) a [Color]. */
fun hslToken(token: String, defaultAlpha: Float = 1f): Color {
    val parts = token.trim().split("/").map { it.trim() }
    val rgb = parts[0].split(Regex("\\s+")).filter { it.isNotBlank() }
    val a = parts.getOrNull(1)?.replace("%", "")?.toFloatOrNull()?.let { it / 100f } ?: defaultAlpha
    return hsl(rgb[0].toFloat(), rgb[1].removeSuffix("%").toFloat(), rgb[2].removeSuffix("%").toFloat(), a)
}

/** Color desde valores RGB 0-255. */
fun rgb(r: Int, g: Int, b: Int, a: Float = 1f): Color =
    Color(r / 255f, g / 255f, b / 255f, a)
