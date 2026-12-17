package com.lithub.android.core.data

import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.InlineReviewComment
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.TimelineComment

object LitHubSeedData {

    val repos: List<RepoSummary> = listOf(
        RepoSummary(
            id = "repo-lithub-core",
            owner = "lithub",
            name = "core",
            description = "Calm, tactile, offline-first GitHub client built with Jetpack Compose & Material 3 Expressive.",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFF7F52FF,
            starsCount = 4812,
            forksCount = 312,
            openIssuesCount = 24,
            openPrsCount = 7,
            defaultBranch = "main",
            isStarred = true,
            isPinned = true,
            updatedAtRelative = "14m ago",
            readmePreview = """
                # lithub / core

                A calm, speed-first native Android GitHub client pairing **Things 3 light-mode craft** with **Material 3 Expressive** ergonomics.

                ## Highlights
                - Offline-first Room cache with WorkManager delta outbox
                - Tactile swipe-to-done Inbox triage
                - Expressive spring motion (`MotionScheme.expressive()`)
                - Zero-clutter mobile unified diff reviewer
            """.trimIndent(),
        ),
        RepoSummary(
            id = "repo-compose-expressive",
            owner = "lithub",
            name = "compose-expressive-kit",
            description = "Reusable Things 3 × MD3E surface, SplitButton, and HorizontalFloatingToolbar primitives.",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFF7F52FF,
            starsCount = 1920,
            forksCount = 148,
            openIssuesCount = 9,
            openPrsCount = 3,
            defaultBranch = "main",
            isStarred = true,
            isPinned = true,
            updatedAtRelative = "2h ago",
            readmePreview = "# compose-expressive-kit\n\nTactile Android Compose primitives built on Material 3 1.5 Expressive.",
        ),
        RepoSummary(
            id = "repo-diff-engine",
            owner = "lithub",
            name = "mobile-diff-engine",
            description = "High-throughput Myers diff parser & syntax tokenizer tuned for 120Hz Android LazyColumn rendering.",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFF7F52FF,
            starsCount = 864,
            forksCount = 67,
            openIssuesCount = 5,
            openPrsCount = 2,
            defaultBranch = "main",
            isStarred = false,
            isPinned = true,
            updatedAtRelative = "5h ago",
            readmePreview = "# mobile-diff-engine\n\nZero-allocation hunk parser for smooth 120Hz mobile code review.",
        ),
        RepoSummary(
            id = "repo-sync-outbox",
            owner = "lithub",
            name = "offline-outbox",
            description = "Optimistic mutation queue and conflict resolver backed by Room and WorkManager.",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFF7F52FF,
            starsCount = 540,
            forksCount = 41,
            openIssuesCount = 3,
            openPrsCount = 1,
            defaultBranch = "main",
            isStarred = false,
            isPinned = true,
            updatedAtRelative = "1d ago",
            readmePreview = "# offline-outbox\n\nReliable queued comments, reviews, and triage actions when offline.",
        ),
    )

    val pullRequests: List<PullRequestDetail> = listOf(
        PullRequestDetail(
            id = "pr-418",
            repoFullName = "lithub/core",
            number = 418,
            title = "Adopt MD3E HorizontalFloatingToolbar for mobile diff review",
            body = "Replaces the legacy bottom bar on diff & PR detail screens with a calm 52dp pill HorizontalFloatingToolbar that clears gesture insets and keeps file-stepping thumb-reachable.",
            authorLogin = "maya",
            state = PrState.OPEN,
            sourceBranch = "feat/md3e-floating-toolbar",
            targetBranch = "main",
            createdAtRelative = "38m ago",
            additions = 148,
            deletions = 42,
            changedFilesCount = 5,
            checks = PrCheckSummary(
                passed = 6,
                total = 7,
                status = CheckStatus.RUNNING,
                activeWorkflowName = "Android CI / screenshotVerify",
            ),
            labels = listOf("design-system", "md3-expressive"),
            isReviewRequested = true,
            comments = listOf(
                TimelineComment(
                    id = "c-1",
                    authorLogin = "alex",
                    authorRole = "Maintainer",
                    body = "The spring settling on `MotionScheme.expressive()` feels noticeably calmer now. One small thing: let's ensure the `SplitButton` chevron maintains a full `48dp` hit target.",
                    codeSnippet = "SplitButtonLayout(\n    leadingButton = { ApproveButton(onClick = onApprove) },\n    trailingButton = { ChevronButton(modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) }\n)",
                    createdAtRelative = "22m ago",
                    reactions = mapOf("👍" to 3, "🎉" to 1),
                ),
                TimelineComment(
                    id = "c-2",
                    authorLogin = "maya",
                    authorRole = "Author",
                    body = "Updated! Added `48.dp` minimum touch targets on both the chevron and reaction pills, and verified edge-to-edge gesture inset clearance.",
                    createdAtRelative = "11m ago",
                    reactions = mapOf("🚀" to 2),
                ),
            ),
        ),
        PullRequestDetail(
            id = "pr-412",
            repoFullName = "lithub/core",
            number = 412,
            title = "Add Room-backed offline outbox for queued PR comments",
            body = "Persists comment drafts and optimistic timeline entries locally before dispatching via WorkManager.",
            authorLogin = "devon",
            state = PrState.OPEN,
            sourceBranch = "feat/offline-outbox",
            targetBranch = "main",
            createdAtRelative = "3h ago",
            additions = 312,
            deletions = 28,
            changedFilesCount = 8,
            checks = PrCheckSummary(
                passed = 7,
                total = 7,
                status = CheckStatus.PASSING,
                activeWorkflowName = "All checks passed",
            ),
            labels = listOf("offline-first", "room"),
            isReviewRequested = false,
            comments = listOf(
                TimelineComment(
                    id = "c-3",
                    authorLogin = "sam",
                    authorRole = "Reviewer",
                    body = "Tested in airplane mode — optimistic comment appears immediately with the quiet pending badge and syncs once reconnected.",
                    createdAtRelative = "1h ago",
                    reactions = mapOf("👍" to 4),
                ),
            ),
        ),
        PullRequestDetail(
            id = "pr-94",
            repoFullName = "lithub/mobile-diff-engine",
            number = 94,
            title = "Optimize hunk line indexing for 120Hz fling scrolling",
            body = "Eliminates per-frame list allocations when switching between Unified and Split diff views.",
            authorLogin = "priya",
            state = PrState.MERGED,
            sourceBranch = "perf/hunk-indexing",
            targetBranch = "main",
            createdAtRelative = "Yesterday",
            additions = 89,
            deletions = 104,
            changedFilesCount = 3,
            checks = PrCheckSummary(
                passed = 5,
                total = 5,
                status = CheckStatus.PASSING,
            ),
            labels = listOf("performance"),
        ),
    )

    val notifications: List<NotificationItem> = listOf(
        NotificationItem(
            id = "notif-1",
            repoFullName = "lithub/core",
            title = "Adopt MD3E HorizontalFloatingToolbar for mobile diff review",
            subjectType = "PullRequest",
            subjectNumber = 418,
            reason = NotificationReason.REVIEW_REQUESTED,
            authorLogin = "maya",
            updatedAtRelative = "11m",
            isUnread = true,
            isSaved = false,
            groupSection = "TODAY",
        ),
        NotificationItem(
            id = "notif-2",
            repoFullName = "lithub/core",
            title = "Mentioned you in #412: Offline outbox retry backoff policy",
            subjectType = "PullRequest",
            subjectNumber = 412,
            reason = NotificationReason.MENTION,
            authorLogin = "devon",
            updatedAtRelative = "42m",
            isUnread = true,
            isSaved = true,
            groupSection = "TODAY",
        ),
        NotificationItem(
            id = "notif-3",
            repoFullName = "lithub/compose-expressive-kit",
            title = "Align Things 3 hairline divider alpha to rgba(15, 23, 42, 0.07)",
            subjectType = "Issue",
            subjectNumber = 67,
            reason = NotificationReason.ASSIGN,
            authorLogin = "alex",
            updatedAtRelative = "2h",
            isUnread = true,
            isSaved = false,
            groupSection = "TODAY",
        ),
        NotificationItem(
            id = "notif-4",
            repoFullName = "lithub/mobile-diff-engine",
            title = "Optimize hunk line indexing for 120Hz fling scrolling",
            subjectType = "PullRequest",
            subjectNumber = 94,
            reason = NotificationReason.STATE_CHANGE,
            authorLogin = "priya",
            updatedAtRelative = "Yesterday",
            isUnread = false,
            isSaved = false,
            groupSection = "EARLIER",
        ),
        NotificationItem(
            id = "notif-5",
            repoFullName = "lithub/offline-outbox",
            title = "Android CI / unitTest succeeded on main",
            subjectType = "CheckSuite",
            subjectNumber = null,
            reason = NotificationReason.CI_ACTIVITY,
            authorLogin = "github-actions",
            updatedAtRelative = "Yesterday",
            isUnread = false,
            isSaved = false,
            groupSection = "EARLIER",
        ),
    )

    val diffFiles: List<DiffFile> = listOf(
        DiffFile(
            path = "core/designsystem/src/main/kotlin/com/lithub/FloatingToolbar.kt",
            fileName = "FloatingToolbar.kt",
            status = "modified",
            additions = 24,
            deletions = 8,
            isViewed = false,
            hunks = listOf(
                DiffHunk(
                    header = "@@ -18,12 +18,22 @@ fun DiffReviewDock(",
                    lines = listOf(
                        DiffLine(18, 18, "    onPrevFile: () -> Unit,", DiffLineType.CONTEXT),
                        DiffLine(19, 19, "    onNextFile: () -> Unit,", DiffLineType.CONTEXT),
                        DiffLine(20, null, "    containerColor: Color = MaterialTheme.colorScheme.surface,", DiffLineType.DELETE),
                        DiffLine(21, null, "    shadowElevation: Dp = 8.dp,", DiffLineType.DELETE),
                        DiffLine(null, 20, "    containerColor: Color = LitHubTheme.extendedColors.cardSurface,", DiffLineType.ADD),
                        DiffLine(null, 21, "    shadowElevation: Dp = 2.dp,", DiffLineType.ADD),
                        DiffLine(null, 22, "    hairlineColor: Color = LitHubTheme.extendedColors.hairline,", DiffLineType.ADD),
                        DiffLine(22, 23, ") {", DiffLineType.CONTEXT),
                        DiffLine(null, 24, "    LitHubFloatingDock(", DiffLineType.ADD),
                        DiffLine(null, 25, "        modifier = Modifier.navigationBarsPadding(),", DiffLineType.ADD),
                        DiffLine(null, 26, "    ) {", DiffLineType.ADD),
                        DiffLine(23, 27, "        IconButton(onClick = onPrevFile) {", DiffLineType.CONTEXT),
                    ),
                    inlineComments = listOf(
                        InlineReviewComment(
                            id = "ic-1",
                            lineNumber = 25,
                            authorLogin = "alex",
                            body = "Love keeping `navigationBarsPadding()` right inside the dock so every detail screen clears gesture insets consistently.",
                            createdAtRelative = "18m ago",
                        ),
                    ),
                ),
            ),
        ),
        DiffFile(
            path = "feature/pr/src/main/kotlin/com/lithub/DiffReviewScreen.kt",
            fileName = "DiffReviewScreen.kt",
            status = "modified",
            additions = 56,
            deletions = 19,
            isViewed = true,
            hunks = listOf(
                DiffHunk(
                    header = "@@ -42,8 +42,14 @@ fun DiffReviewScreen(",
                    lines = listOf(
                        DiffLine(42, 42, "    val currentFile = state.files[state.selectedIndex]", DiffLineType.CONTEXT),
                        DiffLine(43, null, "    var wrapLines by remember { mutableStateOf(true) }", DiffLineType.DELETE),
                        DiffLine(null, 43, "    var wrapLines by rememberSaveable { mutableStateOf(false) }", DiffLineType.ADD),
                        DiffLine(null, 44, "    val horizontalScroll = rememberScrollState()", DiffLineType.ADD),
                        DiffLine(44, 45, "    DiffFileHeader(file = currentFile)", DiffLineType.CONTEXT),
                    ),
                ),
            ),
        ),
        DiffFile(
            path = "core/designsystem/src/main/kotlin/com/lithub/theme/Theme.kt",
            fileName = "Theme.kt",
            status = "modified",
            additions = 12,
            deletions = 4,
            isViewed = true,
            hunks = listOf(
                DiffHunk(
                    header = "@@ -10,6 +10,10 @@ fun LitHubTheme(",
                    lines = listOf(
                        DiffLine(10, 10, "    MaterialExpressiveTheme(", DiffLineType.CONTEXT),
                        DiffLine(null, 11, "        motionScheme = MotionScheme.expressive(),", DiffLineType.ADD),
                        DiffLine(11, 12, "        colorScheme = colorScheme,", DiffLineType.CONTEXT),
                    ),
                ),
            ),
        ),
    )

    val sampleCodeFile = CodeFile(
        repoFullName = "lithub/core",
        path = "core/designsystem/src/main/kotlin/com/lithub/FloatingToolbar.kt",
        branch = "main",
        language = "Kotlin",
        highlightedLine = 25,
        lines = listOf(
            "package com.lithub.android.core.designsystem.component",
            "",
            "import androidx.compose.foundation.BorderStroke",
            "import androidx.compose.foundation.layout.navigationBarsPadding",
            "import androidx.compose.foundation.layout.padding",
            "import androidx.compose.foundation.shape.CircleShape",
            "import androidx.compose.material3.Surface",
            "import androidx.compose.runtime.Composable",
            "import androidx.compose.ui.Modifier",
            "import androidx.compose.ui.unit.dp",
            "import com.lithub.android.core.designsystem.theme.LitHubTheme",
            "",
            "/**",
            " * Calm Things 3 × MD3 Expressive floating action dock.",
            " */",
            "@Composable",
            "fun DiffReviewDock(",
            "    onPrevFile: () -> Unit,",
            "    onNextFile: () -> Unit,",
            "    containerColor: Color = LitHubTheme.extendedColors.cardSurface,",
            "    shadowElevation: Dp = 2.dp,",
            "    hairlineColor: Color = LitHubTheme.extendedColors.hairline,",
            ") {",
            "    LitHubFloatingDock(",
            "        modifier = Modifier.navigationBarsPadding(),",
            "    ) {",
            "        IconButton(onClick = onPrevFile) { /* Prev */ }",
            "        IconButton(onClick = onNextFile) { /* Next */ }",
            "    }",
            "}",
        ),
    )

    val codeSearchMatches: List<CodeSearchMatch> = listOf(
        CodeSearchMatch(
            id = "match-1",
            repoFullName = "lithub/core",
            filePath = "core/designsystem/.../FloatingToolbar.kt",
            lineNumber = 25,
            matchedLine = "        modifier = Modifier.navigationBarsPadding(),",
            matchToken = "navigationBarsPadding",
            language = "Kotlin",
        ),
        CodeSearchMatch(
            id = "match-2",
            repoFullName = "lithub/core",
            filePath = "core/designsystem/.../Theme.kt",
            lineNumber = 18,
            matchedLine = "        motionScheme = MotionScheme.expressive(),",
            matchToken = "MotionScheme.expressive",
            language = "Kotlin",
        ),
        CodeSearchMatch(
            id = "match-3",
            repoFullName = "lithub/mobile-diff-engine",
            filePath = "engine/src/main/kotlin/MyersDiffParser.kt",
            lineNumber = 64,
            matchedLine = "    fun parseUnifiedHunks(patch: String): List<DiffHunk> =",
            matchToken = "parseUnifiedHunks",
            language = "Kotlin",
        ),
    )

    val activityEvents: List<ActivityEvent> = listOf(
        ActivityEvent(
            id = "act-1",
            actorLogin = "maya",
            actionSummary = "pushed 2 commits to feat/md3e-floating-toolbar",
            repoFullName = "lithub/core",
            targetRef = "#418",
            timestampRelative = "14m ago",
        ),
        ActivityEvent(
            id = "act-2",
            actorLogin = "alex",
            actionSummary = "reviewed and commented on FloatingToolbar.kt",
            repoFullName = "lithub/core",
            targetRef = "#418",
            timestampRelative = "22m ago",
        ),
        ActivityEvent(
            id = "act-3",
            actorLogin = "priya",
            actionSummary = "merged PR #94 into main",
            repoFullName = "lithub/mobile-diff-engine",
            targetRef = "#94",
            timestampRelative = "Yesterday",
        ),
    )
}
