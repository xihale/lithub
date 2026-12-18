# LitHub Zen Mode — UI/UX & Architecture Design Specification

> **Status:** Canonical Design Contract  
> **Default State:** **ON by default** (`ZenModeConfig.Default` — master enabled + all 4 pillars enabled)  
> **Aesthetic Alignment:** Strictly honors LitHub's **Things 3 × Material 3 Expressive** system ([DESIGN.md](../DESIGN.md))

---

## 1. Design Thesis & Four Pillars

GitHub is noisy by default: vanity counters (stars, forks, watchers, followers), red numeric notification badges, social following feeds, rainbow label pills, and persistent chrome compete for attention during deep engineering work.

**Zen Mode** makes LitHub a calm, high-signal workspace out of the box—**enabled by default**—without removing any GitHub capability. Every hidden metric, collapsed feed, or dismissed chrome bar remains reachable or configurable with zero friction.

| # | Pillar | Config Flag | Default | Core Intent |
| :- | :--- | :--- | :-: | :--- |
| 1 | **Calm Anti-Noise (专注降噪)** | `hideSocialMetrics` | `true` | Hide social/vanity metrics (stars, forks, watchers, followers, following); replace numeric unread red badges with a quiet Things Blue dot; collapse Following feed noise. |
| 2 | **Minimalist UI (极简界面)** | `minimalistUi` | `true` | Streamline secondary card metadata and chip color noise; reduce visual density; spotlight core Today / Inbox / PR workflows on airy `#F5F6F8` / `#FFFFFF` surfaces. |
| 3 | **Immersive Reading (沉浸阅读)** | `immersiveReading` | `true` | De-emphasize or collapse top/bottom chrome and secondary metadata in Code, Diff, Issue, and PR detail views for distraction-free reading, with effortless one-tap reveal/toggle. |
| 4 | **Focus Filtering (专注过滤)** | `focusFiltering` | `true` | Prioritize direct-relevance items (`ASSIGN`, `REVIEW_REQUESTED`, `MENTION`) in Today and Inbox while gracefully tucking lower-priority updates behind a calm expandable disclosure. |

### Non-Negotiable Guardrails
- **Never destroy functionality:** Hiding star/fork/watcher counts NEVER hides the Star / Watch / Fork action buttons. Hiding follower/following counts NEVER hides the Follow button. Tucking lower-priority notifications NEVER deletes or marks them read.
- **No red badge anxiety:** In Zen Mode (`isHideSocialMetricsActive`), numeric unread badges are replaced by a quiet `6dp` Things Blue (`MaterialTheme.colorScheme.primary`, `#2B7DE9` light / `#5BA0F5` dark) dot.
- **Preserve individual pillar choices:** Turning the master switch OFF disables all active effects via computed properties while keeping each pillar's saved preference intact in DataStore.
- **Honor `DESIGN.md` back-navigation rules:** Any explicit full-chrome-hidden Immersive Reading mode MUST register `LitHubBackHandler` so system Back reveals chrome before popping the screen. Pure scroll-driven dock hiding MUST NOT intercept Back.

---

## 2. Data Contract & Foundation Architecture (`@foundation`)

### 2.1 `ZenModeConfig` in `:core:model`

Create `core/model/src/main/kotlin/com/lithub/android/core/model/ZenModeConfig.kt`:

```kotlin
package com.lithub.android.core.model

import kotlinx.serialization.Serializable

/**
 * Configuration for LitHub Zen Mode.
 * Enabled by default with all four calm-focus pillars active.
 */
@Serializable
data class ZenModeConfig(
    val enabled: Boolean = true,
    val hideSocialMetrics: Boolean = true,
    val minimalistUi: Boolean = true,
    val immersiveReading: Boolean = true,
    val focusFiltering: Boolean = true,
) {
    val isHideSocialMetricsActive: Boolean
        get() = enabled && hideSocialMetrics

    val isMinimalistUiActive: Boolean
        get() = enabled && minimalistUi

    val isImmersiveReadingActive: Boolean
        get() = enabled && immersiveReading

    val isFocusFilteringActive: Boolean
        get() = enabled && focusFiltering

    val activePillarCount: Int
        get() = if (!enabled) {
            0
        } else {
            var count = 0
            if (hideSocialMetrics) count++
            if (minimalistUi) count++
            if (immersiveReading) count++
            if (focusFiltering) count++
            count
        }

    companion object {
        val Default = ZenModeConfig()
        val Reader = ZenModeConfig(
            enabled = true,
            hideSocialMetrics = false,
            minimalistUi = true,
            immersiveReading = true,
            focusFiltering = false,
        )
        val Off = ZenModeConfig(enabled = false)
    }
}
```

> **Module Note:** `:core:model` is pure `kotlin-jvm` (no Compose runtime dependency). Because all properties are primitive `Boolean`s, Compose treats `ZenModeConfig` as immutable automatically.

### 2.2 Focus-Signal Helper on `NotificationReason`

In `core/model/src/main/kotlin/com/lithub/android/core/model/LitHubModels.kt`, add a canonical extension property so Inbox and any future focus surfaces share one definition:

```kotlin
val NotificationReason.isHighSignalFocus: Boolean
    get() = this == NotificationReason.REVIEW_REQUESTED ||
        this == NotificationReason.ASSIGN ||
        this == NotificationReason.MENTION
```

### 2.3 Persistence in `:core:database`

#### `UserPreferencesStore` (`AuthSessionStore.kt`)
Add default-implemented members to `interface UserPreferencesStore`:

```kotlin
fun observeZenModeConfig(): Flow<ZenModeConfig> =
    kotlinx.coroutines.flow.flowOf(ZenModeConfig.Default)

suspend fun setZenModeConfig(config: ZenModeConfig) {}
suspend fun setZenModeEnabled(enabled: Boolean) {}
suspend fun setZenHideSocialMetrics(enabled: Boolean) {}
suspend fun setZenMinimalistUi(enabled: Boolean) {}
suspend fun setZenImmersiveReading(enabled: Boolean) {}
suspend fun setZenFocusFiltering(enabled: Boolean) {}
```

#### `UserPreferencesDataStore` (`UserPreferencesDataStore.kt`)
Add keys under `internal object Keys`:

```kotlin
val ZEN_MODE_ENABLED = booleanPreferencesKey("zen_mode_enabled")
val ZEN_HIDE_SOCIAL_METRICS = booleanPreferencesKey("zen_mode_hide_social_metrics")
val ZEN_MINIMALIST_UI = booleanPreferencesKey("zen_mode_minimalist_ui")
val ZEN_IMMERSIVE_READING = booleanPreferencesKey("zen_mode_immersive_reading")
val ZEN_FOCUS_FILTERING = booleanPreferencesKey("zen_mode_focus_filtering")
```

Expose `val zenModeConfig: Flow<ZenModeConfig>` and `override fun observeZenModeConfig(): Flow<ZenModeConfig> = zenModeConfig`:

```kotlin
val zenModeConfig: Flow<ZenModeConfig> = dataStore.data.map { prefs ->
    ZenModeConfig(
        enabled = prefs[Keys.ZEN_MODE_ENABLED] ?: true,
        hideSocialMetrics = prefs[Keys.ZEN_HIDE_SOCIAL_METRICS] ?: true,
        minimalistUi = prefs[Keys.ZEN_MINIMALIST_UI] ?: true,
        immersiveReading = prefs[Keys.ZEN_IMMERSIVE_READING] ?: true,
        focusFiltering = prefs[Keys.ZEN_FOCUS_FILTERING] ?: true,
    )
}.distinctUntilChanged()
```

Implement the 6 suspend setters (`setZenModeConfig`, `setZenModeEnabled`, `setZenHideSocialMetrics`, `setZenMinimalistUi`, `setZenImmersiveReading`, `setZenFocusFiltering`) via `dataStore.edit { ... }`.

### 2.4 `LocalZenMode` & `LitHubTheme` in `:core:designsystem`

In `core/designsystem/src/main/kotlin/com/lithub/android/core/designsystem/theme/Theme.kt`:

```kotlin
val LocalZenMode = staticCompositionLocalOf { ZenModeConfig.Default }
```

Update `LitHubTheme(...)` signature to accept `zenMode: ZenModeConfig = ZenModeConfig.Default` and provide `LocalZenMode provides zenMode` inside `CompositionLocalProvider`.

Add accessor on `object LitHubTheme`:

```kotlin
val zenMode: ZenModeConfig
    @Composable
    @ReadOnlyComposable
    get() = LocalZenMode.current
```

### 2.5 Root Wiring in `MainActivity.kt`

1. Add `val zenMode: ZenModeConfig = ZenModeConfig.Default` to `RootThemeState`.
2. Combine `prefs.zenModeConfig` into `themeStateFlow` in `MainActivity.onCreate`.
3. Pass `zenMode = themeState.zenMode` into `LitHubTheme(...)`.
4. Observe unread notification count in `LitHubApp` (from `repository.observeUnreadNotificationCount()` or `repository.observeNotifications().map { list -> list.count { it.isUnread && !it.isDone } }.distinctUntilChanged()`) to drive the Inbox tab indicator in both Bottom Nav and `NavigationRail` (see §4.1).

### 2.6 Shared Components in `:core:designsystem`

#### `LitHubRepoRow` (`LitHubComponents.kt`)
Reads `val zenMode = LitHubTheme.zenMode` internally (no breaking parameter changes required for callers):
- **`zenMode.isHideSocialMetricsActive`**: Omit the Star icon + `formattedStars` and Fork icon + `formattedForks` clusters from the bottom metadata row. Keep `language` dot + name and `formattedUpdatedAt` timestamp cleanly aligned.
- **`zenMode.isMinimalistUiActive`**: Limit `description` from `maxLines = 2` to `maxLines = 1` and tighten vertical spacing slightly (`Arrangement.spacedBy(4.dp)` instead of `6.dp`) for crisp, airy scanning.

#### Optional Shared Calm Disclosure Row (`LitHubZenDisclosureRow`)
Provide a lightweight reusable composable in `:core:designsystem` (`LitHubComponents.kt`) so Today, Inbox, and PR/Issue timelines share identical Things 3 visual craft for tucked content:
- Height: `44dp` min (`48dp` touch target), full width, `16dp` horizontal padding.
- Surface: transparent on canvas (or subtle `surfaceContainerHigh.copy(alpha = 0.55f)` pill when used inline inside a card).
- Content: muted `13sp` `FontWeight.Medium` label (`onSurfaceVariant`), optional trailing subtle count (ONLY shown if `!zenMode.isHideSocialMetricsActive` or when non-vanity e.g. timeline events), and `18dp` animated rotating chevron (`0f` collapsed / `90f` or `180f` expanded) in `extended.textTertiary`.

---

## 3. Settings UI Design (`@settings-ui`)

> **Copy Convention:** All existing Settings screens (`SettingsCategory.kt`, `SettingsHubScreen.kt`, `SettingsDetailScreens.kt`) use crisp English strings directly in Kotlin. Zen Mode Settings follows this exact convention.

### 3.1 Settings Hub Integration (`SettingsCategory.kt` & `SettingsHubScreen.kt`)

1. Add `ZEN` as the **first** entry in `SettingsCategory`:
   ```kotlin
   ZEN(
       title = "Zen Mode",
       description = "Calm anti-noise, minimalist UI, immersive reading & focus filtering",
   ),
   ```
2. Place `SettingsCategory.ZEN` at the **top** of `SettingsGroup.CORE` (`Core & Personalization`), ahead of `APPEARANCE`, `READING`, and `ACCOUNTS`.
3. Visual styling in `categoryVisuals(SettingsCategory.ZEN)`:
   - **Icon:** Calm minimalist icon (`LitHubIcons.Zen` if added, or `LitHubIcons.VisibilityOff` / `LitHubIcons.FilterList` — preferred: add a crisp `1.75dp`-stroke concentric-circle / calm-leaf `LitHubIcons.Zen` vector in `LitHubIcons.kt`).
   - **Container:** `scheme.primaryContainer` (`#EBF3FD` light / soft blue dark).
   - **Icon Tint:** `scheme.primary` (`#2B7DE9` light / `#5BA0F5` dark).
4. Live summary helper in `SettingsFormatters`:
   ```kotlin
   fun zenModeSummary(config: ZenModeConfig): String = when {
       !config.enabled -> "Off"
       config.activePillarCount == 4 -> "On · All 4 pillars active"
       config.activePillarCount == 0 -> "On · No pillars enabled"
       else -> "On · ${config.activePillarCount} of 4 pillars"
   }
   ```
5. Badge pill in `categoryBadge(SettingsCategory.ZEN, state)`:
   - `"On"` when `state.zenMode.enabled` else `null`.

### 3.2 `SettingsState.kt`, `ProfileViewModel.kt`, `ProfileScreen.kt`

- Add `val zenMode: ZenModeConfig = ZenModeConfig.Default` to `ProfileUiState` and `SettingsDisplayState`.
- Add callbacks to `SettingsCallbacks`:
  ```kotlin
  val onToggleZenMode: (Boolean) -> Unit = {},
  val onToggleZenHideSocialMetrics: (Boolean) -> Unit = {},
  val onToggleZenMinimalistUi: (Boolean) -> Unit = {},
  val onToggleZenImmersiveReading: (Boolean) -> Unit = {},
  val onToggleZenFocusFiltering: (Boolean) -> Unit = {},
  val onApplyZenPreset: (ZenModeConfig) -> Unit = {},
  ```
- Wire `SettingsCategory.ZEN -> ZenModeSettingsScreen(state, callbacks, onBack = popToHub)` in `SettingsNavigationHost.kt` (automatically inherits `LitHubPredictiveBackContainer`).

### 3.3 Dedicated `ZenModeSettingsScreen` (`SettingsDetailScreens.kt`)

Uses `SettingsSubScreenScaffold(title = SettingsCategory.ZEN.title, onBack = onBack)`.

#### Layout Order (Top to Bottom)
1. **Live Calm Preview Card (`ZenModePreviewCard`)**:
   - Container: `Surface` with `LitHubCardShape` (`14dp`), `MaterialTheme.colorScheme.surfaceContainerLowest` (`#FFFFFF` light / `#21252C` dark), `1dp` `outlineVariant` border, `16dp` horizontal margin, `14dp` internal padding.
   - Header row inside card:
     - Left: `"Live preview"` (`LitHubMetaTextStyle`, `extended.textTertiary`)
     - Right: Status pill (`"Zen active"` in `primaryContainer`/`primary` when `state.zenMode.enabled`, or `"Standard"` in `surfaceContainerHigh`/`onSurfaceVariant` when off).
   - Miniature **Repo + Inbox** comparison preview that animates live with `AnimatedVisibility`:
     - Row A (Miniature Repo): `lithub/android` + `Kotlin · 2h`.
       - Description: 1 line when `isMinimalistUiActive`, 2 lines + neutral/colored tags (`android`, `compose`) when off.
       - Metrics: `★ 1.4k  ⑂ 128` visible ONLY when `!isHideSocialMetricsActive`.
     - Hairline divider (`0.5dp`).
     - Row B (Miniature Inbox indicator): `"Inbox"` label + trailing indicator:
       - When `isHideSocialMetricsActive`: quiet `6dp` Things Blue dot + `"New items"`.
       - When `!isHideSocialMetricsActive`: coral/red pill `"12"` + `"12 unread"`.
     - Row C (Miniature Focus / Reading strip): concise live tags showing `"Direct items first"` when `isFocusFilteringActive` and `"Auto-hide reading chrome"` when `isImmersiveReadingActive`.

2. **Master Switch Card** (`SettingsGroupCard`):
   - `SettingsToggleRow`:
     - Title: `"Zen Mode"`
     - Subtitle: `"Calm, low-noise GitHub workspace (enabled by default)"`
     - Checked: `state.zenMode.enabled`
     - Haptics: `haptics.toggleOn()` / `haptics.toggleOff()`

3. **Four Pillars Section** (`SettingsGroupLabel("Focus pillars")` + `SettingsGroupCard`):
   - All 4 rows have `enabled = state.zenMode.enabled` (softly dimmed when master is off; saved values preserved):
     1. **Hide social metrics** (`state.zenMode.hideSocialMetrics`)
        - Subtitle: `"Hide star, fork, watcher, and follower counts; replace numeric unread badges with a quiet dot"`
     2. **Minimalist UI** (`state.zenMode.minimalistUi`)
        - Subtitle: `"Streamline secondary card metadata, soften chip colors, and spotlight Today, Inbox, and PRs"`
     3. **Immersive reading** (`state.zenMode.immersiveReading`)
        - Subtitle: `"Collapse top and bottom chrome while reading code, diffs, issues, and PRs, with one-tap reveal"`
     4. **Focus filtering** (`state.zenMode.focusFiltering`)
        - Subtitle: `"Prioritize assigned, review-requested, and mentioned items while tucking lower-priority updates"`

4. **Quick Presets Section** (`SettingsGroupLabel("Presets")` + `SettingsGroupCard`):
   - `SettingsSegmentedRow` with 3 instant presets:
     - `"Full Zen"` → `ZenModeConfig.Default` (all 4 ON)
     - `"Reader"` → `ZenModeConfig.Reader` (`minimalistUi` + `immersiveReading` ON; metrics & full feed visible)
     - `"Standard"` → `ZenModeConfig.Off` (master OFF)
   - Selected highlight matches the active preset (`null` / no segment selected if the user customized an arbitrary combination, with a quiet `"Restore default (Full Zen)"` `TextButton` shown whenever `state.zenMode != ZenModeConfig.Default`).

---

## 4. Per-Screen UI & Behavioral Specification

### 4.1 Bottom Navigation Bar & Navigation Rail (`MainActivity.kt` — `@settings-ui`)

| State | `isHideSocialMetricsActive == true` (Zen Default) | `isHideSocialMetricsActive == false` (Standard) |
| :--- | :--- | :--- |
| `unreadCount == 0` | Clean Inbox icon, no badge | Clean Inbox icon, no badge |
| `unreadCount > 0` | **Quiet `6dp` Things Blue dot** (`MaterialTheme.colorScheme.primary`) anchored at top-end of the `22dp` Inbox icon with a `1.5dp` `extended.cardSurface` cutout ring. Zero numbers, zero red. | Compact numeric badge (`1`–`99+`) in `extended.coral` (`#D94848`) with white `10sp` tabular text anchored at top-end of the Inbox icon. |

- Apply identically to both compact portrait `bottomBar` and expanded `NavigationRail`.
- Accessibility `contentDescription`: in Zen Mode announce `"Inbox, new notifications"` (no anxiety count); in Standard Mode announce `"Inbox, $unreadCount unread"`.

---

### 4.2 Today Screen (`TodayScreen.kt` / `TodayViewModel.kt` — `@feature-focus`)

| Element | Calm Anti-Noise (`isHideSocialMetricsActive`) | Minimalist UI (`isMinimalistUiActive`) | Focus Filtering (`isFocusFilteringActive`) |
| :--- | :--- | :--- | :--- |
| **Active PRs Header** | Show calm subtitle `"Open"` instead of raw count badge if count > 0, or keep subtle muted text (no bold count badges). | Keep clean `ACTIVE PRS` section header. | Partition open PRs into **Focus PRs** (`pr.isReviewRequested \|\| pr.isViewerAuthor`) rendered first, and **Other open PRs** tucked below a calm `LitHubZenDisclosureRow("Other open PRs")` (collapsed by default). If Focus PRs is empty, show all open PRs directly so the workspace never looks falsely empty. |
| **Active PR Rows (`ActivePrRow`)** | No social counts shown. | Keep title (2-line max), `owner/repo #number`, status icon, and `"Review requested"` cue. Hide secondary diff-stat (`+12 -4`) and extra label chips on list rows. | Review-requested PRs float to the top of Focus PRs. |
| **Pinned / Recent Repos** | `LitHubRepoRow` automatically hides star & fork counts. | `LitHubRepoRow` uses 1-line description; cap default unpinned list to 4 items. | Unchanged (user's own pinned/recent repos are high-signal). |
| **Following Activity** | Collapsed by default behind a single calm `LitHubZenDisclosureRow("Following activity")` (no numeric event counter). Tapping expands inline preview or navigates to `FollowingActivitySubpage`. | Same calm collapsed disclosure row; removes multi-control header clutter when collapsed. | Collapsed by default whenever `isFocusFilteringActive \|\| isHideSocialMetricsActive`. |
| **Recent Activity** | Unchanged. | Cap inline preview to 3 compact rows (or tuck extra behind `"Show more"`). | Keep below Pinned Repos. |

---

### 4.3 Inbox Screen (`InboxScreen.kt` / `InboxViewModel.kt` — `@feature-focus`)

| Element | Calm Anti-Noise (`isHideSocialMetricsActive`) | Minimalist UI (`isMinimalistUiActive`) | Focus Filtering (`isFocusFilteringActive`) |
| :--- | :--- | :--- | :--- |
| **Header Subtitle** | Replace `"$unreadCount unread"` with `"New items"` (when `unreadCount > 0`) or `"All caught up"` (when `0`). Keep `"Saved · This device"` / `"Done"` without pressure counters. | Keep `"Mark all read"` and `"Select"` clean and uncluttered. | Add subtle `"Focus"` indicator pill next to subtitle when focus partitioning is active. |
| **Secondary Filter Row** (`InboxSecondaryFilterRow`) | Unchanged. | Hidden by default when `selectedRepo == null && selectedReason == null`; reveal via a compact `"Filter"` pill button in the filter strip (toggles inline visibility). Always visible if a secondary filter is actively applied. | Unchanged. |
| **Notification Partitioning** | Unchanged. | Unchanged. | Applies when `selectedFilter == InboxFilter.ALL` (or `UNREAD`) and `selectedReason == null`: split visible items into **Direct (`item.reason.isHighSignalFocus`: `REVIEW_REQUESTED`, `ASSIGN`, `MENTION`)** shown immediately, and **Other updates (`COMMENT`, `CI_ACTIVITY`, `STATE_CHANGE`)** tucked below a calm `LitHubZenDisclosureRow("Other updates")` (`rememberSaveable` collapsed by default). If Direct list is empty and Other updates is non-empty, display a calm inline card `"All clear on direct items"` above the disclosure row. |
| **Notification Rows** | Unread indicator remains a quiet `6dp` Things Blue dot (`#2B7DE9`), never red. | Streamline row metadata to `repo · relativeTime` + subtle muted reason text (no high-chroma reason badge pills). | Direct items retain subtle semantic icon cues. |

---

### 4.4 Repository Overview (`RepoScreen.kt` — `@feature-reading`)

| Element | Calm Anti-Noise (`isHideSocialMetricsActive`) | Minimalist UI (`isMinimalistUiActive`) |
| :--- | :--- | :--- |
| **Hero Action Strip (`Star \| Watch \| Fork`)** | **Keep all 3 action buttons functional** (`Star`/`Starred`, `Watch`/`Watching`/`Ignoring`, `Fork`/`Forking`), pass `countText = null` to all 3 `RepoActionSegment`s so star, watcher, and fork numbers are completely hidden. | Clean `48dp` hairline-bounded strip with balanced `weight(1f)` spacing when counts are hidden. |
| **Hero Metadata** | Hide any inline star/fork/watcher counts. | Keep owner/repo, description, and single-line `language · updatedRelative`. Hide secondary topic pill rows and license clutter when `isMinimalistUiActive`. |
| **Navigation Rows (`Code`, `Issues`, `Pull Requests`, `Actions`, etc.)** | Keep functional navigation rows; omit vanity counts while preserving functional workflow access. | Airy `LitHubGroupedCard` rows with crisp `1dp` hairlines. |

---

### 4.5 Immersive Reading Screens (`@feature-reading`)

Applies whenever `zenMode.isImmersiveReadingActive` is `true` on:
1. **`RepoCodeScreen.kt`** (when viewing a file, `selectedFile != null`)
2. **`DiffReviewScreen.kt`**
3. **`PrDetailScreen.kt`**
4. **`IssueDetailScreen.kt`**

#### Unified Immersive Reading Interaction Model
To keep all 4 reading screens completely consistent and effortless:

1. **Two Composable States:**
   - `isExplicitImmersive: Boolean` (`rememberSaveable { mutableStateOf(false) }`): toggled by a **1-tap Focus Reader icon button** in the screen's top bar (e.g., `LitHubIcons.Fullscreen` / `LitHubIcons.VisibilityOff` / calm reader icon, `48dp` touch target, `contentDescription = "Immersive reading"`).
   - `isScrollChromeHidden: Boolean`: derived smoothly from the screen's `LazyListState` / `ScrollState` when `zenMode.isImmersiveReadingActive`:
     - Hides secondary chrome after scrolling down past item `1` (or `> 96px` downward delta).
     - Immediately reveals chrome on scrolling back up (or returning to top `firstVisibleItemIndex == 0`).
   - Effective state:
     - `hideBottomChrome = zenMode.isImmersiveReadingActive && (isExplicitImmersive || isScrollChromeHidden)`
     - `hideTopChrome = zenMode.isImmersiveReadingActive && isExplicitImmersive`
     - `compactHeader = zenMode.isImmersiveReadingActive && (isExplicitImmersive || isScrollChromeHidden)`

2. **One-Tap Reveal Pill (when `hideTopChrome || hideBottomChrome`):**
   - When `isExplicitImmersive == true`, render a whisper-quiet floating reveal pill anchored `12dp` from `Alignment.BottomEnd` (or `TopEnd` below status bar) with `navigationBarsPadding()`:
     - Surface: `MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f)`, `1dp` `outlineVariant` border, `CircleShape` / `full` pill, `36dp` visual height inside a `48dp` minimum touch target.
     - Content: `16dp` icon + `"Show controls"` (`12sp` Medium, `onSurfaceVariant`).
     - Tapping sets `isExplicitImmersive = false` and restores all chrome with `LitHubMotion` spring animation.

3. **Back Navigation Compliance (`DESIGN.md` §8):**
   ```kotlin
   LitHubBackHandler(
       enabled = zenMode.isImmersiveReadingActive && isExplicitImmersive,
       onBack = { isExplicitImmersive = false },
   )
   ```
   - When in explicit full-screen immersive reading, pressing system Back exits immersive mode first; pressing Back again pops the screen.
   - When only `isScrollChromeHidden` is true (user simply scrolled down), Back pops the screen normally without trapping the user.
   - If `zenMode.isImmersiveReadingActive` becomes `false` while open, automatically reset `isExplicitImmersive = false`.

#### Per-Screen Immersive & Minimalist Details

| Screen | Top Chrome Behavior | Bottom Chrome Behavior | Content / Metadata Minimalism (`isMinimalistUiActive`) |
| :--- | :--- | :--- | :--- |
| **`RepoCodeScreen`** (`selectedFile != null`) | Explicit immersive hides `LitHubTopAppBar` & `CodeBreadcrumbBar` via `AnimatedVisibility`, giving edge-to-edge code reading with `statusBarsPadding()`. | N/A (code viewer has no persistent bottom dock; floating reveal pill appears at bottom-end). | In file view, streamline top bar subtitle to file path only when minimalist is on; keep syntax highlighting and line numbers crisp. |
| **`DiffReviewScreen`** | `DiffStickyHeader`: when `compactHeader` (scroll down), smoothly collapses the secondary control row (`Unified \| Split`, `Wrap`, `Range`) leaving a slim `40dp` breadcrumb + `Viewed` checkbox bar; when `isExplicitImmersive`, hides the entire sticky header for full-bleed diff hunks. | `DiffReviewFloatingDock`: smoothly slides out via `AnimatedVisibility(visible = !hideBottomChrome, enter = LitHubMotion.bottomBarEnter(), exit = LitHubMotion.bottomBarExit())`. Always stays visible if inline comment composer or range selection is active. | Keep `#F8F9FB` recessed diff wells and `#E9F7EF`/`#FDEEEE` tints crisp; zero extra clutter. |
| **`PrDetailScreen`** | `PrDetailTopBar`: hidden via `AnimatedVisibility` when `isExplicitImmersive == true`; always visible during normal scroll so Back/Diff remain reachable. | `PrActionFloatingDock`: `visible = pr != null && !hideBottomChrome`. | Soften PR label chips to neutral `surfaceContainerHigh` + `onSurfaceVariant` (keep semantic Open/Merged/Closed/Draft status pill untouched). Collapse non-comment low-signal timeline events (`labeled`, `unlabeled`, `referenced`, `milestoned`, etc.) behind a single calm `LitHubZenDisclosureRow("N timeline events")` when `isMinimalistUiActive`. |
| **`IssueDetailScreen`** | `IssueDetailTopBar`: hidden via `AnimatedVisibility` when `isExplicitImmersive == true`. | `IssueFloatingCommentBar`: `visible = uiState.issue != null && (!hideBottomChrome \|\| uiState.commentDraft.isNotBlank())` (never hide while user has an active draft!). | Soften Issue label chips to calm neutral tone when `isMinimalistUiActive`; collapse low-signal metadata clutter while keeping body prose and comments prominent. |

---

### 4.6 Profile (`@settings-ui`), User Profile & Search (`@feature-reading`)

#### `ProfileScreen.kt` (Own Profile Tab)
- **`isHideSocialMetricsActive`**:
  - In `EditorialIdentityHeader`, hide the `Followers` and `Following` numeric `IdentityStatCell`s. Keep `Repositories` (useful personal navigation, or render as a clean `"Repositories"` link without social vanity pressure).
  - `RecentRepositoriesBand` uses `LitHubRepoRow`, which automatically hides star/fork counts.
  - Keep the Settings gear icon prominently accessible in the top bar.
- **`isMinimalistUiActive`**:
  - Keep identity header, bio, work radar, and recent repos airy and uncluttered.

#### `UserProfileScreen.kt` & `UserProfileSections.kt`
- **`isHideSocialMetricsActive`**:
  - Hide the `InlineEditorialStat` row (`"61 followers · 92 following"`). Keep the `FollowActionButton` (`Follow` / `Following`) fully functional!
  - Repository rows (`LitHubRepoRow`) automatically hide star/fork counts.
- **`isMinimalistUiActive`**:
  - Keep bio, location/company metadata concise; omit decorative clutter.

#### `SearchScreen.kt` (Explore & Search Tab)
- **`isHideSocialMetricsActive`**:
  - `RepoResultCard` delegates to `LitHubRepoRow`, automatically hiding star/fork counts.
  - `UserResultCard`: hide follower count / vanity stats, keeping avatar, name, `@login`, and bio.
- **`isMinimalistUiActive`**:
  - On idle `ExploreDiscoveryFeed`, soften `ExploreTopicCard` container tints to calm neutral `surfaceContainerLow` with `outlineVariant` hairline (replacing saturated per-topic color blocks) so Explore feels cohesive with Things 3 calm paper surfaces.

---

## 5. Implementation Ownership & File Map

To allow parallel implementation without merge conflicts:

| Agent | Owned Modules / Files | Key Deliverables |
| :--- | :--- | :--- |
| **`@foundation`** | `:core:model`, `:core:database`, `:core:designsystem` (`ZenModeConfig.kt`, `LitHubModels.kt`, `AuthSessionStore.kt`, `UserPreferencesDataStore.kt`, `Theme.kt`, `LitHubComponents.kt`, `LitHubIcons.kt`) | `ZenModeConfig` (default ON), `NotificationReason.isHighSignalFocus`, DataStore keys/Flows/setters + unit tests, `LocalZenMode` + `LitHubTheme.zenMode`, `LitHubRepoRow` zen behavior, `LitHubZenDisclosureRow`. |
| **`@settings-ui`** | `:app` ONLY (`MainActivity.kt`, `ProfileViewModel.kt`, `ProfileScreen.kt`, `profile/settings/*`, `app/src/test/**`) | Wire `LocalZenMode` at app root + quiet dot Inbox nav badge in `MainActivity.kt`; `SettingsCategory.ZEN` + `ZenModeSettingsScreen` (live preview + master + 4 pillars + 3 presets) + formatters/tests; hide social vanity stats & minimalist polish on `ProfileScreen.kt`. |
| **`@feature-focus`** | `:feature:today` and `:feature:inbox` ONLY (`TodayScreen.kt`, `TodayViewModel.kt`, `InboxScreen.kt`, `InboxViewModel.kt`, tests) | Focus filtering & calm disclosures in Today & Inbox, anti-noise subtitles & collapsed Following feed, streamlined row metadata & unit tests. |
| **`@feature-reading`** | `:feature:repo`, `:feature:pr`, `:feature:user`, `:feature:search` ONLY (`RepoScreen.kt`, `RepoCodeScreen.kt`, `DiffReviewScreen.kt`, `PrDetailScreen.kt`, `IssueDetailScreen.kt`, `UserProfileScreen.kt`, `UserProfileSections.kt`, `UserProfileExtrasComponents.kt`, `SearchScreen.kt`) | Unified Immersive Reading (1-tap toggle + scroll-reactive dock/header collapse + reveal pill + `LitHubBackHandler`) on Code/Diff/PR/Issue; hide Star/Fork/Watcher/Follower/Following counts & minimalist UI across Repo, UserProfile, Search, PR/Issue. |

---

## 6. Verification Checklist

- [ ] Fresh install / cleared DataStore defaults to `ZenModeConfig.Default` (`enabled = true`, all 4 pillars `true`).
- [ ] Bottom Nav & NavigationRail show a quiet `6dp` Things Blue dot when unread > 0 in Zen Mode, and numeric coral badge when `hideSocialMetrics = false`.
- [ ] Star, Fork, Watcher, Follower, and Following counts are hidden across Today, Repo Hero, Profile, User Profile, and Search when `isHideSocialMetricsActive == true`, while Star/Watch/Fork/Follow actions still work.
- [ ] Inbox partitions `REVIEW_REQUESTED`, `ASSIGN`, `MENTION` above a calm collapsed `"Other updates"` disclosure when `isFocusFilteringActive == true`, and shows `"All clear on direct items"` when only lower-priority updates exist.
- [ ] Today prioritizes direct PRs and collapses `Following Activity` behind a calm disclosure by default.
- [ ] Code, Diff, PR Detail, and Issue Detail support both scroll-reactive chrome de-emphasis and explicit 1-tap Immersive Reading with a `48dp`-hit-target reveal pill and proper `LitHubBackHandler` exit.
- [ ] Settings Hub prominently displays `Zen Mode` in `Core & Personalization` with live summary; `ZenModeSettingsScreen` live preview animates smoothly on every toggle; disabling master preserves individual pillar states.
