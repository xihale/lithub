package com.lithub.android.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.lithub.android.core.model.CodeTheme
import dev.snipme.highlights.Highlights
import dev.snipme.highlights.model.BoldHighlight
import dev.snipme.highlights.model.CodeHighlight
import dev.snipme.highlights.model.ColorHighlight
import dev.snipme.highlights.model.SyntaxLanguage
import dev.snipme.highlights.model.SyntaxTheme
import dev.snipme.highlights.model.SyntaxThemes

/**
 * Syntax highlighter facade backed by [dev.snipme.highlights.Highlights] with
 * Vitesse (default), Tokyo Night, Flexoki, and Atom One Dark & Light [SyntaxTheme] palettes.
 *
 * Highlights full multi-line code documents in a single pass (preserving multi-line
 * comments and strings across line boundaries) and slices spans cleanly per line
 * for [LitHubFreePanCodeSurface].
 */
object LitHubSyntaxHighlighter {

    private const val ALPHA_MASK: Int = 0xFF000000.toInt()

    internal val VitesseDarkTheme = SyntaxTheme(
        key = "vitesse_dark",
        code = 0xDBD7CA,
        keyword = 0x4D9375,
        string = 0xC98A7D,
        literal = 0x4C9A91,
        comment = 0x758575,
        metadata = 0x5DA994,
        multilineComment = 0x758575,
        punctuation = 0xDBD7CA,
        mark = 0x80A665,
    )

    internal val VitesseLightTheme = SyntaxTheme(
        key = "vitesse_light",
        code = 0x393A34,
        keyword = 0x1E754F,
        string = 0xB56959,
        literal = 0x2F798A,
        comment = 0xA0ADA0,
        metadata = 0x2E8F82,
        multilineComment = 0xA0ADA0,
        punctuation = 0x393A34,
        mark = 0x59873A,
    )

    internal val TokyoNightDarkTheme = SyntaxTheme(
        key = "tokyo_night_dark",
        code = 0xC0CAF5,
        keyword = 0xBB9AF7,
        string = 0x9ECE6A,
        literal = 0xFF9E64,
        comment = 0x565F89,
        metadata = 0x2AC3DE,
        multilineComment = 0x565F89,
        punctuation = 0xC0CAF5,
        mark = 0x7AA2F7,
    )

    internal val TokyoNightDayTheme = SyntaxTheme(
        key = "tokyo_night_day",
        code = 0x3760BF,
        keyword = 0x9854F1,
        string = 0x587539,
        literal = 0xB15C00,
        comment = 0x848CB5,
        metadata = 0x007197,
        multilineComment = 0x848CB5,
        punctuation = 0x3760BF,
        mark = 0x2E7DE9,
    )

    internal val FlexokiDarkTheme = SyntaxTheme(
        key = "flexoki_dark",
        code = 0xCECDC3,
        keyword = 0xDA702C,
        string = 0x3AA99F,
        literal = 0x8B7EC8,
        comment = 0x6F6E69,
        metadata = 0x879A39,
        multilineComment = 0x6F6E69,
        punctuation = 0xCECDC3,
        mark = 0xD0A215,
    )

    internal val FlexokiLightTheme = SyntaxTheme(
        key = "flexoki_light",
        code = 0x100F0F,
        keyword = 0xBC5215,
        string = 0x24837B,
        literal = 0x5E409D,
        comment = 0x878580,
        metadata = 0x66800B,
        multilineComment = 0x878580,
        punctuation = 0x100F0F,
        mark = 0xAD8301,
    )

    internal fun resolveTheme(codeTheme: CodeTheme, isDark: Boolean): SyntaxTheme = when (codeTheme) {
        CodeTheme.VITESSE -> if (isDark) VitesseDarkTheme else VitesseLightTheme
        CodeTheme.TOKYO_NIGHT -> if (isDark) TokyoNightDarkTheme else TokyoNightDayTheme
        CodeTheme.FLEXOKI -> if (isDark) FlexokiDarkTheme else FlexokiLightTheme
        CodeTheme.ATOM_ONE -> SyntaxThemes.atom(darkMode = isDark)
    }

    internal fun plainColor(isDark: Boolean, codeTheme: CodeTheme = CodeTheme.VITESSE): Color {
        val rgb = resolveTheme(codeTheme, isDark).code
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
        codeTheme: CodeTheme = CodeTheme.VITESSE,
    ): List<AnnotatedString> {
        val normalized = code.replace("\r\n", "\n").replace('\r', '\n')
        val rawLines = normalized.split('\n')
        if (normalized.isEmpty()) {
            return listOf(AnnotatedString(""))
        }

        val theme = resolveTheme(codeTheme, isDark)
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
        codeTheme: CodeTheme = CodeTheme.VITESSE,
    ): AnnotatedString {
        val lines = highlightLines(code = code, language = language, isDark = isDark, codeTheme = codeTheme)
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
        codeTheme: CodeTheme = CodeTheme.VITESSE,
    ): AnnotatedString {
        if (line.isEmpty()) return AnnotatedString("")
        return highlightLines(code = line, language = language, isDark = isDark, codeTheme = codeTheme)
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
