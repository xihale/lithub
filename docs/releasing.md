# Releasing LitHub

LitHub publishes signed Android releases automatically through [`.github/workflows/release.yml`](../.github/workflows/release.yml) whenever a SemVer tag matching `v*` is pushed.

## 1. Configure the `release` GitHub Environment

Create a GitHub Environment named **`release`** in **Settings → Environments → New environment**.

Recommended environment protection rules:

- **Deployment branches and tags**: Restrict deployments to selected tags matching `v*`.
- **Required reviewers**: Add repository maintainers who must approve production release builds and publications.

### Required Environment Secrets

Configure all five secrets inside the **`release`** environment (do not commit keystores, passwords, or OAuth credentials to the repository):

| Secret | Description |
| --- | --- |
| `LITHUB_RELEASE_KEYSTORE_BASE64` | Base64-encoded Android release keystore file (`.jks` or `.keystore`), with no line breaks. |
| `LITHUB_RELEASE_STORE_PASSWORD` | Password for the release keystore (`LITHUB_RELEASE_STORE_PASSWORD`). |
| `LITHUB_RELEASE_KEY_ALIAS` | Alias of the signing key inside the release keystore (`LITHUB_RELEASE_KEY_ALIAS`). |
| `LITHUB_RELEASE_KEY_PASSWORD` | Password for the signing key (`LITHUB_RELEASE_KEY_PASSWORD`). |
| `LITHUB_GITHUB_CLIENT_ID` | GitHub OAuth App Client ID embedded into `BuildConfig.GITHUB_CLIENT_ID` for release sign-in. |

To base64-encode a keystore without line wraps:

```bash
# Linux
base64 -w 0 /path/to/release.keystore

# macOS
base64 -i /path/to/release.keystore | tr -d '\n'
```

## 2. Tag Release Process

Release versions are driven directly by the pushed Git tag and GitHub Actions run number—you do **not** need to edit `versionName` or `versionCode` literals in `app/build.gradle.kts`.

1. Ensure the target commit is merged to `main` and has passed CI. The release workflow rejects any tag whose commit is not an ancestor of `origin/main`.
2. (Recommended) Run the local pre-release parity checks on `main` before tagging:

   ```bash
   git fetch origin main
   git merge-base --is-ancestor HEAD origin/main
   ./gradlew :core:model:test :detekt-rules:test testDebugUnitTest
   ./gradlew detektTouchTargets :app:lintDebug
   ./gradlew checkHardcodedComposeStrings
   ./gradlew spotlessCheck detekt
   ```

3. Create and push an annotated `v`-prefixed SemVer 2.0.0 tag:

   ```bash
   git tag -a v0.0.1-beta.1 -m "Release v0.0.1-beta.1"
   git push origin v0.0.1-beta.1
   ```

4. Wait for the four parallel verification jobs (`verify-tag-ancestry`, `verify-unit-tests`, `verify-lint`, `verify-static-analysis`) to pass (they run automatically without requiring `release` environment approval). If any verification job fails, inspect the uploaded `unit-test-reports`, `lint-reports`, or `static-analysis-reports` workflow artifacts (retained for 14 days).
5. If required reviewers are configured on the `release` environment, approve the workflow deployment in GitHub Actions once all four verification jobs succeed.
6. Wait for the `build` and `publish` jobs to complete. If `build` fails during R8 shrinking, inspect the uploaded `r8-release-diagnostics` workflow artifact (retained for 14 days).

### Tag and Prerelease Rules

- Tags must point to a commit that is an ancestor of `origin/main`; tags on unmerged feature branches fail the `verify-tag-ancestry` job before `build` or `publish` can run.
- Tags must follow strict `v`-prefixed SemVer 2.0.0 syntax (e.g., `v1.0.0`, `v0.0.1-beta.1`, `v1.0.0+20261225`).
- The release workflow strips the leading `v` and passes it to Gradle via `LITHUB_VERSION_NAME`, and validates `github.run_number` as a positive 32-bit integer (`1..2147483647`) for `LITHUB_VERSION_CODE`. Local builds that omit `LITHUB_VERSION_NAME`/`-Plithub.versionName` and `LITHUB_VERSION_CODE`/`-Plithub.versionCode` fall back to the defaults in `app/build.gradle.kts`.
- Tags containing a prerelease hyphen before any `+` build metadata (such as `v0.0.1-beta.1` or `v1.0.0-rc.1`) are automatically marked as **Pre-release** on GitHub Releases.

## 3. Pipeline Architecture & Security Guarantees

- **Least-privilege permissions**: The workflow declares `permissions: {}` at the top level.
  - The four parallel verification jobs (`verify-tag-ancestry`, `verify-unit-tests`, `verify-lint`, `verify-static-analysis`) run first with `contents: read` only and do **not** attach to the `release` environment or access any signing secrets.
  - The `build` job runs only after all four verification jobs succeed (`needs: [verify-tag-ancestry, verify-unit-tests, verify-lint, verify-static-analysis]`), executes in the `release` environment with `contents: read` only, decodes `LITHUB_RELEASE_KEYSTORE_BASE64` into `$RUNNER_TEMP/release.keystore` with `0600` permissions, and removes it in an `if: always()` cleanup step before any failure diagnostic upload runs.
  - The `publish` job runs only after `build` succeeds and receives only `contents: write`, `id-token: write`, and `attestations: write`.
- **Fail-closed checks**:
  - `verify-tag-ancestry` fetches `origin/main` with full Git history (`fetch-depth: 0`) and fails immediately if the tagged commit is not an ancestor of `origin/main`.
  - Before signing secrets load, `verify-unit-tests` runs all unit tests (`./gradlew :core:model:test :detekt-rules:test testDebugUnitTest`), `verify-lint` runs touch-target, Android Lint, and Compose string guardrails (`./gradlew detektTouchTargets :app:lintDebug` and `./gradlew checkHardcodedComposeStrings`), and `verify-static-analysis` runs formatting and static analysis (`./gradlew spotlessCheck detekt`) in strict mode, uploading `unit-test-reports`, `lint-reports`, and `static-analysis-reports` (14-day retention) on failure.
  - Invalid SemVer tags, invalid `github.run_number` values (outside `1..2147483647`), or missing/mismatched Gradle version inputs detected by `./gradlew :app:verifyReleaseVersion` fail the `build` job before compilation.
  - A preflight secret validation step in `build` verifies that `LITHUB_GITHUB_CLIENT_ID` and all four `LITHUB_RELEASE_*` secrets (`LITHUB_RELEASE_KEYSTORE_BASE64`, `LITHUB_RELEASE_STORE_PASSWORD`, `LITHUB_RELEASE_KEY_ALIAS`, `LITHUB_RELEASE_KEY_PASSWORD`) are non-empty after stripping whitespace before keystore decoding or Gradle compilation, emitting `::error::` annotations naming each missing secret without logging secret values.
  - `./gradlew :app:assembleRelease :app:bundleRelease` runs `verifyReleaseSigning` without `-Plithub.allowDebugReleaseSigning=true`, failing closed if any `LITHUB_RELEASE_*` credential is missing or unreadable. On failure, `build` removes the temporary keystore first and then uploads `r8-release-diagnostics` (`missing_rules.txt`, `configuration.txt`, `usage.txt`, `seeds.txt`) with 14-day retention.
  - Explicit job timeouts bound workflow execution (`timeout-minutes: 10` on `verify-tag-ancestry`, `timeout-minutes: 30` on `verify-unit-tests`, `verify-lint`, `verify-static-analysis`, and `build`, and `timeout-minutes: 15` on `publish`) so stalled runners fail fast instead of hanging for the 360-minute default.
- **Artifact separation**:
  - Workflow artifacts are uploaded separately as `release-apk`, `release-aab`, `release-checksums`, and `release-r8-mapping`.
  - Only the signed APK, signed AAB, and `SHA256SUMS.txt` are published to the public GitHub Release. The R8 mapping file (`mapping.txt`) remains a workflow artifact for crash deobfuscation and is not attached as an end-user installer asset.

## 4. Verifying a Downloaded Release

End users can verify both the SHA-256 digest and the SLSA build provenance attestation for any downloaded release binary.

### Verify SHA-256 Checksum

Download the release binary and `SHA256SUMS.txt` into the same directory, then run:

```bash
sha256sum --ignore-missing -c SHA256SUMS.txt
```

### Verify SLSA Build Provenance

Using the [GitHub CLI](https://cli.github.com/):

```bash
gh attestation verify lithub-0.0.1-beta.1.apk --repo xihale/lithub
```
