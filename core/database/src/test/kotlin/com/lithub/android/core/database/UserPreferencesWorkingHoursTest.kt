package com.lithub.android.core.database

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.WorkingHoursConfig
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
import java.time.DayOfWeek
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class UserPreferencesWorkingHoursTest {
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
    fun `working hours and alert reasons return safe defaults on fresh store`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val store = createStore(scope, "working_hours_defaults.preferences_pb")
                val workingHours = store.getWorkingHoursConfig()
                val alertReasons = store.getAlertReasons()
                val snapshot = store.profilePrefsSnapshot.first()

                assertFalse(workingHours.enabled)
                assertEquals(WorkingHoursConfig.DEFAULT_ACTIVE_DAYS, workingHours.activeDays)
                assertEquals(9 * 60, workingHours.startMinuteOfDay)
                assertEquals(18 * 60, workingHours.endMinuteOfDay)
                assertTrue(workingHours.deferredDigestEnabled)
                assertFalse(workingHours.securityAlertsBypassWorkingHours)
                assertEquals(WorkingHoursConfig.DEFAULT_ALERT_REASONS, alertReasons)
                assertEquals(workingHours, snapshot.workingHours)
                assertEquals(alertReasons, snapshot.alertReasons)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `working hours and alert reasons round-trip persist across instances`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val file = File(tempFolder.root, "working_hours_roundtrip.preferences_pb")
            try {
                val dataStore =
                    PreferenceDataStoreFactory.create(
                        scope = scope,
                        produceFile = { file },
                    )
                val crypto = TokenCrypto(TestKeyProvider())
                val store = UserPreferencesDataStore(dataStore, crypto)

                val customSchedule =
                    WorkingHoursConfig(
                        enabled = true,
                        activeDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                        startMinuteOfDay = 22 * 60 + 15,
                        endMinuteOfDay = 6 * 60 + 30,
                        deferredDigestEnabled = false,
                        securityAlertsBypassWorkingHours = true,
                    )
                val customReasons =
                    setOf(
                        NotificationReason.REVIEW_REQUESTED,
                        NotificationReason.MENTION,
                        NotificationReason.COMMENT,
                    )

                store.setWorkingHoursConfig(customSchedule)
                store.setAlertReasons(customReasons)

                val reloadedStore = UserPreferencesDataStore(dataStore, crypto)
                assertEquals(customSchedule, reloadedStore.getWorkingHoursConfig())
                assertEquals(customReasons, reloadedStore.getAlertReasons())

                val snapshot = reloadedStore.profilePrefsSnapshot.first()
                assertEquals(customSchedule, snapshot.workingHours)
                assertEquals(customReasons, snapshot.alertReasons)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `explicitly saved empty activeDays and empty alertReasons are preserved instead of falling back to defaults`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val store = createStore(scope, "working_hours_empty_sets.preferences_pb")
                store.setWorkingHoursConfig(
                    WorkingHoursConfig(
                        enabled = true,
                        activeDays = emptySet(),
                        startMinuteOfDay = 8 * 60,
                        endMinuteOfDay = 17 * 60,
                        deferredDigestEnabled = true,
                        securityAlertsBypassWorkingHours = false,
                    ),
                )
                store.setAlertReasons(emptySet())

                val reloadedWorkingHours = store.getWorkingHoursConfig()
                val reloadedReasons = store.getAlertReasons()

                assertTrue(reloadedWorkingHours.enabled)
                assertTrue(reloadedWorkingHours.activeDays.isEmpty())
                assertTrue(reloadedReasons.isEmpty())
            } finally {
                scope.cancel()
            }
        }
}
