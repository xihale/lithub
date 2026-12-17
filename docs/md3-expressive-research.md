# Material 3 Expressive (M3E) Research & Design-to-Compose Reference for LitHub

> **Target Audience:** UI Designer (Google Stitch mockups) & Android Engineer (Jetpack Compose Material 3 `1.4+` / `1.5+`)
> **Goal:** Translate Material 3 Expressive into a crisp, high-craft native GitHub client without sacrificing developer density or legibility.

---

## 1. Core MD3 Expressive Principles

Material 3 Expressive evolves baseline M3 from utilitarian minimalism toward **emotion-driven, high-feedback interfaces** while preserving strict accessibility and hierarchy:

1. **Shape as a Visual Signal & Shape Morphing:**
   - Expands beyond uniform `12.dp` cards to an 8-step corner scale + `MaterialShapes` (35 `RoundedPolygon` primitives such as `Cookie9Sided`, `Clover4Leaf`, `SoftBurst`, `Sunny`).
   - **Shape Morphing:** Interactive elements morph smoothly between geometric states (e.g., pill ↔ rounded-square on toggle/selection, or organic morphing in `LoadingIndicator`) to connect user intent directly to UI response.
2. **Vibrant Tonal Color Roles & Dynamic Color:**
   - Retains Material You **Dynamic Color** (wallpaper/brand seed) while increasing contrast and saturation on container text roles (`onPrimaryContainer`, `onSecondaryContainer`, `onTertiaryContainer`).
   - Uses **Surface Container** tonal layering (`surfaceContainerLowest` → `surfaceContainerHighest`) instead of drop shadows to separate hierarchy.
3. **Expressive Typography & Emphasized Hierarchy:**
   - Adds **Emphasized** type tokens (`displayLargeEmphasized`, `headlineMediumEmphasized`, `bodyLargeEmphasized`, etc.) with tighter tracking (`-0.25.sp` adjustments) and bolder weight contrast.
   - Pairs heavy/expressive display & headline headers with clean, high-legibility `bodyMedium`/`labelMedium` metadata and monospace code blocks.
4. **Spring-Based Physics (`MotionScheme.expressive()`):**
   - Replaces static duration/easing curves with physics-driven springs divided into:
     - **Spatial Specs (`defaultSpatialSpec`):** Underdamped springs with subtle overshoot for bounds, position, and size changes (e.g., expanding FAB menus, tab pills, card expansion).
     - **Effects Specs (`defaultEffectsSpec`):** Critically damped springs for alpha/color transitions (no overshoot on opacity or tint).
   - *LitHub rule:* Use `MotionScheme.expressive()` for navigation, triage actions, and state morphs; keep diff/code scrolling crisp and unencumbered.

---

## 2. Jetpack Compose M3E Components & LitHub Mapping

> **Dependency:** `androidx.compose.material3:material3:1.5.0` (or `1.4+`; annotate experimental APIs with `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`).

| Component / API | Compose Symbol(s) | LitHub Application |
| :--- | :--- | :--- |
| **Theme Wrapper** | `MaterialExpressiveTheme(colorScheme, shapes, typography, motionScheme = MotionScheme.expressive())` | Root app theme; enables expressive shapes, emphasized type, and spring motion globally. |
| **Floating Toolbar** | `HorizontalFloatingToolbar`, `VerticalFloatingToolbar` | Contextual action bar on Issue/PR detail & Diff viewer (Comment, Approve, Merge, Share) floating above content without a heavy full-width bottom bar. |
| **Button Group** | `ButtonGroup` | Connected segmented actions: Repo header (`Star` / `Watch` / `Fork`), Feed filters (`All` / `PRs` / `Issues`), or Diff mode (`Unified` / `Split`). |
| **Split Button** | `SplitButtonLayout`, `SplitButtonDefaults.LeadingButton`, `TrailingButton` | Primary + dropdown workflows: PR `Merge` (with Squash / Rebase / Merge commit menu) or Issue `Close` (Completed / Not planned). |
| **Loading Indicator** | `LoadingIndicator`, `ContainedLoadingIndicator` | Shape-morphing organic spinner for initial repo/feed loads and pull-to-refresh headers (`ContainedLoadingIndicator` on elevated surfaces). |
| **Wavy Progress** | `LinearWavyProgressIndicator`, `CircularWavyProgressIndicator` | Determinate/indeterminate CI/GitHub Actions workflow progress, repo clone/archive downloads, and sync status. |
| **Short Nav Bar** | `ShortNavigationBar` | Compact bottom navigation for top-level destinations (Home, Inbox, Explore, Profile) maximizing vertical space for code/feeds. |
| **Navigation Rail** | `NavigationRail` | Adaptive tablet/foldable left rail paired with `HorizontalFloatingToolbar` or `VerticalFloatingToolbar`. |
| **Search Bar** | `SearchBar` | Global GitHub search (Repos, Code, Issues, Users) with pill (`full`) container and expressive expand transition. |
| **FAB Menu** | `FloatingActionButtonMenu` | Multi-action creation anchor on Home/Repo screens (`New Issue`, `New Gist`, `Quick Search`) unfolding via container transform. |
| **Expressive Shapes** | `MaterialShapes.*` + `.toShape()` / `Morph` | Playful contributor avatars, empty-state illustrations, and achievement/badge containers (`Cookie9Sided`, `Clover4Leaf`). |

---

## 3. Concrete Visual Tokens & Stitch Mockup Guidance

### A. Color Palette Strategy (Dynamic Color + GitHub Dev Aesthetic)
- **Primary Strategy:** Support Android **Dynamic Color** (`dynamicLightColorScheme` / `dynamicDarkColorScheme`) as default, with a curated **LitHub Brand Seed** fallback (deep GitHub indigo-slate `#3B5BDB` / `#5C7CFA` primary, cool teal `#0CA678` secondary, warm amber/coral `#F76707` tertiary for notifications/review requests).
- **Dark Mode First-Class Support:** Developers live in dark mode. Avoid pure `#000000` for main reading surfaces; use M3 `surface` (`#0D1117`-inspired deep charcoal-slate) with `surfaceContainerLow` (`#161B22`) and `surfaceContainerHigh` (`#21262D`) for cards and code blocks.
- **Light Mode:** Clean off-white `surface` (`#F8FAFC`) with crisp `surfaceContainerLowest` (`#FFFFFF`) cards and `surfaceContainer` (`#EEF2F6`) code/metadata chips.
- **Semantic GitHub Status Tokens (Custom `CompositionLocal` alongside M3 `ColorScheme`):**
  - **Open / Success / CI Pass:** Emerald (`#1A7F37` light / `#3FB950` dark)
  - **Merged:** Purple (`#8250DF` light / `#A371F7` dark)
  - **Closed / Error / CI Fail:** Crimson (`#CF222E` light / `#F85149` dark)
  - **Draft / Neutral:** Muted slate (`outline` / `onSurfaceVariant`)
  - **Diff Additions / Deletions:** Subtle tinted backgrounds (`12%` alpha green/red) on `surfaceContainerLowest` so syntax highlighting remains readable.

### B. Corner Radii & Expanded Shape Scale
Use shape contrast to separate **chrome/actions** (rounder, expressive) from **dense developer content** (crisper, structured):

| Token | Value | Stitch / Compose Usage |
| :--- | :--- | :--- |
| `extraSmall` | `4.dp` | Inline code spans, diff line-number badges, compact status tags |
| `small` | `8.dp` | Filter/label chips, code block containers, small action pills |
| `medium` | `12.dp` | Compact list items, nested comment cards, repo stat tiles |
| `large` | `16.dp` | Standard feed/issue/PR cards, bottom sheets |
| `largeIncreased` *(M3E)* | `20.dp` | Featured repo cards, highlighted PR summary cards, `NavigationRail` containers |
| `extraLarge` *(M3E)* | `28.dp` | Modal sheets, `SearchBar` expanded view, `FloatingActionButtonMenu` container |
| `extraLargeIncreased` *(M3E)* | `32.dp` | Hero onboarding/empty-state containers |
| `extraExtraLarge` *(M3E)* | `48.dp` | Large expressive promo/profile banners |
| `full` *(M3E)* | `CircleShape` (100%) | `HorizontalFloatingToolbar`, `SplitButton`, `ButtonGroup` outer caps, avatars, unread dots |

### C. Typography Hierarchy
- **Display & Screen Headers:** `headlineMediumEmphasized` / `headlineSmallEmphasized` (tight `-0.25.sp` tracking, bold weight) for screen titles (`Inbox`, Repo Name) and empty states.
- **Section & Card Titles:** `titleMedium` (`16.sp`, Medium/SemiBold) for PR/Issue titles and feed items—never truncate before 2 lines on detail headers.
- **Body & Comments:** `bodyMedium` (`14.sp`) / `bodyLarge` (`16.sp`) for Markdown issue bodies and review comments with generous line height (`20.sp`–`24.sp`).
- **Developer Metadata & Code:** `labelMedium` / `labelSmall` for timestamps, branch names, and `#1234` issue numbers; **Monospace** (`JetBrains Mono` or system `FontFamily.Monospace`, `12.sp`–`13.sp`) for diffs, file paths, and commit SHAs.

### D. Surface Container Elevation & Navigation Chrome
- **Zero-Shadow Hierarchy:** Rely on tonal steps rather than elevation shadows:
  - Screen Canvas: `surface`
  - Feed / Issue / PR Cards: `surfaceContainerLow` (or `surfaceContainer` for pinned/unread items)
  - Nested Code Blocks / Quote Blocks: `surfaceContainerHighest`
  - Floating Chrome (`HorizontalFloatingToolbar`, `FABMenu`): `surfaceContainerHigh` + subtle `1.dp` `outlineVariant` border (`20%` alpha) in dark mode for crisp edge definition.
- **Navigation Chrome:**
  - **Top-Level Screens:** `ShortNavigationBar` at bottom (`4` destinations max: `Home`, `Inbox`, `Explore`, `Profile`) with pill indicator (`secondaryContainer`) and clean `TopAppBar` (collapsing `LargeTopAppBar` or compact `TopAppBar` with `SearchBar` trigger).
  - **Detail Screens (Repo, Issue/PR, Diff):** Hide `ShortNavigationBar`; use a contextual `HorizontalFloatingToolbar` at the bottom-center (with `SplitButton` or `ButtonGroup` inside) to keep primary triage/review actions thumb-reachable while maximizing code reading height.

---

## 4. Compose Quick-Start & Stitch Translation Checklist

### Minimal Compose Theme Setup
```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LitHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> LitHubDarkColorScheme
        else -> LitHubLightColorScheme
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = Shapes(
            extraSmall = ShapeDefaults.ExtraSmall,                   // 4.dp
            small = ShapeDefaults.Small,                             // 8.dp
            medium = ShapeDefaults.Medium,                           // 12.dp
            large = ShapeDefaults.Large,                             // 16.dp
            largeIncreased = ShapeDefaults.LargeIncreased,           // 20.dp (M3E)
            extraLarge = ShapeDefaults.ExtraLarge,                   // 28.dp
            extraLargeIncreased = ShapeDefaults.ExtraLargeIncreased, // 32.dp (M3E)
            extraExtraLarge = ShapeDefaults.ExtraExtraLarge          // 48.dp (M3E)
        ),
        content = content
    )
}
```

### Stitch Mockup Checklist
1. **Spacing & Density:** Use a `4.dp` baseline grid (`16.dp` horizontal screen margins, `12.dp` gap between cards, `8.dp` internal chip/badge spacing) to balance expressive breathing room with developer information density.
2. **Touch Targets:** Keep all interactive icons inside `HorizontalFloatingToolbar`, `ButtonGroup`, and `SplitButton` at minimum `48.dp × 48.dp` hit targets even when visual icons are `20.dp`–`24.dp`.
3. **Adaptive Breakpoints:** Design mobile portrait (`390dp–412dp`) with `ShortNavigationBar` + `FloatingActionButtonMenu`; note `NavigationRail` + `VerticalFloatingToolbar` for tablet/foldable (`>= 600dp` width).
4. **Loading & Progress States:** Use `ContainedLoadingIndicator` for pull-to-refresh / screen-level async loads and `LinearWavyProgressIndicator` for GitHub Actions CI checks or diff/archive downloads.

