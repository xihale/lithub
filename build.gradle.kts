import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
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
