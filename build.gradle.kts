import com.diffplug.gradle.spotless.SpotlessExtension
import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.DetektCreateBaselineTask
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.testing.Test
import org.gradle.process.ExecOperations
import java.io.File
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.time.Duration
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt)
}

val ktlintVersion = libs.versions.ktlint.get()
val kotlinVersion = libs.versions.kotlin.get()
val editorConfigFile = rootProject.file(".editorconfig")
val robolectricOffline = providers.systemProperty("robolectric.offline").orNull
val robolectricDependencyDir = providers.systemProperty("robolectric.dependency.dir").orNull
val robolectricM2Dir = File(providers.systemProperty("user.home").get(), ".m2/repository/org/robolectric")
val robolectricOfflineJarsDir =
    layout.buildDirectory
        .dir("robolectric-offline-jars")
        .get()
        .asFile

object RobolectricOfflineCache {
    fun sync(
        m2Dir: File,
        targetDir: File,
    ) {
        targetDir.mkdirs()
        if (!m2Dir.isDirectory) return
        m2Dir
            .walkTopDown()
            .filter { it.isFile && it.extension == "jar" }
            .forEach { jarFile ->
                val linkPath = targetDir.toPath().resolve(jarFile.name)
                if (!Files.exists(linkPath)) {
                    try {
                        Files.createSymbolicLink(linkPath, jarFile.toPath().toAbsolutePath())
                    } catch (_: FileAlreadyExistsException) {
                        // Created concurrently by another worker.
                    }
                }
            }
    }
}

val resolvedRobolectricDependencyDir: String? =
    when {
        robolectricDependencyDir != null -> robolectricDependencyDir
        robolectricOffline.equals("true", ignoreCase = true) -> {
            RobolectricOfflineCache.sync(robolectricM2Dir, robolectricOfflineJarsDir)
            robolectricOfflineJarsDir.absolutePath
        }
        else -> null
    }

spotless {
    kotlin {
        target("build-logic/**/*.kt")
        targetExclude("build-logic/**/build/**/*.kt")
        ktlint(ktlintVersion).setEditorConfigPath(editorConfigFile)
    }
    kotlinGradle {
        target("*.gradle.kts", "build-logic/**/*.gradle.kts")
        targetExclude("build-logic/**/build/**/*.gradle.kts")
        ktlint(ktlintVersion).setEditorConfigPath(editorConfigFile)
    }
}

subprojects {
    apply(plugin = "com.diffplug.spotless")

    // Keep kotlin-metadata-jvm in Hilt/KSP annotation processor classpaths aligned with Kotlin
    // until Hilt ships a release bundling metadata reader support for the upgraded Kotlin version.
    configurations.configureEach {
        if (name.startsWith("hiltAnnotationProcessor") || name.startsWith("ksp")) {
            resolutionStrategy.force("org.jetbrains.kotlin:kotlin-metadata-jvm:$kotlinVersion")
        }
    }

    extensions.configure<SpotlessExtension> {
        kotlin {
            target("src/**/*.kt")
            targetExclude("**/build/**/*.kt")
            ktlint(ktlintVersion).setEditorConfigPath(editorConfigFile)
        }
        kotlinGradle {
            target("*.gradle.kts")
            ktlint(ktlintVersion).setEditorConfigPath(editorConfigFile)
        }
    }

    tasks.withType<Test>().configureEach {
        timeout.set(Duration.ofMinutes(10))
    }

    if (robolectricOffline != null || resolvedRobolectricDependencyDir != null) {
        val m2Dir = robolectricM2Dir
        val offlineJarsDir = robolectricOfflineJarsDir
        val needsSync = robolectricDependencyDir == null && robolectricOffline.equals("true", ignoreCase = true)
        tasks.withType<Test>().configureEach {
            if (robolectricOffline != null) {
                systemProperty("robolectric.offline", robolectricOffline)
            }
            if (resolvedRobolectricDependencyDir != null) {
                systemProperty("robolectric.dependency.dir", resolvedRobolectricDependencyDir)
            }
            if (needsSync) {
                doFirst {
                    if (!offlineJarsDir.isDirectory) {
                        RobolectricOfflineCache.sync(m2Dir, offlineJarsDir)
                    }
                }
            }
        }
    }
}

dependencies {
    detektPlugins(project(":detekt-rules"))
}

detekt {
    buildUponDefaultConfig = true
    allRules = false
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    baseline = file("$rootDir/config/detekt/baseline.xml")
    parallel = true
    ignoreFailures = false
    autoCorrect = false
    source.setFrom(
        files(subprojects.map { it.file("src") }),
        fileTree("build-logic") {
            include("**/*.kt")
            exclude("**/build/**")
        },
    )
}

tasks.withType<Detekt>().configureEach {
    jvmTarget = "21"
    ignoreFailures = false
    reports {
        html.required.set(true)
        xml.required.set(true)
        txt.required.set(false)
        sarif.required.set(true)
    }
}

val composeUiSourceDirs =
    subprojects
        .filter { it.path == ":app" || it.path == ":core:designsystem" || it.path.startsWith(":feature:") }
        .map { it.file("src/main/kotlin") }

tasks.register<Detekt>("detektTouchTargets") {
    group = "verification"
    description = "Runs the DESIGN.md §4.2 Sub48dpClickableControl Detekt guardrail on Compose UI sources."
    buildUponDefaultConfig = false
    allRules = false
    config.setFrom(files("$rootDir/config/detekt/touch-targets.yml"))
    setSource(files(composeUiSourceDirs))
    include("**/*.kt")
    exclude("**/build/**")
    parallel = true
    ignoreFailures = false
    autoCorrect = false
}

tasks.withType<DetektCreateBaselineTask>().configureEach {
    jvmTarget = "21"
}

abstract class InstallGitHooksTask : DefaultTask() {
    @get:Inject
    abstract val execOperations: ExecOperations

    @get:Internal
    abstract val repoRootDir: DirectoryProperty

    @get:Internal
    abstract val hooksDir: DirectoryProperty

    @TaskAction
    fun install() {
        val hooksDirectory = hooksDir.get().asFile
        if (!hooksDirectory.isDirectory) {
            throw GradleException("Git hooks directory does not exist: ${hooksDirectory.path}")
        }

        val hookFiles = hooksDirectory.listFiles()?.filter { it.isFile }.orEmpty()
        if (hookFiles.isEmpty()) {
            throw GradleException("No Git hook scripts found in: ${hooksDirectory.path}")
        }

        hookFiles.forEach { hookFile ->
            if (!hookFile.setExecutable(true, false)) {
                throw GradleException("Failed to make Git hook executable: ${hookFile.path}")
            }
        }

        execOperations.exec {
            workingDir(repoRootDir.get().asFile)
            commandLine("git", "config", "core.hooksPath", ".githooks")
        }

        logger.lifecycle("Installed Git hooks: core.hooksPath set to .githooks")
    }
}

tasks.register<InstallGitHooksTask>("installGitHooks") {
    group = "verification"
    description = "Configures Git to use versioned hooks in .githooks and marks hook scripts executable."
    repoRootDir.set(layout.projectDirectory)
    hooksDir.set(layout.projectDirectory.dir(".githooks"))
}

abstract class CheckHardcodedComposeStringsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val kotlinSourceFiles: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val baselineFile: RegularFileProperty

    @get:Internal
    abstract val repoRootDir: DirectoryProperty

    @TaskAction
    fun check() {
        val rootDir = repoRootDir.get().asFile
        val baseline = loadBaseline(baselineFile.get().asFile)
        val findingsByFile = linkedMapOf<String, List<Pair<Int, String>>>()

        kotlinSourceFiles.files
            .asSequence()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.relativeTo(rootDir).invariantSeparatorsPath }
            .forEach { file ->
                val text = file.readText()
                val combined = linkedMapOf<Int, String>()
                if (text.contains("androidx.compose")) {
                    findHardcodedComposeTexts(text).forEach { (line, snippet) ->
                        combined.putIfAbsent(line, snippet)
                    }
                }
                findHardcodedNonComposeUserStrings(text).forEach { (line, snippet) ->
                    combined.putIfAbsent(line, snippet)
                }
                if (combined.isNotEmpty()) {
                    val relPath = file.relativeTo(rootDir).invariantSeparatorsPath
                    findingsByFile[relPath] = combined.entries.sortedBy { it.key }.map { it.key to it.value }
                }
            }

        val violations = mutableListOf<String>()
        findingsByFile.forEach { (relPath, findings) ->
            val allowed = baseline[relPath] ?: 0
            if (findings.size > allowed) {
                val preview =
                    findings.take(10).joinToString("\n") { (line, snippet) ->
                        "    L$line: $snippet"
                    }
                violations += "$relPath: found ${findings.size} hardcoded user-facing string literal(s), " +
                    "baseline allows $allowed\n$preview"
            }
        }

        if (violations.isNotEmpty()) {
            val details = violations.joinToString("\n\n")
            throw GradleException(
                "Detected new hardcoded user-facing strings!\n" +
                    "Move user-facing strings to strings.xml and load them with stringResource(...), " +
                    "pluralStringResource(...), UiText, or context.getString(...).\n\n$details",
            )
        }

        logger.lifecycle(
            "checkHardcodedComposeStrings passed (${findingsByFile.size} legacy baseline file(s) within limits).",
        )
    }

    private fun loadBaseline(file: java.io.File): Map<String, Int> {
        if (!file.isFile) return emptyMap()
        return file
            .readLines()
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { line ->
                val idx = line.lastIndexOf('=')
                if (idx <= 0) return@mapNotNull null
                val path = line.substring(0, idx).trim()
                val count = line.substring(idx + 1).trim().toIntOrNull() ?: return@mapNotNull null
                path to count
            }.toMap()
    }

    private fun findHardcodedComposeTexts(source: String): List<Pair<Int, String>> {
        val singleLineTextRegex = Regex("""\bText\(\s*(?:text\s*=\s*)?"((?:[^"\\]|\\.)*)"\s*[,)]""")
        val multiLineTextCallRegex = Regex("""\bText\(\s*$""")
        val multiLineTextArgRegex = Regex("""^\s*(?:text\s*=\s*)?"((?:[^"\\]|\\.)*)"\s*[,)]?""")
        val singleLineSnackbarRegex = Regex("""\bshowSnackbar\(\s*(?:message\s*=\s*)?"((?:[^"\\]|\\.)*)"\s*[,)]""")
        val multiLineSnackbarCallRegex = Regex("""\bshowSnackbar\(\s*$""")
        val multiLineSnackbarArgRegex = Regex("""^\s*(?:message\s*=\s*)?"((?:[^"\\]|\\.)*)"\s*[,)]?""")
        val namedParamSingleLineRegex =
            Regex("""\b(contentDescription|title|subtitle|label|placeholder|actionLabel)\s*=\s*"((?:[^"\\]|\\.)*)"""")
        val namedParamMultiLineRegex =
            Regex("""\b(contentDescription|title|subtitle|label|placeholder|actionLabel)\s*=\s*$""")
        val composableDefaultParamSingleLineRegex =
            Regex("""\b([A-Za-z_][A-Za-z0-9_]*)\s*:\s*String\??\s*=\s*"((?:[^"\\]|\\.)*)"""")
        val composableDefaultParamMultiLineRegex =
            Regex("""\b([A-Za-z_][A-Za-z0-9_]*)\s*:\s*String\??\s*=\s*$""")
        val standaloneLiteralRegex = Regex("""^\s*"((?:[^"\\]|\\.)*)"\s*[,)]?""")
        val templateExprRegex = Regex("""\$\{[^}]*}|\$[A-Za-z_][A-Za-z0-9_]*""")
        val wordRegex = Regex("""[A-Za-z]{2,}""")
        val debugLabelIdentifierRegex = Regex("""^[a-z][A-Za-z0-9_.-]*$""")
        val pascalCaseDebugLabelRegex = Regex("""^[A-Z][a-z0-9]+(?:[A-Z][A-Za-z0-9]*)+$""")
        val previewAnnotationRegex = Regex("""^\s*@Preview\b""")
        val composableAnnotationRegex = Regex("""^\s*@Composable\b""")
        val funDeclRegex = Regex("""\bfun\b""")
        val nonFunDeclRegex =
            Regex(
                """^\s*(?:(?:public|internal|private|protected|sealed|data|value|enum|abstract|open|final)\s+)*(?:class|interface|object|typealias|val|var)\b""",
            )
        val ignoredComposableDefaultParams =
            setOf(
                "contentType",
                "keyPrefix",
                "animationLabel",
                "animationLabelPrefix",
                "testTag",
                "route",
                "repoFullName",
                "primaryLanguage",
            )

        val lines = source.lines()
        val findings = mutableListOf<Pair<Int, String>>()
        val recordedLines = hashSetOf<Int>()

        fun isNonUiDefaultParam(paramName: String): Boolean {
            if (paramName in ignoredComposableDefaultParams) return true
            return paramName.endsWith("Key") ||
                paramName.endsWith("KeyPrefix") ||
                paramName.endsWith("ContentType") ||
                paramName.endsWith("TestTag") ||
                paramName.endsWith("AnimationLabel") ||
                paramName.endsWith("LabelPrefix")
        }

        fun countUnquotedParens(line: String): Pair<Int, Int> {
            var opens = 0
            var closes = 0
            var inString = false
            var i = 0
            while (i < line.length) {
                val c = line[i]
                if (!inString && c == '/' && i + 1 < line.length && line[i + 1] == '/') {
                    break
                }
                if (c == '\\' && inString) {
                    i += 2
                    continue
                }
                if (c == '"') {
                    inString = !inString
                } else if (!inString) {
                    if (c == '(') opens++
                    if (c == ')') closes++
                }
                i++
            }
            return opens to closes
        }

        fun isUserFacingLiteral(
            rawLiteral: String,
            paramName: String? = null,
        ): Boolean {
            val stripped = templateExprRegex.replace(rawLiteral, " ").trim()
            if (!wordRegex.containsMatchIn(stripped)) return false
            if (paramName == "label") {
                val collapsed = templateExprRegex.replace(rawLiteral, "").trim()
                if (debugLabelIdentifierRegex.matches(collapsed) || pascalCaseDebugLabelRegex.matches(collapsed)) {
                    return false
                }
            }
            return true
        }

        fun recordFinding(
            lineNumber: Int,
            snippet: String,
        ) {
            if (recordedLines.add(lineNumber)) {
                findings += lineNumber to snippet
            }
        }

        var inPreviewAnnotation = false
        var inPreviewBody = false
        var previewBraceDepth = 0
        var inBlockComment = false
        var pendingComposableFun = false
        var inComposableParams = false
        var hasSeenComposableParamOpen = false
        var composableParamParenDepth = 0

        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val trimmed = line.trim()

            if (inBlockComment) {
                if (trimmed.contains("*/")) {
                    inBlockComment = false
                }
                index++
                continue
            }
            if (trimmed.startsWith("/*")) {
                if (!trimmed.contains("*/")) {
                    inBlockComment = true
                }
                index++
                continue
            }
            if (trimmed.startsWith("//") || trimmed.startsWith("*")) {
                index++
                continue
            }

            if (previewAnnotationRegex.containsMatchIn(line)) {
                inPreviewAnnotation = true
                pendingComposableFun = false
                inComposableParams = false
                hasSeenComposableParamOpen = false
                composableParamParenDepth = 0
                index++
                continue
            }

            if (inPreviewAnnotation || inPreviewBody) {
                val opens = line.count { it == '{' }
                val closes = line.count { it == '}' }
                if (inPreviewAnnotation && opens > 0) {
                    inPreviewAnnotation = false
                    inPreviewBody = true
                    previewBraceDepth = opens - closes
                    if (previewBraceDepth <= 0) {
                        inPreviewBody = false
                    }
                } else if (inPreviewBody) {
                    previewBraceDepth += opens - closes
                    if (previewBraceDepth <= 0) {
                        inPreviewBody = false
                    }
                }
                index++
                continue
            }

            if (!inComposableParams) {
                if (composableAnnotationRegex.containsMatchIn(line)) {
                    pendingComposableFun = true
                }
                if (pendingComposableFun) {
                    if (funDeclRegex.containsMatchIn(line)) {
                        pendingComposableFun = false
                        inComposableParams = true
                        hasSeenComposableParamOpen = false
                        composableParamParenDepth = 0
                    } else if (nonFunDeclRegex.containsMatchIn(line)) {
                        pendingComposableFun = false
                    }
                }
            }

            if (inComposableParams) {
                val (opens, closes) = countUnquotedParens(line)
                if (opens > 0) {
                    hasSeenComposableParamOpen = true
                }
                composableParamParenDepth += opens - closes

                // 7. Single-line hardcoded String default parameter on @Composable function
                composableDefaultParamSingleLineRegex.findAll(line).forEach { match ->
                    val paramName = match.groupValues[1]
                    val literal = match.groupValues[2]
                    if (!isNonUiDefaultParam(paramName) && isUserFacingLiteral(literal, paramName)) {
                        recordFinding(index + 1, trimmed)
                    }
                }

                // 8. Multi-line hardcoded String default parameter on @Composable function
                val multiDefaultMatch = composableDefaultParamMultiLineRegex.find(line)
                if (multiDefaultMatch != null) {
                    val paramName = multiDefaultMatch.groupValues[1]
                    if (!isNonUiDefaultParam(paramName)) {
                        val lookaheadEnd = minOf(lines.lastIndex, index + 2)
                        for (nextIndex in (index + 1)..lookaheadEnd) {
                            val nextLine = lines[nextIndex]
                            val nextTrimmed = nextLine.trim()
                            if (nextTrimmed.startsWith("//")) continue
                            val literalMatch = standaloneLiteralRegex.find(nextLine)
                            if (literalMatch != null && isUserFacingLiteral(literalMatch.groupValues[1], paramName)) {
                                recordFinding(nextIndex + 1, nextTrimmed)
                            }
                            break
                        }
                    }
                }

                if (hasSeenComposableParamOpen && composableParamParenDepth <= 0) {
                    inComposableParams = false
                    hasSeenComposableParamOpen = false
                    composableParamParenDepth = 0
                }
            }

            // 1. Single-line Text("...") or Text(text = "...")
            val singleTextMatch = singleLineTextRegex.find(line)
            if (singleTextMatch != null && isUserFacingLiteral(singleTextMatch.groupValues[1])) {
                recordFinding(index + 1, trimmed)
            }

            // 2. Multi-line Text(\n "...")
            if (multiLineTextCallRegex.containsMatchIn(line)) {
                val lookaheadEnd = minOf(lines.lastIndex, index + 3)
                for (nextIndex in (index + 1)..lookaheadEnd) {
                    val nextLine = lines[nextIndex]
                    val nextTrimmed = nextLine.trim()
                    if (nextTrimmed.startsWith("//")) continue
                    val argMatch = multiLineTextArgRegex.find(nextLine)
                    if (argMatch != null && isUserFacingLiteral(argMatch.groupValues[1])) {
                        recordFinding(nextIndex + 1, nextTrimmed)
                    }
                    break
                }
            }

            // 3. Single-line showSnackbar("...") or showSnackbar(message = "...")
            val singleSnackbarMatch = singleLineSnackbarRegex.find(line)
            if (singleSnackbarMatch != null && isUserFacingLiteral(singleSnackbarMatch.groupValues[1])) {
                recordFinding(index + 1, trimmed)
            }

            // 4. Multi-line showSnackbar(\n "...")
            if (multiLineSnackbarCallRegex.containsMatchIn(line)) {
                val lookaheadEnd = minOf(lines.lastIndex, index + 3)
                for (nextIndex in (index + 1)..lookaheadEnd) {
                    val nextLine = lines[nextIndex]
                    val nextTrimmed = nextLine.trim()
                    if (nextTrimmed.startsWith("//")) continue
                    val argMatch = multiLineSnackbarArgRegex.find(nextLine)
                    if (argMatch != null && isUserFacingLiteral(argMatch.groupValues[1])) {
                        recordFinding(nextIndex + 1, nextTrimmed)
                    }
                    break
                }
            }

            // 5. Single-line named UI parameters: contentDescription, title, subtitle, label, placeholder, actionLabel
            namedParamSingleLineRegex.findAll(line).forEach { match ->
                val paramName = match.groupValues[1]
                val literal = match.groupValues[2]
                if (isUserFacingLiteral(literal, paramName)) {
                    recordFinding(index + 1, trimmed)
                }
            }

            // 6. Multi-line named UI parameters: param =\n "..."
            val multiNamedMatch = namedParamMultiLineRegex.find(line)
            if (multiNamedMatch != null) {
                val paramName = multiNamedMatch.groupValues[1]
                val lookaheadEnd = minOf(lines.lastIndex, index + 2)
                for (nextIndex in (index + 1)..lookaheadEnd) {
                    val nextLine = lines[nextIndex]
                    val nextTrimmed = nextLine.trim()
                    if (nextTrimmed.startsWith("//")) continue
                    val literalMatch = standaloneLiteralRegex.find(nextLine)
                    if (literalMatch != null && isUserFacingLiteral(literalMatch.groupValues[1], paramName)) {
                        recordFinding(nextIndex + 1, nextTrimmed)
                    }
                    break
                }
            }

            index++
        }
        return findings
    }

    private fun findHardcodedNonComposeUserStrings(source: String): List<Pair<Int, String>> {
        val statusMessageSingleLineRegex =
            Regex("""\bstatusMessage(?:\.value)?\s*=\s*"((?:[^"\\]|\\.)*)"""")
        val statusMessageMultiLineRegex =
            Regex("""\bstatusMessage(?:\.value)?\s*=\s*$""")
        val onStatusMessageSingleLineRegex =
            Regex("""\bonStatusMessage\(\s*"((?:[^"\\]|\\.)*)"\s*[,)]""")
        val onStatusMessageMultiLineRegex =
            Regex("""\bonStatusMessage\(\s*$""")
        val customErrorSingleLineRegex =
            Regex("""\bGitHubError\.CustomMessage\(\s*(?:message\s*=\s*)?"((?:[^"\\]|\\.)*)"\s*[,)]""")
        val customErrorMultiLineRegex =
            Regex("""\bGitHubError\.CustomMessage\(\s*$""")
        val notificationSetterSingleLineRegex =
            Regex(
                """\.(setContentTitle|setContentText|setBigContentTitle|setSummaryText|setShortCriticalText)\(\s*"((?:[^"\\]|\\.)*)"\s*[,)]""",
            )
        val notificationSetterMultiLineRegex =
            Regex(
                """\.(setContentTitle|setContentText|setBigContentTitle|setSummaryText|setShortCriticalText)\(\s*$""",
            )
        val notificationChannelSingleLineRegex =
            Regex("""\bNotificationChannel\(\s*[^,]+,\s*"((?:[^"\\]|\\.)*)"\s*,""")
        val notificationChannelMultiLineRegex =
            Regex("""\bNotificationChannel\(\s*$""")
        val standaloneLiteralRegex = Regex("""^\s*(?:message\s*=\s*)?"((?:[^"\\]|\\.)*)"\s*[,)]?""")
        val templateExprRegex = Regex("""\$\{[^}]*}|\$[A-Za-z_][A-Za-z0-9_]*""")
        val wordRegex = Regex("""[A-Za-z]{2,}""")

        val lines = source.lines()
        val findings = mutableListOf<Pair<Int, String>>()
        val recordedLines = hashSetOf<Int>()

        fun isUserFacingLiteral(rawLiteral: String): Boolean {
            val stripped = templateExprRegex.replace(rawLiteral, " ").trim()
            return wordRegex.containsMatchIn(stripped)
        }

        fun recordFinding(
            lineNumber: Int,
            snippet: String,
        ) {
            if (recordedLines.add(lineNumber)) {
                findings += lineNumber to snippet
            }
        }

        var inBlockComment = false
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val trimmed = line.trim()

            if (inBlockComment) {
                if (trimmed.contains("*/")) {
                    inBlockComment = false
                }
                index++
                continue
            }
            if (trimmed.startsWith("/*")) {
                if (!trimmed.contains("*/")) {
                    inBlockComment = true
                }
                index++
                continue
            }
            if (trimmed.startsWith("//") || trimmed.startsWith("*")) {
                index++
                continue
            }

            // 1. statusMessage = "..." / statusMessage.value = "..."
            val statusSingle = statusMessageSingleLineRegex.find(line)
            if (statusSingle != null && isUserFacingLiteral(statusSingle.groupValues[1])) {
                recordFinding(index + 1, trimmed)
            } else if (statusMessageMultiLineRegex.containsMatchIn(line)) {
                val lookaheadEnd = minOf(lines.lastIndex, index + 2)
                for (nextIndex in (index + 1)..lookaheadEnd) {
                    val nextLine = lines[nextIndex]
                    val nextTrimmed = nextLine.trim()
                    if (nextTrimmed.startsWith("//")) continue
                    val literalMatch = standaloneLiteralRegex.find(nextLine)
                    if (literalMatch != null && isUserFacingLiteral(literalMatch.groupValues[1])) {
                        recordFinding(nextIndex + 1, nextTrimmed)
                    }
                    break
                }
            }

            // 2. onStatusMessage("...")
            val onStatusSingle = onStatusMessageSingleLineRegex.find(line)
            if (onStatusSingle != null && isUserFacingLiteral(onStatusSingle.groupValues[1])) {
                recordFinding(index + 1, trimmed)
            } else if (onStatusMessageMultiLineRegex.containsMatchIn(line)) {
                val lookaheadEnd = minOf(lines.lastIndex, index + 2)
                for (nextIndex in (index + 1)..lookaheadEnd) {
                    val nextLine = lines[nextIndex]
                    val nextTrimmed = nextLine.trim()
                    if (nextTrimmed.startsWith("//")) continue
                    val literalMatch = standaloneLiteralRegex.find(nextLine)
                    if (literalMatch != null && isUserFacingLiteral(literalMatch.groupValues[1])) {
                        recordFinding(nextIndex + 1, nextTrimmed)
                    }
                    break
                }
            }

            // 3. GitHubError.CustomMessage("...")
            val customErrorSingle = customErrorSingleLineRegex.find(line)
            if (customErrorSingle != null && isUserFacingLiteral(customErrorSingle.groupValues[1])) {
                recordFinding(index + 1, trimmed)
            } else if (customErrorMultiLineRegex.containsMatchIn(line)) {
                val lookaheadEnd = minOf(lines.lastIndex, index + 2)
                for (nextIndex in (index + 1)..lookaheadEnd) {
                    val nextLine = lines[nextIndex]
                    val nextTrimmed = nextLine.trim()
                    if (nextTrimmed.startsWith("//")) continue
                    val literalMatch = standaloneLiteralRegex.find(nextLine)
                    if (literalMatch != null && isUserFacingLiteral(literalMatch.groupValues[1])) {
                        recordFinding(nextIndex + 1, nextTrimmed)
                    }
                    break
                }
            }

            // 4. NotificationCompat.Builder setters with hardcoded literals
            val notifSetterSingle = notificationSetterSingleLineRegex.find(line)
            if (notifSetterSingle != null && isUserFacingLiteral(notifSetterSingle.groupValues[2])) {
                recordFinding(index + 1, trimmed)
            } else if (notificationSetterMultiLineRegex.containsMatchIn(line)) {
                val lookaheadEnd = minOf(lines.lastIndex, index + 2)
                for (nextIndex in (index + 1)..lookaheadEnd) {
                    val nextLine = lines[nextIndex]
                    val nextTrimmed = nextLine.trim()
                    if (nextTrimmed.startsWith("//")) continue
                    val literalMatch = standaloneLiteralRegex.find(nextLine)
                    if (literalMatch != null && isUserFacingLiteral(literalMatch.groupValues[1])) {
                        recordFinding(nextIndex + 1, nextTrimmed)
                    }
                    break
                }
            }

            // 5. NotificationChannel(id, "Hardcoded Name", importance)
            val channelSingle = notificationChannelSingleLineRegex.find(line)
            if (channelSingle != null && isUserFacingLiteral(channelSingle.groupValues[1])) {
                recordFinding(index + 1, trimmed)
            } else if (notificationChannelMultiLineRegex.containsMatchIn(line)) {
                var argCount = 0
                val lookaheadEnd = minOf(lines.lastIndex, index + 4)
                for (nextIndex in (index + 1)..lookaheadEnd) {
                    val nextLine = lines[nextIndex]
                    val nextTrimmed = nextLine.trim()
                    if (nextTrimmed.startsWith("//") || nextTrimmed.isEmpty()) continue
                    argCount++
                    if (argCount == 2) {
                        val literalMatch = standaloneLiteralRegex.find(nextLine)
                        if (literalMatch != null && isUserFacingLiteral(literalMatch.groupValues[1])) {
                            recordFinding(nextIndex + 1, nextTrimmed)
                        }
                        break
                    }
                }
            }

            index++
        }
        return findings
    }
}

tasks.register<CheckHardcodedComposeStringsTask>("checkHardcodedComposeStrings") {
    group = "verification"
    description = "Fails if new hardcoded user-facing Compose UI string literals are added."
    repoRootDir.set(layout.projectDirectory)
    baselineFile.set(layout.projectDirectory.file("config/i18n/hardcoded-compose-strings-baseline.txt"))
    kotlinSourceFiles.from(
        subprojects.map { subproject ->
            subproject.fileTree("src/main/kotlin") {
                include("**/*.kt")
            }
        },
    )
}
