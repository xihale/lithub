package com.lithub.android.feature.repo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.WorkflowDispatchInput
import com.lithub.android.core.model.WorkflowDispatchInputType
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoCodeTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codeBreadcrumbBar_rootAndIntermediateSegmentsAreAtLeast48dpAndNonOverlapping() {
        val selectedPaths = mutableListOf<String>()

        composeRule.setContent {
            LitHubTheme {
                CodeBreadcrumbBar(
                    repoName = "lithub",
                    currentPath = "feature/repo/RepoCodeScreen.kt",
                    isFile = true,
                    onSelectPath = { selectedPaths += it },
                )
            }
        }

        val rootNode = composeRule.onNodeWithText("lithub")
        val featureNode = composeRule.onNodeWithText("feature")
        val repoNode = composeRule.onNodeWithText("repo")

        rootNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        featureNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        repoNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "Root breadcrumb and first directory segment must not overlap",
            rootNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(featureNode.fetchSemanticsNode().touchBoundsInRoot),
        )
        assertFalse(
            "Adjacent directory breadcrumb segments must not overlap",
            featureNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(repoNode.fetchSemanticsNode().touchBoundsInRoot),
        )

        rootNode.performClick()
        featureNode.performClick()
        repoNode.performClick()

        assertEquals(listOf("", "feature", "feature/repo"), selectedPaths)
    }

    @Test
    fun triageActionChip_isAtLeast48dpAndInvokesClick() {
        var clicks = 0

        composeRule.setContent {
            LitHubTheme {
                TriageActionChip(
                    icon = LitHubIcons.LocalOffer,
                    label = "Labels",
                    active = false,
                    enabled = true,
                    onClick = { clicks++ },
                )
            }
        }

        composeRule
            .onNodeWithText("Labels")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun actionsFilterClearButton_isAtLeast48dpAndInvokesClick() {
        var clearClicks = 0

        composeRule.setContent {
            LitHubTheme {
                RepoActionsScreen(
                    repoFullName = "xihale/lithub",
                    defaultBranch = "main",
                    activeBranch = "main",
                    canManageActions = false,
                    state =
                        RepoActionsSheetState(
                            hasLoaded = true,
                            statusFilter = "failure",
                        ),
                    onRetry = {},
                    onRefresh = {},
                    onClearFilters = { clearClicks++ },
                    onOpenRun = {},
                    onOpenJobLogs = {},
                    onRetryJobs = {},
                    onRetryJobLogs = {},
                    onCopyLogs = {},
                    onOpenUrl = {},
                    onCancelRun = {},
                    onRerunAll = {},
                    onRerunFailedJobs = {},
                    onOpenDispatchSheet = {},
                    onDismissDispatchSheet = {},
                    onRetryWorkflows = {},
                    onDispatchWorkflow = { _, _, _ -> },
                    onNavigateUp = {},
                )
            }
        }

        val clearNode =
            composeRule
                .onNodeWithText("Clear")
                .performScrollTo()
        val clearTouchBounds = clearNode.fetchSemanticsNode().touchBoundsInRoot
        with(composeRule.density) {
            assertTrue(
                "Expected Clear chip touch width >= 48.dp, was ${clearTouchBounds.width.toDp()}",
                clearTouchBounds.width.toDp() >= 48.dp,
            )
            assertTrue(
                "Expected Clear chip touch height >= 48.dp, was ${clearTouchBounds.height.toDp()}",
                clearTouchBounds.height.toDp() >= 48.dp,
            )
        }
        clearNode.performClick()

        assertEquals(1, clearClicks)
    }

    @Test
    fun dispatchBooleanInputField_exposesSingleSwitchRoleAndTogglesOnLabelTap() {
        var values by mutableStateOf(mapOf("dry_run" to "false"))
        var enabled by mutableStateOf(true)

        composeRule.setContent {
            LitHubTheme {
                DispatchWorkflowInputsSection(
                    inputsState =
                        DispatchWorkflowInputsState(
                            hasWorkflowDispatchTrigger = true,
                            inputs =
                                persistentListOf(
                                    WorkflowDispatchInput(
                                        key = "dry_run",
                                        description = "Run without publishing",
                                        type = WorkflowDispatchInputType.BOOLEAN,
                                    ),
                                ),
                        ),
                    values = values,
                    validationErrors = emptyMap(),
                    enabled = enabled,
                    onValueChange = { key, value -> values = values + (key to value) },
                    onRetry = {},
                    onViewWorkflowYaml = {},
                )
            }
        }

        val toggleRow = composeRule.onNodeWithText("dry_run")
        toggleRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))

        toggleRow.performClick()
        composeRule.waitForIdle()
        assertEquals("true", values["dry_run"])
        toggleRow.assertIsOn()

        enabled = false
        composeRule.waitForIdle()
        toggleRow.assertIsNotEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals("true", values["dry_run"])
    }

    @Test
    fun releaseComposerSheet_togglesExposeMergedSwitchRoleAndRespectSavingState() {
        var isSaving by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                ReleaseComposerSheet(
                    editingRelease = null,
                    isSaving = isSaving,
                    isGeneratingNotes = false,
                    onGenerateNotes = { _, _ -> },
                    onSave = { _, _, _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        val draftRow = composeRule.onNodeWithText("Save as draft").performScrollTo()
        val prereleaseRow = composeRule.onNodeWithText("Mark as pre-release").performScrollTo()

        draftRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        prereleaseRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))

        draftRow.performClick()
        prereleaseRow.performClick()
        composeRule.waitForIdle()
        draftRow.assertIsOn()
        prereleaseRow.assertIsOn()

        isSaving = true
        composeRule.waitForIdle()
        draftRow.assertIsNotEnabled().performClick()
        prereleaseRow.assertIsNotEnabled().performClick()
        composeRule.waitForIdle()
        draftRow.assertIsOn()
        prereleaseRow.assertIsOn()
    }

    @Test
    fun prComposerDraftToggle_exposesMergedSwitchRoleAndTogglesOnLabelTap() {
        composeRule.setContent {
            LitHubTheme {
                RepoPullRequestsScreen(
                    owner = "xihale",
                    repoName = "lithub",
                    defaultBranch = "main",
                    activeBranch = "feat/switch",
                    state =
                        RepoPullRequestsSheetState(
                            isComposerOpen = true,
                            initialBaseBranch = "main",
                            initialHeadBranch = "feat/switch",
                        ),
                    onSelectFilter = {},
                    onRetry = {},
                    onRefresh = {},
                    onOpenPr = { _, _ -> },
                    onOpenComposer = {},
                    onDismissComposer = {},
                    onRetryBranches = {},
                    onCreatePullRequest = { _, _, _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        val draftRow = composeRule.onNodeWithText("Create as draft").performScrollTo()
        draftRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))

        draftRow.performClick()
        composeRule.waitForIdle()
        draftRow.assertIsOn()
    }

    @Test
    fun blameToggleButton_preserves48dpTouchTargetAndToggleSemantics() {
        var active by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                BlameToggleButton(
                    active = active,
                    onToggle = { active = !active },
                )
            }
        }

        val blameNode = composeRule.onNodeWithText("Blame")
        blameNode
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assertIsOff()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(active)
        blameNode.assertIsOn()
    }
}
