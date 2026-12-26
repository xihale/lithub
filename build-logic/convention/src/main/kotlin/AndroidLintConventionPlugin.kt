import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.dsl.Lint
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import java.io.File

class AndroidLintConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        val rootLintConfig =
            target.isolated.rootProject.projectDirectory
                .file("lint.xml")
                .asFile
        val moduleLintBaseline =
            target.layout.projectDirectory
                .file("lint-baseline.xml")
                .asFile

        target.pluginManager.withPlugin("com.android.application") {
            target.extensions.configure<ApplicationExtension> {
                lint {
                    configureSharedLint(rootLintConfig, moduleLintBaseline)
                }
            }
        }

        target.pluginManager.withPlugin("com.android.library") {
            target.extensions.configure<LibraryExtension> {
                lint {
                    configureSharedLint(rootLintConfig, moduleLintBaseline)
                }
            }
        }
    }
}

private fun Lint.configureSharedLint(
    rootLintConfig: File,
    moduleLintBaseline: File,
) {
    lintConfig = rootLintConfig
    baseline = moduleLintBaseline
    abortOnError = true
    warningsAsErrors = true
}
