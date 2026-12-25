package com.lithub.android.profile.settings

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.ProfilePrefsSnapshot
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.WorkingHoursConfig
import com.lithub.android.profile.AccountPreferencesSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy
import java.time.DayOfWeek

class SettingsViewModelTest {

    private class FakeAccountPreferencesSource(
        initialUser: GitHubUser? = null,
        initialAccounts: List<StoredAccount> = emptyList(),
        initialActiveLogin: String? = initialUser?.login,
        initialActiveKey: String? = initialAccounts.firstOrNull()?.accountKey,
    ) : AccountPreferencesSource {
        override val cachedUserFlow = MutableStateFlow(initialUser)
        override val accounts = MutableStateFlow(initialAccounts)
        override val activeAccountLogin = MutableStateFlow(initialActiveLogin)
        override val activeAccountKey = MutableStateFlow(initialActiveKey)
        override val host: String = StoredAccount.DEFAULT_HOST
        override val apiBaseUrl: String = StoredAccount.DEFAULT_API_BASE_URL
    }

    private class FakeAuthRepository(
        initialState: AuthState,
        var switchResult: Boolean = true,
        var removeResult: Boolean = true,
    ) : AuthRepository {
        val stateFlow = MutableStateFlow(initialState)
        override val authState: StateFlow<AuthState> = stateFlow
        override val configuredClientId: Flow<String> = MutableStateFlow("")

        override suspend fun startDeviceFlow(clientIdOverride: String?): Result<Unit> = Result.success(Unit)
        override fun cancelDeviceFlow() = Unit
        override suspend fun buildPkceAuthUri(clientIdOverride: String?): String? = null
        override suspend fun completePkceCallback(code: String, state: String): Result<AuthSession> =
            Result.failure(UnsupportedOperationException())
        override suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession> =
            Result.failure(UnsupportedOperationException())
        override suspend fun saveCustomClientId(clientId: String) = Unit
        override suspend fun switchAccount(login: String, host: String?): Boolean = switchResult
        override suspend fun removeAccount(login: String, host: String?): Boolean = removeResult
        override suspend fun signOut() {
            stateFlow.value = AuthState.SignedOut
        }
    }

    private class FakeSettingsRepository(
        var refreshResult: Result<Unit> = Result.success(Unit),
    ) : LitHubRepository by unimplementedRepo {
        override fun observeRepoCount(): Flow<Int> = MutableStateFlow(0)
        override fun observeActivePullRequestCount(): Flow<Int> = MutableStateFlow(0)
        override fun observeUnreadNotificationCount(): Flow<Int> = MutableStateFlow(0)
        override fun observeSavedReplyCount(): Flow<Int> = MutableStateFlow(0)
        override fun observePendingActionCount(): Flow<Int> = MutableStateFlow(0)
        override suspend fun refreshAll(): Result<Unit> = refreshResult

        private companion object {
            val unimplementedRepo: LitHubRepository = Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
            } as LitHubRepository
        }
    }

    private fun createViewModel(
        scope: CoroutineScope,
        authRepository: AuthRepository,
        repository: LitHubRepository,
        accountPrefs: AccountPreferencesSource,
        profilePrefsSnapshotFlow: Flow<ProfilePrefsSnapshot> = MutableStateFlow(ProfilePrefsSnapshot()),
    ): SettingsViewModel = SettingsViewModel(
        appContext = null,
        repository = repository,
        authRepository = authRepository,
        userPreferences = null,
        accountPrefs = accountPrefs,
        profilePrefsSnapshotFlow = profilePrefsSnapshotFlow,
        liveUpdateManager = null,
        syncScheduler = null,
        dnsOptimizationScheduler = null,
        dohGitHubDns = null,
        gitHubIpOptimizer = null,
        networkAccelerationController = null,
        dnsSnapshotFlow = MutableStateFlow(DnsOptimizationSnapshot()),
        customScope = scope,
        computeDispatcher = Dispatchers.Unconfined,
    )

    @Test
    fun `switchAccount and removeAccount set plain-language statusMessage and skip callbacks when repository returns false`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(
            initialState = AuthState.SignedIn(user),
            switchResult = false,
            removeResult = false,
        )
        val prefs = FakeAccountPreferencesSource(
            initialUser = user,
            initialActiveLogin = "octocat",
            initialActiveKey = "github.com/octocat",
        )
        val repo = FakeSettingsRepository()
        try {
            val vm = createViewModel(scope, authRepo, repo, prefs)
            val collector = scope.launch { vm.uiState.collect {} }

            var switchedCalled = false
            vm.switchAccount(login = "hubot", host = StoredAccount.DEFAULT_HOST) {
                switchedCalled = true
            }
            assertFalse(switchedCalled)
            assertEquals("Could not switch to @hubot. Please try again.", vm.uiState.value.statusMessage)

            vm.clearStatusMessage()
            var removedCalled = false
            vm.removeAccount(login = "octocat", host = StoredAccount.DEFAULT_HOST) {
                removedCalled = true
            }
            assertFalse(removedCalled)
            assertEquals("Could not remove @octocat. Please try again.", vm.uiState.value.statusMessage)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `switchAccount and removeAccount invoke callbacks and emit confirmation messages on success`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(
            initialState = AuthState.SignedIn(user),
            switchResult = true,
            removeResult = true,
        )
        val prefs = FakeAccountPreferencesSource(
            initialUser = user,
            initialActiveLogin = "octocat",
            initialActiveKey = "github.com/octocat",
        )
        val repo = FakeSettingsRepository()
        try {
            val vm = createViewModel(scope, authRepo, repo, prefs)
            val collector = scope.launch { vm.uiState.collect {} }

            var switchedCalled = false
            vm.switchAccount(login = "hubot", host = StoredAccount.DEFAULT_HOST) {
                switchedCalled = true
            }
            assertTrue(switchedCalled)
            assertEquals("Switched to @hubot", vm.uiState.value.statusMessage)

            vm.clearStatusMessage()
            var removedCalled = false
            vm.removeAccount(login = "hubot", host = StoredAccount.DEFAULT_HOST) {
                removedCalled = true
            }
            assertTrue(removedCalled)
            assertEquals("Removed @hubot", vm.uiState.value.statusMessage)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `syncNow updates statusMessage for success and failure`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
        val prefs = FakeAccountPreferencesSource(initialUser = user)
        val repo = FakeSettingsRepository(refreshResult = Result.success(Unit))
        try {
            val vm = createViewModel(scope, authRepo, repo, prefs)
            val collector = scope.launch { vm.uiState.collect {} }

            vm.syncNow()
            assertEquals("Synced", vm.uiState.value.statusMessage)

            repo.refreshResult = Result.failure(IOException("network error"))
            vm.syncNow()
            assertEquals("Sync failed", vm.uiState.value.statusMessage)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `uiState exposes workingHours and alertReasons from profilePrefsSnapshotFlow`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
        val prefs = FakeAccountPreferencesSource(initialUser = user)
        val repo = FakeSettingsRepository()
        val snapshotFlow = MutableStateFlow(ProfilePrefsSnapshot())
        try {
            val vm = createViewModel(scope, authRepo, repo, prefs, snapshotFlow)
            val collector = scope.launch { vm.uiState.collect {} }

            assertFalse(vm.uiState.value.displayState.workingHours.enabled)
            assertEquals(WorkingHoursConfig.DEFAULT_ALERT_REASONS, vm.uiState.value.displayState.alertReasons)

            val updatedWorkingHours = WorkingHoursConfig(
                enabled = true,
                activeDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY),
                startMinuteOfDay = 8 * 60 + 30,
                endMinuteOfDay = 17 * 60,
                deferredDigestEnabled = true,
                securityAlertsBypassWorkingHours = true,
            )
            val updatedReasons = setOf(NotificationReason.REVIEW_REQUESTED, NotificationReason.MENTION)
            snapshotFlow.value = ProfilePrefsSnapshot(
                workingHours = updatedWorkingHours,
                alertReasons = updatedReasons,
            )

            assertEquals(updatedWorkingHours, vm.uiState.value.displayState.workingHours)
            assertEquals(updatedReasons, vm.uiState.value.displayState.alertReasons)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }
}
