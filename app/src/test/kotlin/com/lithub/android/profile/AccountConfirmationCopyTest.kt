package com.lithub.android.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountConfirmationCopyTest {
    @Test
    fun accountRemoval_lastAccount_explainsCompleteSignOut() {
        val copy =
            accountRemovalConfirmationContent(
                login = "octocat",
                isActive = true,
                totalAccountCount = 1,
            )

        assertEquals("Sign out of @octocat?", copy.title)
        assertEquals("Sign out", copy.confirmLabel)
        assertTrue(copy.message.contains("@octocat"))
        assertTrue(copy.message.contains("sign you out", ignoreCase = true))
    }

    @Test
    fun accountRemoval_activeWithMultipleAccounts_explainsAccountSwitch() {
        val copy =
            accountRemovalConfirmationContent(
                login = "octocat",
                isActive = true,
                totalAccountCount = 2,
            )

        assertEquals("Remove @octocat?", copy.title)
        assertEquals("Remove", copy.confirmLabel)
        assertTrue(copy.message.contains("@octocat"))
        assertTrue(copy.message.contains("switch to another signed-in account", ignoreCase = true))
    }

    @Test
    fun accountRemoval_inactiveWithMultipleAccounts_explainsActiveSessionStaysSignedIn() {
        val copy =
            accountRemovalConfirmationContent(
                login = "hubot",
                isActive = false,
                totalAccountCount = 2,
            )

        assertEquals("Remove @hubot?", copy.title)
        assertEquals("Remove", copy.confirmLabel)
        assertTrue(copy.message.contains("@hubot"))
        assertTrue(copy.message.contains("remain signed in", ignoreCase = true))
    }

    @Test
    fun signOut_singleAccount_namesHandleAndExplainsCompleteSignOut() {
        val copy =
            signOutConfirmationContent(
                activeAccountLogin = "octocat",
                totalAccountCount = 1,
            )

        assertEquals("Sign out of @octocat?", copy.title)
        assertEquals("Sign out", copy.confirmLabel)
        assertTrue(copy.message.contains("@octocat"))
        assertTrue(copy.message.contains("sign you out", ignoreCase = true))
    }

    @Test
    fun signOut_multipleAccounts_explainsAccountSwitch() {
        val copy =
            signOutConfirmationContent(
                activeAccountLogin = "octocat",
                totalAccountCount = 3,
            )

        assertEquals("Sign out of @octocat?", copy.title)
        assertEquals("Sign out", copy.confirmLabel)
        assertTrue(copy.message.contains("@octocat"))
        assertTrue(copy.message.contains("switch to another signed-in account", ignoreCase = true))
    }

    @Test
    fun signOut_nullLogin_fallsBackGracefully() {
        val copy =
            signOutConfirmationContent(
                activeAccountLogin = null,
                totalAccountCount = 1,
            )

        assertEquals("Sign out?", copy.title)
        assertEquals("Sign out", copy.confirmLabel)
        assertTrue(copy.message.contains("sign you out", ignoreCase = true))
    }
}
