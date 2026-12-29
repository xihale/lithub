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
        val sb = StringBuilder()
        var depth = 0
        var started = false
        val maxEnd = minOf(lines.size, startIndex + 15)
        var lineIdx = startIndex
        while (lineIdx < maxEnd && !(started && depth == 0)) {
            val text = if (lineIdx == startIndex) firstLine.substring(match.range.first) else lines[lineIdx]
            sb.append(text).append('\n')
            for (ch in text) {
                if (ch == '(') {
                    depth++
                    started = true
                } else if (ch == ')') {
                    depth--
                    if (started && depth == 0) {
                        break
                    }
                }
            }
            lineIdx++
        }
        return sb.toString()
    }

    @Test
    fun noBespokeInlineErrorBannersOutsideDesignSystem() {
        val root = resolveRepoRoot()
        val files = collectAuditedSourceFiles(root)
        assertTrue("Expected app and feature Kotlin sources to audit", files.isNotEmpty())

        val violations = mutableListOf<String>()
        for (file in files) {
            val lines = file.readLines()
            val relPath = file.relativeTo(root).path
            for (i in lines.indices) {
                val line = lines[i]
                val bannerMatch = bespokeErrorBannerRegex.find(line)
                if (bannerMatch != null) {
                    violations.add(
                        "$relPath:${i + 1} declares bespoke `${bannerMatch.value}` " +
                            "(use LitHubInlineStatusPill instead)",
                    )
                }
                if (boxCallRegex.containsMatchIn(line)) {
                    val boxArgs = extractBoxArgs(lines, i)
                    val bgMatch = rawErrorBackgroundRegex.find(boxArgs)
                    if (bgMatch != null) {
                        violations.add(
                            "$relPath:${i + 1} renders a raw Box with ${bgMatch.groupValues[1]} background " +
                                "(use LitHubInlineStatusPill instead)",
                        )
                    }
                }
            }
        }

        assertTrue(
            "Found bespoke inline error banners outside :core:designsystem:\n${violations.joinToString("\n")}",
            violations.isEmpty(),
        )
    }
}
