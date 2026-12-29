package com.lithub.android.feature.repo

import com.lithub.android.core.model.BlameRange
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoCodeBlameHelperTest {
    @Test
    fun buildVisibleBlameGroups_clampsToTruncatedLineCountAndDropsOverflowRanges() {
        val ranges =
            listOf(
                sampleRange(start = 1, end = 500, sha = "aaa1111", age = 10),
                sampleRange(start = 501, end = 2500, sha = "bbb2222", age = 6),
                sampleRange(start = 2501, end = 3000, sha = "ccc3333", age = 2),
            )

        val visible = buildVisibleBlameGroups(ranges = ranges, visibleLineCount = 2000)

        assertEquals(2, visible.size)
        assertEquals(0..499, visible[0].lineIndices)
        assertEquals("aaa1111", visible[0].range.commitSha)
        assertEquals(500..1999, visible[1].lineIndices)
        assertEquals("bbb2222", visible[1].range.commitSha)
    }

    @Test
    fun buildVisibleBlameGroups_returnsEmptyForZeroVisibleLinesOrEmptyRanges() {
        val ranges = listOf(sampleRange(start = 1, end = 10, sha = "aaa1111", age = 8))

        assertTrue(buildVisibleBlameGroups(ranges = ranges, visibleLineCount = 0).isEmpty())
        assertTrue(buildVisibleBlameGroups(ranges = emptyList(), visibleLineCount = 10).isEmpty())
    }

    @Test
    fun resolveBlameRecencyTier_mapsQuantilesAcrossAllBounds() {
        assertEquals(BlameRecencyTier.VERY_RECENT, resolveBlameRecencyTier(10))
        assertEquals(BlameRecencyTier.VERY_RECENT, resolveBlameRecencyTier(8))
        assertEquals(BlameRecencyTier.RECENT, resolveBlameRecencyTier(7))
        assertEquals(BlameRecencyTier.RECENT, resolveBlameRecencyTier(5))
        assertEquals(BlameRecencyTier.MODERATE, resolveBlameRecencyTier(4))
        assertEquals(BlameRecencyTier.MODERATE, resolveBlameRecencyTier(3))
        assertEquals(BlameRecencyTier.OLDER, resolveBlameRecencyTier(2))
        assertEquals(BlameRecencyTier.OLDER, resolveBlameRecencyTier(1))
        assertEquals(BlameRecencyTier.OLDER, resolveBlameRecencyTier(0))
        assertEquals(BlameRecencyTier.VERY_RECENT, resolveBlameRecencyTier(99))
    }

    @Test
    fun resolveBlameListItemIndex_accountsForPrecedingCommitHeadersAndLineOffsets() {
        val groups =
            buildVisibleBlameGroups(
                ranges =
                    listOf(
                        sampleRange(start = 1, end = 3, sha = "aaa1111", age = 10),
                        sampleRange(start = 4, end = 5, sha = "bbb2222", age = 6),
                        sampleRange(start = 6, end = 10, sha = "ccc3333", age = 2),
                    ),
                visibleLineCount = 10,
            )

        // Group 0: header=0, lines 0..2 -> items 1, 2, 3
        assertEquals(1, resolveBlameListItemIndex(groups, targetLineIndex = 0))
        assertEquals(3, resolveBlameListItemIndex(groups, targetLineIndex = 2))
        // Group 1: header=4, lines 3..4 -> items 5, 6
        assertEquals(5, resolveBlameListItemIndex(groups, targetLineIndex = 3))
        assertEquals(6, resolveBlameListItemIndex(groups, targetLineIndex = 4))
        // Group 2: header=7, lines 5..9 -> items 8..12
        assertEquals(8, resolveBlameListItemIndex(groups, targetLineIndex = 5))
        assertEquals(12, resolveBlameListItemIndex(groups, targetLineIndex = 9))
    }

    @Test
    fun resolveBlameListItemIndex_returnsNullForOutOfBoundsEmptyOrGap() {
        val groups =
            listOf(
                VisibleBlameGroup(sampleRange(start = 1, end = 2, sha = "aaa1111", age = 9), lineIndices = 0..1),
                VisibleBlameGroup(sampleRange(start = 5, end = 6, sha = "bbb2222", age = 4), lineIndices = 4..5),
            )

        assertNull(resolveBlameListItemIndex(emptyList(), targetLineIndex = 0))
        assertNull(resolveBlameListItemIndex(groups, targetLineIndex = -1))
        assertNull(resolveBlameListItemIndex(groups, targetLineIndex = 2))
        assertNull(resolveBlameListItemIndex(groups, targetLineIndex = 10))
        assertEquals(4, resolveBlameListItemIndex(groups, targetLineIndex = 4))
    }

    @Test
    fun resolveCodeBackAction_prioritizesImmersiveThenPriorBlameThenNavigateUp() {
        assertEquals(
            CodeBackAction.EXIT_IMMERSIVE,
            resolveCodeBackAction(explicitImmersiveActive = true, blameEnabled = true, hasPriorBlameRefs = true),
        )
        assertEquals(
            CodeBackAction.EXIT_IMMERSIVE,
            resolveCodeBackAction(explicitImmersiveActive = true, blameEnabled = false, hasPriorBlameRefs = false),
        )
        assertEquals(
            CodeBackAction.STEP_BACK_BLAME,
            resolveCodeBackAction(explicitImmersiveActive = false, blameEnabled = true, hasPriorBlameRefs = true),
        )
        assertEquals(
            CodeBackAction.NAVIGATE_UP,
            resolveCodeBackAction(explicitImmersiveActive = false, blameEnabled = true, hasPriorBlameRefs = false),
        )
        assertEquals(
            CodeBackAction.NAVIGATE_UP,
            resolveCodeBackAction(explicitImmersiveActive = false, blameEnabled = false, hasPriorBlameRefs = true),
        )
        assertEquals(
            CodeBackAction.NAVIGATE_UP,
            resolveCodeBackAction(explicitImmersiveActive = false, blameEnabled = false, hasPriorBlameRefs = false),
        )
    }

    @Test
    fun resolveActiveCodeLines_blocksBaseFallbackForPriorRevisionsWithNullOverrideLines() {
        val baseLines = listOf("val current = 1")
        val historicalLines = persistentListOf("val older = 0")

        assertEquals(baseLines, resolveActiveCodeLines(baseLines, BlameUiState(isEnabled = false)))
        assertEquals(
            baseLines,
            resolveActiveCodeLines(
                baseLines,
                BlameUiState(isEnabled = true, priorRefStack = persistentListOf(), overrideLines = null),
            ),
        )
        assertEquals(
            historicalLines,
            resolveActiveCodeLines(
                baseLines,
                BlameUiState(
                    isEnabled = true,
                    priorRefStack = persistentListOf("main"),
                    overrideLines = historicalLines,
                ),
            ),
        )
        assertTrue(
            resolveActiveCodeLines(
                baseLines,
                BlameUiState(isEnabled = true, priorRefStack = persistentListOf("main"), overrideLines = null),
            ).isEmpty(),
        )
    }

    private fun sampleRange(
        start: Int,
        end: Int,
        sha: String,
        age: Int,
    ): BlameRange =
        BlameRange(
            startingLine = start,
            endingLine = end,
            age = age,
            commitSha = sha,
            abbreviatedSha = sha.take(7),
            messageHeadline = "Commit $sha",
            committedDate = "2026-12-26T10:00:00Z",
            authorName = "xihale",
            parentCommitSha = "parent-$sha",
        )
}
