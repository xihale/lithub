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

val LitHubTypography = Typography(
    // Screen Title: 26sp / 32sp, Bold, -0.4sp
    headlineMedium = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    // Section Heading: 18sp / 24sp, SemiBold, -0.2sp
    titleLarge = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    ),
    // Card / Item Title: 15.5sp / 21sp, SemiBold/Medium, -0.1sp
    titleMedium = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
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
    // Pill / Chip Label: 12sp / 15sp, Medium, +0.1sp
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
