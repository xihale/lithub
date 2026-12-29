package com.lithub.android.feature.today

import android.view.HapticFeedbackConstants
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.FollowingEventDisplayItem
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.SavedSearch
import com.lithub.android.core.model.SearchScope
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TodayTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun todaySectionHeaderActions_areAtLeast48dpAndInvokeCallbacks() {
        var cycleClicks = 0
        var pinClicks = 0

        composeRule.setContent {
            LitHubTheme {
                Column {
                    LitHubSectionHeader(
                        title = "TRACKED",
                        trailing = {
                            TrackedKindHeaderAction(
                                trackedFilter = TrackedFilter.ASSIGNED,
                                trackedKind = TrackedItemKind.ALL,
                                onCycleTrackedKind = { cycleClicks++ },
                            )
                        },
                    )
                    LitHubSectionHeader(
                        title = "RECENT REPOSITORIES",
                        trailing = {
                            PinnedReposHeaderAction(
                                isUsingPinnedRepos = false,
                                onClick = { pinClicks++ },
                            )
                        },
                    )
                }
            }
        }

        composeRule
            .onNodeWithText(TrackedItemKind.ALL.label)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule
            .onNodeWithText("Pin")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, cycleClicks)
        assertEquals(1, pinClicks)
    }

    @Test
    fun followingFeedHeaderActions_areAtLeast48dpAndNonOverlapping() {
        var filterClicks = 0
        var seeAllClicks = 0

        composeRule.setContent {
            LitHubTheme {
                FollowingFeedHeaderActions(
                    muteCount = 2,
                    hideStarForkNoise = false,
                    hideSocialMetrics = false,
                    onOpenFilter = { filterClicks++ },
                    onSeeAll = { seeAllClicks++ },
                )
            }
        }

        val filterNode = composeRule.onNodeWithContentDescription("Filter activity")
        val seeAllNode = composeRule.onNodeWithText("See all")

        filterNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        seeAllNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "Following-feed filter trigger and See all trigger must not overlap",
            filterNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(seeAllNode.fetchSemanticsNode().touchBoundsInRoot),
        )

        filterNode.performClick()
        seeAllNode.performClick()

        assertEquals(1, filterClicks)
        assertEquals(1, seeAllClicks)
    }

    @Test
    fun pinnedReposClearAllAction_isAtLeast48dpAndInvokesClick() {
        var clearClicks = 0

        composeRule.setContent {
            LitHubTheme {
                PinnedReposClearAllAction(onClick = { clearClicks++ })
            }
        }

        composeRule
            .onNodeWithText("Clear all")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, clearClicks)
    }

    @Test
    fun followingActivitySubpage_paginationFooter_rendersLoadingErrorAndEndOfList() {
        var loadMoreClicks = 0
        val events = sampleFollowingEvents()
        var feedState by mutableStateOf(
            FollowingFeedState(
                isOpen = true,
                events = events,
                rawEventCount = events.size,
                currentPage = 1,
                hasNextPage = true,
                isLoadingMore = true,
            ),
        )
        composeRule.mainClock.autoAdvance = false
        try {
            setFollowingActivityContent(stateProvider = { feedState }, onLoadMore = { loadMoreClicks++ })
            composeRule.mainClock.advanceTimeByFrame()

            composeRule.onNodeWithText("Loading more…").assertIsDisplayed()
            composeRule.onNodeWithText("Retry").assertDoesNotExist()
            composeRule.onNodeWithText("You're all caught up").assertDoesNotExist()

            composeRule.runOnIdle {
                feedState =
                    feedState.copy(
                        isLoadingMore = false,
                        loadMoreError = GitHubError.CustomMessage("Page 2 failed"),
                    )
            }
            composeRule.mainClock.advanceTimeByFrame()
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Loading more…").assertDoesNotExist()
        composeRule.onNodeWithText("Page 2 failed").assertIsDisplayed()
        composeRule
            .onNodeWithText("Retry")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals(1, loadMoreClicks)

        composeRule.runOnIdle {
            feedState = feedState.copy(hasNextPage = false, isLoadingMore = false, loadMoreError = null)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("You're all caught up").assertDoesNotExist()
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
        composeRule.onNodeWithText("Loading more…").assertDoesNotExist()

        composeRule.runOnIdle {
            feedState = feedState.copy(currentPage = 2, hasNextPage = false)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("You're all caught up").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertDoesNotExist()
        composeRule.onNodeWithText("Loading more…").assertDoesNotExist()
    }

    @Test
    fun followingActivitySubpage_seededCacheBeforePage1_doesNotFlashEndOfListLabel() {
        val events = sampleFollowingEvents()
        val state =
            FollowingFeedState(
                isOpen = true,
                events = events,
                rawEventCount = events.size,
                currentPage = 0,
                hasNextPage = false,
            )
        setFollowingActivityContent(stateProvider = { state })

        composeRule.waitForIdle()
        composeRule.onNodeWithText("You're all caught up").assertDoesNotExist()
    }

    @Test
    fun shortcutsSection_showsHeaderManageActionAndPromptWhenZeroPinnedAndSavedSearchesExist() {
        var manageClicks = 0
        val unpinned =
            SavedSearch(
                id = 1L,
                name = "Bug triage",
                query = "is:open label:bug",
                scope = SearchScope.ISSUES,
                pinnedToHome = false,
            )

        composeRule.setContent {
            LitHubTheme {
                LazyColumn {
                    todayShortcutsSection(
                        pinnedShortcuts = emptyList(),
                        allSavedSearches = listOf(unpinned),
                        onManageShortcuts = { manageClicks++ },
                        onOpenSavedSearch = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("SHORTCUTS").assertIsDisplayed()
        composeRule
            .onNodeWithText("No shortcuts pinned yet. Tap Manage to pin a saved search.")
            .assertIsDisplayed()
        composeRule
            .onNodeWithText("Manage")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, manageClicks)
    }

    @Test
    fun pinnedShortcutSheetRow_rendersPersistentAligned48dpControls() {
        var moveDownClicks = 0
        var unpinClicks = 0
        val shortcut =
            SavedSearch(
                id = 2L,
                name = "Open issues",
                query = "is:open",
                scope = SearchScope.ISSUES,
                pinnedToHome = true,
            )

        composeRule.setContent {
            LitHubTheme {
                PinnedShortcutSheetRow(
                    shortcut = shortcut,
                    canMoveUp = false,
                    canMoveDown = true,
                    onMoveUp = {},
                    onMoveDown = { moveDownClicks++ },
                    onUnpin = { unpinClicks++ },
                )
            }
        }

        val moveUp = composeRule.onNodeWithContentDescription("Move up")
        val moveDown = composeRule.onNodeWithContentDescription("Move down")
        val unpin = composeRule.onNodeWithContentDescription("Unpin")

        moveUp.assertIsNotEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        moveDown.assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        unpin.assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            moveUp
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(moveDown.fetchSemanticsNode().touchBoundsInRoot),
        )
        assertFalse(
            moveDown
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(unpin.fetchSemanticsNode().touchBoundsInRoot),
        )

        moveDown.performClick()
        unpin.performClick()
        assertEquals(1, moveDownClicks)
        assertEquals(1, unpinClicks)
    }

    @Test
    fun createRepoSheetToggles_exposeMergedSwitchRoleTriggerHapticsAndRespectCreatingState() {
        val recordedHaptics = mutableListOf<Int>()
        val recordingView =
            object : FrameLayout(RuntimeEnvironment.getApplication()) {
                override fun performHapticFeedback(feedbackConstant: Int): Boolean {
                    recordedHaptics += feedbackConstant
                    return true
                }
            }
        var isPrivate by mutableStateOf(false)
        var autoInit by mutableStateOf(true)
        var isCreating by mutableStateOf(false)

        composeRule.setContent {
            CompositionLocalProvider(LocalView provides recordingView) {
                LitHubTheme {
                    Column {
                        CreateRepoOptionsToggles(
                            isPrivate = isPrivate,
                            autoInit = autoInit,
                            isCreating = isCreating,
                            onPrivateChange = { isPrivate = it },
                            onAutoInitChange = { autoInit = it },
                        )
                    }
                }
            }
        }

        val privateRow = composeRule.onNodeWithText("Private repository")
        val readmeRow = composeRule.onNodeWithText("Initialize with README")

        privateRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        readmeRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOn()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))

        privateRow.performClick()
        composeRule.waitForIdle()
        readmeRow.performClick()
        composeRule.waitForIdle()

        privateRow.assertIsOn()
        readmeRow.assertIsOff()
        assertEquals(
            listOf(HapticFeedbackConstants.TOGGLE_ON, HapticFeedbackConstants.TOGGLE_OFF),
            recordedHaptics,
        )

        isCreating = true
        composeRule.waitForIdle()
        privateRow.assertIsNotEnabled().performClick()
        readmeRow.assertIsNotEnabled().performClick()
        composeRule.waitForIdle()
        privateRow.assertIsOn()
        readmeRow.assertIsOff()
    }

    @Test
    fun followingFeedFilterToggles_exposeMergedSwitchRoleAndTriggerHaptics() {
        val recordedHaptics = mutableListOf<Int>()
        val recordingView =
            object : FrameLayout(RuntimeEnvironment.getApplication()) {
                override fun performHapticFeedback(feedbackConstant: Int): Boolean {
                    recordedHaptics += feedbackConstant
                    return true
                }
            }
        var preferences by
            mutableStateOf(
                FollowingFeedPreferences(
                    hideStarForkNoise = false,
                    collapseRepeatedEvents = true,
                ),
            )

        composeRule.setContent {
            CompositionLocalProvider(LocalView provides recordingView) {
                LitHubTheme {
                    FollowingFeedFilterSheetContent(
                        preferences = preferences,
                        onToggleHideStarForkNoise = {
                            preferences = preferences.copy(hideStarForkNoise = it)
                        },
                        onToggleCollapseRepeated = {
                            preferences = preferences.copy(collapseRepeatedEvents = it)
                        },
                        onMuteOrg = {},
                        onUnmuteOrg = {},
                        onMuteRepo = {},
                        onUnmuteRepo = {},
                        onMuteActor = {},
                        onUnmuteActor = {},
                        onClearAllMutes = {},
                        onDismiss = {},
                    )
                }
            }
        }

        val hideNoiseRow = composeRule.onNodeWithText("Hide star & fork noise")
        val collapseRow = composeRule.onNodeWithText("Collapse repeated events")

        hideNoiseRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        collapseRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOn()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))

        hideNoiseRow.performClick()
        composeRule.waitForIdle()
        collapseRow.performClick()
        composeRule.waitForIdle()

        hideNoiseRow.assertIsOn()
        collapseRow.assertIsOff()
        assertEquals(
            listOf(HapticFeedbackConstants.TOGGLE_ON, HapticFeedbackConstants.TOGGLE_OFF),
            recordedHaptics,
        )
    }

    private fun setFollowingActivityContent(
        stateProvider: () -> FollowingFeedState,
        onLoadMore: () -> Unit = {},
    ) {
        composeRule.setContent {
            LitHubTheme {
                FollowingActivitySubpage(
                    state = stateProvider(),
                    onBack = {},
                    onRefresh = {},
                    onRetry = {},
                    onLoadMore = onLoadMore,
                    onOpenFilters = {},
                    onMuteEvent = {},
                    onOpenEvent = {},
                    onUserClick = {},
                )
            }
        }
    }

    private fun sampleFollowingEvents() =
        persistentListOf(
            FollowingEventDisplayItem(
                event =
                    GitHubEventItem(
                        id = "evt-1",
                        type = "PushEvent",
                        actorLogin = "octocat",
                        repoFullName = "octocat/hello-world",
                        summary = "pushed to main in octocat/hello-world",
                    ),
            ),
        )
}
