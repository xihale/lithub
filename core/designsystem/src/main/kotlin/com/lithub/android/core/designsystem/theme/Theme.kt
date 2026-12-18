package com.lithub.android.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.lithub.android.core.model.CodeTheme

val LocalCodeTheme = staticCompositionLocalOf { CodeTheme.VITESSE }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LitHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    codeTheme: CodeTheme = CodeTheme.VITESSE,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) LitHubDarkColorScheme else LitHubLightColorScheme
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
