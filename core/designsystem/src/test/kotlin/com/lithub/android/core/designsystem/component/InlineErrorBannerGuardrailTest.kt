package com.lithub.android.core.designsystem.component

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Static guardrail ensuring `:app` and `:feature:*` modules do not define bespoke `*ErrorBanner`
 * composables or raw `errorContainer` / `coralContainer` error boxes instead of reusing
 * [LitHubInlineStatusPill] from `:core:designsystem`.
 */
class InlineErrorBannerGuardrailTest {
    private val bespokeErrorBannerRegex = Regex("""\bfun\s+\w*ErrorBanner\b""")
    private val boxCallRegex = Regex("""\bBox\s*\(""")
    private val rawErrorBackgroundRegex =
        Regex("""\.background\s*\([^)]*\b(errorContainer|coralContainer)\b""")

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
        val featureModules =
            File(root, "feature")
                .listFiles()
                ?.filter { it.isDirectory }
                ?.map { "feature/${it.name}" }
                ?.sorted()
                .orEmpty()
        val auditedModules = listOf("app") + featureModules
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

    private fun extractBoxArgs(
        lines: List<String>,
        startIndex: Int,
    ): String {
        val firstLine = lines[startIndex]
        val match = boxCallRegex.find(firstLine) ?: return ""
        val maxEnd = minOf(lines.size, startIndex + 15)
        val candidate =
            buildString {
                append(firstLine.substring(match.range.first))
                for (i in (startIndex + 1) until maxEnd) {
                    append('\n').append(lines[i])
                }
            }
        var depth = 0
        var started = false
        var endIndex = candidate.length
        for (idx in candidate.indices) {
            when (candidate[idx]) {
                '(' -> {
                    depth++
                    started = true
                }
                ')' -> depth--
            }
            if (started && depth == 0) {
                endIndex = idx + 1
                break
            }
        }
        return candidate.substring(0, endIndex)
    }

    private fun findViolationsInFile(
        file: File,
        root: File,
    ): List<String> {
        val lines = file.readLines()
        val relPath = file.relativeTo(root).path
        val violations = mutableListOf<String>()
        for (i in lines.indices) {
            val line = lines[i]
            val bannerMatch = bespokeErrorBannerRegex.find(line)
            if (bannerMatch != null) {
                violations.add(
                    "$relPath:${i + 1} declares bespoke `${bannerMatch.value}` " +
                        "(use LitHubInlineStatusPill instead)",
                )
            }
            val bgMatch =
                if (boxCallRegex.containsMatchIn(line)) {
                    rawErrorBackgroundRegex.find(extractBoxArgs(lines, i))
                } else {
                    null
                }
            if (bgMatch != null) {
                violations.add(
                    "$relPath:${i + 1} renders a raw Box with ${bgMatch.groupValues[1]} background " +
                        "(use LitHubInlineStatusPill instead)",
                )
            }
        }
        return violations
    }

    @Test
    fun noBespokeInlineErrorBannersOutsideDesignSystem() {
        val root = resolveRepoRoot()
        val files = collectAuditedSourceFiles(root)
        assertTrue("Expected app and feature Kotlin sources to audit", files.isNotEmpty())

        val violations = files.flatMap { findViolationsInFile(it, root) }

        assertTrue(
            "Found bespoke inline error banners outside :core:designsystem:\n${violations.joinToString("\n")}",
            violations.isEmpty(),
        )
    }
}
