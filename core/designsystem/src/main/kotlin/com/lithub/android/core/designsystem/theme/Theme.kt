package com.lithub.android.core.designsystem.theme

import android.os.Build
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
import androidx.compose.ui.platform.LocalContext
import com.lithub.android.core.model.CodeTheme

val LocalCodeTheme = staticCompositionLocalOf { CodeTheme.VITESSE }
val LocalExternalUrlOpener = staticCompositionLocalOf<((String) -> Unit)?> { null }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LitHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    codeTheme: CodeTheme = CodeTheme.VITESSE,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> LitHubDarkColorScheme
        else -> LitHubLightColorScheme
    }
    val extendedColors = if (darkTheme) DarkLitHubExtendedColors else LightLitHubExtendedColors

    CompositionLocalProvider(
        LocalLitHubExtendedColors provides extendedColors,
        LocalCodeTheme provides codeTheme,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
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
}
