package com.lithub.android.feature.repo

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeWordWrapDefault
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.RepoComparison
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.lithub.android.core.designsystem.R as DesignSystemR

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CommitCompareWrapToggleTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun commitDiffHunkBlock_respectsExplicitWrapLinesOverride() {
        var wrapLines by mutableStateOf(false)
        val longLine = "val veryLongIdentifierName = \"${"segment_".repeat(16)}\""
        val hunk =
            DiffHunk(
                header = "@@ -1,1 +1,1 @@",
                lines =
                    listOf(
                        DiffLine(
                            oldLineNumber = null,
                            newLineNumber = 1,
                            content = longLine,
                            type = DiffLineType.ADD,
                        ),
                    ),
            )

        composeRule.setContent {
            LitHubTheme(codeWordWrapDefault = false) {
                Box(modifier = Modifier.width(240.dp)) {
                    CommitDiffHunkBlock(
                        hunk = hunk,
                        inferredLanguage = "kotlin",
                        isDark = false,
                        codeTheme = CodeTheme.VITESSE,
                        wrapLines = wrapLines,
                    )
                }
            }
        }

        val unwrappedHeight = composeRule.onNodeWithText(longLine).getUnclippedBoundsInRoot().let { it.bottom - it.top }

        wrapLines = true
        composeRule.waitForIdle()

        val wrappedHeight = composeRule.onNodeWithText(longLine).getUnclippedBoundsInRoot().let { it.bottom - it.top }
        assertTrue(
            "Expected wrapped line height ($wrappedHeight) > unwrapped height ($unwrappedHeight)",
            wrappedHeight > unwrappedHeight,
        )
    }

    @Test
    fun repoCompareScreen_showsWrapToggleOnFilesTabAndTogglesWithoutMutatingGlobalDefault() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val wrapCd = context.getString(DesignSystemR.string.designsystem_line_wrap_enable_cd)
        val unwrapCd = context.getString(DesignSystemR.string.designsystem_line_wrap_disable_cd)
        var selectedTab by mutableIntStateOf(0)
        var observedGlobalDefault = true
        val comparison = sampleRepoComparison()

        composeRule.setContent {
            LitHubTheme(codeWordWrapDefault = false) {
                observedGlobalDefault = LocalCodeWordWrapDefault.current
                RepoCompareScreen(
                    owner = "xihale",
                    repoName = "lithub",
                    defaultBranch = "main",
                    state = sampleCompareSheetState(selectedTab = selectedTab, comparison = comparison),
                    onSelectBase = {},
                    onSelectHead = {},
                    onSwapRefs = {},
                    onSelectTab = { selectedTab = it },
                    onSelectCommit = {},
                    onCreatePullRequest = { _, _ -> },
                    onOpenInBrowser = {},
                    onRefresh = {},
                    onRetry = {},
                    onUserClick = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription(wrapCd).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(unwrapCd).assertDoesNotExist()

        selectedTab = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(wrapCd).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(wrapCd).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(unwrapCd).assertIsDisplayed()
        assertFalse(observedGlobalDefault)

        composeRule.onNodeWithContentDescription(unwrapCd).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(wrapCd).assertIsDisplayed()
        assertFalse(observedGlobalDefault)
    }
}

private fun sampleRepoComparison(): RepoComparison {
    val diffFile =
        DiffFile(
            path = "src/Main.kt",
            fileName = "Main.kt",
            status = "modified",
            additions = 1,
            deletions = 0,
            hunks =
                listOf(
                    DiffHunk(
                        header = "@@ -1,1 +1,1 @@",
                        lines =
                            listOf(
                                DiffLine(
                                    type = DiffLineType.ADD,
                                    content = "val sample = \"${"long_".repeat(20)}\"",
                                    oldLineNumber = null,
                                    newLineNumber = 1,
                                ),
                            ),
                    ),
                ),
        )
    return RepoComparison(
        baseRef = "main",
        headRef = "feature/test",
        status = "ahead",
        aheadBy = 1,
        behindBy = 0,
        totalCommits = 1,
        commits = emptyList(),
        files = listOf(diffFile),
    )
}

private fun sampleCompareSheetState(
    selectedTab: Int,
    comparison: RepoComparison,
): RepoCompareSheetState =
    RepoCompareSheetState(
        baseRef = "main",
        headRef = "feature/test",
        selectedTab = selectedTab,
        comparison = comparison,
        branches = persistentListOf(),
        tags = persistentListOf(),
    )
