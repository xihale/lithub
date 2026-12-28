package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class IssueDetailRefreshErrorTest {
    @Test
    fun refreshFailureOverCachedIssue_setsErrorMessageWithoutSnackbarAndClearsOnRecovery() {
        val sampleIssue =
            IssueDetail(
                owner = "acme",
                repo = "app",
                number = 42,
                title = "Cached issue",
                state = "OPEN",
                author = "octocat",
                body = "Issue body",
            )
        var issueResult: Result<IssueDetail> = Result.success(sampleIssue)
        val repo =
            FakeIssueRefreshRepository(
                issueDetailProvider = { issueResult },
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel.createForTest(
                repository = repo,
                authRepository = FakeIssueRefreshAuthRepository("octocat"),
                scope = scope,
            )

        try {
            vm.bind("acme", "app", 42)
            assertNotNull(vm.uiState.value.issue)
            assertNull(vm.uiState.value.errorMessage)
            assertNull(vm.uiState.value.snackbarError)

            issueResult = Result.failure(IOException("Network unreachable"))
            vm.refresh()

            assertNotNull(vm.uiState.value.issue)
            assertEquals(
                "Cached issue",
                vm.uiState.value.issue
                    ?.title,
            )
            assertEquals(GitHubError.NetworkError, vm.uiState.value.errorMessage)
            assertNull(vm.uiState.value.snackbarError)

            issueResult = Result.success(sampleIssue.copy(title = "Updated issue"))
            vm.refresh()

            assertEquals(
                "Updated issue",
                vm.uiState.value.issue
                    ?.title,
            )
            assertNull(vm.uiState.value.errorMessage)
            assertNull(vm.uiState.value.snackbarError)
        } finally {
            scope.cancel()
        }
    }
}

private class FakeIssueRefreshRepository(
    private val issueDetailProvider: () -> Result<IssueDetail>,
) : LitHubRepository by noopIssueRefreshRepoProxy() {
    override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

    override fun observePendingActions(): Flow<List<OfflinePendingAction>> = flowOf(emptyList())

    override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

    override suspend fun getIssueDetail(
        owner: String,
        repo: String,
        number: Int,
    ): Result<IssueDetail> = issueDetailProvider()

    override suspend fun getIssueTimelinePaged(
        owner: String,
        repo: String,
        number: Int,
        page: Int,
    ): Result<PagedResult<PrTimelineEvent>> =
        Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false, lastPage = 1))

    override suspend fun getIssueReactions(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<CommentReaction>> = Result.success(emptyList())
}

private class FakeIssueRefreshAuthRepository(
    login: String,
) : AuthRepository by noopIssueRefreshAuthProxy() {
    override val authState: StateFlow<AuthState> =
        MutableStateFlow(
            AuthState.SignedIn(GitHubUser(login = login, name = login, avatarUrl = "")),
        )
}

private fun noopIssueRefreshRepoProxy(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        when (method.returnType) {
            Boolean::class.javaPrimitiveType -> false
            Int::class.javaPrimitiveType -> 0
            Long::class.javaPrimitiveType -> 0L
            Flow::class.java -> flowOf<Any>()
            else -> null
        }
    } as LitHubRepository

private fun noopIssueRefreshAuthProxy(): AuthRepository =
    Proxy.newProxyInstance(
        AuthRepository::class.java.classLoader,
        arrayOf(AuthRepository::class.java),
    ) { _, _, _ -> null } as AuthRepository
