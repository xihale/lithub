package com.lithub.android.core.model

import kotlinx.serialization.Serializable

@Serializable
data class IssueContactLink(
    val name: String,
    val url: String,
    val about: String = "",
)

@Serializable
data class IssueTemplateConfig(
    val blankIssuesEnabled: Boolean = true,
    val contactLinks: List<IssueContactLink> = emptyList(),
)

@Serializable
data class IssueFormCheckboxOption(
    val label: String,
    val required: Boolean = false,
)

@Serializable
sealed interface IssueFormElement {
    val fieldKey: String

    @Serializable
    data class MarkdownText(
        override val fieldKey: String,
        val value: String,
    ) : IssueFormElement

    @Serializable
    data class Input(
        override val fieldKey: String,
        val id: String? = null,
        val label: String,
        val description: String = "",
        val placeholder: String = "",
        val value: String = "",
        val required: Boolean = false,
    ) : IssueFormElement

    @Serializable
    data class Textarea(
        override val fieldKey: String,
        val id: String? = null,
        val label: String,
        val description: String = "",
        val placeholder: String = "",
        val value: String = "",
        val render: String? = null,
        val required: Boolean = false,
    ) : IssueFormElement

    @Serializable
    data class Dropdown(
        override val fieldKey: String,
        val id: String? = null,
        val label: String,
        val description: String = "",
        val options: List<String>,
        val multiple: Boolean = false,
        val defaultIndex: Int? = null,
        val required: Boolean = false,
    ) : IssueFormElement

    @Serializable
    data class Checkboxes(
        override val fieldKey: String,
        val id: String? = null,
        val label: String,
        val description: String = "",
        val options: List<IssueFormCheckboxOption>,
    ) : IssueFormElement
}

@Serializable
enum class IssueTemplateMalformedReason {
    INVALID_SYNTAX,
    MISSING_TOP_LEVEL_MAPPING,
    MISSING_REQUIRED_FIELDS,
    UNSUPPORTED_BODY_ELEMENTS,
}

@Serializable
sealed interface IssueTemplate {
    val id: String
    val fileName: String
    val path: String

    @Serializable
    data class Markdown(
        override val id: String,
        override val fileName: String,
        override val path: String,
        val name: String,
        val about: String = "",
        val title: String = "",
        val body: String = "",
        val labels: List<String> = emptyList(),
        val assignees: List<String> = emptyList(),
    ) : IssueTemplate

    @Serializable
    data class YamlForm(
        override val id: String,
        override val fileName: String,
        override val path: String,
        val name: String,
        val description: String = "",
        val title: String = "",
        val labels: List<String> = emptyList(),
        val assignees: List<String> = emptyList(),
        val elements: List<IssueFormElement> = emptyList(),
    ) : IssueTemplate

    @Serializable
    data class Malformed(
        override val id: String,
        override val fileName: String,
        override val path: String,
        val rawContent: String,
        val errorMessage: String = "",
        val reason: IssueTemplateMalformedReason = IssueTemplateMalformedReason.INVALID_SYNTAX,
    ) : IssueTemplate
}

@Serializable
data class IssueTemplateDiscoveryResult(
    val templates: List<IssueTemplate> = emptyList(),
    val config: IssueTemplateConfig = IssueTemplateConfig(),
) {
    val hasChooserOptions: Boolean
        get() = templates.isNotEmpty() || config.contactLinks.isNotEmpty()
}

@Serializable
data class PullRequestTemplate(
    val name: String,
    val path: String,
    val body: String,
)

data class IssueFormValues(
    val textValues: Map<String, String> = emptyMap(),
    val dropdownSelections: Map<String, List<String>> = emptyMap(),
    val checkboxSelections: Map<String, Set<Int>> = emptyMap(),
)
