package com.lithub.android.feature.today

import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayZenFocusTest {

    private fun samplePr(
        id: String,
        number: Int,
        isReviewRequested: Boolean = false,
        isViewerAuthor: Boolean = false,
    ) = PullRequestDetail(
        id = id,
        repoFullName = "octocat/hello-world",
        number = number,
        title = "PR #$number",
        body = "",
        authorLogin = if (isViewerAuthor) "me" else "alice",
        state = PrState.OPEN,
        sourceBranch = "feat/$number",
        targetBranch = "main",
        createdAtRelative = "1h ago",
        additions = 10,
        deletions = 2,
        changedFilesCount = 1,
        checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
        isReviewRequested = isReviewRequested,
        isViewerAuthor = isViewerAuthor,
    )

    @Test
    fun partitionFocusPullRequests_prioritizesReviewRequestedThenAuthored() {
        val other1 = samplePr("1", 1)
        val authored = samplePr("2", 2, isViewerAuthor = true)
        val review = samplePr("3", 3, isReviewRequested = true)
        val both = samplePr("4", 4, isReviewRequested = true, isViewerAuthor = true)
        val other2 = samplePr("5", 5)

        val (focus, other) = partitionFocusPullRequests(listOf(other1, authored, review, both, other2))

        assertEquals(listOf("3", "4", "2"), focus.map { it.id })
        assertEquals(listOf("1", "5"), other.map { it.id })
    }

    @Test
    fun partitionFocusPullRequests_whenNoFocusItems_returnsEmptyFocusAndAllOther() {
        val other1 = samplePr("1", 1)
        val other2 = samplePr("2", 2)

        val (focus, other) = partitionFocusPullRequests(listOf(other1, other2))

        assertTrue(focus.isEmpty())
        assertEquals(listOf("1", "2"), other.map { it.id })
    }
}
