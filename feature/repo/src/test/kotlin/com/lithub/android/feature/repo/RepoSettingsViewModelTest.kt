package com.lithub.android.feature.repo

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
) : LitHubRepository by noopSettingsRepoProxy() {
    override suspend fun getRepoSettings(
        owner: String,
        repo: String,
    ): Result<RepoSettings> = settingsProvider()

    override suspend fun getRepoBranches(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>> = branchesProvider()
}

private fun noopSettingsRepoProxy(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
    } as LitHubRepository
