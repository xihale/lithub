# Portable Design System Specification — Crisp Paper × Linear Obsidian × Expressive Motion

> **Origin:** Consolidated & frozen directly from LitHub's production `:core:designsystem` implementation (`Color.kt`, `Type.kt`, `Shape.kt`, `Motion.kt`, `Theme.kt`, `LitHubComponents.kt`, `ZenScrollChrome.kt`, `LitHubHaptics.kt`, `LitHubPredictiveBack.kt`).  
> **Goal:** A self-contained, domain-agnostic design specification ready to copy into **any** new mobile, desktop, or web product.  
> **Aesthetic Thesis:** **Things 3 paper-clean light craft** + **Linear obsidian 4-tier dark precision** + **Material 3 Expressive 120Hz tactile physics** + **Calm-first Zen Mode**.

---

## 1. Visual Theme & Core Principles

1. **Zero Clutter, Zero Heavy Shadows:** Hierarchy comes from crisp surface-tier contrast, `0.5dp` hairline card borders (`8%` alpha), and quieter inner dividers (`5%` alpha) — never heavy drop shadows, neon gradients, or thick `2dp+` outlines.
2. **Dual-Character Surfaces:**
   - **Light Mode (Pure Crisp Paper):** Pure white canvas & cards (`#FFFFFF`), recessed inset/pill surfaces (`#ECEFF4`), cool-tinted code/media wells (`#F0F2F6`), deep slate ink (`#0F172A`).
   - **Dark Mode (Linear Obsidian 4-Tier):** Deep slate-black canvas (`#0B0D11`), elevated card (`#13161C`), pill/inset (`#1C2029`), recessed well (`#0F1217` — deliberately darker than card).
   - **Pure Black (AMOLED) Option:** True `#000000` canvas with stepped neutral containers (`#0A0A0A`, `#121212`, `#1A1A1A`, `#242424`).
3. **Calm Default (Zen First):** Strip vanity metrics and loud red badge anxiety out of the box. Replace numeric red badges with a quiet `6dp` primary-blue dot when calm mode is active. Keep every action reachable — hide noise, never destroy capability.
4. **120Hz Interruptible Physics:** Spatial changes (position, scale, bounds) use tuned springs; opacity and color use non-overshooting tweens; content scroll stays linear and crisp (never bouncy).
5. **Accessible by Architecture:** Every theme supports **Standard / Medium / High contrast**, **Reduced Motion**, **Haptic toggle**, and **Pure Black dark mode** at the root theme provider level.

---

## 2. Color Palette & Surface Roles

### 2.1 Neutral Surfaces & Inks

| Role | Light (Pure Paper) | Dark (Linear Obsidian) | Dark (AMOLED Pure Black) | Compose / Semantic Role |
| :--- | :--- | :--- | :--- | :--- |
| **App Canvas** | `#FFFFFF` | `#0B0D11` | `#000000` | `background` / `surface` |
| **Grouped Card Surface** | `#FFFFFF` | `#13161C` | `#0A0A0A` | `surfaceContainerLowest` / `cardSurface` |
| **Code / Media Well (Recessed)** | `#F0F2F6` | `#0F1217` | `#080808` | `codeWell` |
| **Subtle Pill / Inset / Pressed** | `#ECEFF4` | `#1C2029` | `#121212` | `surfaceContainerHigh` / `surfaceInset` / `subtlePill` |
| **Highest Container** | `#DDE4EE` | `#2B3340` | `#242424` | `surfaceContainerHighest` |
| **Segmented Track** | `#E8ECF2` | `#0F1217` | `#0C0C0C` | `segmentedTrack` |
| **Segmented Active Pill** | `#FFFFFF` | `#242935` | `#1E1E1E` | `segmentedActive` |
| **Card Border (`0.5dp`)** | `rgba(15, 23, 42, 0.08)` | `rgba(255, 255, 255, 0.08)` | `rgba(255, 255, 255, 0.12)` | `cardBorder` |
| **Inner Hairline Divider** | `rgba(15, 23, 42, 0.05)` | `rgba(255, 255, 255, 0.05)` | `rgba(255, 255, 255, 0.09)` | `outlineVariant` / `hairline` |
| **Primary Ink** | `#0F172A` | `#F2F4F8` | `#F2F4F8` | `onSurface` / `onBackground` |
| **Secondary Ink** | `#475569` | `#949BA6` | `#949BA6` | `onSurfaceVariant` / `secondary` |
| **Muted / Tertiary Ink** | `#8896A8` | `#636B78` | `#636B78` | `outline` / `textTertiary` |
| **Shimmer Base** | `#E6ECF3` | `#1E242D` | `#121212` | `shimmerBase` |
| **Shimmer Highlight** | `#F6F8FB` | `#2B3442` | `#1A1A1A` | `shimmerHighlight` |

> **Surface Tint Rule:** Always set `surfaceTint = Color.Transparent` so elevation never muddies pure white or obsidian surfaces with automatic tint overlays.

### 2.2 Brand Primary & Semantic Accents

| Role | Light Ink | Light Container | Dark Ink | Dark Container | Typical Meaning |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Primary (Calm Blue)** | `#2574E8` | `#E6F0FD` *(on: `#154CA1`)* | `#58A6FF` *(on: `#071B36`)* | `#1A2F4B` *(on: `#CDE4FF`)* | CTAs, active nav pill, links, unread dot, active progress |
| **Emerald (Positive)** | `#1A8754` | `#E6F6EE` | `#3FB950` | `#122B1E` | Open, success, pass, confirmed, addition |
| **Coral (Destructive)** | `#D63E46` | `#FDECEE` | `#F85149` *(on: `#3B0B0E`)* | `#36181C` | Error, closed/rejected, fail, deletion |
| **Amber (Warning / Highlight)** | `#C97A00` | `#FEF5E4` | `#D29922` | `#302410` | Star, draft, pending, search match highlight |
| **Purple (Special / Completed)** | `#7552BF` | `#F2ECFC` | `#A371F7` *(on: `#1B1030`)* | `#241B38` | Merged, archived, pro/special state |

### 2.3 Dynamic Contrast Adjustment Rules

Support three contrast levels (`STANDARD`, `MEDIUM`, `HIGH`) by interpolating inks toward pure `#000000` (Light) or `#FFFFFF` (Dark) and raising hairline/border alpha:

| Level | Primary Ink Lerp | Secondary Ink Lerp | Tertiary / Outline Lerp | Hairline Alpha (L / D) | Card Border Alpha (L / D) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `STANDARD` | `0%` | `0%` | `0%` | `0.05` / `0.05` | `0.08` / `0.08` |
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

| Token | Radius | Usage |
| :--- | :--- | :--- |
| `extraSmall` / `small` / `Control` | `8` | Buttons, chips, compact inputs, connected segment inner corners |
| `medium` / `Code` | `10` | Recessed code/diff wells, nested media blocks, inline banners |
| `large` / `Card` / `Menu` / `Dialog` | `14` | Grouped cards, dropdown menus, alert dialogs |
| `extraLarge` / `Sheet` | `20` *(top corners)* | Modal bottom sheets |
| `Pill` | `9999` *(full)* | Floating toolbars/docks, search wells, status pills, avatars, FABs |

### 4.2 Spacing & Ergonomics

- **Horizontal screen gutter:** `16`
- **Gap between grouped cards:** `12`
- **Internal card padding:** `14–16`
- **Chip / icon inline gap:** `8`
- **Resting elevation:** `0` (`cardBorder` `0.5dp` defines edges)
- **Floating chrome elevation:** `1–2dp` whisper-light + `0.5dp` hairline border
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
- **1:1 Predictive Back:** Unified linear `140ms` rounded-card tracking (`scale 1.0 → 0.90`, `slide ±8% width`, `24dp` corner radius, `12dp` shadow elevation, `0.14` scrim fade) with transform origin biased opposite the swiped edge (`0.85` for left edge, `0.15` for right edge), respecting `reducedMotion`.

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
| **Grouped Card** | `14` radius, `cardSurface` fill, `0.5dp` `cardBorder`, `0dp` shadow, optional press-scale feedback (`PressScaleSpec`). Inner rows separated by `hairline` inset dividers. |
| **Screen Header** | Top-level `headlineMedium` (`26/33 SemiBold -0.3`), quiet right-aligned status pill or action icons; collapses 1:1 with finger drag in reading/Zen views. |
| **Segmented Control** | `36–40` height, `segmentedTrack` background, `segmentedActive` active pill, `labelLarge` text, `segmentTick()` haptic. |
| **Floating Action Dock** | Full-pill (`52` height), `cardSurface` (or translucent blur), `0.5dp` `cardBorder`, `1–2dp` elevation, floats `16` above gesture inset. |
| **Split Button** | Primary action + trailing chevron (`1` inner gap, `8` inner radius, full outer pill caps). |
| **Status Pill** | Full-pill, semantic container fill + semantic ink text (`labelMedium`), optional leading `6dp` dot or `14dp` icon. |
| **Wavy Progress Bar** | Subtle `2dp` stroke in Primary Blue directly beneath detail headers for active async/background sync work. |
| **Zen Disclosure Row** | Quiet collapsible row (`hairline` border or `subtlePill` wash) that tucks lower-priority items without hiding them permanently. |
| **Modal Bottom Sheet** | `20` top corners, centered pill drag handle, scrim fade, dismiss via window back / swipe down. |
| **Dropdown Menu / Dialog** | `14` radius, `cardSurface` fill, `0.5dp` `cardBorder`. |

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
  /* Surfaces (Light — Pure Crisp Paper) */
  --canvas: #FFFFFF;
  --card: #FFFFFF;
  --inset: #ECEFF4;
  --code-well: #F0F2F6;
  --segmented-track: #E8ECF2;
  --segmented-active: #FFFFFF;
  --card-border: rgba(15, 23, 42, 0.08);
  --hairline: rgba(15, 23, 42, 0.05);

  /* Inks */
  --ink-primary: #0F172A;
  --ink-secondary: #475569;
  --ink-muted: #8896A8;

  /* Brand & Semantics */
  --primary: #2574E8;
  --primary-container: #E6F0FD;
  --on-primary-container: #154CA1;
  --emerald: #1A8754;
  --emerald-bg: #E6F6EE;
  --coral: #D63E46;
  --coral-bg: #FDECEE;
  --amber: #C97A00;
  --amber-bg: #FEF5E4;
  --purple: #7552BF;
  --purple-bg: #F2ECFC;

  /* Radii & Spacing */
  --radius-control: 8px;
  --radius-code: 10px;
  --radius-card: 14px;
  --radius-sheet: 20px;
  --radius-pill: 9999px;
  --space-gutter: 16px;
  --space-card-gap: 12px;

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
    --card: #13161C;
    --inset: #1C2029;
    --code-well: #0F1217;
    --segmented-track: #0F1217;
    --segmented-active: #242935;
    --card-border: rgba(255, 255, 255, 0.08);
    --hairline: rgba(255, 255, 255, 0.05);

    --ink-primary: #F2F4F8;
    --ink-secondary: #949BA6;
    --ink-muted: #636B78;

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
  --card: #0A0A0A;
  --inset: #121212;
  --code-well: #080808;
  --segmented-track: #0C0C0C;
  --segmented-active: #1E1E1E;
  --card-border: rgba(255, 255, 255, 0.12);
  --hairline: rgba(255, 255, 255, 0.09);
}

.tabular {
  font-variant-numeric: tabular-nums;
}
```

### 9.2 Jetpack Compose Tokens (Android / Compose Multiplatform)

```kotlin
// Light (Pure Crisp Paper)
val LightCanvas = Color(0xFFFFFFFF)
val LightCard = Color(0xFFFFFFFF)
val LightInset = Color(0xFFECEFF4)
val LightCodeWell = Color(0xFFF0F2F6)
val LightCardBorder = Color(0x140F172A)   // 8%
val LightHairline = Color(0x0D0F172A)     // 5%
val LightInkPrimary = Color(0xFF0F172A)
val LightInkSecondary = Color(0xFF475569)
val LightInkMuted = Color(0xFF8896A8)
val PrimaryLight = Color(0xFF2574E8)
val PrimaryContainerLight = Color(0xFFE6F0FD)

// Dark (Linear Obsidian 4-Tier)
val DarkCanvas = Color(0xFF0B0D11)
val DarkCard = Color(0xFF13161C)
val DarkInset = Color(0xFF1C2029)
val DarkCodeWell = Color(0xFF0F1217)
val DarkCardBorder = Color(0x14FFFFFF)    // 8%
val DarkHairline = Color(0x0DFFFFFF)      // 5%
val DarkInkPrimary = Color(0xFFF2F4F8)
val DarkInkSecondary = Color(0xFF949BA6)
val DarkInkMuted = Color(0xFF636B78)
val PrimaryDark = Color(0xFF58A6FF)
val PrimaryContainerDark = Color(0xFF1A2F4B)

// Shapes
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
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
- [ ] Wire Light (`#FFFFFF`), Dark Obsidian (`#0B0D11`), and optional AMOLED (`#000000`) palettes with `surfaceTint = Transparent`.
- [ ] Expose root accessibility toggles: `themeContrast` (`STANDARD`/`MEDIUM`/`HIGH`), `reducedMotion`, `hapticFeedbackEnabled`, `pureBlackDarkMode`.
- [ ] Apply `tnum` on all dynamic numbers, counters, timestamps, and line numbers.
- [ ] Use `4dp` spacing rhythm, `8 / 10 / 14 / 20 / full` radii, and `48×48` minimum touch targets.
- [ ] Pre-allocate spring/tween motion specs and respect `reducedMotion`.
- [ ] Implement semantic haptic wrapper (`confirm`, `reject`, `toggleOn`, `toggleOff`, `segmentTick`, `gestureActivate`).
- [ ] Audit Back navigation for every overlay, transient mode, and full-screen reading view.
- [ ] Ship offline-first cached states with quiet inline status pills instead of blank error walls.
