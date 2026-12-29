package com.lithub.android.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Static guardrail ensuring production Kotlin sources do not pass raw enum `.name` values
 * directly to Compose `contentDescription` parameters (which causes TalkBack to speak
 * unlocalized uppercase identifiers like `FAILING` or `SUCCESS`).
 */
class RawEnumContentDescriptionGuardrailTest {
    private val rawEnumNameContentDescriptionRegex =
        Regex("""\bcontentDescription\s*=\s*(?:[\w?]+\.)+name\b""")

    private fun resolveRepoRoot(): File {
        var current: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").isFile) {
                return current
            }
            current = current.parentFile
        }
        error("Unable to locate repository root containing settings.gradle.kts")
    }

    private fun collectAuditedSourceFiles(root: File): List<File> {
        val coreModules =
            File(root, "core")
                .listFiles()
                ?.filter { it.isDirectory }
                ?.map { "core/${it.name}" }
                ?.sorted()
                .orEmpty()
        val featureModules =
            File(root, "feature")
                .listFiles()
                ?.filter { it.isDirectory }
                ?.map { "feature/${it.name}" }
                ?.sorted()
                .orEmpty()
        val auditedModules = listOf("app") + coreModules + featureModules
        return auditedModules.flatMap { modulePath ->
            val srcDir = File(root, "$modulePath/src/main/kotlin")
            if (!srcDir.isDirectory) {
                emptyList()
            } else {
                srcDir
                    .walkTopDown()
                    .filter { it.isFile && it.extension == "kt" }
                    .sortedBy { it.path }
                    .toList()
            }
        }
    }

    private fun findViolationsInText(
        content: String,
        relPath: String,
    ): List<String> =
        rawEnumNameContentDescriptionRegex
            .findAll(content)
            .map { match ->
                val lineNumber = content.substring(0, match.range.first).count { it == '\n' } + 1
                val snippet = match.value.replace(Regex("""\s+"""), " ")
                "$relPath:$lineNumber passes raw `.name` to contentDescription (`$snippet`); " +
                    "use a localized string resource or `null` instead"
            }.toList()

    @Test
    fun noRawEnumNameContentDescriptionsInProductionSources() {
        val root = resolveRepoRoot()
        val files = collectAuditedSourceFiles(root)
        assertTrue("Expected app, core, and feature Kotlin sources to audit", files.isNotEmpty())

        val violations =
            files.flatMap { file ->
                findViolationsInText(file.readText(), file.relativeTo(root).path)
            }

        assertTrue(
            "Found raw `.name` values passed directly to contentDescription:\n${violations.joinToString("\n")}",
            violations.isEmpty(),
        )
    }

    @Test
    fun guardrailDetectsRawEnumNameAndAllowsLocalizedStrings() {
        val sample =
            """
            Icon(
                imageVector = statusIcon,
                contentDescription = summary.status.name,
            )
            Icon(
                imageVector = statusIcon,
                contentDescription =
                    item.status.name,
            )
            Icon(
                imageVector = deleteIcon,
                contentDescription = stringResource(R.string.delete_cd, item.name),
            )
            Icon(
                imageVector = chevronIcon,
                contentDescription = null,
            )
            """.trimIndent()

        val violations = findViolationsInText(sample, "Sample.kt")
        assertEquals(2, violations.size)
        assertTrue(violations[0].contains("summary.status.name"))
        assertTrue(violations[1].contains("item.status.name"))
    }
}
