# AGENTS.md

Guidelines for building, testing, and contributing to **LitHub** with local and CI parity.

## Toolchain & Android SDK Requirements

- **JDK**: Java 21 (enforced via `jvmToolchain(21)` across all modules).
- **Android SDK Platform**: **Android 16 (API 36)** (`platforms;android-36`).
  - `compileSdk = 36` (defined once in `gradle/libs.versions.toml` as `compileSdk = "36"` and referenced via `libs.versions.compileSdk.get().toInt()` in all 11 Android modules).
  - `targetSdk = 36` and `minSdk = 26` in `:app`.
  - **Android Gradle Plugin**: `8.13.2` (officially supports up to `compileSdk = 36`).
  - Do **not** raise `compileSdk` above 36 or add `android.suppressUnsupportedCompileSdk` to `gradle.properties` without upgrading AGP and ensuring standard CI runners provide the corresponding Android platform.
  - When updating AndroidX, Jetpack, or third-party Android dependencies in `gradle/libs.versions.toml`, verify every AAR's `minCompileSdk` is `<= 36` via `checkDebugAarMetadata`.

## Project Modules

LitHub has 12 Gradle modules (see `settings.gradle.kts`):
- **Android Application**: `:app`
- **Android Core Libraries**: `:core:data`, `:core:database`, `:core:designsystem`, `:core:network`
- **Android Feature Libraries**: `:feature:inbox`, `:feature:pr`, `:feature:repo`, `:feature:search`, `:feature:today`, `:feature:user`
- **Pure JVM Library**: `:core:model` (no Android SDK dependency)

## Local Build & Verification Commands

Ensure `ANDROID_HOME` (or `sdk.dir` in `local.properties`) points to an Android SDK installation that includes `platforms/android-36`, and `JAVA_HOME` points to JDK 21.

### Compile & Assemble Debug APK (verifies all 12 modules and AAR metadata)
```bash
./gradlew assembleDebug
```

### Run All Unit Tests (11 Android modules + `:core:model` JVM tests)
```bash
./gradlew testDebugUnitTest :core:model:test
```

### Run Android Lint (includes `MissingTranslation` error checks and module dependency checks)
```bash
./gradlew :app:lintDebug
```

### Run Targeted Module Verification
```bash
# Example: compile and test a single module
./gradlew :core:network:testDebugUnitTest
./gradlew :core:model:test
```

## Notes

- Copy `local.properties.example` to `local.properties` if you need to configure `lithub.github.clientId` or a custom `sdk.dir`.
- Release packaging tasks (`assembleRelease`, `bundleRelease`) require release signing credentials or `-Plithub.allowDebugReleaseSigning=true` for local debug-signed release verification.
