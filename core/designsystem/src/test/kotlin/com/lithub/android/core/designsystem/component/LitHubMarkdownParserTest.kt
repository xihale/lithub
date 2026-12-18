package com.lithub.android.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubMarkdownParserTest {

    @Test
    fun `deriveBaseWebUrl converts raw github url to blob url`() {
        assertEquals(
            "https://github.com/google/lithub/blob/main/",
            deriveBaseWebUrl("https://raw.githubusercontent.com/google/lithub/main/"),
        )
        assertEquals(
            "https://github.com/google/lithub/blob/develop/docs/",
            deriveBaseWebUrl("https://raw.githubusercontent.com/google/lithub/develop/docs"),
        )
        assertNotNull(deriveBaseWebUrl("https://raw.githubusercontent.com/a/b/c"))
    }

    @Test
    fun `relative image resolves to raw url while relative link resolves to derived web url`() {
        val md = """
            ![Screenshot](./docs/screen.png)

            Read [Contributing](CONTRIBUTING.md).
        """.trimIndent()

        val sections = preprocessGitHubMarkdownSections(
            rawMarkdown = md,
            baseRawImageUrl = "https://raw.githubusercontent.com/owner/repo/main/",
        )
        assertEquals(1, sections.size)
        val content = (sections[0] as MarkdownSection.Content).markdown
        assertTrue(content.contains("![Screenshot](https://raw.githubusercontent.com/owner/repo/main/docs/screen.png)"))
        assertTrue(content.contains("[Contributing](https://github.com/owner/repo/blob/main/CONTRIBUTING.md)"))
    }

    @Test
    fun `gh-dark-mode-only and gh-light-mode-only images filter by theme`() {
        val md = """
            ![Dark Logo](assets/logo-dark.svg#gh-dark-mode-only)

            ![Light Logo](assets/logo-light.svg#gh-light-mode-only)
        """.trimIndent()

        val darkContent = (preprocessGitHubMarkdownSections(
            rawMarkdown = md,
            baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
            isDark = true,
        ).single() as MarkdownSection.Content).markdown
        assertTrue(darkContent.contains("https://raw.githubusercontent.com/org/repo/main/assets/logo-dark.svg"))
        assertFalse(darkContent.contains("logo-light.svg"))

        val lightContent = (preprocessGitHubMarkdownSections(
            rawMarkdown = md,
            baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
            isDark = false,
        ).single() as MarkdownSection.Content).markdown
        assertTrue(lightContent.contains("https://raw.githubusercontent.com/org/repo/main/assets/logo-light.svg"))
        assertFalse(lightContent.contains("logo-dark.svg"))
    }

    @Test
    fun `picture element respects prefers-color-scheme sources`() {
        val md = """
            <picture>
              <source media="(prefers-color-scheme: dark)" srcset="dark.png">
              <source media="(prefers-color-scheme: light)" srcset="light.png">
              <img alt="Banner" src="fallback.png">
            </picture>
        """.trimIndent()

        val darkContent = (preprocessGitHubMarkdownSections(
            rawMarkdown = md,
            baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
            isDark = true,
        ).single() as MarkdownSection.Content).markdown
        assertEquals("![Banner](https://raw.githubusercontent.com/org/repo/main/dark.png)", darkContent)

        val lightContent = (preprocessGitHubMarkdownSections(
            rawMarkdown = md,
            baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
            isDark = false,
        ).single() as MarkdownSection.Content).markdown
        assertEquals("![Banner](https://raw.githubusercontent.com/org/repo/main/light.png)", lightContent)
    }

    @Test
    fun `details and summary split into collapsible Details section`() {
        val md = """
            Intro text.

            <details open>
              <summary>Click to expand <strong>logs</strong></summary>

              Inside details paragraph.
            </details>
        """.trimIndent()

        val sections = preprocessGitHubMarkdownSections(md)
        assertEquals(2, sections.size)
        assertTrue(sections[0] is MarkdownSection.Content)
        val details = sections[1] as MarkdownSection.Details
        assertTrue(details.initiallyOpen)
        assertEquals("Click to expand logs", details.summary)
        assertEquals("Inside details paragraph.", details.body)
    }

    @Test
    fun `html comments are stripped outside fenced code blocks but preserved inside`() {
        val md = """
            <!-- hidden comment -->
            Visible text

            ```markdown
            <!-- keep comment inside code -->
            ```
        """.trimIndent()

        val content = (preprocessGitHubMarkdownSections(md).single() as MarkdownSection.Content).markdown
        assertFalse(content.contains("hidden comment"))
        assertTrue(content.contains("Visible text"))
        assertTrue(content.contains("<!-- keep comment inside code -->"))
    }

    @Test
    fun `user mentions convert to lithub-user links outside code fences`() {
        val md = "Thanks @octocat for the fix!\n\n```kotlin\n// @ignored\n```"
        val content = (preprocessGitHubMarkdownSections(md).single() as MarkdownSection.Content).markdown
        assertTrue(content.contains("[@octocat](lithub-user://octocat)"))
        assertTrue(content.contains("// @ignored"))
        assertFalse(content.contains("lithub-user://ignored"))
    }

    @Test
    fun `details tag inside fenced code block is preserved as content`() {
        val md = """
            Example:

            ```html
            <details>
              <summary>Title</summary>
              Hidden body
            </details>
            ```
        """.trimIndent()

        val sections = preprocessGitHubMarkdownSections(md)
        assertEquals(1, sections.size)
        val content = (sections.single() as MarkdownSection.Content).markdown
        assertTrue(content.contains("<details>"))
        assertTrue(content.contains("Hidden body"))
    }
}
