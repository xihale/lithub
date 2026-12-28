package com.lithub.android.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class LitHubColorContrastTest {
    @Test
    fun `light text tokens meet WCAG AA across surfaces and contrast modes`() {
        val surfaces =
            listOf(
                "ThingsLightCanvas" to ThingsLightCanvas,
                "ThingsLightCodeWell" to ThingsLightCodeWell,
                "ThingsLightSubtlePill" to ThingsLightSubtlePill,
                "ThingsLightContainerHighest" to ThingsLightContainerHighest,
            )

        ThemeContrast.entries.forEach { contrast ->
            val scheme = LitHubLightColorScheme.withContrast(contrast = contrast, darkTheme = false)
            val extended = LightLitHubExtendedColors.withContrast(contrast)

            assertTextTokensMeetAa(
                themeLabel = "Light/$contrast",
                scheme = scheme,
                extended = extended,
                surfaces = surfaces,
            )
        }
    }

    @Test
    fun `dark text tokens meet WCAG AA across surfaces and contrast modes`() {
        val surfaces =
            listOf(
                "ThingsDarkCanvas" to ThingsDarkCanvas,
                "ThingsDarkCodeWell" to ThingsDarkCodeWell,
                "ThingsDarkContainer" to ThingsDarkContainer,
                "ThingsDarkSubtlePill" to ThingsDarkSubtlePill,
            )

        ThemeContrast.entries.forEach { contrast ->
            val scheme = LitHubDarkColorScheme.withContrast(contrast = contrast, darkTheme = true)
            val extended = DarkLitHubExtendedColors.withContrast(contrast)

            assertTextTokensMeetAa(
                themeLabel = "Dark/$contrast",
                scheme = scheme,
                extended = extended,
                surfaces = surfaces,
            )
        }
    }

    @Test
    fun `amoled text tokens meet WCAG AA across surfaces and contrast modes`() {
        val surfaces =
            listOf(
                "AmoledBlack" to AmoledBlack,
                "AmoledCodeWell" to AmoledCodeWell,
                "AmoledSurface" to AmoledSurface,
                "AmoledSurfaceHigh" to AmoledSurfaceHigh,
            )

        ThemeContrast.entries.forEach { contrast ->
            val scheme =
                LitHubDarkColorScheme
                    .toPureBlackDarkScheme()
                    .withContrast(contrast = contrast, darkTheme = true)
            val extended = PureBlackLitHubExtendedColors.withContrast(contrast)

            assertTextTokensMeetAa(
                themeLabel = "AMOLED/$contrast",
                scheme = scheme,
                extended = extended,
                surfaces = surfaces,
            )
        }
    }

    @Test
    fun `light accents and status pills meet WCAG AA on paired surfaces`() {
        val scheme = LitHubLightColorScheme
        val extended = LightLitHubExtendedColors

        assertContrastAtLeast("Light primary on Canvas", scheme.primary, ThingsLightCanvas)
        assertContrastAtLeast("Light primary on CodeWell", scheme.primary, ThingsLightCodeWell)
        assertContrastAtLeast("Light primary on SubtlePill", scheme.primary, ThingsLightSubtlePill)
        assertContrastAtLeast(
            "Light primary on 12% INFO pill",
            scheme.primary,
            scheme.primary.copy(alpha = STATUS_PILL_ALPHA).compositeOver(ThingsLightCanvas),
        )
        assertContrastAtLeast(
            "Light onPrimaryContainer on primaryContainer",
            scheme.onPrimaryContainer,
            scheme.primaryContainer,
        )

        assertContrastAtLeast("Light amber on Canvas", extended.amber, ThingsLightCanvas)
        assertContrastAtLeast("Light amber on CodeWell", extended.amber, ThingsLightCodeWell)
        assertContrastAtLeast("Light amber on SubtlePill", extended.amber, ThingsLightSubtlePill)
        assertContrastAtLeast("Light amber on amberContainer", extended.amber, extended.amberContainer)
        assertContrastAtLeast(
            "Light amber on 12% WARNING pill",
            extended.amber,
            extended.amber.copy(alpha = STATUS_PILL_ALPHA).compositeOver(ThingsLightCanvas),
        )

        assertContrastAtLeast("Light emerald on Canvas", extended.emerald, ThingsLightCanvas)
        assertContrastAtLeast("Light coral on Canvas", extended.coral, ThingsLightCanvas)
        assertContrastAtLeast("Light purple on Canvas", extended.purple, ThingsLightCanvas)
        assertContrastAtLeast("Light purple on purpleContainer", extended.purple, extended.purpleContainer)
        assertContrastAtLeast(
            "Light purple on 12% MERGED pill",
            extended.purple,
            extended.purple.copy(alpha = STATUS_PILL_ALPHA).compositeOver(ThingsLightCanvas),
        )
    }

    @Test
    fun `dark and amoled accents and status pills meet WCAG AA on paired surfaces`() {
        val themes =
            listOf(
                Triple(
                    "Dark",
                    LitHubDarkColorScheme,
                    DarkLitHubExtendedColors,
                ) to
                    listOf(
                        "ThingsDarkCanvas" to ThingsDarkCanvas,
                        "ThingsDarkCodeWell" to ThingsDarkCodeWell,
                        "ThingsDarkContainer" to ThingsDarkContainer,
                        "ThingsDarkSubtlePill" to ThingsDarkSubtlePill,
                    ),
                Triple(
                    "AMOLED",
                    LitHubDarkColorScheme.toPureBlackDarkScheme(),
                    PureBlackLitHubExtendedColors,
                ) to
                    listOf(
                        "AmoledBlack" to AmoledBlack,
                        "AmoledCodeWell" to AmoledCodeWell,
                        "AmoledSurface" to AmoledSurface,
                        "AmoledSurfaceHigh" to AmoledSurfaceHigh,
                    ),
            )

        themes.forEach { (themeTriple, surfaces) ->
            val (label, scheme, extended) = themeTriple
            val canvas = scheme.background
            val accents =
                listOf(
                    "primary" to scheme.primary,
                    "emerald" to extended.emerald,
                    "coral" to extended.coral,
                    "amber" to extended.amber,
                    "purple" to extended.purple,
                )

            accents.forEach { (accentName, accentColor) ->
                surfaces.forEach { (surfaceName, surfaceColor) ->
                    assertContrastAtLeast("$label $accentName on $surfaceName", accentColor, surfaceColor)
                }
                val pillBackground = accentColor.copy(alpha = STATUS_PILL_ALPHA).compositeOver(canvas)
                assertContrastAtLeast("$label $accentName on 12% status pill", accentColor, pillBackground)
            }

            assertContrastAtLeast(
                "$label onPrimaryContainer on primaryContainer",
                scheme.onPrimaryContainer,
                scheme.primaryContainer,
            )
            assertContrastAtLeast("$label emerald on emeraldContainer", extended.emerald, extended.emeraldContainer)
            assertContrastAtLeast("$label coral on coralContainer", extended.coral, extended.coralContainer)
            assertContrastAtLeast("$label amber on amberContainer", extended.amber, extended.amberContainer)
            assertContrastAtLeast("$label purple on purpleContainer", extended.purple, extended.purpleContainer)
        }
    }

    @Test
    fun `light medium and high contrast textTertiary exceed WCAG AA on subtle pill`() {
        val mediumTextTertiary = LightLitHubExtendedColors.withContrast(ThemeContrast.MEDIUM).textTertiary
        val highTextTertiary = LightLitHubExtendedColors.withContrast(ThemeContrast.HIGH).textTertiary

        assertContrastAtLeast(
            "Light MEDIUM textTertiary on ThingsLightSubtlePill",
            mediumTextTertiary,
            ThingsLightSubtlePill,
        )
        assertContrastAtLeast(
            "Light HIGH textTertiary on ThingsLightSubtlePill",
            highTextTertiary,
            ThingsLightSubtlePill,
        )
    }

    @Test
    fun `onPrimary and onError tokens meet WCAG AA on semantic accents across all themes`() {
        val themes =
            listOf(
                Triple("Light", LitHubLightColorScheme, LightLitHubExtendedColors),
                Triple("Dark", LitHubDarkColorScheme, DarkLitHubExtendedColors),
                Triple(
                    "AMOLED",
                    LitHubDarkColorScheme.toPureBlackDarkScheme(),
                    PureBlackLitHubExtendedColors,
                ),
            )

        themes.forEach { (label, scheme, extended) ->
            assertContrastAtLeast("$label onPrimary on primary", scheme.onPrimary, scheme.primary)
            assertContrastAtLeast("$label onError on coral", scheme.onError, extended.coral)
            assertContrastAtLeast("$label onError on error", scheme.onError, scheme.error)
        }
    }

    @Test
    fun `ink visual hierarchy is preserved in light and dark modes`() {
        val lightPrimary = contrastRatio(ThingsLightPrimaryInk, ThingsLightCanvas)
        val lightSecondary = contrastRatio(ThingsLightSecondaryInk, ThingsLightCanvas)
        val lightMuted = contrastRatio(ThingsLightMutedInk, ThingsLightCanvas)
        assertTrue(
            "Expected Light ink hierarchy primary ($lightPrimary) > secondary ($lightSecondary) > muted ($lightMuted)",
            lightPrimary > lightSecondary && lightSecondary > lightMuted,
        )

        val darkPrimary = contrastRatio(ThingsDarkPrimaryInk, ThingsDarkCanvas)
        val darkSecondary = contrastRatio(ThingsDarkSecondaryInk, ThingsDarkCanvas)
        val darkMuted = contrastRatio(ThingsDarkMutedInk, ThingsDarkCanvas)
        assertTrue(
            "Expected Dark ink hierarchy primary ($darkPrimary) > secondary ($darkSecondary) > muted ($darkMuted)",
            darkPrimary > darkSecondary && darkSecondary > darkMuted,
        )
    }

    private fun assertTextTokensMeetAa(
        themeLabel: String,
        scheme: ColorScheme,
        extended: LitHubExtendedColors,
        surfaces: List<Pair<String, Color>>,
    ) {
        val textTokens =
            listOf(
                "onBackground" to scheme.onBackground,
                "onSurface" to scheme.onSurface,
                "onSurfaceVariant" to scheme.onSurfaceVariant,
                "outline" to scheme.outline,
                "textTertiary" to extended.textTertiary,
            )

        textTokens.forEach { (tokenName, foreground) ->
            surfaces.forEach { (surfaceName, background) ->
                assertContrastAtLeast("$themeLabel $tokenName on $surfaceName", foreground, background)
            }
        }
    }

    private fun assertContrastAtLeast(
        label: String,
        foreground: Color,
        background: Color,
        minimumRatio: Double = WCAG_AA_NORMAL_TEXT,
    ) {
        val resolvedForeground =
            if (foreground.alpha < 1f) foreground.compositeOver(background) else foreground
        val ratio = contrastRatio(resolvedForeground, background)
        assertTrue(
            "$label contrast ratio ${"%.2f".format(ratio)}:1 is below ${"%.2f".format(minimumRatio)}:1",
            ratio >= minimumRatio,
        )
    }

    private fun contrastRatio(
        foreground: Color,
        background: Color,
    ): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + LUMINANCE_OFFSET) / (darker + LUMINANCE_OFFSET)
    }

    private fun relativeLuminance(color: Color): Double {
        val r = linearizeChannel(color.red.toDouble())
        val g = linearizeChannel(color.green.toDouble())
        val b = linearizeChannel(color.blue.toDouble())
        return RED_COEFFICIENT * r + GREEN_COEFFICIENT * g + BLUE_COEFFICIENT * b
    }

    private fun linearizeChannel(channel: Double): Double =
        if (channel <= SRGB_LINEAR_THRESHOLD) {
            channel / SRGB_LINEAR_DIVISOR
        } else {
            ((channel + SRGB_OFFSET) / SRGB_DIVISOR).pow(SRGB_GAMMA)
        }

    private companion object {
        const val WCAG_AA_NORMAL_TEXT = 4.5
        const val STATUS_PILL_ALPHA = 0.12f
        const val LUMINANCE_OFFSET = 0.05
        const val RED_COEFFICIENT = 0.2126
        const val GREEN_COEFFICIENT = 0.7152
        const val BLUE_COEFFICIENT = 0.0722
        const val SRGB_LINEAR_THRESHOLD = 0.04045
        const val SRGB_LINEAR_DIVISOR = 12.92
        const val SRGB_OFFSET = 0.055
        const val SRGB_DIVISOR = 1.055
        const val SRGB_GAMMA = 2.4
    }
}
