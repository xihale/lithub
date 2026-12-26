package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Official GitHub Linguist language colors for 40+ popular languages.
 */
object LitHubLanguageColors {
    private val FallbackColor = Color(0xFF8B949E)

    private val LanguageColorMap: Map<String, Color> =
        mapOf(
            "kotlin" to Color(0xFFA97BFF),
            "java" to Color(0xFFB07219),
            "javascript" to Color(0xFFF1E05A),
            "typescript" to Color(0xFF3178C6),
            "python" to Color(0xFF3572A5),
            "rust" to Color(0xFFDEA584),
            "go" to Color(0xFF00ADD8),
            "c" to Color(0xFF555555),
            "c++" to Color(0xFFF34B7D),
            "c#" to Color(0xFF178600),
            "swift" to Color(0xFFF05138),
            "objective-c" to Color(0xFF438EFF),
            "dart" to Color(0xFF00B4AB),
            "ruby" to Color(0xFF701516),
            "php" to Color(0xFF4F5D95),
            "shell" to Color(0xFF89E051),
            "bash" to Color(0xFF89E051),
            "zsh" to Color(0xFF89E051),
            "powershell" to Color(0xFF012456),
            "html" to Color(0xFFE34C26),
            "css" to Color(0xFF663399),
            "scss" to Color(0xFFC6538C),
            "vue" to Color(0xFF41B883),
            "svelte" to Color(0xFFFF3E00),
            "scala" to Color(0xFFC22D40),
            "groovy" to Color(0xFF4298B8),
            "gradle" to Color(0xFF02303A),
            "elixir" to Color(0xFF6E4A7E),
            "erlang" to Color(0xFFB83998),
            "haskell" to Color(0xFF5E5086),
            "ocaml" to Color(0xFFEF7A08),
            "clojure" to Color(0xFFDB5855),
            "lua" to Color(0xFF000080),
            "perl" to Color(0xFF0298C3),
            "r" to Color(0xFF198CE7),
            "julia" to Color(0xFFA270BA),
            "zig" to Color(0xFFEC915C),
            "nim" to Color(0xFFFFC200),
            "sql" to Color(0xFFE38C00),
            "dockerfile" to Color(0xFF384D54),
            "makefile" to Color(0xFF427819),
            "cmake" to Color(0xFFDA3434),
            "nix" to Color(0xFF7E7EFF),
            "hcl" to Color(0xFF844FBA),
            "yaml" to Color(0xFFCB171E),
            "json" to Color(0xFF292929),
            "toml" to Color(0xFF9C4221),
            "xml" to Color(0xFF0060AC),
            "markdown" to Color(0xFF083FA1),
            "assembly" to Color(0xFF6E4C13),
            "solidity" to Color(0xFFAA6746),
            "jupyter notebook" to Color(0xFFDA5B0B),
        )

    fun colorFor(language: String?): Color {
        if (language.isNullOrBlank()) return FallbackColor
        return LanguageColorMap[language.trim().lowercase()] ?: FallbackColor
    }
}

@Composable
fun LitHubLanguageDot(
    language: String,
    modifier: Modifier = Modifier,
    size: Dp = 10.dp,
) {
    val dotColor = remember(language) { LitHubLanguageColors.colorFor(language) }
    Box(
        modifier =
            modifier
                .size(size)
                .background(dotColor, CircleShape),
    )
}
