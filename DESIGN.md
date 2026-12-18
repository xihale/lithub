# LitHub — Things 3 × Material 3 Expressive Design System

## 1. Visual Theme & Aesthetic Thesis
**LitHub** is a calm, tactile, speed-first native Android GitHub client uniting **Things 3 light-mode craft** with **Material 3 Expressive (MD3E)** ergonomics.
- **Atmosphere:** Airy, paper-clean light mode by default. Generous whitespace, whisper-soft tonal grouping, and restrained visual noise keep focus on code reviews, notifications, and pull requests.
- **Tactile Craft (Zero Clutter):** Zero gimmicks, zero neon gradients, zero heavy borders, and zero drop-shadow clutter. Hierarchy comes from calm `#F5F6F8` canvas vs. crisp `#FFFFFF` grouped cards, `1dp` hairline dividers (`rgba(15, 23, 42, 0.07)`), and whisper-light elevation (`0–1dp` resting, `2dp` floating chrome).
- **Native MD3E Ergonomics:** Expressive spring physics (`MotionScheme.expressive()`), tactile floating action docks, swipe-to-done triage, and thumb-reachable bottom controls make dense GitHub workflows feel effortless on mobile.

---

## 2. Color Palette & Surface Roles

### Light Mode (Primary — Things 3 Airy Canvas)
| Role | Hex / RGBA | Compose Token Mapping | Usage |
| :--- | :--- | :--- | :--- |
| **App Canvas** | `#F5F6F8` | `background` / `surface` | Primary screen backdrop across all top-level and detail views |
| **Grouped Card Surface** | `#FFFFFF` | `surfaceContainerLowest` | Elevated grouped lists, inbox items, PR cards, comment cards |
| **Subtle Pill / Pressed Surface** | `#ECEFF3` | `surfaceContainerHigh` | Pressed rows, inactive segmented pills, search well, filter chips |
| **Code & Diff Well** | `#F8F9FB` | `surfaceContainerLow` | Recessed unified diff canvas, code blocks, file headers |
| **Hairline Divider** | `rgba(15, 23, 42, 0.07)` | `outlineVariant` | `1dp` row separators, card hairlines, floating dock edge |
| **Primary Ink** | `#1B2128` | `onSurface` | Titles, body prose, primary icons, code text |
| **Secondary Ink** | `#5E6B78` | `onSurfaceVariant` | Repo names, author handles, timestamps, secondary icons |
| **Muted Ink** | `#94A0AD` | `outline` | Placeholder text, line numbers, disabled states, chevron hints |
| **Things Blue (Primary)** | `#2B7DE9` | `primary` | Primary CTAs, active nav icon, links, floating `+` action, active CI wave |
| **Things Blue Container** | `#EBF3FD` | `primaryContainer` | Active nav pill, selected segment, focused chip, unread indicator tint |
| **On Primary / On Container** | `#FFFFFF` / `#174EA6` | `onPrimary` / `onPrimaryContainer` | High-contrast labels & icons over Things Blue fills |

### Semantic GitHub Status Tokens (Light Mode)
| Semantic State | Ink / Accent | Tinted Container | Usage |
| :--- | :--- | :--- | :--- |
| **Open / Pass / Diff Add** | `#1E9E5A` (Emerald) | `#E9F7EF` | Open Issue/PR badges, passing CI checks, added diff lines |
| **Closed / Fail / Diff Del** | `#D94848` (Coral Red) | `#FDEEEE` | Closed/rejected states, failed CI runs, removed diff lines |
| **Highlight / Star / Draft Warn** | `#D48806` (Muted Amber) | `#FEF7E6` | Starred repos, review-requested highlights, pending checks |
| **Merged** | `#7C5CBF` (Soft Purple) | `#F3EFFB` | Merged PR pills, purple merge icons, branch merge events |

### Dark Mode (Harmonious Counterpart — Things 3 Dark Slate)
| Role | Hex / RGBA | Usage |
| :--- | :--- | :--- |
| **App Canvas** | `#181B20` | Calm dark slate backdrop (never pure `#000000`) |
| **Grouped Card Surface** | `#21252C` | Grouped list cards, inbox rows, comment blocks |
| **Subtle Pill / Pressed Surface** | `#292E37` | Search field, inactive segments, pressed highlights |
| **Code & Diff Well** | `#14171B` | Recessed diff hunks and monospace code regions |
| **Hairline Divider** | `rgba(255, 255, 255, 0.07)` | Subtle `1dp` row and floating dock separators |
| **Primary / Secondary Ink** | `#E8ECF0` / `#9AA5B1` | High-legibility text and muted metadata |
| **Soft Things Blue** | `#5BA0F5` | Primary actions, active tab tint, CI progress wave (container `rgba(91, 160, 245, 0.16)`) |

---

## 3. Typography System
- **UI & Editorial Sans:** `Inter` — clean geometric/humanist sans with airy line-height, restrained weight contrast (never heavy black display weights), and crisp legibility on light paper surfaces.
- **Code & Developer Metadata:** `JetBrains Mono` — used strictly for code blocks, unified diffs, branch names, commit SHAs, file paths, and PR/Issue IDs (`#412`) with `font-variant-numeric: tabular-nums`.

| Role | Font & Weight | Size / Line Height | Tracking | Usage |
| :--- | :--- | :--- | :--- | :--- |
| **Screen Title** | `Inter` Bold (700) | `26sp` / `32sp` | `-0.4sp` | Top-level headers (`Today`, `Inbox`, `Repositories`) |
| **Section Heading** | `Inter` SemiBold (600) | `18sp` / `24sp` | `-0.2sp` | Sheet titles, PR detail header, grouped section titles |
| **Card / Item Title** | `Inter` Medium (500–600) | `15.5sp` / `21sp` | `-0.1sp` | Issue/PR titles (2-line max), notification subjects |
| **Body Prose** | `Inter` Regular (400) | `14.5sp` / `22sp` | `0sp` | Markdown comments, PR descriptions, README text |
| **Metadata / Sublabel** | `Inter` Regular (400) | `12.5sp` / `17sp` | `0sp` | Repo path (`org/repo`), author, relative timestamp |
| **Pill / Chip Label** | `Inter` Medium (500) | `12sp` / `15sp` | `+0.1sp` | Status chips, filter segments, toolbar captions |
| **Code / Diff Mono** | `JetBrains Mono` Regular (400) | `13sp` / `19.5sp` | `0sp` | Diff lines, source viewer, branch pills, `#142`, tabular numbers |

---

## 4. Shape, Elevation & Spacing System
Built on a strict **`4dp` baseline grid** with calm, consistent radii that separate airy chrome from structured developer content:
- **Grouped Cards (`14dp`):** Standard `#FFFFFF` grouped containers (inbox stacks, PR summary cards, timeline blocks) with whisper elevation (`0–1dp`) and `1dp` hairline border — no heavy drop shadows.
- **Code & Diff Blocks (`10dp`):** `#F8F9FB` recessed diff hunks, file accordion cards, and Markdown code fences with `1dp` hairline outline.
- **Buttons & Segments (`8dp`):** Standard secondary buttons, connected segment inner corners, and compact repo/branch tags.
- **Pills & Floating Chrome (`full` / `9999dp`):** Floating action dock (`HorizontalFloatingToolbar`), soft status chips, search bar, and user avatars.
- **Floating `+` Action Button:** Iconic circular (`full`) or soft squircle (`18dp`) `#2B7DE9` button with crisp white `+` icon, resting `16dp` from trailing edge with a whisper-soft tinted shadow (`0 4px 12px rgba(43, 125, 233, 0.24)`).
- **Spacing Rhythm:** `16dp` horizontal screen padding, `12dp` gap between grouped cards, `14dp–16dp` internal card padding, `8dp` chip/icon spacing, `48dp × 48dp` minimum touch targets for all interactive controls.

---

## 5. MD3 Expressive Android Compose Mapping
Map the Things 3 aesthetic cleanly onto official Android Jetpack Compose **Material 3 Expressive** components:
1. **Theme & Motion (`MaterialExpressiveTheme`):** Use `MotionScheme.expressive()` for tactile spring physics on bottom-sheet expansion, inbox swipe-to-done checkmark completion, and floating dock morphing. Keep code & diff scrolling crisp and linear.
2. **`ShortNavigationBar`:** Whisper-quiet `64dp` light bottom bar (`#FFFFFF` / `#F5F6F8` translucent surface with top hairline) hosting 4 destinations (`Home`, `Inbox`, `Explore`, `Profile`). Active destination uses `#EBF3FD` pill + `#2B7DE9` icon/label; inactive uses `#5E6B78`. Hidden on detail & diff screens.
3. **`HorizontalFloatingToolbar`:** Full-pill (`52dp` height, `#FFFFFF` surface, `1dp` `rgba(15,23,42,0.07)` hairline, whisper elevation) floating `16dp` above the bottom gesture inset for contextual actions (Inbox batch triage: `Done`, `Save`, `Mute`; Diff review: `Prev/Next File`, `Wrap`, `Review`; PR detail: `Comment`, `Approve`).
4. **`SplitButton`:** Primary action + trailing chevron (`1dp` inner gap, `8dp` inner radius, `full` outer caps) for multi-mode actions (`Approve | ▾ Request Changes`, `Merge | ▾ Squash / Rebase`, `Star | ▾ Watch / List`).
5. **`ButtonGroup`:** Connected pill segments (`36dp–40dp` height, `#ECEFF3` track, `#FFFFFF` or `#EBF3FD` active pill) for instant view switching (`Inbox | Saved | Done`, `Unified | Split`, `Files | Checks`).
6. **`LinearWavyProgressIndicator`:** Ultra-subtle `2dp`-stroke Things Blue (`#2B7DE9`) wave tucked beneath PR/Actions headers for active CI runs and background offline outbox sync.

---

## 6. Motion, Iconography & Micro-Interactions
- **Spring Physics:** Use `MotionScheme.expressive()` spatial springs (`dampingRatio ≈ 0.8`, `stiffness ≈ 380`) for card expansion, bottom sheets, swipe-to-done reveal, and floating `+` menu transitions. Never bounce code scroll views or diff hunks.
- **Swipe-to-Done Triage:** Horizontal swipe on Inbox rows reveals a soft `#E9F7EF` Emerald Done pill (trailing) or `#EBF3FD` Things Blue Save/Snooze pill (leading) with subtle haptic confirmation.
- **Iconography:** Outlined `20dp`–`22dp` rounded-cap Material Symbols (`1.75dp` stroke weight) in `#5E6B78` default and `#2B7DE9` active. GitHub semantic icons (PR open, merged, closed, check, comment) use their respective semantic ink tokens.
- **Tactile Checkboxes:** Inbox items and diff viewed-file toggles use crisp `18dp` rounded-square (`5dp` radius) or circular checkboxes with `#94A0AD` resting stroke and `#2B7DE9` / `#1E9E5A` checked fill.
- **Loading & Refresh:** Pull-to-refresh uses a calm `#2B7DE9` subtle indicator on `#F5F6F8`; skeleton placeholders use gentle `#ECEFF3` shimmerless or ultra-slow tonal blocks.

---

## 7. Canonical Screen Patterns (Stitch Reference)
1. **Home / Today Dashboard:** Airy `#F5F6F8` canvas, bold `26sp` `Today` title with subtle offline/sync pill, horizontal quick-resume cards (`14dp`), grouped `#FFFFFF` cards for Assigned PRs & Pinned Repos, whisper-quiet `ShortNavigationBar`, and iconic floating `+` button.
2. **Inbox Triage:** Clean `ButtonGroup` (`Unread | Saved | Done`) below title, grouped `#FFFFFF` notification cards (`14dp`) with tactile circular checkboxes, subtle repo/reason metadata, `#2B7DE9` unread dot, and floating triage dock on multi-select.
3. **Repository Overview:** Calm header card (`14dp`) with repo title, description, star/fork `SplitButton`, compact language/branch pills (`JetBrains Mono`), and grouped rows for Issues, PRs, Actions, and README prose.
4. **Issue & PR Detail:** Conversational timeline in `#FFFFFF` grouped cards (`14dp`), `2dp` `LinearWavyProgressIndicator` for running CI checks, soft semantic status pill (`Open`, `Merged`, `Draft`), and bottom `HorizontalFloatingToolbar` (`Comment` + `SplitButton[Approve]`).
5. **Mobile Diff Review:** Sticky top file breadcrumb with `X / Y viewed` toggle and `Unified | Split` `ButtonGroup`, recessed `#F8F9FB` diff well (`10dp`), `13sp` `JetBrains Mono` tabular line numbers, `#E9F7EF` / `#FDEEEE` full-width diff line tints, inline review comment cards, and floating review dock.
6. **Search & Explore:** Full-pill `#ECEFF3` search bar (`48dp` height), `ButtonGroup` scope filter (`Repos | Code | Issues | Users`), and clean grouped result rows with matched mono snippets.

---

## 8. Layout, Accessibility & Craft Guardrails
- **Target Frame:** Android portrait `412 × 915dp` (or `390 × 844dp`), edge-to-edge with dark status bar icons (`#1B2128` on `#F5F6F8`) in Light Mode and light icons (`#E8ECF0` on `#181B20`) in Dark Mode.
- **Touch & Contrast:** Minimum `48dp × 48dp` interactive hit areas on all icon buttons, `SplitButton` segments, and diff line-comment triggers. Maintain WCAG AA (`>= 4.5:1`) contrast on all primary and secondary text.
- **Offline-First Honesty:** Never show blank offline error walls; render cached grouped cards with a quiet `#ECEFF3` header pill (`"Offline · 2 queued"`) and subtle pending-sync badge on queued comments.
- **Back Navigation Standard:** Every in-screen state that changes the visible hierarchy without pushing a Navigation 3 entry must explicitly handle system Back:
  - Full-screen in-screen subpages / overlays (e.g., Repo subpages, Settings layers, User social subviews) must wrap their overlay in `LitHubPredictiveBackContainer(enabled = ..., onBack = ...)` so predictive-back edge swipes and system Back pop one layer at a time (including inner levels like code folders, commit details, or workflow runs).
  - In-screen transient modes (e.g., Explore search mode, Inbox multi-select, Diff range selection) must register `LitHubBackHandler(enabled = ..., onBack = ...)` from `:core:designsystem` so Back exits the mode before popping the host screen or switching tabs.
  - Modal bottom sheets and dialogs rely on their own window `onDismissRequest`; never stack a duplicate outer `BackHandler` on top of a `LitHubPredictiveBackContainer` for the same state.
- **Do Not:**
  - Do not use heavy dark drop shadows or layered glowing cards.
  - Do not use neon accents, saturated full-bleed colored app bars, or decorative gradients.
  - Do not use thick `2dp+` card borders or pure `#000000` dark surfaces.
  - Do not cram desktop multi-column tables or ungrouped 50-file diff dumps onto mobile portrait.

---

## 9. Jetpack Compose Token Quick Reference
```kotlin
// Light Mode (Primary — Things 3 Craft)
val LitHubLightColors = lightColorScheme(
    primary = Color(0xFF2B7DE9),          // Things Blue
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEBF3FD),
    onPrimaryContainer = Color(0xFF174EA6),
    background = Color(0xFFF5F6F8),       // Airy Canvas
    surface = Color(0xFFF5F6F8),
    surfaceContainerLowest = Color(0xFFFFFFFF), // Grouped Card
    surfaceContainerLow = Color(0xFFF8F9FB),    // Code / Diff Well
    surfaceContainerHigh = Color(0xFFECEFF3),   // Pill / Pressed
    onSurface = Color(0xFF1B2128),
    onSurfaceVariant = Color(0xFF5E6B78),
    outline = Color(0xFF94A0AD),
    outlineVariant = Color(0x120F172A),   // rgba(15, 23, 42, 0.07)
)

// Semantic Accents (Light)
// Emerald #1E9E5A (bg #E9F7EF) · Coral #D94848 (bg #FDEEEE)
// Amber   #D48806 (bg #FEF7E6) · Purple #7C5CBF (bg #F3EFFB)
```
