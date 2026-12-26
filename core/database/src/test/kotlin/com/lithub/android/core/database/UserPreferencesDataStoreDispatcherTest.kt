package com.lithub.android.core.database

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import com.lithub.android.core.model.GitHubUser
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.coroutines.CoroutineContext

class UserPreferencesDataStoreDispatcherTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private class ThreadRecordingKeyProvider(
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey(),
    ) : TokenKeyProvider {
        val recordedThreads: MutableList<String> = Collections.synchronizedList(mutableListOf())

        override fun getExistingKey(): SecretKey {
            recordedThreads += Thread.currentThread().name
            return key
        }

        override fun getOrCreateKey(): SecretKey {
            recordedThreads += Thread.currentThread().name
            return key
        }

        override fun deleteKey() {
            recordedThreads += Thread.currentThread().name
        }

        fun clearRecorded() {
            recordedThreads.clear()
        }
    }

    private class CountingDispatcher(
        private val delegate: CoroutineDispatcher,
    ) : CoroutineDispatcher() {
        val dispatchCount = AtomicInteger(0)

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            dispatchCount.incrementAndGet()
            delegate.dispatch(context, block)
        }
    }

    private fun newSingleThreadDispatcher(threadName: String) =
        Executors
            .newSingleThreadExecutor { runnable ->
                Thread(runnable, threadName).apply { isDaemon = true }
            }.asCoroutineDispatcher()

    private fun assertCryptoRanOnlyOnIoThread(
        operationName: String,
        recordedThreads: List<String>,
        callerThreadName: String,
        ioThreadName: String,
    ) {
        assertTrue(
            "$operationName must invoke TokenCrypto at least once, but recorded no calls",
            recordedThreads.isNotEmpty(),
        )
        assertTrue(
            "$operationName invoked TokenCrypto on caller thread ($callerThreadName): $recordedThreads",
            recordedThreads.none { it.startsWith(callerThreadName) },
        )
        assertTrue(
            "$operationName invoked TokenCrypto off expected IO thread ($ioThreadName): $recordedThreads",
            recordedThreads.all { it.startsWith(ioThreadName) },
        )
    }

    @Test
    fun `all crypto-touching operations execute TokenCrypto on injected IO dispatcher and never on caller thread`() {
        val callerThreadName = "test-caller-main"
        val ioThreadName = "test-crypto-io"
        val callerDispatcher = newSingleThreadDispatcher(callerThreadName)
        val ioDispatcher = newSingleThreadDispatcher(ioThreadName)
        val dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        try {
            val dataStore =
                PreferenceDataStoreFactory.create(
                    scope = dataStoreScope,
                    produceFile = { File(tempFolder.root, "dispatcher_isolation.preferences_pb") },
                )
            val keyProvider = ThreadRecordingKeyProvider()
            val crypto = TokenCrypto(keyProvider)

            fun newStore(): UserPreferencesDataStore =
                UserPreferencesDataStore(
                    dataStore = dataStore,
                    tokenCrypto = crypto,
                    ioDispatcher = ioDispatcher,
                )

            runBlocking(callerDispatcher) {
                assertTrue(
                    "Expected caller thread prefix $callerThreadName, got ${Thread.currentThread().name}",
                    Thread.currentThread().name.startsWith(callerThreadName),
                )

                // 1. setAccessToken
                val store = newStore()
                keyProvider.clearRecorded()
                store.setAccessToken("ghp_initial_token")
                assertCryptoRanOnlyOnIoThread(
                    "setAccessToken",
                    keyProvider.recordedThreads.toList(),
                    callerThreadName,
                    ioThreadName,
                )

                // 2. setCachedUser (encrypts multi-account registry)
                keyProvider.clearRecorded()
                store.setCachedUser(
                    GitHubUser(
                        login = "octocat",
                        name = "Octocat",
                        avatarUrl = "https://example/octocat.png",
                    ),
                )
                assertCryptoRanOnlyOnIoThread(
                    "setCachedUser",
                    keyProvider.recordedThreads.toList(),
                    callerThreadName,
                    ioThreadName,
                )

                // 3. getAccessToken (cold start on fresh store)
                val coldStoreForGet = newStore()
                keyProvider.clearRecorded()
                assertEquals("ghp_initial_token", coldStoreForGet.getAccessToken())
                assertCryptoRanOnlyOnIoThread(
                    "getAccessToken",
                    keyProvider.recordedThreads.toList(),
                    callerThreadName,
                    ioThreadName,
                )

                // 4. readAccessToken (cold start on fresh store)
                val coldStoreForRead = newStore()
                keyProvider.clearRecorded()
                assertEquals(TokenReadResult.Present("ghp_initial_token"), coldStoreForRead.readAccessToken())
                assertCryptoRanOnlyOnIoThread(
                    "readAccessToken",
                    keyProvider.recordedThreads.toList(),
                    callerThreadName,
                    ioThreadName,
                )

                // 5. setPendingPkceSession
                keyProvider.clearRecorded()
                val pkceSession =
                    PendingPkceSession(
                        clientId = "client_123",
                        codeVerifier = "verifier_secret_value",
                        state = "state_abc",
                        redirectUri = "lithub://callback",
                        createdAtEpochMs = 1_700_000_000_000L,
                    )
                store.setPendingPkceSession(pkceSession)
                assertCryptoRanOnlyOnIoThread(
                    "setPendingPkceSession",
                    keyProvider.recordedThreads.toList(),
                    callerThreadName,
                    ioThreadName,
                )

                // 6. getPendingPkceSession
                keyProvider.clearRecorded()
                assertEquals(pkceSession, store.getPendingPkceSession())
                assertCryptoRanOnlyOnIoThread(
                    "getPendingPkceSession",
                    keyProvider.recordedThreads.toList(),
                    callerThreadName,
                    ioThreadName,
                )

                // 7. addOrUpdateAccount
                keyProvider.clearRecorded()
                store.addOrUpdateAccount(
                    StoredAccount(
                        login = "hubot",
                        displayName = "Hubot",
                        avatarUrl = null,
                        accessToken = "ghp_hubot_token",
                        authMethod = "pat",
                    ),
                )
                assertCryptoRanOnlyOnIoThread(
                    "addOrUpdateAccount",
                    keyProvider.recordedThreads.toList(),
                    callerThreadName,
                    ioThreadName,
                )

                // 8. commitSignedInAccount
                keyProvider.clearRecorded()
                store.commitSignedInAccount(
                    account =
                        StoredAccount(
                            login = "monalisa",
                            displayName = "Mona Lisa",
                            avatarUrl = "https://example/mona.png",
                            accessToken = "gho_mona_token",
                            authMethod = "oauth",
                        ),
                    user =
                        GitHubUser(
                            login = "monalisa",
                            name = "Mona Lisa",
                            avatarUrl = "https://example/mona.png",
                        ),
                )
                assertCryptoRanOnlyOnIoThread(
                    "commitSignedInAccount",
                    keyProvider.recordedThreads.toList(),
                    callerThreadName,
                    ioThreadName,
                )

                // 9. switchAccount
                keyProvider.clearRecorded()
                assertTrue(store.switchAccount("octocat"))
                assertCryptoRanOnlyOnIoThread(
                    "switchAccount",
                    keyProvider.recordedThreads.toList(),
                    callerThreadName,
                    ioThreadName,
                )

                // 10. removeAccount
                keyProvider.clearRecorded()
                val nextActive = store.removeAccount("octocat")
                assertNotNull(nextActive)
                assertCryptoRanOnlyOnIoThread(
                    "removeAccount",
                    keyProvider.recordedThreads.toList(),
                    callerThreadName,
                    ioThreadName,
                )
            }
        } finally {
            dataStoreScope.cancel()
            callerDispatcher.close()
            ioDispatcher.close()
        }
    }

    @Test
    fun `warm readAccessToken returns immediately on caller thread without switching dispatchers`() {
        val callerThreadName = "test-caller-main-warm"
        val ioThreadName = "test-crypto-io-warm"
        val callerDispatcher = newSingleThreadDispatcher(callerThreadName)
        val rawIoDispatcher = newSingleThreadDispatcher(ioThreadName)
        val countingIoDispatcher = CountingDispatcher(rawIoDispatcher)
        val dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        try {
            val dataStore =
                PreferenceDataStoreFactory.create(
                    scope = dataStoreScope,
                    produceFile = { File(tempFolder.root, "warm_fast_path.preferences_pb") },
                )
            val keyProvider = ThreadRecordingKeyProvider()
            val crypto = TokenCrypto(keyProvider)
            val store =
                UserPreferencesDataStore(
                    dataStore = dataStore,
                    tokenCrypto = crypto,
                    ioDispatcher = countingIoDispatcher,
                )

            runBlocking(callerDispatcher) {
                // Seed encrypted token directly so first readAccessToken warms both tokenLoaded and accountsLoaded.
                val encrypted = crypto.encrypt("ghp_warm_cached_token", "access_token")
                dataStore.edit { prefs ->
                    prefs[UserPreferencesDataStore.Keys.ENCRYPTED_ACCESS_TOKEN] = encrypted
                }

                // Cold read: must dispatch to IO dispatcher and decrypt.
                keyProvider.clearRecorded()
                countingIoDispatcher.dispatchCount.set(0)
                assertEquals(TokenReadResult.Present("ghp_warm_cached_token"), store.readAccessToken())
                assertTrue("Cold readAccessToken should dispatch to IO", countingIoDispatcher.dispatchCount.get() > 0)
                assertCryptoRanOnlyOnIoThread(
                    "cold readAccessToken",
                    keyProvider.recordedThreads.toList(),
                    callerThreadName,
                    ioThreadName,
                )

                // Warm read: tokenLoaded and accountsLoaded are now true; must NOT dispatch or touch crypto.
                keyProvider.clearRecorded()
                countingIoDispatcher.dispatchCount.set(0)
                val warmResult = store.readAccessToken()
                assertEquals(TokenReadResult.Present("ghp_warm_cached_token"), warmResult)
                assertEquals(
                    "Warm readAccessToken must not switch to IO dispatcher",
                    0,
                    countingIoDispatcher.dispatchCount.get(),
                )
                assertEquals(
                    "Warm readAccessToken must not invoke TokenCrypto",
                    emptyList<String>(),
                    keyProvider.recordedThreads.toList(),
                )
                assertTrue(
                    "Expected caller thread prefix $callerThreadName, got ${Thread.currentThread().name}",
                    Thread.currentThread().name.startsWith(callerThreadName),
                )
            }
        } finally {
            dataStoreScope.cancel()
            callerDispatcher.close()
            rawIoDispatcher.close()
        }
    }
}
