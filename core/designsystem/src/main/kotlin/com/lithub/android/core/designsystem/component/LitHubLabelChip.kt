package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme

private val LabelChipShape = RoundedCornerShape(0.dp)

/**
 * GitHub issue/PR label micro-tag that automatically computes a crisp, WCAG-safe
 * subtle background tint and text color in both Light and Dark themes.
 */
@Composable
fun LitHubLabelChip(
    name: String,
    colorHex: String? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val fallbackBg = extended.surfaceInset
    val fallbackText = MaterialTheme.colorScheme.onSurfaceVariant

    val (containerColor, contentColor) =
        remember(colorHex, extended.isDark) {
            val parsed = colorHex?.let { parseGitHubHexColor(it) } ?: Color.Unspecified
            if (parsed == Color.Unspecified) {
                fallbackBg to fallbackText
            } else {
                computeLabelColors(baseColor = parsed, isDark = extended.isDark)
            }
        }

    Box(
        modifier =
            modifier
                .background(containerColor, LabelChipShape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Parses a GitHub hex color string (`"d73a4a"`, `"#d73a4a"`, 3-char `"f00"`, or 8-char ARGB)
 * into a Compose [Color], returning [fallback] when blank or malformed.
 */
fun parseGitHubHexColor(
    hex: String,
    fallback: Color = Color.Unspecified,
): Color {
    val cleaned = hex.trim().removePrefix("#")
    if (cleaned.isEmpty()) return fallback
    return try {
        when (cleaned.length) {
            6 -> Color(0xFF000000L or cleaned.toLong(16))
            8 -> Color(cleaned.toLong(16))
            3 -> {
                val expanded =
                    buildString(6) {
                        for (ch in cleaned) {
                            append(ch)
                            append(ch)
                        }
                    }
                Color(0xFF000000L or expanded.toLong(16))
            }
            else -> fallback
        }
    } catch (_: NumberFormatException) {
        fallback
    }
}

private fun computeLabelColors(
    baseColor: Color,
    isDark: Boolean,
): Pair<Color, Color> {
    val hsl = FloatArray(3)
    rgbToHsl(baseColor.toArgb(), hsl)
    val hue = hsl[0]
    val sat = hsl[1]
    val lum = baseColor.luminance()

    return if (isDark) {
        // Dark mode: subtle translucent tinted micro-tag, high-lightness pastel text
        val container = baseColor.copy(alpha = 0.16f)
        val textLightness = if (lum < 0.35f) 0.76f else hsl[2].coerceIn(0.68f, 0.84f)
        val textColor = hslToColor(hue, (sat * 0.90f).coerceAtMost(0.88f), textLightness)
        container to textColor
    } else {
        // Light mode: quiet tinted micro-tag, darkened high-contrast text
        val container = baseColor.copy(alpha = 0.12f)
        val textLightness = if (lum > 0.25f) 0.28f else hsl[2].coerceIn(0.18f, 0.32f)
        val textColor = hslToColor(hue, (sat * 0.95f).coerceAtMost(0.90f), textLightness)
        container to textColor
    }
}

private fun rgbToHsl(
    argb: Int,
    outHsl: FloatArray,
) {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f

    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val l = (max + min) / 2f

    val s =
        if (delta == 0f) {
            0f
        } else {
            delta / (1f - kotlin.math.abs(2f * l - 1f))
        }

    val h =
        when {
            delta == 0f -> 0f
            max == r -> 60f * (((g - b) / delta) % 6f)
            max == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

    outHsl[0] = h
    outHsl[1] = s.coerceIn(0f, 1f)
    outHsl[2] = l.coerceIn(0f, 1f)
}

private fun hslToColor(
    h: Float,
    s: Float,
    l: Float,
): Color {
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) =
        when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}
