package com.lithub.android.core.designsystem.component

import androidx.compose.runtime.staticCompositionLocalOf
import coil3.Extras
import coil3.request.ImageRequest
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Controls how forced-light SVGs (e.g. GitHub README diagrams, monochrome icons, charts with
 * hardcoded white backgrounds or black strokes) adapt when the app is in dark theme.
 */
enum class SvgAdaptationMode(
    val storageValue: String,
) {
    /** Intelligently adapts forced-light SVGs while preserving dark-aware SVGs and colorful badges. */
    AUTO("AUTO"),

    /** Applies hue-preserving luminance inversion to stubborn light SVGs (still respects dark-aware CSS). */
    SMART_INVERT("SMART_INVERT"),

    /** Renders all SVGs untouched. */
    OFF("OFF"),
    ;

    companion object {
        fun fromStorageValue(value: String?): SvgAdaptationMode =
            entries.firstOrNull { it.storageValue.equals(value?.trim(), ignoreCase = true) }
                ?: AUTO
    }
}

/**
 * Current SVG dark-mode adaptation preference provided by the app root theme.
 */
val LocalSvgAdaptationMode = staticCompositionLocalOf { SvgAdaptationMode.AUTO }

/** Coil request extra indicating whether dark theme is currently active. */
val SvgDarkThemeExtraKey = Extras.Key(default = false)

/** Coil request extra carrying the active [SvgAdaptationMode]. */
val SvgAdaptationModeExtraKey = Extras.Key(default = SvgAdaptationMode.AUTO)

private const val SVG_CACHE_KEY_DARK = "lithub_svg_dark"
private const val SVG_CACHE_KEY_MODE = "lithub_svg_mode"

/**
 * Attaches dark-mode SVG adaptation metadata and memory-cache key discriminators to a Coil
 * [ImageRequest.Builder] so theme or mode changes immediately render the matching variant
 * without serving stale cached bitmaps (while still sharing raw network disk cache entries).
 */
fun ImageRequest.Builder.svgDarkModeAdaptation(
    isDarkTheme: Boolean,
    mode: SvgAdaptationMode,
): ImageRequest.Builder =
    apply {
        extras[SvgDarkThemeExtraKey] = isDarkTheme
        extras[SvgAdaptationModeExtraKey] = mode
        memoryCacheKeyExtra(SVG_CACHE_KEY_DARK, if (isDarkTheme) "1" else "0")
        memoryCacheKeyExtra(SVG_CACHE_KEY_MODE, mode.storageValue)
    }

/**
 * Pure-Kotlin SVG XML rewriter that adapts forced-light SVGs for dark mode before handing them
 * off to Coil's [coil3.svg.SvgDecoder] (AndroidSVG).
 */
object SvgDarkModeRewriter {
    private const val DARK_INK_PRIMARY = "#E6EDF3"
    private const val DARK_INK_SECONDARY = "#9198A1"
    private const val DARK_SURFACE_SUBTLE = "#161B22"
    private const val DARK_SURFACE_ELEVATED = "#21262D"
    private const val DARK_BORDER = "#30363D"
    private const val MIN_RESPONSIVE_SVG_WIDTH_DP = 360f
    private const val MAX_RESPONSIVE_SVG_HEIGHT_DP = 420f
    private const val MAX_DECODE_DIMENSION_PX = 2048

    internal data class SvgDecodePlan(
        val useViewBoundsAsIntrinsicSize: Boolean,
        val targetWidthPx: Int?,
        val targetHeightPx: Int?,
        val profile: SvgProfile,
    )

    private val PREFERS_DARK_CSS_REGEX =
        Regex(
            """prefers-color-scheme\s*:\s*dark""",
            RegexOption.IGNORE_CASE,
        )
    private val SVG_OPEN_TAG_REGEX =
        Regex(
            """<svg\b([^<>]*)>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    private val RECT_TAG_REGEX =
        Regex(
            """<rect\b([^<>]*)/?>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    private val TEXT_ELEMENT_REGEX =
        Regex(
            """<(text|tspan)\b([^<>]*)>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    private val COLOR_ATTR_REGEX =
        Regex(
            """\b(fill|stroke|color|stop-color)\s*=\s*(["'])([^"']+)\2""",
            RegexOption.IGNORE_CASE,
        )
    private val STYLE_ATTR_REGEX =
        Regex(
            """\bstyle\s*=\s*(["'])([^"']+)\1""",
            RegexOption.IGNORE_CASE,
        )
    private val CSS_COLOR_PROP_REGEX =
        Regex(
            """(?<![\w-])(fill|stroke|color|stop-color|background-color|background)\s*:\s*([^;}"']+)""",
            RegexOption.IGNORE_CASE,
        )
    private val SHAPE_OR_TEXT_TAG_REGEX =
        Regex(
            """<(path|text|tspan|circle|rect|line|polygon|polyline|ellipse)\b([^<>]*)/?>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    private val VIEWBOX_REGEX =
        Regex(
            """\bviewBox\s*=\s*["']\s*([+-]?[\d.]+)\s+([+-]?[\d.]+)\s+([+-]?[\d.]+)\s+([+-]?[\d.]+)\s*["']""",
            RegexOption.IGNORE_CASE,
        )
    private val ATTR_WIDTH_REGEX =
        Regex(
            """(?<![\w-])width\s*=\s*["']\s*([^"']+)\s*["']""",
            RegexOption.IGNORE_CASE,
        )
    private val ATTR_HEIGHT_REGEX =
        Regex(
            """(?<![\w-])height\s*=\s*["']\s*([^"']+)\s*["']""",
            RegexOption.IGNORE_CASE,
        )
    private val ATTR_X_REGEX =
        Regex(
            """(?<![\w-])x\s*=\s*["']\s*([^"']+)\s*["']""",
            RegexOption.IGNORE_CASE,
        )
    private val ATTR_Y_REGEX =
        Regex(
            """(?<![\w-])y\s*=\s*["']\s*([^"']+)\s*["']""",
            RegexOption.IGNORE_CASE,
        )
    private val RGB_REGEX =
        Regex(
            """^rgba?\(\s*([\d.]+%?)\s*[,\s]\s*([\d.]+%?)\s*[,\s]\s*([\d.]+%?)(?:\s*[,/]\s*([\d.]+%?))?\s*\)$""",
            RegexOption.IGNORE_CASE,
        )
    private val BADGE_SIGNATURE_REGEX =
        Regex(
            """shields\.io|badgen\.net|for-the-badge|flat-square""",
            RegexOption.IGNORE_CASE,
        )
    private val G_FILL_WHITE_REGEX =
        Regex(
            """<g\b[^<>]*\bfill\s*=\s*["'](#fff|#ffffff|white)["'][^<>]*>""",
            RegexOption.IGNORE_CASE,
        )
    private val ATTR_FILL_OR_COLOR_REGEX =
        Regex(
            """\b(fill|color)\s*=""",
            RegexOption.IGNORE_CASE,
        )
    private val ATTR_FILL_REGEX =
        Regex(
            """\bfill\s*=""",
            RegexOption.IGNORE_CASE,
        )
    private val CSS_FILL_PROP_REGEX =
        Regex(
            """\bfill\s*:""",
            RegexOption.IGNORE_CASE,
        )
    private val ATTR_STROKE_REGEX =
        Regex(
            """\bstroke\s*=""",
            RegexOption.IGNORE_CASE,
        )
    private val CSS_STROKE_PROP_REGEX =
        Regex(
            """\bstroke\s*:""",
            RegexOption.IGNORE_CASE,
        )
    private val SVG_TAG_REGEX =
        Regex(
            """<([a-zA-Z][\w:-]*)\b([^<>]*)(/?>)""",
            RegexOption.DOT_MATCHES_ALL,
        )

    private val NAMED_COLORS: Map<String, Int> =
        mapOf(
            "black" to 0x000000,
            "white" to 0xFFFFFF,
            "gray" to 0x808080,
            "grey" to 0x808080,
            "darkgray" to 0xA9A9A9,
            "darkgrey" to 0xA9A9A9,
            "dimgray" to 0x696969,
            "dimgrey" to 0x696969,
            "darkslategray" to 0x2F4F4F,
            "darkslategrey" to 0x2F4F4F,
            "lightgray" to 0xD3D3D3,
            "lightgrey" to 0xD3D3D3,
            "silver" to 0xC0C0C0,
            "gainsboro" to 0xDCDCDC,
            "whitesmoke" to 0xF5F5F5,
            "snow" to 0xFFFAFA,
            "ghostwhite" to 0xF8F8FF,
            "aliceblue" to 0xF0F8FF,
            "ivory" to 0xFFFFF0,
            "seashell" to 0xFFF5EE,
            "beige" to 0xF5F5DC,
            "linen" to 0xFAF0E6,
            "mintcream" to 0xF5FFFA,
            "azure" to 0xF0FFFF,
            "floralwhite" to 0xFFFAF0,
            "oldlace" to 0xFDF5E6,
        )

    internal data class ParsedColor(
        val r: Int,
        val g: Int,
        val b: Int,
        val alpha: Float = 1f,
    ) {
        val hsl: FloatArray by lazy { rgbToHsl(r, g, b) }
        val hue: Float get() = hsl[0]
        val saturation: Float get() = hsl[1]
        val lightness: Float get() = hsl[2]
        val chroma: Float get() = (max(r, max(g, b)) - min(r, min(g, b))) / 255f
        val isNeutral: Boolean get() = chroma <= 0.08f || saturation <= 0.16f
        val isDarkInk: Boolean get() = isNeutral && lightness <= 0.35f
        val isVeryDarkInk: Boolean get() = isNeutral && lightness <= 0.18f
        val isNearWhite: Boolean get() = isNeutral && lightness >= 0.94f
        val isLightGray: Boolean get() = isNeutral && lightness in 0.78f..0.94f
        val isVibrantColor: Boolean get() = saturation >= 0.30f && lightness in 0.22f..0.78f

        fun toHexOrRgba(): String =
            if (alpha < 0.999f) {
                val aStr = String.format(Locale.US, "%.3f", alpha).trimEnd('0').trimEnd('.')
                "rgba($r,$g,$b,$aStr)"
            } else {
                String.format(Locale.US, "#%02X%02X%02X", r, g, b)
            }
    }

    internal data class SvgProfile(
        val hasPrefersDark: Boolean,
        val isLikelyBadge: Boolean,
        val hasLightCanvasBackground: Boolean,
        val hasDarkInk: Boolean,
        val hasLightText: Boolean,
        val hasVibrantFill: Boolean,
        val hasImplicitBlackElements: Boolean,
        val svgWidth: Float?,
        val svgHeight: Float?,
    )

    private val NON_RENDERED_CONTAINER_TAG_NAMES = listOf("clipPath", "mask", "pattern")
    private val FOREIGN_OBJECT_TAG_NAMES = listOf("foreignObject")
    private val STYLE_TAG_NAMES = listOf("style")
    private val HTML_INNER_TAG_STRIP_REGEX = Regex("""<[^<>]+>""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val CSS_FONT_SIZE_REGEX = Regex("""\bfont-size\s*:\s*([\d.]+)\s*(?:px|pt)?""", RegexOption.IGNORE_CASE)
    private val CSS_FONT_WEIGHT_REGEX = Regex("""\bfont-weight\s*:\s*([\w]+)""", RegexOption.IGNORE_CASE)
    private val CSS_TEXT_ALIGN_REGEX =
        Regex("""\btext-align\s*:\s*(left|center|right|start|end)""", RegexOption.IGNORE_CASE)
    private val CSS_FONT_FAMILY_REGEX = Regex("""\bfont-family\s*:\s*([^;}"']+)""", RegexOption.IGNORE_CASE)
    private val CSS_TEXT_COLOR_REGEX = Regex("""(?<![\w-])color\s*:\s*([^;}"']+)""", RegexOption.IGNORE_CASE)

    /**
     * Converts simple single-text `<foreignObject><div>...</div></foreignObject>` elements into
     * native SVG `<text>` elements so AndroidSVG (which drops `<foreignObject>`) renders them.
     */
    internal fun convertSimpleForeignObjectText(svgXml: String): String {
        if (!svgXml.contains("<foreignObject", ignoreCase = true)) return svgXml
        val blocks = SvgTagScanner.findPairedTagBlocks(svgXml, FOREIGN_OBJECT_TAG_NAMES)
        return SvgTagScanner.replaceTagBlocks(svgXml, blocks) { block ->
            val attrs = svgXml.substring(block.attrsStart, block.openTagEnd)
            val inner = svgXml.substring(block.openTagEnd + 1, block.closeTagStart)
            val plainText =
                inner
                    .replace(HTML_INNER_TAG_STRIP_REGEX, " ")
                    .replace(WHITESPACE_REGEX, " ")
                    .trim()
            if (plainText.isEmpty()) return@replaceTagBlocks svgXml.substring(block.start, block.endExclusive)
            val x = parseNumericDimension(ATTR_X_REGEX.find(attrs)?.groupValues?.get(1)) ?: 0f
            val y = parseNumericDimension(ATTR_Y_REGEX.find(attrs)?.groupValues?.get(1)) ?: 0f
            val w = parseNumericDimension(ATTR_WIDTH_REGEX.find(attrs)?.groupValues?.get(1)) ?: 0f
            val h = parseNumericDimension(ATTR_HEIGHT_REGEX.find(attrs)?.groupValues?.get(1)) ?: 0f
            val style =
                STYLE_ATTR_REGEX
                    .find(attrs)
                    ?.groupValues
                    ?.get(2)
                    .orEmpty()
            val fontSize =
                CSS_FONT_SIZE_REGEX
                    .find(style)
                    ?.groupValues
                    ?.get(1)
                    ?.toFloatOrNull() ?: 12f
            val fontWeight = CSS_FONT_WEIGHT_REGEX.find(style)?.groupValues?.get(1) ?: "400"
            val textAlign =
                CSS_TEXT_ALIGN_REGEX
                    .find(style)
                    ?.groupValues
                    ?.get(1)
                    ?.lowercase(Locale.US) ?: "start"
            val fontFamily =
                CSS_FONT_FAMILY_REGEX
                    .find(style)
                    ?.groupValues
                    ?.get(1)
                    ?.trim() ?: "sans-serif"
            val fillColor =
                CSS_TEXT_COLOR_REGEX
                    .find(style)
                    ?.groupValues
                    ?.get(1)
                    ?.let(::extractFirstColor)
            val fillHex = fillColor?.toHexOrRgba() ?: "#000000"
            val (anchor, textX) =
                when (textAlign) {
                    "center" -> "middle" to (x + w / 2f)
                    "right", "end" -> "end" to (x + w)
                    else -> "start" to x
                }
            val textY = if (h > 0f) y + h / 2f + fontSize * 0.35f else y + fontSize
            val escapedText =
                plainText
                    .replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
            """<text x="${formatSvgNumber(textX)}" y="${formatSvgNumber(textY)}" """ +
                """font-size="${formatSvgNumber(fontSize)}" font-weight="$fontWeight" """ +
                """font-family="$fontFamily" text-anchor="$anchor" fill="$fillHex">$escapedText</text>"""
        }
    }

    private fun stripNonRenderedRectContainers(svgXml: String): String {
        val blocks = SvgTagScanner.findPairedTagBlocks(svgXml, NON_RENDERED_CONTAINER_TAG_NAMES)
        return SvgTagScanner.replaceTagBlocks(svgXml, blocks) { block ->
            " ".repeat(block.endExclusive - block.start)
        }
    }

    /**
     * Ensures that an SVG with explicit numeric `width` and `height` attributes but no `viewBox`
     * (such as shields.io and GitHub Actions workflow badges) receives `viewBox="0 0 W H"`.
     *
     * Without an explicit `viewBox`, Coil 3.2.0's `SvgDecoder(scaleToDensity = true)` multiplies
     * `svgWidth`/`svgHeight` by screen density BEFORE synthesizing the missing `viewBox`, which
     * makes AndroidSVG render the badge into only the top-left `1/density` corner of the bitmap
     * (~7-8dp tall with huge blank space on the right).
     */
    internal fun ensureViewBox(svgXml: String): String {
        val svgMatch = SVG_OPEN_TAG_REGEX.find(svgXml) ?: return svgXml
        val svgAttrs = svgMatch.groupValues[1]
        if (VIEWBOX_REGEX.containsMatchIn(svgAttrs)) return svgXml

        val explicitWidth =
            parseExplicitCssPxDimension(
                ATTR_WIDTH_REGEX
                    .find(svgAttrs)
                    ?.groupValues
                    ?.get(1)
                    ?.trim(),
            ) ?: return svgXml
        val explicitHeight =
            parseExplicitCssPxDimension(
                ATTR_HEIGHT_REGEX
                    .find(svgAttrs)
                    ?.groupValues
                    ?.get(1)
                    ?.trim(),
            ) ?: return svgXml

        val wStr = formatSvgNumber(explicitWidth)
        val hStr = formatSvgNumber(explicitHeight)
        return svgXml.replaceRange(
            svgMatch.range,
            "<svg$svgAttrs viewBox=\"0 0 $wStr $hStr\">",
        )
    }

    private fun formatSvgNumber(value: Float): String {
        val rounded = value.roundToInt()
        return if (abs(value - rounded) < 0.001f) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    /**
     * Computes optimal Coil decode dimensions & `useViewBoundsAsIntrinsicSize` for an SVG so:
     * - SVGs with explicit pixel `width`/`height` larger than a normalized `viewBox` (e.g.
     *   `width="800" height="400" viewBox="0 0 100 50"`) aren't collapsed to tiny `viewBox` sizes.
     * - Responsive SVGs with percentage/missing `width`/`height` and small `viewBox` (e.g.
     *   `width="100%" viewBox="0 0 180 80"`) decode at full display resolution instead of tiny stamps.
     * - Shields.io / compact badges and small icons (`<= 48dp`) keep their crisp natural size.
     */
    internal fun resolveDecodePlan(
        svgXml: String,
        density: Float,
        isOriginalSizeRequest: Boolean,
    ): SvgDecodePlan {
        val safeDensity = density.coerceIn(1f, 4.5f)
        val svgAttrs =
            SVG_OPEN_TAG_REGEX
                .find(svgXml)
                ?.groupValues
                ?.get(1)
                .orEmpty()
        val viewBoxMatch = VIEWBOX_REGEX.find(svgAttrs)
        val vbWidth =
            viewBoxMatch
                ?.groupValues
                ?.get(3)
                ?.toFloatOrNull()
                ?.takeIf { it > 0f }
        val vbHeight =
            viewBoxMatch
                ?.groupValues
                ?.get(4)
                ?.toFloatOrNull()
                ?.takeIf { it > 0f }

        val rawWidthAttr =
            ATTR_WIDTH_REGEX
                .find(svgAttrs)
                ?.groupValues
                ?.get(1)
                ?.trim()
        val rawHeightAttr =
            ATTR_HEIGHT_REGEX
                .find(svgAttrs)
                ?.groupValues
                ?.get(1)
                ?.trim()
        val explicitWidth = parseExplicitCssPxDimension(rawWidthAttr)
        val explicitHeight = parseExplicitCssPxDimension(rawHeightAttr)

        val profile = analyzeSvg(svgXml)

        // Case 1: Both explicit numeric width & height are present (not % / auto).
        if (explicitWidth != null && explicitHeight != null) {
            if (isOriginalSizeRequest &&
                !profile.isLikelyBadge &&
                explicitWidth >= 64f &&
                explicitHeight >= 32f &&
                explicitWidth < MIN_RESPONSIVE_SVG_WIDTH_DP
            ) {
                val (scaledW, scaledH) = scaleToReadableDp(explicitWidth, explicitHeight)
                return SvgDecodePlan(
                    useViewBoundsAsIntrinsicSize = false,
                    targetWidthPx = (scaledW * safeDensity).roundToInt().coerceIn(1, MAX_DECODE_DIMENSION_PX),
                    targetHeightPx = (scaledH * safeDensity).roundToInt().coerceIn(1, MAX_DECODE_DIMENSION_PX),
                    profile = profile,
                )
            }
            return SvgDecodePlan(
                useViewBoundsAsIntrinsicSize = false,
                targetWidthPx = null,
                targetHeightPx = null,
                profile = profile,
            )
        }

        // Case 2: One explicit numeric dimension + viewBox aspect ratio.
        if (vbWidth != null && vbHeight != null && (explicitWidth != null || explicitHeight != null)) {
            val aspect = vbWidth / vbHeight
            val logicalW = explicitWidth ?: (explicitHeight!! * aspect)
            val logicalH = explicitHeight ?: (explicitWidth!! / aspect)
            val (finalW, finalH) =
                if (
                    isOriginalSizeRequest &&
                    !profile.isLikelyBadge &&
                    logicalW >= 64f &&
                    logicalH >= 32f &&
                    logicalW < MIN_RESPONSIVE_SVG_WIDTH_DP
                ) {
                    scaleToReadableDp(logicalW, logicalH)
                } else {
                    logicalW to logicalH
                }
            return SvgDecodePlan(
                useViewBoundsAsIntrinsicSize = true,
                targetWidthPx = (finalW * safeDensity).roundToInt().coerceIn(1, MAX_DECODE_DIMENSION_PX),
                targetHeightPx = (finalH * safeDensity).roundToInt().coerceIn(1, MAX_DECODE_DIMENSION_PX),
                profile = profile,
            )
        }

        // Case 3: Missing or percentage width/height with a valid viewBox (e.g. width="100%").
        if (vbWidth != null && vbHeight != null) {
            if (isOriginalSizeRequest && !profile.isLikelyBadge && vbWidth < MIN_RESPONSIVE_SVG_WIDTH_DP) {
                val (scaledW, scaledH) = scaleToReadableDp(vbWidth, vbHeight)
                return SvgDecodePlan(
                    useViewBoundsAsIntrinsicSize = true,
                    targetWidthPx = (scaledW * safeDensity).roundToInt().coerceIn(1, MAX_DECODE_DIMENSION_PX),
                    targetHeightPx = (scaledH * safeDensity).roundToInt().coerceIn(1, MAX_DECODE_DIMENSION_PX),
                    profile = profile,
                )
            }
            return SvgDecodePlan(
                useViewBoundsAsIntrinsicSize = true,
                targetWidthPx = null,
                targetHeightPx = null,
                profile = profile,
            )
        }

        return SvgDecodePlan(
            useViewBoundsAsIntrinsicSize = true,
            targetWidthPx = null,
            targetHeightPx = null,
            profile = profile,
        )
    }

    private fun scaleToReadableDp(
        widthDp: Float,
        heightDp: Float,
    ): Pair<Float, Float> {
        val aspect = (widthDp / heightDp).coerceIn(0.1f, 20f)
        var targetW = max(widthDp, MIN_RESPONSIVE_SVG_WIDTH_DP)
        var targetH = targetW / aspect
        if (targetH > MAX_RESPONSIVE_SVG_HEIGHT_DP) {
            targetH = MAX_RESPONSIVE_SVG_HEIGHT_DP
            targetW = targetH * aspect
        }
        return targetW to targetH
    }

    private fun parseExplicitCssPxDimension(raw: String?): Float? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim().lowercase(Locale.US)
        if (trimmed.endsWith("%") || trimmed == "auto" || trimmed.endsWith("em") || trimmed.endsWith("rem")) {
            return null
        }
        val value =
            when {
                trimmed.endsWith("px") -> trimmed.removeSuffix("px").trim().toFloatOrNull()
                trimmed.endsWith("pt") ->
                    trimmed
                        .removeSuffix("pt")
                        .trim()
                        .toFloatOrNull()
                        ?.times(4f / 3f)
                else -> trimmed.toFloatOrNull()
            }
        return value?.takeIf { it > 0f && it.isFinite() }
    }

    /**
     * Adapts [svgXml] for dark theme according to [mode]. Returns [svgXml] unchanged when
     * [isDarkTheme] is false, [mode] is [SvgAdaptationMode.OFF], or the SVG is already dark-aware.
     */
    fun adapt(
        svgXml: String,
        isDarkTheme: Boolean,
        mode: SvgAdaptationMode,
    ): String {
        if (!isDarkTheme || mode == SvgAdaptationMode.OFF || !svgXml.contains("<svg", ignoreCase = true)) {
            return svgXml
        }
        return adaptWithProfile(
            svgXml = svgXml,
            isDarkTheme = isDarkTheme,
            mode = mode,
            profile = analyzeSvg(svgXml),
        )
    }

    internal fun adaptWithProfile(
        svgXml: String,
        isDarkTheme: Boolean,
        mode: SvgAdaptationMode,
        profile: SvgProfile,
    ): String {
        if (!isDarkTheme || mode == SvgAdaptationMode.OFF || !svgXml.contains("<svg", ignoreCase = true)) {
            return svgXml
        }
        return if (shouldAdapt(mode, profile)) {
            applyDarkModeRewrites(svgXml, mode, profile)
        } else {
            svgXml
        }
    }

    private fun shouldAdapt(
        mode: SvgAdaptationMode,
        profile: SvgProfile,
    ): Boolean {
        if (profile.hasPrefersDark || profile.isLikelyBadge) return false
        return when (mode) {
            SvgAdaptationMode.OFF -> false
            SvgAdaptationMode.SMART_INVERT -> true
            SvgAdaptationMode.AUTO -> {
                val looksForcedLight =
                    profile.hasLightCanvasBackground ||
                        profile.hasDarkInk ||
                        profile.hasImplicitBlackElements
                // If it has no white canvas, no dark ink, and no implicit black elements (e.g. an
                // already-light-on-transparent dark-mode logo or a colorful illustration), leave it be.
                // If it has white/light text on vibrant shapes with no white canvas and no dark ink,
                // it's already dark-mode friendly (e.g. custom badges/banners).
                val hasOnlyImplicitBlack = !profile.hasLightCanvasBackground && !profile.hasDarkInk
                val isDarkFriendlyBanner = profile.hasLightText && profile.hasVibrantFill && hasOnlyImplicitBlack
                looksForcedLight && !isDarkFriendlyBanner
            }
        }
    }

    private fun applyDarkModeRewrites(
        svgXml: String,
        mode: SvgAdaptationMode,
        profile: SvgProfile,
    ): String {
        var result = svgXml

        // 1. Neutralize hardcoded white/near-white full-canvas background <rect> elements so they
        // blend seamlessly into both standard dark surfaces and Pure Black AMOLED surfaces.
        result = rewriteCanvasBackgroundRects(result, profile.svgWidth, profile.svgHeight)

        // 2. Preserve white/light text in <text>/<tspan> by tagging them temporarily or handling
        // element-level attributes carefully.
        result = rewriteElementAttributes(result, mode, profile)

        // 3. Rewrite <style> CSS blocks.
        val styleBlocks = SvgTagScanner.findPairedTagBlocks(result, STYLE_TAG_NAMES)
        if (styleBlocks.isNotEmpty()) {
            val beforeStyleRewrite = result
            result =
                SvgTagScanner.replaceTagBlocks(beforeStyleRewrite, styleBlocks) { block ->
                    val open = beforeStyleRewrite.substring(block.start, block.openTagEnd + 1)
                    val css = beforeStyleRewrite.substring(block.openTagEnd + 1, block.closeTagStart)
                    val close = beforeStyleRewrite.substring(block.closeTagStart, block.endExclusive)
                    open + rewriteCssDeclarations(css, mode, isCanvasBackgroundContext = false) + close
                }
        }

        // 4. Handle monochrome SVGs that rely on SVG's implicit black default fill (e.g., Octicons,
        // SimpleIcons, or minimal diagrams with `<path d="..."/>` and no explicit `fill`).
        if (profile.hasImplicitBlackElements) {
            result = injectRootDefaultLightInk(result)
        }

        return result
    }

    private fun analyzeSvg(svgXml: String): SvgProfile {
        val hasPrefersDark = PREFERS_DARK_CSS_REGEX.containsMatchIn(svgXml)
        val svgMatch = SVG_OPEN_TAG_REGEX.find(svgXml)
        val svgAttrs = svgMatch?.groupValues?.get(1).orEmpty()

        val viewBoxMatch = VIEWBOX_REGEX.find(svgAttrs)
        val vbWidth = viewBoxMatch?.groupValues?.get(3)?.toFloatOrNull()
        val vbHeight = viewBoxMatch?.groupValues?.get(4)?.toFloatOrNull()
        val svgWidth = parseNumericDimension(ATTR_WIDTH_REGEX.find(svgAttrs)?.groupValues?.get(1)) ?: vbWidth
        val svgHeight = parseNumericDimension(ATTR_HEIGHT_REGEX.find(svgAttrs)?.groupValues?.get(1)) ?: vbHeight

        var hasLightCanvasBackground = false
        // Check root <svg style="background: #fff">
        val rootStyle =
            STYLE_ATTR_REGEX
                .find(svgAttrs)
                ?.groupValues
                ?.get(2)
                .orEmpty()
        if (rootStyle.isNotEmpty()) {
            for (m in CSS_COLOR_PROP_REGEX.findAll(rootStyle)) {
                val prop = m.groupValues[1].lowercase(Locale.US)
                if (prop == "background" || prop == "background-color") {
                    val color = extractFirstColor(m.groupValues[2])
                    if (color != null && color.isNearWhite) {
                        hasLightCanvasBackground = true
                    }
                }
            }
        }

        // Check full-canvas background <rect> outside <clipPath>/<mask>/<pattern>.
        // Shields-style badges put a white mask <rect width="W" height="H" fill="#fff"/> inside
        // <clipPath id="r"> which must NOT be treated as a page background.
        val renderedXml = stripNonRenderedRectContainers(svgXml)
        for (rectMatch in RECT_TAG_REGEX.findAll(renderedXml).take(4)) {
            val attrs = rectMatch.groupValues[1]
            if (isCanvasBackgroundRect(attrs, svgWidth, svgHeight)) {
                val fill = extractRectFillColor(attrs)
                if (fill != null && fill.isNearWhite) {
                    hasLightCanvasBackground = true
                    break
                }
            }
        }

        var hasDarkInk = false
        var hasVibrantFill = false
        for (m in COLOR_ATTR_REGEX.findAll(svgXml)) {
            val prop = m.groupValues[1].lowercase(Locale.US)
            val parsed = parseColor(m.groupValues[3]) ?: continue
            if (parsed.isDarkInk) hasDarkInk = true
            if (prop == "fill" && parsed.isVibrantColor) hasVibrantFill = true
        }
        for (m in STYLE_ATTR_REGEX.findAll(svgXml)) {
            for (cssMatch in CSS_COLOR_PROP_REGEX.findAll(m.groupValues[2])) {
                val prop = cssMatch.groupValues[1].lowercase(Locale.US)
                val parsed = extractFirstColor(cssMatch.groupValues[2]) ?: continue
                if (parsed.isDarkInk) hasDarkInk = true
                if (prop == "fill" && parsed.isVibrantColor) hasVibrantFill = true
            }
        }
        val styleBlocks = SvgTagScanner.findPairedTagBlocks(svgXml, STYLE_TAG_NAMES)
        for (styleBlock in styleBlocks) {
            val css = svgXml.substring(styleBlock.openTagEnd + 1, styleBlock.closeTagStart)
            for (cssMatch in CSS_COLOR_PROP_REGEX.findAll(css)) {
                val prop = cssMatch.groupValues[1].lowercase(Locale.US)
                val parsed = extractFirstColor(cssMatch.groupValues[2]) ?: continue
                if (parsed.isDarkInk) hasDarkInk = true
                if (prop == "fill" && parsed.isVibrantColor) hasVibrantFill = true
            }
        }

        // Detect light text (e.g. white text on colored badges)
        var hasLightText = false
        for (textMatch in TEXT_ELEMENT_REGEX.findAll(svgXml)) {
            val attrs = textMatch.groupValues[2]
            val fillAttr =
                COLOR_ATTR_REGEX
                    .findAll(attrs)
                    .firstOrNull { it.groupValues[1].equals("fill", ignoreCase = true) }
                    ?.groupValues
                    ?.get(3)
            val fillColor = fillAttr?.let(::parseColor)
            if (fillColor != null && fillColor.lightness >= 0.85f) {
                hasLightText = true
                break
            }
        }
        // Also check parent <g fill="#fff"> wrapping <text> (very common in shields.io!)
        if (!hasLightText && svgXml.contains("<text", ignoreCase = true)) {
            if (G_FILL_WHITE_REGEX.containsMatchIn(svgXml)) {
                hasLightText = true
            }
        }

        // Badge heuristic:
        // 1. Explicit shields.io / badgen markers, OR
        // 2. Compact horizontal badge geometry (height <= 44, width >= height * 1.4) with
        //    white/light text, NO white canvas background, and either a vibrant fill, gradient,
        //    or shields.io-style flat badge structure (e.g. for-the-badge dark gray badges).
        val isCompactHorizontal =
            svgHeight != null &&
                svgWidth != null &&
                svgHeight <= 44f &&
                svgWidth >= svgHeight * 1.4f
        val hasFlatBadgeStructure =
            svgXml.contains("shape-rendering=\"crispEdges\"", ignoreCase = true) ||
                (
                    svgXml.contains(
                        "role=\"img\"",
                        ignoreCase = true,
                    ) &&
                        svgXml.contains("aria-label=", ignoreCase = true)
                )
        val isLikelyBadge =
            !hasLightCanvasBackground &&
                (
                    BADGE_SIGNATURE_REGEX.containsMatchIn(svgXml) ||
                        (
                            isCompactHorizontal &&
                                (
                                    (
                                        hasLightText &&
                                            (
                                                hasVibrantFill ||
                                                    svgXml.contains("linearGradient", ignoreCase = true) ||
                                                    hasFlatBadgeStructure
                                            )
                                    ) ||
                                        (
                                            hasFlatBadgeStructure &&
                                                hasVibrantFill &&
                                                svgXml.contains("<text", ignoreCase = true)
                                        )
                                )
                        )
                )

        // Implicit black elements: root <svg> has no explicit fill/color, and at least one
        // drawable element has no fill attribute and no fill in style, and no <style> fill rule.
        val rootHasFillOrColor = ATTR_FILL_OR_COLOR_REGEX.containsMatchIn(svgAttrs)
        val styleBlockDefinesFill =
            styleBlocks.any { block ->
                CSS_FILL_PROP_REGEX.containsMatchIn(svgXml.substring(block.openTagEnd + 1, block.closeTagStart))
            }
        var hasImplicitBlackElements = false
        if (!rootHasFillOrColor && !styleBlockDefinesFill && !hasVibrantFill && !hasLightText) {
            for (el in SHAPE_OR_TEXT_TAG_REGEX.findAll(svgXml)) {
                val attrs = el.groupValues[2]
                val hasFill =
                    ATTR_FILL_REGEX.containsMatchIn(attrs) ||
                        CSS_FILL_PROP_REGEX.containsMatchIn(attrs)
                val hasStroke =
                    ATTR_STROKE_REGEX.containsMatchIn(attrs) ||
                        CSS_STROKE_PROP_REGEX.containsMatchIn(attrs)
                if (!hasFill && !hasStroke) {
                    hasImplicitBlackElements = true
                    break
                }
            }
        }

        return SvgProfile(
            hasPrefersDark = hasPrefersDark,
            isLikelyBadge = isLikelyBadge,
            hasLightCanvasBackground = hasLightCanvasBackground,
            hasDarkInk = hasDarkInk,
            hasLightText = hasLightText,
            hasVibrantFill = hasVibrantFill,
            hasImplicitBlackElements = hasImplicitBlackElements,
            svgWidth = svgWidth,
            svgHeight = svgHeight,
        )
    }

    private fun rewriteCanvasBackgroundRects(
        svgXml: String,
        svgWidth: Float?,
        svgHeight: Float?,
    ): String {
        var seenRects = 0
        val nonRenderedRanges =
            SvgTagScanner.findPairedTagBlocks(svgXml, NON_RENDERED_CONTAINER_TAG_NAMES).map {
                it.start until it.endExclusive
            }
        var rangeIdx = 0
        return RECT_TAG_REGEX.replace(svgXml) { match ->
            while (rangeIdx < nonRenderedRanges.size && nonRenderedRanges[rangeIdx].last < match.range.first) {
                rangeIdx++
            }
            if (rangeIdx < nonRenderedRanges.size && match.range.first in nonRenderedRanges[rangeIdx]) {
                return@replace match.value
            }
            seenRects++
            if (seenRects > 4) return@replace match.value
            val attrs = match.groupValues[1]
            if (!isCanvasBackgroundRect(attrs, svgWidth, svgHeight)) return@replace match.value
            val fill = extractRectFillColor(attrs) ?: return@replace match.value
            if (!fill.isNearWhite) return@replace match.value

            // Replace white canvas background fill with transparent so it matches dark/AMOLED surface.
            var updated =
                COLOR_ATTR_REGEX.replace(match.value) { attrMatch ->
                    if (attrMatch.groupValues[1].equals("fill", ignoreCase = true)) {
                        val q = attrMatch.groupValues[2]
                        "fill=${q}none$q"
                    } else {
                        attrMatch.value
                    }
                }
            updated =
                STYLE_ATTR_REGEX.replace(updated) { styleMatch ->
                    val q = styleMatch.groupValues[1]
                    val replacedStyle =
                        CSS_COLOR_PROP_REGEX.replace(styleMatch.groupValues[2]) { cssMatch ->
                            val prop = cssMatch.groupValues[1]
                            if (prop.equals("fill", ignoreCase = true)) {
                                "$prop: none"
                            } else {
                                cssMatch.value
                            }
                        }
                    "style=$q$replacedStyle$q"
                }
            updated
        }
    }

    private fun rewriteElementAttributes(
        svgXml: String,
        mode: SvgAdaptationMode,
        profile: SvgProfile,
    ): String {
        // Rewrite tags one by one so we know whether we're inside <text>/<tspan> or <svg>.
        return SVG_TAG_REGEX.replace(svgXml) { tagMatch ->
            val tagName = tagMatch.groupValues[1].lowercase(Locale.US)
            val attrs = tagMatch.groupValues[2]
            val closing = tagMatch.groupValues[3]
            if (attrs.isBlank()) return@replace tagMatch.value

            val isTextTag = tagName == "text" || tagName == "tspan"
            val isRootSvg = tagName == "svg"

            var newAttrs =
                COLOR_ATTR_REGEX.replace(attrs) { attrMatch ->
                    val prop = attrMatch.groupValues[1]
                    val quote = attrMatch.groupValues[2]
                    val rawValue = attrMatch.groupValues[3]
                    val mapped =
                        mapColorValue(
                            rawValue = rawValue,
                            property = prop.lowercase(Locale.US),
                            mode = mode,
                            isTextElement = isTextTag,
                            isCanvasBackground = false,
                            allowNearWhiteSurfaceRemap = profile.hasDarkInk || profile.hasLightCanvasBackground,
                        )
                    if (mapped == null) attrMatch.value else "$prop=$quote$mapped$quote"
                }

            newAttrs =
                STYLE_ATTR_REGEX.replace(newAttrs) { styleMatch ->
                    val quote = styleMatch.groupValues[1]
                    val styleBody = styleMatch.groupValues[2]
                    val rewritten =
                        rewriteCssDeclarations(
                            css = styleBody,
                            mode = mode,
                            isCanvasBackgroundContext = isRootSvg,
                            isTextElement = isTextTag,
                            allowNearWhiteSurfaceRemap = profile.hasDarkInk || profile.hasLightCanvasBackground,
                        )
                    "style=$quote$rewritten$quote"
                }

            "<${tagMatch.groupValues[1]}$newAttrs$closing"
        }
    }

    private fun rewriteCssDeclarations(
        css: String,
        mode: SvgAdaptationMode,
        isCanvasBackgroundContext: Boolean,
        isTextElement: Boolean = false,
        allowNearWhiteSurfaceRemap: Boolean = true,
    ): String {
        return CSS_COLOR_PROP_REGEX.replace(css) { match ->
            val prop = match.groupValues[1]
            val propLower = prop.lowercase(Locale.US)
            val value = match.groupValues[2]
            val isBgProp = propLower == "background" || propLower == "background-color"

            val colorToken = findFirstColorToken(value) ?: return@replace match.value
            val mapped =
                mapColorValue(
                    rawValue = colorToken.value,
                    property = propLower,
                    mode = mode,
                    isTextElement = isTextElement,
                    isCanvasBackground = isCanvasBackgroundContext || isBgProp,
                    allowNearWhiteSurfaceRemap = allowNearWhiteSurfaceRemap,
                ) ?: return@replace match.value

            val updatedValue = value.replaceRange(colorToken.range, mapped)
            "$prop: $updatedValue"
        }
    }

    private fun mapColorValue(
        rawValue: String,
        property: String,
        mode: SvgAdaptationMode,
        isTextElement: Boolean,
        isCanvasBackground: Boolean,
        allowNearWhiteSurfaceRemap: Boolean,
    ): String? {
        val trimmed = rawValue.trim()
        if (trimmed.equals("none", ignoreCase = true) ||
            trimmed.equals("transparent", ignoreCase = true) ||
            trimmed.equals("currentColor", ignoreCase = true) ||
            trimmed.startsWith("url(", ignoreCase = true)
        ) {
            return null
        }

        val color = parseColor(trimmed) ?: return null

        // Background CSS properties on <svg> or root containers: turn white/near-white transparent.
        if (isCanvasBackground && color.isNearWhite) {
            return "transparent"
        }

        // Never darken white/light text in dark mode.
        if (isTextElement && color.lightness >= 0.72f) {
            return null
        }

        return when (mode) {
            SvgAdaptationMode.OFF -> null

            SvgAdaptationMode.AUTO ->
                mapColorAuto(
                    color = color,
                    property = property,
                    isTextElement = isTextElement,
                    allowNearWhiteSurfaceRemap = allowNearWhiteSurfaceRemap,
                )

            SvgAdaptationMode.SMART_INVERT ->
                mapColorSmartInvert(
                    color = color,
                    property = property,
                    isCanvasBackground = isCanvasBackground,
                )
        }
    }

    private fun mapColorAuto(
        color: ParsedColor,
        property: String,
        isTextElement: Boolean = false,
        allowNearWhiteSurfaceRemap: Boolean,
    ): String? {
        // Lift dark saturated text (e.g. navy/purple labels from stripped light banners) so it
        // remains legible on dark/AMOLED surfaces while keeping its hue intact.
        if (!color.isNeutral) {
            if (isTextElement && allowNearWhiteSurfaceRemap && color.lightness < 0.45f) {
                val (r, g, b) = hslToRgb(color.hue, color.saturation.coerceAtMost(0.65f), 0.78f)
                return ParsedColor(r, g, b, color.alpha).toHexOrRgba()
            }
            return null
        }

        return when {
            color.isVeryDarkInk -> withAlpha(DARK_INK_PRIMARY, color.alpha)
            color.isDarkInk -> withAlpha(DARK_INK_SECONDARY, color.alpha)
            color.isNearWhite -> {
                if (property == "stroke") {
                    withAlpha(DARK_BORDER, color.alpha)
                } else if (allowNearWhiteSurfaceRemap) {
                    withAlpha(DARK_SURFACE_SUBTLE, color.alpha)
                } else {
                    null
                }
            }
            color.isLightGray -> {
                if (property == "stroke") {
                    withAlpha(DARK_BORDER, color.alpha)
                } else {
                    withAlpha(DARK_SURFACE_ELEVATED, color.alpha)
                }
            }
            else -> null
        }
    }

    private fun mapColorSmartInvert(
        color: ParsedColor,
        property: String,
        isCanvasBackground: Boolean,
    ): String? {
        if (isCanvasBackground && color.isNearWhite) return "transparent"
        if (color.isNeutral) {
            return mapColorAuto(color, property, allowNearWhiteSurfaceRemap = true)
                ?: invertLightnessPreservingHue(color)
        }
        // For saturated colors, invert lightness while preserving hue (so pastel light boxes
        // become deep dark boxes and dark navy text becomes readable light blue).
        if (color.lightness > 0.72f || color.lightness < 0.30f) {
            return invertLightnessPreservingHue(color)
        }
        // Mid-tone brand colors are already legible on dark surfaces; preserve them.
        return null
    }

    private fun invertLightnessPreservingHue(color: ParsedColor): String {
        val h = color.hue
        val s = color.saturation
        val newL = (1f - color.lightness).coerceIn(0.10f, 0.90f)
        val (r, g, b) = hslToRgb(h, s, newL)
        return ParsedColor(r, g, b, color.alpha).toHexOrRgba()
    }

    private fun withAlpha(
        hex: String,
        alpha: Float,
    ): String {
        if (alpha >= 0.999f) return hex
        val parsed = parseColor(hex) ?: return hex
        return parsed.copy(alpha = alpha).toHexOrRgba()
    }

    private fun injectRootDefaultLightInk(svgXml: String): String {
        val match = SVG_OPEN_TAG_REGEX.find(svgXml) ?: return svgXml
        val attrs = match.groupValues[1]
        return svgXml.replaceRange(
            match.range,
            "<svg$attrs fill=\"$DARK_INK_PRIMARY\" color=\"$DARK_INK_PRIMARY\">",
        )
    }

    private fun isCanvasBackgroundRect(
        attrs: String,
        svgWidth: Float?,
        svgHeight: Float?,
    ): Boolean {
        val wStr =
            ATTR_WIDTH_REGEX
                .find(attrs)
                ?.groupValues
                ?.get(1)
                ?.trim() ?: return false
        val hStr =
            ATTR_HEIGHT_REGEX
                .find(attrs)
                ?.groupValues
                ?.get(1)
                ?.trim() ?: return false
        val xVal = parseNumericDimension(ATTR_X_REGEX.find(attrs)?.groupValues?.get(1)) ?: 0f
        val yVal = parseNumericDimension(ATTR_Y_REGEX.find(attrs)?.groupValues?.get(1)) ?: 0f
        if (abs(xVal) > 4f || abs(yVal) > 4f) return false

        val coversWidth =
            wStr == "100%" ||
                (svgWidth != null && (parseNumericDimension(wStr) ?: 0f) >= svgWidth * 0.90f)
        val coversHeight =
            hStr == "100%" ||
                (svgHeight != null && (parseNumericDimension(hStr) ?: 0f) >= svgHeight * 0.90f)
        return coversWidth && coversHeight
    }

    private fun extractRectFillColor(attrs: String): ParsedColor? {
        val fillAttr =
            COLOR_ATTR_REGEX
                .findAll(attrs)
                .firstOrNull { it.groupValues[1].equals("fill", ignoreCase = true) }
                ?.groupValues
                ?.get(3)
        if (fillAttr != null) return parseColor(fillAttr)

        val styleAttr = STYLE_ATTR_REGEX.find(attrs)?.groupValues?.get(2) ?: return null
        val styleFill =
            CSS_COLOR_PROP_REGEX
                .findAll(styleAttr)
                .firstOrNull { it.groupValues[1].equals("fill", ignoreCase = true) }
                ?.groupValues
                ?.get(2)
        return styleFill?.let(::extractFirstColor)
    }

    private fun parseNumericDimension(raw: String?): Float? {
        if (raw.isNullOrBlank()) return null
        val cleaned =
            raw
                .trim()
                .removeSuffix("px")
                .removeSuffix("pt")
                .trim()
        return cleaned.toFloatOrNull()
    }

    private val COLOR_TOKEN_REGEX =
        Regex(
            """#[0-9a-fA-F]{3,8}\b|rgba?\([^)]+\)|\b(?:black|white|gray|grey|darkgray|darkgrey|dimgray|dimgrey|""" +
                """darkslategray|darkslategrey|lightgray|lightgrey|silver|gainsboro|whitesmoke|snow|ghostwhite|""" +
                """aliceblue|ivory|seashell|beige|linen|mintcream|azure|floralwhite|oldlace)\b""",
            RegexOption.IGNORE_CASE,
        )

    private fun findFirstColorToken(value: String): MatchResult? = COLOR_TOKEN_REGEX.find(value)

    private fun extractFirstColor(value: String): ParsedColor? = findFirstColorToken(value)?.value?.let(::parseColor)

    internal fun parseColor(raw: String): ParsedColor? {
        val s = raw.trim().lowercase(Locale.US)
        if (s.isEmpty()) return null

        NAMED_COLORS[s]?.let { rgb ->
            return ParsedColor(
                r = (rgb shr 16) and 0xFF,
                g = (rgb shr 8) and 0xFF,
                b = rgb and 0xFF,
            )
        }

        if (s.startsWith("#")) {
            val hex = s.substring(1)
            return when (hex.length) {
                3 -> {
                    val r = hex.substring(0, 1).repeat(2).toIntOrNull(16) ?: return null
                    val g = hex.substring(1, 2).repeat(2).toIntOrNull(16) ?: return null
                    val b = hex.substring(2, 3).repeat(2).toIntOrNull(16) ?: return null
                    ParsedColor(r, g, b)
                }
                4 -> {
                    val r = hex.substring(0, 1).repeat(2).toIntOrNull(16) ?: return null
                    val g = hex.substring(1, 2).repeat(2).toIntOrNull(16) ?: return null
                    val b = hex.substring(2, 3).repeat(2).toIntOrNull(16) ?: return null
                    val a = hex.substring(3, 4).repeat(2).toIntOrNull(16) ?: return null
                    ParsedColor(r, g, b, a / 255f)
                }
                6 -> {
                    val r = hex.substring(0, 2).toIntOrNull(16) ?: return null
                    val g = hex.substring(2, 4).toIntOrNull(16) ?: return null
                    val b = hex.substring(4, 6).toIntOrNull(16) ?: return null
                    ParsedColor(r, g, b)
                }
                8 -> {
                    val r = hex.substring(0, 2).toIntOrNull(16) ?: return null
                    val g = hex.substring(2, 4).toIntOrNull(16) ?: return null
                    val b = hex.substring(4, 6).toIntOrNull(16) ?: return null
                    val a = hex.substring(6, 8).toIntOrNull(16) ?: return null
                    ParsedColor(r, g, b, a / 255f)
                }
                else -> null
            }
        }

        val rgbMatch = RGB_REGEX.matchEntire(s) ?: return null
        val r = parseRgbChannel(rgbMatch.groupValues[1]) ?: return null
        val g = parseRgbChannel(rgbMatch.groupValues[2]) ?: return null
        val b = parseRgbChannel(rgbMatch.groupValues[3]) ?: return null
        val alphaRaw = rgbMatch.groupValues[4]
        val alpha =
            if (alphaRaw.isEmpty()) {
                1f
            } else if (alphaRaw.endsWith("%")) {
                (alphaRaw.dropLast(1).toFloatOrNull() ?: return null) / 100f
            } else {
                alphaRaw.toFloatOrNull() ?: return null
            }.coerceIn(0f, 1f)
        return ParsedColor(r, g, b, alpha)
    }

    private fun parseRgbChannel(token: String): Int? {
        return if (token.endsWith("%")) {
            val pct = token.dropLast(1).toFloatOrNull() ?: return null
            ((pct / 100f) * 255f).roundToInt().coerceIn(0, 255)
        } else {
            token.toFloatOrNull()?.roundToInt()?.coerceIn(0, 255)
        }
    }

    private fun rgbToHsl(
        r: Int,
        g: Int,
        b: Int,
    ): FloatArray {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC
        val l = (maxC + minC) / 2f
        if (delta == 0f) return floatArrayOf(0f, 0f, l)

        val s = delta / (1f - abs(2f * l - 1f))
        val h =
            when (maxC) {
                rf -> ((gf - bf) / delta) % 6f
                gf -> ((bf - rf) / delta) + 2f
                else -> ((rf - gf) / delta) + 4f
            } * 60f
        return floatArrayOf(if (h < 0f) h + 360f else h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun hslToRgb(
        h: Float,
        s: Float,
        l: Float,
    ): Triple<Int, Int, Int> {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (rf, gf, bf) =
            when {
                h < 60f -> Triple(c, x, 0f)
                h < 120f -> Triple(x, c, 0f)
                h < 180f -> Triple(0f, c, x)
                h < 240f -> Triple(0f, x, c)
                h < 300f -> Triple(x, 0f, c)
                else -> Triple(c, 0f, x)
            }
        return Triple(
            ((rf + m) * 255f).roundToInt().coerceIn(0, 255),
            ((gf + m) * 255f).roundToInt().coerceIn(0, 255),
            ((bf + m) * 255f).roundToInt().coerceIn(0, 255),
        )
    }
}

private object SvgTagScanner {
    private const val TAG_END_EOF = -1
    private const val NEXT_LT_ENCODE_OFFSET = 2

    data class PairedTagBlock(
        val start: Int,
        val attrsStart: Int,
        val openTagEnd: Int,
        val closeTagStart: Int,
        val endExclusive: Int,
    )

    private data class CloseTagRange(
        val start: Int,
        val endExclusive: Int,
    )

    private class ScanContext(
        val xml: String,
        val tagNames: List<String>,
        val active: BooleanArray = BooleanArray(tagNames.size) { true },
        val results: MutableList<PairedTagBlock> = mutableListOf(),
    )

    fun findPairedTagBlocks(
        xml: String,
        tagNames: List<String>,
    ): List<PairedTagBlock> {
        val ctx = ScanContext(xml, tagNames)
        var cursor = 0

        while (cursor >= 0 && cursor < xml.length && ctx.active.any { it }) {
            val lt = xml.indexOf('<', cursor)
            cursor =
                if (lt < 0) {
                    TAG_END_EOF
                } else {
                    processOpeningTagAt(ctx, lt)
                }
        }
        return ctx.results
    }

    private fun processOpeningTagAt(
        ctx: ScanContext,
        lt: Int,
    ): Int {
        val tagIndex = findMatchingTagIndex(ctx.xml, lt + 1, ctx.tagNames, ctx.active)
        if (tagIndex < 0) return lt + 1

        val tagName = ctx.tagNames[tagIndex]
        val afterName = lt + 1 + tagName.length
        val openEndResult = findOpenTagEnd(ctx.xml, afterName)
        return when {
            openEndResult == TAG_END_EOF -> TAG_END_EOF
            openEndResult < TAG_END_EOF -> -openEndResult - NEXT_LT_ENCODE_OFFSET
            isSelfClosingTag(ctx.xml, afterName, openEndResult) -> openEndResult + 1
            else -> matchPairedTagBody(ctx, lt, afterName, openEndResult, tagIndex)
        }
    }

    private fun matchPairedTagBody(
        ctx: ScanContext,
        lt: Int,
        afterName: Int,
        openEnd: Int,
        tagIndex: Int,
    ): Int {
        val closeTag = findClosingTag(ctx.xml, ctx.tagNames[tagIndex], openEnd + 1)
        return if (closeTag == null) {
            ctx.active[tagIndex] = false
            openEnd + 1
        } else {
            ctx.results.add(
                PairedTagBlock(
                    start = lt,
                    attrsStart = afterName,
                    openTagEnd = openEnd,
                    closeTagStart = closeTag.start,
                    endExclusive = closeTag.endExclusive,
                ),
            )
            closeTag.endExclusive
        }
    }

    inline fun replaceTagBlocks(
        xml: String,
        blocks: List<PairedTagBlock>,
        transform: (PairedTagBlock) -> String,
    ): String {
        if (blocks.isEmpty()) return xml
        val sb = StringBuilder(xml.length)
        var lastIndex = 0
        for (block in blocks) {
            sb.append(xml, lastIndex, block.start)
            sb.append(transform(block))
            lastIndex = block.endExclusive
        }
        sb.append(xml, lastIndex, xml.length)
        return sb.toString()
    }

    private fun findMatchingTagIndex(
        xml: String,
        nameStart: Int,
        tagNames: List<String>,
        active: BooleanArray,
    ): Int {
        for (i in tagNames.indices) {
            if (!active[i]) continue
            val name = tagNames[i]
            val boundaryIndex = nameStart + name.length
            if (xml.regionMatches(nameStart, name, 0, name.length, ignoreCase = true) &&
                isOpenTagNameBoundary(xml, boundaryIndex)
            ) {
                return i
            }
        }
        return -1
    }

    private fun isOpenTagNameBoundary(
        xml: String,
        index: Int,
    ): Boolean {
        if (index >= xml.length) return false
        val ch = xml[index]
        return ch == '>' || ch == '/' || ch.isWhitespace()
    }

    private fun isSelfClosingTag(
        xml: String,
        afterName: Int,
        openEnd: Int,
    ): Boolean = openEnd > afterName && xml[openEnd - 1] == '/'

    private fun findOpenTagEnd(
        xml: String,
        fromIndex: Int,
    ): Int {
        var i = fromIndex
        var quote = '\u0000'
        var result = TAG_END_EOF
        while (i < xml.length && result == TAG_END_EOF) {
            val ch = xml[i]
            if (quote != '\u0000') {
                if (ch == quote) quote = '\u0000'
            } else {
                when (ch) {
                    '"', '\'' -> quote = ch
                    '>' -> result = i
                    '<' -> result = -i - NEXT_LT_ENCODE_OFFSET
                }
            }
            i++
        }
        return result
    }

    private fun findClosingTag(
        xml: String,
        tagName: String,
        fromIndex: Int,
    ): CloseTagRange? {
        val needle = "</$tagName"
        var searchFrom = fromIndex
        var match: CloseTagRange? = null
        while (searchFrom < xml.length && match == null) {
            val idx = xml.indexOf(needle, startIndex = searchFrom, ignoreCase = true)
            if (idx < 0) break
            var pos = idx + needle.length
            while (pos < xml.length && xml[pos].isWhitespace()) {
                pos++
            }
            if (pos < xml.length && xml[pos] == '>') {
                match = CloseTagRange(start = idx, endExclusive = pos + 1)
            } else {
                searchFrom = pos
            }
        }
        return match
    }
}
