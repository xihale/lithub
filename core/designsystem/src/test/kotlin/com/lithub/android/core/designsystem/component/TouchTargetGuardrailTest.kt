package com.lithub.android.core.designsystem.component

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Automated guardrail enforcing DESIGN.md §4.2:
 * All interactive icons, avatars, tabs, chips, and inline actions across
 * :core:designsystem and all six :feature:* modules must expose at least a
 * 48dp x 48dp touch target without sub-48dp size overrides.
 */
class TouchTargetGuardrailTest {
    private val auditedModules =
        listOf(
            "core/designsystem",
            "feature/inbox",
            "feature/pr",
            "feature/repo",
            "feature/search",
            "feature/today",
            "feature/user",
        )

    private val sub48DpSizeRegex = Regex("""\.(?:size|width|height)\(\s*(\d+(?:\.\d+)?)\.dp\s*\)""")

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

    private fun collectAuditedSourceFiles(): List<File> {
        val root = resolveRepoRoot()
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

    private fun extractCallHeader(
        lines: List<String>,
        startIndex: Int,
        callToken: String,
    ): String {
        val sb = StringBuilder()
        var depth = 0
        var started = false
        val firstLine = lines[startIndex]
        val tokenOffset = firstLine.indexOf(callToken)
        if (tokenOffset < 0) return ""
        val maxEnd = minOf(lines.size, startIndex + 20)
        for (lineIdx in startIndex until maxEnd) {
            val text = if (lineIdx == startIndex) firstLine.substring(tokenOffset) else lines[lineIdx]
            sb.append(text).append('\n')
            for (ch in text) {
                if (ch == '(') {
                    depth++
                    started = true
                } else if (ch == ')') {
                    depth--
                    if (started && depth == 0) {
                        return sb.toString()
                    }
                }
            }
        }
        return sb.toString()
    }

    @Test
    fun designSystemTouchTargetConstantsMeet48dpMinimum() {
        assertTrue(
            "LitHubMinTouchTargetSize must be at least 48.dp per DESIGN.md §4.2",
            LitHubMinTouchTargetSize >= 48.dp,
        )
        assertTrue(
            "LitHubTouchTargetClusterSpacing must be at least 4.dp on the 4dp baseline grid",
            LitHubTouchTargetClusterSpacing >= 4.dp,
        )
    }

    @Test
    fun noIconButtonOverridesHitBoxBelow48dp() {
        val root = resolveRepoRoot()
        val violations = mutableListOf<String>()
        val callTokens = listOf("IconButton(", "LitHubIconButton(")

        for (file in collectAuditedSourceFiles()) {
            val lines = file.readLines()
            val relPath = file.relativeTo(root).path
            for (i in lines.indices) {
                val line = lines[i]
                if (line.trimStart().startsWith("fun ")) continue
                val matchedToken = callTokens.firstOrNull { line.contains(it) } ?: continue
                val header = extractCallHeader(lines, i, matchedToken)
                for (match in sub48DpSizeRegex.findAll(header)) {
                    val dpValue = match.groupValues[1].toDoubleOrNull() ?: continue
                    if (dpValue < 48.0) {
                        violations.add("$relPath:${i + 1} overrides $matchedToken to ${dpValue}dp (< 48dp)")
                    }
                }
            }
        }

        assertTrue(
            "Found IconButton call sites shrinking hit boxes below 48dp:\n${violations.joinToString("\n")}",
            violations.isEmpty(),
        )
    }

    @Test
    fun noSub48dpClickableIconsExistDirectly() {
        val root = resolveRepoRoot()
        val violations = mutableListOf<String>()
        val iconCallRegex = Regex("""\bIcon\(""")

        for (file in collectAuditedSourceFiles()) {
            val lines = file.readLines()
            val relPath = file.relativeTo(root).path
            for (i in lines.indices) {
                if (!iconCallRegex.containsMatchIn(lines[i])) continue
                val header = extractCallHeader(lines, i, "Icon(")
                if (!header.contains(".clickable")) continue
                val hasSub48 =
                    sub48DpSizeRegex.findAll(header).any {
                        (it.groupValues[1].toDoubleOrNull() ?: 48.0) < 48.0
                    }
                if (hasSub48) {
                    violations.add("$relPath:${i + 1} attaches .clickable directly to a sub-48dp Icon")
                }
            }
        }

        assertTrue(
            "Found clickable sub-48dp Icon call sites (wrap with LitHubIconButton instead):\n${violations.joinToString(
                "\n",
            )}",
            violations.isEmpty(),
        )
    }

    @Test
    fun sharedDesignSystemPrimitivesEnforce48dpTouchTargets() {
        val root = resolveRepoRoot()

        val avatarSource =
            File(
                root,
                "core/designsystem/src/main/kotlin/com/lithub/android/core/designsystem/component/LitHubAvatar.kt",
            ).readText()
        assertTrue(
            "LitHubAvatar must enforce LitHubMinTouchTargetSize when onClick is non-null",
            avatarSource.contains("LitHubMinTouchTargetSize") && avatarSource.contains("if (onClick != null)"),
        )

        val componentsSource =
            File(
                root,
                "core/designsystem/src/main/kotlin/com/lithub/android/core/designsystem/component/LitHubComponents.kt",
            ).readText()
        assertTrue(
            "LitHubRepoRow must separate clickable owner avatar from parent row click target",
            componentsSource.contains("hasClickableOwner") && componentsSource.contains("Alignment.TopStart"),
        )

        val commentSource =
            File(
                root,
                "core/designsystem/src/main/kotlin/com/lithub/android/core/designsystem/component/" +
                    "LitHubCommentComponents.kt",
            ).readText()
        assertTrue(
            "LitHubCommentComponents must wrap inline tabs/actions in LitHubTouchTarget and LitHubIconButton",
            commentSource.contains("LitHubTouchTarget(") && commentSource.contains("LitHubIconButton("),
        )

        val prCollabSource =
            File(
                root,
                "feature/pr/src/main/kotlin/com/lithub/android/feature/pr/PrCollabComponents.kt",
            ).readText()
        assertTrue(
            "PrCollabComponents must wrap clickable triage chips in LitHubTouchTarget",
            prCollabSource.contains("LitHubTouchTarget("),
        )
    }
}
