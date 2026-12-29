# Portable Design System Specification — Crisp Paper × Linear Obsidian × Expressive Motion

> **Origin:** Consolidated & frozen directly from LitHub's production `:core:designsystem` implementation (`Color.kt`, `Type.kt`, `Shape.kt`, `Motion.kt`, `Theme.kt`, `LitHubComponents.kt`, `ZenScrollChrome.kt`, `LitHubHaptics.kt`, `LitHubPredictiveBack.kt`).  
> **Goal:** A self-contained, domain-agnostic design specification ready to copy into **any** new mobile, desktop, or web product.  
> **Aesthetic Thesis:** **Things 3 paper-clean light craft** + **Linear obsidian 4-tier dark precision** + **Material 3 Expressive 120Hz tactile physics** + **Calm-first Zen Mode**.

---

## 1. Visual Theme & Core Principles

1. **Flat, Edge-to-Edge, Zero Boxes:** Content runs full-width (`100%`) directly on a unified flat canvas with `0dp` corners (`RectangleShape`, except circular avatars, status dots, and drag handles). Zero floating card rectangles, zero side box margins, zero heavy drop shadows. Hierarchy comes from typography, natural whitespace (`16–24dp` before sections, `10–14dp` row padding), and sparing whisper-quiet `0.5dp` inset hairlines (`~6%` alpha) only where consecutive rows genuinely benefit.
2. **Unified Flat Surface Palettes:**
   - **Light Mode (Pure Crisp Paper):** Canvas & flat surface (`#FFFFFF`), recessed code/media well (`#F3F5F8`), inset/pill (`#ECEFF4`), highest container (`#E2E6EC`), deep slate ink (`#0F172A`).
   - **Dark Mode (Linear Obsidian):** Canvas & flat surface (`#0B0D11`), recessed code/media well (`#11151C`), lifted overlay container (`#151922`), inset/pill (`#1C212C`).
   - **Pure Black (AMOLED) Option:** True `#000000` canvas & flat surface, recessed code well (`#0A0A0D`), lifted overlay container (`#121215`), inset/pill (`#1A1A1E`), highest container (`#25252A`).
3. **Calm Default (Zen First):** Strip vanity metrics and loud red badge anxiety out of the box. Replace numeric red badges with a quiet `6dp` primary-blue dot when calm mode is active. Keep every action reachable — hide noise, never destroy capability.
4. **120Hz Interruptible Physics:** Spatial changes (position, scale, bounds) use tuned springs; opacity and color use non-overshooting tweens; content scroll stays linear and crisp (never bouncy).
5. **Accessible by Architecture:** Every theme supports **Standard / Medium / High contrast**, **Reduced Motion**, **Haptic toggle**, and **Pure Black dark mode** at the root theme provider level. Screen-reader semantics are built into every surface: mark screen titles, section headers, and Markdown H1–H6 headings with `Modifier.semantics { heading() }` (`LitHubMarkdownHeading`); expose `Role.Button` and localized expanded/collapsed `stateDescription` on disclosures and localized checked/unchecked `stateDescription` on read-only checklist indicators; merge interactive checkbox/switch/radio rows into a single focus node via `Modifier.toggleable`/`Modifier.selectable` with `onCheckedChange = null` on child controls; set `contentDescription = null` on decorative icons beside visible text; and announce dynamic inline errors and confirmation messages with `LiveRegionMode.Polite` (`LitHubLiveRegionText` / `Modifier.litHubLiveRegion`).

---

## 2. Color Palette & Surface Roles

### 2.1 Neutral Surfaces & Inks

| Role | Light (Pure Paper) | Dark (Linear Obsidian) | Dark (AMOLED Pure Black) | Compose / Semantic Role |
| :--- | :--- | :--- | :--- | :--- |
| **App Canvas & Flat Surface** | `#FFFFFF` | `#0B0D11` | `#000000` | `background` / `surface` / `surfaceContainerLowest` / `cardSurface` |
| **Code / Media Well (Recessed)** | `#F3F5F8` | `#11151C` | `#0A0A0D` | `surfaceContainerLow` / `codeWell` |
| **Overlay Container (Lifted)** | `#FFFFFF` | `#151922` | `#121215` | `surfaceContainer` |
| **Subtle Pill / Inset / Pressed** | `#ECEFF4` | `#1C212C` | `#1A1A1E` | `surfaceContainerHigh` / `surfaceInset` / `subtlePill` |
| **Highest Container** | `#E2E6EC` | `#283040` | `#25252A` | `surfaceContainerHighest` |
| **Segmented Track** | `#EEF1F5` | `#11151C` | `#0A0A0D` | `segmentedTrack` |
| **Segmented Active Pill** | `#FFFFFF` | `#222836` | `#202024` | `segmentedActive` |
| **Card Border (`0.5dp`, overlays/a11y)** | `rgba(15, 23, 42, 0.07)` | `rgba(255, 255, 255, 0.08)` | `rgba(255, 255, 255, 0.09)` | `cardBorder` |
| **Inset Hairline Divider (`0.5dp`)** | `rgba(15, 23, 42, 0.06)` | `rgba(255, 255, 255, 0.06)` | `rgba(255, 255, 255, 0.08)` | `outlineVariant` / `hairline` |
| **Primary Ink** | `#0F172A` | `#F2F4F8` | `#F2F4F8` | `onSurface` / `onBackground` |
| **Secondary Ink** | `#475569` | `#949BA6` | `#949BA6` | `onSurfaceVariant` / `secondary` |
| **Muted / Tertiary Ink** | `#5B687A` | `#828B9A` | `#828B9A` | `outline` / `textTertiary` |
| **Shimmer Base** | `#EAEEF3` | `#191E28` | `#121215` | `shimmerBase` |
| **Shimmer Highlight** | `#F5F7FA` | `#242B38` | `#1E1E24` | `shimmerHighlight` |

> **Surface Tint & Role Rule:** Always set `surfaceTint = Color.Transparent` so elevation never muddies surfaces with automatic tint overlays. `surfaceContainerLowest` / `cardSurface` equals `background` so zero floating boxes appear; `surfaceContainerLow` is the recessed tinted `codeWell`; `surfaceContainer` lifts modal sheets, dialogs, and dropdown menus cleanly above the flat canvas in Dark and AMOLED.

### 2.2 Brand Primary & Semantic Accents

| Role | Light Ink | Light Container | Dark Ink | Dark Container | Typical Meaning |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Primary (Calm Blue)** | `#1E66D0` | `#E6F0FD` *(on: `#154CA1`)* | `#58A6FF` *(on: `#071B36`)* | `#1A2F4B` *(on: `#CDE4FF`)* | CTAs, active nav pill, links, unread dot, active progress |
| **Emerald (Positive)** | `#1A8754` | `#E6F6EE` | `#3FB950` | `#122B1E` | Open, success, pass, confirmed, addition |
| **Coral (Destructive)** | `#D63E46` | `#FDECEE` | `#F85149` *(on: `#3B0B0E`)* | `#36181C` | Error, closed/rejected, fail, deletion |
| **Amber (Warning / Highlight)** | `#9A5B00` | `#FEF5E4` | `#D29922` | `#302410` | Star, draft, pending, search match highlight |
| **Purple (Special / Completed)** | `#7552BF` | `#F2ECFC` | `#A371F7` *(on: `#1B1030`)* | `#241B38` | Merged, archived, pro/special state |

### 2.3 Dynamic Contrast Adjustment Rules

Support three contrast levels (`STANDARD`, `MEDIUM`, `HIGH`) by interpolating inks toward pure `#000000` (Light) or `#FFFFFF` (Dark) and raising hairline/border alpha:

| Level | Primary Ink Lerp | Secondary Ink Lerp | Tertiary / Outline Lerp | Hairline Alpha (L / D) | Card Border Alpha (L / D) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `STANDARD` | `0%` | `0%` | `0%` | `0.06` / `0.06` | `0.07` / `0.08` *(overlays/inputs only)* |
| `MEDIUM` | `35%` | `30%` | `25%` | `0.14` / `0.18` | `0.20` / `0.24` |
| `HIGH` | `100%` | `65%` | `55%` | `0.28` / `0.32` | `0.38` / `0.42` |

---

## 3. Typography System

- **UI & Editorial Sans:** Platform clean sans (or `Inter` / `Geist` / `SF Pro`). Disable extra Android font padding (`includeFontPadding = false`) and center line-height alignment for predictable vertical rhythm.
- **Monospace:** Platform monospace (or `JetBrains Mono`). Strictly reserved for code, diffs, IDs, SHAs, paths, branches, and technical tokens.
- **Tabular Numerals (`font-feature-settings: "tnum"`):** Mandatory for timestamps, counters, KPIs, dates, line numbers, and badges so live updates never jitter horizontally.
- **CJK Reading Comfort:** `bodyLarge` uses a generous `1.63x` line-height (`15 / 24.5`).

| Role / Scale | Weight | Size / Line Height | Tracking | Special Features | Usage |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `displaySmall` | Bold (700) | `32` / `38` | `-0.5` | — | Hero numerals / onboarding |
| `headlineLarge` | Bold (700) | `28` / `34` | `-0.5` | — | Prominent screen titles |
| `headlineMedium` | SemiBold (600) | `26` / `33` | `-0.3` | — | Standard top-level screen titles |
| `headlineSmall` | SemiBold (600) | `21` / `29` | `-0.2` | — | Sub-page / sheet headings |
| `titleLarge` | SemiBold (600) | `17.5` / `24` | `-0.15` | — | Section headers, modal titles |
| `titleMedium` | Medium (500) | `15` / `21.5` | `-0.1` | — | Card / list item titles |
| `titleSmall` | SemiBold (600) | `14` / `20` | `-0.05` | — | Compact card headers, group labels |
| `bodyLarge` | Regular (400) | `15` / `24.5` | `+0.1` | `1.63×` line height | Primary prose, Markdown, comments |
| `bodyMedium` | Regular (400) | `13.5` / `21` | `+0.05` | — | Secondary prose, descriptions |
| `bodySmall` | Regular (400) | `12.5` / `18` | `0` | — | Metadata, timestamps, sublabels |
| `labelLarge` | Medium (500) | `13` / `18` | `0` | — | Buttons, segmented pills, chips |
| `labelMedium` | Medium (500) | `12` / `15` | `+0.1` | — | Status badges, toolbar captions |
| `labelSmall` | SemiBold (600) | `11` / `14` | `+0.7` | Uppercase optional | Eyebrow / micro section labels |
| `metaTabular` | Medium (500) | `12` / `16` | `0` | `tnum` | Timestamps, counts, handles |
| `numericTabular` | SemiBold (600) | `13` / `17` | `-0.1` | `tnum` | KPI counters, dates, table cells |
| `code` | Regular (400) Mono | `12.5` / `19.5` | `0` | `tnum` | Code blocks, diffs, source viewer |
| `monoMeta` | Medium (500) Mono | `12` / `16` | `0` | `tnum` | Branch pills, IDs, commit SHAs |

---

## 4. Shape, Elevation & Spacing System

Built on a strict **`4dp` / `4px` baseline grid**.

### 4.1 Corner Radii Scale

**Sharp, Flat, Edge-to-Edge Editorial Geometry (`0dp`):** All structural surfaces (sections, list rows, code/diff wells, controls, menus, dialogs, and modal sheets) use `RectangleShape` (`0dp` corners) and run full-width (`100%`) directly on the canvas with zero floating box margins. Hierarchy comes from typography, natural whitespace, and sparing `0.5dp` inset hairlines. Circular geometry (`CircleShape`) is strictly reserved for avatars, unread/status indicator dots, and native toggle controls.

| Token | Radius | Usage |
| :--- | :--- | :--- |
| `extraSmall` / `small` / `Control` | `0` (`RectangleShape`) | Buttons, chips, compact inputs, status badges, segmented segments |
| `medium` / `Code` | `0` (`RectangleShape`) | Full-width recessed code/diff wells, nested media blocks, inline banners, snackbars |
| `large` / `Card` / `Menu` / `Dialog` | `0` (`RectangleShape`) | Flat edge-to-edge sections, dropdown menus, alert dialogs |
| `extraLarge` / `Sheet` | `0` (`RectangleShape`) | Modal bottom sheets |
| `Pill` | `9999` *(full)* | Circular avatars, status dots, drag handle |

### 4.2 Spacing & Ergonomics

- **Content horizontal padding:** `16` (internal row padding directly on full-width edge-to-edge surfaces — never outer box margins)
- **Section top spacing:** `20` (`6` bottom before first row)
- **Row vertical padding:** `10–14`
- **Chip / icon inline gap:** `8`
- **Resting elevation:** `0` (flat canvas; zero boxes, zero borders)
- **Overlay elevation:** `3dp` light shadow + `0.5dp` `cardBorder` in Light; `0dp` + `0.5dp` `cardBorder` on lifted `surfaceContainer` in Dark / AMOLED
- **Minimum touch target:** `48 × 48` on all interactive icons, chevrons, and inline actions
- **Edge-to-edge:** Status bar icons match theme luminance; floating bottom docks always clear gesture insets + `16` margin

---

## 5. Motion Language (120Hz Tuned)

### 5.1 Rules
- **Spatial changes** (position, scale, size) → **Spring** (interruptible at 120Hz).
- **Effects changes** (alpha, color) → **Non-overshooting Tween**.
- **GPU-first:** Prefer `transform` / `graphicsLayer` (`scale`, `alpha`, `translation`) over layout-thrashing animations.
- **Reduced Motion:** Fall back from expressive springs to standard/minimal curves when user enables reduced motion.

### 5.2 Easing Curves & Durations

| Token | Value | Usage |
| :--- | :--- | :--- |
| `EmphasizedEasing` | `cubic-bezier(0.2, 0.0, 0.0, 1.0)` | Standard effects, color shifts |
| `EmphasizedDecelerateEasing` | `cubic-bezier(0.05, 0.7, 0.1, 1.0)` | Entering fades |
| `EmphasizedAccelerateEasing` | `cubic-bezier(0.3, 0.0, 0.8, 0.15)` | Exiting fades |
| `ExitDuration` | `80ms` | Fast fade-out before removal |
| `FastDuration` | `110ms` | Micro color/alpha feedback, list fades |
| `StandardDuration` | `150ms` | Skeleton-to-content crossfade, overlays |
| `EmphasizedDuration` | `200ms` | Prominent state transitions |

### 5.3 Tuned Spring Specs

| Spec | Damping Ratio | Stiffness | Usage |
| :--- | :--- | :--- | :--- |
| `PressScaleSpec` | `0.88` | `1600` | Tactile press-down micro-scale on cards/buttons |
| `FastSpatialSpec` | `0.90` | `1600` | Quick tab scale, overlay exit, pills |
| `DefaultSpatialSpec` | `0.92` | `1100` | Screen slide, bottom bar reveal/hide, default transitions |
| `DefaultSizeSpatialSpec` | `0.95` | `1100` | Vertical expand/collapse sections |
| `ListItemPlacementSpec` | `1.00` *(no bounce)* | `900` | List reordering & swipe removal |
| `ExpressiveSpatialSpec` | `0.82` | `850` | Playful spatial moments (FAB morph, sheet settle) |

### 5.4 Canonical Transition Patterns
- **Skeleton → Content:** Crossfade `fadeIn(150ms)` + `fadeOut(80ms)`, unclipped size.
- **Tab / Segment Switch:** Same-level uses `fadeIn(110ms)` + `scaleIn(0.985 → 1.0)`; directional uses `±width/22` slide + fade.
- **Screen Push / Pop:** Incoming slides `±width/5` + fade; outgoing detail recedes `∓width/10` + `scale(0.97)` + fade.
- **1:1 Predictive Back:** Unified Android-native linear `140ms` tracking (`scale 1.0 → 0.92`, `slide ±4% width`, `16dp` corner radius, `4dp` shadow elevation, `0.12` scrim fade) with transform origin biased opposite the swiped edge (`0.85` for left edge, `0.15` for right edge), natural decelerating commit settle, respecting `reducedMotion`. Regular button pops stay flat (`slide ±width/5 + fade`) without forced rounded corners.

---

## 6. Semantic Haptic Vocabulary

Map interactions by **meaning**, not raw vibration strength (respect global `hapticFeedbackEnabled` setting):

| Semantic Action | Android 11–14+ Constant | Fallback | When to Trigger |
| :--- | :--- | :--- | :--- |
| `confirm()` | `CONFIRM` | `VIRTUAL_KEY` | Task completed, save succeeded, primary commit |
| `reject()` | `REJECT` | `LONG_PRESS` | Validation error, blocked action, delete cancel |
| `toggleOn()` | `TOGGLE_ON` | `CLOCK_TICK` | Switch/checkbox turned ON |
| `toggleOff()` | `TOGGLE_OFF` | `CLOCK_TICK` | Switch/checkbox turned OFF |
| `segmentTick()` | `SEGMENT_TICK` | `CLOCK_TICK` | Switching segmented controls / tabs / filters |
| `gestureActivate()` | `GESTURE_THRESHOLD_ACTIVATE` | `VIRTUAL_KEY` | Swipe-to-done threshold crossed |

---

## 7. Reusable Component Primitives

| Component | Design Spec |
| :--- | :--- |
| **Grouped Card (Flat Section)** | Full-width `RectangleShape` (`0dp`), `background` fill, `0dp` shadow, `null` border — seamlessly flat on the canvas. Inner rows rely on generous vertical padding (`10–14dp`) and sparing inset `0.5dp` `hairline` dividers. |
| **Section Header** | `16dp` horizontal, `20dp` top, `6dp` bottom padding; `labelSmall` SemiBold muted ink (`textTertiary`), calm tracking (`+0.2sp`), no forced uppercase so English & CJK both read naturally. |
| **Screen Header** | Top-level `headlineMedium` (`26/33 SemiBold -0.3`), quiet right-aligned status pill or action icons; collapses 1:1 with finger drag in reading/Zen views. |
| **Segmented Control** | `36–40` height, `segmentedTrack` background, `segmentedActive` active pill, `labelLarge` text, `segmentTick()` haptic. |
| **Floating Action Dock** | `0dp` (`RectangleShape`), `surfaceContainerHigh` (dark/AMOLED) or `#FFFFFF` (light), `0.5dp` `cardBorder`, `3dp` soft shadow in light, floats `16` above gesture inset. |
| **Split Button** | Primary action + trailing chevron (`1` inner gap, `0dp` corners). |
| **Status Pill** | Semantic container fill + semantic ink text (`labelMedium`), optional leading `6dp` dot or `14dp` icon. |
| **Filter Chip / Input** | Flat `subtlePill` fill for unselected chips (selected `primaryContainer`) and recessed `codeWell` for text inputs/comment composers. Borders appear only on focus, error, or `MEDIUM` / `HIGH` contrast. |
| **Wavy Progress Bar** | Subtle `2dp` stroke in Primary Blue directly beneath detail headers for active async/background sync work. |
| **Zen Disclosure Row** | Quiet collapsible row (`subtlePill` wash when pill-backed) that tucks lower-priority items without hiding them permanently. |
| **Modal Bottom Sheet** | `0dp` corners (`RectangleShape`), `surfaceContainer` fill (lifted in Dark/AMOLED, `#FFFFFF` in Light), centered drag handle, scrim fade, dismiss via window back / swipe down. |
| **Dropdown Menu / Dialog** | `0dp` corners (`RectangleShape`), `surfaceContainer` fill, `0.5dp` `cardBorder`, soft `3dp` shadow in light mode. |

---

## 8. Zen Mode & Immersive Interaction Framework

Reusable across any content/productivity/developer app:

| Pillar | Flag | Intent |
| :--- | :--- | :--- |
| **Calm Anti-Noise** | `hideSocialMetrics` | Hide vanity counters (likes, followers, stars); replace red numeric badges with a quiet `6dp` Primary Blue dot. |
| **Minimalist UI** | `minimalistUi` | Reduce secondary metadata and rainbow chip colors; spotlight core workflows. |
| **Immersive Reading** | `immersiveReading` | 1:1 finger-coupled collapsing top/bottom chrome during scroll (`onPreScroll` physics — zero 2× velocity jump); optional full-chrome-hidden focus mode. |
| **Focus Filtering** | `focusFiltering` | Surface direct-action items first; tuck passive updates inside a calm expandable disclosure row. |

**Non-Negotiable Guardrails:**
1. **Hide noise, never functionality** — hiding counts never hides action buttons; tucking updates never deletes them.
2. **Preserve sub-preferences** — master OFF disables all pillars via computed properties without wiping individual toggles.
3. **Predictable Back Navigation:**
   - Full-screen in-screen overlays / subpages → wrap in a predictive-back container that pops one layer at a time.
   - Transient modes (search mode, multi-select, explicit full-screen reading) → register a Back handler that exits the mode before leaving the screen.
   - Pure scroll-driven header/dock hiding → **must not** intercept Back.
   - Modal sheets / dialogs → rely on native dismiss, never stack a duplicate outer Back handler.

---

## 9. Copy-Paste Token Quick Reference

### 9.1 CSS Custom Properties (Web / Desktop / Electron / Tauri)

```css
:root {
  /* Surfaces (Light — Flat Edge-to-Edge Paper) */
  --canvas: #FFFFFF;
  --card: #FFFFFF;
  --container: #FFFFFF;
  --inset: #ECEFF4;
  --container-highest: #E2E6EC;
  --code-well: #F3F5F8;
  --segmented-track: #EEF1F5;
  --segmented-active: #FFFFFF;
  --card-border: rgba(15, 23, 42, 0.07);
  --hairline: rgba(15, 23, 42, 0.06);

  /* Inks */
  --ink-primary: #0F172A;
  --ink-secondary: #475569;
  --ink-muted: #5B687A;

  /* Brand & Semantics */
  --primary: #1E66D0;
  --primary-container: #E6F0FD;
  --on-primary-container: #154CA1;
  --emerald: #1A8754;
  --emerald-bg: #E6F6EE;
  --coral: #D63E46;
  --coral-bg: #FDECEE;
  --amber: #9A5B00;
  --amber-bg: #FEF5E4;
  --purple: #7552BF;
  --purple-bg: #F2ECFC;

  /* Radii & Spacing */
  --radius-control: 0px;
  --radius-code: 0px;
  --radius-card: 0px;
  --radius-sheet: 0px;
  --radius-pill: 9999px;
  --space-gutter: 16px;
  --space-section-gap: 20px;

  /* Motion */
  --ease-emphasized: cubic-bezier(0.2, 0, 0, 1);
  --ease-decel: cubic-bezier(0.05, 0.7, 0.1, 1);
  --ease-accel: cubic-bezier(0.3, 0, 0.8, 0.15);
  --dur-exit: 80ms;
  --dur-fast: 110ms;
  --dur-std: 150ms;
  --dur-emph: 200ms;

  /* Typography */
  --font-sans: "Inter", system-ui, -apple-system, sans-serif;
  --font-mono: "JetBrains Mono", ui-monospace, SFMono-Regular, monospace;
}

@media (prefers-color-scheme: dark) {
  :root {
    --canvas: #0B0D11;
    --card: #0B0D11;
    --container: #151922;
    --inset: #1C212C;
    --container-highest: #283040;
    --code-well: #11151C;
    --segmented-track: #11151C;
    --segmented-active: #222836;
    --card-border: rgba(255, 255, 255, 0.08);
    --hairline: rgba(255, 255, 255, 0.06);

    --ink-primary: #F2F4F8;
    --ink-secondary: #949BA6;
    --ink-muted: #828B9A;

    --primary: #58A6FF;
    --primary-container: #1A2F4B;
    --on-primary-container: #CDE4FF;
    --emerald: #3FB950;
    --emerald-bg: #122B1E;
    --coral: #F85149;
    --coral-bg: #36181C;
    --amber: #D29922;
    --amber-bg: #302410;
    --purple: #A371F7;
    --purple-bg: #241B38;
  }
}

.theme-amoled {
  --canvas: #000000;
  --card: #000000;
  --container: #121215;
  --inset: #1A1A1E;
  --container-highest: #25252A;
  --code-well: #0A0A0D;
  --segmented-track: #0A0A0D;
  --segmented-active: #202024;
  --card-border: rgba(255, 255, 255, 0.09);
  --hairline: rgba(255, 255, 255, 0.08);
}

.tabular {
  font-variant-numeric: tabular-nums;
}
```

### 9.2 Jetpack Compose Tokens (Android / Compose Multiplatform)

```kotlin
// Light (Flat Edge-to-Edge Paper)
val LightCanvas = Color(0xFFFFFFFF)
val LightCard = Color(0xFFFFFFFF)
val LightContainer = Color(0xFFFFFFFF)
val LightInset = Color(0xFFECEFF4)
val LightContainerHighest = Color(0xFFE2E6EC)
val LightCodeWell = Color(0xFFF3F5F8)
val LightCardBorder = Color(0x120F172A)   // 7%
val LightHairline = Color(0x0F0F172A)     // 6%
val LightInkPrimary = Color(0xFF0F172A)
val LightInkSecondary = Color(0xFF475569)
val LightInkMuted = Color(0xFF5B687A)
val PrimaryLight = Color(0xFF1E66D0)
val PrimaryContainerLight = Color(0xFFE6F0FD)

// Dark (Linear Obsidian Flat)
val DarkCanvas = Color(0xFF0B0D11)
val DarkCard = Color(0xFF0B0D11)
val DarkContainer = Color(0xFF151922)
val DarkInset = Color(0xFF1C212C)
val DarkContainerHighest = Color(0xFF283040)
val DarkCodeWell = Color(0xFF11151C)
val DarkCardBorder = Color(0x14FFFFFF)    // 8%
val DarkHairline = Color(0x10FFFFFF)      // 6%
val DarkInkPrimary = Color(0xFFF2F4F8)
val DarkInkSecondary = Color(0xFF949BA6)
val DarkInkMuted = Color(0xFF828B9A)
val PrimaryDark = Color(0xFF58A6FF)
val PrimaryContainerDark = Color(0xFF1A2F4B)

// AMOLED Pure Black (Flat)
val AmoledBlack = Color(0xFF000000)
val AmoledCard = Color(0xFF000000)
val AmoledCodeWell = Color(0xFF0A0A0D)
val AmoledSurface = Color(0xFF121215)
val AmoledSurfaceHigh = Color(0xFF1A1A1E)
val AmoledSurfaceHighest = Color(0xFF25252A)

// Shapes (sharp 0dp corners across all structural surfaces)
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp),
)

// Core Springs (120Hz)
val PressScaleSpec = spring<Float>(dampingRatio = 0.88f, stiffness = 1600f)
val FastSpatialSpec = spring<Float>(dampingRatio = 0.90f, stiffness = 1600f)
val DefaultSpatialSpec = spring<Float>(dampingRatio = 0.92f, stiffness = 1100f)
val ExpressiveSpatialSpec = spring<Float>(dampingRatio = 0.82f, stiffness = 850f)
```

---

## 10. Do / Do Not & Adoption Checklist

### Do Not
- Do not use heavy dark drop shadows, neon glows, or saturated full-bleed colored app bars.
- Do not use thick `2dp+` borders on cards or let default surface elevation tint muddy white/dark surfaces.
- Do not use pure `#000000` as the *default* dark canvas (reserve it for explicit AMOLED mode).
- Do not bounce scrollable content or code/diff blocks.
- Do not show numeric red unread badges when calm mode is active.
- Do not sacrifice core actions when reducing visual density.

### New-Project Adoption Checklist
- [ ] Wire flat Light (`#FFFFFF` canvas & surface), Dark Obsidian (`#0B0D11`), and optional AMOLED (`#000000`) palettes with `surfaceTint = Transparent`.
- [ ] Map `surfaceContainerLowest` / `cardSurface` to `background` (zero boxes), `surfaceContainerLow` to recessed `codeWell`, and `surfaceContainer` to lifted overlays.
- [ ] Expose root accessibility toggles: `themeContrast` (`STANDARD`/`MEDIUM`/`HIGH`), `reducedMotion`, `hapticFeedbackEnabled`, `pureBlackDarkMode`.
- [ ] Apply `tnum` on all dynamic numbers, counters, timestamps, and line numbers.
- [ ] Use `4dp` spacing rhythm, `8 / 10 / 14 / 20 / full` radii, and `48×48` minimum touch targets.
- [ ] Pre-allocate spring/tween motion specs and respect `reducedMotion`.
- [ ] Implement semantic haptic wrapper (`confirm`, `reject`, `toggleOn`, `toggleOff`, `segmentTick`, `gestureActivate`).
- [ ] Audit Back navigation for every overlay, transient mode, and full-screen reading view.
- [ ] Ship offline-first cached states with quiet inline status pills instead of blank error walls.
