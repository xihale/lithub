# LitHub

> [!WARNING]
> **WIP — Work in Progress**
>
> LitHub is under active early development (`0.0.1-beta.1`). APIs, UI, features, and project structure are subject to frequent changes and may be incomplete or unstable.

A native Android GitHub client built with Jetpack Compose and Material 3 Expressive, designed around a flat editorial layout and calm-first Zen Mode.

## Project Structure

- `:app` — Application entry point, navigation, widgets, and build configuration
- `:core:model` — Shared domain models
- `:core:designsystem` — Theme, typography, motion, and shared Compose components (see [`DESIGN.md`](DESIGN.md))
- `:core:network` — GitHub API client and auth
- `:core:database` — Local persistence
- `:core:data` — Repositories and data layer
- `:feature:today` — Today feed & tracked items
- `:feature:inbox` — Notifications & deep links
- `:feature:repo` — Repository browser, code viewer, issues, and star lists
- `:feature:pr` — Pull requests & diff viewer
- `:feature:search` — Search
- `:feature:user` — User profiles & settings

## Getting Started

1. Copy `local.properties.example` to `local.properties`.
2. Set `sdk.dir` to your Android SDK path.
3. Create a GitHub OAuth App at <https://github.com/settings/developers> with:
   - **Enable Device Flow**: checked
   - **Authorization callback URL**: `lithub://oauth/callback`
4. Set `lithub.github.clientId` in `local.properties` (or via the `LITHUB_GITHUB_CLIENT_ID` environment variable).
5. Build with Gradle:

```bash
./gradlew :app:assembleDebug
```

## Requirements

- Android SDK (`minSdk 26`, `targetSdk 36`, `compileSdk 37.2`)
- Architecture: `arm64-v8a`
