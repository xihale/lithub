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
import com.lithub.android.core.model.OfflinePendingAction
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
        initialOfflineActions: List<OfflinePendingAction> = emptyList(),
    ) : LitHubRepository by unimplementedRepo {
        val offlineActionsFlow = MutableStateFlow(initialOfflineActions)
        val retriedIds = mutableListOf<Long>()
        val discardedIds = mutableListOf<Long>()
        var retryAllCalls = 0
        var discardAllFailedCalls = 0

        override fun observeRepoCount(): Flow<Int> = MutableStateFlow(0)
        override fun observeActivePullRequestCount(): Flow<Int> = MutableStateFlow(0)
        override fun observeUnreadNotificationCount(): Flow<Int> = MutableStateFlow(0)
        override fun observeSavedReplyCount(): Flow<Int> = MutableStateFlow(0)
        override fun observePendingActionCount(): Flow<Int> = MutableStateFlow(0)
        override fun observePendingActions(): Flow<List<OfflinePendingAction>> = offlineActionsFlow
        override suspend fun refreshAll(): Result<Unit> = refreshResult

        override suspend fun retryFailedAction(actionId: Long): Result<Int> {
            retriedIds += actionId
            offlineActionsFlow.value = offlineActionsFlow.value.map {
                if (it.id == actionId) it.copy(status = OfflinePendingAction.STATUS_PENDING, retryCount = 0) else it
            }
            return Result.success(1)
        }

        override suspend fun retryAllFailedActions(): Result<Int> {
            retryAllCalls++
            val failedCount = offlineActionsFlow.value.count { it.status == OfflinePendingAction.STATUS_FAILED }
            offlineActionsFlow.value = offlineActionsFlow.value.map {
                if (it.status == OfflinePendingAction.STATUS_FAILED) {
                    it.copy(status = OfflinePendingAction.STATUS_PENDING, retryCount = 0)
                } else {
                    it
                }
            }
            return Result.success(failedCount)
        }

        override suspend fun discardPendingAction(actionId: Long): Result<Unit> {
            discardedIds += actionId
            offlineActionsFlow.value = offlineActionsFlow.value.filterNot { it.id == actionId }
            return Result.success(Unit)
        }

        override suspend fun discardAllFailedActions(): Result<Int> {
            discardAllFailedCalls++
            val failedCount = offlineActionsFlow.value.count { it.status == OfflinePendingAction.STATUS_FAILED }
            offlineActionsFlow.value = offlineActionsFlow.value.filterNot { it.status == OfflinePendingAction.STATUS_FAILED }
            return Result.success(failedCount)
        }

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
    fun `offline queue exposes separate pending and failed counts and supports retry and discard recovery`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
        val prefs = FakeAccountPreferencesSource(initialUser = user)
        val pendingAction = OfflinePendingAction(
            id = 1L,
            accountLogin = "octocat",
            actionType = OfflinePendingAction.ACTION_STAR_REPO,
            targetKey = "acme/app",
            payloadJson = """{"starred":true}""",
            status = OfflinePendingAction.STATUS_PENDING,
            retryCount = 0,
            createdAtMs = 100L,
        )
        val failedAction1 = OfflinePendingAction(
            id = 2L,
            accountLogin = "octocat",
            actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
            targetKey = "acme/app#42",
            payloadJson = """{"body":"hello"}""",
            status = OfflinePendingAction.STATUS_FAILED,
            retryCount = 5,
            createdAtMs = 200L,
        )
        val failedAction2 = OfflinePendingAction(
            id = 3L,
            accountLogin = "octocat",
            actionType = OfflinePendingAction.ACTION_MARK_NOTIFICATION_READ,
            targetKey = "thread-9",
            payloadJson = "{}",
            status = OfflinePendingAction.STATUS_FAILED,
            retryCount = 5,
            createdAtMs = 300L,
        )
        val repo = FakeSettingsRepository(initialOfflineActions = listOf(pendingAction, failedAction1, failedAction2))
        try {
            val vm = createViewModel(scope, authRepo, repo, prefs)
            val collector = scope.launch { vm.uiState.collect {} }

            assertEquals(1, vm.uiState.value.displayState.pendingActionsCount)
            assertEquals(2, vm.uiState.value.displayState.failedActionsCount)
            assertEquals(3, vm.uiState.value.displayState.offlineQueueActions.size)

            vm.retryFailedAction(2L)
            assertEquals(listOf(2L), repo.retriedIds)
            assertEquals(2, vm.uiState.value.displayState.pendingActionsCount)
            assertEquals(1, vm.uiState.value.displayState.failedActionsCount)
            assertTrue(vm.uiState.value.statusMessage?.isNotBlank() == true)

            vm.discardOfflineAction(1L)
            assertEquals(listOf(1L), repo.discardedIds)
            assertEquals(1, vm.uiState.value.displayState.pendingActionsCount)
            assertEquals("Discarded queued offline action", vm.uiState.value.statusMessage)

            vm.discardAllFailedActions()
            assertEquals(1, repo.discardAllFailedCalls)
            assertEquals(0, vm.uiState.value.displayState.failedActionsCount)
            assertEquals("Discarded 1 failed action", vm.uiState.value.statusMessage)

            // Re-seed failed action and test retryAllFailedActions
            repo.offlineActionsFlow.value = listOf(failedAction1, failedAction2)
            vm.retryAllFailedActions()
            assertEquals(1, repo.retryAllCalls)
            assertEquals(2, vm.uiState.value.displayState.pendingActionsCount)
            assertEquals(0, vm.uiState.value.displayState.failedActionsCount)
            assertEquals("Retried and synced 2 actions", vm.uiState.value.statusMessage)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }
}
