package com.lithub.android.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light Mode (Primary — Things 3 Airy Canvas)
val ThingsLightCanvas = Color(0xFFF5F6F8)
val ThingsLightCard = Color(0xFFFFFFFF)
val ThingsLightCodeWell = Color(0xFFF8F9FB)
val ThingsLightSubtlePill = Color(0xFFECEFF3)
val ThingsLightHairline = Color(0x0A0F172A) // rgba(15, 23, 42, 0.04)
val ThingsLightPrimaryInk = Color(0xFF1B2128)
val ThingsLightSecondaryInk = Color(0xFF5E6B78)
val ThingsLightMutedInk = Color(0xFF94A0AD)
val ThingsBlue = Color(0xFF2B7DE9)
val ThingsBlueContainer = Color(0xFFEBF3FD)
val ThingsBlueOnContainer = Color(0xFF174EA6)

// Semantic Tokens (Light)
val LitHubEmeraldLight = Color(0xFF1E9E5A)
val LitHubEmeraldContainerLight = Color(0xFFE9F7EF)
val LitHubCoralLight = Color(0xFFD94848)
val LitHubCoralContainerLight = Color(0xFFFDEEEE)
val LitHubAmberLight = Color(0xFFD48806)
val LitHubAmberContainerLight = Color(0xFFFEF7E6)
val LitHubPurpleLight = Color(0xFF7C5CBF)
val LitHubPurpleContainerLight = Color(0xFFF3EFFB)

// Dark Mode (Harmonious Counterpart — Things 3 Dark Slate)
val ThingsDarkCanvas = Color(0xFF181B20)
val ThingsDarkCard = Color(0xFF21252C)
val ThingsDarkCodeWell = Color(0xFF14171B)
val ThingsDarkSubtlePill = Color(0xFF292E37)
val ThingsDarkHairline = Color(0x0FFFFFFF) // rgba(255, 255, 255, 0.06)
val ThingsDarkPrimaryInk = Color(0xFFE8ECF0)
val ThingsDarkSecondaryInk = Color(0xFF9AA5B1)
val ThingsDarkMutedInk = Color(0xFF6B7785)
val ThingsBlueDark = Color(0xFF5BA0F5)
val ThingsBlueContainerDark = Color(0x295BA0F5) // rgba(91, 160, 245, 0.16)
val ThingsBlueOnContainerDark = Color(0xFFD2E5FF)

// Semantic Tokens (Dark)
val LitHubEmeraldDark = Color(0xFF34C77B)
val LitHubEmeraldContainerDark = Color(0xFF153224)
val LitHubCoralDark = Color(0xFFF26B6B)
val LitHubCoralContainerDark = Color(0xFF3B1A1E)
val LitHubAmberDark = Color(0xFFF0B429)
val LitHubAmberContainerDark = Color(0xFF362A13)
val LitHubPurpleDark = Color(0xFFA78BFA)
val LitHubPurpleContainerDark = Color(0xFF271F3A)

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
    surfaceVariant = ThingsLightSubtlePill,
    onSurfaceVariant = ThingsLightSecondaryInk,
    surfaceContainerLowest = ThingsLightCard,
    surfaceContainerLow = ThingsLightCodeWell,
    surfaceContainer = ThingsLightCanvas,
    surfaceContainerHigh = ThingsLightSubtlePill,
    surfaceContainerHighest = Color(0xFFE3E7ED),
    outline = ThingsLightMutedInk,
    outlineVariant = ThingsLightHairline,
)

val LitHubDarkColorScheme = darkColorScheme(
    primary = ThingsBlueDark,
    onPrimary = Color(0xFF0A1F3D),
    primaryContainer = ThingsBlueContainerDark,
    onPrimaryContainer = ThingsBlueOnContainerDark,
    secondary = ThingsDarkSecondaryInk,
    onSecondary = ThingsDarkCanvas,
    secondaryContainer = ThingsDarkSubtlePill,
    onSecondaryContainer = ThingsDarkPrimaryInk,
    tertiary = LitHubPurpleDark,
    onTertiary = Color(0xFF1E1333),
    tertiaryContainer = LitHubPurpleContainerDark,
    onTertiaryContainer = LitHubPurpleDark,
    error = LitHubCoralDark,
    onError = Color(0xFF3D0C0C),
    errorContainer = LitHubCoralContainerDark,
    onErrorContainer = LitHubCoralDark,
    background = ThingsDarkCanvas,
    onBackground = ThingsDarkPrimaryInk,
    surface = ThingsDarkCanvas,
    onSurface = ThingsDarkPrimaryInk,
    surfaceVariant = ThingsDarkSubtlePill,
    onSurfaceVariant = ThingsDarkSecondaryInk,
    surfaceContainerLowest = ThingsDarkCard,
    surfaceContainerLow = ThingsDarkCodeWell,
    surfaceContainer = ThingsDarkCanvas,
    surfaceContainerHigh = ThingsDarkSubtlePill,
    surfaceContainerHighest = Color(0xFF323842),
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
)

val LocalLitHubExtendedColors = staticCompositionLocalOf { LightLitHubExtendedColors }
