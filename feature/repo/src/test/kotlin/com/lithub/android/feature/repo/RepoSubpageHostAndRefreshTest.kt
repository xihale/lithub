package com.lithub.android.feature.repo

import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.UserSummary
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoSubpageHostAndRefreshTest {
    @Test
    fun repoActiveSubpage_includesAllFullScreenSubpagesAndNone() {
        val expected =
            setOf(
                RepoActiveSubpage.NONE,
                RepoActiveSubpage.CODE,
                RepoActiveSubpage.ISSUES,
                RepoActiveSubpage.PULL_REQUESTS,
                RepoActiveSubpage.COMMITS,
                RepoActiveSubpage.COMPARE,
                RepoActiveSubpage.ACTIONS,
                RepoActiveSubpage.RELEASES,
                RepoActiveSubpage.PEOPLE,
                RepoActiveSubpage.FORKS,
                RepoActiveSubpage.SETTINGS,
                RepoActiveSubpage.DISCUSSIONS,
                RepoActiveSubpage.SECURITY,
            )

        assertEquals(13, RepoActiveSubpage.entries.size)
        assertEquals(expected, RepoActiveSubpage.entries.toSet())
    }

    @Test
    fun allSubpageStates_defaultToNotRefreshing() {
        assertFalse(RepoCodeBrowserState().isRefreshing)
        assertFalse(RepoIssuesSheetState().isRefreshing)
        assertFalse(RepoPullRequestsSheetState().isRefreshing)
        assertFalse(RepoCommitsSheetState().isRefreshing)
        assertFalse(RepoCompareSheetState().isRefreshing)
        assertFalse(RepoActionsSheetState().isRefreshing)
        assertFalse(RepoReleasesSheetState().isRefreshing)
        assertFalse(RepoPeopleSheetState().isRefreshing)
        assertFalse(RepoForksSheetState().isRefreshing)
        assertFalse(RepoSettingsUiState().isRefreshing)
        assertFalse(RepoSecurityUiState().isRefreshing)
        assertFalse(RepoDiscussionsUiState().isRefreshing)
    }

    @Test
    fun subpageStates_preserveLoadedContentWhileRefreshing() {
        val codeState =
            RepoCodeBrowserState(
                currentPath = "src",
                entries =
                    persistentListOf(
                        RepoContentItem(
                            name = "README.md",
                            path = "README.md",
                            type = "file",
                            size = 128L,
                        ),
                    ),
                selectedFile =
                    CodeFile(
                        repoFullName = "xihale/lithub",
                        branch = "main",
                        path = "README.md",
                        language = "markdown",
                        lines = listOf("# LitHub"),
                    ),
            ).copy(isRefreshing = true)
        assertTrue(codeState.isRefreshing)
        assertFalse(codeState.isLoading)
        assertEquals("src", codeState.currentPath)
        assertEquals(1, codeState.entries.size)
        assertEquals("README.md", codeState.selectedFile?.path)

        val issuesState =
            RepoIssuesSheetState(
                filterState = "closed",
                searchQuery = "crash",
                page = 2,
                hasMore = true,
            ).copy(isRefreshing = true)
        assertTrue(issuesState.isRefreshing)
        assertFalse(issuesState.isLoading)
        assertEquals("closed", issuesState.filterState)
        assertEquals("crash", issuesState.searchQuery)
        assertTrue(issuesState.hasActiveFilters)

        val prsState =
            RepoPullRequestsSheetState(
                filterState = "open",
                labelFilter = "bug",
            ).copy(isRefreshing = true)
        assertTrue(prsState.isRefreshing)
        assertFalse(prsState.isLoading)
        assertEquals("bug", prsState.labelFilter)
        assertTrue(prsState.hasActiveFilters)

        val commitsState =
            RepoCommitsSheetState(
                loadedBranch = "main",
                selectedCommitSha = "abc1234",
            ).copy(isRefreshing = true)
        assertTrue(commitsState.isRefreshing)
        assertFalse(commitsState.isLoading)
        assertEquals("abc1234", commitsState.selectedCommitSha)

        val actionsState =
            RepoActionsSheetState(
                hasLoaded = true,
            ).copy(isRefreshing = true)
        assertTrue(actionsState.isRefreshing)
        assertFalse(actionsState.isLoading)
        assertTrue(actionsState.hasLoaded)

        val releasesState =
            RepoReleasesSheetState(
                page = 2,
                hasMore = true,
            ).copy(isRefreshing = true)
        assertTrue(releasesState.isRefreshing)
        assertFalse(releasesState.isLoading)
        assertTrue(releasesState.hasMore)

        val peopleState =
            RepoPeopleSheetState(
                contributors =
                    persistentListOf(
                        UserSummary(login = "octocat"),
                    ),
            ).copy(isRefreshing = true)
        assertTrue(peopleState.isRefreshing)
        assertEquals(1, peopleState.contributors.size)

        val forksState =
            RepoForksSheetState(
                selectedSort = RepoForksSort.STARGAZERS,
            ).copy(isRefreshing = true)
        assertTrue(forksState.isRefreshing)
        assertFalse(forksState.isLoading)
        assertEquals(RepoForksSort.STARGAZERS, forksState.selectedSort)

        val securityState =
            RepoSecurityUiState(
                owner = "xihale",
                repo = "lithub",
                hasLoaded = true,
            ).copy(isRefreshing = true)
        assertTrue(securityState.isRefreshing)
        assertFalse(securityState.isLoading)
        assertTrue(securityState.hasLoaded)

        val discussionsState =
            RepoDiscussionsUiState(
                owner = "xihale",
                repo = "lithub",
                activeDiscussionNumber = 7,
            ).copy(isRefreshing = true)
        assertTrue(discussionsState.isRefreshing)
        assertFalse(discussionsState.isLoadingList)
        assertEquals(7, discussionsState.activeDiscussionNumber)

        val settingsState =
            RepoSettingsUiState(
                owner = "xihale",
                repo = "lithub",
                settings =
                    RepoSettings(
                        owner = "xihale",
                        name = "lithub",
                        description = "GitHub client",
                    ),
                hasLoaded = true,
            ).copy(isRefreshing = true)
        assertTrue(settingsState.isRefreshing)
        assertFalse(settingsState.isLoading)
        assertNotNull(settingsState.settings)
        assertEquals("GitHub client", settingsState.settings?.description)
    }

    @Test
    fun shouldDismissRepoSubpageOnBack_releasesReturnsFalseWhenComposerOrDetailOpen() {
        val sampleRelease =
            ReleaseItem(
                id = "42",
                tagName = "v1.0.0",
                name = "Release 1.0.0",
            )
        val rootState = RepoUiState()
        assertTrue(
            shouldDismissRepoSubpageOnBack(
                activeSubpage = RepoActiveSubpage.RELEASES,
                uiState = rootState,
                hasNestedDiscussionsLayer = false,
            ),
        )

        val composerState =
            rootState.copy(
                releasesSheet = RepoReleasesSheetState(isComposerOpen = true),
            )
        assertFalse(
            shouldDismissRepoSubpageOnBack(
                activeSubpage = RepoActiveSubpage.RELEASES,
                uiState = composerState,
                hasNestedDiscussionsLayer = false,
            ),
        )

        val detailState =
            rootState.copy(
                releasesSheet = RepoReleasesSheetState(selectedRelease = sampleRelease),
            )
        assertFalse(
            shouldDismissRepoSubpageOnBack(
                activeSubpage = RepoActiveSubpage.RELEASES,
                uiState = detailState,
                hasNestedDiscussionsLayer = false,
            ),
        )
    }

    @Test
    fun shouldDismissRepoSubpageOnBack_discussionsReturnsFalseWhenNestedLayerOpen() {
        val state = RepoUiState()
        assertFalse(
            shouldDismissRepoSubpageOnBack(
                activeSubpage = RepoActiveSubpage.DISCUSSIONS,
                uiState = state,
                hasNestedDiscussionsLayer = true,
            ),
        )
        assertTrue(
            shouldDismissRepoSubpageOnBack(
                activeSubpage = RepoActiveSubpage.DISCUSSIONS,
                uiState = state,
                hasNestedDiscussionsLayer = false,
            ),
        )
    }

    @Test
    fun discussionsInitialDestination_supportsListAndDetailEntry() {
        val listDestination = RepoInitialDestination.Discussions()
        assertEquals(null, listDestination.discussionNumber)

        val detailDestination = RepoInitialDestination.Discussions(discussionNumber = 42)
        assertEquals(42, detailDestination.discussionNumber)
    }
}
