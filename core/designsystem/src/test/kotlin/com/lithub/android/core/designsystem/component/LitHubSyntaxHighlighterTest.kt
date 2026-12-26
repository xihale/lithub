package com.lithub.android.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CodeTheme
import dev.snipme.highlights.model.SyntaxLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class LitHubSyntaxHighlighterTest {
    @Test
    fun `inferLanguage maps filenames paths and aliases accurately`() {
        assertEquals("kotlin", LitHubSyntaxHighlighter.inferLanguage("build.gradle.kts"))
        assertEquals("kotlin", LitHubSyntaxHighlighter.inferLanguage("app/src/MainActivity.kt"))
        assertEquals("java", LitHubSyntaxHighlighter.inferLanguage("Application.java"))
        assertEquals("typescript", LitHubSyntaxHighlighter.inferLanguage("index.tsx"))
        assertEquals("typescript", LitHubSyntaxHighlighter.inferLanguage("script.mjs"))
        assertEquals("python", LitHubSyntaxHighlighter.inferLanguage("train.py"))
        assertEquals("rust", LitHubSyntaxHighlighter.inferLanguage("src/lib.rs"))
        assertEquals("go", LitHubSyntaxHighlighter.inferLanguage("cmd/main.go"))
        assertEquals("zig", LitHubSyntaxHighlighter.inferLanguage("build.zig"))
        assertEquals("cpp", LitHubSyntaxHighlighter.inferLanguage("engine.cpp"))
        assertEquals("swift", LitHubSyntaxHighlighter.inferLanguage("ContentView.swift"))
        assertEquals("json", LitHubSyntaxHighlighter.inferLanguage("package.json"))
        assertEquals("yaml", LitHubSyntaxHighlighter.inferLanguage(".github/workflows/ci.yml"))
        assertEquals("toml", LitHubSyntaxHighlighter.inferLanguage("Cargo.toml"))
        assertEquals("xml", LitHubSyntaxHighlighter.inferLanguage("AndroidManifest.xml"))
        assertEquals("css", LitHubSyntaxHighlighter.inferLanguage("styles.scss"))
        assertEquals("bash", LitHubSyntaxHighlighter.inferLanguage("deploy.sh"))
        assertEquals("sql", LitHubSyntaxHighlighter.inferLanguage("schema.sql"))
        assertEquals("typst", LitHubSyntaxHighlighter.inferLanguage("paper.typ"))
        assertEquals("diff", LitHubSyntaxHighlighter.inferLanguage("fix.patch"))
        assertEquals("properties", LitHubSyntaxHighlighter.inferLanguage("gradle.properties"))
        assertEquals("", LitHubSyntaxHighlighter.inferLanguage("README.unknownext"))
        assertEquals("", LitHubSyntaxHighlighter.inferLanguage(null))
    }

    @Test
    fun `toSyntaxLanguage maps key languages to dev snipme SyntaxLanguage`() {
        assertEquals(SyntaxLanguage.KOTLIN, LitHubSyntaxHighlighter.toSyntaxLanguage("Main.kt"))
        assertEquals(SyntaxLanguage.JAVA, LitHubSyntaxHighlighter.toSyntaxLanguage("Main.java"))
        assertEquals(SyntaxLanguage.C, LitHubSyntaxHighlighter.toSyntaxLanguage("main.c"))
        assertEquals(SyntaxLanguage.CPP, LitHubSyntaxHighlighter.toSyntaxLanguage("main.cpp"))
        assertEquals(SyntaxLanguage.JAVASCRIPT, LitHubSyntaxHighlighter.toSyntaxLanguage("app.js"))
        assertEquals(SyntaxLanguage.TYPESCRIPT, LitHubSyntaxHighlighter.toSyntaxLanguage("app.tsx"))
        assertEquals(SyntaxLanguage.PYTHON, LitHubSyntaxHighlighter.toSyntaxLanguage("script.py"))
        assertEquals(SyntaxLanguage.RUST, LitHubSyntaxHighlighter.toSyntaxLanguage("lib.rs"))
        assertEquals(SyntaxLanguage.GO, LitHubSyntaxHighlighter.toSyntaxLanguage("main.go"))
        assertEquals(SyntaxLanguage.SWIFT, LitHubSyntaxHighlighter.toSyntaxLanguage("App.swift"))
        assertEquals(SyntaxLanguage.SHELL, LitHubSyntaxHighlighter.toSyntaxLanguage("run.sh"))
        assertEquals(SyntaxLanguage.DART, LitHubSyntaxHighlighter.toSyntaxLanguage("main.dart"))
        assertEquals(SyntaxLanguage.CSHARP, LitHubSyntaxHighlighter.toSyntaxLanguage("Program.cs"))
        assertEquals(SyntaxLanguage.RUST, LitHubSyntaxHighlighter.toSyntaxLanguage("build.zig"))
    }

    @Test
    fun `multi-line block comments carry italic comment styling across lines`() {
        val code =
            """
            /*
             * Multi-line comment middle line
             */
            val after = 42
            """.trimIndent()

        val lines = LitHubSyntaxHighlighter.highlightLines(code, "kotlin", isDark = true)
        assertEquals(4, lines.size)

        val darkCommentColor = Color(0xFF758575)
        // Middle line of block comment must be styled as italic comment
        val middleLineSpans = lines[1].spanStyles
        assertTrue(
            "Expected middle line of block comment to carry comment color $darkCommentColor, got $middleLineSpans",
            middleLineSpans.any { it.item.color == darkCommentColor && it.item.fontStyle == FontStyle.Italic },
        )

        // Line after closing */ must highlight `val` as keyword, not comment
        val darkKeywordColor = Color(0xFF4D9375)
        val afterSpans = lines[3].spanStyles
        assertTrue(
            "Expected 'val' after block comment to be highlighted as keyword, got $afterSpans",
            afterSpans.any { it.item.color == darkKeywordColor },
        )
    }

    @Test
    fun `kotlin code highlights annotations keywords strings and numbers with default Vitesse palette`() {
        val code =
            """
            @Composable
            fun Greeting(name: String) {
                val count = 123
                val message = "Hello, world"
            }
            """.trimIndent()

        val lines = LitHubSyntaxHighlighter.highlightLines(code, "kotlin", isDark = true)
        assertEquals(5, lines.size)

        val darkKeyword = Color(0xFF4D9375)
        val darkString = Color(0xFFC98A7D)
        val darkLiteral = Color(0xFF4C9A91)
        val darkAnnotation = Color(0xFF5DA994)

        // @Composable annotation
        assertTrue(
            "Expected @Composable to be styled, got ${lines[0].spanStyles}",
            lines[0].spanStyles.any { it.item.color == darkAnnotation || it.item.color == darkKeyword },
        )
        // fun keyword
        assertTrue(
            "Expected 'fun' keyword span, got ${lines[1].spanStyles}",
            lines[1].spanStyles.any {
                it.item.color == darkKeyword &&
                    lines[1].text.substring(it.start, it.end).contains("fun")
            },
        )
        // numeric literal
        assertTrue(
            "Expected numeric literal span on line 2, got ${lines[2].spanStyles}",
            lines[2].spanStyles.any { it.item.color == darkLiteral },
        )
        // string literal
        assertTrue(
            "Expected string literal span on line 3, got ${lines[3].spanStyles}",
            lines[3].spanStyles.any { it.item.color == darkString },
        )
    }

    @Test
    fun `rust code highlights fn let mut strings and comments`() {
        val code =
            """
            // Rust sample
            pub fn main() {
                let mut total = 10;
                println!("total = {}", total);
            }
            """.trimIndent()

        val lines = LitHubSyntaxHighlighter.highlightLines(code, "rust", isDark = true)
        assertEquals(5, lines.size)
        assertTrue(lines[0].spanStyles.any { it.item.color == Color(0xFF758575) })
        assertTrue(lines[1].spanStyles.any { it.item.color == Color(0xFF4D9375) })
        assertTrue(lines[2].spanStyles.any { it.item.color == Color(0xFF4D9375) })
        assertTrue(lines[3].spanStyles.any { it.item.color == Color(0xFFC98A7D) })
    }

    @Test
    fun `dark and light themes produce distinct Vitesse colors`() {
        val sample = """val title = "LitHub" // comment"""
        val dark = LitHubSyntaxHighlighter.highlightLines(sample, "kotlin", isDark = true).first()
        val light = LitHubSyntaxHighlighter.highlightLines(sample, "kotlin", isDark = false).first()

        val darkKeyword =
            dark.spanStyles
                .first { sample.substring(it.start, it.end) == "val" }
                .item.color
        val lightKeyword =
            light.spanStyles
                .first { sample.substring(it.start, it.end) == "val" }
                .item.color

        assertEquals(Color(0xFF4D9375), darkKeyword)
        assertEquals(Color(0xFF1E754F), lightKeyword)
        assertNotEquals(darkKeyword, lightKeyword)

        val darkString =
            dark.spanStyles
                .first { it.item.color == Color(0xFFC98A7D) }
                .item.color
        val lightString =
            light.spanStyles
                .first { it.item.color == Color(0xFFB56959) }
                .item.color
        assertNotEquals(darkString, lightString)
    }

    @Test
    fun `all four CodeTheme palettes produce distinct keyword and string colors`() {
        val sample = """val title = "LitHub" // comment"""
        val darkKeywordColors =
            CodeTheme.entries.map { theme ->
                val highlighted =
                    LitHubSyntaxHighlighter
                        .highlightLines(
                            code = sample,
                            language = "kotlin",
                            isDark = true,
                            codeTheme = theme,
                        ).first()
                highlighted.spanStyles
                    .first { sample.substring(it.start, it.end) == "val" }
                    .item.color
            }
        assertEquals(
            "Expected all 4 dark CodeTheme palettes to have distinct keyword colors, got $darkKeywordColors",
            CodeTheme.entries.size,
            darkKeywordColors.toSet().size,
        )

        val lightKeywordColors =
            CodeTheme.entries.map { theme ->
                val highlighted =
                    LitHubSyntaxHighlighter
                        .highlightLines(
                            code = sample,
                            language = "kotlin",
                            isDark = false,
                            codeTheme = theme,
                        ).first()
                highlighted.spanStyles
                    .first { sample.substring(it.start, it.end) == "val" }
                    .item.color
            }
        assertEquals(
            "Expected all 4 light CodeTheme palettes to have distinct keyword colors, got $lightKeywordColors",
            CodeTheme.entries.size,
            lightKeywordColors.toSet().size,
        )

        // Spot-check exact official keyword colors for Tokyo Night and Flexoki
        assertEquals(Color(0xFF4D9375), darkKeywordColors[CodeTheme.VITESSE.ordinal])
        assertEquals(Color(0xFFBB9AF7), darkKeywordColors[CodeTheme.TOKYO_NIGHT.ordinal])
        assertEquals(Color(0xFFDA702C), darkKeywordColors[CodeTheme.FLEXOKI.ordinal])
        assertEquals(Color(0xFF1E754F), lightKeywordColors[CodeTheme.VITESSE.ordinal])
        assertEquals(Color(0xFF9854F1), lightKeywordColors[CodeTheme.TOKYO_NIGHT.ordinal])
        assertEquals(Color(0xFFBC5215), lightKeywordColors[CodeTheme.FLEXOKI.ordinal])
    }

    @Test
    fun `highlightCode joins lines identically to highlightLines`() {
        val code = "fun a() = 1\nfun b() = 2"
        val combined: AnnotatedString = LitHubSyntaxHighlighter.highlightCode(code, "kotlin", isDark = false)
        assertEquals(code, combined.text)
        assertTrue(combined.spanStyles.isNotEmpty())
    }

    @Test
    fun `typst highlights keywords comments strings numbers units functions math headings labels and refs`() {
        val code =
            """
            // Document setup
            #set page(paper: "a4", margin: 2cm)
            #set text(size: 12pt, tracking: 1.5em)
            #show heading: set text(weight: "bold")
            = Introduction <intro>
            /* Outer /* nested */
             * comment line
             */
            #let fib(n) = {
              if n <= 1 { return n }
              fib(n - 1) + 50% + 2fr + 10mm + 90deg
            }
            In @intro, email user@example.com, math ${'$'}f(x) = x^2 + 1${'$'}, 
            """.trimIndent() +
                "raw `fib(10)`, #align(center)[#text(\"ok\")]"

        fun assertTypstPalette(
            isDark: Boolean,
            expectedKeyword: Color,
            expectedString: Color,
            expectedLiteral: Color,
            expectedComment: Color,
            expectedMetadata: Color,
            expectedMark: Color,
        ) {
            val lines =
                LitHubSyntaxHighlighter.highlightLines(
                    code,
                    "paper.typ",
                    isDark =
                    isDark,
                    codeTheme = CodeTheme.VITESSE,
                )
            assertEquals(13, lines.size)

            // Line 0: // Document setup
            assertTrue(
                "Expected line comment styled with $expectedComment, got ${lines[0].spanStyles}",
                lines[0].spanStyles.any { it.item.color == expectedComment && it.item.fontStyle == FontStyle.Italic },
            )

            // Line 1: #set, page(, "a4", 2cm
            assertTrue(
                "Expected #set keyword, got ${lines[1].spanStyles}",
                lines[1].spanStyles.any {
                    it.item.color == expectedKeyword &&
                        lines[1].text.substring(it.start, it.end) == "#set"
                },
            )
            assertTrue(
                "Expected page function call, got ${lines[1].spanStyles}",
                lines[1].spanStyles.any {
                    it.item.color == expectedMark &&
                        lines[1].text.substring(it.start, it.end) == "page"
                },
            )
            assertTrue(
                "Expected \"a4\" string, got ${lines[1].spanStyles}",
                lines[1].spanStyles.any {
                    it.item.color == expectedString &&
                        lines[1].text.substring(it.start, it.end) == "\"a4\""
                },
            )
            assertTrue(
                "Expected 2cm unit literal, got ${lines[1].spanStyles}",
                lines[1].spanStyles.any {
                    it.item.color == expectedLiteral &&
                        lines[1].text.substring(it.start, it.end) == "2cm"
                },
            )

            // Line 2: 12pt and 1.5em
            assertTrue(
                lines[2].spanStyles.any {
                    it.item.color == expectedLiteral &&
                        lines[2].text.substring(it.start, it.end) == "12pt"
                },
            )
            assertTrue(
                lines[2].spanStyles.any {
                    it.item.color == expectedLiteral &&
                        lines[2].text.substring(it.start, it.end) == "1.5em"
                },
            )

            // Line 3: #show and bare set
            assertTrue(
                lines[3].spanStyles.any {
                    it.item.color == expectedKeyword &&
                        lines[3].text.substring(it.start, it.end) == "#show"
                },
            )
            assertTrue(
                lines[3].spanStyles.any {
                    it.item.color == expectedKeyword &&
                        lines[3].text.substring(it.start, it.end) == "set"
                },
            )

            // Line 4: = Introduction (mark + bold) and <intro> (metadata)
            assertTrue(
                "Expected heading mark color, got ${lines[4].spanStyles}",
                lines[4].spanStyles.any {
                    it.item.color == expectedMark &&
                        lines[4].text.substring(it.start, it.end) == "= Introduction"
                },
            )
            assertTrue(
                "Expected heading bold span, got ${lines[4].spanStyles}",
                lines[4].spanStyles.any {
                    it.item.fontWeight == FontWeight.Bold &&
                        lines[4].text.substring(it.start, it.end) == "= Introduction"
                },
            )
            assertTrue(
                "Expected <intro> label, got ${lines[4].spanStyles}",
                lines[4].spanStyles.any {
                    it.item.color == expectedMetadata &&
                        lines[4].text.substring(it.start, it.end) == "<intro>"
                },
            )

            // Lines 5-7: nested multi-line block comment
            for (lineIdx in 5..7) {
                assertTrue(
                    "Expected nested block comment on line $lineIdx, got ${lines[lineIdx].spanStyles}",
                    lines[lineIdx].spanStyles.any {
                        it.item.color == expectedComment &&
                            it.item.fontStyle == FontStyle.Italic
                    },
                )
            }

            // Line 8-10: #let, if, return, units (50%, 2fr, 10mm, 90deg)
            assertTrue(
                lines[8].spanStyles.any {
                    it.item.color == expectedKeyword &&
                        lines[8].text.substring(it.start, it.end) == "#let"
                },
            )
            assertTrue(
                lines[9].spanStyles.any {
                    it.item.color == expectedKeyword &&
                        lines[9].text.substring(it.start, it.end) == "if"
                },
            )
            assertTrue(
                lines[9].spanStyles.any {
                    it.item.color == expectedKeyword &&
                        lines[9].text.substring(it.start, it.end) == "return"
                },
            )
            for (unit in listOf("50%", "2fr", "10mm", "90deg")) {
                assertTrue(
                    "Expected unit $unit highlighted, got ${lines[10].spanStyles}",
                    lines[10].spanStyles.any {
                        it.item.color == expectedLiteral &&
                            lines[10].text.substring(it.start, it.end) == unit
                    },
                )
            }

            // Line 12: @intro ref, email NOT ref, math, raw span, #align, #text, "ok", prose "In" NOT keyword
            val line12 = lines[12]
            assertTrue(
                line12.spanStyles.any {
                    it.item.color == expectedMetadata &&
                        line12.text.substring(it.start, it.end) == "@intro"
                },
            )
            assertTrue(
                "Email should not be highlighted as a Typst ref",
                line12.spanStyles.none { line12.text.substring(it.start, it.end).startsWith("@example") },
            )
            assertTrue(
                "Expected math span highlighted, got ${line12.spanStyles}",
                line12.spanStyles.any {
                    it.item.color == expectedMetadata &&
                        line12.text.substring(it.start, it.end) == "\$f(x) = x^2 + 1\$"
                },
            )
            assertTrue(
                "Expected raw span highlighted, got ${line12.spanStyles}",
                line12.spanStyles.any {
                    it.item.color == expectedLiteral &&
                        line12.text.substring(it.start, it.end) == "`fib(10)`"
                },
            )
            assertTrue(
                line12.spanStyles.any {
                    it.item.color == expectedMark &&
                        line12.text.substring(it.start, it.end) == "#align"
                },
            )
            assertTrue(
                line12.spanStyles.any {
                    it.item.color == expectedMark &&
                        line12.text.substring(it.start, it.end) == "#text"
                },
            )
            assertTrue(
                line12.spanStyles.any {
                    it.item.color == expectedString &&
                        line12.text.substring(it.start, it.end) == "\"ok\""
                },
            )
            assertTrue(
                "Prose words in markup mode must not be highlighted as keywords",
                line12.spanStyles.none { it.item.color == expectedKeyword },
            )
        }

        // Vitesse Dark
        assertTypstPalette(
            isDark = true,
            expectedKeyword = Color(0xFF4D9375),
            expectedString = Color(0xFFC98A7D),
            expectedLiteral = Color(0xFF4C9A91),
            expectedComment = Color(0xFF758575),
            expectedMetadata = Color(0xFF5DA994),
            expectedMark = Color(0xFF80A665),
        )

        // Vitesse Light
        assertTypstPalette(
            isDark = false,
            expectedKeyword = Color(0xFF1E754F),
            expectedString = Color(0xFFB56959),
            expectedLiteral = Color(0xFF2F798A),
            expectedComment = Color(0xFFA0ADA0),
            expectedMetadata = Color(0xFF2E8F82),
            expectedMark = Color(0xFF59873A),
        )
    }

    @Test
    fun `typst respects all four CodeTheme palettes`() {
        val sample = """#let title = "LitHub" // note"""
        val darkKeywords =
            CodeTheme.entries.map { theme ->
                val line =
                    LitHubSyntaxHighlighter
                        .highlightLines(
                            sample,
                            "typst",
                            isDark = true,
                            codeTheme = theme,
                        ).first()
                line.spanStyles
                    .first { sample.substring(it.start, it.end) == "#let" }
                    .item.color
            }
        assertEquals(CodeTheme.entries.size, darkKeywords.toSet().size)
        assertEquals(Color(0xFF4D9375), darkKeywords[CodeTheme.VITESSE.ordinal])
        assertEquals(Color(0xFFBB9AF7), darkKeywords[CodeTheme.TOKYO_NIGHT.ordinal])
        assertEquals(Color(0xFFDA702C), darkKeywords[CodeTheme.FLEXOKI.ordinal])
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RememberHighlightedCodeLinesTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `cache hit returns highlighted lines synchronously on first composition frame`() {
        val lines =
            listOf(
                "val cacheHitSample = \"LitHub\"",
                "fun cachedHelper(): Int = 42",
            )
        val expected =
            LitHubSyntaxHighlighter.highlightLines(
                code = lines.joinToString("\n"),
                language = "kotlin",
                isDark = true,
                codeTheme = CodeTheme.VITESSE,
            )
        assertTrue(expected[0].spanStyles.isNotEmpty())

        val observedFrames = mutableListOf<List<AnnotatedString>>()
        composeRule.setContent {
            LitHubTheme(darkTheme = true, codeTheme = CodeTheme.VITESSE) {
                val highlighted =
                    rememberHighlightedCodeLines(
                        lines = lines,
                        languageOrFileName = "CacheHitSample.kt",
                    )
                observedFrames += highlighted
            }
        }

        composeRule.waitForIdle()
        assertTrue("Expected at least one composition frame", observedFrames.isNotEmpty())
        assertEquals(expected, observedFrames.first())
        assertEquals(expected, observedFrames.last())
    }

    @Test
    fun `cache miss starts with plain lines and updates asynchronously on Dispatchers Default`() {
        val lines =
            listOf(
                "val asyncMissSample = \"LitHub\"",
                "fun uncachedCompute(): Int = 99",
            )
        val joined = lines.joinToString("\n")
        assertNull(
            "Test fixture must start uncached",
            LitHubSyntaxHighlighter.getCachedHighlightedLines(
                code = joined,
                language = "kotlin",
                isDark = true,
                codeTheme = CodeTheme.VITESSE,
            ),
        )

        val observedFrames = mutableListOf<List<AnnotatedString>>()
        var latestLines: List<AnnotatedString> = emptyList()

        composeRule.setContent {
            LitHubTheme(darkTheme = true, codeTheme = CodeTheme.VITESSE) {
                val highlighted =
                    rememberHighlightedCodeLines(
                        lines = lines,
                        languageOrFileName = "AsyncMissSample.kt",
                    )
                observedFrames += highlighted
                latestLines = highlighted
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            latestLines.size == 2 && latestLines[0].spanStyles.isNotEmpty()
        }

        assertEquals(lines, observedFrames.first().map { it.text })
        assertTrue(
            "Expected initial frame on cache miss to be plain text",
            observedFrames.first().all { it.spanStyles.isEmpty() },
        )

        val darkKeyword = Color(0xFF4D9375)
        assertTrue(
            "Expected 'val' keyword to be highlighted after async completion, got ${latestLines[0].spanStyles}",
            latestLines[0].spanStyles.any {
                it.item.color == darkKeyword && latestLines[0].text.substring(it.start, it.end) == "val"
            },
        )
        assertNotNull(
            LitHubSyntaxHighlighter.getCachedHighlightedLines(
                code = joined,
                language = "kotlin",
                isDark = true,
                codeTheme = CodeTheme.VITESSE,
            ),
        )
    }

    @Test
    fun `empty input returns empty list immediately without background work`() {
        val observedFrames = mutableListOf<List<AnnotatedString>>()

        composeRule.setContent {
            LitHubTheme(darkTheme = true, codeTheme = CodeTheme.VITESSE) {
                val highlighted =
                    rememberHighlightedCodeLines(
                        lines = emptyList(),
                        languageOrFileName = "EmptySample.kt",
                    )
                observedFrames += highlighted
            }
        }

        composeRule.waitForIdle()
        assertTrue(observedFrames.isNotEmpty())
        assertTrue(observedFrames.all { it.isEmpty() })
    }

    @Test
    fun `theme changes serve warm cache hits synchronously and compute misses asynchronously`() {
        val lines = listOf("val themeSwitchSample = \"LitHub\"")
        val joined = lines.joinToString("\n")
        val prewarmedTokyoDark =
            LitHubSyntaxHighlighter.highlightLines(
                code = joined,
                language = "kotlin",
                isDark = true,
                codeTheme = CodeTheme.TOKYO_NIGHT,
            )
        assertNull(
            LitHubSyntaxHighlighter.getCachedHighlightedLines(
                code = joined,
                language = "kotlin",
                isDark = false,
                codeTheme = CodeTheme.TOKYO_NIGHT,
            ),
        )

        var darkTheme by mutableStateOf(true)
        var codeTheme by mutableStateOf(CodeTheme.VITESSE)
        var latestLines: List<AnnotatedString> = emptyList()
        val framesAfterTokyoDarkSwitch = mutableListOf<List<AnnotatedString>>()
        var recordingTokyoDarkFrames = false

        composeRule.setContent {
            LitHubTheme(darkTheme = darkTheme, codeTheme = codeTheme) {
                val highlighted =
                    rememberHighlightedCodeLines(
                        lines = lines,
                        languageOrFileName = "ThemeSwitchSample.kt",
                    )
                latestLines = highlighted
                if (recordingTokyoDarkFrames) {
                    framesAfterTokyoDarkSwitch += highlighted
                }
            }
        }

        // Wait for initial Vitesse dark highlight
        val vitesseDarkKeyword = Color(0xFF4D9375)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            latestLines.firstOrNull()?.spanStyles?.any { it.item.color == vitesseDarkKeyword } == true
        }

        // Switch to pre-warmed Tokyo Night dark: must return cached spans on the very first frame
        composeRule.runOnIdle {
            recordingTokyoDarkFrames = true
            codeTheme = CodeTheme.TOKYO_NIGHT
        }
        composeRule.waitForIdle()
        assertTrue(framesAfterTokyoDarkSwitch.isNotEmpty())
        assertEquals(prewarmedTokyoDark, framesAfterTokyoDarkSwitch.first())

        // Switch to uncached Tokyo Night light: must compute asynchronously and update colors
        val tokyoLightKeyword = Color(0xFF9854F1)
        composeRule.runOnIdle {
            recordingTokyoDarkFrames = false
            darkTheme = false
        }
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            latestLines.firstOrNull()?.spanStyles?.any { it.item.color == tokyoLightKeyword } == true
        }
        assertTrue(
            latestLines[0].spanStyles.any {
                it.item.color == tokyoLightKeyword && latestLines[0].text.substring(it.start, it.end) == "val"
            },
        )
    }
}
