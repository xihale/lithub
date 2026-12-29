package com.lithub.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkflowDispatchParserTest {
    @Test
    fun `parses all five input types with defaults required flags and options`() {
        val yaml =
            """
            name: Release
            on:
              workflow_dispatch:
                inputs:
                  version:
                    description: Release tag version
                    required: true
                    default: v1.2.0
                    type: string
                  dry_run:
                    description: Skip publishing artifacts
                    required: false
                    default: true
                    type: boolean
                  channel:
                    description: Target release channel
                    required: true
                    type: choice
                    default: beta
                    options: [alpha, beta, stable]
                  deploy_env:
                    description: Target deployment environment
                    required: true
                    default: staging
                    type: environment
                  replicas:
                    description: Number of worker replicas
                    required: false
                    default: 3
                    type: number
            """.trimIndent()

        val result = WorkflowDispatchParser.parse(yaml) as WorkflowDispatchParseResult.Ready
        assertEquals(0, result.truncatedCount)
        assertEquals(5, result.inputs.size)
        assertEquals(
            WorkflowDispatchInput("version", "Release tag version", true, WorkflowDispatchInputType.STRING, "v1.2.0"),
            result.inputs[0],
        )
        assertEquals(
            WorkflowDispatchInput(
                key = "dry_run",
                description = "Skip publishing artifacts",
                required = false,
                type = WorkflowDispatchInputType.BOOLEAN,
                defaultValue = "true",
            ),
            result.inputs[1],
        )
        assertEquals(listOf("alpha", "beta", "stable"), result.inputs[2].options)
        assertEquals(WorkflowDispatchInputType.CHOICE, result.inputs[2].type)
        assertEquals(WorkflowDispatchInputType.ENVIRONMENT, result.inputs[3].type)
        assertEquals("staging", result.inputs[3].defaultValue)
        assertEquals(WorkflowDispatchInputType.NUMBER, result.inputs[4].type)
        assertEquals("3", result.inputs[4].defaultValue)
    }

    @Test
    fun `defaults missing or unknown input type to string`() {
        val yaml =
            """
            on:
              workflow_dispatch:
                inputs:
                  notes:
                    description: Freeform notes
                  legacy:
                    type: custom_unknown
            """.trimIndent()

        val result = WorkflowDispatchParser.parse(yaml) as WorkflowDispatchParseResult.Ready
        assertEquals(2, result.inputs.size)
        assertEquals(WorkflowDispatchInputType.STRING, result.inputs[0].type)
        assertNull(result.inputs[0].defaultValue)
        assertEquals(WorkflowDispatchInputType.STRING, result.inputs[1].type)
    }

    @Test
    fun `supports string list and empty map forms of on trigger`() {
        val stringOn = WorkflowDispatchParser.parse("on: workflow_dispatch\njobs: {}")
        assertEquals(WorkflowDispatchParseResult.Ready(emptyList()), stringOn)

        val listOn = WorkflowDispatchParser.parse("on: [push, workflow_dispatch]\njobs: {}")
        assertEquals(WorkflowDispatchParseResult.Ready(emptyList()), listOn)

        val emptyMapOn =
            WorkflowDispatchParser.parse(
                """
                on:
                  push:
                    branches: [main]
                  workflow_dispatch:
                """.trimIndent(),
            )
        assertEquals(WorkflowDispatchParseResult.Ready(emptyList()), emptyMapOn)
    }

    @Test
    fun `returns NoWorkflowDispatchTrigger when workflow_dispatch is absent`() {
        assertEquals(
            WorkflowDispatchParseResult.NoWorkflowDispatchTrigger,
            WorkflowDispatchParser.parse("on: push\njobs: {}"),
        )
        assertEquals(
            WorkflowDispatchParseResult.NoWorkflowDispatchTrigger,
            WorkflowDispatchParser.parse("on: [push, pull_request]\njobs: {}"),
        )
        assertEquals(
            WorkflowDispatchParseResult.NoWorkflowDispatchTrigger,
            WorkflowDispatchParser.parse("on:\n  push:\n    branches: [main]"),
        )
    }

    @Test
    fun `returns Malformed with typed reason for invalid YAML syntax or structure`() {
        val badSyntax = WorkflowDispatchParser.parse("on:\n  workflow_dispatch:\n    inputs: [unclosed")
        assertTrue(badSyntax is WorkflowDispatchParseResult.Malformed)
        assertEquals(
            WorkflowDispatchMalformedReason.INVALID_YAML_SYNTAX,
            (badSyntax as WorkflowDispatchParseResult.Malformed).reason,
        )

        val nonMappingRoot = WorkflowDispatchParser.parse("- just\n- a\n- list")
        assertTrue(nonMappingRoot is WorkflowDispatchParseResult.Malformed)
        assertEquals(
            WorkflowDispatchMalformedReason.INVALID_ROOT_STRUCTURE,
            (nonMappingRoot as WorkflowDispatchParseResult.Malformed).reason,
        )

        val badTriggerSection =
            WorkflowDispatchParser.parse(
                """
                on:
                  workflow_dispatch: not_a_map
                """.trimIndent(),
            )
        assertTrue(badTriggerSection is WorkflowDispatchParseResult.Malformed)
        assertEquals(
            WorkflowDispatchMalformedReason.INVALID_TRIGGER_STRUCTURE,
            (badTriggerSection as WorkflowDispatchParseResult.Malformed).reason,
        )

        val badInputsSection =
            WorkflowDispatchParser.parse(
                """
                on:
                  workflow_dispatch:
                    inputs: not_a_map
                """.trimIndent(),
            )
        assertTrue(badInputsSection is WorkflowDispatchParseResult.Malformed)
        assertEquals(
            WorkflowDispatchMalformedReason.INVALID_INPUTS_STRUCTURE,
            (badInputsSection as WorkflowDispatchParseResult.Malformed).reason,
        )
    }

    @Test
    fun `caps parsed inputs at 25 entries and reports truncated count`() {
        val inputLines =
            (1..30).joinToString("\n") { idx ->
                "      input_$idx:\n        type: string\n        default: val_$idx"
            }
        val yaml = "on:\n  workflow_dispatch:\n    inputs:\n$inputLines"

        val result = WorkflowDispatchParser.parse(yaml) as WorkflowDispatchParseResult.Ready
        assertEquals(WorkflowDispatchParser.MAX_DISPATCH_INPUTS, result.inputs.size)
        assertEquals(5, result.truncatedCount)
        assertEquals("input_1", result.inputs.first().key)
        assertEquals("input_25", result.inputs.last().key)
    }

    @Test
    fun `validates required and numeric inputs and builds payload omitting blank optionals`() {
        val inputs =
            listOf(
                WorkflowDispatchInput(key = "version", required = true, type = WorkflowDispatchInputType.STRING),
                WorkflowDispatchInput(key = "notes", required = false, type = WorkflowDispatchInputType.STRING),
                WorkflowDispatchInput(
                    key = "dry_run",
                    required = false,
                    type = WorkflowDispatchInputType.BOOLEAN,
                    defaultValue = "true",
                ),
                WorkflowDispatchInput(key = "count", required = false, type = WorkflowDispatchInputType.NUMBER),
                WorkflowDispatchInput(key = "env", required = true, type = WorkflowDispatchInputType.ENVIRONMENT),
            )

        val initial = WorkflowDispatchParser.initialValues(inputs)
        assertEquals("true", initial["dry_run"])
        assertEquals("", initial["version"])

        val invalidErrors =
            WorkflowDispatchParser.validate(
                inputs = inputs,
                values =
                    mapOf(
                        "version" to "   ",
                        "notes" to "",
                        "dry_run" to "false",
                        "count" to "abc",
                        "env" to "",
                    ),
            )
        assertEquals(WorkflowDispatchInputError.REQUIRED, invalidErrors["version"])
        assertEquals(WorkflowDispatchInputError.INVALID_NUMBER, invalidErrors["count"])
        assertEquals(WorkflowDispatchInputError.REQUIRED, invalidErrors["env"])
        assertFalse(invalidErrors.containsKey("notes"))
        assertFalse(invalidErrors.containsKey("dry_run"))

        val validValues =
            mapOf(
                "version" to "v2.0.0",
                "notes" to "   ",
                "dry_run" to "false",
                "count" to " 4.5 ",
                "env" to "production",
            )
        assertTrue(WorkflowDispatchParser.validate(inputs, validValues).isEmpty())

        val payload = WorkflowDispatchParser.buildDispatchPayload(inputs, validValues)
        assertEquals(
            mapOf(
                "version" to "v2.0.0",
                "dry_run" to "false",
                "count" to "4.5",
                "env" to "production",
            ),
            payload,
        )
        assertFalse(payload.containsKey("notes"))
    }

    @Test
    fun `rejects YAML collection aliases as Malformed`() {
        val yaml =
            """
            on:
              workflow_dispatch:
                inputs:
                  payload:
                    description: &a ["x", "x", "x", "x"]
                    default: &b [*a, *a, *a, *a]
            """.trimIndent()

        val result = WorkflowDispatchParser.parse(yaml)
        assertTrue(result is WorkflowDispatchParseResult.Malformed)
    }

    @Test
    fun `ignores non-scalar list and map values instead of stringifying them`() {
        val yaml =
            """
            on:
              workflow_dispatch:
                inputs:
                  text_input:
                    type: [nested, list]
                    description: { nested: map }
                    default: [a, b]
                    options:
                      - valid_option
                      - [nested_option]
                      - { key: value }
                  number_input:
                    type: number
                    description: [not, a, scalar]
                    default: { count: 5 }
                  choice_input:
                    type: choice
                    default: { selected: alpha }
                    options: [alpha, beta]
                  env_input:
                    type: environment
                    default: [prod]
            """.trimIndent()

        val result = WorkflowDispatchParser.parse(yaml) as WorkflowDispatchParseResult.Ready
        assertEquals(4, result.inputs.size)

        val textInput = result.inputs[0]
        assertEquals("text_input", textInput.key)
        assertEquals(WorkflowDispatchInputType.STRING, textInput.type)
        assertEquals("", textInput.description)
        assertNull(textInput.defaultValue)
        assertEquals(listOf("valid_option"), textInput.options)

        val numberInput = result.inputs[1]
        assertEquals("number_input", numberInput.key)
        assertEquals(WorkflowDispatchInputType.NUMBER, numberInput.type)
        assertEquals("", numberInput.description)
        assertNull(numberInput.defaultValue)

        val choiceInput = result.inputs[2]
        assertEquals("choice_input", choiceInput.key)
        assertEquals(WorkflowDispatchInputType.CHOICE, choiceInput.type)
        assertNull(choiceInput.defaultValue)

        val envInput = result.inputs[3]
        assertEquals("env_input", envInput.key)
        assertEquals(WorkflowDispatchInputType.ENVIRONMENT, envInput.type)
        assertNull(envInput.defaultValue)
    }
}
