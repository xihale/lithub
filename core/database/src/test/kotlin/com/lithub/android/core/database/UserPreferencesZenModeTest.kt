package com.lithub.android.core.database

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.core.model.isHighSignalFocus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class UserPreferencesZenModeTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private class TestKeyProvider(
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey(),
    ) : TokenKeyProvider {
        override fun getExistingKey(): SecretKey = key

        override fun getOrCreateKey(): SecretKey = key

        override fun deleteKey() = Unit
    }

    private fun createStore(
        scope: CoroutineScope,
        fileName: String,
    ): UserPreferencesDataStore {
        val dataStore =
            PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { File(tempFolder.root, fileName) },
            )
        return UserPreferencesDataStore(dataStore, TokenCrypto(TestKeyProvider()))
    }

    @Test
    fun `zenModeConfig defaults to ON with all four pillars active`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val store = createStore(scope, "zen_default.preferences_pb")
                val config = store.zenModeConfig.first()

                assertEquals(ZenModeConfig.Default, config)
                assertEquals(ZenModeConfig.Default, store.rootThemeSnapshot.first().zenMode)
                assertTrue(config.enabled)
                assertTrue(config.hideSocialMetrics)
                assertTrue(config.minimalistUi)
                assertTrue(config.immersiveReading)
                assertTrue(config.focusFiltering)
                assertTrue(config.isHideSocialMetricsActive)
                assertTrue(config.isMinimalistUiActive)
                assertTrue(config.isImmersiveReadingActive)
                assertTrue(config.isFocusFilteringActive)
                assertEquals(4, config.activePillarCount)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `disabling master toggle preserves individual pillar preferences`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val store = createStore(scope, "zen_master_preserve.preferences_pb")
                store.setZenHideSocialMetrics(false)
                store.setZenFocusFiltering(false)

                store.setZenModeEnabled(false)
                val disabled = store.zenModeConfig.first()
                assertFalse(disabled.enabled)
                assertFalse(disabled.hideSocialMetrics)
                assertTrue(disabled.minimalistUi)
                assertTrue(disabled.immersiveReading)
                assertFalse(disabled.focusFiltering)
                assertFalse(disabled.isHideSocialMetricsActive)
                assertFalse(disabled.isMinimalistUiActive)
                assertFalse(disabled.isImmersiveReadingActive)
                assertFalse(disabled.isFocusFilteringActive)
                assertEquals(0, disabled.activePillarCount)

                store.setZenModeEnabled(true)
                val reenabled = store.zenModeConfig.first()
                assertEquals(ZenModeConfig.Reader, reenabled)
                assertEquals(2, reenabled.activePillarCount)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `individual pillar setters and setZenModeConfig persist across instances`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val file = File(tempFolder.root, "zen_persist.preferences_pb")
            try {
                val dataStore =
                    PreferenceDataStoreFactory.create(
                        scope = scope,
                        produceFile = { file },
                    )
                val crypto = TokenCrypto(TestKeyProvider())
                val store = UserPreferencesDataStore(dataStore, crypto)

                store.setZenModeConfig(ZenModeConfig.Reader)
                assertEquals(ZenModeConfig.Reader, store.zenModeConfig.first())

                store.setZenImmersiveReading(false)
                store.setZenFocusFiltering(true)
                store.setZenMinimalistUi(false)
                store.setZenHideSocialMetrics(true)

                val reloadedStore = UserPreferencesDataStore(dataStore, crypto)
                val reloaded = reloadedStore.zenModeConfig.first()
                assertEquals(
                    ZenModeConfig(
                        enabled = true,
                        hideSocialMetrics = true,
                        minimalistUi = false,
                        immersiveReading = false,
                        focusFiltering = true,
                    ),
                    reloaded,
                )
                assertEquals(reloaded, reloadedStore.rootThemeSnapshot.first().zenMode)
                assertEquals(2, reloaded.activePillarCount)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `notification reason high signal focus matches spec`() {
        assertTrue(NotificationReason.REVIEW_REQUESTED.isHighSignalFocus)
        assertTrue(NotificationReason.ASSIGN.isHighSignalFocus)
        assertTrue(NotificationReason.MENTION.isHighSignalFocus)
        assertTrue(NotificationReason.TEAM_MENTION.isHighSignalFocus)
        assertTrue(NotificationReason.SECURITY_ALERT.isHighSignalFocus)
        assertTrue(NotificationReason.APPROVAL_REQUESTED.isHighSignalFocus)
        assertFalse(NotificationReason.COMMENT.isHighSignalFocus)
        assertFalse(NotificationReason.CI_ACTIVITY.isHighSignalFocus)
        assertFalse(NotificationReason.STATE_CHANGE.isHighSignalFocus)
        assertFalse(NotificationReason.SUBSCRIBED.isHighSignalFocus)
        assertFalse(NotificationReason.AUTHOR.isHighSignalFocus)
        assertFalse(NotificationReason.MANUAL.isHighSignalFocus)
        assertFalse(NotificationReason.INVITATION.isHighSignalFocus)
        assertFalse(NotificationReason.OTHER.isHighSignalFocus)
    }
}
