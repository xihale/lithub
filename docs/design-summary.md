# LitHub — Design QA & Architecture Summary (Things 3 × MD3 Expressive)

## 1. Canonical Design System & Stitch Inventory

**LitHub** pairs **Things 3 light-mode craft** (`#F5F6F8` paper canvas, `#FFFFFF` grouped cards, `1dp` `rgba(15,23,42,0.07)` hairlines, zero drop-shadow clutter) with **Material 3 Expressive (MD3E)** ergonomics (`MotionScheme.expressive()`, `HorizontalFloatingToolbar`, `SplitButton`, `ButtonGroup`, `LinearWavyProgressIndicator`).

| Artifact | Stitch ID / Reference | Purpose |
| :--- | :--- | :--- |
| **Project** | `6978770081271353399` (`LitHub — Things 3 + MD3E`) | Canonical Stitch workspace |
| **Design System** | `assets/4414daaeeb0c4cd795c405e71749def9` | Light-first Things 3 + MD3E tokens & `4dp` shape scale |
| **01 Home / Today** | `f1d799766ec74bd68751742796e5ac30` ([PNG](file:///home/xihale/Desktop/learning/android/lithub/design/things3/01-home-today.png)) | Active PRs, pinned repos, recent activity, `+` FAB |
| **02 Inbox Triage** | `0ef1d6bdc6e341bc83610ac89d291623` ([PNG](file:///home/xihale/Desktop/learning/android/lithub/design/things3/02-inbox-triage.png)) | Segmented triage (`All / Review / Mentions`), grouped notifications |
| **03 Repo Overview** | `9208c59b79e544fd904135da15e86564` ([PNG](file:///home/xihale/Desktop/learning/android/lithub/design/things3/03-repo-overview.png)) | Hero card, `SplitButton` actions, nav rows, `README.md` |
| **04 PR / Issue Detail** | `6b13c130ed1d41a3b697ff358bdcb25f` ([PNG](file:///home/xihale/Desktop/learning/android/lithub/design/things3/04-pr-issue-detail.png)) | Wavy CI checks, markdown timeline, `Approve` `SplitButton` bar |
| **05 Mobile Diff Review** | `c868a265604d491997b71533d75aee31` ([PNG](file:///home/xihale/Desktop/learning/android/lithub/design/things3/05-mobile-diff-review.png)) | Unified diff well, inline review thread, file stepper dock |
| **06 Search & Code Browser** | `f5fc174d6e341dfdb725d7110bc7dede` ([PNG](file:///home/xihale/Desktop/learning/android/lithub/design/things3/06-search-code-browser.png)) | Scoped search bar, amber match highlight, symbol/blame/copy dock |

---

## 2. Cross-Screen Visual QA Verdict

All 6 canonical Stitch screens pass visual QA and faithfully realize `DESIGN.md`:

- **Light-First Tonal Hierarchy:** Consistent `#F5F6F8` canvas, `#FFFFFF` grouped cards (`14dp` radius) with `1dp` hairline separators, and `#F8F9FB` recessed code/diff wells (`10dp` radius)—zero heavy shadows or neon gradients.
- **Color & Semantic Clarity:** `#2B7DE9` Things Blue drives primary CTAs, active nav pills (`#EBF3FD`), and CI progress; `#1E9E5A` / `#E9F7EF` (Open/Pass/Add), `#D94848` / `#FDEEEE` (Fail/Del), `#D48806` / `#FEF7E6` (Star/Match), and `#7C5CBF` / `#F3EFFB` (Merged) stay consistent across all 6 screens.
- **Typography & Contrast:** `Inter` headlines and body prose pair cleanly with `JetBrains Mono` tabular line numbers, branch pills, and `#418` IDs.
- **Chrome Separation:** Top-level screens (`01`, `02`) use `ShortNavigationBar` + floating `#2B7DE9` `+` FAB; detail/diff/search screens (`03`–`06`) hide the bottom bar and elevate `HorizontalFloatingToolbar` where contextual actions belong.

---

## 3. Per-Screen QA & Compose Component Mapping

| Screen | QA Verdict & Visual Highlights | Primary Compose / MD3E Components |
| :--- | :--- | :--- |
| **01 Home / Today** | **Pass** — Sun `Today` header, `ACTIVE PRS` (`6/7` + `Passing`), 4 pinned repos, `RECENT ACTIVITY`, `+` FAB | `ShortNavigationBar`, `FloatingActionButton`, `LinearWavyProgressIndicator` |
| **02 Inbox Triage** | **Pass** — `All / Review / Mentions` `ButtonGroup`, grouped notification card + `EARLIER` section, `+` FAB | `ButtonGroup`, `SwipeToDismissBox`, `HorizontalFloatingToolbar`, `ShortNavigationBar` |
| **03 Repo Overview** | **Pass** — `lithub / core` hero, `Starred · 4.8k` `SplitButton`, `Code / Issues / PRs / Actions`, `README.md` snippet | `SplitButton`, `AssistChip`, `HorizontalFloatingToolbar` (optional), `LazyColumn` |
| **04 PR / Issue Detail** | **Pass** — `lithub/core #418` header, wavy `6/7 checks passing`, inline code + reactions, `Approve \| ▾` dock | `LinearWavyProgressIndicator`, `HorizontalFloatingToolbar`, `SplitButton` |
| **05 Diff Review** | **Pass** — `FloatingToolbar.kt` (`3/5 · +24 -8`) + `Viewed` pill, `#E9F7EF`/`#FDEEEE` diff, inline `alex` thread, stepper dock | `HorizontalFloatingToolbar`, `FilterChip`, custom `LazyColumn` diff renderer |
| **06 Code Browser** | **Pass** — Full-pill `SearchBar`, `Code / Repos / Issues / PRs` chips, `#FEF7E6` line-25 highlight, `Symbols / Blame / Copy` dock | `SearchBar`, `FilterChip` row, `HorizontalFloatingToolbar` |

### Compose Translation Polish Notes
1. **Top-Level Nav Consistency (`01` vs `02`):** `01-home-today` labels the 4 tabs `Today | Inbox | Explore | Profile`, whereas `02-inbox-triage` shows `Inbox | Pulls | Explore | Profile`. Standardize on `Today | Inbox | Explore | Profile` in `LitHubNavigationBar`.
2. **Batch Triage & Progress Parity (`01`, `02`):** Use `LinearWavyProgressIndicator` for `#418` (`6/7`) on `Today` to match `04-pr-issue-detail`, and add `SwipeToDismissBox` + multi-select batch `HorizontalFloatingToolbar` (`Done / Save / Mute`) on `Inbox` while hiding `ShortNavigationBar` during batch mode.
3. **Action Row Overflow & Touch Targets (`03`, `04`):** In `03-repo-overview`, `Starred · 4.8k ▾` + `Watch` + `Fork · 312` crowds the trailing card edge—use `FlowRow` or compact icon/label spacing. Enforce `48dp × 48dp` minimum touch targets on `04` reaction pills and `SplitButton` chevrons.
4. **Horizontal Code Scroll & Breadcrumbs (`04`, `05`, `06`):** Long Kotlin lines clip on the right in static mocks. Add synchronized `horizontalScroll` to code/diff wells (plus a `Wrap` toggle and `Unified | Split` `ButtonGroup` on `05`), and middle-ellipsize `06` file paths so the filename remains visible.

---

## 4. Android Compose Implementation Blueprint

### Stack & Libraries
- **UI & Motion:** Kotlin + Jetpack Compose + **Material 3 Expressive** (`MaterialExpressiveTheme`, `MotionScheme.expressive()` with `dampingRatio ≈ 0.78f–0.8f`, `stiffness ≈ 380f`), edge-to-edge `WindowInsets`, `Inter` + `JetBrains Mono`, and `DESIGN.md` light-first + dark-slate color schemes.
- **Navigation:** **Navigation 3** (`NavDisplay` + `@Serializable` `NavKey` backstack) separating top-level `ShortNavigationBar` routes (`Today`, `Inbox`, `Explore`, `Profile`) from full-screen detail routes (`Repo`, `PrDetail`, `DiffReview`, `CodeBrowser`).
- **Networking & Offline-First:** Hybrid **GitHub GraphQL** (Apollo Kotlin for repo overview, PR timeline, pinned repos, search) + **GitHub REST v3** (Ktor/OkHttp for notifications, unified diffs, file contents, reactions), backed by **Room** SQLite cache and a **WorkManager** delta outbox for queued offline actions (`"Offline · N queued"` header pill).
- **Auth & Security:** **OAuth 2.0 PKCE** via Chrome Custom Tabs + Android Keystore / `EncryptedSharedPreferences`.

### Token & Shape Quick Reference
- **Surfaces (Light Primary):** Canvas `#F5F6F8` (`background`/`surface`), Grouped Card `#FFFFFF` (`surfaceContainerLowest`, `14dp`), Pill/Pressed `#ECEFF3` (`surfaceContainerHigh`), Code/Diff Well `#F8F9FB` (`surfaceContainerLow`, `10dp`), Hairline `rgba(15,23,42,0.07)` (`outlineVariant`, `1dp`).
- **Dark Counterpart:** Slate canvas `#181B20`, grouped cards `#21252C`, pressed pills `#292E37`, code well `#14171B`, soft Things Blue `#5BA0F5` (never pure `#000000`).
- **Ink & Accents:** Primary `#1B2128`, Secondary `#5E6B78`, Muted `#94A0AD`, Things Blue `#2B7DE9` (`#EBF3FD` container), Emerald `#1E9E5A`/`#E9F7EF`, Coral `#D94848`/`#FDEEEE`, Amber `#D48806`/`#FEF7E6`, Purple `#7C5CBF`/`#F3EFFB`.
- **Spacing & Ergonomics:** `4dp` grid, `16dp` horizontal margin, `12dp` card gap, `14dp–16dp` card padding, `48dp × 48dp` minimum touch targets, linear (non-bouncing) code/diff scroll.

### Suggested Module Layout
- `:core:designsystem` — `LitHubTheme`, `Things3LightColorScheme` / `Things3DarkColorScheme`, `LitHubTypography`, `LitHubShapes`, `MotionTokens`, shared `HorizontalFloatingToolbar` & `SplitButton` wrappers.
- `:core:network` — Apollo GraphQL client, Ktor REST client, OAuth PKCE interceptor.
- `:core:database` — Room entities/DAOs and WorkManager sync/outbox workers.
- `:feature:today`, `:feature:inbox`, `:feature:repo`, `:feature:pr`, `:feature:diff`, `:feature:search` — UDF `ViewModel` (`StateFlow<UiState>`) + Compose screens.

### Implementation Verification Checklist
1. Verify `ShortNavigationBar` tab labels (`Today | Inbox | Explore | Profile`) and `#EBF3FD` active pill across all top-level destinations.
2. Confirm `HorizontalFloatingToolbar` clears bottom gesture insets (`16dp` above nav/system bar) with `48dp × 48dp` hit targets on all buttons and `SplitButton` chevrons.
3. Validate `horizontalScroll` + `Wrap` toggle on code/diff wells (`04`, `05`, `06`) and middle-ellipsized file breadcrumbs on `06`.
4. Test `MotionScheme.expressive()` spring settling on `120Hz` displays and `WorkManager` offline outbox state indicators.
