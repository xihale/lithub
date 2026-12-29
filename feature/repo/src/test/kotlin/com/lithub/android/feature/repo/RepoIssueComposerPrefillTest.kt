package com.lithub.android.feature.repo

import com.lithub.android.core.model.IssueFormElement
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.RepoMilestone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoIssueComposerPrefillTest {
    @Test
    fun `matchIssueTemplate matches fileName case-insensitively before path fallback`() {
        val markdownTemplate =
            IssueTemplate.Markdown(
                id = ".github/ISSUE_TEMPLATE/bug.md",
                fileName = "bug.md",
                path = ".github/ISSUE_TEMPLATE/bug.md",
                name = "Bug Report",
            )
        val yamlTemplate =
            IssueTemplate.YamlForm(
                id = ".github/ISSUE_TEMPLATE/bug_report.yml",
                fileName = "bug_report.yml",
                path = ".github/ISSUE_TEMPLATE/bug_report.yml",
                name = "Bug Form",
            )
        val templates = listOf(markdownTemplate, yamlTemplate)

        assertEquals(yamlTemplate, matchIssueTemplate(templates, "BUG_REPORT.YML"))
        assertEquals(markdownTemplate, matchIssueTemplate(templates, ".github/ISSUE_TEMPLATE/bug.md"))
        assertEquals(markdownTemplate, matchIssueTemplate(templates, "/.github/issue_template/bug.md"))
        assertNull(matchIssueTemplate(templates, "missing.yml"))
        assertNull(matchIssueTemplate(templates, "   "))
    }

    @Test
    fun `resolveInitialMilestoneNumber matches positive integer number then case-insensitive title`() {
        val milestones =
            listOf(
                RepoMilestone(number = 1, title = "v1.0"),
                RepoMilestone(number = 4, title = "v2.0"),
            )

        assertEquals(4, resolveInitialMilestoneNumber(milestones, "4"))
        assertEquals(4, resolveInitialMilestoneNumber(milestones, "V2.0"))
        assertEquals(1, resolveInitialMilestoneNumber(milestones, " v1.0 "))
        assertNull(resolveInitialMilestoneNumber(milestones, "0"))
        assertNull(resolveInitialMilestoneNumber(milestones, "-2"))
        assertNull(resolveInitialMilestoneNumber(milestones, "v9.9"))
        assertNull(resolveInitialMilestoneNumber(milestones, "   "))
    }

    @Test
    fun `resolveTemplatePrefill merges YAML form defaults with URL triage values`() {
        val yamlTemplate =
            IssueTemplate.YamlForm(
                id = "bug-form",
                fileName = "bug_report.yml",
                path = ".github/ISSUE_TEMPLATE/bug_report.yml",
                name = "Bug Report",
                title = "[Bug]: ",
                labels = listOf("bug"),
                assignees = listOf("maintainer"),
                elements =
                    listOf(
                        IssueFormElement.Input(
                            fieldKey = "version",
                            id = "version",
                            label = "Version",
                            value = "1.0",
                        ),
                    ),
            )

        val resolved =
            resolveTemplatePrefill(
                template = yamlTemplate,
                initialPrefill =
                    IssueComposerInitialPrefill(
                        labels = listOf("p1"),
                        assignees = listOf("alice", "bob"),
                    ),
                canTriageIssues = true,
            )

        assertEquals("${ISSUE_COMPOSER_MODE_YAML_PREFIX}bug-form", resolved.modeKey)
        assertEquals("[Bug]: ", resolved.title)
        assertEquals(setOf("bug", "p1"), resolved.labels)
        assertEquals(setOf("maintainer", "alice", "bob"), resolved.assignees)
        assertEquals("1.0", resolved.formValues.textValues["version"])
    }

    @Test
    fun `resolveTemplatePrefill applies Markdown URL overrides and respects triage permission`() {
        val markdownTemplate =
            IssueTemplate.Markdown(
                id = "bug-md",
                fileName = "bug.md",
                path = ".github/ISSUE_TEMPLATE/bug.md",
                name = "Bug Markdown",
                title = "[Bug]: ",
                body = "Default steps",
                labels = listOf("bug"),
                assignees = listOf("maintainer"),
            )
        val initialPrefill =
            IssueComposerInitialPrefill(
                title = "Crash",
                body = "Trace",
                labels = listOf("urgent"),
                assignees = listOf("alice"),
            )

        val withTriage =
            resolveTemplatePrefill(
                template = markdownTemplate,
                initialPrefill = initialPrefill,
                canTriageIssues = true,
            )
        assertEquals(ISSUE_COMPOSER_MODE_MARKDOWN, withTriage.modeKey)
        assertEquals("Crash", withTriage.title)
        assertEquals("Trace", withTriage.body)
        assertEquals(setOf("bug", "urgent"), withTriage.labels)
        assertEquals(setOf("maintainer", "alice"), withTriage.assignees)

        val withoutTriage =
            resolveTemplatePrefill(
                template = markdownTemplate,
                initialPrefill = initialPrefill,
                canTriageIssues = false,
            )
        assertEquals("Crash", withoutTriage.title)
        assertEquals("Trace", withoutTriage.body)
        assertTrue(withoutTriage.labels.isEmpty())
        assertTrue(withoutTriage.assignees.isEmpty())
    }
}
