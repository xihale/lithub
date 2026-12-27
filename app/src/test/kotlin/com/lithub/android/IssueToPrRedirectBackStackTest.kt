package com.lithub.android

import androidx.navigation3.runtime.NavKey
import com.lithub.android.navigation.IssueDetailRoute
import com.lithub.android.navigation.LitHubRoute
import com.lithub.android.navigation.TabsHostKey
import com.lithub.android.navigation.UserProfileRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueToPrRedirectBackStackTest {
    @Test
    fun replaceIssueRouteWithPrDetail_replacesTopEntryInPlace_andBackExitsToPreviousRoute() {
        val repoRoute = LitHubRoute.Repo(owner = "xihale", name = "lithub")
        val issueRoute = IssueDetailRoute(owner = "xihale", repo = "lithub", number = 123)
        val prRoute = LitHubRoute.PrDetail(repoFullName = "xihale/lithub", number = 123)
        val backStack = mutableListOf<NavKey>(TabsHostKey, repoRoute, issueRoute)

        val replaced = replaceIssueRouteWithPrDetail(backStack, issueRoute, prRoute)

        assertTrue(replaced)
        assertEquals(listOf<NavKey>(TabsHostKey, repoRoute, prRoute), backStack)

        // Simulating Back pop should return directly to the previous route without revisiting IssueDetailRoute.
        backStack.removeAt(backStack.lastIndex)
        assertEquals(listOf<NavKey>(TabsHostKey, repoRoute), backStack)
    }

    @Test
    fun replaceIssueRouteWithPrDetail_preservesTargetCommentId() {
        val issueRoute =
            IssueDetailRoute(
                owner = "xihale",
                repo = "lithub",
                number = 123,
                targetCommentId = 987654321L,
            )
        val prRoute =
            LitHubRoute.PrDetail(
                repoFullName = "xihale/lithub",
                number = 123,
                targetCommentId = 987654321L,
            )
        val backStack = mutableListOf<NavKey>(TabsHostKey, issueRoute)

        val replaced = replaceIssueRouteWithPrDetail(backStack, issueRoute, prRoute)

        assertTrue(replaced)
        val top = backStack.last() as LitHubRoute.PrDetail
        assertEquals("xihale/lithub", top.repoFullName)
        assertEquals(123, top.number)
        assertEquals(987654321L, top.targetCommentId)
    }

    @Test
    fun replaceIssueRouteWithPrDetail_replacesNonTopMatchingEntryInPlace() {
        val issueRoute = IssueDetailRoute(owner = "xihale", repo = "lithub", number = 123)
        val userRoute = UserProfileRoute(username = "octocat")
        val prRoute = LitHubRoute.PrDetail(repoFullName = "xihale/lithub", number = 123)
        val backStack = mutableListOf<NavKey>(TabsHostKey, issueRoute, userRoute)

        val replaced = replaceIssueRouteWithPrDetail(backStack, issueRoute, prRoute)

        assertTrue(replaced)
        assertEquals(listOf<NavKey>(TabsHostKey, prRoute, userRoute), backStack)
    }

    @Test
    fun replaceIssueRouteWithPrDetail_ignoresStaleRedirectWhenIssueRouteWasAlreadyPopped() {
        val repoRoute = LitHubRoute.Repo(owner = "xihale", name = "lithub")
        val poppedIssueRoute = IssueDetailRoute(owner = "xihale", repo = "lithub", number = 123)
        val prRoute = LitHubRoute.PrDetail(repoFullName = "xihale/lithub", number = 123)
        val backStack = mutableListOf<NavKey>(TabsHostKey, repoRoute)

        val replaced = replaceIssueRouteWithPrDetail(backStack, poppedIssueRoute, prRoute)

        assertFalse(replaced)
        assertEquals(listOf<NavKey>(TabsHostKey, repoRoute), backStack)
    }
}
