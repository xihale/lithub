package com.lithub.android.feature.repo

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.IssueFormCheckboxOption
import com.lithub.android.core.model.IssueFormElement
import com.lithub.android.core.model.IssueFormValues
import com.lithub.android.core.model.IssueTemplate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoIssueComposerSemanticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleYamlForm(): IssueTemplate.YamlForm =
        IssueTemplate.YamlForm(
            id = "bug-report",
            fileName = "bug_report.yml",
            path = ".github/ISSUE_TEMPLATE/bug_report.yml",
            name = "Bug Report",
            description = "Report a bug",
            elements =
                listOf(
                    IssueFormElement.Checkboxes(
                        fieldKey = "checks",
                        id = "checks",
                        label = "Checklist",
                        description = "Confirm before submitting",
                        options =
                            listOf(
                                IssueFormCheckboxOption(label = "Searched existing issues", required = true),
                                IssueFormCheckboxOption(label = "Reproduced on latest build", required = false),
                            ),
                    ),
                ),
        )

    @Test
    fun yamlFormCheckboxesField_exposesSingleToggleableNodePerOptionWithCheckboxRole() {
        var values by mutableStateOf(IssueFormValues())

        composeRule.setContent {
            LitHubTheme {
                YamlIssueFormBody(
                    form = sampleYamlForm(),
                    values = values,
                    validationErrors = emptySet(),
                    validationAttempt = 0,
                    enabled = true,
                    onOpenUrl = {},
                    onUserClick = {},
                    onValuesChange = { updated, _ -> values = updated },
                )
            }
        }

        // Single toggleable focus stop per option: row owns toggleable semantics and child Checkbox is decorative.
        assertEquals(2, composeRule.onAllNodes(isToggleable()).fetchSemanticsNodes().size)

        val firstOption = composeRule.onNodeWithText("Searched existing issues *")
        firstOption
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assertIsOff()
            .performClick()

        composeRule.waitForIdle()
        firstOption
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
            .assertIsOn()
        assertEquals(setOf(0), values.checkboxSelections["checks"])
    }

    @Test
    fun yamlIssueFormBody_exposesPoliteLiveRegionOnValidationErrors() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bannerError = context.getString(R.string.repo_issue_composer_required_fields_error)
        val checkboxError = context.getString(R.string.repo_issue_composer_check_required_error)

        composeRule.setContent {
            LitHubTheme {
                YamlIssueFormBody(
                    form = sampleYamlForm(),
                    values = IssueFormValues(),
                    validationErrors = setOf("checks"),
                    validationAttempt = 0,
                    enabled = true,
                    onOpenUrl = {},
                    onUserClick = {},
                    onValuesChange = { _, _ -> },
                )
            }
        }

        composeRule
            .onNodeWithText(bannerError)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        composeRule
            .onNodeWithText(checkboxError)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }
}
