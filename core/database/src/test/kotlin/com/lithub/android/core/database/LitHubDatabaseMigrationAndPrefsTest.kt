package com.lithub.android.core.database

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lithub.android.core.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.lang.reflect.Proxy
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class LitHubDatabaseMigrationAndPrefsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private class TestKeyProvider : TokenKeyProvider {
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

        override fun getExistingKey(): SecretKey = key

        override fun getOrCreateKey(): SecretKey = key

        override fun deleteKey() = Unit
    }

    @Test
    fun `MIGRATION_3_4 creates search_history table and unique query scope index`() {
        assertEquals(3, LitHubDatabase.MIGRATION_3_4.startVersion)
        assertEquals(4, LitHubDatabase.MIGRATION_3_4.endVersion)

        val executedSql = mutableListOf<String>()
        val fakeDb =
            Proxy.newProxyInstance(
                SupportSQLiteDatabase::class.java.classLoader,
                arrayOf(SupportSQLiteDatabase::class.java),
            ) { _, method, args ->
                if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                    executedSql.add(args[0] as String)
                }
                null
            } as SupportSQLiteDatabase

        LitHubDatabase.MIGRATION_3_4.migrate(fakeDb)

        assertEquals(2, executedSql.size)
        val createTableSql = executedSql[0]
        assertTrue(createTableSql.contains("CREATE TABLE IF NOT EXISTS `search_history`"))
        assertTrue(createTableSql.contains("`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL"))
        assertTrue(createTableSql.contains("`query` TEXT NOT NULL"))
        assertTrue(createTableSql.contains("`scope` TEXT NOT NULL"))
        assertTrue(createTableSql.contains("`updatedAtMs` INTEGER NOT NULL"))

        val createIndexSql = executedSql[1]
        assertEquals(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_search_history_query_scope` " +
                "ON `search_history` (`query`, `scope`)",
            createIndexSql,
        )
    }

    @Test
    fun `UserPreferencesDataStore background sync defaults and setters persist and clamp values`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val dataStore =
                    PreferenceDataStoreFactory.create(
                        scope = scope,
                        produceFile = { File(tempFolder.root, "sync_prefs.preferences_pb") },
                    )
                val store = UserPreferencesDataStore(dataStore, TokenCrypto(TestKeyProvider()))

                // Defaults
                assertEquals(ThemeMode.SYSTEM, store.themeMode.first())
                assertTrue(store.getBackgroundSyncEnabled())
                assertEquals(30, store.getBackgroundSyncIntervalMinutes())
                assertEquals(0L, store.getLastNotifiedTimestampMs())

                // Update and verify clamping
                store.setBackgroundSyncEnabled(false)
                store.setBackgroundSyncIntervalMinutes(5)
                store.setLastNotifiedTimestampMs(1_700_000_000_000L)

                assertFalse(store.backgroundSyncEnabled.first())
                assertEquals(15, store.backgroundSyncIntervalMinutes.first())
                assertEquals(1_700_000_000_000L, store.lastNotifiedTimestampMs.first())

                store.setBackgroundSyncIntervalMinutes(60)
                store.setLastNotifiedTimestampMs(-42L)
                assertEquals(60, store.getBackgroundSyncIntervalMinutes())
                assertEquals(0L, store.getLastNotifiedTimestampMs())
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `UserPreferencesDataStore lastSecurityNotifiedTimestampMs defaults, persists, clamps, and stays independent`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val dataStore =
                    PreferenceDataStoreFactory.create(
                        scope = scope,
                        produceFile = { File(tempFolder.root, "security_watermark_prefs.preferences_pb") },
                    )
                val store = UserPreferencesDataStore(dataStore, TokenCrypto(TestKeyProvider()))

                assertEquals(0L, store.getLastSecurityNotifiedTimestampMs())
                assertEquals(0L, store.lastSecurityNotifiedTimestampMs.first())

                store.setLastNotifiedTimestampMs(1_700_000_000_000L)
                store.setLastSecurityNotifiedTimestampMs(1_700_000_900_000L)

                assertEquals(1_700_000_000_000L, store.getLastNotifiedTimestampMs())
                assertEquals(1_700_000_900_000L, store.getLastSecurityNotifiedTimestampMs())
                assertEquals(1_700_000_900_000L, store.lastSecurityNotifiedTimestampMs.first())

                store.setLastSecurityNotifiedTimestampMs(-42L)
                assertEquals(0L, store.getLastSecurityNotifiedTimestampMs())
                assertEquals(1_700_000_000_000L, store.getLastNotifiedTimestampMs())
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `UserPreferencesDataStore inbox notification prompt dismissal persists independently`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val dataStore =
                    PreferenceDataStoreFactory.create(
                        scope = scope,
                        produceFile = { File(tempFolder.root, "inbox_prompt_prefs.preferences_pb") },
                    )
                val store = UserPreferencesDataStore(dataStore, TokenCrypto(TestKeyProvider()))

                assertFalse(store.inboxNotificationPromptDismissed.first())
                assertTrue(store.getBackgroundSyncEnabled())
                assertFalse(store.biometricLockEnabled.first())

                store.setInboxNotificationPromptDismissed(true)

                assertTrue(store.inboxNotificationPromptDismissed.first())
                assertTrue(store.getBackgroundSyncEnabled())
                assertFalse(store.biometricLockEnabled.first())
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `MIGRATION_4_5 creates saved_replies and offline_pending_actions tables and index`() {
        assertEquals(4, LitHubDatabase.MIGRATION_4_5.startVersion)
        assertEquals(5, LitHubDatabase.MIGRATION_4_5.endVersion)

        val executedSql = mutableListOf<String>()
        val fakeDb =
            Proxy.newProxyInstance(
                SupportSQLiteDatabase::class.java.classLoader,
                arrayOf(SupportSQLiteDatabase::class.java),
            ) { _, method, args ->
                if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                    executedSql.add(args[0] as String)
                }
                null
            } as SupportSQLiteDatabase

        LitHubDatabase.MIGRATION_4_5.migrate(fakeDb)

        assertEquals(3, executedSql.size)
        val savedRepliesSql = executedSql[0]
        assertTrue(savedRepliesSql.contains("CREATE TABLE IF NOT EXISTS `saved_replies`"))
        assertTrue(savedRepliesSql.contains("`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL"))
        assertTrue(savedRepliesSql.contains("`title` TEXT NOT NULL"))
        assertTrue(savedRepliesSql.contains("`body` TEXT NOT NULL"))
        assertTrue(savedRepliesSql.contains("`updatedAtMs` INTEGER NOT NULL"))

        val pendingActionsSql = executedSql[1]
        assertTrue(pendingActionsSql.contains("CREATE TABLE IF NOT EXISTS `offline_pending_actions`"))
        assertTrue(pendingActionsSql.contains("`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL"))
        assertTrue(pendingActionsSql.contains("`accountLogin` TEXT NOT NULL"))
        assertTrue(pendingActionsSql.contains("`actionType` TEXT NOT NULL"))
        assertTrue(pendingActionsSql.contains("`targetKey` TEXT NOT NULL"))
        assertTrue(pendingActionsSql.contains("`payloadJson` TEXT NOT NULL"))
        assertTrue(pendingActionsSql.contains("`status` TEXT NOT NULL"))
        assertTrue(pendingActionsSql.contains("`retryCount` INTEGER NOT NULL"))
        assertTrue(pendingActionsSql.contains("`createdAtMs` INTEGER NOT NULL"))

        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_offline_pending_actions_accountLogin_status_createdAtMs` " +
                "ON `offline_pending_actions` (`accountLogin`, `status`, `createdAtMs`)",
            executedSql[2],
        )
    }

    @Test
    fun `UserPreferencesDataStore platform and widget preferences default, persist, and clamp`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val dataStore =
                    PreferenceDataStoreFactory.create(
                        scope = scope,
                        produceFile = { File(tempFolder.root, "platform_prefs.preferences_pb") },
                    )
                val store = UserPreferencesDataStore(dataStore, TokenCrypto(TestKeyProvider()))

                // Defaults
                assertFalse(store.biometricLockEnabled.first())
                assertEquals(60, store.biometricLockTimeoutSeconds.first())
                assertFalse(store.privacyScreenEnabled.first())
                assertEquals(13, store.codeFontSizeSp.first())
                assertFalse(store.codeWordWrapDefault.first())
                assertEquals("", store.appLanguageTag.first())
                assertNull(store.getWidgetRepo(42))

                // Updates & clamping
                store.setBiometricLockEnabled(true)
                store.setBiometricLockTimeoutSeconds(-5)
                store.setPrivacyScreenEnabled(true)
                store.setCodeFontSizeSp(40)
                store.setCodeWordWrapDefault(true)
                store.setAppLanguageTag("zh-CN")
                store.setWidgetRepo(42, "octocat/hello-world")

                assertTrue(store.biometricLockEnabled.first())
                assertEquals(0, store.biometricLockTimeoutSeconds.first())
                assertTrue(store.privacyScreenEnabled.first())
                assertEquals(18, store.codeFontSizeSp.first())
                assertTrue(store.codeWordWrapDefault.first())
                assertEquals("zh-CN", store.appLanguageTag.first())
                assertEquals("octocat/hello-world", store.getWidgetRepo(42))

                val updatedSnapshot = store.rootThemeSnapshot.first()
                assertEquals(18, updatedSnapshot.codeFontSizeSp)
                assertTrue(updatedSnapshot.codeWordWrapDefault)
                assertEquals(updatedSnapshot, store.getCachedRootThemeSnapshot())

                store.setCodeFontSizeSp(6)
                store.setCodeWordWrapDefault(false)
                store.setWidgetRepo(42, null)
                store.setAppLanguageTag("   ")
                assertEquals(11, store.codeFontSizeSp.first())
                assertFalse(store.codeWordWrapDefault.first())
                assertNull(store.getWidgetRepo(42))
                assertEquals("", store.appLanguageTag.first())

                val clampedSnapshot = store.rootThemeSnapshot.first()
                assertEquals(11, clampedSnapshot.codeFontSizeSp)
                assertFalse(clampedSnapshot.codeWordWrapDefault)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `MultiAccountStoreLogic round-trips GHES fields and decodes legacy 7-part records`() {
        val ghesAccount =
            StoredAccount(
                login = "octo-ent",
                displayName = "Octo Enterprise",
                avatarUrl = "https://git.corp.example/avatar.png",
                accessToken = "ghp_ent",
                authMethod = "enterprise_pat",
                host = "git.corp.example",
                apiBaseUrl = "https://git.corp.example/api/v3/",
                webBaseUrl = "https://git.corp.example/",
            )
        val encoded = MultiAccountStoreLogic.encode(listOf(ghesAccount))
        val decoded = MultiAccountStoreLogic.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals(ghesAccount, decoded.first())

        // Legacy 7-part record (without host/apiBaseUrl/webBaseUrl)
        val legacyLine = encoded.split("|").take(7).joinToString("|")
        val decodedLegacy = MultiAccountStoreLogic.decode(legacyLine)
        assertEquals(1, decodedLegacy.size)
        assertEquals("github.com", decodedLegacy.first().host)
        assertEquals("https://api.github.com/", decodedLegacy.first().apiBaseUrl)
        assertEquals("https://github.com/", decodedLegacy.first().webBaseUrl)
    }

    @Test
    fun `MultiAccountStoreLogic keys accounts by host and login without overwriting same-login GHES account`() {
        val publicOcto =
            StoredAccount(
                login = "octocat",
                displayName = "Public Octo",
                avatarUrl = null,
                accessToken = "ghp_public",
                authMethod = "token",
                host = StoredAccount.DEFAULT_HOST,
            )
        val ghesOcto =
            StoredAccount(
                login = "octocat",
                displayName = "Enterprise Octo",
                avatarUrl = null,
                accessToken = "ghp_ghes",
                authMethod = "enterprise_pat",
                host = "Git.Corp.Example",
                apiBaseUrl = "https://git.corp.example/api/v3/",
                webBaseUrl = "https://git.corp.example/",
            )

        var state = MultiAccountStoreLogic.addOrUpdate(MultiAccountState(), publicOcto)
        state = MultiAccountStoreLogic.addOrUpdate(state, ghesOcto)

        assertEquals(2, state.accounts.size)
        assertEquals("git.corp.example/octocat", state.activeAccountKey)
        assertEquals("ghp_ghes", state.activeAccount?.accessToken)

        val (switchedState, switchedAccount) =
            MultiAccountStoreLogic.switchAccount(
                state = state,
                login = "octocat",
                host = StoredAccount.DEFAULT_HOST,
            )
        assertEquals("ghp_public", switchedAccount?.accessToken)
        assertEquals("github.com/octocat", switchedState.activeAccountKey)

        val (afterRemove, nextActive) =
            MultiAccountStoreLogic.removeAccount(
                state = switchedState,
                login = "octocat",
                host = StoredAccount.DEFAULT_HOST,
            )
        assertEquals(1, afterRemove.accounts.size)
        assertEquals("git.corp.example", nextActive?.host)
        assertEquals("ghp_ghes", nextActive?.accessToken)
    }

    @Test
    fun `MIGRATION_5_6 creates download_tasks and download_chunks tables and indexes`() {
        assertEquals(5, LitHubDatabase.MIGRATION_5_6.startVersion)
        assertEquals(6, LitHubDatabase.MIGRATION_5_6.endVersion)

        val executedSql = mutableListOf<String>()
        val fakeDb =
            Proxy.newProxyInstance(
                SupportSQLiteDatabase::class.java.classLoader,
                arrayOf(SupportSQLiteDatabase::class.java),
            ) { _, method, args ->
                if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                    executedSql.add(args[0] as String)
                }
                null
            } as SupportSQLiteDatabase

        LitHubDatabase.MIGRATION_5_6.migrate(fakeDb)

        assertEquals(5, executedSql.size)
        assertTrue(executedSql[0].contains("CREATE TABLE IF NOT EXISTS `download_tasks`"))
        assertTrue(executedSql[0].contains("`partFilePath` TEXT NOT NULL"))
        assertTrue(executedSql[0].contains("`supportsRange` INTEGER NOT NULL"))
        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_download_tasks_url` ON `download_tasks` (`url`)",
            executedSql[1],
        )
        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_download_tasks_status_updatedAtMs` " +
                "ON `download_tasks` (`status`, `updatedAtMs`)",
            executedSql[2],
        )
        assertTrue(executedSql[3].contains("CREATE TABLE IF NOT EXISTS `download_chunks`"))
        assertTrue(executedSql[3].contains("ON DELETE CASCADE"))
        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_download_chunks_taskId` ON `download_chunks` (`taskId`)",
            executedSql[4],
        )
    }

    @Test
    fun `MIGRATION_6_7 adds expectedSha256 and overwriteExisting columns to download_tasks`() {
        assertEquals(6, LitHubDatabase.MIGRATION_6_7.startVersion)
        assertEquals(7, LitHubDatabase.MIGRATION_6_7.endVersion)

        val executedSql = mutableListOf<String>()
        val fakeDb =
            Proxy.newProxyInstance(
                SupportSQLiteDatabase::class.java.classLoader,
                arrayOf(SupportSQLiteDatabase::class.java),
            ) { _, method, args ->
                if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                    executedSql.add(args[0] as String)
                }
                null
            } as SupportSQLiteDatabase

        LitHubDatabase.MIGRATION_6_7.migrate(fakeDb)

        assertEquals(
            listOf(
                "ALTER TABLE `download_tasks` ADD COLUMN `expectedSha256` TEXT",
                "ALTER TABLE `download_tasks` ADD COLUMN `overwriteExisting` INTEGER NOT NULL DEFAULT 0",
            ),
            executedSql,
        )
    }

    @Test
    fun `MIGRATION_8_9 rebuilds repos and active_pull_requests with NOCASE collation and adds missing indexes`() {
        assertEquals(8, LitHubDatabase.MIGRATION_8_9.startVersion)
        assertEquals(9, LitHubDatabase.MIGRATION_8_9.endVersion)

        val executedSql = mutableListOf<String>()
        val fakeDb =
            Proxy.newProxyInstance(
                SupportSQLiteDatabase::class.java.classLoader,
                arrayOf(SupportSQLiteDatabase::class.java),
            ) { _, method, args ->
                if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                    executedSql.add(args[0] as String)
                }
                null
            } as SupportSQLiteDatabase

        LitHubDatabase.MIGRATION_8_9.migrate(fakeDb)

        assertEquals(15, executedSql.size)
        assertTrue(executedSql[0].contains("CREATE TABLE IF NOT EXISTS `repos_new`"))
        assertTrue(executedSql[0].contains("`owner` TEXT NOT NULL COLLATE NOCASE"))
        assertTrue(executedSql[0].contains("`name` TEXT NOT NULL COLLATE NOCASE"))
        assertTrue(executedSql[1].contains("INSERT INTO `repos_new`"))
        assertEquals("DROP TABLE `repos`", executedSql[2])
        assertEquals("ALTER TABLE `repos_new` RENAME TO `repos`", executedSql[3])
        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_repos_owner_name` ON `repos` (`owner`, `name`)",
            executedSql[4],
        )
        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_repos_isPinned_starsCount` ON `repos` (`isPinned`, `starsCount`)",
            executedSql[5],
        )

        assertTrue(executedSql[6].contains("CREATE TABLE IF NOT EXISTS `active_pull_requests_new`"))
        assertTrue(executedSql[6].contains("`repoFullName` TEXT NOT NULL COLLATE NOCASE"))
        assertTrue(executedSql[7].contains("INSERT INTO `active_pull_requests_new`"))
        assertEquals("DROP TABLE `active_pull_requests`", executedSql[8])
        assertEquals("ALTER TABLE `active_pull_requests_new` RENAME TO `active_pull_requests`", executedSql[9])
        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_active_pull_requests_orderIndex` " +
                "ON `active_pull_requests` (`orderIndex`)",
            executedSql[10],
        )
        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_active_pull_requests_repoFullName_number` " +
                "ON `active_pull_requests` (`repoFullName`, `number`)",
            executedSql[11],
        )

        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_search_history_updatedAtMs` ON `search_history` (`updatedAtMs`)",
            executedSql[12],
        )
        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_download_tasks_createdAtMs` ON `download_tasks` (`createdAtMs`)",
            executedSql[13],
        )
        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_download_tasks_status_createdAtMs` " +
                "ON `download_tasks` (`status`, `createdAtMs`)",
            executedSql[14],
        )
    }

    @Test
    fun `MIGRATION_9_10 adds targetKind column defaulting to REPOSITORY on activity_events`() {
        assertEquals(9, LitHubDatabase.MIGRATION_9_10.startVersion)
        assertEquals(10, LitHubDatabase.MIGRATION_9_10.endVersion)

        val executedSql = mutableListOf<String>()
        val fakeDb =
            Proxy.newProxyInstance(
                SupportSQLiteDatabase::class.java.classLoader,
                arrayOf(SupportSQLiteDatabase::class.java),
            ) { _, method, args ->
                if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                    executedSql.add(args[0] as String)
                }
                null
            } as SupportSQLiteDatabase

        LitHubDatabase.MIGRATION_9_10.migrate(fakeDb)

        assertEquals(
            listOf("ALTER TABLE `activity_events` ADD COLUMN `targetKind` TEXT NOT NULL DEFAULT 'REPOSITORY'"),
            executedSql,
        )
    }

    @Test
    fun `UserPreferencesDataStore appearance and modern platform preferences default, persist, and normalize`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val dataStore =
                    PreferenceDataStoreFactory.create(
                        scope = scope,
                        produceFile = { File(tempFolder.root, "appearance_prefs.preferences_pb") },
                    )
                val store = UserPreferencesDataStore(dataStore, TokenCrypto(TestKeyProvider()))

                // Defaults
                assertFalse(store.pureBlackDarkMode.first())
                assertFalse(store.hideStatusBar.first())
                assertEquals(UserPreferencesDataStore.SVG_ADAPTATION_AUTO, store.svgDarkModeAdaptation.first())
                assertTrue(store.hapticFeedbackEnabled.first())
                assertTrue(store.openLinksInCustomTabs.first())
                assertFalse(store.reducedMotionEnabled.first())
                assertEquals(UserPreferencesDataStore.CONTRAST_STANDARD, store.themeContrast.first())
                assertEquals(UserPreferencesDataStore.START_TAB_TODAY, store.defaultStartTab.first())

                // Updates & normalization
                store.setPureBlackDarkMode(true)
                store.setHideStatusBar(true)
                store.setSvgDarkModeAdaptation(" smart_invert ")
                store.setHapticFeedbackEnabled(false)
                store.setOpenLinksInCustomTabs(false)
                store.setReducedMotionEnabled(true)
                store.setThemeContrast("high")
                store.setDefaultStartTab("explore")

                assertTrue(store.pureBlackDarkMode.first())
                assertTrue(store.hideStatusBar.first())
                assertEquals(UserPreferencesDataStore.SVG_ADAPTATION_SMART_INVERT, store.svgDarkModeAdaptation.first())
                assertFalse(store.hapticFeedbackEnabled.first())
                assertFalse(store.openLinksInCustomTabs.first())
                assertTrue(store.reducedMotionEnabled.first())
                assertEquals(UserPreferencesDataStore.CONTRAST_HIGH, store.themeContrast.first())
                assertEquals(UserPreferencesDataStore.START_TAB_EXPLORE, store.defaultStartTab.first())

                // Additional valid values & invalid fallbacks
                store.setSvgDarkModeAdaptation("OFF")
                store.setThemeContrast("MEDIUM")
                store.setDefaultStartTab("INBOX")
                assertEquals(UserPreferencesDataStore.SVG_ADAPTATION_OFF, store.svgDarkModeAdaptation.first())
                assertEquals(UserPreferencesDataStore.CONTRAST_MEDIUM, store.themeContrast.first())
                assertEquals(UserPreferencesDataStore.START_TAB_INBOX, store.defaultStartTab.first())

                store.setSvgDarkModeAdaptation("invalid_mode")
                store.setThemeContrast("ultra")
                store.setDefaultStartTab("unknown_tab")
                assertEquals(UserPreferencesDataStore.SVG_ADAPTATION_AUTO, store.svgDarkModeAdaptation.first())
                assertEquals(UserPreferencesDataStore.CONTRAST_STANDARD, store.themeContrast.first())
                assertEquals(UserPreferencesDataStore.START_TAB_TODAY, store.defaultStartTab.first())
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `MIGRATION_10_11 creates saved_inbox_filters table and sortOrder index`() {
        assertEquals(10, LitHubDatabase.MIGRATION_10_11.startVersion)
        assertEquals(11, LitHubDatabase.MIGRATION_10_11.endVersion)

        val executedSql = mutableListOf<String>()
        val fakeDb =
            Proxy.newProxyInstance(
                SupportSQLiteDatabase::class.java.classLoader,
                arrayOf(SupportSQLiteDatabase::class.java),
            ) { _, method, args ->
                if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                    executedSql.add(args[0] as String)
                }
                null
            } as SupportSQLiteDatabase

        LitHubDatabase.MIGRATION_10_11.migrate(fakeDb)

        assertEquals(2, executedSql.size)
        val createTableSql = executedSql[0]
        assertTrue(createTableSql.contains("CREATE TABLE IF NOT EXISTS `saved_inbox_filters`"))
        assertTrue(createTableSql.contains("`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL"))
        assertTrue(createTableSql.contains("`name` TEXT NOT NULL"))
        assertTrue(createTableSql.contains("`baseFilter` TEXT NOT NULL"))
        assertTrue(createTableSql.contains("`repoFullName` TEXT"))
        assertTrue(createTableSql.contains("`reason` TEXT"))
        assertTrue(createTableSql.contains("`searchQuery` TEXT NOT NULL"))
        assertTrue(createTableSql.contains("`sortOrder` INTEGER NOT NULL"))
        assertTrue(createTableSql.contains("`createdAtMs` INTEGER NOT NULL"))
        assertTrue(createTableSql.contains("`updatedAtMs` INTEGER NOT NULL"))
        assertEquals(
            "CREATE INDEX IF NOT EXISTS `index_saved_inbox_filters_sortOrder_id` " +
                "ON `saved_inbox_filters` (`sortOrder`, `id`)",
            executedSql[1],
        )
    }

    @Test
    fun `UserPreferencesDataStore inboxLastSelectedFilter persists and clears on transient cache clear`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val dataStore =
                    PreferenceDataStoreFactory.create(
                        scope = scope,
                        produceFile = { File(tempFolder.root, "inbox_filter_selection_prefs.preferences_pb") },
                    )
                val store = UserPreferencesDataStore(dataStore, TokenCrypto(TestKeyProvider()))

                assertNull(store.inboxLastSelectedFilter.first())

                store.setInboxLastSelectedFilter("PRESET:7")
                assertEquals("PRESET:7", store.inboxLastSelectedFilter.first())

                store.clearTransientDataStoreCaches()
                assertNull(store.inboxLastSelectedFilter.first())
            } finally {
                scope.cancel()
            }
        }
}
