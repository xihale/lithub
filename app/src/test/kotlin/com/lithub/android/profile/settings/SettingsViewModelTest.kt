package com.lithub.android.profile.settings

import com.lithub.android.R
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.ProfilePrefsSnapshot
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.DnsHostSnapshot
import com.lithub.android.core.model.DnsNodeGroup
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.network.DohGitHubDns
import com.lithub.android.core.network.GitHubIpOptimizer
import com.lithub.android.profile.AccountPreferencesSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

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

        override suspend fun completePkceCallback(
            code: String,
            state: String,
        ): Result<AuthSession> = Result.failure(UnsupportedOperationException())

        override suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession> =
            Result.failure(UnsupportedOperationException())

        override suspend fun saveCustomClientId(clientId: String) = Unit

        override suspend fun switchAccount(
            login: String,
            host: String?,
        ): Boolean = switchResult

        override suspend fun removeAccount(
            login: String,
            host: String?,
        ): Boolean = removeResult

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

        override fun observePendingActions(): Flow<List<OfflinePendingAction>> = offlineActionsFlow

        override suspend fun refreshAll(): Result<Unit> = refreshResult

        override suspend fun retryFailedAction(actionId: Long): Result<Int> {
            retriedIds += actionId
            offlineActionsFlow.value =
                offlineActionsFlow.value.map {
                    if (it.id == actionId) it.copy(status = OfflinePendingAction.STATUS_PENDING, retryCount = 0) else it
                }
            return Result.success(1)
        }

        override suspend fun retryAllFailedActions(): Result<Int> {
            retryAllCalls++
            val failedCount = offlineActionsFlow.value.count { it.status == OfflinePendingAction.STATUS_FAILED }
            offlineActionsFlow.value =
                offlineActionsFlow.value.map {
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
            offlineActionsFlow.value =
                offlineActionsFlow.value.filterNot {
                    it.status == OfflinePendingAction.STATUS_FAILED
                }
            return Result.success(failedCount)
        }

        private companion object {
            val unimplementedRepo: LitHubRepository =
                Proxy.newProxyInstance(
                    LitHubRepository::class.java.classLoader,
                    arrayOf(LitHubRepository::class.java),
                ) { _, method, _ ->
                    throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
                } as LitHubRepository
        }
    }

    private class FakeDnsPreferencesSource(
        @Volatile var dnsOnlyMode: Boolean = false,
    ) : DnsPreferencesSource {
        val persistedSnapshots = mutableListOf<String>()

        override suspend fun getDnsOnlyMode(): Boolean = dnsOnlyMode

        override suspend fun setDnsOnlyMode(enabled: Boolean) {
            dnsOnlyMode = enabled
        }

        override suspend fun setDnsOptimizationSnapshotJson(snapshotJson: String) {
            synchronized(persistedSnapshots) {
                persistedSnapshots.add(snapshotJson)
            }
        }
    }

    private fun createViewModel(
        scope: CoroutineScope,
        authRepository: AuthRepository,
        repository: LitHubRepository,
        accountPrefs: AccountPreferencesSource,
        profilePrefsSnapshotFlow: Flow<ProfilePrefsSnapshot> = MutableStateFlow(ProfilePrefsSnapshot()),
        dohGitHubDns: DohGitHubDns? = null,
        gitHubIpOptimizer: GitHubIpOptimizer? = null,
        dnsPrefs: DnsPreferencesSource? = null,
    ): SettingsViewModel =
        SettingsViewModel(
            appContext = null,
            repository = repository,
            authRepository = authRepository,
            userPreferences = null,
            accountPrefs = accountPrefs,
            profilePrefsSnapshotFlow = profilePrefsSnapshotFlow,
            liveUpdateManager = null,
            syncScheduler = null,
            dnsOptimizationScheduler = null,
            dohGitHubDns = dohGitHubDns,
            gitHubIpOptimizer = gitHubIpOptimizer,
            networkAccelerationController = null,
            dnsSnapshotFlow = dohGitHubDns?.snapshotFlow ?: MutableStateFlow(DnsOptimizationSnapshot()),
            customScope = scope,
            computeDispatcher = Dispatchers.Unconfined,
        ).apply {
            dnsPrefsOverride = dnsPrefs
        }

    @Test
    fun `switchAccount and removeAccount set statusMessage and skip callbacks when repository returns false`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo =
            FakeAuthRepository(
                initialState = AuthState.SignedIn(user),
                switchResult = false,
                removeResult = false,
            )
        val prefs =
            FakeAccountPreferencesSource(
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
            assertEquals(
                UiText.StringResource(R.string.profile_account_switch_failed, "hubot"),
                vm.uiState.value.statusMessage,
            )

            vm.clearStatusMessage()
            var removedCalled = false
            vm.removeAccount(login = "octocat", host = StoredAccount.DEFAULT_HOST) {
                removedCalled = true
            }
            assertFalse(removedCalled)
            assertEquals(
                UiText.StringResource(R.string.profile_account_remove_failed, "octocat"),
                vm.uiState.value.statusMessage,
            )

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `switchAccount and removeAccount invoke callbacks and emit confirmation messages on success`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo =
            FakeAuthRepository(
                initialState = AuthState.SignedIn(user),
                switchResult = true,
                removeResult = true,
            )
        val prefs =
            FakeAccountPreferencesSource(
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
            assertEquals(
                UiText.StringResource(R.string.profile_account_switched, "hubot"),
                vm.uiState.value.statusMessage,
            )

            vm.clearStatusMessage()
            var removedCalled = false
            vm.removeAccount(login = "hubot", host = StoredAccount.DEFAULT_HOST) {
                removedCalled = true
            }
            assertTrue(removedCalled)
            assertEquals(
                UiText.StringResource(R.string.profile_account_removed, "hubot"),
                vm.uiState.value.statusMessage,
            )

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
            assertEquals(UiText.StringResource(R.string.profile_account_synced), vm.uiState.value.statusMessage)

            repo.refreshResult = Result.failure(IOException("network error"))
            vm.syncNow()
            assertEquals(UiText.StringResource(R.string.profile_account_sync_failed), vm.uiState.value.statusMessage)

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
        val pendingAction =
            OfflinePendingAction(
                id = 1L,
                accountLogin = "octocat",
                actionType = OfflinePendingAction.ACTION_STAR_REPO,
                targetKey = "acme/app",
                payloadJson = """{"starred":true}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = 100L,
            )
        val failedAction1 =
            OfflinePendingAction(
                id = 2L,
                accountLogin = "octocat",
                actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                targetKey = "acme/app#42",
                payloadJson = """{"body":"hello"}""",
                status = OfflinePendingAction.STATUS_FAILED,
                retryCount = 5,
                createdAtMs = 200L,
            )
        val failedAction2 =
            OfflinePendingAction(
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
            assertEquals(
                UiText.StringResource(R.string.settings_status_retried_failed_action),
                vm.uiState.value.statusMessage,
            )

            vm.discardOfflineAction(1L)
            assertEquals(listOf(1L), repo.discardedIds)
            assertEquals(1, vm.uiState.value.displayState.pendingActionsCount)
            assertEquals(
                UiText.StringResource(R.string.settings_status_discarded_action),
                vm.uiState.value.statusMessage,
            )

            vm.discardAllFailedActions()
            assertEquals(1, repo.discardAllFailedCalls)
            assertEquals(0, vm.uiState.value.displayState.failedActionsCount)
            assertEquals(
                UiText.PluralResource(R.plurals.settings_status_discarded_failed_actions, 1, 1),
                vm.uiState.value.statusMessage,
            )

            // Re-seed failed action and test retryAllFailedActions
            repo.offlineActionsFlow.value = listOf(failedAction1, failedAction2)
            vm.retryAllFailedActions()
            assertEquals(1, repo.retryAllCalls)
            assertEquals(2, vm.uiState.value.displayState.pendingActionsCount)
            assertEquals(0, vm.uiState.value.displayState.failedActionsCount)
            assertEquals(
                UiText.PluralResource(R.plurals.settings_status_retried_actions, 2, 2),
                vm.uiState.value.statusMessage,
            )

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `refreshDnsNodes joins active same-mode run instead of returning early on isRefreshing`() =
        runBlocking {
            val json = Json { ignoreUnknownKeys = true }
            val dns =
                DohGitHubDns(
                    configProvider = NetworkAccelerationConfigProvider.Default,
                    json = json,
                    dohFetcher = { null },
                )
            val probeCalls = AtomicInteger(0)
            val probeEntered = CompletableDeferred<Unit>()
            val releaseProbe = CompletableDeferred<Unit>()
            val optimizer =
                GitHubIpOptimizer.createForTest(dohGitHubDns = dns, json = json) { dnsOnly ->
                    probeCalls.incrementAndGet()
                    probeEntered.complete(Unit)
                    releaseProbe.await()
                    DnsOptimizationSnapshot(
                        lastRefreshedAtMs = 5_000L,
                        isRefreshing = false,
                        dnsOnlyMode = dnsOnly,
                        fastlyBestIp = "185.199.108.133",
                        fastlyBestRttMs = 31L,
                        coreBestIp = "20.205.243.168",
                        coreBestRttMs = 54L,
                        hosts =
                            listOf(
                                DnsHostSnapshot(
                                    host = "api.github.com",
                                    group = DnsNodeGroup.GITHUB_CORE,
                                    ips = listOf("20.205.243.168"),
                                    bestIp = "20.205.243.168",
                                    bestRttMs = 54L,
                                ),
                            ),
                    )
                }

            val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val dnsPrefs = FakeDnsPreferencesSource(dnsOnlyMode = false)
            try {
                val vm =
                    createViewModel(
                        scope = scope,
                        authRepository = FakeAuthRepository(AuthState.SignedIn(user)),
                        repository = FakeSettingsRepository(),
                        accountPrefs = FakeAccountPreferencesSource(initialUser = user),
                        dohGitHubDns = dns,
                        gitHubIpOptimizer = optimizer,
                        dnsPrefs = dnsPrefs,
                    )
                val collector = scope.launch { vm.uiState.collect {} }

                // Simulate background worker already running a probe wave.
                val workerRun = async(Dispatchers.Default) { optimizer.refreshAndOptimize(dnsOnlyMode = false) }
                withTimeout(2_000L) { probeEntered.await() }
                assertTrue(dns.snapshotFlow.value.isRefreshing)

                // User taps refresh twice rapidly while worker is running.
                vm.refreshDnsNodes()
                vm.refreshDnsNodes()
                delay(30L)
                releaseProbe.complete(Unit)

                withTimeout(2_000L) { workerRun.await() }
                withTimeout(2_000L) {
                    while (vm.uiState.value.statusMessage == null) {
                        delay(10L)
                    }
                }

                assertEquals(1, probeCalls.get())
                assertEquals(
                    UiText.StringResource(R.string.settings_status_dns_optimized_summary, "Fastly 31ms · Core 54ms"),
                    vm.uiState.value.statusMessage,
                )
                assertFalse(dns.snapshotFlow.value.isRefreshing)
                assertTrue(dnsPrefs.persistedSnapshots.isNotEmpty())
                collector.cancel()
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `setDnsOnlyMode cancels superseded job and handles network errors without crashing`() =
        runBlocking {
            val json = Json { ignoreUnknownKeys = true }
            val dns =
                DohGitHubDns(
                    configProvider = NetworkAccelerationConfigProvider.Default,
                    json = json,
                    dohFetcher = { null },
                )
            val firstModeEntered = CompletableDeferred<Unit>()
            val firstModeCancelled = CompletableDeferred<Unit>()
            val secondModeEntered = CompletableDeferred<Unit>()
            val releaseSecondMode = CompletableDeferred<Unit>()
            var failNext = false

            val optimizer =
                GitHubIpOptimizer.createForTest(dohGitHubDns = dns, json = json) { dnsOnly ->
                    if (failNext) {
                        throw IOException("network unavailable")
                    }
                    if (dnsOnly) {
                        firstModeEntered.complete(Unit)
                        try {
                            CompletableDeferred<Unit>().await()
                        } catch (cancelled: CancellationException) {
                            firstModeCancelled.complete(Unit)
                            throw cancelled
                        }
                    } else {
                        secondModeEntered.complete(Unit)
                        releaseSecondMode.await()
                    }
                    DnsOptimizationSnapshot(
                        lastRefreshedAtMs = 6_000L,
                        isRefreshing = false,
                        dnsOnlyMode = dnsOnly,
                    )
                }

            val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val dnsPrefs = FakeDnsPreferencesSource(dnsOnlyMode = false)
            try {
                val vm =
                    createViewModel(
                        scope = scope,
                        authRepository = FakeAuthRepository(AuthState.SignedIn(user)),
                        repository = FakeSettingsRepository(),
                        accountPrefs = FakeAccountPreferencesSource(initialUser = user),
                        dohGitHubDns = dns,
                        gitHubIpOptimizer = optimizer,
                        dnsPrefs = dnsPrefs,
                    )
                val collector = scope.launch { vm.uiState.collect {} }

                vm.setDnsOnlyMode(true)
                withTimeout(2_000L) { firstModeEntered.await() }

                // Rapid toggle back to false cancels the superseded run.
                vm.setDnsOnlyMode(false)
                withTimeout(2_000L) {
                    firstModeCancelled.await()
                    secondModeEntered.await()
                }
                releaseSecondMode.complete(Unit)

                withTimeout(2_000L) {
                    while (dns.snapshotFlow.value.isRefreshing || dnsPrefs.persistedSnapshots.isEmpty()) {
                        delay(10L)
                    }
                }
                assertFalse(dns.snapshotFlow.value.isRefreshing)
                assertFalse(dnsPrefs.dnsOnlyMode)
                assertNull(vm.uiState.value.statusMessage)

                // Network error during setDnsOnlyMode is caught gracefully without crashing scope.
                failNext = true
                vm.setDnsOnlyMode(true)
                withTimeout(2_000L) {
                    while (vm.uiState.value.statusMessage == null) {
                        delay(10L)
                    }
                }
                assertEquals(
                    UiText.StringResource(R.string.settings_status_dns_optimization_failed),
                    vm.uiState.value.statusMessage,
                )
                assertFalse(dns.snapshotFlow.value.isRefreshing)
                collector.cancel()
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `cancelling SettingsViewModel scope mid-refresh does not leak isRefreshing`() =
        runBlocking {
            val json = Json { ignoreUnknownKeys = true }
            val dns =
                DohGitHubDns(
                    configProvider = NetworkAccelerationConfigProvider.Default,
                    json = json,
                    dohFetcher = { null },
                )
            val probeEntered = CompletableDeferred<Unit>()
            val releaseProbe = CompletableDeferred<Unit>()
            val optimizer =
                GitHubIpOptimizer.createForTest(dohGitHubDns = dns, json = json) { dnsOnly ->
                    probeEntered.complete(Unit)
                    releaseProbe.await()
                    DnsOptimizationSnapshot(
                        lastRefreshedAtMs = 7_000L,
                        isRefreshing = false,
                        dnsOnlyMode = dnsOnly,
                    )
                }

            val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val dnsPrefs = FakeDnsPreferencesSource(dnsOnlyMode = false)
            val vm =
                createViewModel(
                    scope = scope,
                    authRepository = FakeAuthRepository(AuthState.SignedIn(user)),
                    repository = FakeSettingsRepository(),
                    accountPrefs = FakeAccountPreferencesSource(initialUser = user),
                    dohGitHubDns = dns,
                    gitHubIpOptimizer = optimizer,
                    dnsPrefs = dnsPrefs,
                )

            vm.refreshDnsNodes()
            withTimeout(2_000L) { probeEntered.await() }
            assertTrue(dns.snapshotFlow.value.isRefreshing)

            // Simulate leaving Settings screen (viewModelScope cancelled).
            scope.cancel()
            releaseProbe.complete(Unit)

            withTimeout(2_000L) {
                while (dns.snapshotFlow.value.isRefreshing) {
                    delay(10L)
                }
            }
            assertFalse(dns.snapshotFlow.value.isRefreshing)
        }
}
