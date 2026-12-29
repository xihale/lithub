package com.lithub.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueTemplateParserTest {
    @Test
    fun `parseConfigYml parses blank_issues_enabled and contact_links`() {
        val raw =
            """
            blank_issues_enabled: false
            contact_links:
              - name: GitHub Discussions
                url: https://github.com/xihale/lithub/discussions
                about: Ask questions and discuss ideas
              - name: Security Policy
                url: https://github.com/xihale/lithub/security
                about: Report vulnerabilities privately
            """.trimIndent()

        val config = IssueTemplateParser.parseConfigYml(raw)

        assertFalse(config.blankIssuesEnabled)
        assertEquals(2, config.contactLinks.size)
        assertEquals("GitHub Discussions", config.contactLinks[0].name)
        assertEquals("https://github.com/xihale/lithub/discussions", config.contactLinks[0].url)
        assertEquals("Ask questions and discuss ideas", config.contactLinks[0].about)
    }

    @Test
    fun `parseConfigYml defaults blankIssuesEnabled to true on empty or malformed input`() {
        assertTrue(IssueTemplateParser.parseConfigYml("").blankIssuesEnabled)
        assertTrue(IssueTemplateParser.parseConfigYml(":::invalid").blankIssuesEnabled)
    }

    @Test
    fun `parseMarkdownTemplate extracts frontmatter with list and csv labels and assignees`() {
        val raw =
            """
            ---
            name: Bug report
            about: Report a reproducible crash or defect
            title: "[Bug]: "
            labels: bug, needs-triage
            assignees:
              - "@octocat"
              - hubot
            ---

            ### Describe the bug
            Steps to reproduce...
            """.trimIndent()

        val parsed =
            IssueTemplateParser.parseMarkdownTemplate(
                fileName = "bug_report.md",
                path = ".github/ISSUE_TEMPLATE/bug_report.md",
                raw = raw,
            )

        assertEquals("Bug report", parsed.name)
        assertEquals("Report a reproducible crash or defect", parsed.about)
        assertEquals("[Bug]: ", parsed.title)
        assertEquals(listOf("bug", "needs-triage"), parsed.labels)
        assertEquals(listOf("octocat", "hubot"), parsed.assignees)
        assertEquals("### Describe the bug\nSteps to reproduce...", parsed.body)
    }

    @Test
    fun `parseMarkdownTemplate falls back to beautified filename when frontmatter is absent`() {
        val raw = "## Feature Request\nDescribe your idea."
        val parsed =
            IssueTemplateParser.parseMarkdownTemplate(
                fileName = "feature_request.md",
                path = ".github/ISSUE_TEMPLATE/feature_request.md",
                raw = raw,
            )

        assertEquals("Feature request", parsed.name)
        assertEquals("", parsed.title)
        assertEquals(raw, parsed.body)
        assertTrue(parsed.labels.isEmpty())
    }

    @Test
    fun `parseYamlFormTemplate parses all five GitHub form element types`() {
        val raw =
            """
            name: Bug Report
            description: File a bug report
            title: "[Bug]: "
            labels: ["bug", "triage"]
            assignees:
              - "@alice"
            body:
              - type: markdown
                attributes:
                  value: Thanks for taking the time to fill out this bug report!
              - type: input
                id: version
                attributes:
                  label: App Version
                  description: Which version are you running?
                  placeholder: "0.1.0"
                validations:
                  required: true
              - type: textarea
                id: logs
                attributes:
                  label: Relevant log output
                  render: shell
                validations:
                  required: false
              - type: dropdown
                id: os
                attributes:
                  label: Android Version
                  options:
                    - Android 14
                    - Android 15
                    - Android 16
                  default: 1
                validations:
                  required: true
              - type: checkboxes
                id: terms
                attributes:
                  label: Code of Conduct
                  options:
                    - label: I agree to follow the Code of Conduct
                      required: true
                    - label: I searched existing issues
                      required: false
            """.trimIndent()

        val result =
            IssueTemplateParser.parseYamlFormTemplate(
                fileName = "bug_report.yml",
                path = ".github/ISSUE_TEMPLATE/bug_report.yml",
                raw = raw,
            )

        assertTrue(result is IssueTemplate.YamlForm)
        val form = result as IssueTemplate.YamlForm
        assertEquals("Bug Report", form.name)
        assertEquals("File a bug report", form.description)
        assertEquals("[Bug]: ", form.title)
        assertEquals(listOf("bug", "triage"), form.labels)
        assertEquals(listOf("alice"), form.assignees)
        assertEquals(5, form.elements.size)

        assertTrue(form.elements[0] is IssueFormElement.MarkdownText)
        assertTrue(form.elements[1] is IssueFormElement.Input)
        assertTrue(form.elements[2] is IssueFormElement.Textarea)
        val dropdown = form.elements[3] as IssueFormElement.Dropdown
        assertEquals(1, dropdown.defaultIndex)
        assertEquals(listOf("Android 14", "Android 15", "Android 16"), dropdown.options)
        val checkboxes = form.elements[4] as IssueFormElement.Checkboxes
        assertEquals(2, checkboxes.options.size)
        assertTrue(checkboxes.options[0].required)
        assertFalse(checkboxes.options[1].required)
    }

    @Test
    fun `validateYamlForm and serializeYamlFormToMarkdown enforce required fields and format output`() {
        val elements =
            listOf(
                IssueFormElement.MarkdownText(fieldKey = "intro", value = "Welcome"),
                IssueFormElement.Input(fieldKey = "version", label = "Version", required = true),
                IssueFormElement.Textarea(fieldKey = "logs", label = "Logs", render = "shell", required = false),
                IssueFormElement.Dropdown(
                    fieldKey = "os",
                    label = "OS",
                    options = listOf("Android 15", "Android 16"),
                    defaultIndex = 1,
                    required = true,
                ),
                IssueFormElement.Checkboxes(
                    fieldKey = "terms",
                    label = "Checklist",
                    options =
                        listOf(
                            IssueFormCheckboxOption(label = "Agree", required = true),
                            IssueFormCheckboxOption(label = "Optional", required = false),
                        ),
                ),
            )

        val initial = IssueTemplateParser.initialFormValues(elements)
        assertEquals(listOf("Android 16"), initial.dropdownSelections["os"])

        val initialErrors = IssueTemplateParser.validateYamlForm(elements, initial)
        assertEquals(setOf("version", "terms"), initialErrors)

        val filled =
            initial.copy(
                textValues =
                    initial.textValues +
                        mapOf(
                            "version" to "1.2.3",
                            "logs" to "E/App: crash",
                        ),
                checkboxSelections = mapOf("terms" to setOf(0)),
            )
        assertTrue(IssueTemplateParser.validateYamlForm(elements, filled).isEmpty())

        val markdown = IssueTemplateParser.serializeYamlFormToMarkdown(elements, filled)
        val expected =
            """
            ### Version

            1.2.3

            ### Logs

            ```shell
            E/App: crash
            ```

            ### OS

            Android 16

            ### Checklist

            - [x] Agree
            - [ ] Optional
            """.trimIndent()
        assertEquals(expected, markdown)
    }

    @Test
    fun `parseYamlFormTemplate returns Malformed with typed reasons for invalid templates`() {
        val broken = "name: [unterminated\nbody:\n  - type: input"
        val syntaxResult =
            IssueTemplateParser.parseYamlFormTemplate(
                fileName = "broken.yml",
                path = ".github/ISSUE_TEMPLATE/broken.yml",
                raw = broken,
            )

        assertTrue(syntaxResult is IssueTemplate.Malformed)
        val malformed = syntaxResult as IssueTemplate.Malformed
        assertEquals("broken.yml", malformed.fileName)
        assertEquals(broken, malformed.rawContent)
        assertEquals(IssueTemplateMalformedReason.INVALID_SYNTAX, malformed.reason)
        assertTrue(malformed.errorMessage.isNotBlank())

        val listRoot =
            IssueTemplateParser.parseYamlFormTemplate(
                fileName = "list.yml",
                path = ".github/ISSUE_TEMPLATE/list.yml",
                raw = "- not\n- a\n- map",
            ) as IssueTemplate.Malformed
        assertEquals(IssueTemplateMalformedReason.MISSING_TOP_LEVEL_MAPPING, listRoot.reason)

        val missingFields =
            IssueTemplateParser.parseYamlFormTemplate(
                fileName = "missing.yml",
                path = ".github/ISSUE_TEMPLATE/missing.yml",
                raw = "name: Only Name",
            ) as IssueTemplate.Malformed
        assertEquals(IssueTemplateMalformedReason.MISSING_REQUIRED_FIELDS, missingFields.reason)

        val unsupportedBody =
            IssueTemplateParser.parseYamlFormTemplate(
                fileName = "unsupported.yml",
                path = ".github/ISSUE_TEMPLATE/unsupported.yml",
                raw = "name: Bug\nbody:\n  - type: unknown_widget\n    attributes:\n      label: Nope",
            ) as IssueTemplate.Malformed
        assertEquals(IssueTemplateMalformedReason.UNSUPPORTED_BODY_ELEMENTS, unsupportedBody.reason)
    }

    @Test
    fun `rejects YAML collection aliases across config, markdown frontmatter, and YAML forms`() {
        val configWithAlias =
            """
            blank_issues_enabled: false
            contact_links:
              - &link
                name: Docs
                url: https://example.com
                about: Help
              - *link
            """.trimIndent()
        val config = IssueTemplateParser.parseConfigYml(configWithAlias)
        assertTrue(config.blankIssuesEnabled)
        assertTrue(config.contactLinks.isEmpty())

        val markdownWithAlias =
            """
            ---
            name: &a ["x", "y"]
            about: [*a, *a]
            ---

            Body content
            """.trimIndent()
        val markdown =
            IssueTemplateParser.parseMarkdownTemplate(
                fileName = "bug_report.md",
                path = ".github/ISSUE_TEMPLATE/bug_report.md",
                raw = markdownWithAlias,
            )
        assertEquals("Bug report", markdown.name)
        assertEquals("", markdown.about)
        assertEquals(markdownWithAlias, markdown.body)

        val formWithAlias =
            """
            name: Bug Report
            description: &a ["x", "x", "x"]
            title: &b [*a, *a, *a]
            body:
              - type: input
                attributes:
                  label: Summary
            """.trimIndent()
        val formResult =
            IssueTemplateParser.parseYamlFormTemplate(
                fileName = "alias_form.yml",
                path = ".github/ISSUE_TEMPLATE/alias_form.yml",
                raw = formWithAlias,
            )
        assertTrue(formResult is IssueTemplate.Malformed)
    }

    @Test
    fun `returns empty for non-scalar list and map values in config and markdown frontmatter`() {
        val configRaw =
            """
            blank_issues_enabled: false
            contact_links:
              - name: [not, scalar]
                url: https://example.com
                about: { nested: map }
              - name: Valid Link
                url: https://example.com/valid
                about: [nested, list]
            """.trimIndent()
        val config = IssueTemplateParser.parseConfigYml(configRaw)
        assertEquals(1, config.contactLinks.size)
        assertEquals("Valid Link", config.contactLinks[0].name)
        assertEquals("", config.contactLinks[0].about)

        val markdownRaw =
            """
            ---
            name: { nested: name }
            about: [nested, about]
            title: { nested: title }
            labels:
              - bug
              - [nested, label]
              - { key: value }
            ---

            Details
            """.trimIndent()
        val markdown =
            IssueTemplateParser.parseMarkdownTemplate(
                fileName = "custom_issue.md",
                path = ".github/ISSUE_TEMPLATE/custom_issue.md",
                raw = markdownRaw,
            )
        assertEquals("Custom issue", markdown.name)
        assertEquals("", markdown.about)
        assertEquals("", markdown.title)
        assertEquals(listOf("bug"), markdown.labels)
    }

    @Test
    fun `returns empty or null for non-scalar list and map values in YAML form fields`() {
        val formRaw =
            """
            name: Bug Report
            description: [nested, description]
            title: { nested: title }
            body:
              - type: input
                id: { nested: id }
                attributes:
                  label: Summary
                  description: [nested, field, desc]
                  placeholder: { nested: placeholder }
                  value: [nested, value]
              - type: dropdown
                id: os
                attributes:
                  label: OS
                  options:
                    - Android 15
                    - [nested, option]
                    - { key: value }
                  default: [0]
            """.trimIndent()
        val form =
            IssueTemplateParser.parseYamlFormTemplate(
                fileName = "non_scalar.yml",
                path = ".github/ISSUE_TEMPLATE/non_scalar.yml",
                raw = formRaw,
            ) as IssueTemplate.YamlForm

        assertEquals("Bug Report", form.name)
        assertEquals("", form.description)
        assertEquals("", form.title)
        assertEquals(2, form.elements.size)

        val input = form.elements[0] as IssueFormElement.Input
        assertNull(input.id)
        assertEquals("", input.description)
        assertEquals("", input.placeholder)
        assertEquals("", input.value)

        val dropdown = form.elements[1] as IssueFormElement.Dropdown
        assertEquals(listOf("Android 15"), dropdown.options)
        assertNull(dropdown.defaultIndex)
    }
}
