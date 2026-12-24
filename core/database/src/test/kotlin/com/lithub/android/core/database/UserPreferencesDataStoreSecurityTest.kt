package com.lithub.android.core.database

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.ProviderException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class UserPreferencesDataStoreSecurityTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private class TestKeyProvider(
        private var key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey(),
        var failExisting: Boolean = false,
    ) : TokenKeyProvider {
        override fun getExistingKey(): SecretKey? {
            if (failExisting) throw ProviderException("Keystore unavailable")
            return key
        }

        override fun getOrCreateKey(): SecretKey = key

        override fun deleteKey() = Unit
    }

    @Test
    fun `getAccessToken migrates legacy plaintext token to encrypted key and purges plaintext`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore =
                PreferenceDataStoreFactory.create(
                    scope = scope,
                    produceFile = { File(tempFolder.root, "legacy_migrate.preferences_pb") },
                )
            dataStore.edit { prefs ->
                prefs[UserPreferencesDataStore.Keys.LEGACY_ACCESS_TOKEN] = "ghp_legacy_plaintext_secret"
            }

            val crypto = TokenCrypto(TestKeyProvider())
            val store = UserPreferencesDataStore(dataStore, crypto)

            val token = store.getAccessToken()
            assertEquals("ghp_legacy_plaintext_secret", token)

            val updatedPrefs = dataStore.data.first()
            assertFalse(
                "Legacy plaintext key must be removed from DataStore",
                updatedPrefs.contains(UserPreferencesDataStore.Keys.LEGACY_ACCESS_TOKEN),
            )
            val encryptedValue = updatedPrefs[UserPreferencesDataStore.Keys.ENCRYPTED_ACCESS_TOKEN]
            assertNotNull(encryptedValue)
            assertTrue(encryptedValue != "ghp_legacy_plaintext_secret")
            assertEquals("ghp_legacy_plaintext_secret", crypto.decrypt(encryptedValue!!, "access_token"))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `getAccessToken purges stray legacy plaintext key even when encrypted token already exists`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore =
                PreferenceDataStoreFactory.create(
                    scope = scope,
                    produceFile = { File(tempFolder.root, "legacy_purge.preferences_pb") },
                )
            val crypto = TokenCrypto(TestKeyProvider())
            dataStore.edit { prefs ->
                prefs[UserPreferencesDataStore.Keys.ENCRYPTED_ACCESS_TOKEN] =
                    crypto.encrypt("ghp_current_encrypted", "access_token")
                prefs[UserPreferencesDataStore.Keys.LEGACY_ACCESS_TOKEN] = "ghp_old_plaintext"
            }

            val store = UserPreferencesDataStore(dataStore, crypto)
            assertEquals("ghp_current_encrypted", store.getAccessToken())

            val updatedPrefs = dataStore.data.first()
            assertFalse(updatedPrefs.contains(UserPreferencesDataStore.Keys.LEGACY_ACCESS_TOKEN))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `accessTokenFlow emits null instead of crashing on keystore ProviderException`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore =
                PreferenceDataStoreFactory.create(
                    scope = scope,
                    produceFile = { File(tempFolder.root, "provider_err.preferences_pb") },
                )
            val keyProvider = TestKeyProvider()
            val crypto = TokenCrypto(keyProvider)
            dataStore.edit { prefs ->
                prefs[UserPreferencesDataStore.Keys.ENCRYPTED_ACCESS_TOKEN] =
                    crypto.encrypt("ghp_secret", "access_token")
            }

            keyProvider.failExisting = true
            val store = UserPreferencesDataStore(dataStore, crypto)
            assertNull(store.accessTokenFlow.first())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `getAccessToken preserves encrypted token on transient keystore ProviderException and recovers`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val dataStore =
                    PreferenceDataStoreFactory.create(
                        scope = scope,
                        produceFile = { File(tempFolder.root, "transient_recovery.preferences_pb") },
                    )
                val keyProvider = TestKeyProvider()
                val crypto = TokenCrypto(keyProvider)
                dataStore.edit { prefs ->
                    prefs[UserPreferencesDataStore.Keys.ENCRYPTED_ACCESS_TOKEN] =
                        crypto.encrypt("gho_recoverable_token", "access_token")
                }

                keyProvider.failExisting = true
                val store = UserPreferencesDataStore(dataStore, crypto)
                assertNull(store.getAccessToken())

                val prefsAfterTransient = dataStore.data.first()
                assertNotNull(
                    "Transient keystore failure must not wipe encrypted token",
                    prefsAfterTransient[UserPreferencesDataStore.Keys.ENCRYPTED_ACCESS_TOKEN],
                )

                keyProvider.failExisting = false
                assertEquals("gho_recoverable_token", store.getAccessToken())
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `clearAuthSession removes encrypted multi-account registry so expired token cannot resurrect`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore =
                PreferenceDataStoreFactory.create(
                    scope = scope,
                    produceFile = { File(tempFolder.root, "clear_accounts.preferences_pb") },
                )
            val crypto = TokenCrypto(TestKeyProvider())
            val store = UserPreferencesDataStore(dataStore, crypto)

            store.addOrUpdateAccount(
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = null,
                    accessToken = "gho_expired_token",
                    authMethod = "oauth",
                ),
            )
            assertEquals("gho_expired_token", store.getAccessToken())

            store.clearAuthSession()

            val freshStore = UserPreferencesDataStore(dataStore, crypto)
            assertNull(freshStore.getAccessToken())
            assertFalse(freshStore.getFastSessionSnapshot().hasStoredCredentials)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `setCachedUser preserves refreshToken expiry and oauthClientId across restart`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore =
                PreferenceDataStoreFactory.create(
                    scope = scope,
                    produceFile = { File(tempFolder.root, "preserve_refresh.preferences_pb") },
                )
            val crypto = TokenCrypto(TestKeyProvider())
            val store = UserPreferencesDataStore(dataStore, crypto)
            val expiresAt = 1_900_000_000_000L

            store.commitSignedInAccount(
                account =
                StoredAccount(
                    login = "octocat",
                    displayName = "Octocat",
                    avatarUrl = "https://example/old.png",
                    accessToken = "ghu_initial",
                    authMethod = "device",
                    refreshToken = "ghr_persistent_secret",
                    accessTokenExpiresAtEpochMs = expiresAt,
                    oauthClientId = "Ov23liClientId",
                ),
                user =
                com.lithub.android.core.model.GitHubUser(
                    login = "octocat",
                    name = "Octocat",
                    avatarUrl = "https://example/old.png",
                ),
            )

            // Simulate restoreSession() updating cached profile from GET /user
            store.setCachedUser(
                com.lithub.android.core.model.GitHubUser(
                    login = "octocat",
                    name = "Octocat Updated",
                    avatarUrl = "https://example/new.png",
                    bio = "Updated bio",
                    publicRepos = 42,
                    followers = 100,
                ),
            )

            val freshStore = UserPreferencesDataStore(dataStore, crypto)
            assertEquals("ghu_initial", freshStore.getAccessToken())
            val reloaded = freshStore.accounts.value.single()
            assertEquals("Octocat Updated", reloaded.displayName)
            assertEquals("https://example/new.png", reloaded.avatarUrl)
            assertEquals("device", reloaded.authMethod)
            assertEquals("ghr_persistent_secret", reloaded.refreshToken)
            assertEquals(expiresAt, reloaded.accessTokenExpiresAtEpochMs)
            assertEquals("Ov23liClientId", reloaded.oauthClientId)
        } finally {
            scope.cancel()
        }
    }
}
