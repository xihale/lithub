package com.lithub.android

import androidx.navigation3.runtime.NavKey
import com.lithub.android.navigation.IssueDetailRoute
import com.lithub.android.navigation.UserProfileRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainActivityIssueTransferRouteTest {
    @Test
    fun replaceIssueRouteWithTransferredIssue_replacesMatchingEntryInPlace() {
        val original = IssueDetailRoute(owner = "xihale", repo = "lithub", number = 412)
        val transferred = IssueDetailRoute(owner = "xihale", repo = "lithub-core", number = 88)
        val other = UserProfileRoute(username = "xihale")
        val backStack = mutableListOf<NavKey>(other, original)

        val replaced =
            replaceIssueRouteWithTransferredIssue(
                backStack = backStack,
                issueRoute = original,
                transferredRoute = transferred,
            )

        assertTrue(replaced)
        assertEquals(listOf<NavKey>(other, transferred), backStack)
    }

    @Test
    fun replaceIssueRouteWithTransferredIssue_returnsFalseWhenRouteNotFound() {
        val original = IssueDetailRoute(owner = "xihale", repo = "lithub", number = 412)
        val transferred = IssueDetailRoute(owner = "xihale", repo = "lithub-core", number = 88)
        val backStack = mutableListOf<NavKey>(UserProfileRoute(username = "xihale"))

        val replaced =
            replaceIssueRouteWithTransferredIssue(
                backStack = backStack,
                issueRoute = original,
                transferredRoute = transferred,
            )

        assertFalse(replaced)
        assertEquals(1, backStack.size)
    }
}
