package com.lithub.android.feature.repo

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.UpdateRepoSettingsRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoSettingsViewModelTest {
    @Test
    fun refreshFailureOverCachedSettings_preservesSettingsSetsErrorAndClearsOnRecovery() =
        runBlocking {
            val cachedSettings =
                RepoSettings(
                    owner = "xihale",
                    name = "lithub",
                    description = "Cached description",
                    defaultBranch = "main",
                )
            var settingsResult: Result<RepoSettings> = Result.success(cachedSettings)
            val branches = listOf(RepoBranchItem(name = "main", sha = "abc123"))
            val repo =
                FakeRepoSettingsRepository(
                    settingsProvider = { settingsResult },
                    branchesProvider = { Result.success(branches) },
                )
            val vm = RepoSettingsViewModel(repository = repo)

            vm.bind("xihale", "lithub")
            awaitState(vm) { !it.isLoading && it.settings != null }
            assertEquals(
                "Cached description",
                vm.uiState.value.settings
                    ?.description,
            )
            assertNull(vm.uiState.value.errorMessage)

            settingsResult = Result.failure(IOException("Network unreachable"))
            vm.refresh()
            awaitState(vm) { !it.isRefreshing && it.errorMessage != null }

            assertNotNull(vm.uiState.value.settings)
            assertEquals(
                "Cached description",
                vm.uiState.value.settings
                    ?.description,
            )
            assertEquals(GitHubError.NetworkError, vm.uiState.value.errorMessage)

            settingsResult = Result.success(cachedSettings.copy(description = "Refreshed description"))
            vm.refresh()
            awaitState(vm) {
                !it.isRefreshing &&
                    it.errorMessage == null &&
                    it.settings?.description == "Refreshed description"
            }

            assertEquals(
                "Refreshed description",
                vm.uiState.value.settings
                    ?.description,
            )
            assertNull(vm.uiState.value.errorMessage)
        }

    @Test
    fun updateSetting_tracksSavingFieldInFlightAndInvokesOnCompleteOnSuccess() =
        runBlocking {
            val initialSettings = sampleRepoSettings()
            val gate = CompletableDeferred<Result<RepoSettings>>()
            val vm = createBoundSettingsViewModel(initialSettings) { gate.await() }

            var completed = false
            var succeeded = false
            vm.updateSetting(
                fieldKey = RepoSettingsViewModel.FIELD_DEFAULT_BRANCH,
                request = UpdateRepoSettingsRequest(defaultBranch = "develop"),
                successMessage = "Switched",
            ) { success, _, _, _ ->
                completed = true
                succeeded = success
            }
            awaitState(vm) { it.savingField == RepoSettingsViewModel.FIELD_DEFAULT_BRANCH }
            assertFalse(completed)

            gate.complete(Result.success(initialSettings.copy(defaultBranch = "develop")))
            awaitState(vm) { it.savingField == null && completed }
            assertTrue(succeeded)
            assertEquals(
                "develop",
                vm.uiState.value.settings
                    ?.defaultBranch,
            )
        }

    @Test
    fun updateSetting_tracksSavingFieldInFlightAndInvokesOnCompleteOnFailure() =
        runBlocking {
            val gate = CompletableDeferred<Result<RepoSettings>>()
            val vm = createBoundSettingsViewModel(sampleRepoSettings()) { gate.await() }

            var completed = false
            var succeeded = true
            vm.updateSetting(
                fieldKey = RepoSettingsViewModel.FIELD_ARCHIVE,
                request = UpdateRepoSettingsRequest(isArchived = true),
                successMessage = "Archived",
            ) { success, _, _, _ ->
                completed = true
                succeeded = success
            }
            awaitState(vm) { it.savingField == RepoSettingsViewModel.FIELD_ARCHIVE }
            assertFalse(completed)

            gate.complete(Result.failure(IOException("Forbidden")))
            awaitState(vm) { it.savingField == null && completed }
            assertFalse(succeeded)
        }

    private fun sampleRepoSettings() =
        RepoSettings(
            owner = "xihale",
            name = "lithub",
            description = "Initial",
            defaultBranch = "main",
            isPrivate = false,
            isArchived = false,
        )

    private suspend fun createBoundSettingsViewModel(
        initialSettings: RepoSettings,
        updateSettingsProvider: suspend (UpdateRepoSettingsRequest) -> Result<RepoSettings>,
    ): RepoSettingsViewModel {
        val branches =
            listOf(
                RepoBranchItem(name = "main", sha = "abc123"),
                RepoBranchItem(name = "develop", sha = "def456"),
            )
        val repo =
            FakeRepoSettingsRepository(
                settingsProvider = { Result.success(initialSettings) },
                branchesProvider = { Result.success(branches) },
                updateSettingsProvider = updateSettingsProvider,
            )
        val vm = RepoSettingsViewModel(repository = repo)
        vm.bind("xihale", "lithub")
        awaitState(vm) { !it.isLoading && it.settings != null }
        return vm
    }

    private suspend fun awaitState(
        vm: RepoSettingsViewModel,
        predicate: (RepoSettingsUiState) -> Boolean,
    ) {
        repeat(100) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            if (predicate(vm.uiState.value)) return
            delay(20)
        }
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("Timed out waiting for RepoSettingsUiState condition", predicate(vm.uiState.value))
    }
}

private class FakeRepoSettingsRepository(
    private val settingsProvider: () -> Result<RepoSettings>,
    private val branchesProvider: () -> Result<List<RepoBranchItem>>,
    private val updateSettingsProvider: suspend (UpdateRepoSettingsRequest) -> Result<RepoSettings> = {
        settingsProvider()
    },
) : LitHubRepository by noopSettingsRepoProxy() {
    override suspend fun getRepoSettings(
        owner: String,
        repo: String,
    ): Result<RepoSettings> = settingsProvider()

    override suspend fun getRepoBranches(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>> = branchesProvider()

    override suspend fun updateRepoSettings(
        owner: String,
        repo: String,
        request: UpdateRepoSettingsRequest,
    ): Result<RepoSettings> = updateSettingsProvider(request)
}

private fun noopSettingsRepoProxy(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
    } as LitHubRepository
