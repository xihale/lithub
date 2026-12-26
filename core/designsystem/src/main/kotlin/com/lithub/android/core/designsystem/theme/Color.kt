package com.lithub.android.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

// Light Mode (Primary — Flat Edge-to-Edge Paper Canvas)
val ThingsLightCanvas = Color(0xFFFFFFFF)
val ThingsLightCard = Color(0xFFFFFFFF)
val ThingsLightInset = Color(0xFFECEFF4)
val ThingsLightCodeWell = Color(0xFFF3F5F8) // recessed well
val ThingsLightContainer = Color(0xFFFFFFFF) // overlays
val ThingsLightContainerHighest = Color(0xFFE2E6EC)
val ThingsLightSubtlePill = Color(0xFFECEFF4)
val ThingsLightCardBorder = Color(0x120F172A) // 7% quiet frame (overlays / inputs / a11y)
val ThingsLightHairline = Color(0x0F0F172A) // 6% whisper-quiet inset hairline
val ThingsLightSegmentedTrack = Color(0xFFEEF1F5)
val ThingsLightSegmentedActive = Color(0xFFFFFFFF)
val ThingsLightPrimaryInk = Color(0xFF0F172A)
val ThingsLightSecondaryInk = Color(0xFF475569)
val ThingsLightMutedInk = Color(0xFF5B687A)
val ThingsBlue = Color(0xFF1E66D0)
val ThingsBlueContainer = Color(0xFFE6F0FD)
val ThingsBlueOnContainer = Color(0xFF154CA1)

// Semantic Tokens (Light)
val LitHubEmeraldLight = Color(0xFF1A8754)
val LitHubEmeraldContainerLight = Color(0xFFE6F6EE)
val LitHubCoralLight = Color(0xFFD63E46)
val LitHubCoralContainerLight = Color(0xFFFDECEE)
val LitHubAmberLight = Color(0xFF9A5B00)
val LitHubAmberContainerLight = Color(0xFFFEF5E4)
val LitHubPurpleLight = Color(0xFF7552BF)
val LitHubPurpleContainerLight = Color(0xFFF2ECFC)

// Dark Mode (Linear Obsidian Precision — Flat Edge-to-Edge)
val ThingsDarkCanvas = Color(0xFF0B0D11)
val ThingsDarkCard = Color(0xFF0B0D11) // identical to canvas (zero boxes)
val ThingsDarkInset = Color(0xFF1C212C)
val ThingsDarkCodeWell = Color(0xFF11151C) // recessed tinted well
val ThingsDarkContainer = Color(0xFF151922) // overlays lift off canvas
val ThingsDarkContainerHighest = Color(0xFF283040)
val ThingsDarkSubtlePill = Color(0xFF1C212C)
val ThingsDarkCardBorder = Color(0x14FFFFFF) // 8% quiet frame
val ThingsDarkHairline = Color(0x10FFFFFF) // 6% whisper-quiet inset hairline
val ThingsDarkSegmentedTrack = Color(0xFF11151C)
val ThingsDarkSegmentedActive = Color(0xFF222836)
val ThingsDarkPrimaryInk = Color(0xFFF2F4F8)
val ThingsDarkSecondaryInk = Color(0xFF949BA6)
val ThingsDarkMutedInk = Color(0xFF828B9A)
val ThingsBlueDark = Color(0xFF58A6FF)
val ThingsBlueContainerDark = Color(0xFF1A2F4B)
val ThingsBlueOnContainerDark = Color(0xFFCDE4FF)

// Semantic Tokens (Dark)
val LitHubEmeraldDark = Color(0xFF3FB950)
val LitHubEmeraldContainerDark = Color(0xFF122B1E)
val LitHubCoralDark = Color(0xFFF85149)
val LitHubCoralContainerDark = Color(0xFF36181C)
val LitHubAmberDark = Color(0xFFD29922)
val LitHubAmberContainerDark = Color(0xFF302410)
val LitHubPurpleDark = Color(0xFFA371F7)
val LitHubPurpleContainerDark = Color(0xFF241B38)

// Pure Black (AMOLED / OLED) Dark Mode Tokens (Flat Edge-to-Edge)
val AmoledBlack = Color(0xFF000000)
val AmoledCard = Color(0xFF000000) // surfaceContainerLowest / cardSurface (identical to canvas)
val AmoledSurface = Color(0xFF121215) // surfaceContainer (overlays lift off canvas)
val AmoledSurfaceHigh = Color(0xFF1A1A1E) // surfaceContainerHigh / surfaceInset / subtlePill
val AmoledSurfaceHighest = Color(0xFF25252A) // surfaceContainerHighest
val AmoledCardBorder = Color(0x18FFFFFF)
val AmoledHairline = Color(0x14FFFFFF)
val AmoledCodeWell = Color(0xFF0A0A0D)
val AmoledSegmentedTrack = Color(0xFF0A0A0D)
val AmoledSegmentedActive = Color(0xFF202024)

val LitHubLightColorScheme =
    lightColorScheme(
        primary = ThingsBlue,
        onPrimary = Color.White,
        primaryContainer = ThingsBlueContainer,
        onPrimaryContainer = ThingsBlueOnContainer,
        secondary = ThingsLightSecondaryInk,
        onSecondary = Color.White,
        secondaryContainer = ThingsLightSubtlePill,
        onSecondaryContainer = ThingsLightPrimaryInk,
        tertiary = LitHubPurpleLight,
        onTertiary = Color.White,
        tertiaryContainer = LitHubPurpleContainerLight,
        onTertiaryContainer = LitHubPurpleLight,
        error = LitHubCoralLight,
        onError = Color.White,
        errorContainer = LitHubCoralContainerLight,
        onErrorContainer = LitHubCoralLight,
        background = ThingsLightCanvas,
        onBackground = ThingsLightPrimaryInk,
        surface = ThingsLightCanvas,
        onSurface = ThingsLightPrimaryInk,
        surfaceVariant = ThingsLightInset,
        onSurfaceVariant = ThingsLightSecondaryInk,
        surfaceContainerLowest = ThingsLightCard,
        surfaceContainerLow = ThingsLightCodeWell,
        surfaceContainer = ThingsLightContainer,
        surfaceContainerHigh = ThingsLightInset,
        surfaceContainerHighest = ThingsLightContainerHighest,
        outline = ThingsLightMutedInk,
        outlineVariant = ThingsLightHairline,
        inverseSurface = ThingsLightPrimaryInk,
        inverseOnSurface = ThingsLightCanvas,
        inversePrimary = ThingsBlueDark,
        surfaceTint = Color.Transparent,
    )

val LitHubDarkColorScheme =
    darkColorScheme(
        primary = ThingsBlueDark,
        onPrimary = Color(0xFF071B36),
        primaryContainer = ThingsBlueContainerDark,
        onPrimaryContainer = ThingsBlueOnContainerDark,
        secondary = ThingsDarkSecondaryInk,
        onSecondary = ThingsDarkCanvas,
        secondaryContainer = ThingsDarkSubtlePill,
        onSecondaryContainer = ThingsDarkPrimaryInk,
        tertiary = LitHubPurpleDark,
        onTertiary = Color(0xFF1B1030),
        tertiaryContainer = LitHubPurpleContainerDark,
        onTertiaryContainer = LitHubPurpleDark,
        error = LitHubCoralDark,
        onError = Color(0xFF3B0B0E),
        errorContainer = LitHubCoralContainerDark,
        onErrorContainer = LitHubCoralDark,
        background = ThingsDarkCanvas,
        onBackground = ThingsDarkPrimaryInk,
        surface = ThingsDarkCanvas,
        onSurface = ThingsDarkPrimaryInk,
        surfaceVariant = ThingsDarkInset,
        onSurfaceVariant = ThingsDarkSecondaryInk,
        surfaceContainerLowest = ThingsDarkCard,
        surfaceContainerLow = ThingsDarkCodeWell,
        surfaceContainer = ThingsDarkContainer,
        surfaceContainerHigh = ThingsDarkInset,
        surfaceContainerHighest = ThingsDarkContainerHighest,
        outline = ThingsDarkMutedInk,
        outlineVariant = ThingsDarkHairline,
        inverseSurface = ThingsDarkPrimaryInk,
        inverseOnSurface = ThingsDarkCanvas,
        inversePrimary = ThingsBlue,
        surfaceTint = Color.Transparent,
    )

@Immutable
data class LitHubExtendedColors(
    val emerald: Color,
    val emeraldContainer: Color,
    val coral: Color,
    val coralContainer: Color,
    val amber: Color,
    val amberContainer: Color,
    val purple: Color,
    val purpleContainer: Color,
    val hairline: Color,
    val codeWell: Color,
    val subtlePill: Color,
    val cardSurface: Color,
    val diffAddBackground: Color,
    val diffDeleteBackground: Color,
    val matchHighlightBackground: Color,
    val surfaceInset: Color = subtlePill,
    val textTertiary: Color = ThingsLightMutedInk,
    val cardBorder: Color = hairline,
    val segmentedTrack: Color = surfaceInset,
    val segmentedActive: Color = cardSurface,
    val shimmerBase: Color = subtlePill,
    val shimmerHighlight: Color = cardSurface,
    val isDark: Boolean = false,
)

val LightLitHubExtendedColors =
    LitHubExtendedColors(
        emerald = LitHubEmeraldLight,
        emeraldContainer = LitHubEmeraldContainerLight,
        coral = LitHubCoralLight,
        coralContainer = LitHubCoralContainerLight,
        amber = LitHubAmberLight,
        amberContainer = LitHubAmberContainerLight,
        purple = LitHubPurpleLight,
        purpleContainer = LitHubPurpleContainerLight,
        hairline = ThingsLightHairline,
        codeWell = ThingsLightCodeWell,
        subtlePill = ThingsLightSubtlePill,
        cardSurface = ThingsLightCard,
        diffAddBackground = LitHubEmeraldContainerLight,
        diffDeleteBackground = LitHubCoralContainerLight,
        matchHighlightBackground = LitHubAmberContainerLight,
        surfaceInset = ThingsLightInset,
        textTertiary = ThingsLightMutedInk,
        cardBorder = ThingsLightCardBorder,
        segmentedTrack = ThingsLightSegmentedTrack,
        segmentedActive = ThingsLightSegmentedActive,
        shimmerBase = Color(0xFFEAEEF3),
        shimmerHighlight = Color(0xFFF5F7FA),
        isDark = false,
    )

val DarkLitHubExtendedColors =
    LitHubExtendedColors(
        emerald = LitHubEmeraldDark,
        emeraldContainer = LitHubEmeraldContainerDark,
        coral = LitHubCoralDark,
        coralContainer = LitHubCoralContainerDark,
        amber = LitHubAmberDark,
        amberContainer = LitHubAmberContainerDark,
        purple = LitHubPurpleDark,
        purpleContainer = LitHubPurpleContainerDark,
        hairline = ThingsDarkHairline,
        codeWell = ThingsDarkCodeWell,
        subtlePill = ThingsDarkSubtlePill,
        cardSurface = ThingsDarkCard,
        diffAddBackground = LitHubEmeraldContainerDark,
        diffDeleteBackground = LitHubCoralContainerDark,
        matchHighlightBackground = LitHubAmberContainerDark,
        surfaceInset = ThingsDarkInset,
        textTertiary = ThingsDarkMutedInk,
        cardBorder = ThingsDarkCardBorder,
        segmentedTrack = ThingsDarkSegmentedTrack,
        segmentedActive = ThingsDarkSegmentedActive,
        shimmerBase = Color(0xFF191E28),
        shimmerHighlight = Color(0xFF242B38),
        isDark = true,
    )

val PureBlackLitHubExtendedColors =
    DarkLitHubExtendedColors.copy(
        hairline = AmoledHairline,
        codeWell = AmoledCodeWell,
        subtlePill = AmoledSurfaceHigh,
        cardSurface = AmoledCard,
        surfaceInset = AmoledSurfaceHigh,
        cardBorder = AmoledCardBorder,
        segmentedTrack = AmoledSegmentedTrack,
        segmentedActive = AmoledSegmentedActive,
        shimmerBase = AmoledSurface,
        shimmerHighlight = AmoledSurfaceHigh,
        isDark = true,
    )

/**
 * Converts any dark [ColorScheme] (static [LitHubDarkColorScheme] or Material You
 * `dynamicDarkColorScheme`) into a true AMOLED Pure Black flat editorial scheme (`#000000`
 * canvas/cardSurface, `#0A0A0D` recessed codeWell, `#121215` lifted overlay container).
 */
fun ColorScheme.toPureBlackDarkScheme(): ColorScheme =
    copy(
        background = AmoledBlack,
        surface = AmoledBlack,
        surfaceDim = AmoledBlack,
        surfaceBright = AmoledSurfaceHigh,
        surfaceContainerLowest = AmoledCard,
        surfaceContainerLow = AmoledCodeWell,
        surfaceContainer = AmoledSurface,
        surfaceContainerHigh = AmoledSurfaceHigh,
        surfaceContainerHighest = AmoledSurfaceHighest,
        surfaceVariant = AmoledSurfaceHigh,
        outlineVariant = AmoledHairline,
        inverseSurface = ThingsDarkPrimaryInk,
        inverseOnSurface = AmoledBlack,
        inversePrimary = ThingsBlue,
        surfaceTint = Color.Transparent,
    )

/**
 * Adjusts ink and border contrast for [ThemeContrast.MEDIUM] and [ThemeContrast.HIGH].
 */
fun ColorScheme.withContrast(
    contrast: ThemeContrast,
    darkTheme: Boolean,
): ColorScheme =
    when (contrast) {
        ThemeContrast.STANDARD -> this
        ThemeContrast.MEDIUM -> {
            val targetInk = if (darkTheme) Color.White else Color.Black
            val borderBase = if (darkTheme) Color.White else ThingsLightPrimaryInk
            copy(
                onBackground = lerp(onBackground, targetInk, 0.35f),
                onSurface = lerp(onSurface, targetInk, 0.35f),
                onSurfaceVariant = lerp(onSurfaceVariant, targetInk, 0.30f),
                outline = lerp(outline, targetInk, 0.25f),
                outlineVariant = borderBase.copy(alpha = if (darkTheme) 0.22f else 0.18f),
            )
        }
        ThemeContrast.HIGH -> {
            val targetInk = if (darkTheme) Color.White else Color.Black
            val borderBase = if (darkTheme) Color.White else ThingsLightPrimaryInk
            copy(
                onBackground = targetInk,
                onSurface = targetInk,
                onSurfaceVariant = lerp(onSurfaceVariant, targetInk, 0.65f),
                outline = lerp(outline, targetInk, 0.55f),
                outlineVariant = borderBase.copy(alpha = if (darkTheme) 0.36f else 0.32f),
            )
        }
    }

fun LitHubExtendedColors.withContrast(contrast: ThemeContrast): LitHubExtendedColors =
    when (contrast) {
        ThemeContrast.STANDARD -> this
        ThemeContrast.MEDIUM -> {
            val targetInk = if (isDark) Color.White else Color.Black
            val borderBase = if (isDark) Color.White else ThingsLightPrimaryInk
            copy(
                hairline = borderBase.copy(alpha = if (isDark) 0.18f else 0.14f),
                cardBorder = borderBase.copy(alpha = if (isDark) 0.24f else 0.20f),
                textTertiary = lerp(textTertiary, targetInk, 0.25f),
            )
        }
        ThemeContrast.HIGH -> {
            val targetInk = if (isDark) Color.White else Color.Black
            val borderBase = if (isDark) Color.White else ThingsLightPrimaryInk
            copy(
                hairline = borderBase.copy(alpha = if (isDark) 0.32f else 0.28f),
                cardBorder = borderBase.copy(alpha = if (isDark) 0.42f else 0.38f),
                textTertiary = lerp(textTertiary, targetInk, 0.55f),
            )
        }
    }

val LocalLitHubExtendedColors = staticCompositionLocalOf { LightLitHubExtendedColors }
