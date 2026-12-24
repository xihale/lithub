# LitHub Android — Agent & Contributor Guide

## Project Structure

LitHub is a multi-module Android / Kotlin Gradle project with 12 modules plus an included `build-logic` build:

- `:app` — Android application module
- `:core:model` — Pure Kotlin JVM domain models & contracts
- `:core:designsystem` — Jetpack Compose / Material 3 UI primitives & theme
- `:core:network` — OkHttp / Retrofit networking & GitHub API client
- `:core:database` — Room database & DataStore preferences
- `:core:data` — Repositories & offline caching
- `:feature:today`, `:feature:inbox`, `:feature:repo`, `:feature:pr`, `:feature:search`, `:feature:user` — Feature UI modules
- `build-logic:convention` — Shared Gradle convention plugins

## Compiler & Lint Guardrails

All modules enforce strict compiler and Android Lint rules via `build-logic` convention plugins:

- **`lithub.kotlin.strict`** (`libs.plugins.lithub.kotlin.strict`): Applied to all 12 modules (`:core:model` and all 11 Android modules). Enables `allWarningsAsErrors = true` on all Kotlin compilation tasks (main and test).
- **`lithub.android.lint`** (`libs.plugins.lithub.android.lint`): Applied to all 11 Android modules (`:app`, `:core:designsystem`, `:core:network`, `:core:database`, `:core:data`, and all 6 `:feature:*` modules). Points every Android module at the shared root `lint.xml` with `abortOnError = true` and `warningsAsErrors = true`. `:app` additionally keeps `checkDependencies = true`.
- **Root `lint.xml`**: Shared Android Lint policy across the repository (enforces `MissingTranslation` as an error).

When adding a new module:
- Always apply `alias(libs.plugins.lithub.kotlin.strict)` to every Kotlin module.
- Always apply `alias(libs.plugins.lithub.android.lint)` to every Android application or library module.
- Do not duplicate `lint { ... }` blocks or disable existing lint/compiler checks.

## Local Verification Commands

Gradle configuration cache and parallel configuration cache are enabled in `gradle.properties`. Run the following commands from the repository root before opening or updating a pull request:

### 1. Strict Kotlin Compilation (All Modules)
```bash
./gradlew :core:model:compileKotlin :core:model:compileTestKotlin compileDebugKotlin compileDebugUnitTestKotlin --configuration-cache
```

### 2. Android Lint (All Android Modules)
```bash
./gradlew lintDebug --configuration-cache
```

### 3. Unit Tests (All Modules)
```bash
./gradlew :core:model:test testDebugUnitTest --configuration-cache
```

### 4. Full Check Suite (Compilation, Unit Tests, and Lint)
```bash
./gradlew check --configuration-cache
```
