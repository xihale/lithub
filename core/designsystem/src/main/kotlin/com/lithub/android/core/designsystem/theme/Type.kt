package com.lithub.android.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

val LitHubSansFamily: FontFamily = FontFamily.SansSerif
val LitHubMonoFamily: FontFamily = FontFamily.Monospace

private val CleanPlatformStyle = PlatformTextStyle(includeFontPadding = false)
private val CleanLineHeightStyle =
    LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    )

val LitHubCodeTextStyle =
    TextStyle(
        fontFamily = LitHubMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 19.5.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
        platformStyle = CleanPlatformStyle,
        lineHeightStyle = CleanLineHeightStyle,
    )

fun codeTextStyleForFontSizeSp(codeFontSizeSp: Int): TextStyle {
    val clamped = codeFontSizeSp.coerceIn(MIN_CODE_FONT_SIZE_SP, MAX_CODE_FONT_SIZE_SP)
    return LitHubCodeTextStyle.copy(
        fontSize = clamped.sp,
        lineHeight = (clamped + 5).sp,
    )
}

val LitHubInlineCodeTextStyle =
    TextStyle(
        fontFamily = LitHubMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        letterSpacing = (-0.15).sp,
        platformStyle = CleanPlatformStyle,
        lineHeightStyle = CleanLineHeightStyle,
    )

val LitHubMonoMetaTextStyle =
    TextStyle(
        fontFamily = LitHubMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
        platformStyle = CleanPlatformStyle,
        lineHeightStyle = CleanLineHeightStyle,
    )

/**
 * Proportional tabular metadata style for timestamps, counts, and handles.
 */
val LitHubMetaTextStyle =
    TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
        platformStyle = CleanPlatformStyle,
        lineHeightStyle = CleanLineHeightStyle,
    )

/**
 * Tabular-numeral sans-serif style for KPI counters, dates, badges, and table numbers.
 */
val LitHubNumericTextStyle =
    TextStyle(
        fontFamily = LitHubSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        letterSpacing = (-0.1).sp,
        fontFeatureSettings = "tnum",
        platformStyle = CleanPlatformStyle,
        lineHeightStyle = CleanLineHeightStyle,
    )

/**
 * Enables tabular numerals (`tnum`) on any [TextStyle] so counts, timestamps,
 * and line numbers align cleanly without jitter.
 */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")

val LitHubTypography =
    Typography(
        displaySmall =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                letterSpacing = (-0.5).sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        headlineLarge =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                lineHeight = 34.sp,
                letterSpacing = (-0.5).sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        // Screen Title: 26sp / 33sp, SemiBold, -0.3sp optical tracking
        headlineMedium =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp,
                lineHeight = 33.sp,
                letterSpacing = (-0.3).sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp,
                lineHeight = 29.sp,
                letterSpacing = (-0.2).sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        // Section Heading: 17.5sp / 24sp, SemiBold, -0.15sp
        titleLarge =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.5.sp,
                lineHeight = 24.sp,
                letterSpacing = (-0.15).sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        // Card / Item Title: 15sp / 21.5sp, Medium, -0.1sp
        titleMedium =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                lineHeight = 21.5.sp,
                letterSpacing = (-0.1).sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        titleSmall =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = (-0.05).sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        // Body Prose: 15sp / 24.5sp, Regular (1.63x CJK editorial comfort)
        bodyLarge =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                lineHeight = 24.5.sp,
                letterSpacing = 0.1.sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 13.5.sp,
                lineHeight = 21.sp,
                letterSpacing = 0.05.sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        // Metadata / Sublabel: 12.5sp / 18sp
        bodySmall =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                letterSpacing = 0.sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        // Pill / Chip Label: 13sp / 18sp, Medium
        labelLarge =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                letterSpacing = 0.sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        labelMedium =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                letterSpacing = 0.1.sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
        labelSmall =
            TextStyle(
                fontFamily = LitHubSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.7.sp,
                platformStyle = CleanPlatformStyle,
                lineHeightStyle = CleanLineHeightStyle,
            ),
    )
