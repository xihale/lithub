package com.lithub.android.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LitHubSansFamily: FontFamily = FontFamily.SansSerif
val LitHubMonoFamily: FontFamily = FontFamily.Monospace

val LitHubCodeTextStyle = TextStyle(
    fontFamily = LitHubMonoFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 19.5.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = "tnum",
)

val LitHubMonoMetaTextStyle = TextStyle(
    fontFamily = LitHubMonoFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = "tnum",
)

/**
 * Tabular-numeral sans-serif style for KPI counters, dates, badges, and table numbers.
 */
val LitHubNumericTextStyle = TextStyle(
    fontFamily = LitHubSansFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 13.sp,
    lineHeight = 17.sp,
    letterSpacing = (-0.1).sp,
    fontFeatureSettings = "tnum",
)

/**
 * Enables tabular numerals (`tnum`) on any [TextStyle] so counts, timestamps,
 * and line numbers align cleanly without jitter.
 */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")

val LitHubTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    // Screen Title: 26sp / 32sp, Bold, -0.5sp optical tracking
    headlineMedium = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.5).sp,
    ),
    // Section Heading: 18sp / 24sp, SemiBold, -0.25sp
    titleLarge = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.25).sp,
    ),
    // Card / Item Title: 15.5sp / 21sp, Medium, -0.15sp
    titleMedium = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.05).sp,
    ),
    // Body Prose: 14.5sp / 22sp, Regular
    bodyLarge = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    // Metadata / Sublabel: 12.5sp / 17sp
    bodySmall = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.sp,
    ),
    // Pill / Chip Label: 13sp / 18sp, Medium
    labelLarge = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.1.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp,
    ),
)
