package com.lithub.android.core.designsystem.theme

import android.os.Build
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ZenModeConfig

enum class ThemeContrast(val storageValue: String) {
    STANDARD("STANDARD"),
    MEDIUM("MEDIUM"),
    HIGH("HIGH"),
    ;

    companion object {
        fun fromStorageValue(value: String?): ThemeContrast =
            entries.firstOrNull { it.storageValue.equals(value?.trim(), ignoreCase = true) } ?: STANDARD
    }
}

val LocalCodeTheme = staticCompositionLocalOf { CodeTheme.VITESSE }
val LocalExternalUrlOpener = staticCompositionLocalOf<((String) -> Unit)?> { null }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalHapticFeedbackEnabled = staticCompositionLocalOf { true }
val LocalThemeContrast = staticCompositionLocalOf { ThemeContrast.STANDARD }
val LocalPureBlackDarkMode = staticCompositionLocalOf { false }
val LocalZenMode = staticCompositionLocalOf { ZenModeConfig.Default }
val LocalZenStatusBarHidden = staticCompositionLocalOf { false }

private object NoOpHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private object ReducedMotionScheme : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LitHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    pureBlackDarkMode: Boolean = false,
    themeContrast: ThemeContrast = ThemeContrast.STANDARD,
    reducedMotion: Boolean = false,
    hapticFeedbackEnabled: Boolean = true,
    codeTheme: CodeTheme = CodeTheme.VITESSE,
    zenMode: ZenModeConfig = ZenModeConfig.Default,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val baseColorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            darkTheme -> LitHubDarkColorScheme
            else -> LitHubLightColorScheme
        }
    val effectivePureBlack = darkTheme && pureBlackDarkMode
    val colorScheme =
        baseColorScheme
            .let { if (effectivePureBlack) it.toPureBlackDarkScheme() else it }
            .withContrast(contrast = themeContrast, darkTheme = darkTheme)

    val baseExtendedColors =
        when {
            effectivePureBlack -> PureBlackLitHubExtendedColors
            darkTheme -> DarkLitHubExtendedColors
            else -> LightLitHubExtendedColors
        }
    val extendedColors = baseExtendedColors.withContrast(themeContrast)

    val currentHaptics = LocalHapticFeedback.current
    val effectiveHaptics = if (hapticFeedbackEnabled) currentHaptics else NoOpHapticFeedback

    CompositionLocalProvider(
        LocalLitHubExtendedColors provides extendedColors,
        LocalCodeTheme provides codeTheme,
        LocalReducedMotion provides reducedMotion,
        LocalHapticFeedbackEnabled provides hapticFeedbackEnabled,
        LocalThemeContrast provides themeContrast,
        LocalPureBlackDarkMode provides effectivePureBlack,
        LocalZenMode provides zenMode,
        LocalHapticFeedback provides effectiveHaptics,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = if (reducedMotion) ReducedMotionScheme else MotionScheme.expressive(),
            shapes = LitHubShapes,
            typography = LitHubTypography,
            content = content,
        )
    }
}

object LitHubTheme {
    val extendedColors: LitHubExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalLitHubExtendedColors.current

    val codeTheme: CodeTheme
        @Composable
        @ReadOnlyComposable
        get() = LocalCodeTheme.current

    val reducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current

    val hapticFeedbackEnabled: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalHapticFeedbackEnabled.current

    val themeContrast: ThemeContrast
        @Composable
        @ReadOnlyComposable
        get() = LocalThemeContrast.current

    val isPureBlack: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalPureBlackDarkMode.current

    val zenMode: ZenModeConfig
        @Composable
        @ReadOnlyComposable
        get() = LocalZenMode.current
}
