package com.lithub.android.feature.repo

import android.content.Context
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.WorkflowDispatchInput
import com.lithub.android.core.model.WorkflowDispatchInputError
import com.lithub.android.core.model.WorkflowDispatchInputType
import kotlinx.collections.immutable.toImmutableList
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoDisclosureAndHeadingSemanticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun branchTagSwitcherSheet_exposesHeadingSemanticsOnTitle() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val title = context.getString(R.string.repo_switch_branch_or_tag)

        composeRule.setContent {
            LitHubTheme {
                BranchTagSwitcherSheet(
                    state = RepoBranchSheetState(),
                    activeBranch = "main",
                    defaultBranch = "main",
                    onSelectTab = {},
                    onSelectRef = {},
                    onRetry = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule
            .onNodeWithText(title)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun dispatchWorkflowInputsSection_exposesPoliteLiveRegionOnValidationErrors() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val requiredError = context.getString(R.string.repo_dispatch_input_required_error)
        val numberError = context.getString(R.string.repo_dispatch_input_number_error)

        val inputs =
            listOf(
                WorkflowDispatchInput(
                    key = "retries",
                    description = "Retry count",
                    required = true,
                    type = WorkflowDispatchInputType.NUMBER,
                ),
                WorkflowDispatchInput(
                    key = "env",
                    description = "Target environment",
                    required = true,
                    type = WorkflowDispatchInputType.CHOICE,
                    options = listOf("staging", "production"),
                ),
            )

        composeRule.setContent {
            LitHubTheme {
                DispatchWorkflowInputsSection(
                    inputsState =
                        DispatchWorkflowInputsState(
                            inputs = inputs.toImmutableList(),
                            isLoading = false,
                        ),
                    values = mapOf("retries" to "abc", "env" to ""),
                    validationErrors =
                        mapOf(
                            "retries" to WorkflowDispatchInputError.INVALID_NUMBER,
                            "env" to WorkflowDispatchInputError.REQUIRED,
                        ),
                    enabled = true,
                    onValueChange = { _, _ -> },
                    onRetry = {},
                    onViewWorkflowYaml = {},
                )
            }
        }

        composeRule
            .onNodeWithText(numberError)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        composeRule
            .onNodeWithText(requiredError)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }
}
