package com.lithub.android.core.model

import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings
import org.snakeyaml.engine.v2.exceptions.YamlEngineException

object IssueTemplateParser {
    private const val NO_RESPONSE = "_No response_"
    private const val FRONTMATTER_DELIMITER = "---"
    private const val DEFAULT_CODE_FENCE_LENGTH = 3
    private const val MAX_YAML_ALIASES = 0

    private val yamlSettings: LoadSettings =
        LoadSettings
            .builder()
            .setAllowDuplicateKeys(true)
            .setMaxAliasesForCollections(MAX_YAML_ALIASES)
            .build()

    private fun parseYamlDocument(raw: String): Any? {
        val loader = Load(yamlSettings)
        return loader.loadFromString(raw)
    }

    fun parseConfigYml(raw: String): IssueTemplateConfig {
        val normalized = normalizeLineEndings(raw)
        if (normalized.isBlank()) return IssueTemplateConfig()
        val parsed =
            runCatching { parseYamlDocument(normalized) }.getOrNull() as? Map<*, *>
                ?: return IssueTemplateConfig()
        val blankEnabled = parsed["blank_issues_enabled"].asBooleanOrDefault(default = true)
        val rawLinks = parsed["contact_links"] as? List<*> ?: emptyList<Any?>()
        val links =
            rawLinks.mapNotNull { entry ->
                val map = entry as? Map<*, *> ?: return@mapNotNull null
                val name = map["name"].asCleanString()
                val url = map["url"].asCleanString()
                val about = map["about"].asCleanString()
                if (name.isBlank() || url.isBlank()) {
                    null
                } else {
                    IssueContactLink(name = name, url = url, about = about)
                }
            }
        return IssueTemplateConfig(
            blankIssuesEnabled = blankEnabled,
            contactLinks = links,
        )
    }

    fun parseMarkdownTemplate(
        fileName: String,
        path: String,
        raw: String,
    ): IssueTemplate.Markdown {
        val normalized = normalizeLineEndings(raw)
        val (frontmatterRaw, bodyContent) = splitFrontmatter(normalized)
        val fallbackName = beautifyTemplateFileName(fileName)
        if (frontmatterRaw == null) {
            return IssueTemplate.Markdown(
                id = path.ifBlank { fileName },
                fileName = fileName,
                path = path,
                name = fallbackName,
                body = normalized.trimStart('\n'),
            )
        }

        val parsed = runCatching { parseYamlDocument(frontmatterRaw) }.getOrNull() as? Map<*, *>
        if (parsed == null) {
            return IssueTemplate.Markdown(
                id = path.ifBlank { fileName },
                fileName = fileName,
                path = path,
                name = fallbackName,
                body = normalized.trimStart('\n'),
            )
        }

        val name = parsed["name"].asCleanString().ifBlank { fallbackName }
        val about = parsed["about"].asCleanString()
        val title = parsed["title"].asRawString()
        val labels = parseStringList(parsed["labels"])
        val assignees =
            parseStringList(parsed["assignees"])
                .map { it.removePrefix("@").trim() }
                .filter { it.isNotEmpty() }
                .distinct()

        return IssueTemplate.Markdown(
            id = path.ifBlank { fileName },
            fileName = fileName,
            path = path,
            name = name,
            about = about,
            title = title,
            body = bodyContent.trimStart('\n'),
            labels = labels,
            assignees = assignees,
        )
    }

    fun parseYamlFormTemplate(
        fileName: String,
        path: String,
        raw: String,
    ): IssueTemplate {
        val normalized = normalizeLineEndings(raw)
        val id = path.ifBlank { fileName }
        val root =
            try {
                parseYamlDocument(normalized)
            } catch (e: YamlEngineException) {
                return IssueTemplate.Malformed(
                    id = id,
                    fileName = fileName,
                    path = path,
                    rawContent = normalized,
                    errorMessage =
                        e.message
                            ?.lineSequence()
                            ?.firstOrNull()
                            .orEmpty()
                            .ifBlank { "Invalid YAML syntax" },
                    reason = IssueTemplateMalformedReason.INVALID_SYNTAX,
                )
            } catch (e: IllegalArgumentException) {
                return IssueTemplate.Malformed(
                    id = id,
                    fileName = fileName,
                    path = path,
                    rawContent = normalized,
                    errorMessage = e.message.orEmpty().ifBlank { "Invalid YAML syntax" },
                    reason = IssueTemplateMalformedReason.INVALID_SYNTAX,
                )
            }

        val rootMap =
            root as? Map<*, *> ?: return IssueTemplate.Malformed(
                id = id,
                fileName = fileName,
                path = path,
                rawContent = normalized,
                errorMessage = "YAML issue form must define a top-level mapping.",
                reason = IssueTemplateMalformedReason.MISSING_TOP_LEVEL_MAPPING,
            )

        val name = rootMap["name"].asCleanString()
        val rawBody = rootMap["body"] as? List<*>
        if (name.isBlank() || rawBody == null) {
            return IssueTemplate.Malformed(
                id = id,
                fileName = fileName,
                path = path,
                rawContent = normalized,
                errorMessage = "YAML issue form requires 'name' and 'body' fields.",
                reason = IssueTemplateMalformedReason.MISSING_REQUIRED_FIELDS,
            )
        }

        val elements =
            rawBody.mapIndexedNotNull { index, item ->
                parseFormElement(index = index, rawItem = item)
            }
        if (elements.isEmpty()) {
            return IssueTemplate.Malformed(
                id = id,
                fileName = fileName,
                path = path,
                rawContent = normalized,
                errorMessage = "YAML issue form contains no supported body elements.",
                reason = IssueTemplateMalformedReason.UNSUPPORTED_BODY_ELEMENTS,
            )
        }

        val description = rootMap["description"].asCleanString()
        val title = rootMap["title"].asRawString()
        val labels = parseStringList(rootMap["labels"])
        val assignees =
            parseStringList(rootMap["assignees"])
                .map { it.removePrefix("@").trim() }
                .filter { it.isNotEmpty() }
                .distinct()

        return IssueTemplate.YamlForm(
            id = id,
            fileName = fileName,
            path = path,
            name = name,
            description = description,
            title = title,
            labels = labels,
            assignees = assignees,
            elements = elements,
        )
    }

    fun initialFormValues(elements: List<IssueFormElement>): IssueFormValues {
        val textValues = mutableMapOf<String, String>()
        val dropdownSelections = mutableMapOf<String, List<String>>()
        val checkboxSelections = mutableMapOf<String, Set<Int>>()

        elements.forEach { element ->
            when (element) {
                is IssueFormElement.MarkdownText -> Unit
                is IssueFormElement.Input -> textValues[element.fieldKey] = element.value
                is IssueFormElement.Textarea -> textValues[element.fieldKey] = element.value
                is IssueFormElement.Dropdown -> {
                    val defaultOption =
                        element.defaultIndex
                            ?.takeIf { !element.multiple && it in element.options.indices }
                            ?.let { listOf(element.options[it]) }
                            ?: emptyList()
                    dropdownSelections[element.fieldKey] = defaultOption
                }
                is IssueFormElement.Checkboxes -> checkboxSelections[element.fieldKey] = emptySet()
            }
        }

        return IssueFormValues(
            textValues = textValues,
            dropdownSelections = dropdownSelections,
            checkboxSelections = checkboxSelections,
        )
    }

    fun validateYamlForm(
        elements: List<IssueFormElement>,
        values: IssueFormValues,
    ): Set<String> {
        val invalidKeys = mutableSetOf<String>()
        elements.forEach { element ->
            when (element) {
                is IssueFormElement.MarkdownText -> Unit
                is IssueFormElement.Input -> {
                    if (element.required && values.textValues[element.fieldKey].orEmpty().isBlank()) {
                        invalidKeys += element.fieldKey
                    }
                }
                is IssueFormElement.Textarea -> {
                    if (element.required && values.textValues[element.fieldKey].orEmpty().isBlank()) {
                        invalidKeys += element.fieldKey
                    }
                }
                is IssueFormElement.Dropdown -> {
                    val selected =
                        values.dropdownSelections[element.fieldKey]
                            .orEmpty()
                            .filter { it.isNotBlank() }
                    if (element.required && selected.isEmpty()) {
                        invalidKeys += element.fieldKey
                    }
                }
                is IssueFormElement.Checkboxes -> {
                    val checked = values.checkboxSelections[element.fieldKey].orEmpty()
                    val missingRequired =
                        element.options.withIndex().any { (index, option) ->
                            option.required && index !in checked
                        }
                    if (missingRequired) {
                        invalidKeys += element.fieldKey
                    }
                }
            }
        }
        return invalidKeys
    }

    fun serializeYamlFormToMarkdown(
        elements: List<IssueFormElement>,
        values: IssueFormValues,
    ): String {
        val sections =
            elements.mapNotNull { element ->
                when (element) {
                    is IssueFormElement.MarkdownText -> null
                    is IssueFormElement.Input -> {
                        val rawValue = values.textValues[element.fieldKey].orEmpty().trim()
                        val body = rawValue.ifEmpty { NO_RESPONSE }
                        "### ${element.label}\n\n$body"
                    }
                    is IssueFormElement.Textarea -> {
                        val rawValue = values.textValues[element.fieldKey].orEmpty().trim()
                        val body = formatTextareaValue(rawValue, element.render)
                        "### ${element.label}\n\n$body"
                    }
                    is IssueFormElement.Dropdown -> {
                        val selected =
                            values.dropdownSelections[element.fieldKey]
                                .orEmpty()
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                        val body = if (selected.isEmpty()) NO_RESPONSE else selected.joinToString(", ")
                        "### ${element.label}\n\n$body"
                    }
                    is IssueFormElement.Checkboxes -> {
                        val checked = values.checkboxSelections[element.fieldKey].orEmpty()
                        val lines =
                            element.options.mapIndexed { index, option ->
                                val mark = if (index in checked) "x" else " "
                                "- [$mark] ${option.label}"
                            }
                        val body = if (lines.isEmpty()) NO_RESPONSE else lines.joinToString("\n")
                        "### ${element.label}\n\n$body"
                    }
                }
            }
        return sections.joinToString("\n\n")
    }

    fun beautifyTemplateFileName(fileName: String): String {
        val withoutExt = fileName.substringBeforeLast('.', missingDelimiterValue = fileName)
        val spaced = withoutExt.replace('_', ' ').replace('-', ' ').trim()
        if (spaced.isBlank()) return fileName
        return spaced.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
        }
    }

    private fun parseFormElement(
        index: Int,
        rawItem: Any?,
    ): IssueFormElement? {
        val map = rawItem as? Map<*, *> ?: return null
        val type = map["type"].asCleanString().lowercase()
        val attributes = map["attributes"] as? Map<*, *> ?: return null
        val validations = map["validations"] as? Map<*, *>
        val id = map["id"].asCleanString().ifBlank { null }
        val fieldKey = id ?: "field_$index"
        val required = validations?.get("required").asBooleanOrDefault(default = false)

        return when (type) {
            "markdown" -> {
                val value = attributes["value"].asRawString()
                if (value.isBlank()) null else IssueFormElement.MarkdownText(fieldKey = fieldKey, value = value)
            }
            "input" -> parseInputElement(fieldKey, id, attributes, required)
            "textarea" -> parseTextareaElement(fieldKey, id, attributes, required)
            "dropdown" -> parseDropdownElement(fieldKey, id, attributes, required)
            "checkboxes" -> parseCheckboxesElement(fieldKey, id, attributes)
            else -> null
        }
    }

    private fun parseInputElement(
        fieldKey: String,
        id: String?,
        attributes: Map<*, *>,
        required: Boolean,
    ): IssueFormElement.Input? {
        val label = attributes["label"].asCleanString()
        if (label.isBlank()) return null
        return IssueFormElement.Input(
            fieldKey = fieldKey,
            id = id,
            label = label,
            description = attributes["description"].asCleanString(),
            placeholder = attributes["placeholder"].asCleanString(),
            value = attributes["value"].asRawString(),
            required = required,
        )
    }

    private fun parseTextareaElement(
        fieldKey: String,
        id: String?,
        attributes: Map<*, *>,
        required: Boolean,
    ): IssueFormElement.Textarea? {
        val label = attributes["label"].asCleanString()
        if (label.isBlank()) return null
        return IssueFormElement.Textarea(
            fieldKey = fieldKey,
            id = id,
            label = label,
            description = attributes["description"].asCleanString(),
            placeholder = attributes["placeholder"].asCleanString(),
            value = attributes["value"].asRawString(),
            render = attributes["render"].asCleanString().ifBlank { null },
            required = required,
        )
    }

    private fun parseDropdownElement(
        fieldKey: String,
        id: String?,
        attributes: Map<*, *>,
        required: Boolean,
    ): IssueFormElement.Dropdown? {
        val label = attributes["label"].asCleanString()
        val rawOptions = attributes["options"] as? List<*> ?: return null
        val options = rawOptions.mapNotNull { it.asCleanString().ifBlank { null } }
        if (label.isBlank() || options.isEmpty()) return null
        val multiple = attributes["multiple"].asBooleanOrDefault(default = false)
        val defaultIndex =
            (attributes["default"] as? Number)?.toInt()
                ?: attributes["default"].toYamlScalarString()?.trim()?.toIntOrNull()
        return IssueFormElement.Dropdown(
            fieldKey = fieldKey,
            id = id,
            label = label,
            description = attributes["description"].asCleanString(),
            options = options,
            multiple = multiple,
            defaultIndex = defaultIndex?.takeIf { !multiple && it in options.indices },
            required = required,
        )
    }

    private fun parseCheckboxesElement(
        fieldKey: String,
        id: String?,
        attributes: Map<*, *>,
    ): IssueFormElement.Checkboxes? {
        val label = attributes["label"].asCleanString()
        val rawOptions = attributes["options"] as? List<*> ?: return null
        val options =
            rawOptions.mapNotNull { entry ->
                val optMap = entry as? Map<*, *> ?: return@mapNotNull null
                val optLabel = optMap["label"].asCleanString()
                if (optLabel.isBlank()) {
                    null
                } else {
                    IssueFormCheckboxOption(
                        label = optLabel,
                        required = optMap["required"].asBooleanOrDefault(default = false),
                    )
                }
            }
        if (label.isBlank() || options.isEmpty()) return null
        return IssueFormElement.Checkboxes(
            fieldKey = fieldKey,
            id = id,
            label = label,
            description = attributes["description"].asCleanString(),
            options = options,
        )
    }

    private fun formatTextareaValue(
        rawValue: String,
        render: String?,
    ): String {
        if (rawValue.isEmpty()) return NO_RESPONSE
        val lang = render?.trim().orEmpty()
        if (lang.isEmpty()) return rawValue
        val maxBacktickRun = Regex("`+").findAll(rawValue).maxOfOrNull { it.value.length } ?: 0
        val fence = "`".repeat((maxBacktickRun + 1).coerceAtLeast(DEFAULT_CODE_FENCE_LENGTH))
        return "$fence$lang\n$rawValue\n$fence"
    }

    private fun splitFrontmatter(normalized: String): Pair<String?, String> {
        val trimmedStart = normalized.removePrefix("\uFEFF")
        val lines = trimmedStart.split('\n')
        if (lines.firstOrNull()?.trim() != FRONTMATTER_DELIMITER) {
            return null to trimmedStart
        }
        val closingIndex = lines.drop(1).indexOfFirst { it.trim() == FRONTMATTER_DELIMITER }
        if (closingIndex < 0) {
            return null to trimmedStart
        }
        val frontmatter = lines.subList(1, closingIndex + 1).joinToString("\n")
        val body = lines.drop(closingIndex + 2).joinToString("\n")
        return frontmatter to body
    }

    private fun parseStringList(raw: Any?): List<String> =
        when (raw) {
            is List<*> -> raw.mapNotNull { it.asCleanString().ifBlank { null } }.distinct()
            is String ->
                raw
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
            else -> emptyList()
        }

    private fun normalizeLineEndings(raw: String): String = raw.replace("\r\n", "\n").replace("\r", "\n")

    private fun Any?.asCleanString(): String = toYamlScalarString()?.trim().orEmpty()

    private fun Any?.asRawString(): String = toYamlScalarString().orEmpty()

    private fun Any?.asBooleanOrDefault(default: Boolean): Boolean =
        when (this) {
            is Boolean -> this
            is String ->
                when (this.trim().lowercase()) {
                    "true", "yes" -> true
                    "false", "no" -> false
                    else -> default
                }
            else -> default
        }
}
