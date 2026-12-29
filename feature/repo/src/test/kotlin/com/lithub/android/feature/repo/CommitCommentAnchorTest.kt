package com.lithub.android.feature.repo

import com.lithub.android.core.model.CommitCommentItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommitCommentAnchorTest {
    private val sampleComments =
        listOf(
            CommitCommentItem(id = 101L, authorLogin = "alice", body = "First comment"),
            CommitCommentItem(id = 202L, authorLogin = "bob", body = "Second comment"),
            CommitCommentItem(id = 303L, authorLogin = "carol", body = "Third comment"),
        )

    @Test
    fun findTargetCommitCommentIndex_returnsMatchingIndex() {
        assertEquals(0, findTargetCommitCommentIndex(sampleComments, 101L))
        assertEquals(1, findTargetCommitCommentIndex(sampleComments, 202L))
        assertEquals(2, findTargetCommitCommentIndex(sampleComments, 303L))
    }

    @Test
    fun findTargetCommitCommentIndex_returnsNullForMissingZeroNegativeNullOrEmptyList() {
        assertNull(findTargetCommitCommentIndex(sampleComments, 999L))
        assertNull(findTargetCommitCommentIndex(sampleComments, 0L))
        assertNull(findTargetCommitCommentIndex(sampleComments, -101L))
        assertNull(findTargetCommitCommentIndex(sampleComments, null))
        assertNull(findTargetCommitCommentIndex(emptyList(), 101L))
    }
}
