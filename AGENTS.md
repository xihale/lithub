# AGENTS.md

Guidelines and local verification commands for contributors and coding agents working in the LitHub Android repository.

## Code Style & Formatting

- Kotlin formatting is enforced via **Spotless** with **ktlint**, backed by the root `.editorconfig` (`kotlin.code.style=official`, 120-character maximum line length, PascalCase allowed on `@Composable` functions).
- Static analysis is enforced via **Detekt** using `config/detekt/detekt.yml` and pre-existing findings tracked in `config/detekt/baseline.xml`.
- Gradle configuration cache (`org.gradle.configuration-cache=true`, `org.gradle.configuration-cache.parallel=true`) is enabled in `gradle.properties`. Keep all Gradle tasks and build scripts configuration-cache compatible.

## Local Verification Commands

Run these commands from the repository root:

### Formatting (Spotless + ktlint)

- **Auto-format all Kotlin sources and `.gradle.kts` scripts**:
  ```bash
  ./gradlew spotlessApply
  ```
- **Verify formatting strictly (fails with non-zero exit code on any drift)**:
  ```bash
  ./gradlew spotlessCheck
  ```

### Static Analysis (Detekt)

- **Run Detekt across all 12 modules against `config/detekt/baseline.xml`**:
  ```bash
  ./gradlew detekt
  ```
- **Run both formatting and static analysis checks together**:
  ```bash
  ./gradlew spotlessCheck detekt
  ```
- **Regenerate Detekt baseline** (only when intentionally updating pre-existing findings, never to hide new regressions):
  ```bash
  ./gradlew detektBaseline
  ```

### Unit Tests & Android Lint

- **Run all JVM and Android debug unit tests**:
  ```bash
  ./gradlew testDebugUnitTest :core:model:test
  ```
- **Run Android Lint** (preserves `error += "MissingTranslation"` and `checkDependencies = true`):
  ```bash
  ./gradlew :app:lintDebug
  ```

## Guardrails

- Do not disable Detekt rules broadly or add blanket `@Suppress` annotations to bypass checks.
- Do not weaken existing Android Lint rules (including `MissingTranslation` error severity and `checkDependencies = true`).
- Do not add project-level repositories; `settings.gradle.kts` enforces `RepositoriesMode.FAIL_ON_PROJECT_REPOS`.
