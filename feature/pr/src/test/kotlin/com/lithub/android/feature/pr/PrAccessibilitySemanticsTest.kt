package com.lithub.android.feature.pr

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.DiffFile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.lithub.android.core.designsystem.R as DesignSystemR

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrAccessibilitySemanticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun reviewComposerOptions_exposeRadioSelectableState() {
        var selectedOption by mutableStateOf(DiffReviewSubmitOption.COMMENT)

        composeRule.setContent {
            LitHubTheme {
                UnifiedReviewComposerBottomSheet(
                    selectedOption = selectedOption,
                    summaryDraft = "",
                    pendingReview = null,
                    pendingCommentCount = 0,
                    isSubmitting = false,
                    isDiscarding = false,
                    onSelectOption = { selectedOption = it },
                    onSummaryChange = {},
                    onDismiss = {},
                    onSubmit = {},
                    onDiscardPendingReview = {},
                )
            }
        }

        val radioRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        val approveNode = composeRule.onNode(hasText("Approve") and radioRole)
        val commentNode = composeRule.onNode(hasText("Comment") and radioRole)

        commentNode.assertIsSelected()
        approveNode
            .assertIsNotSelected()
            .performClick()

        composeRule.waitForIdle()
        approveNode.assertIsSelected()
        commentNode.assertIsNotSelected()
    }

    @Test
    fun lockConversationDialog_reasonRowsExposeRadioSelectableState() {
        composeRule.setContent {
            LitHubTheme {
                LockConversationDialog(
                    isSubmitting = false,
                    onDismiss = {},
                    onConfirm = {},
                )
            }
        }

        val noReasonNode = composeRule.onNodeWithText("No reason")
        val spamNode = composeRule.onNodeWithText("Spam")

        noReasonNode
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsSelected()
        spamNode
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsNotSelected()
            .performClick()

        composeRule.waitForIdle()
        spamNode.assertIsSelected()
        noReasonNode.assertIsNotSelected()
    }

    @Test
    fun commentFullscreenComposer_writeAndPreviewTabsExposeSelectableState() {
        composeRule.setContent {
            LitHubTheme {
                CommentFullscreenComposer(
                    subtitle = "xihale/lithub #42",
                    draft = "Looks good",
                    isPosting = false,
                    onDraftChange = {},
                    onCollapse = {},
                    onSend = {},
                )
            }
        }

        val writeTab = composeRule.onNodeWithText("Write")
        val previewTab = composeRule.onNodeWithText("Preview")

        writeTab
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertIsSelected()
        previewTab
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertIsNotSelected()
            .performClick()

        composeRule.waitForIdle()
        previewTab.assertIsSelected()
        writeTab.assertIsNotSelected()
    }

    @Test
    fun diffStickyHeader_exposesCheckboxTabAndToggleSemanticsWithoutRedundantIconDescriptions() {
        var isViewed by mutableStateOf(false)
        var diffMode by mutableStateOf(DiffViewMode.UNIFIED)
        var isSelectingRange by mutableStateOf(false)
        var wrapLines by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                DiffStickyHeader(
                    file =
                        DiffFile(
                            path = "app/Main.kt",
                            fileName = "Main.kt",
                            status = "modified",
                            additions = 4,
                            deletions = 1,
                            isViewed = isViewed,
                        ),
                    fileIndex = 0,
                    totalFiles = 1,
                    viewedCount = if (isViewed) 1 else 0,
                    diffMode = diffMode,
                    wrapLines = wrapLines,
                    isSelectingRange = isSelectingRange,
                    rangeAnchorLine = null,
                    onBack = {},
                    onToggleViewed = { isViewed = !isViewed },
                    onSelectDiffMode = { diffMode = it },
                    onToggleWrap = { wrapLines = !wrapLines },
                    onToggleRangeSelect = { isSelectingRange = !isSelectingRange },
                    onCancelRangeSelect = {},
                )
            }
        }

        val viewedNode = composeRule.onNodeWithText("Viewed")
        viewedNode
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assertIsOff()
            .performClick()
        composeRule.waitForIdle()
        viewedNode.assertIsOn()

        val unifiedTab = composeRule.onNodeWithText("Unified")
        val splitTab = composeRule.onNodeWithText("Split")
        unifiedTab
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertIsSelected()
        splitTab
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertIsNotSelected()
            .performClick()
        composeRule.waitForIdle()
        splitTab.assertIsSelected()
        unifiedTab.assertIsNotSelected()

        val rangeNode = composeRule.onNodeWithText("Range")
        rangeNode.assertIsOff().performClick()
        composeRule.waitForIdle()
        rangeNode.assertIsOn()

        val wrapNode = composeRule.onNodeWithText("Wrap")
        wrapNode.assertIsOff().performClick()
        composeRule.waitForIdle()
        wrapNode.assertIsOn()

        // Decorative icons next to Range and Wrap labels must not duplicate content descriptions.
        composeRule.onNodeWithContentDescription("Select line range", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Toggle line wrap", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun collapsibleRelationshipHeader_exposesHeadingAndDisclosureSemantics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val collapsedLabel = context.getString(DesignSystemR.string.designsystem_disclosure_collapsed)
        val expandedLabel = context.getString(DesignSystemR.string.designsystem_disclosure_expanded)
        var expanded by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                CollapsibleRelationshipHeader(
                    icon = LitHubIcons.CallSplit,
                    title = "Development",
                    trailingMeta = "2 linked pull requests",
                    expanded = expanded,
                    chevronLabel = "development_chevron",
                    onToggle = { expanded = !expanded },
                )
            }
        }

        val headerNode = composeRule.onNodeWithText("Development")
        headerNode
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, collapsedLabel))
            .performClick()

        composeRule.waitForIdle()
        headerNode.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expandedLabel))
    }

    @Test
    fun relationshipsErrorStrip_exposesPoliteLiveRegion() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val errorLabel = context.getString(R.string.pr_relationships_load_error)

        composeRule.setContent {
            LitHubTheme {
                RelationshipsErrorStrip(onRetry = {})
            }
        }

        composeRule
            .onNodeWithText(errorLabel)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }
}
