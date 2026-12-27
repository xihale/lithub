package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.OfflineActionQueuedException
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.TimelineComment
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class PrDetailOfflineCommentTest {
    @Test
    fun submitComment_queuedOfflineClearsDraftAndShowsQueuedSnackbar() {
        val repo =
            fakePrOfflineRepository(
                postPrCommentResult =
                    Result.failure(
                        OfflineActionQueuedException(
                            actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                            isTimeout = false,
                        ),
                    ),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel.createForTest(
                repository = repo,
                authRepository = FakePrAuthRepository("octocat"),
                scope = scope,
            )
        try {
            vm.bind("acme/app", 42)
            vm.updateCommentDraft("Offline PR reply")
            vm.submitComment()

            assertEquals("", vm.commentDraft.value)
            assertNull(vm.uiState.value.snackbarError)
            assertEquals(
                "Offline — comment queued and will post when online",
                vm.uiState.value.snackbarMessage,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun submitComment_queuedAfterTimeoutClearsDraftAndShowsDuplicateWarning() {
        val repo =
            fakePrOfflineRepository(
                postPrCommentResult =
                    Result.failure(
                        OfflineActionQueuedException(
                            actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                            isTimeout = true,
                        ),
                    ),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel.createForTest(
                repository = repo,
                authRepository = FakePrAuthRepository("octocat"),
                scope = scope,
            )
        try {
            vm.bind("acme/app", 42)
            vm.updateCommentDraft("Timed out PR reply")
            vm.submitComment()

            assertEquals("", vm.commentDraft.value)
            assertNull(vm.uiState.value.snackbarError)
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
    fun submitComment_permanentErrorPreservesDraftAndExposesError() {
        val repo =
            fakePrOfflineRepository(
                postPrCommentResult = Result.failure(IllegalStateException("HTTP 403 Forbidden")),
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel.createForTest(
                repository = repo,
                authRepository = FakePrAuthRepository("octocat"),
                scope = scope,
            )
        try {
            vm.bind("acme/app", 42)
            vm.updateCommentDraft("Keep this PR draft")
            vm.submitComment()

            assertEquals("Keep this PR draft", vm.commentDraft.value)
            assertNotNull(vm.uiState.value.snackbarError)
        } finally {
            scope.cancel()
        }
    }

    private fun fakePrOfflineRepository(postPrCommentResult: Result<TimelineComment>): LitHubRepository {
        val prFlow = MutableStateFlow<PullRequestDetail?>(null)
        return Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            when {
                method.name == "observePullRequestDetail" -> prFlow
                method.name == "observePendingReviews" -> flowOf<Any?>(null)
                method.name == "observeSavedReplies" -> flowOf(emptyList<Any>())
                method.name == "observeManualTrackedItems" -> flowOf(emptyList<Any>())
                method.name == "observePendingActions" -> flowOf(emptyList<Any>())
                method.name.startsWith("postPullRequestComment") -> unboxResult(postPrCommentResult)
                method.returnType == Flow::class.java -> flowOf<Any>()
                method.returnType == Result::class.java -> unboxResult(Result.success(emptyList<Any>()))
                method.returnType == Boolean::class.javaPrimitiveType -> false
                method.returnType == Int::class.javaPrimitiveType -> 0
                else -> null
            }
        } as LitHubRepository
    }

    private fun unboxResult(result: Result<*>): Any? {
        val valueField = Result::class.java.getDeclaredField("value")
        valueField.isAccessible = true
        return valueField.get(result)
    }

    private class FakePrAuthRepository(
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
}
