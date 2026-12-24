package com.lithub.android.auth

import com.lithub.android.core.database.MultiAccountState
import com.lithub.android.core.database.MultiAccountStoreLogic
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.model.GitHubUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MultiAccountStoreLogicTest {
    private val accountA =
        StoredAccount(
            login = "octocat",
            displayName = "The Octocat",
            avatarUrl = "https://avatars.githubusercontent.com/u/583231",
            accessToken = "ghp_token_a",
            authMethod = "pat",
        )

    private val accountB =
        StoredAccount(
            login = "hubot",
            displayName = "Hubot",
            avatarUrl = "https://avatars.githubusercontent.com/u/480938",
            accessToken = "gho_token_b",
            authMethod = "oauth",
        )

    @Test
    fun `migrates legacy single account seamlessly when multi-account list is empty`() {
        val legacyUser =
            GitHubUser(
                login = "octocat",
                name = "The Octocat",
                avatarUrl = "https://avatars.githubusercontent.com/u/583231",
                bio = "Mascot",
                publicRepos = 8,
                followers = 1000,
            )

        val migrated =
            MultiAccountStoreLogic.migrateLegacyIfNeeded(
                state = MultiAccountState(),
                legacyToken = "ghp_legacy_token",
                legacyUser = legacyUser,
            )

        assertEquals(1, migrated.accounts.size)
        assertEquals("octocat", migrated.activeAccountLogin)
        assertEquals("ghp_legacy_token", migrated.activeAccount?.accessToken)
        assertEquals("The Octocat", migrated.activeAccount?.displayName)
    }

    @Test
    fun `migration does not overwrite existing multi-account registry`() {
        val existing =
            MultiAccountState(
                accounts = listOf(accountA, accountB),
                activeAccountLogin = accountB.login,
                activeAccountKey = accountB.accountKey,
            )
        val legacyUser =
            GitHubUser(
                login = "legacy",
                name = "Legacy",
                avatarUrl = "",
                bio = "",
                publicRepos = 0,
                followers = 0,
            )

        val result =
            MultiAccountStoreLogic.migrateLegacyIfNeeded(
                state = existing,
                legacyToken = "ghp_old",
                legacyUser = legacyUser,
            )

        assertEquals(existing, result)
    }

    @Test
    fun `addOrUpdate inserts new accounts and updates existing ones case-insensitively`() {
        val step1 = MultiAccountStoreLogic.addOrUpdate(MultiAccountState(), accountA)
        assertEquals(listOf(accountA), step1.accounts)
        assertEquals("octocat", step1.activeAccountLogin)

        val step2 = MultiAccountStoreLogic.addOrUpdate(step1, accountB)
        assertEquals(listOf(accountA, accountB), step2.accounts)
        assertEquals("hubot", step2.activeAccountLogin)

        val updatedA = accountA.copy(login = "Octocat", displayName = "Octocat Updated", accessToken = "ghp_new")
        val step3 = MultiAccountStoreLogic.addOrUpdate(step2, updatedA)
        assertEquals(2, step3.accounts.size)
        assertEquals("Octocat", step3.activeAccountLogin)
        assertEquals("Octocat Updated", step3.accounts[0].displayName)
        assertEquals("ghp_new", step3.accounts[0].accessToken)
    }

    @Test
    fun `switchAccount activates target account and ignores unknown logins`() {
        val initial =
            MultiAccountState(
                accounts = listOf(accountA, accountB),
                activeAccountLogin = accountA.login,
            )

        val (switched, target) = MultiAccountStoreLogic.switchAccount(initial, "HUBOT")
        assertEquals("hubot", switched.activeAccountLogin)
        assertEquals(accountB, target)

        val (unchanged, missing) = MultiAccountStoreLogic.switchAccount(switched, "nobody")
        assertEquals(switched, unchanged)
        assertNull(missing)
    }

    @Test
    fun `removeAccount switches to next available account or signs out when none remain`() {
        val initial =
            MultiAccountState(
                accounts = listOf(accountA, accountB),
                activeAccountLogin = accountA.login,
            )

        // Removing non-active account keeps active unchanged
        val (afterRemoveB, activeAfterRemoveB) = MultiAccountStoreLogic.removeAccount(initial, "hubot")
        assertEquals(listOf(accountA), afterRemoveB.accounts)
        assertEquals("octocat", afterRemoveB.activeAccountLogin)
        assertEquals(accountA, activeAfterRemoveB)

        // Removing active account when another exists switches to next available
        val (afterRemoveA, activeAfterRemoveA) = MultiAccountStoreLogic.removeAccount(initial, "octocat")
        assertEquals(listOf(accountB), afterRemoveA.accounts)
        assertEquals("hubot", afterRemoveA.activeAccountLogin)
        assertEquals(accountB, activeAfterRemoveA)

        // Removing the last remaining account clears active account (sign out)
        val (emptyState, activeAfterLast) = MultiAccountStoreLogic.removeAccount(afterRemoveA, "hubot")
        assertEquals(emptyList<StoredAccount>(), emptyState.accounts)
        assertNull(emptyState.activeAccountLogin)
        assertNull(activeAfterLast)
    }

    @Test
    fun `encode and decode round-trips special characters, unicode, and nullable fields`() {
        val tricky =
            StoredAccount(
                login = "user-1",
                displayName = "Alice | Dev\nLine2 ✨",
                avatarUrl = null,
                accessToken = "ghp_12345|67890=+/==",
                authMethod = "oauth",
            )
        val minimal =
            StoredAccount(
                login = "user-2",
                displayName = null,
                avatarUrl = "https://example.com/a.png?x=1&y=2",
                accessToken = "gho_abcdef",
                authMethod = "device",
            )

        val encoded = MultiAccountStoreLogic.encode(listOf(tricky, minimal))
        val decoded = MultiAccountStoreLogic.decode(encoded)

        assertEquals(listOf(tricky, minimal), decoded)
        assertEquals(emptyList<StoredAccount>(), MultiAccountStoreLogic.decode(""))
        assertEquals(emptyList<StoredAccount>(), MultiAccountStoreLogic.decode("corrupted|line"))
    }

    @Test
    fun `same login on github dot com and enterprise host coexist and switch independently`() {
        val ghesOctocat =
            StoredAccount(
                login = "octocat",
                displayName = "Enterprise Octocat",
                avatarUrl = null,
                accessToken = "ghp_ghes_token",
                authMethod = "enterprise_pat",
                host = "github.company.com",
                apiBaseUrl = "https://github.company.com/api/v3/",
                webBaseUrl = "https://github.company.com",
            )

        val state1 = MultiAccountStoreLogic.addOrUpdate(MultiAccountState(), accountA)
        val state2 = MultiAccountStoreLogic.addOrUpdate(state1, ghesOctocat)

        assertEquals(2, state2.accounts.size)
        assertEquals("github.company.com/octocat", state2.activeAccountKey)

        val (switchedToCloud, cloudTarget) =
            MultiAccountStoreLogic.switchAccount(
                state = state2,
                login = "octocat",
                host = StoredAccount.DEFAULT_HOST,
            )
        assertEquals("github.com/octocat", switchedToCloud.activeAccountKey)
        assertEquals(accountA.accessToken, cloudTarget?.accessToken)

        val (afterRemoveGhes, activeAfterRemove) =
            MultiAccountStoreLogic.removeAccount(
                state = switchedToCloud,
                login = "octocat",
                host = "github.company.com",
            )
        assertEquals(1, afterRemoveGhes.accounts.size)
        assertEquals("github.com/octocat", afterRemoveGhes.activeAccountKey)
        assertEquals(accountA.accessToken, activeAfterRemove?.accessToken)
    }
}
