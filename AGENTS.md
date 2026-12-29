# LitHub Contributor & Agent Guide

This guide documents the required toolchain, local environment setup, Git hook guardrails, CI workflow, and exact Gradle verification commands for `xihale/lithub`.

## 1. Environment Setup

### Required Toolchain
- **JDK 21**: All Kotlin/Android modules target Java/JVM 21 (`jvmToolchain(21)` in `app/build.gradle.kts` and `core/model/build.gradle.kts`).
- **Android SDK Platform**: **Android 17 (API 37.2)** (`platforms;android-37.2`).
  - `compileSdk = 37.2` (defined once in `gradle/libs.versions.toml` as `compileSdk = "37"` + `compileSdkMinor = "2"` and referenced via `compileSdk { version = release(...) { minorApiLevel = ... } }` in all 11 Android modules), `minSdk = 26`, `targetSdk = 36`.
  - **Android Gradle Plugin**: `9.5.3` (uses built-in Kotlin; do **not** apply `org.jetbrains.kotlin.android` in Android modules).
  - Do **not** raise `compileSdk` above 37.2 or add `android.suppressUnsupportedCompileSdk` to `gradle.properties` without updating CI runners and verifying compatibility across all dependencies.
  - When updating AndroidX, Jetpack, or third-party Android dependencies in `gradle/libs.versions.toml`, verify every AAR's `minCompileSdk` is `<= 37.2` via `checkDebugAarMetadata`.
- **Gradle Wrapper**: Always use `./gradlew` (Gradle 9.6.0).
- **Gradle Configuration Cache**: Enabled by default in `gradle.properties` (`org.gradle.configuration-cache=true`, `org.gradle.configuration-cache.parallel=true`). Keep custom Gradle tasks configuration-cache compatible (avoid `Project` references during task execution).

### Local Configuration (`local.properties`)
Copy `local.properties.example` to `local.properties` at the repository root and configure your local values:

```bash
cp local.properties.example local.properties
```

Properties in `local.properties`:
- `sdk.dir`: Path to your local Android SDK (if `ANDROID_HOME` is not set). It must include `platforms/android-37.2`.
- `lithub.github.clientId`: GitHub OAuth App Client ID (or set environment variable `LITHUB_GITHUB_CLIENT_ID`).

Never commit `local.properties` or any keystore files (`*.jks`, `*.keystore`).
Secrets are not required for local debug builds, unit tests, or Android Lint. When `local.properties` and `LITHUB_GITHUB_CLIENT_ID` are absent, `app/build.gradle.kts` defaults `GITHUB_CLIENT_ID` to `""`.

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
- **`.githooks/pre-push`**: Runs Spotless, Detekt, touch-target and hardcoded Compose string guardrails, the full unit test suite across all 13 modules, and Android Lint in strict mode before pushing:
  ```bash
  ./gradlew spotlessCheck detekt detektTouchTargets checkHardcodedComposeStrings testDebugUnitTest :core:model:test :detekt-rules:test :app:lintDebug
  ```

## 3. Repository Modules

`settings.gradle.kts` defines **13 Gradle modules** plus an included `build-logic` build (`build-logic:convention`):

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
| `:detekt-rules` | Pure Kotlin JVM Library | `:detekt-rules:test` |
| `build-logic:convention` | Included Gradle build | Convention plugins |

> **Important**: `:core:model` and `:detekt-rules` are pure Kotlin JVM modules, so `testDebugUnitTest` does **not** run their tests. Always include `:core:model:test` and `:detekt-rules:test` when running the full test suite.

## 4. Compiler & Lint Guardrails

All modules enforce strict compiler and Android Lint rules via `build-logic` convention plugins:

- **`lithub.kotlin.strict`** (`libs.plugins.lithub.kotlin.strict`): Applied to all 12 modules (`:core:model` and all 11 Android modules). Enables `allWarningsAsErrors = true` on all Kotlin compilation tasks (main and test).
- **`build-logic:convention`**: `build-logic/convention/build.gradle.kts` also enforces `allWarningsAsErrors = true` in `kotlin.compilerOptions` so convention plugin sources follow the same strict compiler policy.
- **`lithub.android.lint`** (`libs.plugins.lithub.android.lint`): Applied to all 11 Android modules (`:app`, `:core:designsystem`, `:core:network`, `:core:database`, `:core:data`, and all 6 `:feature:*` modules). Points every Android module at the shared root `lint.xml` and a module-local `lint-baseline.xml` with `abortOnError = true` and `warningsAsErrors = true`. `:app` additionally keeps `checkDependencies = true`.
- **Root `lint.xml`**: Shared Android Lint policy across the repository (enforces `MissingTranslation` as an error).

When adding a new module:
- Always apply `alias(libs.plugins.lithub.kotlin.strict)` to every Kotlin module.
- Always apply `alias(libs.plugins.lithub.android.lint)` to every Android application or library module.
- Do not duplicate `lint { ... }` blocks or disable existing lint/compiler checks.

## 5. Code Style & Static Analysis

- Kotlin formatting is enforced via **Spotless** with **ktlint**, backed by the root `.editorconfig` (`kotlin.code.style=official`, 120-character maximum line length, PascalCase allowed on `@Composable` functions).
- Static analysis is enforced via **Detekt** using `config/detekt/detekt.yml` and pre-existing findings tracked in `config/detekt/baseline.xml`.

### Formatting (Spotless + ktlint)
- Auto-format all Kotlin sources and `.gradle.kts` scripts (including `build-logic`):
  ```bash
  ./gradlew spotlessApply
  ```
- Verify formatting strictly across root scripts, all subprojects, and `build-logic` (fails with non-zero exit code on drift):
  ```bash
  ./gradlew spotlessCheck
  ```

### Static Analysis (Detekt)
- Run Detekt across all subprojects and `build-logic` against `config/detekt/baseline.xml`:
  ```bash
  ./gradlew detekt
  ```
- Run the fast Compose 48dp touch-target regression guardrail (`Sub48dpClickableControl`, suppressible per-site with `@Suppress("Sub48dpClickableControl")`):
  ```bash
  ./gradlew detektTouchTargets
  ```
- Run both formatting and static analysis checks together:
  ```bash
  ./gradlew spotlessCheck detekt
  ```
- Regenerate Detekt baseline (only when intentionally updating pre-existing findings, never to hide new regressions):
  ```bash
  ./gradlew detektBaseline
  ```

## 6. Local Verification Commands

Run these exact commands before opening or updating a pull request. They match the parallel jobs in `.github/workflows/ci.yml`:

### Debug Builds
- Assemble the debug APK (verifies all 12 modules and AAR metadata):
  ```bash
  ./gradlew :app:assembleDebug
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

### Android Lint & Localization Guardrails
- Run Android Lint across `:app` and all dependent library modules (`checkDependencies = true`, with `MissingTranslation` enforced as an error in `lint.xml` and pre-existing findings isolated in module-local `lint-baseline.xml` files):
  ```bash
  ./gradlew :app:lintDebug
  ```
- Regenerate Android Lint baselines (only when intentionally updating pre-existing findings, such as removing resolved entries after fixing baselined debt — never to hide new regressions):
  ```bash
  ./gradlew updateLintBaselineDebug
  ```
- Verify no new hardcoded Compose UI string literals were introduced (tracked against `config/i18n/hardcoded-compose-strings-baseline.txt`):
  ```bash
  ./gradlew checkHardcodedComposeStrings
  ```

### Formatting & Static Analysis
- Run Spotless formatting verification and Detekt static analysis across all modules (matches the `static-analysis` CI job):
  ```bash
  ./gradlew spotlessCheck detekt
  ```

### Full Check Suite
- Compilation, unit tests, and lint across all modules:
  ```bash
  ./gradlew check --configuration-cache
  ```

### Full Pre-Push Verification
- Matches `.githooks/pre-push` exactly:
  ```bash
  ./gradlew spotlessCheck detekt testDebugUnitTest :core:model:test :app:lintDebug checkHardcodedComposeStrings
  ```

### Local Release Versioning, Signing & Release Builds
`app/build.gradle.kts` resolves `versionName` and `versionCode` from Gradle properties (`-Plithub.versionName`, `-Plithub.versionCode`) or environment variables (`LITHUB_VERSION_NAME`, `LITHUB_VERSION_CODE`), falling back to local defaults (`"0.0.1-beta.1"` and `1`) when omitted. Release packaging tasks (`assembleRelease`, `bundleRelease`, `packageRelease`, `packageReleaseBundle`) depend on `:app:verifyReleaseSigning` and fail closed unless valid release signing credentials are configured or debug release signing is explicitly opted into.

- Verify resolved release version metadata (fails closed if version inputs are missing, blank, invalid, or mismatched):
  ```bash
  LITHUB_VERSION_NAME=0.0.1-beta.1 LITHUB_VERSION_CODE=1 ./gradlew :app:verifyReleaseVersion --configuration-cache
  ./gradlew :app:verifyReleaseVersion -Plithub.versionName=1.0.0 -Plithub.versionCode=42 --configuration-cache
  ```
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
- Local parameterized debug-signed release build (matching release workflow version injection):
  ```bash
  LITHUB_VERSION_NAME=0.0.1-beta.1 LITHUB_VERSION_CODE=1 ./gradlew :app:verifyReleaseVersion :app:assembleRelease -Plithub.allowDebugReleaseSigning=true
  ./gradlew :app:bundleRelease -Plithub.allowDebugReleaseSigning=true -Plithub.versionName=0.0.1-beta.1 -Plithub.versionCode=1
  ```

## 7. CI Workflow

`.github/workflows/ci.yml` runs on `ubuntu-latest` (JDK 21 Temurin, read-only `contents: read` permissions, Gradle caching via SHA-pinned `gradle/actions/setup-gradle` with `cache-read-only: ${{ github.ref != 'refs/heads/main' }}` and `cache-cleanup: always`) for `pull_request` targeting `main`, `push` to `main`, and `workflow_dispatch`. Cache writes are scoped to `refs/heads/main` (pull requests restore warm `main` caches in read-only mode), and always-on cache cleanup prunes unused entries even when a build fails. All Android SDK jobs in both `.github/workflows/ci.yml` and `.github/workflows/release.yml` share `.github/actions/setup-android-sdk`, which checks whether `platforms/android-<version>/android.jar` is already pre-installed on the runner to skip `actions/cache` and `sdkmanager --install`, only caches the platform directory (excluding root-owned `licenses`) when not pre-installed, and only runs `sdkmanager --licenses` when `licenses/android-sdk-license` is missing. All external GitHub Actions in `.github/workflows/ci.yml` and `.github/workflows/release.yml` are pinned to full 40-character commit SHAs and kept up to date via weekly `.github/dependabot.yml` updates:

- **`changes`**: lightweight path gate (`timeout-minutes: 5`) that inspects changed files via `git diff` against documentation-only patterns (`**/*.md`, `docs/**`, `LICENSE*`) and outputs `run_ci` (`true` for non-documentation changes, `workflow_dispatch`, initial commits, force pushes, or uncomputable diffs; `false` for documentation-only changes).
- **`build`** (gated on `changes`): installs Android SDK licenses and `platforms;android-37.2`, then runs `./gradlew :app:assembleDebug`.
- **`release-build`** (gated on `changes`): installs the same SDK platform, then runs `./gradlew :app:assembleRelease -Plithub.allowDebugReleaseSigning=true` to verify R8 full-mode shrinking, optimized resource shrinking, and `app/proguard-rules.pro` without production signing secrets.
- **`unit-tests`** (gated on `changes`): installs the same SDK platform, restores `~/.m2/repository/org/robolectric` via SHA-pinned `actions/cache` (keyed by runner OS, `robolectric` version in `gradle/libs.versions.toml`, and configured `@Config(sdk = ...)` levels, falling back to module `targetSdk` when a Robolectric test omits explicit SDK bounds), pre-warms SDK jars with `./gradlew :core:designsystem:testDebugUnitTest --rerun --max-workers=1` on cache miss to avoid parallel Maven Central contention, and runs `./gradlew :core:model:test :detekt-rules:test testDebugUnitTest` (passing `-Drobolectric.offline=true` on an exact cache hit) under a 20-minute step timeout (`id: run-unit-tests`) with a 10-minute per-task Gradle `Test` timeout in root `build.gradle.kts`, uploading `unit-test-reports` whenever `run-unit-tests` fails or times out/cancels.
- **`lint`** (gated on `changes`): installs the same SDK platform, runs fast Compose guardrails via `./gradlew detektTouchTargets checkHardcodedComposeStrings --continue`, and then runs `./gradlew :app:lintDebug` in an isolated step (gated on `!cancelled() && steps.setup_gradle.outcome == 'success'`) so neither failure skips the other.
- **`static-analysis`** (gated on `changes`): runs `./gradlew spotlessCheck detekt` across the root project and all modules.
- **`ci-status`**: final aggregator job (`if: always()`, `needs: [changes, build, release-build, unit-tests, lint, static-analysis]`) that succeeds on documentation-only runs (when the five Android jobs are intentionally skipped) and full green runs, and fails if `changes` fails/cancels or any Android job fails, cancels, or is unexpectedly skipped.

### Main Branch Ruleset & Drift Verification

The `main` branch (`refs/heads/main`) is governed by the version-controlled GitHub Repository Ruleset in `.github/rulesets/main-protection.json` (`enforcement: "active"`):

- **Blocked direct and destructive writes**: Blocks branch deletion (`deletion`), blocks force pushes (`non_fast_forward`), and requires all changes to land via pull requests (`pull_request`).
- **Required CI gate & up-to-date branches**: Enforces `ci-status` via `required_status_checks` with `strict_required_status_checks_policy: true`, so pull requests cannot merge until their branch is up to date with `main` and `ci-status` succeeds on the latest commit (covering both full Android runs and documentation-only runs).
- **Bypass policy**: `bypass_actors` is empty (`[]`) by default. Do not add broad bypass actors; if an administrator emergency bypass is ever needed, document it explicitly and keep it disabled by default.

Repository administrators can apply or update the live ruleset on GitHub using `gh api`:

```bash
# Initial creation of the main-protection ruleset:
gh api --method POST \
  -H "Accept: application/vnd.github+json" \
  -H "X-GitHub-Api-Version: 2022-11-28" \
  /repos/xihale/lithub/rulesets \
  --input .github/rulesets/main-protection.json

# Updating an existing ruleset (replace <RULESET_ID> with the id from GET /repos/xihale/lithub/rulesets):
gh api --method PUT \
  -H "Accept: application/vnd.github+json" \
  -H "X-GitHub-Api-Version: 2022-11-28" \
  /repos/xihale/lithub/rulesets/<RULESET_ID> \
  --input .github/rulesets/main-protection.json
```

Verify that live GitHub settings match `.github/rulesets/main-protection.json` with the read-only drift-check script (also scheduled weekly and manually runnable via `.github/workflows/ruleset-drift.yml`):

```bash
.github/scripts/check-main-ruleset.sh
```

Obsolete `pull_request` runs are cancelled via per-PR concurrency groups (`cancel-in-progress: true`); non-PR runs (including `push` runs on `main`) group on `github.ref` with `cancel-in-progress: false` so concurrent `main` pushes queue cleanly without overlapping or cancelling. Failure diagnostics are uploaded as artifacts (retention 14 days):

- **R8 release diagnostics**: `app/build/outputs/mapping/release/missing_rules.txt`, `app/build/outputs/mapping/release/configuration.txt`, `app/build/outputs/mapping/release/usage.txt`, and `app/build/outputs/mapping/release/seeds.txt` (`r8-release-diagnostics`).
- **Unit test reports**: `**/build/test-results/**/*.xml` and `**/build/reports/tests/**` (`unit-test-reports`).
- **Android Lint reports**: `app/build/reports/lint-results-debug.html` and `app/build/reports/lint-results-debug.xml` (`lint-reports`).
- **Static analysis reports**: `build/reports/detekt/detekt.html`, `build/reports/detekt/detekt.xml`, and `build/reports/detekt/detekt.sarif` (`static-analysis-reports`).

`.github/workflows/release.yml` is tag-triggered (`v*`) and runs four parallel pre-release verification jobs (`verify-tag-ancestry`, `verify-unit-tests`, `verify-lint`, `verify-static-analysis`) → `build` → `publish`. All Gradle jobs configure `gradle/actions/setup-gradle` with `cache-read-only: true` so tag-triggered releases restore warm `main` caches without writing tag-scoped cache entries, and all four verification jobs run with `contents: read` permissions only (no `release` environment or signing secrets):

- **`verify-tag-ancestry`** (`timeout-minutes: 10`): clones full history (`fetch-depth: 0`), fetches `origin/main`, and enforces that the tagged commit is an ancestor of `origin/main` (`git merge-base --is-ancestor HEAD origin/main`).
- **`verify-unit-tests`** (`timeout-minutes: 30`): sets up JDK 21, Android SDK platform 37.2, and Gradle, restores `~/.m2/repository/org/robolectric` via SHA-pinned `actions/cache` (with `--max-workers=1` warm-up on cache miss and `-Drobolectric.offline=true` on cache hit), then runs `./gradlew :core:model:test :detekt-rules:test testDebugUnitTest` under a 20-minute step timeout (`id: run-unit-tests`) with a 10-minute per-task Gradle `Test` timeout. On failure or timeout/cancellation of `run-unit-tests`, uploads `unit-test-reports` with 14-day retention.
- **`verify-lint`** (`timeout-minutes: 30`): sets up JDK 21, Android SDK platform 37.2, and Gradle, then runs `./gradlew detektTouchTargets :app:lintDebug` and `./gradlew checkHardcodedComposeStrings`. On failure, uploads `lint-reports` with 14-day retention.
- **`verify-static-analysis`** (`timeout-minutes: 30`): sets up JDK 21 and Gradle (without installing Android SDK platform 37.2), then runs `./gradlew spotlessCheck detekt`. On failure, uploads `static-analysis-reports` (`build/reports/detekt/detekt.html`, `build/reports/detekt/detekt.xml`, and `build/reports/detekt/detekt.sarif`) with 14-day retention.
- **`build`**: depends on `[verify-tag-ancestry, verify-unit-tests, verify-lint, verify-static-analysis]`, runs in the `release` environment (`timeout-minutes: 30`) with `contents: read`, derives `LITHUB_VERSION_NAME` from the validated `v`-prefixed SemVer tag and `LITHUB_VERSION_CODE` from `github.run_number`, validates that `LITHUB_GITHUB_CLIENT_ID` and all four `LITHUB_RELEASE_*` secrets are non-empty before decoding the keystore or compiling, installs Android SDK platform 37.2 and licenses, verifies version metadata via `:app:verifyReleaseVersion`, builds/signs the release APK and AAB, and always removes the temporary release keystore before uploading `r8-release-diagnostics` on failure with 14-day retention.
- **`publish`**: depends on `build` (`timeout-minutes: 15`), verifies SHA-256 checksums, attests SLSA build provenance, and publishes the GitHub Release.

Local parity commands matching the pre-release verification gates:

```bash
git merge-base --is-ancestor HEAD origin/main
./gradlew :core:model:test :detekt-rules:test testDebugUnitTest
./gradlew detektTouchTargets :app:lintDebug
./gradlew checkHardcodedComposeStrings
./gradlew spotlessCheck detekt
```

Once `~/.m2/repository/org/robolectric` is populated locally, run the full unit test suite offline without contacting Maven Central:

```bash
./gradlew :core:model:test :detekt-rules:test testDebugUnitTest -Drobolectric.offline=true
```

## 8. Mandatory Rules for Contributors & Coding Agents

1. **Never bypass Git hooks**: Do not pass `--no-verify` (or `-n`) to `git commit` or `git push`.
2. **Never disable or weaken checks**: Do not disable Android Lint rules, suppress lint errors without justification, or skip/weaken unit tests to make builds or hooks pass.
3. **Never commit secrets or conflict markers**: Keep `local.properties`, `*.jks`, and `*.keystore` untracked, and resolve all merge conflict markers before staging.
4. **Keep `AGENTS.md` up to date**: Whenever CI workflows, Gradle tasks, module definitions, or local verification checks change, update `AGENTS.md` in the same pull request.
5. **Do not bypass Detekt/Spotless**: Do not disable Detekt rules broadly, add blanket `@Suppress` annotations to bypass checks, or weaken `MissingTranslation`/`checkDependencies`.
