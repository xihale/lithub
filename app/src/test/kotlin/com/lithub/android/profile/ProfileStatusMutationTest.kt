package com.lithub.android.profile

import com.lithub.android.R
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ProfileStatusMutationTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `saveUserStatus and clearUserStatus update profileDetail immediately without refresh`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
            val vm = createStatusViewModel(vmScope = vmScope, dispatcher = dispatcher)
            val collector = vmScope.launch { vm.uiState.collect {} }
            try {
                advanceUntilIdle()
                assertNull(
                    vm.uiState.value.profileDetail
                        ?.status,
                )

                var savedCallbackCalled = false
                vm.saveUserStatus(emoji = "💻", message = "Deep focus", limitedAvailability = true) {
                    savedCallbackCalled = true
                }
                advanceUntilIdle()
                assertTrue(savedCallbackCalled)
                val updatedStatus =
                    vm.uiState.value.profileDetail
                        ?.status
                assertEquals("💻", updatedStatus?.emoji)
                assertEquals("Deep focus", updatedStatus?.message)
                assertTrue(updatedStatus?.indicatesLimitedAvailability == true)
                assertEquals(
                    UiText.StringResource(R.string.profile_status_updated),
                    vm.uiState.value.statusMessage,
                )

                var clearedCallbackCalled = false
                vm.clearUserStatus { clearedCallbackCalled = true }
                advanceUntilIdle()
                assertTrue(clearedCallbackCalled)
                assertNull(
                    vm.uiState.value.profileDetail
                        ?.status,
                )
                assertEquals(
                    UiText.StringResource(R.string.profile_status_cleared),
                    vm.uiState.value.statusMessage,
                )
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `clearUserStatus toggles isClearingStatus without isSavingStatus and resets on failure`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
            val clearGate = CompletableDeferred<Result<UserStatus?>>()
            val vm =
                createStatusViewModel(
                    vmScope = vmScope,
                    dispatcher = dispatcher,
                    initialStatus = UserStatus(emoji = "💻", message = "Deep focus"),
                    changeStatusProvider = { _, _, _, _ -> clearGate.await() },
                )
            val collector = vmScope.launch { vm.uiState.collect {} }
            try {
                advanceUntilIdle()
                assertFalse(vm.uiState.value.isSavingStatus)
                assertFalse(vm.uiState.value.isClearingStatus)

                var clearedCallbackCalled = false
                vm.clearUserStatus { clearedCallbackCalled = true }
                runCurrent()

                assertTrue(vm.uiState.value.isClearingStatus)
                assertFalse(vm.uiState.value.isSavingStatus)

                vm.saveUserStatus(emoji = "🚀", message = "Launch", limitedAvailability = false)
                runCurrent()
                assertTrue(vm.uiState.value.isClearingStatus)
                assertFalse(vm.uiState.value.isSavingStatus)

                clearGate.complete(Result.failure(IOException("Network unavailable")))
                advanceUntilIdle()

                assertFalse(clearedCallbackCalled)
                assertFalse(vm.uiState.value.isClearingStatus)
                assertFalse(vm.uiState.value.isSavingStatus)
                assertNotNull(vm.uiState.value.statusMutationError)
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    private fun createStatusViewModel(
        vmScope: CoroutineScope,
        dispatcher: CoroutineDispatcher,
        initialStatus: UserStatus? = null,
        changeStatusProvider: (suspend (String?, String?, Boolean, String?) -> Result<UserStatus?>)? = null,
    ): ProfileViewModel {
        val user = GitHubUser(login = "arivera", name = "Alex Rivera", avatarUrl = "https://example/a.png")
        val fakeRepo =
            FakeProfileRepository(
                userProfileProvider = {
                    Result.success(
                        UserProfileDetail(
                            login = "arivera",
                            name = "Alex Rivera",
                            avatarUrl = "https://example/a.png",
                            status = initialStatus,
                        ),
                    )
                },
            ).apply {
                if (changeStatusProvider != null) {
                    this.changeStatusProvider = changeStatusProvider
                }
            }
        return ProfileViewModel(
            appContext = null,
            repository = fakeRepo,
            authRepository = FakeAuthRepository(initialState = AuthState.SignedIn(user)),
            prefsAdapter = FakePreferencesAdapter(initialUser = user),
            liveUpdateManager = null,
            customScope = vmScope,
            computeDispatcher = dispatcher,
            widgetUpdater = {},
        )
    }
}
