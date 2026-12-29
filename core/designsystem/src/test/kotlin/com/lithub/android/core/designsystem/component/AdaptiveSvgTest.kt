package com.lithub.android.core.designsystem.component

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveSvgTest {
    @Test
    fun `SvgAdaptationMode fromStorageValue normalizes known and unknown values`() {
        assertEquals(SvgAdaptationMode.AUTO, SvgAdaptationMode.fromStorageValue("AUTO"))
        assertEquals(SvgAdaptationMode.AUTO, SvgAdaptationMode.fromStorageValue(" auto "))
        assertEquals(SvgAdaptationMode.SMART_INVERT, SvgAdaptationMode.fromStorageValue("SMART_INVERT"))
        assertEquals(SvgAdaptationMode.SMART_INVERT, SvgAdaptationMode.fromStorageValue("smart_invert"))
        assertEquals(SvgAdaptationMode.OFF, SvgAdaptationMode.fromStorageValue("OFF"))
        assertEquals(SvgAdaptationMode.OFF, SvgAdaptationMode.fromStorageValue("off"))
        assertEquals(SvgAdaptationMode.AUTO, SvgAdaptationMode.fromStorageValue(null))
        assertEquals(SvgAdaptationMode.AUTO, SvgAdaptationMode.fromStorageValue("UNKNOWN"))
    }

    @Test
    fun `light theme and OFF mode leave SVG completely untouched`() {
        val svg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="200" height="100">
              <rect width="100%" height="100%" fill="#ffffff"/>
              <text x="10" y="50" fill="#000000">Diagram</text>
            </svg>
            """.trimIndent()

        assertEquals(svg, SvgDarkModeRewriter.adapt(svg, isDarkTheme = false, mode = SvgAdaptationMode.AUTO))
        assertEquals(svg, SvgDarkModeRewriter.adapt(svg, isDarkTheme = false, mode = SvgAdaptationMode.SMART_INVERT))
        assertEquals(svg, SvgDarkModeRewriter.adapt(svg, isDarkTheme = true, mode = SvgAdaptationMode.OFF))
    }

    @Test
    fun `AUTO mode adapts forced-light SVG canvas, dark ink, and light grays while preserving brand colors`() {
        val svg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 200" width="400" height="200">
              <rect x="0" y="0" width="400" height="200" fill="#ffffff"/>
              <rect x="20" y="20" width="140" height="60" fill="#f6f8fa" stroke="#eaeef2"/>
              <path d="M160 50 L220 50" stroke="#1f2328" fill="none"/>
              <text x="40" y="55" fill="#000000">Service A</text>
              <circle cx="260" cy="50" r="18" fill="#0969da"/>
              <circle cx="310" cy="50" r="18" fill="#1a7f37"/>
              <circle cx="360" cy="50" r="18" fill="#cf222e"/>
            </svg>
            """.trimIndent()

        val adapted = SvgDarkModeRewriter.adapt(svg, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)

        // Full-canvas white background rect becomes transparent ("none")
        assertTrue(adapted.contains("""<rect x="0" y="0" width="400" height="200" fill="none"/>"""))
        // Light gray surface & border remapped to dark equivalents
        assertTrue(adapted.contains("""fill="#161B22""""))
        assertTrue(adapted.contains("""stroke="#30363D""""))
        // Dark ink strokes and text remapped to light ink
        assertTrue(adapted.contains("""stroke="#E6EDF3""""))
        assertTrue(adapted.contains("""fill="#E6EDF3""""))
        // Brand / semantic colors preserved untouched
        assertTrue(adapted.contains("""fill="#0969da""""))
        assertTrue(adapted.contains("""fill="#1a7f37""""))
        assertTrue(adapted.contains("""fill="#cf222e""""))
    }

    @Test
    fun `AUTO mode rewrites CSS style block and root svg background-color`() {
        val svg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="300" height="120" style="background-color: white;">
              <style>
                .label { fill: #24292f; }
                .box { fill: #f6f8fa; stroke: #d0d7de; }
                .accent { fill: #8250df; }
              </style>
              <rect class="box" x="10" y="10" width="100" height="40"/>
              <text class="label" x="20" y="35">Hello</text>
            </svg>
            """.trimIndent()

        val adapted = SvgDarkModeRewriter.adapt(svg, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)

        assertTrue(adapted.contains("background-color: transparent"))
        assertTrue(adapted.contains("fill: #E6EDF3"))
        assertTrue(adapted.contains("fill: #161B22"))
        assertTrue(adapted.contains("stroke: #30363D"))
        assertTrue(adapted.contains("fill: #8250df"))
    }

    @Test
    fun `AUTO mode injects default light ink for monochrome implicit-black SVG icons`() {
        val icon =
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 16 16" width="16" height="16">
              <path d="M8 0C3.58 0 0 3.58 0 8s3.58 8 8 8 8-3.58 8-8-3.58-8-8-8z"/>
            </svg>
            """.trimIndent()

        val adapted = SvgDarkModeRewriter.adapt(icon, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)
        assertTrue(adapted.contains("""fill="#E6EDF3""""))
        assertTrue(adapted.contains("""color="#E6EDF3""""))
    }

    @Test
    fun `already dark-aware SVG with prefers-color-scheme dark is left untouched`() {
        val darkAwareSvg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="320" height="120">
              <style>
                .ink { fill: #1f2328; }
                @media (prefers-color-scheme: dark) {
                  .ink { fill: #f0f6fc; }
                }
              </style>
              <rect width="100%" height="100%" fill="#ffffff"/>
              <text class="ink" x="12" y="40">Adaptive</text>
            </svg>
            """.trimIndent()

        assertEquals(
            darkAwareSvg,
            SvgDarkModeRewriter.adapt(darkAwareSvg, isDarkTheme = true, mode = SvgAdaptationMode.AUTO),
        )
        assertEquals(
            darkAwareSvg,
            SvgDarkModeRewriter.adapt(darkAwareSvg, isDarkTheme = true, mode = SvgAdaptationMode.SMART_INVERT),
        )
    }

    @Test
    fun `colorful shields-io style badge SVG is preserved untouched`() {
        val badgeSvg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="104" height="20" role="img" aria-label="build: passing">
              <linearGradient id="s" x2="0" y2="100%">
                <stop offset="0" stop-color="#bbb" stop-opacity=".1"/>
                <stop offset="1" stop-opacity=".1"/>
              </linearGradient>
              <g>
                <rect width="37" height="20" fill="#555"/>
                <rect x="37" width="67" height="20" fill="#4c1"/>
                <rect width="104" height="20" fill="url(#s)"/>
              </g>
              <g fill="#fff" text-anchor="middle">
                <text x="19" y="14">build</text>
                <text x="69" y="14">passing</text>
              </g>
            </svg>
            """.trimIndent()

        assertEquals(
            badgeSvg,
            SvgDarkModeRewriter.adapt(badgeSvg, isDarkTheme = true, mode = SvgAdaptationMode.AUTO),
        )
        assertEquals(
            badgeSvg,
            SvgDarkModeRewriter.adapt(badgeSvg, isDarkTheme = true, mode = SvgAdaptationMode.SMART_INVERT),
        )
    }

    @Test
    fun `flat monochrome dark shields-io for-the-badge SVG is preserved untouched`() {
        val badgeSvg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="226.75" height="28"
                 role="img" aria-label="GOOGLE PLAY: DOWNLOAD">
              <title>GOOGLE PLAY: DOWNLOAD</title>
              <g shape-rendering="crispEdges">
                <rect width="125.75" height="28" fill="#555"/>
                <rect x="125.75" width="101" height="28" fill="#414141"/>
              </g>
              <g fill="#fff" text-anchor="middle" font-family="Verdana,Geneva,DejaVu Sans,sans-serif" font-size="100">
                <text transform="scale(.1)" x="713.75" y="175" textLength="847.5">GOOGLE PLAY</text>
                <text transform="scale(.1)" x="1762.5" y="175" textLength="770" font-weight="bold">DOWNLOAD</text>
              </g>
            </svg>
            """.trimIndent()

        assertEquals(
            badgeSvg,
            SvgDarkModeRewriter.adapt(badgeSvg, isDarkTheme = true, mode = SvgAdaptationMode.AUTO),
        )
        assertEquals(
            badgeSvg,
            SvgDarkModeRewriter.adapt(badgeSvg, isDarkTheme = true, mode = SvgAdaptationMode.SMART_INVERT),
        )
    }

    @Test
    fun `already light-on-transparent dark-mode logo is left untouched in AUTO mode`() {
        val darkLogo =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="180" height="60">
              <path d="M10 10 L50 50" stroke="#ffffff" fill="none"/>
              <text x="60" y="38" fill="#f0f6fc">LitHub</text>
            </svg>
            """.trimIndent()

        assertEquals(
            darkLogo,
            SvgDarkModeRewriter.adapt(darkLogo, isDarkTheme = true, mode = SvgAdaptationMode.AUTO),
        )
    }

    @Test
    fun `SMART_INVERT inverts light pastel boxes and dark saturated text while preserving hue`() {
        val pastelDiagram =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="300" height="120">
              <rect x="10" y="10" width="280" height="100" fill="#E8F4FD"/>
              <text x="30" y="65" fill="#1B365D">Architecture</text>
            </svg>
            """.trimIndent()

        val inverted =
            SvgDarkModeRewriter.adapt(
                pastelDiagram,
                isDarkTheme = true,
                mode = SvgAdaptationMode.SMART_INVERT,
            )

        assertNotEquals(pastelDiagram, inverted)
        assertFalse(inverted.contains("#E8F4FD", ignoreCase = true))
        assertFalse(inverted.contains("#1B365D", ignoreCase = true))

        // Extract rewritten fill colors and confirm:
        // 1. Box fill became dark (lightness < 0.25) while keeping blue hue (~205 deg)
        // 2. Text fill became bright (lightness > 0.65) while keeping blue hue (~215 deg)
        val hexes = Regex("""#[0-9A-Fa-f]{6}""").findAll(inverted).map { it.value }.toList()
        assertEquals(2, hexes.size)
        val boxColor = SvgDarkModeRewriter.parseColor(hexes[0])!!
        val textColor = SvgDarkModeRewriter.parseColor(hexes[1])!!
        assertTrue("Expected dark box fill, got ${hexes[0]} (L=${boxColor.lightness})", boxColor.lightness < 0.25f)
        assertTrue("Expected blue hue preserved for box, got H=${boxColor.hue}", boxColor.hue in 185f..225f)
        assertTrue("Expected bright text fill, got ${hexes[1]} (L=${textColor.lightness})", textColor.lightness > 0.65f)
        assertTrue("Expected blue hue preserved for text, got H=${textColor.hue}", textColor.hue in 195f..235f)
    }

    @Test
    fun `DarkModeSvgDecoder isSvgPayload detects SVG by mime type or XML header without consuming stream`() {
        val svgBytes = """<?xml version="1.0" encoding="UTF-8"?><svg width="10" height="10"></svg>"""
        val svgBuf = Buffer().writeUtf8(svgBytes)
        assertTrue(DarkModeSvgDecoder.isSvgPayload(mimeType = null, source = svgBuf))
        // Stream must remain intact for actual decoding
        assertEquals(svgBytes, svgBuf.readUtf8())

        val mimeBuf = Buffer().writeUtf8("not-peeked")
        assertTrue(DarkModeSvgDecoder.isSvgPayload(mimeType = "image/svg+xml; charset=utf-8", source = mimeBuf))

        val pngBuf = Buffer().write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        assertFalse(DarkModeSvgDecoder.isSvgPayload(mimeType = "image/png", source = pngBuf))
        assertFalse(DarkModeSvgDecoder.isSvgPayload(mimeType = null, source = pngBuf))
    }

    @Test
    fun `markdown parser handles case-insensitive gh-dark-mode-only and HTML img theme fragments`() {
        val md =
            """
            <img src="assets/diagram-dark.svg#GH-DARK-MODE-ONLY" alt="Dark Diagram" />
            <img src="assets/diagram-light.svg#GH-LIGHT-MODE-ONLY" alt="Light Diagram" />
            """.trimIndent()

        val darkContent =
            (
                preprocessGitHubMarkdownSections(
                    rawMarkdown = md,
                    baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
                    isDark = true,
                ).single() as MarkdownSection.Content
            ).markdown
        assertTrue(
            darkContent.contains(
                "![Dark Diagram](https://raw.githubusercontent.com/org/repo/main/assets/" +
                    "diagram-dark.svg)",
            ),
        )
        assertFalse(darkContent.contains("GH-DARK-MODE-ONLY"))
        assertFalse(darkContent.contains("diagram-light.svg"))

        val lightContent =
            (
                preprocessGitHubMarkdownSections(
                    rawMarkdown = md,
                    baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
                    isDark = false,
                ).single() as MarkdownSection.Content
            ).markdown
        assertTrue(
            lightContent.contains(
                "![Light Diagram](https://raw.githubusercontent.com/org/repo/main/" +
                    "assets/diagram-light.svg)",
            ),
        )
        assertFalse(lightContent.contains("GH-LIGHT-MODE-ONLY"))
        assertFalse(lightContent.contains("diagram-dark.svg"))
    }

    @Test
    fun `resolveDecodePlan upscales responsive and small-viewBox diagrams while preserving badges and icons`() {
        val density = 3f

        // 1. Responsive width="100%" diagram with small viewBox -> upscaled to 360dp * 3 = 1080px wide
        val responsiveSvg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="100%" viewBox="0 0 180 80">
              <rect width="100%" height="100%" fill="#ffffff"/>
              <text x="10" y="40" fill="#000000">Architecture</text>
            </svg>
            """.trimIndent()
        val responsivePlan = SvgDarkModeRewriter.resolveDecodePlan(responsiveSvg, density, isOriginalSizeRequest = true)
        assertEquals(1080, responsivePlan.targetWidthPx)
        assertEquals(480, responsivePlan.targetHeightPx)

        // 2. Explicit 800x400 SVG with normalized 100x50 viewBox -> uses explicit dimensions, not tiny viewBox
        val explicitLargeSvg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="800" height="400" viewBox="0 0 100 50">
              <rect width="100" height="50" fill="#ffffff"/>
            </svg>
            """.trimIndent()
        val explicitPlan =
            SvgDarkModeRewriter.resolveDecodePlan(
                explicitLargeSvg,
                density,
                isOriginalSizeRequest = true,
            )
        assertFalse(explicitPlan.useViewBoundsAsIntrinsicSize)
        assertNull(explicitPlan.targetWidthPx)

        // 3. Shields.io badge -> keeps natural compact size (not upscaled)
        val badgeSvg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="104" height="20">
              <linearGradient id="s"><stop offset="0" stop-color="#bbb"/></linearGradient>
              <rect width="37" height="20" fill="#555"/>
              <rect x="37" width="67" height="20" fill="#4c1"/>
              <g fill="#fff"><text x="19" y="14">build</text></g>
            </svg>
            """.trimIndent()
        val badgePlan = SvgDarkModeRewriter.resolveDecodePlan(badgeSvg, density, isOriginalSizeRequest = true)
        assertFalse(badgePlan.useViewBoundsAsIntrinsicSize)
        assertNull(badgePlan.targetWidthPx)

        // 4. Small 24x24 icon -> keeps natural 24x24 size
        val iconSvg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24">
              <path d="M4 4h16v16H4z"/>
            </svg>
            """.trimIndent()
        val iconPlan = SvgDarkModeRewriter.resolveDecodePlan(iconSvg, density, isOriginalSizeRequest = true)
        assertNull(iconPlan.targetWidthPx)
    }

    @Test
    fun `computeMarkdownImagePlaceholderSize scales diagrams to container width while preserving badges and icons`() {
        val density = Density(density = 3f, fontScale = 1f)
        val container = Size(width = 328f * 3f, height = 800f * 3f)

        // Diagram (200dp x 100dp) -> fills 328dp width x 164dp height
        val diagramSize =
            computeMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                intrinsicImageSize = Size(200f * 3f, 100f * 3f),
            )
        assertEquals(328f, diagramSize.width, 0.5f)
        assertEquals(164f, diagramSize.height, 0.5f)

        // Shields.io badge (104dp x 20dp) -> stays compact 104dp x 20dp
        val badgeSize =
            computeMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                intrinsicImageSize = Size(104f * 3f, 20f * 3f),
            )
        assertEquals(104f, badgeSize.width, 0.5f)
        assertEquals(20f, badgeSize.height, 0.5f)

        // Tiny badge (70dp x 14dp) -> lifted to readable 20dp height (100dp x 20dp)
        val tinyBadgeSize =
            computeMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                intrinsicImageSize = Size(70f * 3f, 14f * 3f),
            )
        assertEquals(100f, tinyBadgeSize.width, 0.5f)
        assertEquals(20f, tinyBadgeSize.height, 0.5f)

        // Small 24x24 inline icon -> stays 24dp x 24dp
        val iconSize =
            computeMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                intrinsicImageSize = Size(24f * 3f, 24f * 3f),
            )
        assertEquals(24f, iconSize.width, 0.5f)
        assertEquals(24f, iconSize.height, 0.5f)

        // Tall portrait graphic (300dp x 900dp) -> capped at 420dp height, width 140dp
        val tallSize =
            computeMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                intrinsicImageSize = Size(300f * 3f, 900f * 3f),
            )
        assertEquals(140f, tallSize.width, 0.5f)
        assertEquals(420f, tallSize.height, 0.5f)

        // Loading placeholder for a badge stays compact instead of jumping to 240x96dp
        val badgeLoadingSize =
            computeMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                intrinsicImageSize = Size.Unspecified,
                isLikelyBadge = true,
            )
        assertEquals(96f, badgeLoadingSize.width, 0.5f)
        assertEquals(22f, badgeLoadingSize.height, 0.5f)
    }

    @Test
    fun `classifyTableCellImage treats standalone diagram SVGs as SCREENSHOT instead of tiny ICON`() {
        assertEquals(
            TableCellImageKind.SCREENSHOT,
            classifyTableCellImage(
                ParsedTableImage(
                    "Architecture",
                    "https://raw.githubusercontent.com/org/repo/main/docs/" +
                        "architecture.svg",
                ),
                cellHasText = false,
            ),
        )
        assertEquals(
            TableCellImageKind.ICON,
            classifyTableCellImage(
                ParsedTableImage("Check", "https://raw.githubusercontent.com/org/repo/main/docs/check.svg"),
                cellHasText = true,
            ),
        )
        assertEquals(
            TableCellImageKind.BADGE,
            classifyTableCellImage(
                ParsedTableImage("Coverage", "https://codecov.io/gh/org/repo/branch/main/graph/badge.svg"),
                cellHasText = false,
            ),
        )
    }

    @Test
    fun `ensureViewBox synthesizes missing viewBox on shields-io badges to prevent Coil density shrink`() {
        val shieldsBadgeNoViewBox =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="90" height="20" role="img" aria-label="CI: passing">
              <rect width="30" height="20" fill="#555"/>
              <rect x="30" width="60" height="20" fill="#4c1"/>
              <g fill="#fff"><text x="15" y="14">CI</text></g>
            </svg>
            """.trimIndent()

        val normalized = SvgDarkModeRewriter.ensureViewBox(shieldsBadgeNoViewBox)
        assertTrue(normalized.contains("""viewBox="0 0 90 20""""))

        // Already having viewBox should remain untouched
        val withViewBox =
            """<svg xmlns="http://www.w3.org/2000/svg" width="90" height="20" viewBox="0 0 90 """ +
                """20"></svg>"""
        assertEquals(withViewBox, SvgDarkModeRewriter.ensureViewBox(withViewBox))

        // On a 3x density phone, 90x20 badge decodes at 270px x 60px -> placeholder is exact 90dp x 20dp
        val density3x = Density(density = 3f, fontScale = 1f)
        val placeholder =
            computeMarkdownImagePlaceholderSize(
                density = density3x,
                containerSize = Size(width = 360f * 3f, height = 800f * 3f),
                intrinsicImageSize = Size(width = 90f * 3f, height = 20f * 3f),
            )
        assertEquals(90f, placeholder.width, 0.5f)
        assertEquals(20f, placeholder.height, 0.5f)
    }

    @Test
    fun `clipPath white mask rect does not trigger canvas detection or darken badge text`() {
        val redBadge =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="85" height="20" role="img" aria-label="Best Practice">
              <linearGradient id="s" x2="0" y2="100%">
                <stop offset="0" stop-color="#bbb" stop-opacity=".1"/>
                <stop offset="1" stop-opacity=".1"/>
              </linearGradient>
              <clipPath id="r">
                <rect width="85" height="20" rx="3" fill="#fff"/>
              </clipPath>
              <g clip-path="url(#r)">
                <rect width="85" height="20" fill="#e3342f"/>
                <rect width="85" height="20" fill="url(#s)"/>
              </g>
              <g fill="#fff" text-anchor="middle" font-size="11">
                <text x="42.5" y="14">Best Practice</text>
              </g>
            </svg>
            """.trimIndent()
        assertEquals(redBadge, SvgDarkModeRewriter.adapt(redBadge, isDarkTheme = true, mode = SvgAdaptationMode.AUTO))

        val yellowBadge =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="78" height="20" role="img" aria-label="Community">
              <clipPath id="r">
                <rect width="78" height="20" rx="3" fill="#fff"/>
              </clipPath>
              <g clip-path="url(#r)">
                <rect width="78" height="20" fill="#f1c40f"/>
              </g>
              <g fill="#333" text-anchor="middle" font-size="11">
                <text x="39" y="14">Community</text>
              </g>
            </svg>
            """.trimIndent()
        assertEquals(
            yellowBadge,
            SvgDarkModeRewriter.adapt(yellowBadge, isDarkTheme = true, mode = SvgAdaptationMode.AUTO),
        )
    }

    @Test
    fun `convertSimpleForeignObjectText turns html div into native svg text and lifts dark saturated text`() {
        val svg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 250 53" width="250" height="55">
              <rect stroke="#4a0e99" stroke-width="1" fill="#FFFFFF" x="0.5" y="0.5" width="249" height="53" rx="10"/>
              <foreignObject width="198" height="17"
                style="font-size: 9px;color: rgb(67, 39, 135);font-family: Arial;font-weight: 400;text-align: center;"
                x="6" y="10">
                <div xmlns="http://www.w3.org/1999/xhtml">GITHUB TRENDING</div>
              </foreignObject>
              <foreignObject width="230" height="35"
                style="font-size: 14px;color: rgb(67, 39, 135);font-family: Arial;font-weight: 700;text-align: left;"
                x="64" y="24">
                <div xmlns="http://www.w3.org/1999/xhtml">#1 Repository Of The Day</div>
              </foreignObject>
            </svg>
            """.trimIndent()

        val converted = SvgDarkModeRewriter.convertSimpleForeignObjectText(svg)
        assertFalse(converted.contains("<foreignObject"))
        assertTrue(converted.contains(">GITHUB TRENDING</text>"))
        assertTrue(converted.contains(">#1 Repository Of The Day</text>"))
        assertTrue(converted.contains("""text-anchor="middle""""))
        assertTrue(converted.contains("""font-weight="700""""))

        val darkAdapted = SvgDarkModeRewriter.adapt(converted, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)
        assertTrue(darkAdapted.contains("""fill="none""""))
        assertFalse(darkAdapted.contains("#432787"))
    }

    @Test
    fun `unclosed paired and single SVG tags finish in linear time`() {
        val count = 8_000
        val sForeign = "<svg>" + "<foreignObject>".repeat(count)
        val sMask = "<svg>" + "<mask>".repeat(count)
        val sStyle = "<svg>" + "<style>".repeat(count)
        val sClipPath = "<svg>" + "<clipPath>".repeat(count)
        val sPattern = "<svg>" + "<pattern>".repeat(count)
        val sUnclosedSingle =
            "<svg>" +
                "<rect ".repeat(count) +
                "<g fill=\"#fff\" ".repeat(count) +
                "<text ".repeat(count) +
                "<path ".repeat(count)

        val startNanos = System.nanoTime()
        assertEquals(sForeign, SvgDarkModeRewriter.convertSimpleForeignObjectText(sForeign))
        SvgDarkModeRewriter.resolveDecodePlan(sMask, 2f, isOriginalSizeRequest = false)
        SvgDarkModeRewriter.resolveDecodePlan(sStyle, 2f, isOriginalSizeRequest = false)
        SvgDarkModeRewriter.resolveDecodePlan(sClipPath, 2f, isOriginalSizeRequest = false)
        SvgDarkModeRewriter.resolveDecodePlan(sPattern, 2f, isOriginalSizeRequest = false)
        SvgDarkModeRewriter.resolveDecodePlan(sUnclosedSingle, 2f, isOriginalSizeRequest = false)
        SvgDarkModeRewriter.adapt(sStyle, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)
        SvgDarkModeRewriter.adapt(sMask, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)
        SvgDarkModeRewriter.adapt(sUnclosedSingle, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)
        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L

        assertTrue("Expected linear-time SVG processing (< 2000ms), took ${elapsedMs}ms", elapsedMs < 2_000L)
    }

    @Test
    fun `linear tag scanner handles mixed case, whitespace before close, quoted gt, self-closing, and nesting`() {
        // Mixed-case <STYLE> with quoted '>' in attribute and whitespace before '>' in closing tag
        val mixedCaseStyleSvg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="200" height="100">
              <STYLE data-expr="a > b">
                .ink { fill: #24292f; }
              </Style   >
              <text class="ink" x="10" y="40">Mixed</text>
            </svg>
            """.trimIndent()
        val adaptedStyle =
            SvgDarkModeRewriter.adapt(mixedCaseStyleSvg, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)
        assertTrue(adaptedStyle.contains("fill: #E6EDF3"))
        assertTrue(adaptedStyle.contains("</Style   >"))

        // Mixed-case <ForeignObject> with quoted '>' in attribute
        val foreignObjSvg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="200" height="50">
              <ForeignObject data-check="x > 0" x="4" y="6" width="120" height="20"
                style="font-size: 12px; color: #000000;">
                <div>Hello</div>
              </FOREIGNOBJECT >
            </svg>
            """.trimIndent()
        val convertedForeign = SvgDarkModeRewriter.convertSimpleForeignObjectText(foreignObjSvg)
        assertFalse(convertedForeign.contains("ForeignObject", ignoreCase = true))
        assertTrue(convertedForeign.contains(">Hello</text>"))

        // Self-closing <mask/> does not swallow the following canvas background <rect>
        val selfClosingMaskSvg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="300" height="150">
              <mask id="empty" />
              <rect width="300" height="150" fill="#ffffff"/>
              <text x="10" y="40" fill="#000000">Visible</text>
            </svg>
            """.trimIndent()
        val adaptedSelfClosing =
            SvgDarkModeRewriter.adapt(selfClosingMaskSvg, isDarkTheme = true, mode = SvgAdaptationMode.AUTO)
        assertTrue(adaptedSelfClosing.contains("""<rect width="300" height="150" fill="none"/>"""))

        // Nested containers of different tag types keep inner white rect non-rendered
        val nestedContainerBadge =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="90" height="20" role="img" aria-label="nested">
              <clipPath id="c">
                <mask id="m"><rect width="90" height="20" fill="#fff"/></mask>
              </clipPath>
              <g clip-path="url(#c)">
                <rect width="90" height="20" fill="#4c1"/>
              </g>
              <g fill="#fff"><text x="45" y="14">nested</text></g>
            </svg>
            """.trimIndent()
        assertEquals(
            nestedContainerBadge,
            SvgDarkModeRewriter.adapt(nestedContainerBadge, isDarkTheme = true, mode = SvgAdaptationMode.AUTO),
        )
    }

    @Test
    fun `adaptWithProfile reuses decode plan profile with identical output to adapt`() {
        val svg =
            """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 200" width="400" height="200">
              <style>.label { fill: #24292f; }</style>
              <rect width="400" height="200" fill="#ffffff"/>
              <text class="label" x="20" y="40">Cached</text>
            </svg>
            """.trimIndent()

        val plan = SvgDarkModeRewriter.resolveDecodePlan(svg, density = 2f, isOriginalSizeRequest = false)
        assertEquals(
            SvgDarkModeRewriter.adapt(svg, isDarkTheme = true, mode = SvgAdaptationMode.AUTO),
            SvgDarkModeRewriter.adaptWithProfile(
                svgXml = svg,
                isDarkTheme = true,
                mode = SvgAdaptationMode.AUTO,
                profile = plan.profile,
            ),
        )
    }
}
