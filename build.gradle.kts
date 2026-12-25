import com.diffplug.gradle.spotless.SpotlessExtension
import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.DetektCreateBaselineTask
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt)
}

val ktlintVersion = libs.versions.ktlint.get()
val editorConfigFile = rootProject.file(".editorconfig")

spotless {
    kotlinGradle {
        target("*.gradle.kts")
        ktlint(ktlintVersion).setEditorConfigPath(editorConfigFile)
    }
}

subprojects {
    apply(plugin = "com.diffplug.spotless")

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
    source.setFrom(files(subprojects.map { it.file("src") }))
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
