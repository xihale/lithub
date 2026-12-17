# LitHub — Native GitHub Android Client Research & UX Blueprint

## 1. Product Positioning & Competitive Landscape

### Official GitHub Android App: Strengths & Pain Points
- **Strengths:** Reliable 2FA/passkey approvals, native push integration for security alerts, and quick sign-offs on trivial PRs (typos, docs).
- **Navigation & Context Disorientation:** Jumping from a notification into a PR file diff, then to an issue, and back to the root repository frequently loses stack context.
- **Notification & Triage Friction:** Users report stale push alerts (already read on desktop), persistent Android system notifications after in-app triage, and slow multi-item batch triage compared to desktop web macros (`is:done`, `is:saved`).
- **Code & Diff Readability:** Portrait screens force awkward horizontal scrolling or indentation-breaking line wraps; large PRs suffer from flat file-list fatigue and no easy "viewed" progress tracking; inline markdown/code commenting on a soft keyboard is high-friction.
- **Offline Fragility:** Poor or absent connectivity frequently triggers blank views or infinite spinners instead of serving cached threads and notifications.

### Third-Party & Open-Source Benchmarks
| Client | Stack | Key UX Lessons for LitHub |
| :--- | :--- | :--- |
| **FastHub / FastHub-libre** | Native Android | Power-user benchmark: deep PR review, inline line comments, multi-account switching, dense but fast bottom-sheet workflows. |
| **OpenHub** | Native Android | GMS-independent, fast startup, concise Material layout, strong theming/accent customization. |
| **OctoDroid** | Native Android | Lightweight network activity feed and issue monitoring without heavy chrome. |
| **GitTouch** | Flutter | Clean universal dashboard and trending discovery, though non-native feel on Android. |

### LitHub Positioning
**LitHub** is a **speed-first, offline-resilient, Material 3 Expressive native GitHub client** for Android. Rather than trying to replicate a desktop IDE, LitHub optimizes for **rapid mobile triage, legible code/diff inspection, and effortless context switching** with zero blank-screen offline states.

---

## 2. Recommended Information Architecture (IA)

### Top-Level Destinations (Adaptive `NavigationBar` / `NavigationRail`)
1. **Home** — Personalized activity feed, quick-resume recent repos/PRs, and pinned repositories.
2. **Inbox** — Unified GitHub notifications with single-tap/swipe triage and offline-queued actions.
3. **Explore** — Trending repositories & developers (daily/weekly/monthly), language filters, and Global Search entry.
4. **Profile** — Authenticated user/org switcher, contribution summary, owned/starred repositories, and app/theme settings.

### Core Detail & Modal Destinations (Nav 3 `NavKey` Back Stack)
- `RepoOverview(owner, name)` — Hero metadata, branch/tag selector, README, and section entry points.
- `CodeBrowser(owner, name, ref, path)` — Breadcrumb tree + syntax-highlighted file viewer.
- `IssuePrList(owner, name, type)` — Filterable list of Issues or Pull Requests.
- `IssuePrDetail(owner, name, number)` — Conversation timeline, labels/assignees, CI checks, and review state.
- `DiffReview(owner, name, prNumber)` — PR changed-files sheet, hunk-by-hunk diff viewer, and inline comment composer.
- `GlobalSearch(initialQuery)` — Scoped search across Repositories, Code, Issues/PRs, and Users.

*Adaptive Tablet/Foldable Rule:* On expanded windows, Nav 3 `SceneStrategy` pairs `Inbox` + `IssuePrDetail` and `IssuePrList` + `IssuePrDetail` into side-by-side list-detail panes.

### Key User Flows
1. **30-Second Notification Triage:**
   - Open `Inbox` -> instant cached render -> filter via Connected Button Group (`Unread` / `Participating`) -> swipe left (`Done`) or right (`Save`) -> tap item to open `IssuePrDetail` -> auto-dismiss corresponding Android system notification -> back returns cleanly to `Inbox` with optimistic state preserved.
2. **Mobile PR Sign-Off & Diff Inspection:**
   - `Inbox` or `Home` Quick Resume -> `IssuePrDetail` (check CI status pill + summary) -> tap `Files Changed` -> `DiffReview` -> toggle `Wrap Lines` or horizontal scroll per file -> tap line number for quick inline comment -> check off `Viewed` -> tap `Approve` in Floating Toolbar Split Button.
3. **Deep-Link & Context Recovery:**
   - External URL or notification deep link (`github.com/owner/repo/pull/42`) synthesizes a clean Nav 3 back stack (`[Home, RepoOverview(owner, repo), IssuePrDetail(owner, repo, 42)]`) so pressing Back or tapping the repo breadcrumb chip never strands the user.

### Mobile Anti-Patterns to Avoid
- **No Blank Offline States:** Never replace cached lists/threads with full-screen error placeholders when offline; show stale-cache timestamp banner + queued-action indicator.
- **No Flat 50-File Diff Lists:** Always group changed files in a collapsible directory tree sheet with `Viewed` progress count.
- **No Modal-Over-Modal Composer Traps:** Keep the Markdown comment/review sheet non-blocking or draft-persisted in Room so switching back to read the diff never loses typed feedback.

---

## 3. Prioritized Stitch UI Screens (Top 6)

Design these 6 screens first in Google Stitch using **Material 3 Expressive (MD3E)** tokens, spring `MotionScheme`, and expressive shape containers:

### 1. Inbox / Notification Triage
- **Purpose:** Solve the #1 mobile complaint—slow, laggy notification triage.
- **UI Components:** Top `SearchBar` + filter trigger; MD3E **Connected Button Group** (`All`, `Unread`, `Saved`, `Participating`); swipeable notification cards (left = Done, right = Save); **Floating Toolbar** (bottom-aligned) for batch `Mark Done` / `Mute` / `Filter`; MD3E **LoadingIndicator** on pull-to-refresh.
- **Data Elements:** Repo `owner/name`, thread type icon (Issue/PR/Release/CI), state color badge, reason chip (`@mention`, `review_requested`), relative timestamp, offline-cached indicator dot.
- **Micro-interactions:** Spring-physics swipe-to-archive with undo snackbar; optimistic local state update that syncs when online.

### 2. Home / Developer Feed
- **Purpose:** Immediate context pickup ("where was I?") without digging through menus.
- **UI Components:** Expressive top app bar with account avatar switcher; horizontal **Carousel** of "Quick Resume" cards (recently viewed PRs/repos); pinned-repos grid; segmented activity feed cards.
- **Data Elements:** Pinned repo stars/language dot, recent PR review status, followed user/org events (stars, releases, merged PRs).
- **Micro-interactions:** Shared-element container transform from Quick Resume card into `RepoOverview` or `IssuePrDetail`.

### 3. Repository Overview
- **Purpose:** Clean, scannable hub that eliminates deep-link disorientation.
- **UI Components:** Collapsing hero header with **Split Button** (`Star` primary + dropdown for `Watch` / `Fork` / `Pin`); branch/tag selector `FilterChip`; 2x2 expressive action tiles (`Code`, `Issues`, `Pull Requests`, `Releases`); rendered Markdown README card.
- **Data Elements:** Owner avatar, repo description, license, star/fork/watcher counts, open issue/PR counts, primary language bar.
- **Micro-interactions:** Tactile Split Button morph on star toggle; persistent top breadcrumb chip to jump back to repo root from deep screens.

### 4. Issue & PR Detail
- **Purpose:** Fast reading, CI verification, and sign-off without UI clutter.
- **UI Components:** Sticky compact header (PR `#142` + Open/Merged/Closed pill); CI/Checks summary accordion chip; conversation timeline cards with reactions row; **Floating Toolbar** with `Comment` FAB + **Split Button** (`Approve` / `Request Changes` / `Merge`).
- **Data Elements:** Author, base <- head branch pills, `+additions / -deletions` delta badge, reviewers, labels, check-run pass/fail summary.
- **Micro-interactions:** Expandable quoted-reply/code-block cards; quick-reaction emoji pill picker; bottom-sheet Markdown composer with `@mention` & snippet toolbar.

### 5. Mobile Diff & Code Review
- **Purpose:** Make portrait code review legible and trackable.
- **UI Components:** Compact top bar with `X / Y files viewed` progress pill + file-tree bottom sheet trigger; monospace hunk cards with subtle green/red gutter bars; **Floating Toolbar** with `Wrap Lines` toggle, `Prev/Next File`, and `Review` action.
- **Data Elements:** File path breadcrumb, file status (`Modified`, `Added`, `Renamed`), line numbers, syntax-highlighted diff hunks, inline comment thread markers.
- **Micro-interactions:** Toggle between soft-wrap (for prose/comments) and horizontal-scroll (preserving indentation); tap line number to open inline comment sheet; check-off "Viewed" collapses file with spring animation.

### 6. Global Search & Code Browser
- **Purpose:** Fast discovery and readable source inspection on the go.
- **UI Components:** Docked `SearchBar` with horizontal **Connected Button Group** scope chips (`Repos`, `Code`, `Issues`, `Users`) and recent-query chips; Code Browser with sticky horizontal path breadcrumbs, directory list, and monospace code viewer with line-number gutter.
- **Data Elements:** Search match snippets with highlighted terms, file size, line count, language badge, commit SHA/branch ref.
- **Micro-interactions:** Instant local history filtering; tap-to-copy line permalink or jump-to-line sheet in Code Viewer.

---

## 4. Recommended Native Android Technical Stack

- **Language & UI:** **Kotlin** + **Jetpack Compose** + **Material 3 Expressive** (`androidx.compose.material3:1.5.0+` with `MotionScheme`, `LoadingIndicator`, `FloatingToolbar`, `SplitButton`, `ButtonGroup`, and dynamic color).
- **Navigation:** **Jetpack Compose Navigation 3** (`androidx.navigation3`) using `@Serializable` `NavKey` objects, `rememberNavBackStack`, `lifecycle-viewmodel-navigation3`, and `SceneStrategy` for phone-to-tablet adaptive list-detail.
- **Networking & Auth:**
  - **GitHub GraphQL v4** (via Apollo Kotlin or Ktor) for nested `RepoOverview`, `Home` Feed, and `IssuePrDetail` queries (minimizes round trips and overfetching on mobile networks).
  - **GitHub REST v3** (via Ktor + `kotlinx.serialization`) for unified diffs (`application/vnd.github.v3.diff`), notifications triage (`PATCH /notifications/threads/{id}`), and raw file blobs.
  - **OAuth 2.0 + PKCE** via Android Custom Tabs with multi-account token storage in EncryptedSharedPreferences / DataStore.
- **Offline Cache & Sync:**
  - **Room** database + **WorkManager** implementing stale-while-revalidate caching for `Inbox`, `IssuePrDetail` timelines, and recently opened READMEs/files.
  - Offline mutation outbox (star, mark notification done, draft comment) that replays automatically when connectivity returns.

### API & Offline Strategy by Screen
| Screen | Primary API | Offline Behavior |
| :--- | :--- | :--- |
| **Inbox** | REST v3 (`/notifications`) | Cached list + optimistic swipe queue |
| **Home Feed** | GraphQL v4 (viewer, pinned, events) | Cached Quick Resume + pinned repos |
| **Repo Overview** | GraphQL v4 + REST README | Cached metadata + rendered README |
| **Issue / PR Detail** | GraphQL v4 (timeline, checks) | Cached thread + draft comment persistence |
| **Diff Review** | REST v3 (`.diff` / files) | Per-PR diff cache + local `Viewed` state |
| **Global Search** | GraphQL v4 / REST Search | Recent queries + local history filter |
