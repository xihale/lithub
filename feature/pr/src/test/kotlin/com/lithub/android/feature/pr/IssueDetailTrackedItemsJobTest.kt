package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class IssueDetailTrackedItemsJobTest {
    @Test
    fun rebindToDifferentIssue_cancelsPreviousTrackedCollectorAndPreventsStaleOverwrite() {
        val trackedFlow = MutableSharedFlow<List<TrackedItemKey>>(extraBufferCapacity = 1)
        val issue1 = sampleIssue(number = 1)
        val issue2 = sampleIssue(number = 2)
        val repo =
            FakeTrackedItemsRepository(
                trackedFlow = trackedFlow,
                issueProvider = { _, _, number ->
                    when (number) {
                        1 -> Result.success(issue1)
                        2 -> Result.success(issue2)
                        else -> Result.failure(IllegalArgumentException("Unexpected issue #$number"))
                    }
                },
            )
        val auth = FakeAuthRepository(signedInLogin = "octocat")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel.createForTest(
                repository = repo,
                authRepository = auth,
                scope = scope,
            )

        try {
            val issue1Key = TrackedItemKey("square", "okhttp", 1, isPullRequest = false)
            val issue2Key = TrackedItemKey("square", "okhttp", 2, isPullRequest = false)

            vm.bind("square", "okhttp", 1)
            assertEquals(1, trackedFlow.subscriptionCount.value)
            assertFalse(vm.uiState.value.isTracked)

            assertTrue(trackedFlow.tryEmit(listOf(issue1Key)))
            assertTrue(vm.uiState.value.isTracked)

            // Rebind to issue #2: previous collector must be cancelled and isTracked reset immediately
            vm.bind("square", "okhttp", 2)
            assertEquals(1, trackedFlow.subscriptionCount.value)
            assertEquals(2, vm.uiState.value.issueNumber)
            assertFalse(vm.uiState.value.isTracked)

            // Emissions containing only issue #1 must not overwrite issue #2's isTracked state
            assertTrue(trackedFlow.tryEmit(listOf(issue1Key)))
            assertFalse(vm.uiState.value.isTracked)

            // Emissions for issue #2 must update isTracked normally
            assertTrue(trackedFlow.tryEmit(listOf(issue1Key, issue2Key)))
            assertTrue(vm.uiState.value.isTracked)

            assertTrue(trackedFlow.tryEmit(listOf(issue1Key)))
            assertFalse(vm.uiState.value.isTracked)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun retryBindAfterInitialLoadFailure_replacesTrackedCollectorWithoutLeakingSubscriptions() {
        val trackedFlow = MutableStateFlow<List<TrackedItemKey>>(emptyList())
        var shouldFail = true
        val repo =
            FakeTrackedItemsRepository(
                trackedFlow = trackedFlow,
                issueProvider = { _, _, number ->
                    if (shouldFail) {
                        Result.failure(IllegalStateException("Network failure"))
                    } else {
                        Result.success(sampleIssue(number = number))
                    }
                },
            )
        val auth = FakeAuthRepository(signedInLogin = "octocat")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel.createForTest(
                repository = repo,
                authRepository = auth,
                scope = scope,
            )

        try {
            val issueKey = TrackedItemKey("square", "okhttp", 42, isPullRequest = false)

            // Initial bind fails to load issue (issue == null, loadJob not active)
            vm.bind("square", "okhttp", 42)
            assertEquals(1, trackedFlow.subscriptionCount.value)
            assertFalse(vm.uiState.value.isTracked)

            // Retry bind on the same issue while still failing -> must not leak a second collector
            vm.bind("square", "okhttp", 42)
            assertEquals(1, trackedFlow.subscriptionCount.value)

            // Retry bind succeeds -> still exactly one active collector
            shouldFail = false
            vm.bind("square", "okhttp", 42)
            assertEquals(1, trackedFlow.subscriptionCount.value)

            trackedFlow.value = listOf(issueKey)
            assertTrue(vm.uiState.value.isTracked)

            trackedFlow.value = emptyList()
            assertFalse(vm.uiState.value.isTracked)
        } finally {
            scope.cancel()
        }
    }

    private fun sampleIssue(number: Int): IssueDetail =
        IssueDetail(
            owner = "square",
            repo = "okhttp",
            number = number,
            title = "Issue #$number",
            body = "Body for issue #$number",
            state = "OPEN",
            author = "octocat",
        )

    private class FakeAuthRepository(
        signedInLogin: String?,
    ) : AuthRepository {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                if (signedInLogin != null) {
                    AuthState.SignedIn(GitHubUser(login = signedInLogin, name = signedInLogin, avatarUrl = ""))
                } else {
                    AuthState.SignedOut
                },
            )
        override val configuredClientId: Flow<String> = flowOf("")

        override suspend fun startDeviceFlow(clientIdOverride: String?): Result<Unit> = Result.success(Unit)

        override fun cancelDeviceFlow() = Unit

        override suspend fun buildPkceAuthUri(clientIdOverride: String?): String? = null

        override suspend fun completePkceCallback(
            code: String,
            state: String,
        ): Result<AuthSession> = Result.failure(UnsupportedOperationException("unused"))

        override suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession> =
            Result.failure(UnsupportedOperationException("unused"))

        override suspend fun saveCustomClientId(clientId: String) = Unit

        override suspend fun signOut() = Unit
    }

    private class FakeTrackedItemsRepository(
        private val trackedFlow: Flow<List<TrackedItemKey>>,
        private val issueProvider: (String, String, Int) -> Result<IssueDetail>,
    ) : LitHubRepository by unimplementedRepo {
        override suspend fun getIssueDetail(
            owner: String,
            repo: String,
            number: Int,
        ): Result<IssueDetail> = issueProvider(owner, repo, number)

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> =
            Result.success(
                PagedResult(
                    items = emptyList(),
                    page = page,
                    hasNextPage = false,
                    lastPage = 1,
                ),
            )

        override suspend fun getIssueTimeline(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<List<PrTimelineEvent>> = Result.success(emptyList())

        override suspend fun getIssueReactions(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<CommentReaction>> = Result.success(emptyList())

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = trackedFlow

        companion object {
            private val unimplementedRepo: LitHubRepository =
                Proxy.newProxyInstance(
                    LitHubRepository::class.java.classLoader,
                    arrayOf(LitHubRepository::class.java),
                ) { _, method, _ ->
                    throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
                } as LitHubRepository
        }
    }
}
