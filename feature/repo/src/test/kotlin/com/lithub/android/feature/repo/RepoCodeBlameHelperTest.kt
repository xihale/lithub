package com.lithub.android.feature.repo

import com.lithub.android.core.model.BlameRange
import org.junit.Assert.assertEquals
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
