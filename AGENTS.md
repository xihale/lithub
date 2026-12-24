# AGENTS.md

Instructions for developers and coding agents working in `xihale/lithub`.

## Project Structure

LitHub is a multi-module Android application declared in `settings.gradle.kts` with 12 Gradle modules:

- `:app` — Application entry point, navigation, DI graph, and Android Lint aggregator (`checkDependencies = true`)
- `:core:model` — Pure Kotlin/JVM domain models (`kotlin.jvm` plugin)
- `:core:designsystem`, `:core:network`, `:core:database`, `:core:data` — Core Android library modules
- `:feature:today`, `:feature:inbox`, `:feature:repo`, `:feature:pr`, `:feature:search`, `:feature:user` — Feature Android library modules

## Environment Setup

- **JDK 21**: Required by `jvmToolchain(21)` and `JavaVersion.VERSION_21` across all modules. Verify with `java -version` and ensure `JAVA_HOME` points to a JDK 21 installation.
- **Android SDK Platform 37**: All Android modules compile against `compileSdk = 37` (with `android.suppressUnsupportedCompileSdk=37.0` in `gradle.properties`). Ensure `ANDROID_HOME` is configured, SDK licenses are accepted, and platform 37 is installed:
  ```bash
  yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses
  "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --install "platforms;android-37.0"
  ```
- **Secrets / `local.properties`**: Not required for local debug builds, unit tests, or lint. When `local.properties` and `LITHUB_GITHUB_CLIENT_ID` are absent, `app/build.gradle.kts` defaults `GITHUB_CLIENT_ID` to `""`.

## Verification Commands

Run these exact Gradle commands before opening or updating a pull request. They match the parallel jobs in `.github/workflows/ci.yml`:

- **Debug build** (compilation, KSP/Hilt code generation, and debug APK packaging):
  ```bash
  ./gradlew :app:assembleDebug
  ```
- **Unit tests** (pure JVM tests in `:core:model` plus all 11 Android module debug unit test suites):
  ```bash
  ./gradlew :core:model:test testDebugUnitTest
  ```
- **Android Lint** (enforces lint rules across `:app` and all dependent modules, including `MissingTranslation` as an error):
  ```bash
  ./gradlew :app:lintDebug
  ```

## Diagnostic Reports

- **JUnit XML test reports**: `**/build/test-results/**/*.xml` (HTML summaries under `**/build/reports/tests/`)
- **Android Lint reports**: `app/build/reports/lint-results-debug.html` (and `app/build/reports/lint-results-debug.xml`)
