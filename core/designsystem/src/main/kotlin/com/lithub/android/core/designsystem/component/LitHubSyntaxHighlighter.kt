package com.lithub.android.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import dev.snipme.highlights.Highlights
import dev.snipme.highlights.model.BoldHighlight
import dev.snipme.highlights.model.CodeHighlight
import dev.snipme.highlights.model.ColorHighlight
import dev.snipme.highlights.model.SyntaxLanguage
import dev.snipme.highlights.model.SyntaxTheme

/**
 * Syntax highlighter facade backed by [dev.snipme.highlights.Highlights] with
 * GitHub Primer Dark & Light [SyntaxTheme] palettes.
 *
 * Highlights full multi-line code documents in a single pass (preserving multi-line
 * comments and strings across line boundaries) and slices spans cleanly per line
 * for [LitHubFreePanCodeSurface].
 */
object LitHubSyntaxHighlighter {

    private const val ALPHA_MASK: Int = 0xFF000000.toInt()

    internal val PrimerDarkTheme = SyntaxTheme(
        key = "github_primer_dark",
        code = 0xE6EDF3,
        keyword = 0xFF7B72,
        string = 0xA5D6FF,
        literal = 0x79C0FF,
        comment = 0x8B949E,
        metadata = 0x7EE787,
        multilineComment = 0x8B949E,
        punctuation = 0xE6EDF3,
        mark = 0xD2A8FF,
    )

    internal val PrimerLightTheme = SyntaxTheme(
        key = "github_primer_light",
        code = 0x1F2328,
        keyword = 0xCF222E,
        string = 0x0A3069,
        literal = 0x0550AE,
        comment = 0x6E7781,
        metadata = 0x116329,
        multilineComment = 0x6E7781,
        punctuation = 0x1F2328,
        mark = 0x8250DF,
    )

    internal fun plainColor(isDark: Boolean): Color {
        val rgb = if (isDark) PrimerDarkTheme.code else PrimerLightTheme.code
        return Color(rgb or ALPHA_MASK)
    }

    /**
     * Infers a canonical language key from a filename, path, extension, or language tag.
     */
    fun inferLanguage(filenameOrLang: String?): String {
        val raw = filenameOrLang?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return ""

        directLanguageMap(raw)?.let { return it }

        val basename = raw.substringAfterLast('/')
        directLanguageMap(basename)?.let { return it }

        when (basename) {
            ".bashrc", ".zshrc", ".profile", ".bash_profile", "bashrc", "zshrc" -> return "bash"
            ".gitignore", ".gitattributes", ".editorconfig", ".env", "gradlew.properties" -> return "properties"
        }

        val dotIndex = basename.lastIndexOf('.')
        if (dotIndex in 0 until basename.lastIndex) {
            val ext = basename.substring(dotIndex + 1)
            directLanguageMap(ext)?.let { return it }
        }

        return ""
    }

    private fun directLanguageMap(token: String): String? = when (token) {
        "kt", "kts", "kotlin", "build.gradle.kts", "settings.gradle.kts" -> "kotlin"
        "java" -> "java"
        "ts", "tsx", "js", "jsx", "mjs", "cjs", "mts", "cts", "typescript", "javascript" -> "typescript"
        "py", "pyi", "pyw", "python", "python3" -> "python"
        "rs", "rust" -> "rust"
        "go", "golang" -> "go"
        "zig" -> "zig"
        "c", "h", "cpp", "hpp", "cc", "cxx", "hh", "hxx", "c++", "objc", "mm" -> "cpp"
        "cs", "csharp", "c#" -> "csharp"
        "dart" -> "dart"
        "swift" -> "swift"
        "rb", "ruby" -> "ruby"
        "php" -> "php"
        "pl", "pm", "perl" -> "perl"
        "coffee", "coffeescript" -> "coffeescript"
        "json", "jsonc", "json5" -> "json"
        "yml", "yaml" -> "yaml"
        "toml" -> "toml"
        "xml", "html", "htm", "svg", "plist", "xhtml", "xaml", "csproj", "pom" -> "xml"
        "css", "scss", "sass", "less" -> "css"
        "sh", "bash", "zsh", "shell", "fish", "ksh", "shellscript", "console" -> "bash"
        "sql", "sqlite", "postgres", "postgresql", "psql", "mysql" -> "sql"
        "typ", "typst" -> "typst"
        "diff", "patch" -> "diff"
        "pro", "properties", "ini", "cfg", "conf", "env" -> "properties"
        else -> null
    }

    internal fun toSyntaxLanguage(canonicalOrRaw: String?): SyntaxLanguage {
        val raw = canonicalOrRaw?.trim()?.lowercase().orEmpty()
        // Distinguish plain C from C++ and JS from TS when explicitly provided.
        val ext = raw.substringAfterLast('/').substringAfterLast('.', "")
        if (raw == "c" || ext == "c" || ext == "h") return SyntaxLanguage.C
        if (raw == "javascript" || raw == "js" || ext == "js" || ext == "jsx" || ext == "mjs" || ext == "cjs") {
            return SyntaxLanguage.JAVASCRIPT
        }

        return when (inferLanguage(canonicalOrRaw)) {
            "kotlin" -> SyntaxLanguage.KOTLIN
            "java" -> SyntaxLanguage.JAVA
            "typescript" -> SyntaxLanguage.TYPESCRIPT
            "python" -> SyntaxLanguage.PYTHON
            "rust" -> SyntaxLanguage.RUST
            "go" -> SyntaxLanguage.GO
            "cpp" -> SyntaxLanguage.CPP
            "csharp" -> SyntaxLanguage.CSHARP
            "dart" -> SyntaxLanguage.DART
            "swift" -> SyntaxLanguage.SWIFT
            "ruby" -> SyntaxLanguage.RUBY
            "php" -> SyntaxLanguage.PHP
            "perl" -> SyntaxLanguage.PERL
            "coffeescript" -> SyntaxLanguage.COFFEESCRIPT
            "bash" -> SyntaxLanguage.SHELL
            else -> SyntaxLanguage.DEFAULT
        }
    }

    /**
     * Highlights [code] line-by-line using [Highlights] while preserving multi-line
     * comment and string state across lines.
     */
    fun highlightLines(
        code: String,
        language: String?,
        isDark: Boolean,
    ): List<AnnotatedString> {
        val normalized = code.replace("\r\n", "\n").replace('\r', '\n')
        val rawLines = normalized.split('\n')
        if (normalized.isEmpty()) {
            return listOf(AnnotatedString(""))
        }

        val theme = if (isDark) PrimerDarkTheme else PrimerLightTheme
        val syntaxLanguage = toSyntaxLanguage(language)

        val highlights = runCatching {
            Highlights.Builder()
                .code(normalized)
                .language(syntaxLanguage)
                .theme(theme)
                .build()
                .getHighlights()
        }.getOrElse { emptyList() }

        return sliceHighlightsByLine(
            rawLines = rawLines,
            totalLength = normalized.length,
            highlights = highlights,
            theme = theme,
        )
    }

    /**
     * Highlights [code] into a single [AnnotatedString].
     */
    fun highlightCode(
        code: String,
        language: String?,
        isDark: Boolean,
    ): AnnotatedString {
        val lines = highlightLines(code = code, language = language, isDark = isDark)
        return buildAnnotatedString {
            lines.forEachIndexed { index, annotatedLine ->
                if (index > 0) append('\n')
                append(annotatedLine)
            }
        }
    }

    /**
     * Convenience single-line highlighter.
     */
    fun highlightLine(
        line: String,
        language: String?,
        isDark: Boolean,
    ): AnnotatedString {
        if (line.isEmpty()) return AnnotatedString("")
        return highlightLines(code = line, language = language, isDark = isDark)
            .firstOrNull()
            ?: AnnotatedString(line)
    }

    private fun sliceHighlightsByLine(
        rawLines: List<String>,
        totalLength: Int,
        highlights: List<CodeHighlight>,
        theme: SyntaxTheme,
    ): List<AnnotatedString> {
        val lineCount = rawLines.size
        val lineStarts = IntArray(lineCount)
        val lineEnds = IntArray(lineCount)
        var cursor = 0
        for (idx in 0 until lineCount) {
            lineStarts[idx] = cursor
            val end = cursor + rawLines[idx].length
            lineEnds[idx] = end
            cursor = end + 1 // +1 for '\n'
        }

        val builders = Array(lineCount) { idx ->
            AnnotatedString.Builder(rawLines[idx])
        }

        for (highlight in highlights) {
            val spanStart = highlight.location.start.coerceIn(0, totalLength)
            val spanEnd = highlight.location.end.coerceIn(spanStart, totalLength)
            if (spanStart >= spanEnd) continue

            val style = highlight.toSpanStyle(theme) ?: continue

            var lineIdx = findLineIndex(lineStarts, spanStart)
            while (lineIdx < lineCount && lineStarts[lineIdx] < spanEnd) {
                val lineStart = lineStarts[lineIdx]
                val lineLen = lineEnds[lineIdx] - lineStart
                val localStart = (spanStart - lineStart).coerceAtLeast(0)
                val localEnd = (spanEnd - lineStart).coerceAtMost(lineLen)
                if (localStart < localEnd) {
                    builders[lineIdx].addStyle(style, localStart, localEnd)
                }
                lineIdx++
            }
        }

        return builders.map { it.toAnnotatedString() }
    }

    private fun CodeHighlight.toSpanStyle(theme: SyntaxTheme): SpanStyle? = when (this) {
        is ColorHighlight -> {
            // Skip redundant default plain-text color spans to keep AnnotatedString lean.
            if (rgb == theme.code || rgb == theme.punctuation) {
                null
            } else {
                val isComment = rgb == theme.comment || rgb == theme.multilineComment
                val isKeyword = rgb == theme.keyword
                SpanStyle(
                    color = Color(rgb or ALPHA_MASK),
                    fontStyle = if (isComment) FontStyle.Italic else null,
                    fontWeight = if (isKeyword) FontWeight.Medium else null,
                )
            }
        }
        is BoldHighlight -> SpanStyle(fontWeight = FontWeight.Bold)
    }

    private fun findLineIndex(lineStarts: IntArray, offset: Int): Int {
        var lo = 0
        var hi = lineStarts.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lineStarts[mid] <= offset) {
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return (lo - 1).coerceAtLeast(0)
    }
}
