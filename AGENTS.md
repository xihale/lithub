# LitHub Contributor & Agent Guide

This guide documents the required toolchain, local environment setup, Git hook guardrails, and exact Gradle verification commands for `xihale/lithub`.

## 1. Environment Setup

### Required Toolchain
- **JDK 21**: All Kotlin/Android modules target Java/JVM 21 (`jvmToolchain(21)` in `app/build.gradle.kts` and `core/model/build.gradle.kts`).
- **Android SDK Platform**: **Android 16 (API 36)** (`platforms;android-36`).
  - `compileSdk = 36` (defined once in `gradle/libs.versions.toml` as `compileSdk = "36"` and referenced via `libs.versions.compileSdk.get().toInt()` in all 11 Android modules), `minSdk = 26`, `targetSdk = 36`.
  - **Android Gradle Plugin**: `8.13.2` (officially supports up to `compileSdk = 36`).
  - Do **not** raise `compileSdk` above 36 or add `android.suppressUnsupportedCompileSdk` to `gradle.properties` without upgrading AGP and ensuring standard CI runners provide the corresponding Android platform.
  - When updating AndroidX, Jetpack, or third-party Android dependencies in `gradle/libs.versions.toml`, verify every AAR's `minCompileSdk` is `<= 36` via `checkDebugAarMetadata`.
- **Gradle Wrapper**: Always use `./gradlew` (Gradle 8.13).
- **Gradle Configuration Cache**: Enabled by default in `gradle.properties` (`org.gradle.configuration-cache=true`, `org.gradle.configuration-cache.parallel=true`). Keep custom Gradle tasks configuration-cache compatible (avoid `Project` references during task execution).

### Local Configuration (`local.properties`)
Copy `local.properties.example` to `local.properties` at the repository root and configure your local values:

```bash
cp local.properties.example local.properties
```

Properties in `local.properties`:
- `sdk.dir`: Path to your local Android SDK (if `ANDROID_HOME` is not set). It must include `platforms/android-36`.
- `lithub.github.clientId`: GitHub OAuth App Client ID (or set environment variable `LITHUB_GITHUB_CLIENT_ID`).

Never commit `local.properties` or any keystore files (`*.jks`, `*.keystore`).

## 2. Git Hooks Setup

Install the version-controlled Git hooks in `.githooks/` with a single Gradle command:

```bash
./gradlew installGitHooks
```

This sets `git config core.hooksPath .githooks` and ensures all scripts under `.githooks/` are executable.

### Active Hooks
- **`.githooks/pre-commit`**: Runs fast checks on staged files in strict mode (`set -euo pipefail`). It rejects:
  - Unresolved Git merge conflict markers (`<<<<<<<`, `=======`, `>>>>>>>`).
  - Blocked sensitive files (`local.properties`, `*.jks`, `*.keystore`).
- **`.githooks/pre-push`**: Runs the full unit test suite and Android Lint in strict mode before pushing:
  ```bash
  ./gradlew testDebugUnitTest :core:model:test :app:lintDebug
  ```

## 3. Repository Modules

`settings.gradle.kts` defines **12 Gradle modules**:

| Module | Type | Unit Test Task |
| --- | --- | --- |
| `:app` | Android Application | `:app:testDebugUnitTest` |
| `:core:model` | Pure Kotlin JVM Library | `:core:model:test` |
| `:core:designsystem` | Android Library | `:core:designsystem:testDebugUnitTest` |
| `:core:network` | Android Library | `:core:network:testDebugUnitTest` |
| `:core:database` | Android Library | `:core:database:testDebugUnitTest` |
| `:core:data` | Android Library | `:core:data:testDebugUnitTest` |
| `:feature:today` | Android Library | `:feature:today:testDebugUnitTest` |
| `:feature:inbox` | Android Library | `:feature:inbox:testDebugUnitTest` |
| `:feature:repo` | Android Library | `:feature:repo:testDebugUnitTest` |
| `:feature:pr` | Android Library | `:feature:pr:testDebugUnitTest` |
| `:feature:search` | Android Library | `:feature:search:testDebugUnitTest` |
| `:feature:user` | Android Library | `:feature:user:testDebugUnitTest` |

> **Important**: `:core:model` is a pure Kotlin JVM module, so `testDebugUnitTest` does **not** run `:core:model` tests. Always include `:core:model:test` when running the full test suite.

## 4. Local Verification Commands

### Debug Builds
- Assemble the debug APK (verifies all 12 modules and AAR metadata):
  ```bash
  ./gradlew assembleDebug
  ```
- Fast Kotlin compilation check for `:app` and its dependencies:
  ```bash
  ./gradlew :app:compileDebugKotlin
  ```

### Unit Tests (All 12 Modules)
- Run all unit tests across all 12 modules:
  ```bash
  ./gradlew testDebugUnitTest :core:model:test
  ```
- Run tests for individual modules:
  ```bash
  ./gradlew :app:testDebugUnitTest
  ./gradlew :core:model:test
  ./gradlew :core:designsystem:testDebugUnitTest
  ./gradlew :core:network:testDebugUnitTest
  ./gradlew :core:database:testDebugUnitTest
  ./gradlew :core:data:testDebugUnitTest
  ./gradlew :feature:today:testDebugUnitTest
  ./gradlew :feature:inbox:testDebugUnitTest
  ./gradlew :feature:repo:testDebugUnitTest
  ./gradlew :feature:pr:testDebugUnitTest
  ./gradlew :feature:search:testDebugUnitTest
  ./gradlew :feature:user:testDebugUnitTest
  ```

### Android Lint
- Run Android Lint across `:app` and all dependent library modules (`checkDependencies = true`, with `MissingTranslation` enforced as an error in `app/build.gradle.kts`):
  ```bash
  ./gradlew :app:lintDebug
  ```

### Full Pre-Push Verification
- Matches `.githooks/pre-push` exactly:
  ```bash
  ./gradlew testDebugUnitTest :core:model:test :app:lintDebug
  ```

### Local Release Signing & Release Builds
Release packaging tasks (`assembleRelease`, `bundleRelease`, `packageRelease`, `packageReleaseBundle`) depend on `:app:verifyReleaseSigning` and fail closed unless valid release signing credentials are configured or debug release signing is explicitly opted into.

- Verify release signing configuration:
  ```bash
  ./gradlew :app:verifyReleaseSigning
  ```
- Production release signing requires all four properties (via `local.properties`, Gradle `-P` properties, or environment variables):
  - `lithub.release.storeFile` / `LITHUB_RELEASE_STORE_FILE`
  - `lithub.release.storePassword` / `LITHUB_RELEASE_STORE_PASSWORD`
  - `lithub.release.keyAlias` / `LITHUB_RELEASE_KEY_ALIAS`
  - `lithub.release.keyPassword` / `LITHUB_RELEASE_KEY_PASSWORD`
- Local debug-signed release testing (without production keystore credentials):
  ```bash
  ./gradlew :app:assembleRelease -Plithub.allowDebugReleaseSigning=true
  ./gradlew :app:bundleRelease -Plithub.allowDebugReleaseSigning=true
  ```

## 5. Mandatory Rules for Contributors & Coding Agents

1. **Never bypass Git hooks**: Do not pass `--no-verify` (or `-n`) to `git commit` or `git push`.
2. **Never disable or weaken checks**: Do not disable Android Lint rules, suppress lint errors without justification, or skip/weaken unit tests to make builds or hooks pass.
3. **Never commit secrets or conflict markers**: Keep `local.properties`, `*.jks`, and `*.keystore` untracked, and resolve all merge conflict markers before staging.
4. **Keep `AGENTS.md` up to date**: Whenever CI workflows, Gradle tasks, module definitions, or local verification checks change, update `AGENTS.md` in the same pull request.
