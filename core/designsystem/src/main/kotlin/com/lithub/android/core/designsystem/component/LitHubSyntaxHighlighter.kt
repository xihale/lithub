package com.lithub.android.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.lithub.android.core.model.CodeTheme
import dev.snipme.highlights.Highlights
import dev.snipme.highlights.model.BoldHighlight
import dev.snipme.highlights.model.CodeHighlight
import dev.snipme.highlights.model.ColorHighlight
import dev.snipme.highlights.model.PhraseLocation
import dev.snipme.highlights.model.SyntaxLanguage
import dev.snipme.highlights.model.SyntaxTheme
import dev.snipme.highlights.model.SyntaxThemes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Remembers syntax-highlighted [AnnotatedString] lines for [lines], serving warm cache hits
 * synchronously from [LitHubSyntaxHighlighter.getCachedHighlightedLines] and computing misses
 * asynchronously on [Dispatchers.Default] via [LitHubSyntaxHighlighter.highlightLines].
 */
@Composable
fun rememberHighlightedCodeLines(
    lines: List<String>,
    languageOrFileName: String?,
    isDark: Boolean = LitHubTheme.extendedColors.isDark,
    codeTheme: CodeTheme = LocalCodeTheme.current,
): List<AnnotatedString> {
    val isEmpty = lines.isEmpty()
    val joinedCode = remember(lines) { lines.joinToString("\n") }
    val inferredLanguage =
        remember(languageOrFileName) {
            LitHubSyntaxHighlighter.inferLanguage(languageOrFileName)
        }
    val cachedHighlightedLines =
        remember(isEmpty, joinedCode, inferredLanguage, isDark, codeTheme) {
            if (isEmpty) {
                emptyList()
            } else {
                LitHubSyntaxHighlighter.getCachedHighlightedLines(
                    code = joinedCode,
                    language = inferredLanguage,
                    isDark = isDark,
                    codeTheme = codeTheme,
                )
            }
        }
    val plainLines = remember(lines) { lines.map(::AnnotatedString) }
    val highlightedLines by produceState(
        initialValue = cachedHighlightedLines ?: plainLines,
        isEmpty,
        joinedCode,
        inferredLanguage,
        isDark,
        codeTheme,
    ) {
        if (cachedHighlightedLines != null) {
            value = cachedHighlightedLines
            return@produceState
        }
        value = plainLines
        if (isEmpty) return@produceState
        value =
            withContext(Dispatchers.Default) {
                LitHubSyntaxHighlighter.highlightLines(
                    code = joinedCode,
                    language = inferredLanguage,
                    isDark = isDark,
                    codeTheme = codeTheme,
                )
            }
    }
    return cachedHighlightedLines ?: highlightedLines
}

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
    private const val MAX_CACHE_ENTRIES: Int = 64
    private const val MAX_CACHED_CODE_CHARS: Int = 24_000

    private data class HighlightCacheKey(
        val code: String,
        val language: String,
        val isDark: Boolean,
        val codeTheme: CodeTheme,
    )

    private val linesCacheLock = Any()
    private val linesCache =
        object : LinkedHashMap<HighlightCacheKey, List<AnnotatedString>>(
            MAX_CACHE_ENTRIES,
            0.75f,
            true,
        ) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<HighlightCacheKey, List<AnnotatedString>>?,
            ): Boolean = size > MAX_CACHE_ENTRIES
        }

    private val codeCacheLock = Any()
    private val codeCache =
        object : LinkedHashMap<HighlightCacheKey, AnnotatedString>(
            MAX_CACHE_ENTRIES,
            0.75f,
            true,
        ) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<HighlightCacheKey, AnnotatedString>?,
            ): Boolean = size > MAX_CACHE_ENTRIES
        }

    /**
     * Fast, non-blocking cache lookup for [highlightLines] so scrolling composables can
     * initialize `produceState` with cached spans and avoid plain-to-highlighted flashes.
     */
    fun getCachedHighlightedLines(
        code: String,
        language: String?,
        isDark: Boolean,
        codeTheme: CodeTheme = CodeTheme.VITESSE,
    ): List<AnnotatedString>? {
        if (code.length > MAX_CACHED_CODE_CHARS) return null
        val key = HighlightCacheKey(code, inferLanguage(language), isDark, codeTheme)
        return synchronized(linesCacheLock) { linesCache[key] }
    }

    /**
     * Fast, non-blocking cache lookup for [highlightCode].
     */
    fun getCachedHighlightedCode(
        code: String,
        language: String?,
        isDark: Boolean,
        codeTheme: CodeTheme = CodeTheme.VITESSE,
    ): AnnotatedString? {
        if (code.length > MAX_CACHED_CODE_CHARS) return null
        val key = HighlightCacheKey(code, inferLanguage(language), isDark, codeTheme)
        return synchronized(codeCacheLock) { codeCache[key] }
    }

    internal val VitesseDarkTheme =
        SyntaxTheme(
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

    internal val VitesseLightTheme =
        SyntaxTheme(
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

    internal val TokyoNightDarkTheme =
        SyntaxTheme(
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

    internal val TokyoNightDayTheme =
        SyntaxTheme(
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

    internal val FlexokiDarkTheme =
        SyntaxTheme(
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

    internal val FlexokiLightTheme =
        SyntaxTheme(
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

    internal fun resolveTheme(
        codeTheme: CodeTheme,
        isDark: Boolean,
    ): SyntaxTheme =
        when (codeTheme) {
            CodeTheme.VITESSE -> if (isDark) VitesseDarkTheme else VitesseLightTheme
            CodeTheme.TOKYO_NIGHT -> if (isDark) TokyoNightDarkTheme else TokyoNightDayTheme
            CodeTheme.FLEXOKI -> if (isDark) FlexokiDarkTheme else FlexokiLightTheme
            CodeTheme.ATOM_ONE -> SyntaxThemes.atom(darkMode = isDark)
        }

    internal fun plainColor(
        isDark: Boolean,
        codeTheme: CodeTheme = CodeTheme.VITESSE,
    ): Color {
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

    private fun directLanguageMap(token: String): String? =
        when (token) {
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
            "rust", "zig" -> SyntaxLanguage.RUST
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
     * Highlights [code] line-by-line using [Highlights] (or a built-in tokenizer
     * for languages like Typst) while preserving multi-line comment and string
     * state across lines.
     */
    fun highlightLines(
        code: String,
        language: String?,
        isDark: Boolean,
        codeTheme: CodeTheme = CodeTheme.VITESSE,
    ): List<AnnotatedString> {
        val canonicalLanguage = inferLanguage(language)
        val cacheKey =
            if (code.length <= MAX_CACHED_CODE_CHARS) {
                HighlightCacheKey(code, canonicalLanguage, isDark, codeTheme)
            } else {
                null
            }
        if (cacheKey != null) {
            synchronized(linesCacheLock) { linesCache[cacheKey] }?.let { return it }
        }

        val normalized = code.replace("\r\n", "\n").replace('\r', '\n')
        val rawLines = normalized.split('\n')
        if (normalized.isEmpty()) {
            return listOf(AnnotatedString(""))
        }

        val theme = resolveTheme(codeTheme, isDark)

        val highlights =
            if (canonicalLanguage == "typst") {
                highlightTypst(normalized, theme)
            } else {
                val syntaxLanguage = toSyntaxLanguage(language)
                runCatching {
                    Highlights
                        .Builder()
                        .code(normalized)
                        .language(syntaxLanguage)
                        .theme(theme)
                        .build()
                        .getHighlights()
                }.getOrElse { emptyList() }
            }

        val result =
            sliceHighlightsByLine(
                rawLines = rawLines,
                totalLength = normalized.length,
                highlights = highlights,
                theme = theme,
            )
        if (cacheKey != null) {
            synchronized(linesCacheLock) { linesCache[cacheKey] = result }
        }
        return result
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
        val canonicalLanguage = inferLanguage(language)
        val cacheKey =
            if (code.length <= MAX_CACHED_CODE_CHARS) {
                HighlightCacheKey(code, canonicalLanguage, isDark, codeTheme)
            } else {
                null
            }
        if (cacheKey != null) {
            synchronized(codeCacheLock) { codeCache[cacheKey] }?.let { return it }
        }

        val lines = highlightLines(code = code, language = language, isDark = isDark, codeTheme = codeTheme)
        val result =
            buildAnnotatedString {
                lines.forEachIndexed { index, annotatedLine ->
                    if (index > 0) append('\n')
                    append(annotatedLine)
                }
            }
        if (cacheKey != null) {
            synchronized(codeCacheLock) { codeCache[cacheKey] = result }
        }
        return result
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

        val builders =
            Array(lineCount) { idx ->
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

    private fun CodeHighlight.toSpanStyle(theme: SyntaxTheme): SpanStyle? =
        when (this) {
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

    private fun findLineIndex(
        lineStarts: IntArray,
        offset: Int,
    ): Int {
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

    // -------------------------------------------------------------------------
    // Lightweight Typst (.typ / typst) syntax highlighter
    // -------------------------------------------------------------------------

    private enum class TypstMode {
        MARKUP,
        MARKUP_BRACKET,
        CODE_STMT,
        CODE_PAREN,
        CODE_BRACE,
    }

    private val TYPST_KEYWORDS: Set<String> =
        setOf(
            "let",
            "set",
            "show",
            "import",
            "include",
            "if",
            "else",
            "for",
            "while",
            "in",
            "return",
            "break",
            "continue",
            "context",
            "as",
            "and",
            "or",
            "not",
            "none",
            "auto",
            "true",
            "false",
        )

    private val TYPST_STMT_KEYWORDS: Set<String> =
        setOf(
            "let",
            "set",
            "show",
            "import",
            "include",
            "if",
            "for",
            "while",
            "context",
            "return",
        )

    private val TYPST_UNITS: Set<String> =
        setOf(
            "pt",
            "mm",
            "cm",
            "in",
            "em",
            "fr",
            "deg",
            "rad",
        )

    private fun highlightTypst(
        code: String,
        theme: SyntaxTheme,
    ): List<CodeHighlight> {
        val n = code.length
        val out = ArrayList<CodeHighlight>()
        val modes = ArrayDeque<TypstMode>()
        modes.addLast(TypstMode.MARKUP)

        var i = 0
        var atLineStart = true

        while (i < n) {
            val mode = modes.last()
            val inMarkup = mode == TypstMode.MARKUP || mode == TypstMode.MARKUP_BRACKET
            val ch = code[i]

            if (ch == '\n') {
                if (mode == TypstMode.CODE_STMT) {
                    modes.removeLast()
                }
                atLineStart = true
                i++
                continue
            }

            if (ch == ' ' || ch == '\t') {
                i++
                continue
            }

            // Comments: // line comment and nested /* ... */ block comment (valid in both markup and code)
            if (ch == '/' && i + 1 < n && code[i + 1] == '/') {
                val start = i
                i += 2
                while (i < n && code[i] != '\n') i++
                out.add(ColorHighlight(PhraseLocation(start, i), theme.comment))
                atLineStart = false
                continue
            }
            if (ch == '/' && i + 1 < n && code[i + 1] == '*') {
                val start = i
                i = scanTypstBlockComment(code, i)
                out.add(ColorHighlight(PhraseLocation(start, i), theme.multilineComment))
                atLineStart = false
                continue
            }

            // Raw/code spans (`...` or ```...```)
            if (ch == '`') {
                val start = i
                i = scanTypstRaw(code, i)
                out.add(ColorHighlight(PhraseLocation(start, i), theme.literal))
                atLineStart = false
                continue
            }

            // Inline or block math ($...$)
            if (ch == '$') {
                val start = i
                i = scanTypstMath(code, i)
                out.add(ColorHighlight(PhraseLocation(start, i), theme.metadata))
                atLineStart = false
                continue
            }

            if (inMarkup) {
                // Escaped characters in markup mode
                if (ch == '\\' && i + 1 < n) {
                    i += 2
                    atLineStart = false
                    continue
                }

                // Headings: = ..., == ..., === ... at start of line
                if (atLineStart && ch == '=') {
                    var eqEnd = i
                    while (eqEnd < n && code[eqEnd] == '=') eqEnd++
                    if (eqEnd < n && (code[eqEnd] == ' ' || code[eqEnd] == '\t')) {
                        val start = i
                        var end = eqEnd
                        while (end < n && code[end] != '\n') {
                            if (code[end] == '/' && end + 1 < n && (code[end + 1] == '/' || code[end + 1] == '*')) {
                                break
                            }
                            if (code[end] == '<' && scanTypstLabelEnd(code, end) > end) {
                                break
                            }
                            end++
                        }
                        val trimmedEnd = trimTrailingSpaces(code, start, end)
                        if (trimmedEnd > start) {
                            val loc = PhraseLocation(start, trimmedEnd)
                            out.add(ColorHighlight(loc, theme.mark))
                            out.add(BoldHighlight(loc))
                        }
                        i = end
                        atLineStart = false
                        continue
                    }
                }

                // Content bracket nesting
                if (ch == '[') {
                    modes.addLast(TypstMode.MARKUP_BRACKET)
                    i++
                    atLineStart = false
                    continue
                }
                if (ch == ']' && mode == TypstMode.MARKUP_BRACKET) {
                    modes.removeLast()
                    i++
                    atLineStart = false
                    continue
                }

                // Labels (<label>)
                if (ch == '<') {
                    val end = scanTypstLabelEnd(code, i)
                    if (end > i) {
                        out.add(ColorHighlight(PhraseLocation(i, end), theme.metadata))
                        i = end
                        atLineStart = false
                        continue
                    }
                }

                // References (@ref) when not part of an email/word
                if (ch == '@' && (i == 0 || !isTypstRefPrevBlocked(code[i - 1]))) {
                    val end = scanTypstRefEnd(code, i)
                    if (end > i + 1) {
                        out.add(ColorHighlight(PhraseLocation(i, end), theme.metadata))
                        i = end
                        atLineStart = false
                        continue
                    }
                }

                // Code expressions in markup (#let, #set, #text(...), #{...}, #(...))
                if (ch == '#' && i + 1 < n) {
                    val next = code[i + 1]
                    if (next == '{') {
                        modes.addLast(TypstMode.CODE_BRACE)
                        i += 2
                        atLineStart = false
                        continue
                    }
                    if (next == '(') {
                        modes.addLast(TypstMode.CODE_PAREN)
                        i += 2
                        atLineStart = false
                        continue
                    }
                    if (isTypstIdentStart(next)) {
                        val start = i
                        val identEnd = scanTypstIdentEnd(code, i + 1)
                        val ident = code.substring(i + 1, identEnd)
                        if (ident in TYPST_KEYWORDS) {
                            out.add(ColorHighlight(PhraseLocation(start, identEnd), theme.keyword))
                            if (ident in TYPST_STMT_KEYWORDS) {
                                modes.addLast(TypstMode.CODE_STMT)
                            }
                            i = identEnd
                        } else {
                            out.add(ColorHighlight(PhraseLocation(start, identEnd), theme.mark))
                            i = identEnd
                            // Handle chained field/method calls like #std.text(12pt) or #calc.sin(90deg)
                            while (i + 1 < n && code[i] == '.' && isTypstIdentStart(code[i + 1])) {
                                val segStart = i + 1
                                val segEnd = scanTypstIdentEnd(code, segStart)
                                if (segEnd < n && code[segEnd] == '(') {
                                    out.add(ColorHighlight(PhraseLocation(segStart, segEnd), theme.mark))
                                }
                                i = segEnd
                            }
                            if (i < n && code[i] == '(') {
                                modes.addLast(TypstMode.CODE_PAREN)
                                i++
                            }
                        }
                        atLineStart = false
                        continue
                    }
                }

                atLineStart = false
                i++
            } else {
                // CODE mode (CODE_STMT, CODE_PAREN, CODE_BRACE)
                atLineStart = false

                // String literals
                if (ch == '"') {
                    val start = i
                    i = scanTypstString(code, i)
                    out.add(ColorHighlight(PhraseLocation(start, i), theme.string))
                    continue
                }

                // Labels (<label>)
                if (ch == '<') {
                    val end = scanTypstLabelEnd(code, i)
                    if (end > i) {
                        out.add(ColorHighlight(PhraseLocation(i, end), theme.metadata))
                        i = end
                        continue
                    }
                }

                // References (@ref)
                if (ch == '@' && (i == 0 || !isTypstRefPrevBlocked(code[i - 1]))) {
                    val end = scanTypstRefEnd(code, i)
                    if (end > i + 1) {
                        out.add(ColorHighlight(PhraseLocation(i, end), theme.metadata))
                        i = end
                        continue
                    }
                }

                // Numbers & Typst units (12pt, 1.5em, 50%, 2fr, 10mm, 90deg, 0xff)
                if (ch.isDigit()) {
                    val start = i
                    i = scanTypstNumberEnd(code, i)
                    out.add(ColorHighlight(PhraseLocation(start, i), theme.literal))
                    continue
                }

                // Identifiers, keywords, and function calls
                if (isTypstIdentStart(ch)) {
                    val start = i
                    val end = scanTypstIdentEnd(code, i)
                    val ident = code.substring(start, end)
                    if (ident in TYPST_KEYWORDS) {
                        out.add(ColorHighlight(PhraseLocation(start, end), theme.keyword))
                    } else if (end < n && code[end] == '(') {
                        out.add(ColorHighlight(PhraseLocation(start, end), theme.mark))
                    }
                    i = end
                    continue
                }

                // Delimiters & mode transitions
                when (ch) {
                    '(' -> modes.addLast(TypstMode.CODE_PAREN)
                    '{' -> modes.addLast(TypstMode.CODE_BRACE)
                    '[' -> modes.addLast(TypstMode.MARKUP_BRACKET)
                    ')' -> if (mode == TypstMode.CODE_PAREN) modes.removeLast()
                    '}' -> if (mode == TypstMode.CODE_BRACE) modes.removeLast()
                    ';' -> if (mode == TypstMode.CODE_STMT) modes.removeLast()
                }
                i++
            }
        }

        return out
    }

    private fun scanTypstBlockComment(
        code: String,
        start: Int,
    ): Int {
        val n = code.length
        var i = start + 2
        var depth = 1
        while (i < n && depth > 0) {
            if (code[i] == '/' && i + 1 < n && code[i + 1] == '*') {
                depth++
                i += 2
            } else if (code[i] == '*' && i + 1 < n && code[i + 1] == '/') {
                depth--
                i += 2
            } else {
                i++
            }
        }
        return i
    }

    private fun scanTypstString(
        code: String,
        start: Int,
    ): Int {
        val n = code.length
        var i = start + 1
        while (i < n) {
            when (code[i]) {
                '\\' -> i += if (i + 1 < n) 2 else 1
                '"' -> return i + 1
                else -> i++
            }
        }
        return n
    }

    private fun scanTypstMath(
        code: String,
        start: Int,
    ): Int {
        val n = code.length
        var i = start + 1
        var inString = false
        while (i < n) {
            val ch = code[i]
            if (ch == '\\' && i + 1 < n) {
                i += 2
                continue
            }
            if (ch == '"') {
                inString = !inString
                i++
                continue
            }
            if (!inString && ch == '$') {
                return i + 1
            }
            i++
        }
        return n
    }

    private fun scanTypstRaw(
        code: String,
        start: Int,
    ): Int {
        val n = code.length
        var ticks = 0
        var i = start
        while (i < n && code[i] == '`') {
            ticks++
            i++
        }
        // In Typst, `` (two backticks) is an empty raw span.
        if (ticks == 2) return i
        while (i < n) {
            if (code[i] == '`') {
                var run = 0
                while (i + run < n && code[i + run] == '`') run++
                i += run
                if (run >= ticks) return i
            } else {
                i++
            }
        }
        return n
    }

    private fun scanTypstNumberEnd(
        code: String,
        start: Int,
    ): Int {
        val n = code.length
        var i = start
        if (code[i] == '0' && i + 1 < n) {
            when (code[i + 1]) {
                'x', 'X' -> {
                    i += 2
                    while (i < n && (code[i].isDigit() || code[i] in 'a'..'f' || code[i] in 'A'..'F')) i++
                    return i
                }
                'b', 'B' -> {
                    i += 2
                    while (i < n && (code[i] == '0' || code[i] == '1')) i++
                    return i
                }
                'o', 'O' -> {
                    i += 2
                    while (i < n && code[i] in '0'..'7') i++
                    return i
                }
            }
        }
        while (i < n && code[i].isDigit()) i++
        if (i < n && code[i] == '.' && i + 1 < n && code[i + 1].isDigit()) {
            i++
            while (i < n && code[i].isDigit()) i++
        }
        if (i < n && (code[i] == 'e' || code[i] == 'E')) {
            var exp = i + 1
            if (exp < n && (code[exp] == '+' || code[exp] == '-')) exp++
            if (exp < n && code[exp].isDigit()) {
                i = exp
                while (i < n && code[i].isDigit()) i++
            }
        }
        if (i < n && code[i] == '%') {
            return i + 1
        }
        if (i < n && code[i].isLetter()) {
            var uEnd = i
            while (uEnd < n && code[uEnd].isLetter()) uEnd++
            val unit = code.substring(i, uEnd)
            if (unit in TYPST_UNITS && (uEnd == n || !isTypstIdentPart(code[uEnd]))) {
                return uEnd
            }
        }
        return i
    }

    private fun scanTypstIdentEnd(
        code: String,
        start: Int,
    ): Int {
        val n = code.length
        var i = start
        while (i < n && isTypstIdentPart(code[i])) i++
        while (i > start && code[i - 1] == '-') i--
        return i
    }

    private fun scanTypstLabelEnd(
        code: String,
        start: Int,
    ): Int {
        val n = code.length
        var i = start + 1
        if (i >= n || !isTypstIdentStart(code[i])) return start
        while (i < n && isTypstLabelChar(code[i])) i++
        return if (i < n && code[i] == '>') i + 1 else start
    }

    private fun scanTypstRefEnd(
        code: String,
        start: Int,
    ): Int {
        val n = code.length
        var i = start + 1
        if (i >= n || !isTypstIdentStart(code[i])) return start
        while (i < n && isTypstLabelChar(code[i])) i++
        while (i > start + 1 && (code[i - 1] == '.' || code[i - 1] == ':' || code[i - 1] == '-')) i--
        return i
    }

    private fun trimTrailingSpaces(
        code: String,
        start: Int,
        end: Int,
    ): Int {
        var i = end
        while (i > start && (code[i - 1] == ' ' || code[i - 1] == '\t')) i--
        return i
    }

    private fun isTypstIdentStart(ch: Char): Boolean = ch.isLetter() || ch == '_'

    private fun isTypstIdentPart(ch: Char): Boolean = ch.isLetterOrDigit() || ch == '_' || ch == '-'

    private fun isTypstLabelChar(ch: Char): Boolean =
        ch.isLetterOrDigit() || ch == '_' || ch == '-' || ch == ':' || ch == '.'

    private fun isTypstRefPrevBlocked(ch: Char): Boolean = ch.isLetterOrDigit() || ch == '_'
}
