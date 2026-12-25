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

1. Update `versionCode` and `versionName` in `app/build.gradle.kts` (for example, `versionName = "0.0.1-beta.1"`).
2. Commit and merge the version bump to `main`. The release workflow rejects any tag whose commit is not an ancestor of `origin/main`.
3. (Recommended) Run the local pre-release parity checks on `main` before tagging:

   ```bash
   git fetch origin main
   git merge-base --is-ancestor HEAD origin/main
   ./gradlew :core:model:test :detekt-rules:test testDebugUnitTest
   ./gradlew :app:lintDebug
   ./gradlew spotlessCheck detekt
   ```

4. Create and push an annotated SemVer tag matching `v<versionName>`:

   ```bash
   git tag -a v0.0.1-beta.1 -m "Release v0.0.1-beta.1"
   git push origin v0.0.1-beta.1
   ```

5. Wait for the `verify` job to pass (it runs automatically without requiring `release` environment approval). If `verify` fails, inspect the uploaded `unit-test-reports` or `lint-reports` workflow artifacts (retained for 14 days).
6. If required reviewers are configured on the `release` environment, approve the workflow deployment in GitHub Actions once `verify` succeeds.
7. Wait for the `build` and `publish` jobs to complete.

### Tag and Prerelease Rules

- Tags must point to a commit that is an ancestor of `origin/main`; tags on unmerged feature branches fail the `verify` job before `build` or `publish` can run.
- Tags must follow strict `v`-prefixed SemVer 2.0.0 syntax (e.g., `v1.0.0`, `v0.0.1-beta.1`) and match `versionName` in `app/build.gradle.kts` exactly (without the leading `v`).
- Tags containing a prerelease hyphen (such as `v0.0.1-beta.1` or `v1.0.0-rc.1`) are automatically marked as **Pre-release** on GitHub Releases.

## 3. Pipeline Architecture & Security Guarantees

- **Least-privilege permissions**: The workflow declares `permissions: {}` at the top level.
  - The `verify` job runs first with `contents: read` only and does **not** attach to the `release` environment or access any signing secrets.
  - The `build` job runs only after `verify` succeeds (`needs: verify`), executes in the `release` environment with `contents: read` only, decodes `LITHUB_RELEASE_KEYSTORE_BASE64` into `$RUNNER_TEMP/release.keystore` with `0600` permissions, and removes it in an `if: always()` cleanup step.
  - The `publish` job runs only after `build` succeeds and receives only `contents: write`, `id-token: write`, and `attestations: write`.
- **Fail-closed checks**:
  - The `verify` job fetches `origin/main` with full Git history (`fetch-depth: 0`) and fails immediately if the tagged commit is not an ancestor of `origin/main`.
  - Before signing secrets load, `verify` runs all unit tests (`./gradlew :core:model:test :detekt-rules:test testDebugUnitTest`), Android Lint (`./gradlew :app:lintDebug`), and formatting/static analysis (`./gradlew spotlessCheck detekt`) in strict mode, uploading `unit-test-reports` and `lint-reports` (14-day retention) on failure.
  - Tag format mismatches or version discrepancies against `app/build.gradle.kts` fail the `build` job before compilation.
  - `./gradlew :app:assembleRelease :app:bundleRelease` runs `verifyReleaseSigning` without `-Plithub.allowDebugReleaseSigning=true`, failing closed if any `LITHUB_RELEASE_*` credential is missing or unreadable.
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
