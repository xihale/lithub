package com.lithub.android.core.designsystem.component

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SimpleUser
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubTriagePickerSheetTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun labelsMode_rendersLabelsAndTogglesSelection() {
        val toggled = mutableListOf<String>()
        val labels =
            listOf(
                RepoLabel(name = "bug", colorHex = "d73a4a", description = "Something isn't working"),
                RepoLabel(name = "enhancement", colorHex = "a2eeef", description = ""),
            )

        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Labels",
                    primaryActionLabel = "Save",
                    content =
                        LitHubTriagePickerContent.Labels(
                            availableLabels = labels,
                            selectedLabels = setOf("bug"),
                            onToggleLabel = { toggled += it },
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Labels").assertIsDisplayed()
        composeRule.onNodeWithText("bug").assertIsDisplayed()
        composeRule.onNodeWithText("Something isn't working").assertIsDisplayed()
        composeRule.onNodeWithText("enhancement").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Selected").assertCountEquals(1)

        composeRule.onNodeWithText("enhancement").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("enhancement"), toggled)
    }

    @Test
    fun usersMode_rendersAssigneesAndTogglesSelection() {
        val toggled = mutableListOf<String>()
        val users =
            listOf(
                SimpleUser(login = "octocat", avatarUrl = ""),
                SimpleUser(login = "hubot", avatarUrl = "https://example.com/hubot.png"),
            )

        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Assignees",
                    primaryActionLabel = "Done",
                    content =
                        LitHubTriagePickerContent.Users(
                            availableUsers = users,
                            selectedUsers = setOf("octocat"),
                            onToggleUser = { toggled += it },
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = {},
                    primaryActionEnabled = true,
                )
            }
        }

        composeRule.onNodeWithText("Assignees").assertIsDisplayed()
        composeRule.onNodeWithText("octocat").assertIsDisplayed()
        composeRule.onNodeWithText("hubot").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Selected").assertCountEquals(1)

        composeRule.onNodeWithText("hubot").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("hubot"), toggled)
    }

    @Test
    fun reviewersMode_rendersTeamsAndPeopleSectionsAndTogglesBoth() {
        val toggledUsers = mutableListOf<String>()
        val toggledTeams = mutableListOf<String>()
        val teams =
            listOf(
                OrgTeamSummary(id = 1L, slug = "android-core", name = "Android Core"),
            )
        val users =
            listOf(
                SimpleUser(login = "octocat", avatarUrl = ""),
            )

        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Reviewers",
                    primaryActionLabel = "Save",
                    content =
                        LitHubTriagePickerContent.Users(
                            availableUsers = users,
                            selectedUsers = emptySet(),
                            onToggleUser = { toggledUsers += it },
                            availableTeams = teams,
                            selectedTeams = setOf("android-core"),
                            onToggleTeam = { toggledTeams += it },
                            showTeamSections = true,
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("TEAMS").assertIsDisplayed()
        composeRule.onNodeWithText("android-core").assertIsDisplayed()
        composeRule.onNodeWithText("PEOPLE").assertIsDisplayed()
        composeRule.onNodeWithText("octocat").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Selected").assertCountEquals(1)

        composeRule.onNodeWithText("android-core").performClick()
        composeRule.onNodeWithText("octocat").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("android-core"), toggledTeams)
        assertEquals(listOf("octocat"), toggledUsers)
    }

    @Test
    fun milestonesMode_rendersNoMilestoneAndMilestonesWithCounts() {
        val selected = mutableListOf<Int?>()
        val milestones =
            listOf(
                RepoMilestone(number = 1, title = "v1.0", openIssues = 3, closedIssues = 7),
                RepoMilestone(number = 2, title = "v2.0", openIssues = 1, closedIssues = 0),
            )

        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Milestone",
                    primaryActionLabel = "Save",
                    content =
                        LitHubTriagePickerContent.Milestones(
                            availableMilestones = milestones,
                            selectedMilestoneNumber = null,
                            onSelectMilestone = { selected += it },
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("No milestone").assertIsDisplayed()
        composeRule.onNodeWithText("v1.0").assertIsDisplayed()
        composeRule.onNodeWithText("3 open · 7 closed").assertIsDisplayed()
        composeRule.onNodeWithText("v2.0").assertIsDisplayed()
        composeRule.onNodeWithText("1 open · 0 closed").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Selected").assertIsDisplayed()

        composeRule.onNodeWithText("v1.0").performClick()
        composeRule.onNodeWithText("No milestone").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(1, null), selected)
    }

    @Test
    fun emptyLists_showLocalizedEmptyMessages() {
        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Labels",
                    primaryActionLabel = "Done",
                    content =
                        LitHubTriagePickerContent.Labels(
                            availableLabels = emptyList(),
                            selectedLabels = emptySet(),
                            onToggleLabel = {},
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("No labels found in this repository.").assertIsDisplayed()
    }

    @Test
    fun emptyUsers_showsAssignableUsersEmptyMessage() {
        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Assignees",
                    primaryActionLabel = "Done",
                    content =
                        LitHubTriagePickerContent.Users(
                            availableUsers = emptyList(),
                            selectedUsers = emptySet(),
                            onToggleUser = {},
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("No assignable users found.").assertIsDisplayed()
    }

    @Test
    fun emptyReviewers_showsReviewerEmptyMessage() {
        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Reviewers",
                    primaryActionLabel = "Save",
                    content =
                        LitHubTriagePickerContent.Users(
                            availableUsers = emptyList(),
                            selectedUsers = emptySet(),
                            onToggleUser = {},
                            availableTeams = emptyList(),
                            selectedTeams = emptySet(),
                            showTeamSections = true,
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("No assignable users or teams found.").assertIsDisplayed()
    }

    @Test
    fun emptyMilestones_showsMilestoneEmptyMessageAndNoMilestoneOption() {
        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Milestone",
                    primaryActionLabel = "Done",
                    content =
                        LitHubTriagePickerContent.Milestones(
                            availableMilestones = emptyList(),
                            selectedMilestoneNumber = null,
                            onSelectMilestone = {},
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("No milestone").assertIsDisplayed()
        composeRule.onNodeWithText("No open milestones in this repository.").assertIsDisplayed()
    }

    @Test
    fun loadingState_disablesPrimaryButtonWhenConfigured() {
        var primaryClicks = 0
        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Labels",
                    primaryActionLabel = "Save",
                    content =
                        LitHubTriagePickerContent.Labels(
                            availableLabels = emptyList(),
                            selectedLabels = emptySet(),
                            onToggleLabel = {},
                        ),
                    isLoading = true,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = { primaryClicks++ },
                    onDismiss = {},
                    primaryActionEnabled = false,
                )
            }
        }

        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        composeRule.onNodeWithText("No labels found in this repository.").assertDoesNotExist()
        assertEquals(0, primaryClicks)
    }

    @Test
    fun errorState_displaysLocalizedErrorAndInvokesRetry() {
        var retryClicks = 0
        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Labels",
                    primaryActionLabel = "Save",
                    content =
                        LitHubTriagePickerContent.Labels(
                            availableLabels = emptyList(),
                            selectedLabels = emptySet(),
                            onToggleLabel = {},
                        ),
                    isLoading = false,
                    errorMessage = GitHubError.NoInternet,
                    onRetry = { retryClicks++ },
                    onPrimaryAction = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Something went wrong").assertIsDisplayed()
        composeRule.onNodeWithText("No internet connection.").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, retryClicks)
    }

    @Test
    fun savingState_hidesLabelAndDisablesPrimaryAction() {
        var primaryClicks = 0
        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Labels",
                    primaryActionLabel = "Save",
                    content =
                        LitHubTriagePickerContent.Labels(
                            availableLabels = listOf(RepoLabel(name = "bug", colorHex = "d73a4a")),
                            selectedLabels = setOf("bug"),
                            onToggleLabel = {},
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = { primaryClicks++ },
                    onDismiss = {},
                    primaryActionEnabled = false,
                    isPrimaryActionLoading = true,
                )
            }
        }

        composeRule.onNodeWithText("Save").assertDoesNotExist()
        assertEquals(0, primaryClicks)
    }

    @Test
    fun primaryAction_invokesCallbackWhenEnabled() {
        var primaryClicks = 0
        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Labels",
                    primaryActionLabel = "Done",
                    content =
                        LitHubTriagePickerContent.Labels(
                            availableLabels = emptyList(),
                            selectedLabels = emptySet(),
                            onToggleLabel = {},
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = { primaryClicks++ },
                    onDismiss = {},
                    primaryActionEnabled = true,
                )
            }
        }

        composeRule.onNodeWithText("Done").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(1, primaryClicks)
    }

    @Test
    fun labelsMode_filtersByNameAndDescriptionPreservesSelectionAndClearsFilter() {
        var selectedLabels by mutableStateOf(setOf("bug"))
        val labels =
            listOf(
                RepoLabel(name = "bug", colorHex = "d73a4a", description = "Something isn't working"),
                RepoLabel(name = "enhancement", colorHex = "a2eeef", description = "New feature request"),
                RepoLabel(name = "docs", colorHex = "0075ca", description = "Documentation updates"),
            )

        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Labels",
                    primaryActionLabel = "Save",
                    content =
                        LitHubTriagePickerContent.Labels(
                            availableLabels = labels,
                            selectedLabels = selectedLabels,
                            onToggleLabel = { label ->
                                selectedLabels =
                                    if (label in selectedLabels) selectedLabels - label else selectedLabels + label
                            },
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = {},
                )
            }
        }

        // Filter by description (case-insensitive)
        composeRule.onNode(hasSetTextAction()).performTextInput("FEATURE")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("enhancement").assertIsDisplayed()
        composeRule.onNodeWithText("bug").assertDoesNotExist()
        composeRule.onNodeWithText("docs").assertDoesNotExist()

        // Selecting a filtered item preserves previously selected hidden items
        composeRule.onNodeWithText("enhancement").performClick()
        composeRule.waitForIdle()
        assertEquals(setOf("bug", "enhancement"), selectedLabels)

        // Non-matching query shows localized empty state and clear-filter restores list
        composeRule.onNode(hasSetTextAction()).performTextInput("zzz")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No matching labels").assertIsDisplayed()
        composeRule.onNodeWithText("Clear filter").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("bug").assertIsDisplayed()
        composeRule.onNodeWithText("enhancement").assertIsDisplayed()
        composeRule.onNodeWithText("docs").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Selected").assertCountEquals(2)
    }

    @Test
    fun reviewersMode_filtersTeamsByNameAndSlugAndPeopleByLogin() {
        val teams =
            listOf(
                OrgTeamSummary(id = 1L, slug = "android-core", name = "Mobile Platform"),
                OrgTeamSummary(id = 2L, slug = "design-sys", name = "Design Systems"),
            )
        val users =
            listOf(
                SimpleUser(login = "octocat", avatarUrl = ""),
                SimpleUser(login = "hubot", avatarUrl = ""),
            )

        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Reviewers",
                    primaryActionLabel = "Save",
                    content =
                        LitHubTriagePickerContent.Users(
                            availableUsers = users,
                            selectedUsers = emptySet(),
                            onToggleUser = {},
                            availableTeams = teams,
                            selectedTeams = emptySet(),
                            onToggleTeam = {},
                            showTeamSections = true,
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = {},
                )
            }
        }

        // Match team by name
        composeRule.onNode(hasSetTextAction()).performTextInput("Platform")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("android-core").assertIsDisplayed()
        composeRule.onNodeWithText("design-sys").assertDoesNotExist()
        composeRule.onNodeWithText("octocat").assertDoesNotExist()

        // Clear via search clear button and match user login
        composeRule.onNodeWithContentDescription("Clear search").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput("OCTO")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("octocat").assertIsDisplayed()
        composeRule.onNodeWithText("hubot").assertDoesNotExist()
        composeRule.onNodeWithText("android-core").assertDoesNotExist()
    }

    @Test
    fun milestonesMode_filtersByTitleAndResetsQueryOnPickerKindSwitch() {
        var content by mutableStateOf<LitHubTriagePickerContent>(
            LitHubTriagePickerContent.Milestones(
                availableMilestones =
                    listOf(
                        RepoMilestone(number = 1, title = "v1.0", openIssues = 3, closedIssues = 7),
                        RepoMilestone(number = 2, title = "v2.0", openIssues = 1, closedIssues = 0),
                    ),
                selectedMilestoneNumber = null,
                onSelectMilestone = {},
            ),
        )

        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Triage",
                    primaryActionLabel = "Save",
                    content = content,
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("v2")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("v2.0").assertIsDisplayed()
        composeRule.onNodeWithText("v1.0").assertDoesNotExist()

        // Switching picker kind resets the local filter query
        composeRule.runOnIdle {
            content =
                LitHubTriagePickerContent.Labels(
                    availableLabels = listOf(RepoLabel(name = "bug", colorHex = "d73a4a")),
                    selectedLabels = emptySet(),
                    onToggleLabel = {},
                )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("bug").assertIsDisplayed()
    }

    @Test
    fun savingState_locksSwipeDismissalAndDisablesSearchField() {
        var dismissCount = 0
        composeRule.setContent {
            LitHubTheme {
                LitHubTriagePickerSheet(
                    title = "Labels",
                    primaryActionLabel = "Save",
                    content =
                        LitHubTriagePickerContent.Labels(
                            availableLabels = listOf(RepoLabel(name = "bug", colorHex = "d73a4a")),
                            selectedLabels = setOf("bug"),
                            onToggleLabel = {},
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = { dismissCount++ },
                    primaryActionEnabled = false,
                    isPrimaryActionLoading = true,
                )
            }
        }

        composeRule.onNodeWithText("Filter labels…").assertIsDisplayed()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        composeRule.onNodeWithText("bug").performTouchInput {
            swipeDown(startY = top, endY = bottom + 400f, durationMillis = 200)
        }
        composeRule.waitForIdle()

        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Labels").assertIsDisplayed()
    }

    @Test
    fun shouldInterceptDismiss_forwardsToModalBottomSheet() {
        var exitCount = 0
        composeRule.setContent {
            LitHubTheme {
                val guard =
                    rememberLitHubUnsavedDraftGuard(
                        hasUnsavedChanges = true,
                        onConfirmExit = { exitCount++ },
                        interceptSystemBack = false,
                    )
                LitHubTriagePickerSheet(
                    title = "Labels",
                    primaryActionLabel = "Save",
                    content =
                        LitHubTriagePickerContent.Labels(
                            availableLabels = listOf(RepoLabel(name = "bug", colorHex = "d73a4a")),
                            selectedLabels = setOf("bug"),
                            onToggleLabel = {},
                        ),
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    onPrimaryAction = {},
                    onDismiss = guard::requestExit,
                    shouldInterceptDismiss = { true },
                )
            }
        }

        composeRule.onNodeWithText("bug").performTouchInput {
            swipeDown(startY = top, endY = bottom + 400f, durationMillis = 200)
        }
        composeRule.waitForIdle()

        assertEquals(0, exitCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Labels").assertIsDisplayed()
    }
}
