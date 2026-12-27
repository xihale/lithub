package com.lithub.android.profile

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccountConfirmationCopyTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun chineseContext(): Context {
        val config =
            Configuration(context.resources.configuration).apply {
                setLocale(Locale.SIMPLIFIED_CHINESE)
            }
        return context.createConfigurationContext(config)
    }

    @Test
    fun accountRemoval_lastAccount_explainsCompleteSignOut() {
        val copy =
            accountRemovalConfirmationContent(
                context = context,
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
                context = context,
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
                context = context,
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
                context = context,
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
                context = context,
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
                context = context,
                activeAccountLogin = null,
                totalAccountCount = 1,
            )

        assertEquals("Sign out?", copy.title)
        assertEquals("Sign out", copy.confirmLabel)
        assertTrue(copy.message.contains("sign you out", ignoreCase = true))
    }

    @Test
    fun accountConfirmation_chineseLocale_resolvesChineseResources() {
        val zh = chineseContext()
        val removeCopy =
            accountRemovalConfirmationContent(
                context = zh,
                login = "octocat",
                isActive = true,
                totalAccountCount = 2,
            )
        val signOutCopy =
            signOutConfirmationContent(
                context = zh,
                activeAccountLogin = "octocat",
                totalAccountCount = 1,
            )

        assertTrue(removeCopy.title.contains("移除") && removeCopy.title.contains("@octocat"))
        assertEquals("移除", removeCopy.confirmLabel)
        assertTrue(signOutCopy.title.contains("退出登录") && signOutCopy.title.contains("@octocat"))
        assertEquals("退出登录", signOutCopy.confirmLabel)
    }
}
