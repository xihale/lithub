package com.lithub.android.core.model

import kotlinx.serialization.Serializable
import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings
import org.snakeyaml.engine.v2.exceptions.YamlEngineException

@Serializable
enum class WorkflowDispatchInputType {
    STRING,
    BOOLEAN,
    CHOICE,
    ENVIRONMENT,
    NUMBER,
}

@Serializable
data class WorkflowDispatchInput(
    val key: String,
    val description: String = "",
    val required: Boolean = false,
    val type: WorkflowDispatchInputType = WorkflowDispatchInputType.STRING,
    val defaultValue: String? = null,
    val options: List<String> = emptyList(),
)

enum class WorkflowDispatchMalformedReason {
    INVALID_YAML_SYNTAX,
    INVALID_ROOT_STRUCTURE,
    INVALID_TRIGGER_STRUCTURE,
    INVALID_INPUTS_STRUCTURE,
}

sealed interface WorkflowDispatchParseResult {
    data class Ready(
        val inputs: List<WorkflowDispatchInput>,
        val truncatedCount: Int = 0,
    ) : WorkflowDispatchParseResult

    data object NoWorkflowDispatchTrigger : WorkflowDispatchParseResult

    data class Malformed(
        val reason: WorkflowDispatchMalformedReason,
        val diagnosticMessage: String = "",
    ) : WorkflowDispatchParseResult
}

enum class WorkflowDispatchInputError {
    REQUIRED,
    INVALID_NUMBER,
}

object WorkflowDispatchParser {
    const val MAX_DISPATCH_INPUTS = 25
    private const val MAX_YAML_ALIASES = 0
    private const val WORKFLOW_DISPATCH_EVENT = "workflow_dispatch"

    private val yamlSettings: LoadSettings =
        LoadSettings
            .builder()
            .setAllowDuplicateKeys(true)
            .setMaxAliasesForCollections(MAX_YAML_ALIASES)
            .build()

    fun parse(rawYaml: String): WorkflowDispatchParseResult {
        val normalized = rawYaml.replace("\r\n", "\n").replace('\r', '\n')
        val parsedRoot = runCatching { Load(yamlSettings).loadFromString(normalized) }
        val failure = parsedRoot.exceptionOrNull()
        return when {
            failure is YamlEngineException ->
                WorkflowDispatchParseResult.Malformed(
                    reason = WorkflowDispatchMalformedReason.INVALID_YAML_SYNTAX,
                    diagnosticMessage =
                        failure.message
                            ?.lineSequence()
                            ?.firstOrNull()
                            .orEmpty()
                            .ifBlank { "Invalid workflow YAML" },
                )
            failure is IllegalArgumentException ->
                WorkflowDispatchParseResult.Malformed(
                    reason = WorkflowDispatchMalformedReason.INVALID_YAML_SYNTAX,
                    diagnosticMessage = failure.message.orEmpty().ifBlank { "Invalid workflow YAML" },
                )
            failure != null -> throw failure
            else -> {
                val rootMap = parsedRoot.getOrNull() as? Map<*, *>
                if (rootMap == null) {
                    WorkflowDispatchParseResult.Malformed(
                        reason = WorkflowDispatchMalformedReason.INVALID_ROOT_STRUCTURE,
                        diagnosticMessage = "Workflow YAML must define a top-level mapping.",
                    )
                } else {
                    parseOnSection(rootMap["on"] ?: rootMap[true])
                }
            }
        }
    }

    fun initialValues(inputs: List<WorkflowDispatchInput>): Map<String, String> =
        inputs.associate { input ->
            val initial =
                when (input.type) {
                    WorkflowDispatchInputType.BOOLEAN -> {
                        if (input.defaultValue.equals("true", ignoreCase = true)) "true" else "false"
                    }
                    else -> input.defaultValue.orEmpty()
                }
            input.key to initial
        }

    fun validate(
        inputs: List<WorkflowDispatchInput>,
        values: Map<String, String>,
    ): Map<String, WorkflowDispatchInputError> =
        buildMap {
            inputs.forEach { input ->
                if (input.type == WorkflowDispatchInputType.BOOLEAN) return@forEach
                val trimmed = values[input.key].orEmpty().trim()
                when {
                    input.required && trimmed.isEmpty() -> {
                        put(input.key, WorkflowDispatchInputError.REQUIRED)
                    }
                    input.type == WorkflowDispatchInputType.NUMBER &&
                        trimmed.isNotEmpty() &&
                        trimmed.toDoubleOrNull()?.isFinite() != true -> {
                        put(input.key, WorkflowDispatchInputError.INVALID_NUMBER)
                    }
                }
            }
        }

    fun buildDispatchPayload(
        inputs: List<WorkflowDispatchInput>,
        values: Map<String, String>,
    ): Map<String, String> =
        buildMap {
            inputs.take(MAX_DISPATCH_INPUTS).forEach { input ->
                when (input.type) {
                    WorkflowDispatchInputType.BOOLEAN -> {
                        val normalized = if (values[input.key].equals("true", ignoreCase = true)) "true" else "false"
                        put(input.key, normalized)
                    }
                    WorkflowDispatchInputType.NUMBER -> {
                        val trimmed = values[input.key].orEmpty().trim()
                        if (trimmed.isNotEmpty()) {
                            put(input.key, trimmed)
                        }
                    }
                    WorkflowDispatchInputType.STRING,
                    WorkflowDispatchInputType.CHOICE,
                    WorkflowDispatchInputType.ENVIRONMENT,
                    -> {
                        val value = values[input.key].orEmpty()
                        if (value.isNotBlank()) {
                            put(input.key, value)
                        }
                    }
                }
            }
        }

    private fun parseOnSection(onSection: Any?): WorkflowDispatchParseResult =
        when (onSection) {
            is String -> {
                if (onSection.trim().equals(WORKFLOW_DISPATCH_EVENT, ignoreCase = true)) {
                    WorkflowDispatchParseResult.Ready(emptyList())
                } else {
                    WorkflowDispatchParseResult.NoWorkflowDispatchTrigger
                }
            }
            is List<*> -> {
                val hasTrigger =
                    onSection.any { item ->
                        item.toYamlScalarString()?.trim().equals(WORKFLOW_DISPATCH_EVENT, ignoreCase = true)
                    }
                if (hasTrigger) {
                    WorkflowDispatchParseResult.Ready(emptyList())
                } else {
                    WorkflowDispatchParseResult.NoWorkflowDispatchTrigger
                }
            }
            is Map<*, *> -> parseOnMap(onSection)
            else -> WorkflowDispatchParseResult.NoWorkflowDispatchTrigger
        }

    private fun parseOnMap(onMap: Map<*, *>): WorkflowDispatchParseResult {
        val dispatchEntry =
            onMap.entries.firstOrNull { (key, _) ->
                key.toYamlScalarString()?.trim().equals(WORKFLOW_DISPATCH_EVENT, ignoreCase = true)
            }
        return when {
            dispatchEntry == null -> WorkflowDispatchParseResult.NoWorkflowDispatchTrigger
            dispatchEntry.value == null -> WorkflowDispatchParseResult.Ready(emptyList())
            dispatchEntry.value !is Map<*, *> ->
                WorkflowDispatchParseResult.Malformed(
                    reason = WorkflowDispatchMalformedReason.INVALID_TRIGGER_STRUCTURE,
                    diagnosticMessage = "workflow_dispatch trigger must be a mapping.",
                )
            else -> parseDispatchSpec(dispatchEntry.value as Map<*, *>)
        }
    }

    private fun parseDispatchSpec(specMap: Map<*, *>): WorkflowDispatchParseResult =
        when (val rawInputs = specMap["inputs"]) {
            null -> WorkflowDispatchParseResult.Ready(emptyList())
            !is Map<*, *> ->
                WorkflowDispatchParseResult.Malformed(
                    reason = WorkflowDispatchMalformedReason.INVALID_INPUTS_STRUCTURE,
                    diagnosticMessage = "workflow_dispatch.inputs must be a mapping.",
                )
            else -> {
                val allEntries =
                    rawInputs.entries.mapNotNull { (rawKey, rawSpec) ->
                        val key = rawKey.toYamlScalarString()?.trim().orEmpty()
                        if (key.isEmpty()) null else parseInput(key = key, rawSpec = rawSpec)
                    }
                val capped = allEntries.take(MAX_DISPATCH_INPUTS)
                val truncatedCount = (allEntries.size - capped.size).coerceAtLeast(0)
                WorkflowDispatchParseResult.Ready(inputs = capped, truncatedCount = truncatedCount)
            }
        }

    private fun parseInput(
        key: String,
        rawSpec: Any?,
    ): WorkflowDispatchInput {
        val spec = rawSpec as? Map<*, *> ?: emptyMap<Any?, Any?>()
        val type =
            when (spec["type"].toYamlScalarString()?.trim()?.lowercase()) {
                "boolean" -> WorkflowDispatchInputType.BOOLEAN
                "choice" -> WorkflowDispatchInputType.CHOICE
                "environment" -> WorkflowDispatchInputType.ENVIRONMENT
                "number" -> WorkflowDispatchInputType.NUMBER
                else -> WorkflowDispatchInputType.STRING
            }
        val description = spec["description"].toYamlScalarString()?.trim().orEmpty()
        val required = parseYamlBoolean(spec["required"])
        val options =
            when (val raw = spec["options"]) {
                is List<*> ->
                    raw
                        .mapNotNull { item -> item.toYamlScalarString()?.trim()?.takeIf { it.isNotEmpty() } }
                        .distinct()
                else -> emptyList()
            }
        val defaultValue = parseYamlDefault(spec["default"], type)
        return WorkflowDispatchInput(
            key = key,
            description = description,
            required = required,
            type = type,
            defaultValue = defaultValue,
            options = options,
        )
    }
}

private fun parseYamlBoolean(raw: Any?): Boolean =
    when (raw) {
        is Boolean -> raw
        is String -> raw.trim().equals("true", ignoreCase = true)
        else -> false
    }

private fun parseYamlDefault(
    raw: Any?,
    type: WorkflowDispatchInputType,
): String? =
    if (raw == null) {
        null
    } else {
        when (type) {
            WorkflowDispatchInputType.BOOLEAN -> if (parseYamlBoolean(raw)) "true" else "false"
            WorkflowDispatchInputType.NUMBER -> raw.toYamlScalarString()?.trim()?.takeIf { it.isNotEmpty() }
            WorkflowDispatchInputType.STRING,
            WorkflowDispatchInputType.CHOICE,
            WorkflowDispatchInputType.ENVIRONMENT,
            -> raw.toYamlScalarString()
        }
    }
