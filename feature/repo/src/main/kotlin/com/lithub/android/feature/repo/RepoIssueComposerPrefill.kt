package com.lithub.android.feature.repo

import com.lithub.android.core.model.IssueFormValues
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.IssueTemplateParser
import com.lithub.android.core.model.RepoMilestone

internal const val ISSUE_COMPOSER_MODE_CHOOSER = "chooser"
internal const val ISSUE_COMPOSER_MODE_MARKDOWN = "markdown"
internal const val ISSUE_COMPOSER_MODE_YAML_PREFIX = "yaml:"

internal data class ResolvedTemplatePrefill(
    val modeKey: String,
    val title: String,
    val body: String,
    val formValues: IssueFormValues,
    val templateLabels: Set<String>,
    val templateAssignees: Set<String>,
    val labels: Set<String>,
    val assignees: Set<String>,
)

internal fun matchIssueTemplate(
    templates: List<IssueTemplate>,
    requestedTemplate: String?,
): IssueTemplate? {
    val target = requestedTemplate?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val normalizedTargetPath = target.trimStart('/')
    return templates.firstOrNull { it.fileName.equals(target, ignoreCase = true) }
        ?: templates.firstOrNull {
            it.path.equals(target, ignoreCase = true) ||
                it.path.trimStart('/').equals(normalizedTargetPath, ignoreCase = true)
        }
}

internal fun resolveInitialMilestoneNumber(
    availableMilestones: List<RepoMilestone>,
    requestedMilestone: String?,
): Int? {
    val target = requestedMilestone?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val numericTarget = target.toIntOrNull()?.takeIf { it > 0 }
    val numberMatch =
        numericTarget?.let { number ->
            availableMilestones.firstOrNull { it.number == number }?.number
        }
    return numberMatch
        ?: availableMilestones.firstOrNull { it.title.equals(target, ignoreCase = true) }?.number
}

internal data class IssueComposerInitialPrefill(
    val title: String? = null,
    val body: String? = null,
    val labels: List<String> = emptyList(),
    val assignees: List<String> = emptyList(),
)

internal fun resolveTemplatePrefill(
    template: IssueTemplate,
    initialPrefill: IssueComposerInitialPrefill,
    canTriageIssues: Boolean,
): ResolvedTemplatePrefill {
    val urlTitle = initialPrefill.title?.takeIf { it.isNotBlank() }
    val urlBody = initialPrefill.body?.takeIf { it.isNotBlank() }
    val initialLabels = initialPrefill.labels
    val initialAssignees = initialPrefill.assignees
    return when (template) {
        is IssueTemplate.Markdown -> {
            val templateLabels = template.labels.toSet()
            val templateAssignees = template.assignees.toSet()
            ResolvedTemplatePrefill(
                modeKey = ISSUE_COMPOSER_MODE_MARKDOWN,
                title = urlTitle ?: template.title,
                body = urlBody ?: template.body,
                formValues = IssueFormValues(),
                templateLabels = templateLabels,
                templateAssignees = templateAssignees,
                labels = if (canTriageIssues) templateLabels + initialLabels else emptySet(),
                assignees = if (canTriageIssues) templateAssignees + initialAssignees else emptySet(),
            )
        }
        is IssueTemplate.YamlForm -> {
            val templateLabels = template.labels.toSet()
            val templateAssignees = template.assignees.toSet()
            ResolvedTemplatePrefill(
                modeKey = "$ISSUE_COMPOSER_MODE_YAML_PREFIX${template.id}",
                title = urlTitle ?: template.title,
                body = "",
                formValues = IssueTemplateParser.initialFormValues(template.elements),
                templateLabels = templateLabels,
                templateAssignees = templateAssignees,
                labels = if (canTriageIssues) templateLabels + initialLabels else emptySet(),
                assignees = if (canTriageIssues) templateAssignees + initialAssignees else emptySet(),
            )
        }
        is IssueTemplate.Malformed -> {
            ResolvedTemplatePrefill(
                modeKey = ISSUE_COMPOSER_MODE_MARKDOWN,
                title = urlTitle.orEmpty(),
                body = urlBody ?: template.rawContent,
                formValues = IssueFormValues(),
                templateLabels = emptySet(),
                templateAssignees = emptySet(),
                labels = if (canTriageIssues) initialLabels.toSet() else emptySet(),
                assignees = if (canTriageIssues) initialAssignees.toSet() else emptySet(),
            )
        }
    }
}
