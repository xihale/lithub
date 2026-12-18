package com.lithub.android.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light Mode (Primary — Things 3 Crisp Paper 4-Tier Canvas)
val ThingsLightCanvas = Color(0xFFF5F6F8)
val ThingsLightCard = Color(0xFFFFFFFF)
val ThingsLightInset = Color(0xFFECEFF4)
val ThingsLightCodeWell = Color(0xFFF0F2F6)
val ThingsLightSubtlePill = Color(0xFFECEFF4)
val ThingsLightCardBorder = Color(0x140F172A) // 8% crisp 0.5dp card frame
val ThingsLightHairline = Color(0x0D0F172A)   // 5% quieter inner divider
val ThingsLightSegmentedTrack = Color(0xFFE8ECF2)
val ThingsLightSegmentedActive = Color(0xFFFFFFFF)
val ThingsLightPrimaryInk = Color(0xFF0F172A)
val ThingsLightSecondaryInk = Color(0xFF475569)
val ThingsLightMutedInk = Color(0xFF8896A8)
val ThingsBlue = Color(0xFF2574E8)
val ThingsBlueContainer = Color(0xFFE6F0FD)
val ThingsBlueOnContainer = Color(0xFF154CA1)

// Semantic Tokens (Light)
val LitHubEmeraldLight = Color(0xFF1A8754)
val LitHubEmeraldContainerLight = Color(0xFFE6F6EE)
val LitHubCoralLight = Color(0xFFD63E46)
val LitHubCoralContainerLight = Color(0xFFFDECEE)
val LitHubAmberLight = Color(0xFFC97A00)
val LitHubAmberContainerLight = Color(0xFFFEF5E4)
val LitHubPurpleLight = Color(0xFF7552BF)
val LitHubPurpleContainerLight = Color(0xFFF2ECFC)

// Dark Mode (Linear Obsidian Precision 4-Tier)
val ThingsDarkCanvas = Color(0xFF0B0D11)
val ThingsDarkCard = Color(0xFF13161C)
val ThingsDarkInset = Color(0xFF1C2029)
val ThingsDarkCodeWell = Color(0xFF0F1217) // recessed darker than card
val ThingsDarkSubtlePill = Color(0xFF1C2029)
val ThingsDarkCardBorder = Color(0x14FFFFFF) // 8% crisp frame
val ThingsDarkHairline = Color(0x0DFFFFFF)   // 5% quieter inner divider
val ThingsDarkSegmentedTrack = Color(0xFF0F1217)
val ThingsDarkSegmentedActive = Color(0xFF242935)
val ThingsDarkPrimaryInk = Color(0xFFF2F4F8)
val ThingsDarkSecondaryInk = Color(0xFF949BA6)
val ThingsDarkMutedInk = Color(0xFF636B78)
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

val LitHubLightColorScheme = lightColorScheme(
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
    surfaceContainerLow = ThingsLightCanvas,
    surfaceContainer = ThingsLightCanvas,
    surfaceContainerHigh = ThingsLightInset,
    surfaceContainerHighest = Color(0xFFDDE4EE),
    outline = ThingsLightMutedInk,
    outlineVariant = ThingsLightHairline,
)

val LitHubDarkColorScheme = darkColorScheme(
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
    surfaceContainerLow = ThingsDarkCanvas,
    surfaceContainer = ThingsDarkCanvas,
    surfaceContainerHigh = ThingsDarkInset,
    surfaceContainerHighest = Color(0xFF2B3340),
    outline = ThingsDarkMutedInk,
    outlineVariant = ThingsDarkHairline,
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

val LightLitHubExtendedColors = LitHubExtendedColors(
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
    shimmerBase = Color(0xFFE6ECF3),
    shimmerHighlight = Color(0xFFF6F8FB),
    isDark = false,
)

val DarkLitHubExtendedColors = LitHubExtendedColors(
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
    shimmerBase = Color(0xFF1E242D),
    shimmerHighlight = Color(0xFF2B3442),
    isDark = true,
)

val LocalLitHubExtendedColors = staticCompositionLocalOf { LightLitHubExtendedColors }
