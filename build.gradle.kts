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
                if (!text.contains("androidx.compose")) return@forEach
                val findings = findHardcodedComposeTexts(text)
                if (findings.isNotEmpty()) {
                    val relPath = file.relativeTo(rootDir).invariantSeparatorsPath
                    findingsByFile[relPath] = findings
                }
            }

        val violations = mutableListOf<String>()
        findingsByFile.forEach { (relPath, findings) ->
            val allowed = baseline[relPath] ?: 0
            if (findings.size > allowed) {
                val preview =
                    findings.take(5).joinToString("\n") { (line, snippet) ->
                        "    L$line: $snippet"
                    }
                violations += "$relPath: found ${findings.size} hardcoded Compose Text literal(s), " +
                    "baseline allows $allowed\n$preview"
            }
        }

        if (violations.isNotEmpty()) {
            val details = violations.joinToString("\n\n")
            throw GradleException(
                "Detected new hardcoded Compose UI strings!\n" +
                    "Move user-facing strings to strings.xml and load them with stringResource(...) or " +
                    "pluralStringResource(...).\n\n$details",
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
        val singleLineRegex = Regex("""\bText\(\s*(?:text\s*=\s*)?"((?:[^"\\]|\\.)*)"\s*[,)]""")
        val multiLineTextCallRegex = Regex("""\bText\(\s*$""")
        val multiLineTextArgRegex = Regex("""^\s*(?:text\s*=\s*)?"((?:[^"\\]|\\.)*)"\s*[,)]?""")
        val templateExprRegex = Regex("""\$\{[^}]*}|\$[A-Za-z_][A-Za-z0-9_]*""")
        val wordRegex = Regex("""[A-Za-z]{2,}""")

        val lines = source.lines()
        val findings = mutableListOf<Pair<Int, String>>()

        fun isUserFacingLiteral(rawLiteral: String): Boolean {
            val stripped = templateExprRegex.replace(rawLiteral, " ").trim()
            return wordRegex.containsMatchIn(stripped)
        }

        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val trimmed = line.trim()
            if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")) {
                index++
                continue
            }

            val singleMatch = singleLineRegex.find(line)
            if (singleMatch != null) {
                val literal = singleMatch.groupValues[1]
                if (isUserFacingLiteral(literal)) {
                    findings += (index + 1) to trimmed
                }
                index++
                continue
            }

            if (multiLineTextCallRegex.containsMatchIn(line)) {
                val lookaheadEnd = minOf(lines.lastIndex, index + 3)
                for (nextIndex in (index + 1)..lookaheadEnd) {
                    val nextLine = lines[nextIndex]
                    val nextTrimmed = nextLine.trim()
                    if (nextTrimmed.startsWith("//")) continue
                    val argMatch = multiLineTextArgRegex.find(nextLine)
                    if (argMatch != null) {
                        val literal = argMatch.groupValues[1]
                        if (isUserFacingLiteral(literal)) {
                            findings += (nextIndex + 1) to nextTrimmed
                        }
                    }
                    break
                }
            }
            index++
        }
        return findings
    }
}

tasks.register<CheckHardcodedComposeStringsTask>("checkHardcodedComposeStrings") {
    group = "verification"
    description = "Fails if new hardcoded user-facing Compose Text(...) string literals are added."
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
