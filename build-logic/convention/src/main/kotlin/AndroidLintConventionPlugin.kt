import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.dsl.Lint
import java.io.File
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidLintConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        val rootLintConfig = target.isolated.rootProject.projectDirectory.file("lint.xml").asFile

        target.pluginManager.withPlugin("com.android.application") {
            target.extensions.configure<ApplicationExtension> {
                lint {
                    configureSharedLint(rootLintConfig)
                }
            }
        }

        target.pluginManager.withPlugin("com.android.library") {
            target.extensions.configure<LibraryExtension> {
                lint {
                    configureSharedLint(rootLintConfig)
                }
            }
        }
    }
}

private fun Lint.configureSharedLint(rootLintConfig: File) {
    lintConfig = rootLintConfig
    abortOnError = true
    warningsAsErrors = true
}
