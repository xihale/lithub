package com.lithub.android.auth

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorException
import com.lithub.android.core.model.GitHubUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class SignInViewModelTest {
    private class FakeAuthRepository(
        initialState: AuthState = AuthState.SignedOut,
        private val pkceUriResult: String? = null,
        private val onBuildPkceAuthUri: (() -> Unit)? = null,
        private val deviceFlowResult: Result<Unit> = Result.success(Unit),
        private val patSignInResult: Result<AuthSession> = Result.failure(UnsupportedOperationException()),
        private val enterprisePatSignInResult: Result<AuthSession> = Result.failure(UnsupportedOperationException()),
    ) : AuthRepository {
        val stateFlow = MutableStateFlow(initialState)
        val clientIdFlow = MutableStateFlow("Ov23liTest")
        val secondaryErrorsFlow = MutableSharedFlow<String>(extraBufferCapacity = 4)

        override val authState: StateFlow<AuthState> = stateFlow
        override val configuredClientId: Flow<String> = clientIdFlow
        override val secondaryAuthErrors: Flow<String> = secondaryErrorsFlow

        override suspend fun startDeviceFlow(clientIdOverride: String?): Result<Unit> = deviceFlowResult

        override fun cancelDeviceFlow() = Unit

        override suspend fun buildPkceAuthUri(clientIdOverride: String?): String? {
            onBuildPkceAuthUri?.invoke()
            return pkceUriResult
        }

        override suspend fun completePkceCallback(
            code: String,
            state: String,
        ): Result<AuthSession> = Result.failure(UnsupportedOperationException())

        override suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession> = patSignInResult

        override suspend fun signInWithEnterprisePat(
            host: String,
            token: String,
        ): Result<AuthSession> = enterprisePatSignInResult

        override suspend fun saveCustomClientId(clientId: String) = Unit

        override suspend fun signOut() = Unit
    }

    @Test
    fun `launchPkceAuth sets statusMessage when buildPkceAuthUri returns null and authState is not Error`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val repo =
            FakeAuthRepository(
                initialState = AuthState.SignedOut,
                pkceUriResult = null,
            )
        try {
            val vm = SignInViewModel(authRepository = repo, customScope = scope)
            val collector = scope.launch { vm.uiState.collect {} }
            var uriDelivered = false

            vm.launchPkceAuth { uriDelivered = true }

            assertFalse(uriDelivered)
            val message = vm.uiState.value.statusMessage
            assertEquals(
                UiText.StringResource(
                    com.lithub.android.core.designsystem.R.string.designsystem_error_auth_start_failed,
                ),
                message,
            )
            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `launchPkceAuth does not duplicate statusMessage when authState is already AuthState Error`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        lateinit var repo: FakeAuthRepository
        repo =
            FakeAuthRepository(
                initialState = AuthState.SignedOut,
                pkceUriResult = null,
                onBuildPkceAuthUri = {
                    repo.stateFlow.value = AuthState.Error("GitHub OAuth Client ID is not configured.")
                },
            )
        try {
            val vm = SignInViewModel(authRepository = repo, customScope = scope)
            val collector = scope.launch { vm.uiState.collect {} }

            vm.launchPkceAuth { throw AssertionError("Should not invoke onUriReady") }

            assertTrue(vm.uiState.value.authState is AuthState.Error)
            assertNull(
                "Should not set statusMessage when AuthState.Error banner is already active",
                vm.uiState.value.statusMessage,
            )
            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `secondaryAuthErrors surfaces OAuth callback errors during add-account flow without overwriting SignedIn`() {
        val signedInUser = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val repo = FakeAuthRepository(initialState = AuthState.SignedIn(signedInUser))
        try {
            val vm = SignInViewModel(authRepository = repo, customScope = scope)
            val collector = scope.launch { vm.uiState.collect {} }

            repo.secondaryErrorsFlow.tryEmit("GitHub sign-in was canceled. Please try again.")

            assertEquals(AuthState.SignedIn(signedInUser), vm.uiState.value.authState)
            assertEquals("GitHub sign-in was canceled. Please try again.", vm.uiState.value.errorMessage)
            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `sign-in failures store typed GitHubError in SignInUiState`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val repo =
            FakeAuthRepository(
                deviceFlowResult = Result.failure(GitHubErrorException(GitHubError.MissingOAuthClientId)),
                patSignInResult = Result.failure(UnknownHostException("api.github.com")),
                enterprisePatSignInResult = Result.failure(RuntimeException("HTTP 401 Unauthorized")),
            )
        try {
            val vm = SignInViewModel(authRepository = repo, customScope = scope)
            val collector = scope.launch { vm.uiState.collect {} }

            vm.startDeviceFlow()
            assertEquals(GitHubError.MissingOAuthClientId, vm.uiState.value.error)
            assertNull(vm.uiState.value.errorMessage)

            vm.signInWithPersonalAccessToken("ghp_test")
            assertEquals(GitHubError.NoInternet, vm.uiState.value.error)
            assertNull(vm.uiState.value.errorMessage)

            vm.signInWithEnterprisePat("ghe.example.com", "ghp_test")
            assertEquals(GitHubError.SessionExpired, vm.uiState.value.error)
            assertNull(vm.uiState.value.errorMessage)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }
}
