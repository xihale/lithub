package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.OfflineActionQueuedException
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.TimelineComment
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class IssueDetailOfflineCommentTest {
    @Test
    fun postComment_queuedOfflineClearsDraftAndShowsSyncMessage() {
        val repo =
            FakeIssueOfflineRepository(
                postCommentResult =
                    Result.failure(
                        OfflineActionQueuedException(
                            actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                            isTimeout = false,
                        ),
                    ),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel.createForTest(
                repository = repo,
                authRepository = FakeAuthRepository("octocat"),
                scope = scope,
            )
        try {
            vm.bind("acme", "app", 42)
            vm.updateCommentDraft("Offline reply")
            vm.postComment()

            assertEquals("", vm.uiState.value.commentDraft)
            assertEquals("Offline — comment queued and will post when online", vm.uiState.value.snackbarMessage)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun postComment_queuedAfterTimeoutClearsDraftAndShowsDuplicateWarning() {
        val repo =
            FakeIssueOfflineRepository(
                postCommentResult =
                    Result.failure(
                        OfflineActionQueuedException(
                            actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                            isTimeout = true,
                        ),
                    ),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel.createForTest(
                repository = repo,
                authRepository = FakeAuthRepository("octocat"),
                scope = scope,
            )
        try {
            vm.bind("acme", "app", 42)
            vm.updateCommentDraft("Timed out reply")
            vm.postComment()

            assertEquals("", vm.uiState.value.commentDraft)
            assertTrue(
                vm.uiState.value.snackbarMessage
                    ?.contains("timed out", ignoreCase = true) == true,
            )
            assertTrue(
                vm.uiState.value.snackbarMessage
                    ?.contains("duplicate", ignoreCase = true) == true,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun postComment_permanentErrorPreservesDraftAndExposesError() {
        val repo =
            FakeIssueOfflineRepository(
                postCommentResult = Result.failure(IllegalStateException("HTTP 403 Forbidden")),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel.createForTest(
                repository = repo,
                authRepository = FakeAuthRepository("octocat"),
                scope = scope,
            )
        try {
            vm.bind("acme", "app", 42)
            vm.updateCommentDraft("Keep this draft")
            vm.postComment()

            assertEquals("Keep this draft", vm.uiState.value.commentDraft)
            assertNotNull(vm.uiState.value.snackbarError)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun offlineQueueIndicators_countQueuedCommentsForBoundIssueAndTotalFailedActions() {
        val repo = FakeIssueOfflineRepository()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            IssueDetailViewModel.createForTest(
                repository = repo,
                authRepository = FakeAuthRepository("octocat"),
                scope = scope,
            )
        try {
            repo.offlineActionsFlow.value =
                listOf(
                    OfflinePendingAction(
                        id = 1L,
                        accountLogin = "octocat",
                        actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                        targetKey = "Acme/App#42",
                        payloadJson = """{"body":"first"}""",
                        status = OfflinePendingAction.STATUS_PENDING,
                        retryCount = 0,
                        createdAtMs = 1L,
                    ),
                    OfflinePendingAction(
                        id = 2L,
                        accountLogin = "octocat",
                        actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                        targetKey = "acme/app#99",
                        payloadJson = """{"body":"other issue"}""",
                        status = OfflinePendingAction.STATUS_PENDING,
                        retryCount = 0,
                        createdAtMs = 2L,
                    ),
                    OfflinePendingAction(
                        id = 3L,
                        accountLogin = "octocat",
                        actionType = OfflinePendingAction.ACTION_STAR_REPO,
                        targetKey = "acme/app",
                        payloadJson = """{"starred":true}""",
                        status = OfflinePendingAction.STATUS_FAILED,
                        retryCount = 5,
                        createdAtMs = 3L,
                    ),
                )
            vm.bind("acme", "app", 42)

            assertEquals(1, vm.uiState.value.queuedCommentsCount)
            assertEquals(1, vm.uiState.value.failedOfflineActionsCount)
        } finally {
            scope.cancel()
        }
    }

    private class FakeAuthRepository(
        login: String,
    ) : AuthRepository {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                AuthState.SignedIn(GitHubUser(login = login, name = login, avatarUrl = "")),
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

        override suspend fun switchAccount(
            login: String,
            host: String?,
        ): Boolean = false

        override suspend fun removeAccount(
            login: String,
            host: String?,
        ): Boolean = false

        override suspend fun signOut() = Unit
    }

    private class FakeIssueOfflineRepository(
        var postCommentResult: Result<TimelineComment> =
            Result.success(
                TimelineComment(id = "1", authorLogin = "octocat", body = "ok", createdAtRelative = "now"),
            ),
    ) : LitHubRepository by unimplementedRepo {
        val offlineActionsFlow = MutableStateFlow<List<OfflinePendingAction>>(emptyList())

        override fun observePendingActions(): Flow<List<OfflinePendingAction>> = offlineActionsFlow

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override suspend fun getIssueDetail(
            owner: String,
            repo: String,
            number: Int,
        ): Result<IssueDetail> =
            Result.success(
                IssueDetail(
                    owner = owner,
                    repo = repo,
                    number = number,
                    title = "Issue #$number",
                    body = "Body",
                    state = "OPEN",
                    author = "octocat",
                ),
            )

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> =
            Result.success(
                PagedResult(items = emptyList(), page = page, hasNextPage = false, lastPage = 1),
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

        override suspend fun postIssueComment(
            owner: String,
            repo: String,
            number: Int,
            body: String,
        ): Result<TimelineComment> = postCommentResult

        private companion object {
            val unimplementedRepo: LitHubRepository =
                Proxy.newProxyInstance(
                    LitHubRepository::class.java.classLoader,
                    arrayOf(LitHubRepository::class.java),
                ) { _, method, _ ->
                    throw UnsupportedOperationException("Unexpected call to LitHubRepository.${method.name}")
                } as LitHubRepository
        }
    }
}
