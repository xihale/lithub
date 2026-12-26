package com.lithub.android.core.designsystem.component

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Static guardrail ensuring UI code does not pair Modifier.clickable with stateful roles
 * (Role.Switch, Role.RadioButton, Role.Checkbox, Role.Tab), which omits checked/selected state
 * announcements for TalkBack users. Use Modifier.toggleable or Modifier.selectable instead.
 */
class StatefulRoleGuardrailTest {
    private val statefulRoleRegex = Regex("""\bRole\.(Switch|RadioButton|Checkbox|Tab)\b""")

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

    private fun collectUiSourceFiles(root: File): List<File> {
        val featureModules =
            File(root, "feature")
                .listFiles()
                ?.filter { it.isDirectory }
                ?.map { "feature/${it.name}" }
                ?.sorted()
                .orEmpty()
        val auditedModules = listOf("app", "core/designsystem") + featureModules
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

    private fun extractClickableArgs(
        lines: List<String>,
        startIndex: Int,
    ): String {
        val firstLine = lines[startIndex]
        val tokenOffset = firstLine.indexOf(".clickable(")
        if (tokenOffset < 0) return ""
        val sb = StringBuilder()
        var depth = 0
        var started = false
        val maxEnd = minOf(lines.size, startIndex + 20)
        var lineIdx = startIndex
        while (lineIdx < maxEnd && !(started && depth == 0)) {
            val text = if (lineIdx == startIndex) firstLine.substring(tokenOffset) else lines[lineIdx]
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
    fun noClickableCallsPassStatefulRoles() {
        val root = resolveRepoRoot()
        val files = collectUiSourceFiles(root)
        assertTrue("Expected UI Kotlin sources to audit", files.isNotEmpty())

        val violations = mutableListOf<String>()
        for (file in files) {
            val lines = file.readLines()
            val relPath = file.relativeTo(root).path
            for (i in lines.indices) {
                if (!lines[i].contains(".clickable(")) continue
                val callArgs = extractClickableArgs(lines, i)
                val roleMatch = statefulRoleRegex.find(callArgs)
                if (roleMatch != null) {
                    violations.add(
                        "$relPath:${i + 1} uses .clickable with ${roleMatch.value} " +
                            "(use .toggleable or .selectable instead)",
                    )
                }
            }
        }

        assertTrue(
            "Found .clickable calls with stateful Roles:\n${violations.joinToString("\n")}",
            violations.isEmpty(),
        )
    }
}
