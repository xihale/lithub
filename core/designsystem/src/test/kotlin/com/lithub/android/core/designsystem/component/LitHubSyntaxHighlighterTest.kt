package com.lithub.android.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import dev.snipme.highlights.model.SyntaxLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
    }

    @Test
    fun `multi-line block comments carry italic comment styling across lines`() {
        val code = """
            /*
             * Multi-line comment middle line
             */
            val after = 42
        """.trimIndent()

        val lines = LitHubSyntaxHighlighter.highlightLines(code, "kotlin", isDark = true)
        assertEquals(4, lines.size)

        val darkCommentColor = Color(0xFF8B949E)
        // Middle line of block comment must be styled as italic comment
        val middleLineSpans = lines[1].spanStyles
        assertTrue(
            "Expected middle line of block comment to carry comment color $darkCommentColor, got $middleLineSpans",
            middleLineSpans.any { it.item.color == darkCommentColor && it.item.fontStyle == FontStyle.Italic },
        )

        // Line after closing */ must highlight `val` as keyword, not comment
        val darkKeywordColor = Color(0xFFFF7B72)
        val afterSpans = lines[3].spanStyles
        assertTrue(
            "Expected 'val' after block comment to be highlighted as keyword, got $afterSpans",
            afterSpans.any { it.item.color == darkKeywordColor },
        )
    }

    @Test
    fun `kotlin code highlights annotations keywords strings and numbers`() {
        val code = """
            @Composable
            fun Greeting(name: String) {
                val count = 123
                val message = "Hello, world"
            }
        """.trimIndent()

        val lines = LitHubSyntaxHighlighter.highlightLines(code, "kotlin", isDark = true)
        assertEquals(5, lines.size)

        val darkKeyword = Color(0xFFFF7B72)
        val darkString = Color(0xFFA5D6FF)
        val darkLiteral = Color(0xFF79C0FF)
        val darkAnnotation = Color(0xFF7EE787)

        // @Composable annotation
        assertTrue(
            "Expected @Composable to be styled, got ${lines[0].spanStyles}",
            lines[0].spanStyles.any { it.item.color == darkAnnotation || it.item.color == darkKeyword },
        )
        // fun keyword
        assertTrue(
            "Expected 'fun' keyword span, got ${lines[1].spanStyles}",
            lines[1].spanStyles.any { it.item.color == darkKeyword && lines[1].text.substring(it.start, it.end).contains("fun") },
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
        val code = """
            // Rust sample
            pub fn main() {
                let mut total = 10;
                println!("total = {}", total);
            }
        """.trimIndent()

        val lines = LitHubSyntaxHighlighter.highlightLines(code, "rust", isDark = true)
        assertEquals(5, lines.size)
        assertTrue(lines[0].spanStyles.any { it.item.color == Color(0xFF8B949E) })
        assertTrue(lines[1].spanStyles.any { it.item.color == Color(0xFFFF7B72) })
        assertTrue(lines[2].spanStyles.any { it.item.color == Color(0xFFFF7B72) })
        assertTrue(lines[3].spanStyles.any { it.item.color == Color(0xFFA5D6FF) })
    }

    @Test
    fun `dark and light themes produce distinct Primer colors`() {
        val sample = """val title = "LitHub" // comment"""
        val dark = LitHubSyntaxHighlighter.highlightLine(sample, "kotlin", isDark = true)
        val light = LitHubSyntaxHighlighter.highlightLine(sample, "kotlin", isDark = false)

        val darkKeyword = dark.spanStyles.first { sample.substring(it.start, it.end) == "val" }.item.color
        val lightKeyword = light.spanStyles.first { sample.substring(it.start, it.end) == "val" }.item.color

        assertEquals(Color(0xFFFF7B72), darkKeyword)
        assertEquals(Color(0xFFCF222E), lightKeyword)
        assertNotEquals(darkKeyword, lightKeyword)

        val darkString = dark.spanStyles.first { it.item.color == Color(0xFFA5D6FF) }.item.color
        val lightString = light.spanStyles.first { it.item.color == Color(0xFF0A3069) }.item.color
        assertNotEquals(darkString, lightString)
    }

    @Test
    fun `highlightCode joins lines identically to highlightLines`() {
        val code = "fun a() = 1\nfun b() = 2"
        val combined: AnnotatedString = LitHubSyntaxHighlighter.highlightCode(code, "kotlin", isDark = false)
        assertEquals(code, combined.text)
        assertTrue(combined.spanStyles.isNotEmpty())
    }
}
