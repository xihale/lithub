package com.lithub.android.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubMarkdownParserTest {

    @Test
    fun `shields io badge row preserves linkUrl and groups consecutive badges`() {
        val md = """
            [![CI](https://img.shields.io/github/actions/workflow/status/foo/bar/ci.yml)](https://github.com/foo/bar/actions) [![License](https://img.shields.io/badge/license-MIT-blue.svg)](https://github.com/foo/bar/blob/main/LICENSE)
        """.trimIndent()

        val blocks = parseGitHubMarkdown(md)
        assertEquals(1, blocks.size)
        val badgeRow = blocks[0] as MarkdownBlock.BadgeRow
        assertEquals(2, badgeRow.badges.size)

        assertEquals("CI", badgeRow.badges[0].alt)
        assertEquals(
            "https://img.shields.io/github/actions/workflow/status/foo/bar/ci.yml",
            badgeRow.badges[0].imageUrl,
        )
        assertEquals("https://github.com/foo/bar/actions", badgeRow.badges[0].linkUrl)

        assertEquals("License", badgeRow.badges[1].alt)
        assertEquals("https://img.shields.io/badge/license-MIT-blue.svg", badgeRow.badges[1].imageUrl)
        assertEquals("https://github.com/foo/bar/blob/main/LICENSE", badgeRow.badges[1].linkUrl)
    }

    @Test
    fun `centered html p with linked badges produces centered BadgeRow`() {
        val md = """
            <p align="center">
              <a href="https://example.com/a"><img src="https://img.shields.io/badge/a-1-green" alt="A" /></a>
              <a href="https://example.com/b"><img src="https://img.shields.io/badge/b-2-blue" alt="B" /></a>
            </p>
        """.trimIndent()

        val blocks = parseGitHubMarkdown(md)
        assertEquals(1, blocks.size)
        val row = blocks[0] as MarkdownBlock.BadgeRow
        assertEquals(BlockAlignment.CENTER, row.alignment)
        assertEquals(2, row.badges.size)
        assertEquals("https://example.com/a", row.badges[0].linkUrl)
        assertEquals("https://example.com/b", row.badges[1].linkUrl)
    }

    @Test
    fun `html table parses headers rows and alignments into Table block`() {
        val md = """
            <table>
              <tr>
                <th align="left">Feature</th>
                <th align="center">Status</th>
                <th align="right">Score</th>
              </tr>
              <tr>
                <td><strong>Markdown</strong></td>
                <td>Ready</td>
                <td>95</td>
              </tr>
            </table>
        """.trimIndent()

        val blocks = parseGitHubMarkdown(md)
        assertEquals(1, blocks.size)
        val table = blocks[0] as MarkdownBlock.Table
        assertEquals(3, table.headers.size)
        assertEquals(
            listOf(TableColumnAlignment.LEFT, TableColumnAlignment.CENTER, TableColumnAlignment.RIGHT),
            table.alignments,
        )
        assertEquals(1, table.rows.size)
        assertTrue(table.rows[0][0].inlines.any { it is InlineNode.Strong })
        assertEquals("95", (table.rows[0][2].inlines.first() as InlineNode.Text).text)
    }

    @Test
    fun `details and summary parse into interactive Details block`() {
        val md = """
            <details>
              <summary>Click to expand <strong>logs</strong></summary>

              Inside details paragraph.

              ```kotlin
              val x = 1
              ```
            </details>
        """.trimIndent()

        val blocks = parseGitHubMarkdown(md)
        assertEquals(1, blocks.size)
        val details = blocks[0] as MarkdownBlock.Details
        assertFalse(details.initiallyOpen)
        assertTrue(details.summary.any { it is InlineNode.Strong })
        assertEquals(2, details.children.size)
        assertTrue(details.children[0] is MarkdownBlock.Paragraph)
        assertTrue(details.children[1] is MarkdownBlock.CodeBlock)
    }

    @Test
    fun `gh-dark-mode-only and gh-light-mode-only fragments set themeMode`() {
        val md = """
            ![Dark Logo](assets/logo-dark.svg#gh-dark-mode-only)

            ![Light Logo](assets/logo-light.svg#gh-light-mode-only)
        """.trimIndent()

        val blocks = parseGitHubMarkdown(
            rawMarkdown = md,
            baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
        )
        assertEquals(2, blocks.size)
        val darkImg = blocks[0] as MarkdownBlock.ImageBlock
        val lightImg = blocks[1] as MarkdownBlock.ImageBlock

        assertEquals(ImageThemeMode.DARK_ONLY, darkImg.themeMode)
        assertEquals("https://raw.githubusercontent.com/org/repo/main/assets/logo-dark.svg", darkImg.url)
        assertTrue(darkImg.themeMode.shouldRender(isDark = true))
        assertFalse(darkImg.themeMode.shouldRender(isDark = false))

        assertEquals(ImageThemeMode.LIGHT_ONLY, lightImg.themeMode)
        assertEquals("https://raw.githubusercontent.com/org/repo/main/assets/logo-light.svg", lightImg.url)
        assertTrue(lightImg.themeMode.shouldRender(isDark = false))
        assertFalse(lightImg.themeMode.shouldRender(isDark = true))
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

        val blocks = parseGitHubMarkdown(
            rawMarkdown = md,
            baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
        )
        assertEquals(1, blocks.size)
        val img = blocks[0] as MarkdownBlock.ImageBlock
        assertEquals("Banner", img.alt)
        assertEquals("https://raw.githubusercontent.com/org/repo/main/dark.png", img.darkUrl)
        assertEquals("https://raw.githubusercontent.com/org/repo/main/light.png", img.lightUrl)
        assertEquals("https://raw.githubusercontent.com/org/repo/main/fallback.png", img.url)
    }

    @Test
    fun `four backtick fence preserves inner triple backticks and html comments`() {
        val md = """
            ````markdown
            <!-- keep comment inside code -->
            ```kotlin
            fun demo() = Unit
            ```
            ````
        """.trimIndent()

        val blocks = parseGitHubMarkdown(md)
        assertEquals(1, blocks.size)
        val code = blocks[0] as MarkdownBlock.CodeBlock
        assertEquals("markdown", code.language)
        assertTrue(code.code.contains("<!-- keep comment inside code -->"))
        assertTrue(code.code.contains("```kotlin"))
        assertTrue(code.code.contains("fun demo() = Unit"))
    }

    @Test
    fun `nested bold and code inside link plus reference link and balanced parens`() {
        val md = """
            See [**bold `code`**](https://en.wikipedia.org/wiki/Foo_(bar)) and [ref link][docs].

            [docs]: docs/GUIDE.md
        """.trimIndent()

        val blocks = parseGitHubMarkdown(
            rawMarkdown = md,
            baseRawImageUrl = "https://raw.githubusercontent.com/octocat/hello/main/",
        )
        assertEquals(1, blocks.size)
        val para = blocks[0] as MarkdownBlock.Paragraph
        val links = para.inlines.filterIsInstance<InlineNode.Link>()
        assertEquals(2, links.size)

        val firstLink = links[0]
        assertEquals("https://en.wikipedia.org/wiki/Foo_(bar)", firstLink.url)
        val strong = firstLink.children.first() as InlineNode.Strong
        assertTrue(strong.children.any { it is InlineNode.Code && it.code == "code" })

        val secondLink = links[1]
        assertEquals("https://github.com/octocat/hello/blob/main/docs/GUIDE.md", secondLink.url)
    }

    @Test
    fun `github alerts parse into Alert block with semantic type`() {
        val md = """
            > [!NOTE]
            > Useful information that users should know.

            > [!WARNING]
            > Urgent info that needs immediate attention.
        """.trimIndent()

        val blocks = parseGitHubMarkdown(md)
        assertEquals(2, blocks.size)

        val note = blocks[0] as MarkdownBlock.Alert
        assertEquals(GitHubAlertType.NOTE, note.type)
        assertEquals(1, note.children.size)
        val noteText = ((note.children[0] as MarkdownBlock.Paragraph).inlines.first() as InlineNode.Text).text
        assertTrue(noteText.contains("Useful information"))

        val warning = blocks[1] as MarkdownBlock.Alert
        assertEquals(GitHubAlertType.WARNING, warning.type)
        assertEquals(1, warning.children.size)
    }

    @Test
    fun `relative image resolves to raw url while relative link resolves to derived web url`() {
        val md = """
            ![Screenshot](./docs/screen.png)

            Read [Contributing](CONTRIBUTING.md).
        """.trimIndent()

        val blocks = parseGitHubMarkdown(
            rawMarkdown = md,
            baseRawImageUrl = "https://raw.githubusercontent.com/owner/repo/main/",
        )
        assertEquals(2, blocks.size)

        val img = blocks[0] as MarkdownBlock.ImageBlock
        assertEquals("https://raw.githubusercontent.com/owner/repo/main/docs/screen.png", img.url)

        val para = blocks[1] as MarkdownBlock.Paragraph
        val link = para.inlines.filterIsInstance<InlineNode.Link>().first()
        assertEquals("https://github.com/owner/repo/blob/main/CONTRIBUTING.md", link.url)
    }

    @Test
    fun `html entities kbd and stripped comments work properly`() {
        val md = """
            <!-- hidden comment -->
            Press <kbd>Ctrl</kbd> + <kbd>C</kbd>: it&#x27;s fast &rarr; done &#128640;
        """.trimIndent()

        val blocks = parseGitHubMarkdown(md)
        assertEquals(1, blocks.size)
        val para = blocks[0] as MarkdownBlock.Paragraph
        val kbds = para.inlines.filterIsInstance<InlineNode.Kbd>()
        assertEquals(listOf("Ctrl", "C"), kbds.map { it.text })

        val fullText = para.inlines.filterIsInstance<InlineNode.Text>().joinToString("") { it.text }
        assertFalse(fullText.contains("hidden comment"))
        assertTrue(fullText.contains("it's fast → done 🚀"))
    }

    @Test
    fun `gfm table parses column alignments and task lists parse checked states`() {
        val md = """
            | Left | Center | Right |
            | :--- | :---: | ---: |
            | a | b | c |

            - [x] Done item
            - [ ] Pending item
        """.trimIndent()

        val blocks = parseGitHubMarkdown(md)
        assertEquals(2, blocks.size)

        val table = blocks[0] as MarkdownBlock.Table
        assertEquals(
            listOf(TableColumnAlignment.LEFT, TableColumnAlignment.CENTER, TableColumnAlignment.RIGHT),
            table.alignments,
        )

        val tasks = blocks[1] as MarkdownBlock.TaskList
        assertEquals(2, tasks.items.size)
        assertEquals(true, tasks.items[0].checked)
        assertEquals(false, tasks.items[1].checked)
    }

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
}
