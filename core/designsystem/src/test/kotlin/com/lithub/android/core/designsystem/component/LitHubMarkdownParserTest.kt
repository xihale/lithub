package com.lithub.android.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.UriHandler
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.CancellationToken
import org.intellij.markdown.parser.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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
        val md =
            """
            ![Screenshot](./docs/screen.png)

            Read [Contributing](CONTRIBUTING.md).
            """.trimIndent()

        val sections =
            preprocessGitHubMarkdownSections(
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
        val md =
            """
            ![Dark Logo](assets/logo-dark.svg#gh-dark-mode-only)

            ![Light Logo](assets/logo-light.svg#gh-light-mode-only)
            """.trimIndent()

        val darkContent =
            (
                preprocessGitHubMarkdownSections(
                    rawMarkdown = md,
                    baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
                    isDark = true,
                ).single() as MarkdownSection.Content
            ).markdown
        assertTrue(darkContent.contains("https://raw.githubusercontent.com/org/repo/main/assets/logo-dark.svg"))
        assertFalse(darkContent.contains("logo-light.svg"))

        val lightContent =
            (
                preprocessGitHubMarkdownSections(
                    rawMarkdown = md,
                    baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
                    isDark = false,
                ).single() as MarkdownSection.Content
            ).markdown
        assertTrue(lightContent.contains("https://raw.githubusercontent.com/org/repo/main/assets/logo-light.svg"))
        assertFalse(lightContent.contains("logo-dark.svg"))
    }

    @Test
    fun `picture element respects prefers-color-scheme sources`() {
        val md =
            """
            <picture>
              <source media="(prefers-color-scheme: dark)" srcset="dark.png">
              <source media="(prefers-color-scheme: light)" srcset="light.png">
              <img alt="Banner" src="fallback.png">
            </picture>
            """.trimIndent()

        val darkContent =
            (
                preprocessGitHubMarkdownSections(
                    rawMarkdown = md,
                    baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
                    isDark = true,
                ).single() as MarkdownSection.Content
            ).markdown
        assertEquals("![Banner](https://raw.githubusercontent.com/org/repo/main/dark.png)", darkContent)

        val lightContent =
            (
                preprocessGitHubMarkdownSections(
                    rawMarkdown = md,
                    baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
                    isDark = false,
                ).single() as MarkdownSection.Content
            ).markdown
        assertEquals("![Banner](https://raw.githubusercontent.com/org/repo/main/light.png)", lightContent)
    }

    @Test
    fun `details and summary split into collapsible Details section`() {
        val md =
            """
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
        val md =
            """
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
        val md =
            """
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

    @Test
    fun `details summary extracts markdown image icons and strips raw url`() {
        val iconUrl = "https://storage.googleapis.com/coderabbit_public_assets/review-comment-icons-v1/info.svg"
        val md =
            """
            <details>
            <summary>![]($iconUrl) **Recent review info**</summary>

            - **Source mode**: Auto
            </details>
            """.trimIndent()

        val details = preprocessGitHubMarkdownSections(md).single() as MarkdownSection.Details
        assertEquals("Recent review info", details.summary)
        assertEquals(listOf(iconUrl), details.summaryIcons)
        assertFalse(details.summary.contains("http"))
        assertFalse(details.summary.contains("![]"))
    }

    @Test
    fun `details summary extracts html img icons and strips residual markup`() {
        val iconUrl =
            "https://storage.googleapis.com/coderabbit_public_assets/review-comment-icons-v1/" +
                "git-commit-horizontal-dark.svg"
        val parsed =
            parseDetailsSummary(
                """<img src="$iconUrl" alt="commit" width="16" height="16" /> <b>Commits</b>""",
            )
        assertEquals("Commits", parsed.text)
        assertEquals(listOf(iconUrl), parsed.iconUrls)

        val md =
            """
            <details>
            <summary><img src="$iconUrl" width="16" /> Commits</summary>

            - `abc1234` Fix bug
            </details>
            """.trimIndent()
        val details = preprocessGitHubMarkdownSections(md).single() as MarkdownSection.Details
        assertEquals("Commits", details.summary)
        assertEquals(listOf(iconUrl), details.summaryIcons)
    }

    @Test
    fun `details body strips blockquote wrappers html comments br tags and leading gaps`() {
        val md =
            """
            <details>
            <summary>Recent review info</summary>
            <!-- coderabbit internal metadata -->

            <blockquote>
            <br/>

            - **Source mode**: Auto
            - **Repository**: Unavailable

            </blockquote>
            </details>
            """.trimIndent()

        val details = preprocessGitHubMarkdownSections(md).single() as MarkdownSection.Details
        assertEquals(
            "- **Source mode**: Auto\n- **Repository**: Unavailable",
            details.body,
        )
    }

    @Test
    fun `cleanDetailsBody preserves html tags inside fenced code blocks`() {
        val raw =
            """
            <blockquote>

            ```html
            <blockquote>keep me</blockquote>
            <!-- keep comment -->
            ```

            </blockquote>
            """.trimIndent()

        val cleaned = cleanDetailsBody(raw)
        assertTrue(cleaned.startsWith("```html"))
        assertTrue(cleaned.contains("<blockquote>keep me</blockquote>"))
        assertTrue(cleaned.contains("<!-- keep comment -->"))
    }

    @Test
    fun `isMarkdownCheckboxChecked distinguishes checked and unchecked gfm task tokens`() {
        assertTrue(isMarkdownCheckboxChecked("[x] "))
        assertTrue(isMarkdownCheckboxChecked("[X] "))
        assertTrue(isMarkdownCheckboxChecked("[x]"))
        assertFalse(isMarkdownCheckboxChecked("[ ] "))
        assertFalse(isMarkdownCheckboxChecked("[ ]"))
        assertFalse(isMarkdownCheckboxChecked(""))
    }

    @Test
    fun `nested details wrapped in h6 dl dd br parse cleanly with theme icons and no leading gap`() {
        val iconBase = "https://storage.googleapis.com/coderabbit_public_assets/review-comment-icons-v1"
        val infoImg = """<img src="$iconBase/info.svg" width="12" height="12" align="absmiddle" alt="">"""
        val cogDark = """<source media="(prefers-color-scheme: dark)" srcset="$iconBase/cog-dark.svg">"""
        val cogImg = """<img src="$iconBase/cog.svg" width="16" height="16" align="absmiddle" alt="">"""
        val commitDark =
            """<source media="(prefers-color-scheme: dark)" srcset="$iconBase/git-commit-horizontal-dark.svg">"""
        val commitImg =
            """<img src="$iconBase/git-commit-horizontal.svg" width="16" height="16" align="absmiddle" alt="">"""
        val md =
            """
            <h6>
            <details>
            <summary><strong><picture>$infoImg</picture> Recent review info</strong></summary>
            <dl>
            <dd>
            <br>

            <!-- review_info_content -->
            <details>
            <summary><strong><picture>$cogDark$cogImg</picture> Run configuration</strong></summary>
            <dl>
            <dd>
            <br>

            - **Source mode**: Auto
            - **Repository**: Unavailable

            </dd>
            </dl>
            </details>

            <details>
            <summary><strong><picture>$commitDark$commitImg</picture> Commits</strong></summary>
            <dl>
            <dd>
            <br>

            Reviewing files that changed.

            </dd>
            </dl>
            </details>

            **Included review availability:** 7 remain.

            </dd>
            </dl>
            </details>
            </h6>
            """.trimIndent()

        val darkSections = preprocessGitHubMarkdownSections(md, isDark = true)
        assertEquals(1, darkSections.size)
        val outer = darkSections.single() as MarkdownSection.Details
        assertEquals("Recent review info", outer.summary)
        assertEquals(
            listOf("https://storage.googleapis.com/coderabbit_public_assets/review-comment-icons-v1/info.svg"),
            outer.summaryIcons,
        )
        assertEquals(3, outer.bodySections.size)

        val runConfig = outer.bodySections[0] as MarkdownSection.Details
        assertEquals("Run configuration", runConfig.summary)
        assertEquals(
            listOf("https://storage.googleapis.com/coderabbit_public_assets/review-comment-icons-v1/cog-dark.svg"),
            runConfig.summaryIcons,
        )
        assertEquals("- **Source mode**: Auto\n- **Repository**: Unavailable", runConfig.body)

        val commits = outer.bodySections[1] as MarkdownSection.Details
        assertEquals("Commits", commits.summary)
        assertEquals(
            listOf(
                "https://storage.googleapis.com/coderabbit_public_assets/review-comment-icons-v1/" +
                    "git-commit-horizontal-dark.svg",
            ),
            commits.summaryIcons,
        )
        assertEquals("Reviewing files that changed.", commits.body)

        val trailing = outer.bodySections[2] as MarkdownSection.Content
        assertEquals("**Included review availability:** 7 remain.", trailing.markdown)

        val lightOuter = preprocessGitHubMarkdownSections(md, isDark = false).single() as MarkdownSection.Details
        val lightRunConfig = lightOuter.bodySections[0] as MarkdownSection.Details
        assertEquals(
            listOf("https://storage.googleapis.com/coderabbit_public_assets/review-comment-icons-v1/cog.svg"),
            lightRunConfig.summaryIcons,
        )
    }

    @Test
    fun `details open attribute honors true open and ignores data-open`() {
        val md =
            """
            <details open>
            <summary>Opened</summary>
            Visible by default
            </details>

            <details data-open="true" class="is-open">
            <summary>Closed</summary>
            Hidden by default
            </details>
            """.trimIndent()

        val sections = preprocessGitHubMarkdownSections(md)
        assertEquals(2, sections.size)
        val first = sections[0] as MarkdownSection.Details
        val second = sections[1] as MarkdownSection.Details
        assertTrue(first.initiallyOpen)
        assertFalse(second.initiallyOpen)
    }

    @Test
    fun `inline and layout html tags convert cleanly without breaking code fences or inline code`() {
        val inlineHtmlLine =
            """<p align="center">Press <kbd>Ctrl</kbd>+<kbd>K</kbd> &mdash; """ +
                """<del>old</del> <s>legacy</s> H<sub>2</sub>O x<sup>2</sup></p>"""
        val md =
            """
            <div align="center">
              <h1>LitHub</h1>
              $inlineHtmlLine
            </div>
            <hr />
            Inline code preserves `<kbd>Enter</kbd>` and `&nbsp;` and `@ignored`.

            ```html
            <div align="center"><kbd>Esc</kbd> &mdash; <hr/></div>
            ```
            """.trimIndent()

        val content = (preprocessGitHubMarkdownSections(md).single() as MarkdownSection.Content).markdown
        assertTrue(content.contains("# LitHub"))
        assertTrue(content.contains("`Ctrl`+`K`"))
        assertTrue(content.contains("\u2014"))
        assertTrue(content.contains("~~old~~"))
        assertTrue(content.contains("~~legacy~~"))
        assertTrue(content.contains("H2O"))
        assertTrue(content.contains("x2"))
        assertTrue(content.contains("---"))
        assertTrue(content.contains("`<kbd>Enter</kbd>`"))
        assertTrue(content.contains("`&nbsp;`"))
        assertTrue(content.contains("`@ignored`"))
        assertTrue(content.contains("<div align=\"center\"><kbd>Esc</kbd> &mdash; <hr/></div>"))
        assertFalse(content.substringBefore("```html").contains("<div"))
        assertFalse(content.substringBefore("```html").contains("<p align"))
        assertFalse(content.substringBefore("```html").contains("<sub"))
        assertFalse(content.substringBefore("```html").contains("<sup"))
        assertFalse(content.substringBefore("```html").contains("<hr"))
    }

    @Test
    fun `clickable shields badges and html anchors convert to markdown links without leaking tags`() {
        val md =
            """
            <a id="top"></a>
            <p align="center">
              <a href="https://github.com/org/repo/actions">
                <img src="https://img.shields.io/badge/build-passing-brightgreen.svg" alt="Build" />
              </a>
              <a href="docs/guide.md">Read <code>guide</code></a>
              <a href="https://example.com"><img src="dark-badge.svg#gh-dark-mode-only" alt="DarkOnly" /></a>
            </p>
            """.trimIndent()

        val lightContent =
            (
                preprocessGitHubMarkdownSections(
                    rawMarkdown = md,
                    baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
                    isDark = false,
                ).single() as MarkdownSection.Content
            ).markdown

        assertTrue(
            lightContent.contains(
                "[![Build](https://img.shields.io/badge/build-passing-brightgreen.svg)](https://github.com/org/" +
                    "repo/actions)",
            ),
        )
        assertTrue(lightContent.contains("[Read `guide`](https://github.com/org/repo/blob/main/docs/guide.md)"))
        assertFalse(lightContent.contains("DarkOnly"))
        assertFalse(lightContent.contains("<a "))
        assertFalse(lightContent.contains("</a>"))
        assertFalse(lightContent.contains("<img"))
    }

    @Test
    fun `html entities decode in prose including numeric and typographic entities`() {
        val md = "A&nbsp;B &ndash; C &mdash; D&#39;s &#x2713; &lt;tag&gt;"
        val content = (preprocessGitHubMarkdownSections(md).single() as MarkdownSection.Content).markdown
        assertEquals("A B \u2013 C \u2014 D's \u2713 <tag>", content)
    }

    @Test
    fun `picture source media tolerates whitespace around prefers-color-scheme colon`() {
        val md =
            """
            <picture>
              <source media="(prefers-color-scheme:dark)" srcset="dark.svg">
              <source media="(prefers-color-scheme : light)" srcset="light.svg">
              <img alt="Logo" src="fallback.svg">
            </picture>
            """.trimIndent()

        val darkContent =
            (preprocessGitHubMarkdownSections(md, isDark = true).single() as MarkdownSection.Content).markdown
        val lightContent =
            (preprocessGitHubMarkdownSections(md, isDark = false).single() as MarkdownSection.Content).markdown
        assertEquals("![Logo](dark.svg)", darkContent)
        assertEquals("![Logo](light.svg)", lightContent)
    }

    @Test
    fun `github alerts parse into Alert sections while preserving alerts inside code fences`() {
        val md =
            """
            Intro paragraph.

            > [!NOTE]
            > Useful information for readers.
            > Second line with `code`.

            > [!WARNING]
            > Watch out for breaking changes.

            ```markdown
            > [!CAUTION]
            > Keep literal inside fence.
            ```
            """.trimIndent()

        val sections = preprocessGitHubMarkdownSections(md)
        assertEquals(4, sections.size)
        assertEquals("Intro paragraph.", (sections[0] as MarkdownSection.Content).markdown)

        val note = sections[1] as MarkdownSection.Alert
        assertEquals(GitHubAlertType.NOTE, note.type)
        assertEquals("Useful information for readers.\nSecond line with `code`.", note.body)

        val warning = sections[2] as MarkdownSection.Alert
        assertEquals(GitHubAlertType.WARNING, warning.type)
        assertEquals("Watch out for breaking changes.", warning.body)

        val fenced = sections[3] as MarkdownSection.Content
        assertTrue(fenced.markdown.contains("> [!CAUTION]"))
    }

    @Test
    fun `simple html table converts to gfm pipe table and inline br stays on row`() {
        val md =
            """
            <table>
              <thead>
                <tr><th>Package</th><th>Version</th></tr>
              </thead>
              <tbody>
                <tr><td><code>coil3</code></td><td><a href="https://coil-kt.github.io">3.2.0</a><br/>latest</td></tr>
              </tbody>
            </table>
            """.trimIndent()

        val content = (preprocessGitHubMarkdownSections(md).single() as MarkdownSection.Content).markdown
        assertTrue(content.contains("| Package | Version |"))
        assertTrue(content.contains("| --- | --- |"))
        assertTrue(content.contains("| `coil3` | [3.2.0](https://coil-kt.github.io) latest |"))
        assertFalse(content.contains("<table"))
        assertFalse(content.contains("<tr"))
        assertFalse(content.contains("<td"))
    }

    @Test
    fun `summary preserves inline markdown formatting and dark svg contrast helper detects monochrome svgs`() {
        val md =
            """
            <details>
            <summary>Fix <code>LitHubMarkdown</code> **crash** in <a href="docs/md.md">parser</a></summary>

            Body content.
            </details>
            """.trimIndent()

        val details =
            preprocessGitHubMarkdownSections(
                rawMarkdown = md,
                baseRawImageUrl = "https://raw.githubusercontent.com/org/repo/main/",
            ).single() as MarkdownSection.Details

        assertEquals("Fix LitHubMarkdown crash in parser", details.summary)
        assertEquals(
            "Fix `LitHubMarkdown` **crash** in [parser](https://github.com/org/repo/blob/main/docs/md.md)",
            details.summaryMarkdown,
        )
    }

    @Test
    fun `coderabbit warning alert parses multiline and single-line forms without leaking tag or duplicate emoji`() {
        val md =
            """
            <!-- autopilot:start -->
            - [ ] <!-- {"checkboxId":"1"} --> <strong>Autofix</strong> · Keep fixing
            <!-- autopilot:end -->
            > [!WARNING]
            > ⚠️ This pull request has been flagged as potential spam.
            <!-- tips_start -->

            > [!WARNING] ⚠️ Single-line warning with leading emoji.

            > [!TIP] Single-line tip without emoji.
            """.trimIndent()

        val sections = preprocessGitHubMarkdownSections(md)
        val alerts = sections.filterIsInstance<MarkdownSection.Alert>()
        assertEquals(3, alerts.size)

        assertEquals(GitHubAlertType.WARNING, alerts[0].type)
        assertEquals("This pull request has been flagged as potential spam.", alerts[0].body)
        assertFalse(alerts[0].body.contains("[!WARNING]"))

        assertEquals(GitHubAlertType.WARNING, alerts[1].type)
        assertEquals("Single-line warning with leading emoji.", alerts[1].body)

        assertEquals(GitHubAlertType.TIP, alerts[2].type)
        assertEquals("Single-line tip without emoji.", alerts[2].body)
    }

    @Test
    fun `gfm table cell and alignment parsers extract images, badges, and clean plain text`() {
        val statusCell =
            parseTableCell(
                " ![Passed](https://storage.googleapis.com/coderabbit_public_assets/pre-merge-checks-passed.svg) ",
            )
        assertEquals("", statusCell.textMarkdown)
        assertEquals("", statusCell.plainText)
        assertEquals(1, statusCell.images.size)
        assertEquals("Passed", statusCell.images[0].alt)
        assertEquals(
            "https://storage.googleapis.com/coderabbit_public_assets/pre-merge-checks-passed.svg",
            statusCell.images[0].url,
        )
        assertEquals(null, statusCell.images[0].linkUrl)

        val badgeAndText =
            parseTableCell(
                "[![Build](https://img.shields.io/badge/build-passing-green.svg)](https://example.com) **Linked** " +
                    "`check` a\\|b",
            )
        assertEquals(1, badgeAndText.images.size)
        assertEquals("https://example.com", badgeAndText.images[0].linkUrl)
        assertEquals("**Linked** `check` a|b", badgeAndText.textMarkdown)
        assertEquals("Linked check a|b", badgeAndText.plainText)

        val alignments = parseTableAlignments("| :------- | :------: | -------: | --- |")
        assertEquals(
            listOf(
                MarkdownTableAlignment.START,
                MarkdownTableAlignment.CENTER,
                MarkdownTableAlignment.END,
                MarkdownTableAlignment.START,
            ),
            alignments,
        )
    }

    @Test
    fun `classifyTableCellImage distinguishes icons, badges, and standalone screenshots`() {
        assertEquals(
            TableCellImageKind.BADGE,
            classifyTableCellImage(
                ParsedTableImage("Build", "https://img.shields.io/badge/build-passing-green.svg"),
                cellHasText = false,
            ),
        )
        assertEquals(
            TableCellImageKind.BADGE,
            classifyTableCellImage(
                ParsedTableImage("Release", "https://badgen.net/github/release/owner/repo"),
                cellHasText = false,
            ),
        )
        assertEquals(
            TableCellImageKind.ICON,
            classifyTableCellImage(
                ParsedTableImage(
                    "Passed",
                    "https://storage.googleapis.com/coderabbit_public_assets/pre-merge-checks-passed.svg",
                ),
                cellHasText = false,
            ),
        )
        assertEquals(
            TableCellImageKind.ICON,
            classifyTableCellImage(
                ParsedTableImage("Icon", "https://raw.githubusercontent.com/org/repo/main/docs/icon.png"),
                cellHasText = true,
            ),
        )
        assertEquals(
            TableCellImageKind.SCREENSHOT,
            classifyTableCellImage(
                ParsedTableImage("Home", "https://raw.githubusercontent.com/xihale/goke/main/docs/home.png"),
                cellHasText = false,
            ),
        )
        assertEquals(
            TableCellImageKind.SCREENSHOT,
            classifyTableCellImage(
                ParsedTableImage("Preview", "https://example.com/preview.webp?raw=true"),
                cellHasText = false,
            ),
        )
        assertEquals(
            TableCellImageKind.SCREENSHOT,
            classifyTableCellImage(
                ParsedTableImage("Attachment", "https://github.com/user-attachments/assets/12345678-abcd"),
                cellHasText = false,
            ),
        )
    }

    @Test
    fun `buildSummaryAnnotatedString wraps inline code with hair spaces`() {
        val annotated =
            buildSummaryAnnotatedString(
                summaryMarkdown = "`student_id`",
                linkColor = Color.Blue,
                codeBackground = Color.Gray,
            )
        assertEquals("\u200Astudent_id\u200A", annotated.text)
        assertFalse(annotated.text.contains(' '))
        assertTrue(annotated.spanStyles.any { it.item.background == Color.Gray })
    }

    @Test
    fun `parseCodeFenceNode and parseCodeBlockNode extract language and preserve blank lines`() {
        val parser =
            MarkdownParser(
                flavour = GFMFlavourDescriptor(),
                cancellationToken =
                    object : CancellationToken {
                        override fun checkCancelled() = Unit
                    },
            )
        val fencedMd = "```typst\n#let title = \"Paper\"\n\n= Intro\n```"
        val fencedTree = parser.buildMarkdownTreeFromString(fencedMd as CharSequence)
        val fenceNode = fencedTree.children.first { it.type == MarkdownElementTypes.CODE_FENCE }
        val parsedFence = parseCodeFenceNode(fencedMd, fenceNode)
        assertEquals("typst", parsedFence.language)
        assertEquals("#let title = \"Paper\"\n\n= Intro", parsedFence.code)

        val indentedMd = "    val a = 1\n    val b = 2\n"
        val indentedTree = parser.buildMarkdownTreeFromString(indentedMd as CharSequence)
        val blockNode = indentedTree.children.first { it.type == MarkdownElementTypes.CODE_BLOCK }
        val parsedBlock = parseCodeBlockNode(indentedMd, blockNode)
        assertNull(parsedBlock.language)
        assertEquals("val a = 1\nval b = 2", parsedBlock.code)
    }

    @Test
    fun `parseCodeFenceNode and parseCodeBlockNode strip list item indentation while preserving relative indent`() {
        val parser =
            MarkdownParser(
                flavour = GFMFlavourDescriptor(),
                cancellationToken =
                    object : CancellationToken {
                        override fun checkCancelled() = Unit
                    },
            )

        fun findFirstNode(
            node: org.intellij.markdown.ast.ASTNode,
            type: org.intellij.markdown.IElementType,
        ): org.intellij.markdown.ast.ASTNode? {
            if (node.type == type) return node
            for (child in node.children) {
                findFirstNode(child, type)?.let { return it }
            }
            return null
        }

        val listFenceMd =
            """
            5. Set up environment variable for ASAN:
               ```bash
               export ASAN_OPTIONS=new_delete_type_mismatch=0
               if true; then
                   echo ok
               fi
               ```
            """.trimIndent()
        val listFenceTree = parser.buildMarkdownTreeFromString(listFenceMd as CharSequence)
        val listFenceNode = requireNotNull(findFirstNode(listFenceTree, MarkdownElementTypes.CODE_FENCE))
        val parsedListFence = parseCodeFenceNode(listFenceMd, listFenceNode)
        assertEquals("bash", parsedListFence.language)
        assertEquals(
            "export ASAN_OPTIONS=new_delete_type_mismatch=0\nif true; then\n    echo ok\nfi",
            parsedListFence.code,
        )

        val listIndentedCodeMd =
            """
            6. Set up environment variable for ASAN:

                   set ASAN_OPTIONS=new_delete_type_mismatch=0
                     echo nested
            """.trimIndent()
        val listIndentedTree = parser.buildMarkdownTreeFromString(listIndentedCodeMd as CharSequence)
        val listBlockNode = requireNotNull(findFirstNode(listIndentedTree, MarkdownElementTypes.CODE_BLOCK))
        val parsedListBlock = parseCodeBlockNode(listIndentedCodeMd, listBlockNode)
        assertNull(parsedListBlock.language)
        assertEquals(
            "set ASAN_OPTIONS=new_delete_type_mismatch=0\n  echo nested",
            parsedListBlock.code,
        )
    }

    @Test
    fun `pathological backticks and unclosed html tags complete in linear time`() {
        // Warm up JVM before timing pathological inputs.
        preprocessGitHubMarkdownSections("`warmup` <a href=\"https://example.com\">link</a>")

        val backtickPayload = "`".repeat(60_000)
        val distinctBackticks =
            buildString {
                for (i in 1..250) {
                    append("`".repeat(i))
                    append('x')
                }
            }
        val unclosedAnchors = "<a href=\"https://example.com\">".repeat(15_000)
        val unclosedAnchorOpeners = "<a ".repeat(20_000)
        val unclosedHtmlTags = "<strong><b><em><i><code><kbd><del><s><table><tr><td><h1><li><!-- ".repeat(500)

        val cases =
            listOf(
                "60k backticks" to backtickPayload,
                "distinct backtick runs" to distinctBackticks,
                "15k unclosed <a> tags" to unclosedAnchors,
                "20k unclosed <a openers" to unclosedAnchorOpeners,
                "unclosed paired html tags" to unclosedHtmlTags,
            )

        for ((label, payload) in cases) {
            val startNs = System.nanoTime()
            val sections = preprocessGitHubMarkdownSections(payload)
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            assertTrue("$label should produce output", sections.isNotEmpty())
            assertTrue(
                "$label took ${elapsedMs}ms (expected < 2000ms)",
                elapsedMs < 2_000L,
            )
        }
    }

    @Test
    fun `default markdown uri handler enforces scheme allowlist`() {
        val fallbackOpened = mutableListOf<String>()
        val fallbackHandler =
            object : UriHandler {
                override fun openUri(uri: String) {
                    fallbackOpened += uri
                }
            }
        val handler =
            createMarkdownUriHandler(
                onLinkClick = null,
                onUserClick = null,
                fallbackUriHandler = fallbackHandler,
            )

        val blockedSchemes =
            listOf(
                "javascript:alert(1)",
                "JAVASCRIPT:void(0)",
                "file:///sdcard/secret.txt",
                "content://com.android.providers.media/1",
                "intent://scan/#Intent;end",
                "market://details?id=com.evil",
                "tel:+15551234567",
                "sms:+15551234567",
                "data:text/html,<script>alert(1)</script>",
                "lithub-user://../evil",
                "",
            )
        blockedSchemes.forEach { handler.openUri(it) }
        assertTrue("Expected all blocked schemes to be dropped, got: $fallbackOpened", fallbackOpened.isEmpty())

        handler.openUri("https://github.com/google")
        handler.openUri("http://example.com/docs")
        handler.openUri("mailto:security@example.com")
        handler.openUri("lithub-user://octocat")
        assertEquals(
            listOf(
                "https://github.com/google",
                "http://example.com/docs",
                "mailto:security@example.com",
                "https://github.com/octocat",
            ),
            fallbackOpened,
        )
    }

    @Test
    fun `resolveRelativeUrl and markdown preprocessing strip disallowed uri and image schemes`() {
        assertEquals("", resolveRelativeUrl("javascript:alert(1)", "https://github.com/o/r/blob/main/"))
        assertEquals("", resolveRelativeUrl("file:///etc/passwd", null))
        assertEquals("", resolveRelativeUrl("content://media/external/images/1", null))
        assertEquals("", resolveRelativeUrl("intent://evil/#Intent;end", null))
        assertEquals("https://example.com/a", resolveRelativeUrl("https://example.com/a", null))
        assertEquals("mailto:test@example.com", resolveRelativeUrl("mailto:test@example.com", null))
        assertEquals("#section", resolveRelativeUrl("#section", null))

        assertTrue(isAllowedRemoteImageUrl("https://raw.githubusercontent.com/a/b/main/x.png"))
        assertTrue(isAllowedRemoteImageUrl("http://example.com/badge.svg"))
        assertFalse(isAllowedRemoteImageUrl("file:///sdcard/DCIM/x.jpg"))
        assertFalse(isAllowedRemoteImageUrl("content://media/1"))
        assertFalse(isAllowedRemoteImageUrl("data:image/png;base64,AAAA"))
        assertFalse(isAllowedRemoteImageUrl("javascript:alert(1)"))

        val md =
            """
            <a href="javascript:alert(1)">Click me</a>
            [Bad link](intent://evil)
            ![Local](file:///sdcard/secret.png)
            <img src="content://media/1" alt="Secret">
            """.trimIndent()
        val content = (preprocessGitHubMarkdownSections(md).single() as MarkdownSection.Content).markdown
        assertFalse(content.contains("javascript:"))
        assertFalse(content.contains("intent://"))
        assertFalse(content.contains("file:///"))
        assertFalse(content.contains("content://"))
        assertTrue(content.contains("Click me"))
        assertTrue(content.contains("Bad link"))

        val summary =
            parseDetailsSummary(
                rawSummary = """<img src="file:///sdcard/x.png"><img src="https://example.com/ok.png"> Summary""",
            )
        assertEquals(listOf("https://example.com/ok.png"), summary.iconUrls)
    }

    @Test
    fun `sanitizeClipboardPayload caps oversized payloads to prevent TransactionTooLargeException`() {
        val small = "hello world"
        assertEquals(small to false, sanitizeClipboardPayload(small))

        val exact = "a".repeat(MAX_CLIPBOARD_CHARS)
        assertEquals(exact to false, sanitizeClipboardPayload(exact))

        val oversized = "b".repeat(MAX_CLIPBOARD_CHARS + 500)
        val (sanitized, truncated) = sanitizeClipboardPayload(oversized)
        assertTrue(truncated)
        assertEquals(MAX_CLIPBOARD_CHARS, sanitized.length)
    }

    @Test
    fun `standalone non-badge image lines after prose are isolated into their own paragraph`() {
        val badgesLine =
            "![CI](https://img.shields.io/badge/ci-passing-green) " +
                "![License](https://img.shields.io/badge/license-MIT-blue)"
        val md =
            """
            Here is the screenshot:
            ![Demo](https://raw.githubusercontent.com/org/repo/main/demo.png)
            Caption text below.

            Inline icon ![icon](https://raw.githubusercontent.com/org/repo/main/icon.png) stays inline.

            $badgesLine
            Next line after badges.
            """.trimIndent()

        val content = (preprocessGitHubMarkdownSections(md).single() as MarkdownSection.Content).markdown
        assertTrue(
            content.contains(
                "Here is the screenshot:\n\n![Demo](https://raw.githubusercontent.com/org/repo/main/" +
                    "demo.png)\n\nCaption text below.",
            ),
        )
        assertTrue(
            content.contains(
                "Inline icon ![icon](https://raw.githubusercontent.com/org/repo/main/icon.png) stays inline.",
            ),
        )
        assertTrue(
            content.contains(
                "![CI](https://img.shields.io/badge/ci-passing-green) ![License](https://img.shields.io/badge/" +
                    "license-MIT-blue)\nNext line after badges.",
            ),
        )
    }

    @Test
    fun `github emoji shortcodes resolve in prose while staying untouched in code`() {
        val md =
            """
            Release :dizzy: :rocket::sparkles: with :+1: and :unknown_custom_emoji:
            Inline code preserves `:dizzy:` and `:rocket:`.
            ```
            val mood = ":dizzy:"
            ```
            """.trimIndent()

        val content = (preprocessGitHubMarkdownSections(md).single() as MarkdownSection.Content).markdown
        assertTrue(content.contains("Release 💫 🚀✨ with 👍 and :unknown_custom_emoji:"))
        assertTrue(content.contains("Inline code preserves `:dizzy:` and `:rocket:`."))
        assertTrue(content.contains("val mood = \":dizzy:\""))
    }

    @Test
    fun `flattenMarkdownSectionsForLazyList keeps collapsed details as single header item`() {
        val sections =
            listOf(
                MarkdownSection.Content("Intro"),
                MarkdownSection.Details(
                    summary = "Expandable",
                    body = "Hidden body",
                    initiallyOpen = false,
                    bodySections =
                        listOf(
                            MarkdownSection.Content("Part 1"),
                            MarkdownSection.Content("Part 2"),
                        ),
                ),
                MarkdownSection.Content("Outro"),
            )
        val state = MarkdownDetailsState()
        val flat = flattenMarkdownSectionsForLazyList(sections, "readme", state::isExpanded)

        assertEquals(3, flat.size)
        val header = flat[1] as LazyMarkdownItem.DetailsHeader
        assertFalse(header.expanded)
        assertEquals(0, header.depth)
        assertTrue(header.hasNextSibling)
        assertEquals(flat.size, flat.map { it.key }.toSet().size)
    }

    @Test
    fun `flattenMarkdownSectionsForLazyList flattens expanded and nested details lazily`() {
        val inner =
            MarkdownSection.Details(
                summary = "Inner",
                body = "Inner body",
                initiallyOpen = false,
                bodySections = listOf(MarkdownSection.Content("Inner paragraph")),
            )
        val outer =
            MarkdownSection.Details(
                summary = "Outer",
                body = "Outer body",
                initiallyOpen = true,
                bodySections =
                    listOf(
                        MarkdownSection.Content("Before inner"),
                        inner,
                    ),
            )
        val state = MarkdownDetailsState()

        val initialFlat = flattenMarkdownSectionsForLazyList(listOf(outer), "readme", state::isExpanded)
        assertEquals(
            listOf(
                "DetailsHeader" to 0,
                "Content" to 1,
                "DetailsHeader" to 1,
                "DetailsFooter" to 0,
            ),
            initialFlat.map { it.contentType to it.depth },
        )
        assertTrue((initialFlat[1] as LazyMarkdownItem.Section).isFirstInDetails)
        assertTrue((initialFlat[1] as LazyMarkdownItem.Section).hasNextSibling)
        assertFalse((initialFlat[2] as LazyMarkdownItem.DetailsHeader).hasNextSibling)

        val innerKey = initialFlat[2].key
        state.toggle(innerKey, initiallyOpen = false)
        val expandedFlat = flattenMarkdownSectionsForLazyList(listOf(outer), "readme", state::isExpanded)
        assertEquals(
            listOf(
                "DetailsHeader" to 0,
                "Content" to 1,
                "DetailsHeader" to 1,
                "Content" to 2,
                "DetailsFooter" to 1,
                "DetailsFooter" to 0,
            ),
            expandedFlat.map { it.contentType to it.depth },
        )
        assertEquals(expandedFlat.size, expandedFlat.map { it.key }.toSet().size)
        assertTrue((expandedFlat[3] as LazyMarkdownItem.Section).isFirstInDetails)
        assertFalse((expandedFlat[3] as LazyMarkdownItem.Section).hasNextSibling)
    }

    @Test
    fun `flattenMarkdownSectionsForLazyList falls back to raw body when bodySections is empty`() {
        val details =
            MarkdownSection.Details(
                summary = "Raw",
                body = "Raw body text",
                initiallyOpen = true,
                bodySections = emptyList(),
            )
        val state = MarkdownDetailsState()
        val flat = flattenMarkdownSectionsForLazyList(listOf(details), "md", state::isExpanded)

        assertEquals(
            listOf("DetailsHeader", "Content", "DetailsFooter"),
            flat.map { it.contentType },
        )
        assertEquals(
            "Raw body text",
            ((flat[1] as LazyMarkdownItem.Section).section as MarkdownSection.Content).markdown,
        )
    }

    @Test
    fun `large H2 sections split at H3 H4 and safe blank lines without splitting short sections or fenced code`() {
        val shortMd =
            """
            ## Small
            Intro text.

            ### Sub A
            Short body A.

            ### Sub B
            Short body B.
            """.trimIndent()
        assertEquals(3, preprocessGitHubMarkdownSections(shortMd).size)

        val largeChunk =
            (1..20).joinToString("\n") {
                "* [Project $it](https://example.com/$it) — description with enough text to exceed threshold easily."
            }
        val largeMd =
            buildString {
                appendLine("## Huge List")
                appendLine("### Group 1")
                appendLine(largeChunk)
                appendLine("### Group 2")
                appendLine("#### Author A")
                appendLine(largeChunk)
                appendLine("#### Author B")
                appendLine(largeChunk)
                appendLine("### Fenced")
                appendLine("```markdown")
                appendLine("### Not a split")
                appendLine(largeChunk)
                appendLine("```")
            }
        val sections = preprocessGitHubMarkdownSections(largeMd)
        assertTrue("Expected large H2 section to be split, got ${sections.size}", sections.size >= 4)
        val fencedSection = sections.last() as MarkdownSection.Content
        assertTrue(fencedSection.markdown.contains("```markdown\n### Not a split"))
    }

    @Test
    fun `oversized blockquote and nested bullet runs split at fallback threshold without breaking tables or lists`() {
        val longQuote =
            (1..120).joinToString("\n") {
                "> Quote line $it with plenty of descriptive commentary to exceed the fallback split threshold."
            }
        val quoteSections = preprocessGitHubMarkdownSections(longQuote)
        assertTrue("Expected oversized blockquote to split, got ${quoteSections.size}", quoteSections.size >= 2)
        quoteSections.forEach { section ->
            assertTrue(section is MarkdownSection.Content)
        }

        val longNestedBullets =
            (1..120).joinToString("\n") {
                "  - Nested bullet item $it with plenty of descriptive commentary " +
                    "to exceed the fallback split threshold."
            }
        val bulletSections = preprocessGitHubMarkdownSections(longNestedBullets)
        assertTrue(
            "Expected oversized nested bullet run to split, got ${bulletSections.size}",
            bulletSections.size >= 2,
        )

        val longTable =
            buildString {
                appendLine("| Col A | Col B |")
                appendLine("| --- | --- |")
                repeat(120) { idx ->
                    appendLine("| Row $idx value with some padding text | More padding text for row $idx |")
                }
            }.trim()
        assertEquals(1, preprocessGitHubMarkdownSections(longTable).size)

        val longOrderedList =
            (1..120).joinToString("\n") {
                "$it. Ordered item $it with plenty of descriptive commentary to exceed the fallback split threshold."
            }
        assertEquals(1, preprocessGitHubMarkdownSections(longOrderedList).size)
    }

    @Test
    fun `image size hint helpers parse numeric html dimensions and strip synthetic fragments`() {
        assertEquals(60, parseHtmlImageDimensionPx("60"))
        assertEquals(14, parseHtmlImageDimensionPx("14px"))
        assertEquals(null, parseHtmlImageDimensionPx("100%"))
        assertEquals(null, parseHtmlImageDimensionPx("auto"))
        assertEquals(null, parseHtmlImageDimensionPx("0"))

        val hinted =
            appendImageSizeHintFragment(
                "https://raw.githubusercontent.com/o/r/main/!/claude-jumping.svg",
                """src="!/claude-jumping.svg" width="60" height="50"""",
            )
        assertEquals("https://raw.githubusercontent.com/o/r/main/!/claude-jumping.svg#lh-w=60&lh-h=50", hinted)
        val (clean, hint) = extractImageSizeHint(hinted)
        assertEquals("https://raw.githubusercontent.com/o/r/main/!/claude-jumping.svg", clean)
        assertEquals(MarkdownImageSizeHint(widthDp = 60, heightDp = 50), hint)

        val untouched =
            appendImageSizeHintFragment(
                "https://example.com/logo.svg#gh-dark-mode-only",
                """src="logo.svg" width="120"""",
            )
        assertEquals("https://example.com/logo.svg#gh-dark-mode-only", untouched)
    }

    @Test
    fun `parseTableCell preserves ordered inline segments and strips image size hints`() {
        val workflowCell =
            parseTableCell(
                "![grill-me](https://img.shields.io/badge/grill--me-ddf4ff) → ![to-spec](https://img.shields.io/" +
                    "badge/to--spec-ddf4ff)",
            )
        assertEquals(3, workflowCell.segments.size)
        assertTrue(workflowCell.segments[0] is TableCellSegment.Image)
        assertEquals("→", (workflowCell.segments[1] as TableCellSegment.Text).markdown)
        assertTrue(workflowCell.segments[2] is TableCellSegment.Image)

        val hintedIconCell =
            parseTableCell(
                "![A](https://raw.githubusercontent.com/o/r/main/!/tags/a.svg#lh-h=14) [**Subagents**](https://" +
                    "code.claude.com/docs/en/sub-agents)",
            )
        assertEquals(2, hintedIconCell.segments.size)
        val iconImg = (hintedIconCell.segments[0] as TableCellSegment.Image).image
        assertEquals("https://raw.githubusercontent.com/o/r/main/!/tags/a.svg", iconImg.url)
        assertEquals(MarkdownImageSizeHint(heightDp = 14), iconImg.sizeHint)
        assertEquals(TableCellImageKind.ICON, classifyTableCellImage(iconImg, cellHasText = false))
    }

    @Test
    fun `buildSummaryAnnotatedString parses bold and inline code nested inside links`() {
        val annotated =
            buildSummaryAnnotatedString(
                summaryMarkdown =
                    "[**Subagents**](https://example.com/a) and [`.claude/commands/x.md`](https://" +
                        "example.com/b)",
                linkColor = Color.Blue,
                codeBackground = Color.Gray,
            )
        assertFalse(annotated.text.contains("**"))
        assertFalse(annotated.text.contains("`"))
        assertTrue(annotated.text.contains("Subagents"))
        assertTrue(annotated.text.contains(".claude/commands/x.md"))
        assertTrue(annotated.spanStyles.any { it.item.fontWeight == androidx.compose.ui.text.font.FontWeight.Bold })
        assertTrue(annotated.spanStyles.any { it.item.background == Color.Gray })
    }

    @Test
    fun `single-row headerless html table emits empty header and preserves img size hints`() {
        val r1Img = """<img src="!/claude-speaking.svg" alt="Hooks" width="64" height="64">"""
        val r2Img = """<img src="!/codex-jumping.svg" alt="Codex" width="64" height="64">"""
        val md =
            """
            <table>
            <tr>
            <td align="center" width="140">
              <a href="https://github.com/o/r1">$r1Img</a><br>
              <a href="https://github.com/o/r1"><strong>Claude Code<br>Hooks</strong></a>
            </td>
            <td align="center" width="140">
              <a href="https://github.com/o/r2">$r2Img</a><br>
              <a href="https://github.com/o/r2"><strong>Codex CLI</strong></a>
            </td>
            </tr>
            </table>
            """.trimIndent()
        val content =
            (
                preprocessGitHubMarkdownSections(
                    rawMarkdown = md,
                    baseRawImageUrl = "https://raw.githubusercontent.com/o/main/",
                ).single() as MarkdownSection.Content
            ).markdown
        val lines = content.lines().filter { it.isNotBlank() }
        assertEquals("|  |  |", lines[0])
        assertEquals("| --- | --- |", lines[1])
        assertTrue(lines[2].contains("!/claude-speaking.svg#lh-w=64&lh-h=64"))
        assertTrue(lines[2].contains("[**Claude Code Hooks**](https://github.com/o/r1)"))
    }

    @Test
    fun `computeMarkdownImagePlaceholderSize honors html size hints and wide compact svg badges`() {
        val density =
            androidx.compose.ui.unit
                .Density(density = 3f)
        val container =
            androidx.compose.ui.geometry
                .Size(1080f, 2400f)

        val inlineIcon =
            computeMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                intrinsicImageSize =
                    androidx.compose.ui.geometry
                        .Size(600f, 600f),
                sizeHint = MarkdownImageSizeHint(heightDp = 14),
            )
        assertEquals(14f, inlineIcon.width, 0.1f)
        assertEquals(14f, inlineIcon.height, 0.1f)

        val mascot =
            computeMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                intrinsicImageSize =
                    androidx.compose.ui.geometry
                        .Size(420f, 378f),
                sizeHint = MarkdownImageSizeHint(widthDp = 60, heightDp = 50),
            )
        assertEquals(60f, mascot.width, 0.1f)
        assertEquals(50f, mascot.height, 0.1f)

        val wideHeaderBadge =
            computeMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                intrinsicImageSize =
                    androidx.compose.ui.geometry
                        .Size(828f, 120f),
            )
        assertTrue(
            "Expected compact header badge height <= 44dp, got ${wideHeaderBadge.height}",
            wideHeaderBadge.height <= 44f,
        )
        assertTrue("Expected wide badge width <= 290dp, got ${wideHeaderBadge.width}", wideHeaderBadge.width <= 290f)
    }

    @Test
    fun `computeCodeBlockPreviewInfo and selectCodeBlockSliceForHighlighting handle empty short exact and long`() {
        val emptyInfo = computeCodeBlockPreviewInfo("")
        assertEquals(CodeBlockPreviewInfo(totalLineCount = 0, previewEndOffset = -1, isTruncatable = false), emptyInfo)
        assertEquals("", selectCodeBlockSliceForHighlighting("", emptyInfo, showAllLines = false))

        val singleLine = "val answer = 42"
        val singleInfo = computeCodeBlockPreviewInfo(singleLine)
        assertEquals(CodeBlockPreviewInfo(totalLineCount = 1, previewEndOffset = -1, isTruncatable = false), singleInfo)
        assertEquals(singleLine, selectCodeBlockSliceForHighlighting(singleLine, singleInfo, showAllLines = false))

        val exact120 = (1..CODE_BLOCK_INITIAL_MAX_LINES).joinToString("\n") { "val line$it = $it" }
        val exactInfo = computeCodeBlockPreviewInfo(exact120)
        assertEquals(CODE_BLOCK_INITIAL_MAX_LINES, exactInfo.totalLineCount)
        assertEquals(-1, exactInfo.previewEndOffset)
        assertFalse(exactInfo.isTruncatable)
        val exactSlice = selectCodeBlockSliceForHighlighting(exact120, exactInfo, showAllLines = false)
        assertEquals(exact120, exactSlice)
        assertEquals(
            LitHubSyntaxHighlighter.highlightCode(exact120, "kotlin", isDark = true),
            LitHubSyntaxHighlighter.highlightCode(exactSlice, "kotlin", isDark = true),
        )

        val lines121 = (1..(CODE_BLOCK_INITIAL_MAX_LINES + 1)).joinToString("\n") { "val line$it = $it" }
        val info121 = computeCodeBlockPreviewInfo(lines121)
        assertEquals(CODE_BLOCK_INITIAL_MAX_LINES + 1, info121.totalLineCount)
        assertTrue(info121.isTruncatable)
        assertEquals('\n', lines121[info121.previewEndOffset])
        val collapsed121 = selectCodeBlockSliceForHighlighting(lines121, info121, showAllLines = false)
        assertEquals(CODE_BLOCK_INITIAL_MAX_LINES, collapsed121.lines().size)
        assertFalse(collapsed121.contains("val line121 = 121"))
        assertEquals(lines121, selectCodeBlockSliceForHighlighting(lines121, info121, showAllLines = true))
    }

    @Test
    fun `collapsed oversized code block slices before highlighting and hits syntax highlighter LRU cache`() {
        val fullCode =
            buildString {
                for (i in 1..1000) {
                    if (i > 1) append('\n')
                    append("fun computeMetric$i(input: Int): String = \"metric_\$input\" // line $i")
                }
            }
        assertTrue("Expected full code > 24,000 chars, got ${fullCode.length}", fullCode.length > 24_000)

        val previewInfo = computeCodeBlockPreviewInfo(fullCode)
        assertEquals(1000, previewInfo.totalLineCount)
        assertTrue(previewInfo.isTruncatable)

        val collapsedSlice =
            selectCodeBlockSliceForHighlighting(
                code = fullCode,
                previewInfo = previewInfo,
                showAllLines = false,
            )
        // Regression check: collapsed highlighting must never receive the full parsed.code string.
        assertFalse(
            "Collapsed highlight input must not equal full parsed.code",
            collapsedSlice == fullCode,
        )
        assertEquals(CODE_BLOCK_INITIAL_MAX_LINES, collapsedSlice.lines().size)
        assertFalse(collapsedSlice.contains("computeMetric121"))
        assertTrue(
            "Expected 120-line preview <= 24,000 chars for LRU cache eligibility, got ${collapsedSlice.length}",
            collapsedSlice.length <= 24_000,
        )

        val highlightedPreview =
            LitHubSyntaxHighlighter.highlightCode(
                code = collapsedSlice,
                language = "kotlin",
                isDark = true,
            )
        assertEquals(collapsedSlice, highlightedPreview.text)

        val cachedPreview =
            LitHubSyntaxHighlighter.getCachedHighlightedCode(
                code = collapsedSlice,
                language = "kotlin",
                isDark = true,
            )
        assertNotNull("Expected 120-line collapsed preview to hit LRU cache", cachedPreview)
        assertEquals(highlightedPreview, cachedPreview)

        // Full >24,000-char code bypasses the LRU cache, confirming why slicing before highlighting is required.
        assertNull(
            LitHubSyntaxHighlighter.getCachedHighlightedCode(
                code = fullCode,
                language = "kotlin",
                isDark = true,
            ),
        )

        val expandedSlice =
            selectCodeBlockSliceForHighlighting(
                code = fullCode,
                previewInfo = previewInfo,
                showAllLines = true,
            )
        assertEquals(fullCode, expandedSlice)
    }

    @Test
    fun `collapsed 120-line highlighting is significantly faster than full 1000-line highlighting`() {
        fun buildKotlinBlock(
            seed: Int,
            lineCount: Int,
        ): String =
            buildString {
                for (i in 1..lineCount) {
                    if (i > 1) append('\n')
                    append("val item_${seed}_$i: Int = $i + ${i * 2} // sample comment for line $i")
                }
            }

        // Warm up JVM and syntax highlighter before measuring.
        val warmup = buildKotlinBlock(seed = 0, lineCount = 200)
        LitHubSyntaxHighlighter.highlightCode(warmup, "kotlin", isDark = true)

        val fullDurationsNs = mutableListOf<Long>()
        val collapsedDurationsNs = mutableListOf<Long>()

        for (iteration in 1..5) {
            val fullCode = buildKotlinBlock(seed = 100 + iteration, lineCount = 1000)
            assertTrue("Expected >30,000-char Kotlin block, got ${fullCode.length}", fullCode.length > 30_000)
            val previewInfo = computeCodeBlockPreviewInfo(fullCode)
            val collapsedSlice =
                selectCodeBlockSliceForHighlighting(
                    code = fullCode,
                    previewInfo = previewInfo,
                    showAllLines = false,
                )

            val fullStart = System.nanoTime()
            LitHubSyntaxHighlighter.highlightCode(fullCode, "kotlin", isDark = true)
            fullDurationsNs += (System.nanoTime() - fullStart)

            val collapsedStart = System.nanoTime()
            LitHubSyntaxHighlighter.highlightCode(collapsedSlice, "kotlin", isDark = true)
            collapsedDurationsNs += (System.nanoTime() - collapsedStart)

            assertNotNull(
                LitHubSyntaxHighlighter.getCachedHighlightedCode(collapsedSlice, "kotlin", isDark = true),
            )
        }

        val fullMedianNs = fullDurationsNs.sorted()[fullDurationsNs.size / 2]
        val collapsedMedianNs = collapsedDurationsNs.sorted()[collapsedDurationsNs.size / 2]
        println(
            "Code block highlight benchmark (1000 lines vs 120-line collapsed slice): " +
                "fullMedian=${fullMedianNs / 1_000_000.0}ms, collapsedMedian=${collapsedMedianNs / 1_000_000.0}ms",
        )
        assertTrue(
            "Expected collapsed 120-line highlighting (${collapsedMedianNs / 1_000_000.0}ms) to be at least 2x " +
                "faster " +
                "than full 1000-line highlighting (${fullMedianNs / 1_000_000.0}ms)",
            collapsedMedianNs * 2 < fullMedianNs,
        )
    }

    @Test
    fun `toggleMarkdownTaskCheckbox toggles bullet, ordered, uppercase, and nested lists`() {
        val md =
            """
            - [ ] Bullet dash
            * [X] Bullet star uppercase
            + [x] Bullet plus
              - [ ] Nested 2-space
                1. [ ] Deeply nested ordered
            2) [X] Ordered paren
            """.trimIndent()

        assertEquals(6, countMarkdownTaskCheckboxes(md))

        val toggled0 = toggleMarkdownTaskCheckbox(md, 0, checked = true)
        assertTrue(toggled0.startsWith("- [x] Bullet dash"))

        val toggled1 = toggleMarkdownTaskCheckbox(toggled0, 1, checked = false)
        assertTrue(toggled1.contains("* [ ] Bullet star uppercase"))

        val toggled4 = toggleMarkdownTaskCheckbox(toggled1, 4, checked = true)
        assertTrue(toggled4.contains("    1. [x] Deeply nested ordered"))

        val toggled5 = toggleMarkdownTaskCheckbox(toggled4, 5, checked = false)
        assertTrue(toggled5.contains("2) [ ] Ordered paren"))
    }

    @Test
    fun `toggleMarkdownTaskCheckbox skips fenced code, indented code, and inline code spans`() {
        val md =
            """
            - [ ] Real task 0
            ```markdown
            - [ ] Inside backtick fence
            ```
            ~~~
            - [ ] Inside tilde fence
            ~~~

                - [ ] Indented code block at root

            - `[ ]` inline code after marker
            `- [ ] inline code line`
            - [ ] Real task 1
              ```
              - [ ] Fence inside list item
              ```
                  - [ ] Indented code inside list item
            - [ ] Real task 2
            """.trimIndent()

        assertEquals(3, countMarkdownTaskCheckboxes(md))

        val step1 = toggleMarkdownTaskCheckbox(md, 1, checked = true)
        assertTrue(step1.contains("- [ ] Real task 0"))
        assertTrue(step1.contains("- [ ] Inside backtick fence"))
        assertTrue(step1.contains("- [ ] Inside tilde fence"))
        assertTrue(step1.contains("    - [ ] Indented code block at root"))
        assertTrue(step1.contains("- `[ ]` inline code after marker"))
        assertTrue(step1.contains("`- [ ] inline code line`"))
        assertTrue(step1.contains("- [x] Real task 1"))
        assertTrue(step1.contains("  - [ ] Fence inside list item"))
        assertTrue(step1.contains("      - [ ] Indented code inside list item"))
        assertTrue(step1.contains("- [ ] Real task 2"))

        val step2 = toggleMarkdownTaskCheckbox(step1, 2, checked = true)
        assertTrue(step2.contains("- [x] Real task 2"))
    }

    @Test
    fun `toggleMarkdownTaskCheckbox handles details, alerts, CRLF, and out-of-range indices`() {
        val md =
            buildString {
                append("- [ ] Before\r\n")
                append("\r\n")
                append("> [!NOTE]\r\n")
                append("> - [ ] Inside alert\r\n")
                append("\r\n")
                append("<details>\r\n")
                append("<summary>Checklist</summary>\r\n")
                append("\r\n")
                append("- [ ] Inside details 1\r\n")
                append("- [x] Inside details 2\r\n")
                append("</details>\r\n")
                append("\r\n")
                append("- [ ] After")
            }

        assertEquals(5, countMarkdownTaskCheckboxes(md))

        // Out-of-range indices return original string unchanged
        assertEquals(md, toggleMarkdownTaskCheckbox(md, -1, checked = true))
        assertEquals(md, toggleMarkdownTaskCheckbox(md, 5, checked = true))
        assertEquals(md, toggleMarkdownTaskCheckbox(md, 99, checked = false))

        val toggledAlert = toggleMarkdownTaskCheckbox(md, 1, checked = true)
        assertTrue(toggledAlert.contains("> - [x] Inside alert\r\n"))

        val toggledDetails = toggleMarkdownTaskCheckbox(toggledAlert, 3, checked = false)
        assertTrue(toggledDetails.contains("- [ ] Inside details 2\r\n"))

        val toggledAfter = toggleMarkdownTaskCheckbox(toggledDetails, 4, checked = true)
        assertTrue(toggledAfter.endsWith("- [x] After"))
        assertTrue(toggledAfter.contains("\r\n"))

        // Verify preprocessed sections carry exact document-wide checkboxStartIndex offsets
        val sections = preprocessGitHubMarkdownSections(md)
        val contentBefore = sections[0] as MarkdownSection.Content
        val alertSection = sections[1] as MarkdownSection.Alert
        val detailsSection = sections[2] as MarkdownSection.Details
        val contentAfter = sections[3] as MarkdownSection.Content

        assertEquals(0, contentBefore.checkboxStartIndex)
        assertEquals(1, alertSection.checkboxStartIndex)
        assertEquals(2, detailsSection.checkboxStartIndex)
        assertEquals(2, detailsSection.bodySections.first().checkboxStartIndex)
        assertEquals(4, contentAfter.checkboxStartIndex)
    }

    @Test
    fun `resolveRelativeUrl normalizes dot segments, clamps at repo root, and anchors root-relative links`() {
        val base = "https://github.com/xihale/lithub/blob/main/docs/guides/"
        assertEquals(
            "https://github.com/xihale/lithub/blob/main/docs/guides/setup.md",
            resolveRelativeUrl("./setup.md", base),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/main/docs/api/auth.md",
            resolveRelativeUrl("../api/auth.md", base),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/main/README.md",
            resolveRelativeUrl("../../README.md", base),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/main/escape.md",
            resolveRelativeUrl("../../../../escape.md", base),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/main/docs/api.md",
            resolveRelativeUrl("/docs/api.md", base),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/main/CONTRIBUTING.md",
            resolveRelativeUrl("/CONTRIBUTING.md", base),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/main/docs/api/auth.md?plain=1#L10-L20",
            resolveRelativeUrl("../api/auth.md?plain=1#L10-L20", base),
        )
    }

    @Test
    fun `resolveRelativeUrl and deriveBaseWebUrl preserve slash-named branch prefixes`() {
        assertEquals(
            "https://github.com/xihale/lithub/blob/feature/nav/docs/guides/",
            deriveBaseWebUrl("https://raw.githubusercontent.com/xihale/lithub/feature/nav/docs/guides/"),
        )

        val rootWeb = "https://github.com/xihale/lithub/blob/feature/nav/"
        val nestedWeb = "https://github.com/xihale/lithub/blob/feature/nav/docs/guides/"
        assertEquals(
            "https://github.com/xihale/lithub/blob/feature/nav/docs/api/auth.md",
            resolveRelativeUrl("../api/auth.md", nestedWeb, rootWeb),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/feature/nav/CONTRIBUTING.md",
            resolveRelativeUrl("/CONTRIBUTING.md", nestedWeb, rootWeb),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/feature/nav/escape.md",
            resolveRelativeUrl("../../../../escape.md", nestedWeb, rootWeb),
        )

        val content =
            (
                preprocessGitHubMarkdownSections(
                    rawMarkdown = "See [Auth](../api/auth.md#L10-L20) and [Contrib](/CONTRIBUTING.md).",
                    baseWebUrl = nestedWeb,
                    repoRootWebUrl = rootWeb,
                ).single() as MarkdownSection.Content
            ).markdown
        assertTrue(
            content.contains(
                "[Auth](https://github.com/xihale/lithub/blob/feature/nav/docs/api/auth.md#L10-L20)",
            ),
        )
        assertTrue(
            content.contains(
                "[Contrib](https://github.com/xihale/lithub/blob/feature/nav/CONTRIBUTING.md)",
            ),
        )
    }

    @Test
    fun `generateGitHubHeadingSlug matches github slugger rules`() {
        assertEquals("installation", generateGitHubHeadingSlug("Installation"))
        assertEquals("quick-start-v20", generateGitHubHeadingSlug("Quick Start! (v2.0)"))
        assertEquals("foo---bar", generateGitHubHeadingSlug("Foo - Bar"))
        assertEquals("api--cli", generateGitHubHeadingSlug("API & CLI"))
        assertEquals("my_function_name", generateGitHubHeadingSlug("`my_function_name`"))
        assertEquals("see-docs-here", generateGitHubHeadingSlug("See [Docs](https://example.com) **here**"))
        assertEquals("中文标题-1", generateGitHubHeadingSlug("中文标题 1"))
    }

    @Test
    fun `preprocessGitHubMarkdownSections indexes duplicate headings, all heading levels, and explicit html anchors`() {
        val md =
            """
            Intro text.

            ## Usage
            First usage block.

            ## Usage
            Second usage block.

            #### Usage
            Third usage block at H4.

            <a name="custom-anchor"></a>
            ### Custom Target
            Body under custom target.

            <h2 id="user-content-legacy-id">Legacy Heading</h2>
            Legacy body.
            """.trimIndent()

        val sections = preprocessGitHubMarkdownSections(md)
        val contentSections = sections.filterIsInstance<MarkdownSection.Content>()
        assertEquals(6, contentSections.size)

        assertEquals(listOf("usage"), contentSections[1].anchorIds)
        assertEquals(listOf("usage-1"), contentSections[2].anchorIds)
        assertEquals(listOf("usage-2"), contentSections[3].anchorIds)
        assertTrue(contentSections[4].anchorIds.contains("custom-anchor"))
        assertTrue(contentSections[4].anchorIds.contains("custom-target"))
        assertTrue(contentSections[5].anchorIds.contains("user-content-legacy-id"))
        assertTrue(contentSections[5].anchorIds.contains("legacy-heading"))

        // Sentinels must never leak into rendered Markdown text.
        contentSections.forEach { section ->
            assertFalse(section.markdown.contains("LITHUB_ANCHOR"))
        }

        // user-content- prefix matching works in both directions.
        assertEquals(
            "readme_1_Content",
            findMarkdownAnchorTarget(sections, "readme", "#user-content-usage")?.itemKey,
        )
        assertEquals(
            "readme_2_Content",
            findMarkdownAnchorTarget(sections, "readme", "#usage-1")?.itemKey,
        )
        assertEquals(
            "readme_3_Content",
            findMarkdownAnchorTarget(sections, "readme", "#usage-2")?.itemKey,
        )
        assertEquals(
            "readme_4_Content",
            findMarkdownAnchorTarget(sections, "readme", "#custom-anchor")?.itemKey,
        )
        assertEquals(
            "readme_5_Content",
            findMarkdownAnchorTarget(sections, "readme", "#legacy-id")?.itemKey,
        )
    }

    @Test
    fun `findMarkdownAnchorTarget expands enclosing collapsed details and resolves flattened index`() {
        val md =
            """
            # Overview
            Jump to [Deep Section](#deep-section).

            <details>
            <summary>Advanced</summary>

            ## Nested Intro
            Some intro.

            ### Deep Section
            Hidden content.
            </details>
            """.trimIndent()

        val sections = preprocessGitHubMarkdownSections(md)
        val target = findMarkdownAnchorTarget(sections, "readme", "#deep-section")
        assertNotNull(target)
        assertEquals(listOf("readme_1_Details"), target!!.enclosingDetailsKeys)

        val detailsState = MarkdownDetailsState()
        // Before expanding, the nested heading is not in the flattened list.
        assertEquals(
            null,
            findFlattenedMarkdownItemIndex(sections, "readme", target.itemKey, detailsState),
        )

        // Expand enclosing details and verify the flattened index becomes reachable.
        target.enclosingDetailsKeys.forEach(detailsState::expand)
        val resolvedIndex = findFlattenedMarkdownItemIndex(sections, "readme", target.itemKey, detailsState)
        assertNotNull(resolvedIndex)
        assertTrue(resolvedIndex!! >= 2)
    }

    @Test
    fun `isAllowedMarkdownUri and createMarkdownUriHandler dispatch anchors via external fallback and pageWebUrl`() {
        assertTrue(isAllowedMarkdownUri("#installation"))
        assertFalse(isAllowedMarkdownUri("#"))
        assertFalse(isAllowedMarkdownUri("javascript:alert(1)"))
        assertFalse(isAllowedMarkdownUri("file:///etc/passwd"))
        assertFalse(isAllowedMarkdownUri("content://media/1"))
        assertFalse(isAllowedMarkdownUri("intent://scan/#Intent;end"))

        val handledAnchors = mutableListOf<String>()
        val openedLinks = mutableListOf<String>()
        val openedAnchorFallbacks = mutableListOf<String>()
        val fallbackOpened = mutableListOf<String>()
        val fallbackHandler =
            object : UriHandler {
                override fun openUri(uri: String) {
                    fallbackOpened += uri
                }
            }

        val handlerWithPageUrl =
            createMarkdownUriHandler(
                onLinkClick = { openedLinks += it },
                onUserClick = null,
                fallbackUriHandler = fallbackHandler,
                onAnchorClick = { slug ->
                    handledAnchors += slug
                    slug == "installation"
                },
                onAnchorFallbackClick = { openedAnchorFallbacks += it },
                baseWebUrl = "https://github.com/xihale/lithub/blob/main/",
                pageWebUrl = "https://github.com/xihale/lithub/tree/main",
            )

        // Matched local anchor: handled locally, no external link opened.
        handlerWithPageUrl.openUri("#installation")
        assertEquals(listOf("installation"), handledAnchors)
        assertTrue(openedLinks.isEmpty())
        assertTrue(openedAnchorFallbacks.isEmpty())
        assertTrue(fallbackOpened.isEmpty())

        // Unmatched anchor with pageWebUrl: resolves against pageWebUrl and invokes onAnchorFallbackClick.
        handlerWithPageUrl.openUri("#custom-id")
        assertEquals(listOf("installation", "custom-id"), handledAnchors)
        assertTrue(openedLinks.isEmpty())
        assertEquals(
            listOf("https://github.com/xihale/lithub/tree/main#custom-id"),
            openedAnchorFallbacks,
        )
        assertTrue(fallbackOpened.isEmpty())

        // Regular link still dispatches through onLinkClick rather than onAnchorFallbackClick.
        handlerWithPageUrl.openUri("https://github.com/xihale/lithub/blob/main/docs/guide.md")
        assertEquals(
            listOf("https://github.com/xihale/lithub/blob/main/docs/guide.md"),
            openedLinks,
        )
        assertEquals(1, openedAnchorFallbacks.size)
    }

    @Test
    fun `createMarkdownUriHandler falls back to baseWebUrl and fallbackUriHandler when optional hooks are null`() {
        val fallbackOpened = mutableListOf<String>()
        val fallbackHandler =
            object : UriHandler {
                override fun openUri(uri: String) {
                    fallbackOpened += uri
                }
            }

        // Backward compatibility: when pageWebUrl is null, falls back to baseWebUrl via onAnchorFallbackClick.
        val baseOnlyAnchorFallbacks = mutableListOf<String>()
        val baseOnlyLinks = mutableListOf<String>()
        val handlerWithBaseOnly =
            createMarkdownUriHandler(
                onLinkClick = { baseOnlyLinks += it },
                onUserClick = null,
                fallbackUriHandler = fallbackHandler,
                onAnchorClick = { false },
                onAnchorFallbackClick = { baseOnlyAnchorFallbacks += it },
                baseWebUrl = "https://github.com/xihale/lithub/blob/main/README.md",
            )
        handlerWithBaseOnly.openUri("#legacy-anchor")
        assertTrue(baseOnlyLinks.isEmpty())
        assertEquals(
            listOf("https://github.com/xihale/lithub/blob/main/README.md#legacy-anchor"),
            baseOnlyAnchorFallbacks,
        )

        // When onAnchorFallbackClick is null, falls back to fallbackUriHandler and still bypasses onLinkClick.
        val linksWithoutExternalOpener = mutableListOf<String>()
        val handlerWithoutExternalOpener =
            createMarkdownUriHandler(
                onLinkClick = { linksWithoutExternalOpener += it },
                onUserClick = null,
                fallbackUriHandler = fallbackHandler,
                onAnchorClick = { false },
                onAnchorFallbackClick = null,
                baseWebUrl = "https://github.com/xihale/lithub/blob/HEAD/",
                pageWebUrl = "https://github.com/xihale/lithub/issues/42",
            )
        handlerWithoutExternalOpener.openUri("#issue-footnote")
        assertTrue(linksWithoutExternalOpener.isEmpty())
        assertEquals(
            listOf("https://github.com/xihale/lithub/issues/42#issue-footnote"),
            fallbackOpened,
        )

        // Unmatched anchor without pageWebUrl or baseWebUrl: dropped safely without passing bare #anchor.
        val openedWithoutBase = mutableListOf<String>()
        val fallbacksWithoutBase = mutableListOf<String>()
        val handlerWithoutBase =
            createMarkdownUriHandler(
                onLinkClick = { openedWithoutBase += it },
                onUserClick = null,
                fallbackUriHandler = fallbackHandler,
                onAnchorClick = { false },
                onAnchorFallbackClick = { fallbacksWithoutBase += it },
                baseWebUrl = null,
                pageWebUrl = null,
            )
        handlerWithoutBase.openUri("#missing")
        handlerWithoutBase.openUri("#")
        assertTrue(openedWithoutBase.isEmpty())
        assertTrue(fallbacksWithoutBase.isEmpty())
        assertEquals(1, fallbackOpened.size)
    }

    @Test
    fun `preprocessProseChunk autolinks issue refs while preserving code, links, urls, and hex colors`() {
        val baseWebUrl = "https://github.com/xihale/lithub/blob/main/"
        val md =
            """
            Fixes #42, closes GH-99, and relates to octocat/hello-world#123.
            Also in parens (#7) and lowercase gh-12.
            Already linked [#42](https://github.com/xihale/lithub/issues/42) and [See #55](https://example.com).
            Bare URL https://example.com/docs#123 stays intact.
            Hex colors #fff, #123abc, #000000, #123456, and #12345678 stay plain text.
            HTML entity &#39; and invalid #0 or foo#42 stay plain text.
            Inline code `#42`, `GH-99`, and `octocat/hello-world#123` stay plain text.

            ```kotlin
            // Fenced code #42, GH-99, octocat/hello-world#123
            val color = "#123456"
            ```
            """.trimIndent()

        val content =
            (
                preprocessGitHubMarkdownSections(
                    rawMarkdown = md,
                    baseWebUrl = baseWebUrl,
                ).single() as MarkdownSection.Content
            ).markdown

        assertTrue(content.contains("Fixes [#42](https://github.com/xihale/lithub/issues/42)"))
        assertTrue(content.contains("closes [GH-99](https://github.com/xihale/lithub/issues/99)"))
        assertTrue(
            content.contains("relates to [octocat/hello-world#123](https://github.com/octocat/hello-world/issues/123)"),
        )
        assertTrue(content.contains("([#7](https://github.com/xihale/lithub/issues/7))"))
        assertTrue(content.contains("lowercase [gh-12](https://github.com/xihale/lithub/issues/12)"))

        // Protected spans remain untouched.
        assertTrue(
            content.contains(
                "Already linked [#42](https://github.com/xihale/lithub/issues/42) and [See #55](https://example.com).",
            ),
        )
        assertTrue(content.contains("Bare URL https://example.com/docs#123 stays intact."))
        assertTrue(content.contains("Hex colors #fff, #123abc, #000000, #123456, and #12345678 stay plain text."))
        assertTrue(content.contains("HTML entity ' and invalid #0 or foo#42 stay plain text."))
        assertTrue(content.contains("Inline code `#42`, `GH-99`, and `octocat/hello-world#123` stay plain text."))
        assertTrue(content.contains("// Fenced code #42, GH-99, octocat/hello-world#123"))
    }

    @Test
    fun `preprocessProseChunk leaves repo-local issue references plain when no repository context exists`() {
        val md = "See #123 and GH-45 in bio, or cross-repo octocat/hello-world#99."
        val content = (preprocessGitHubMarkdownSections(rawMarkdown = md).single() as MarkdownSection.Content).markdown

        assertTrue(content.contains("See #123 and GH-45 in bio"))
        assertFalse(content.contains("[#123]"))
        assertFalse(content.contains("[GH-45]"))
        assertTrue(content.contains("[octocat/hello-world#99](https://github.com/octocat/hello-world/issues/99)"))
    }

    @Test
    fun `appendSplitSections keeps leading and consecutive html anchors attached to following content`() {
        val md =
            """
            <a name="leading-anchor"></a>
            ## Leading Heading
            Body under leading heading.

            <a name="first-anchor"></a>
            <a id="second-anchor"></a>

            <a name="third-anchor"></a>
            ### Combined Heading
            Body under combined heading.

            <a name="para-anchor-one"></a>
            <a id="para-anchor-two"></a>
            Standalone anchored paragraph.
            """.trimIndent()

        val sections = preprocessGitHubMarkdownSections(md)
        val contentSections = sections.filterIsInstance<MarkdownSection.Content>()
        assertEquals(3, contentSections.size)

        assertTrue(contentSections[0].anchorIds.contains("leading-anchor"))
        assertTrue(contentSections[0].anchorIds.contains("leading-heading"))
        assertTrue(contentSections[0].markdown.startsWith("## Leading Heading"))

        assertTrue(contentSections[1].anchorIds.containsAll(listOf("first-anchor", "second-anchor", "third-anchor")))
        assertTrue(contentSections[1].anchorIds.contains("combined-heading"))
        assertTrue(contentSections[1].markdown.startsWith("### Combined Heading"))

        assertTrue(contentSections[2].anchorIds.containsAll(listOf("para-anchor-one", "para-anchor-two")))
        assertEquals("Standalone anchored paragraph.", contentSections[2].markdown)

        contentSections.forEach { section ->
            assertFalse(section.markdown.contains("LITHUB_ANCHOR"))
        }
    }

    @Test
    fun `appendSplitSections resets non-anchor state across github alerts including anchor-only preludes`() {
        val md =
            """
            <a name="before-alert"></a>
            > [!NOTE]
            > First alert body.

            <a name="after-first-alert"></a>
            ## Heading After First Alert
            Some regular body text before second alert.

            > [!TIP]
            > Second alert body.

            <a name="after-second-alert"></a>
            <a id="after-second-alert-extra"></a>
            ## Heading After Second Alert
            Final paragraph.
            """.trimIndent()

        val sections = preprocessGitHubMarkdownSections(md)
        assertEquals(5, sections.size)

        val anchorPrelude = sections[0] as MarkdownSection.Content
        assertEquals("", anchorPrelude.markdown)
        assertEquals(listOf("before-alert"), anchorPrelude.anchorIds)

        val firstAlert = sections[1] as MarkdownSection.Alert
        assertEquals(GitHubAlertType.NOTE, firstAlert.type)
        assertEquals("First alert body.", firstAlert.body)

        val middleContent = sections[2] as MarkdownSection.Content
        assertTrue(middleContent.anchorIds.containsAll(listOf("after-first-alert", "heading-after-first-alert")))
        assertTrue(middleContent.markdown.startsWith("## Heading After First Alert"))

        val secondAlert = sections[3] as MarkdownSection.Alert
        assertEquals(GitHubAlertType.TIP, secondAlert.type)
        assertEquals("Second alert body.", secondAlert.body)

        val finalContent = sections[4] as MarkdownSection.Content
        assertTrue(
            finalContent.anchorIds.containsAll(
                listOf("after-second-alert", "after-second-alert-extra", "heading-after-second-alert"),
            ),
        )
        assertTrue(finalContent.markdown.startsWith("## Heading After Second Alert"))
    }

    @Test
    fun `appendSplitSections keeps large anchored tables and ordered lists unsplit in linear time`() {
        preprocessGitHubMarkdownSections("<a name=\"warmup\"></a>\n| A | B |\n| --- | --- |\n| 1 | 2 |")

        val anchoredTable =
            buildString {
                appendLine("""<a name="large-anchored-table"></a>""")
                appendLine("| Col A | Col B |")
                appendLine("| --- | --- |")
                repeat(4_000) { idx ->
                    appendLine("| Row $idx value with padding text | More padding text for row $idx |")
                }
            }.trim()

        val tableStartNs = System.nanoTime()
        val tableSections = preprocessGitHubMarkdownSections(anchoredTable)
        val tableElapsedMs = (System.nanoTime() - tableStartNs) / 1_000_000L
        assertEquals(1, tableSections.size)
        val tableSection = tableSections.single() as MarkdownSection.Content
        assertTrue(tableSection.anchorIds.contains("large-anchored-table"))
        assertFalse(tableSection.markdown.contains("LITHUB_ANCHOR"))
        assertTrue(
            "4,000-row anchored table took ${tableElapsedMs}ms (expected < 2000ms)",
            tableElapsedMs < 2_000L,
        )

        val anchoredList =
            buildString {
                appendLine("""<a name="large-anchored-list"></a>""")
                repeat(2_000) { idx ->
                    appendLine("${idx + 1}. Ordered item ${idx + 1} with descriptive text exceeding split thresholds.")
                }
            }.trim()

        val listStartNs = System.nanoTime()
        val listSections = preprocessGitHubMarkdownSections(anchoredList)
        val listElapsedMs = (System.nanoTime() - listStartNs) / 1_000_000L
        assertEquals(1, listSections.size)
        val listSection = listSections.single() as MarkdownSection.Content
        assertTrue(listSection.anchorIds.contains("large-anchored-list"))
        assertFalse(listSection.markdown.contains("LITHUB_ANCHOR"))
        assertTrue(
            "2,000-item anchored ordered list took ${listElapsedMs}ms (expected < 2000ms)",
            listElapsedMs < 2_000L,
        )
    }

    @Test
    fun `commit blobBaseUrl resolves relative links and enables repo-local issue autolinks`() {
        val sha = "0d5400d3abcdef1234567890"
        val commitBlobBase = "https://github.com/xihale/lithub/blob/$sha/"
        val md = "See [Guide](docs/guide.md), [Root](/README.md), #123, and GH-456."

        val sections =
            preprocessGitHubMarkdownSections(
                rawMarkdown = md,
                baseWebUrl = commitBlobBase,
            )
        val content = (sections.single() as MarkdownSection.Content).markdown
        assertTrue(content.contains("[Guide](https://github.com/xihale/lithub/blob/$sha/docs/guide.md)"))
        assertTrue(content.contains("[Root](https://github.com/xihale/lithub/blob/$sha/README.md)"))
        assertTrue(content.contains("[#123](https://github.com/xihale/lithub/issues/123)"))
        assertTrue(content.contains("[GH-456](https://github.com/xihale/lithub/issues/456)"))
    }

    @Test
    fun `null baseWebUrl skips repo-local issue autolinks and leaves relative paths unresolved`() {
        val md = "See [Guide](docs/guide.md), #123, and GH-456."

        val sections =
            preprocessGitHubMarkdownSections(
                rawMarkdown = md,
                baseWebUrl = null,
            )
        val content = (sections.single() as MarkdownSection.Content).markdown
        assertTrue(content.contains("[Guide](docs/guide.md)"))
        assertFalse(content.contains("https://github.com/"))
    }

    @Test
    fun `preprocessGitHubMarkdownSections autolinks issues and relative links on configured GHES host`() {
        val ghes = "https://git.corp.example/"
        val sections =
            preprocessGitHubMarkdownSections(
                rawMarkdown = "Fixes #42 and acme/other#7 and [guide](docs/guide.md)",
                baseRawImageUrl = "https://git.corp.example/acme/service/raw/main/",
                baseWebUrl = "https://git.corp.example/acme/service/blob/main/",
                webBaseUrl = ghes,
            )
        val content = sections.single() as MarkdownSection.Content
        assertTrue(content.markdown.contains("[#42](https://git.corp.example/acme/service/issues/42)"))
        assertTrue(content.markdown.contains("[acme/other#7](https://git.corp.example/acme/other/issues/7)"))
        assertTrue(content.markdown.contains("[guide](https://git.corp.example/acme/service/blob/main/docs/guide.md)"))
    }

    @Test
    fun `autolinkGitHubIssueReferences returns early without scanning when no issue candidate exists`() {
        val repoContext = "xihale" to "lithub"
        val headingOnly = "# Heading\n## Subheading\n### Section with gh-pages, #0, gh-0, and #abc"
        assertSame(headingOnly, autolinkGitHubIssueReferences(headingOnly, repoContext))

        val adversarialHeadingOnly = "# Heading\n" + "<\n".repeat(10_000) + "[".repeat(10_000)
        val startNs = System.nanoTime()
        val result = autolinkGitHubIssueReferences(adversarialHeadingOnly, repoContext)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        assertSame(adversarialHeadingOnly, result)
        assertTrue("Heading-only early exit took ${elapsedMs}ms (expected < 50ms)", elapsedMs < 50.0)
    }

    @Test
    fun `autolinkGitHubIssueReferences preserves nested, broken, escaped links, urls, and angle tags`() {
        val repoContext = "xihale" to "lithub"
        val issue12 = "[#12](https://github.com/xihale/lithub/issues/12)"
        val issue34 = "[#34](https://github.com/xihale/lithub/issues/34)"
        val issue45 = "[#45](https://github.com/xihale/lithub/issues/45)"
        val issue56 = "[#56](https://github.com/xihale/lithub/issues/56)"

        assertEquals(
            "[outer $issue12 [inner #34](https://example.com)",
            autolinkGitHubIssueReferences("[outer #12 [inner #34](https://example.com)", repoContext),
        )

        val nestedValid = "[outer #12 [inner #34](https://example.com)](https://example.org)"
        assertEquals(nestedValid, autolinkGitHubIssueReferences(nestedValid, repoContext))

        val badgeLink = "[![alt #12](https://img.example/a.png)](https://example.com/#34)"
        assertEquals(badgeLink, autolinkGitHubIssueReferences(badgeLink, repoContext))

        assertEquals(
            "[a $issue12]([b #34](https://example.com)",
            autolinkGitHubIssueReferences("[a #12]([b #34](https://example.com)", repoContext),
        )
        assertEquals(
            "![outer $issue12 ![inner #34](https://example.com/img.png)",
            autolinkGitHubIssueReferences("![outer #12 ![inner #34](https://example.com/img.png)", repoContext),
        )
        assertEquals(
            "[foo \\[#12\\]](https://example.com) and $issue34",
            autolinkGitHubIssueReferences("[foo \\[#12\\]](https://example.com) and #34", repoContext),
        )
        assertEquals(
            "[foo #12](https://example.com/a\\)b) and $issue34",
            autolinkGitHubIssueReferences("[foo #12](https://example.com/a\\)b) and #34", repoContext),
        )
        assertEquals(
            """<a href="#123">See $issue45</a>""",
            autolinkGitHubIssueReferences("""<a href="#123">See #45</a>""", repoContext),
        )
        assertEquals(
            "a < $issue12\nb < $issue34",
            autolinkGitHubIssueReferences("a < #12\nb < #34", repoContext),
        )
        assertEquals(
            "(http://example.com/#12) [HTTPS://example.com/#34] $issue56",
            autolinkGitHubIssueReferences("(http://example.com/#12) [HTTPS://example.com/#34] #56", repoContext),
        )
    }

    @Test
    fun `autolinkGitHubIssueReferences scales linearly on adversarial unclosed brackets`() {
        val repoContext = "xihale" to "lithub"
        val expectedLink = "[#42](https://github.com/xihale/lithub/issues/42)"

        repeat(20) {
            autolinkGitHubIssueReferences("<\n".repeat(64) + "[".repeat(64) + "[a](".repeat(32) + " #42", repoContext)
        }

        fun measureMedianMs(input: String): Double {
            val samplesNs =
                LongArray(5) {
                    val startNs = System.nanoTime()
                    val result = autolinkGitHubIssueReferences(input, repoContext)
                    val elapsedNs = System.nanoTime() - startNs
                    assertTrue(result.endsWith(expectedLink))
                    elapsedNs
                }
            samplesNs.sort()
            return samplesNs[samplesNs.size / 2] / 1_000_000.0
        }

        val anglesMultiline10kMs = measureMedianMs("<\n".repeat(10_000) + "#42")
        val anglesSingleLine10kMs = measureMedianMs("<".repeat(10_000) + " #42")
        val brackets10kMs = measureMedianMs("[".repeat(10_000) + " #42")
        val brokenLinks10kMs = measureMedianMs("[a](".repeat(2_500) + " #42")

        assertTrue("10k unclosed '<' across lines took ${anglesMultiline10kMs}ms", anglesMultiline10kMs < 100.0)
        assertTrue("10k unclosed '<' on one line took ${anglesSingleLine10kMs}ms", anglesSingleLine10kMs < 100.0)
        assertTrue("10k unclosed '[' on one line took ${brackets10kMs}ms", brackets10kMs < 100.0)
        assertTrue("10k unclosed '[a](' on one line took ${brokenLinks10kMs}ms", brokenLinks10kMs < 100.0)
    }

    @Test
    fun `autolinkGitHubIssueReferences preserves nested links and broken outer links containing valid inner links`() {
        val repo = "xihale" to "lithub"
        val issueUrl = "https://github.com/xihale/lithub/issues"

        // Broken outer bracket containing a valid inner link: inner link stays protected, outer refs autolink.
        assertEquals(
            "[outer [#10]($issueUrl/10) [inner #11](https://example.com/#12) and [#13]($issueUrl/13)",
            autolinkGitHubIssueReferences(
                input = "[outer #10 [inner #11](https://example.com/#12) and #13",
                repoContext = repo,
            ),
        )

        // Nested valid link: entire outer link stays protected, trailing ref autolinks.
        assertEquals(
            "[outer #10 [inner #11](https://example.com/#12)](https://example.com/#14) and [#15]($issueUrl/15)",
            autolinkGitHubIssueReferences(
                input = "[outer #10 [inner #11](https://example.com/#12)](https://example.com/#14) and #15",
                repoContext = repo,
            ),
        )

        // Nested badge image link: [![alt](img)](url) stays protected.
        assertEquals(
            "[![badge #1](https://img.example.com/#2)](https://example.com/#3) fixes [#4]($issueUrl/4)",
            autolinkGitHubIssueReferences(
                input = "[![badge #1](https://img.example.com/#2)](https://example.com/#3) fixes #4",
                repoContext = repo,
            ),
        )

        // Unclosed outer paren containing a valid inner link: [a]([b](c)
        assertEquals(
            "[a [#1]($issueUrl/1)]([b #2](https://example.com/#3) and [#4]($issueUrl/4)",
            autolinkGitHubIssueReferences(
                input = "[a #1]([b #2](https://example.com/#3) and #4",
                repoContext = repo,
            ),
        )

        // Unclosed image prefix containing a valid inner link: ![unclosed [alt](img)
        assertEquals(
            "![unclosed [#5]($issueUrl/5) [alt #6](https://example.com/#7) and [#8]($issueUrl/8)",
            autolinkGitHubIssueReferences(
                input = "![unclosed #5 [alt #6](https://example.com/#7) and #8",
                repoContext = repo,
            ),
        )
    }

    @Test
    fun `autolinkGitHubIssueReferences preserves escaped delimiters, angle tags, and bare URL boundaries`() {
        val repo = "xihale" to "lithub"
        val issueUrl = "https://github.com/xihale/lithub/issues"

        // Escaped brackets and parens inside links remain protected.
        assertEquals(
            """[foo \] #20](https://example.com/#21) [bar \[ #22](https://example.com/a\)#23) [#24]($issueUrl/24)""",
            autolinkGitHubIssueReferences(
                input = """[foo \] #20](https://example.com/#21) [bar \[ #22](https://example.com/a\)#23) #24""",
                repoContext = repo,
            ),
        )

        // Escaped backslash before closing bracket still closes the link.
        assertEquals(
            """[foo #25 \\](https://example.com/#26) [#27]($issueUrl/27)""",
            autolinkGitHubIssueReferences(
                input = """[foo #25 \\](https://example.com/#26) #27""",
                repoContext = repo,
            ),
        )

        // Angle-bracket HTML tags stay protected while unclosed '<' does not swallow refs on same or next line.
        assertEquals(
            """<a href="#123"> [#45]($issueUrl/45)""",
            autolinkGitHubIssueReferences(
                input = """<a href="#123"> #45""",
                repoContext = repo,
            ),
        )
        assertEquals(
            "a < b [#12]($issueUrl/12)\nc > d [#34]($issueUrl/34)",
            autolinkGitHubIssueReferences(
                input = "a < b #12\nc > d #34",
                repoContext = repo,
            ),
        )

        // Bare HTTP/HTTPS URLs stop at whitespace, ')', '>', and ']'.
        assertEquals(
            "(https://example.com/p#1) [http://example.com/q#2] [#3]($issueUrl/3)",
            autolinkGitHubIssueReferences(
                input = "(https://example.com/p#1) [http://example.com/q#2] #3",
                repoContext = repo,
            ),
        )
    }

    @Test
    fun `autolinkGitHubIssueReferences returns early on headings and non-issue hash or gh prefixes`() {
        val repo = "xihale" to "lithub"
        val headingOnly =
            buildString {
                appendLine("# Overview")
                appendLine("## Section with #0, #fff, gh-0, and gh-pages")
                appendLine("[".repeat(10_000))
                repeat(2_000) { appendLine("value < threshold") }
            }
        val startNs = System.nanoTime()
        val result = autolinkGitHubIssueReferences(headingOnly, repo)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertEquals(headingOnly, result)
        assertTrue("Heading-only input should return the exact same String instance", result === headingOnly)
        assertTrue("Heading-only early exit took ${elapsedMs}ms (expected < 50ms)", elapsedMs < 50L)
    }

    @Test
    fun `autolinkGitHubIssueReferences scales linearly on adversarial unclosed brackets and angle brackets`() {
        val repo = "xihale" to "lithub"
        // Warm up JIT before timing.
        autolinkGitHubIssueReferences("Warmup #1 [a](b) <c>", repo)

        val unclosedAngles2k = "<\n".repeat(1_024) + "#1"
        val unclosedAngles10k = "<\n".repeat(10_000) + "#1"
        val unclosedAnglesSameLine10k = "<".repeat(10_000) + " #1"
        val unclosedBrackets2k = "[".repeat(2_048) + " #1"
        val unclosedBrackets10k = "[".repeat(10_000) + " #1"
        val unclosedLinkParens10k = "[a](".repeat(2_500) + " #1"

        val angles2kStartNs = System.nanoTime()
        val angles2kOut = autolinkGitHubIssueReferences(unclosedAngles2k, repo)
        val angles2kMs = (System.nanoTime() - angles2kStartNs) / 1_000_000L

        val angles10kStartNs = System.nanoTime()
        val angles10kOut = autolinkGitHubIssueReferences(unclosedAngles10k, repo)
        val angles10kMs = (System.nanoTime() - angles10kStartNs) / 1_000_000L

        val anglesSameLine10kStartNs = System.nanoTime()
        val anglesSameLine10kOut = autolinkGitHubIssueReferences(unclosedAnglesSameLine10k, repo)
        val anglesSameLine10kMs = (System.nanoTime() - anglesSameLine10kStartNs) / 1_000_000L

        val brackets2kStartNs = System.nanoTime()
        val brackets2kOut = autolinkGitHubIssueReferences(unclosedBrackets2k, repo)
        val brackets2kMs = (System.nanoTime() - brackets2kStartNs) / 1_000_000L

        val brackets10kStartNs = System.nanoTime()
        val brackets10kOut = autolinkGitHubIssueReferences(unclosedBrackets10k, repo)
        val brackets10kMs = (System.nanoTime() - brackets10kStartNs) / 1_000_000L

        val parens10kStartNs = System.nanoTime()
        val parens10kOut = autolinkGitHubIssueReferences(unclosedLinkParens10k, repo)
        val parens10kMs = (System.nanoTime() - parens10kStartNs) / 1_000_000L

        val expectedTail = "[#1](https://github.com/xihale/lithub/issues/1)"
        assertTrue(angles2kOut.endsWith(expectedTail))
        assertTrue(angles10kOut.endsWith(expectedTail))
        assertTrue(anglesSameLine10kOut.endsWith(expectedTail))
        assertTrue(brackets2kOut.endsWith(expectedTail))
        assertTrue(brackets10kOut.endsWith(expectedTail))
        assertTrue(parens10kOut.endsWith(expectedTail))

        assertTrue(
            "2k unclosed '<' took ${angles2kMs}ms (expected < 100ms)",
            angles2kMs < 100L,
        )
        assertTrue(
            "10k unclosed '<' across lines took ${angles10kMs}ms (expected < 250ms)",
            angles10kMs < 250L,
        )
        assertTrue(
            "10k unclosed '<' on one line took ${anglesSameLine10kMs}ms (expected < 250ms)",
            anglesSameLine10kMs < 250L,
        )
        assertTrue(
            "2k unclosed '[' took ${brackets2kMs}ms (expected < 100ms)",
            brackets2kMs < 100L,
        )
        assertTrue(
            "10k unclosed '[' took ${brackets10kMs}ms (expected < 250ms)",
            brackets10kMs < 250L,
        )
        assertTrue(
            "10k unclosed '[a](' took ${parens10kMs}ms (expected < 250ms)",
            parens10kMs < 250L,
        )
    }

    @Test
    fun `decodeHtmlEntities decodes all 22 named and numeric entities in one pass without double-unescaping`() {
        val cases =
            listOf(
                "&nbsp;" to " ",
                "&mdash;" to "\u2014",
                "&ndash;" to "\u2013",
                "&hellip;" to "\u2026",
                "&lsquo;" to "\u2018",
                "&rsquo;" to "\u2019",
                "&ldquo;" to "\u201C",
                "&rdquo;" to "\u201D",
                "&bull;" to "\u2022",
                "&middot;" to "\u00B7",
                "&copy;" to "\u00A9",
                "&reg;" to "\u00AE",
                "&trade;" to "\u2122",
                "&times;" to "\u00D7",
                "&rarr;" to "\u2192",
                "&larr;" to "\u2190",
                "&quot;" to "\"",
                "&apos;" to "'",
                "&#39;" to "'",
                "&lt;" to "<",
                "&gt;" to ">",
                "&amp;" to "&",
                "&#65;&#x42;&#x2713;&#x1F680;" to "AB\u2713\uD83D\uDE80",
                "&amp;lt;div&amp;gt; &amp;amp; &amp;#39;" to "&lt;div&gt; &amp; &#39;",
                "a & b &lt; c && d &amp; e" to "a & b < c && d & e",
                "&a&lt;&gt;" to "&a<>",
                "&#0; &#x0; &#x110000; &#99999999; &#X2713; &unknown;" to
                    "&#0; &#x0; &#x110000; &#99999999; &#X2713; &unknown;",
            )
        for ((input, expected) in cases) {
            assertEquals("Failed for input: $input", expected, decodeHtmlEntities(input))
        }
    }

    @Test
    fun `decodeHtmlEntities returns exact same string reference when no valid entity is decoded`() {
        val unchangedInputs =
            listOf(
                "Plain prose with no ampersands at all",
                "if (a && b && c) return x & y",
                "https://github.com/xihale/lithub/issues?q=is%3Aissue&state=open&sort=updated",
                "a & b; &unknown; &123; &; &a; &lt &#0; &#x0; &#x110000; &#99999999;",
            )
        for (input in unchangedInputs) {
            val decoded = decodeHtmlEntities(input)
            assertSame("Expected original String reference for: $input", input, decoded)
        }
    }

    @Test
    fun `inline-code-heavy prose preserves inline code while autolinking repo refs, mentions, links, and entities`() {
        val md =
            """
            Use `preprocessProseChunk` && `decodeHtmlEntities` for #42 and xihale/lithub#99 (GH-7).
            Keep `<img src="a.png">`, `@ignored`, `#999`, and `&lt;tag&gt;` untouched inside code.
            Check [Guide](docs/guide.md), ![Icon](assets/icon.png), @octocat, and https://example.com?a=1&b=2.
            Escaped: &amp;lt;div&amp;gt; and D&#39;s &#x2713;.



            Final paragraph after excess blank lines.
            """.trimIndent()

        val sections =
            preprocessGitHubMarkdownSections(
                rawMarkdown = md,
                baseRawImageUrl = "https://raw.githubusercontent.com/xihale/lithub/main/",
                baseWebUrl = "https://github.com/xihale/lithub/blob/main/",
            )
        val content = (sections.single() as MarkdownSection.Content).markdown
        assertTrue(content.contains("`preprocessProseChunk` && `decodeHtmlEntities`"))
        assertTrue(content.contains("[#42](https://github.com/xihale/lithub/issues/42)"))
        assertTrue(content.contains("[xihale/lithub#99](https://github.com/xihale/lithub/issues/99)"))
        assertTrue(content.contains("[GH-7](https://github.com/xihale/lithub/issues/7)"))
        assertTrue(content.contains("`<img src=\"a.png\">`"))
        assertTrue(content.contains("`@ignored`"))
        assertTrue(content.contains("`#999`"))
        assertTrue(content.contains("`&lt;tag&gt;`"))
        assertTrue(content.contains("[Guide](https://github.com/xihale/lithub/blob/main/docs/guide.md)"))
        assertTrue(content.contains("![Icon](https://raw.githubusercontent.com/xihale/lithub/main/assets/icon.png)"))
        assertTrue(content.contains("[@octocat](lithub-user://octocat)"))
        assertTrue(content.contains("https://example.com?a=1&b=2"))
        assertTrue(content.contains("Escaped: &lt;div&gt; and D's \u2713."))
        assertFalse(content.contains("\n\n\n"))
    }

    private fun buildBenchmarkShortComment(): String =
        buildString {
            append("Reviewed `LitHubMarkdown.kt` and `rememberParsedMarkdown` for #142. ")
            append("When `markdown.length <= 2048` && `isDark == false`, `preprocessProseChunk` ")
            append("splits prose around `transformOutsideInlineCode`, `extractGitHubRepoContext`, ")
            append("`decodeHtmlEntities`, `autolinkGitHubIssueReferences`, and `GitHubEmoji`. ")
            append("See https://example.com/search?q=markdown&sort=updated&order=desc&page=2 ")
            append("for query params && `a && b` checks. ")
            append("Also check `MD_IMAGE_REGEX`, `MD_LINK_REGEX`, `MENTION_REGEX`, `HTML_HR_REGEX`, ")
            append("`STANDALONE_BR_REGEX`, `HTML_PARAGRAPH_TAG_REGEX`, and `EXCESS_BLANK_LINES_REGEX` ")
            append("across `Content`, `Alert`, and `Details` sections. ")
            append("Related: xihale/lithub#99 and GH-77, cc @octocat. ")
            append("Note: `foo & bar` and plain text a & b && c & d have no entities.")
        }

    private fun buildBenchmarkLargeReadme(): String =
        buildString {
            appendLine("# LitHub &mdash; Android GitHub Client")
            appendLine()
            appendLine(
                "[![Build](https://img.shields.io/badge/build-passing-brightgreen.svg)]" +
                    "(https://github.com/xihale/lithub/actions)",
            )
            appendLine()
            repeat(24) { idx ->
                appendLine("## Section $idx &ndash; Overview")
                appendLine()
                appendLine(
                    "Module `feature-$idx` uses `rememberParsedMarkdown`, `preprocessProseChunk`, " +
                        "`decodeHtmlEntities`, and `resolveRelativeUrl` with query " +
                        "https://example.com/api?v=$idx&format=json&pretty=1 && flags.",
                )
                appendLine()
                appendLine(
                    "See [Guide $idx](docs/guide-$idx.md), ![Icon $idx](assets/icon-$idx.png), " +
                        "issue #${idx + 10}, and @octocat &bull; D&#39;s &#x2713; &amp;lt;tag&amp;gt;.",
                )
                appendLine()
                appendLine("```kotlin")
                appendLine("val ok$idx = a && b && url.contains(\"foo=1&bar=2\")")
                appendLine("```")
                appendLine()
            }
        }

    private fun legacyDecodeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        return input
            .replace("&nbsp;", " ")
            .replace("&mdash;", "\u2014")
            .replace("&ndash;", "\u2013")
            .replace("&hellip;", "\u2026")
            .replace("&lsquo;", "\u2018")
            .replace("&rsquo;", "\u2019")
            .replace("&ldquo;", "\u201C")
            .replace("&rdquo;", "\u201D")
            .replace("&bull;", "\u2022")
            .replace("&middot;", "\u00B7")
            .replace("&copy;", "\u00A9")
            .replace("&reg;", "\u00AE")
            .replace("&trade;", "\u2122")
            .replace("&times;", "\u00D7")
            .replace("&rarr;", "\u2192")
            .replace("&larr;", "\u2190")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
    }

    private fun measureMedianNs(
        warmup: Int,
        iterations: Int,
        block: () -> Any,
    ): Long {
        var sink: Any? = null
        repeat(warmup) { sink = block() }
        val samples = LongArray(iterations)
        for (i in 0 until iterations) {
            val start = System.nanoTime()
            sink = block()
            samples[i] = System.nanoTime() - start
        }
        assertNotNull(sink)
        samples.sort()
        return samples[iterations / 2]
    }

    @Test
    fun `benchmark markdown preprocessing on short inline-code comments, large READMEs, and raw ampersands`() {
        val baseRawUrl = "https://raw.githubusercontent.com/xihale/lithub/main/"
        val baseWebUrl = "https://github.com/xihale/lithub/blob/main/"
        val shortComment = buildBenchmarkShortComment()
        assertTrue("Short comment must be <= 2048 chars", shortComment.length <= 2_048)
        val largeReadme = buildBenchmarkLargeReadme()
        val rawAmpersandInputs =
            listOf(
                "https://github.com/xihale/lithub/issues?q=is%3Aissue&state=open&sort=updated&direction=desc",
                "if (a && b && c && d && e) return x & y & z",
                "plain text with a & b and c & d and no semicolons at all",
                "query?foo=1&bar=2; not an entity &unknown; &123; && done",
            )

        val shortCommentMedianUs =
            measureMedianNs(warmup = 40, iterations = 150) {
                preprocessGitHubMarkdownSections(shortComment, baseRawUrl, baseWebUrl)
            } / 1_000L
        val largeReadmeMedianUs =
            measureMedianNs(warmup = 15, iterations = 45) {
                preprocessGitHubMarkdownSections(largeReadme, baseRawUrl, baseWebUrl)
            } / 1_000L
        val legacyRawAmpMedianNs =
            measureMedianNs(warmup = 200, iterations = 500) {
                rawAmpersandInputs.fold("") { _, s -> legacyDecodeHtmlEntities(s) }
            }
        val singlePassRawAmpMedianNs =
            measureMedianNs(warmup = 200, iterations = 500) {
                rawAmpersandInputs.fold("") { _, s -> decodeHtmlEntities(s) }
            }

        println(
            "BENCHMARK_RESULT shortCommentMedianUs=$shortCommentMedianUs " +
                "largeReadmeMedianUs=$largeReadmeMedianUs " +
                "legacyRawAmpMedianNs=$legacyRawAmpMedianNs " +
                "singlePassRawAmpMedianNs=$singlePassRawAmpMedianNs",
        )

        for (input in rawAmpersandInputs) {
            assertSame(input, decodeHtmlEntities(input))
        }
        assertTrue(
            "Expected single-pass raw-amp decode (${singlePassRawAmpMedianNs}ns) to be faster than " +
                "legacy 22-replace chain (${legacyRawAmpMedianNs}ns)",
            singlePassRawAmpMedianNs < legacyRawAmpMedianNs,
        )

        val shortContent =
            (
                preprocessGitHubMarkdownSections(shortComment, baseRawUrl, baseWebUrl)
                    .single() as MarkdownSection.Content
            ).markdown
        assertTrue(shortContent.contains("[#142](https://github.com/xihale/lithub/issues/142)"))
        assertTrue(shortContent.contains("[xihale/lithub#99](https://github.com/xihale/lithub/issues/99)"))
        assertTrue(shortContent.contains("[GH-77](https://github.com/xihale/lithub/issues/77)"))
        assertTrue(shortContent.contains("[@octocat](lithub-user://octocat)"))
        assertTrue(shortContent.contains("https://example.com/search?q=markdown&sort=updated&order=desc&page=2"))
    }
}
