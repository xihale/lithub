package com.lithub.android.core.designsystem.component

import android.content.Context
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubMarkdownSemanticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun litHubMarkdown_exposesHeadingSemanticsOnAllHeadingLevels() {
        val markdown =
            """
            # Heading One

            ## Heading Two

            ### Heading Three

            #### Heading Four

            ##### Heading Five

            ###### Heading Six

            Setext One
            ===

            Setext Two
            ---

            Regular paragraph
            """.trimIndent()

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdown(markdown = markdown)
            }
        }

        val headings =
            listOf(
                "Heading One",
                "Heading Two",
                "Heading Three",
                "Heading Four",
                "Heading Five",
                "Heading Six",
                "Setext One",
                "Setext Two",
            )
        headings.forEach { headingText ->
            composeRule
                .onNodeWithText(headingText)
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        }
        composeRule
            .onNodeWithText("Regular paragraph")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Heading))
    }

    @Test
    fun litHubMarkdown_readOnlyTaskCheckboxesExposeLocalizedStateDescription() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val checkedLabel = context.getString(R.string.designsystem_markdown_checkbox_checked)
        val uncheckedLabel = context.getString(R.string.designsystem_markdown_checkbox_unchecked)

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdown(
                    markdown = "- [x] Completed task\n- [ ] Pending task",
                    onTaskCheckboxToggle = null,
                )
            }
        }

        composeRule.onAllNodes(isToggleable()).assertCountEquals(0)
        composeRule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, checkedLabel))
            .assertExists()
        composeRule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, uncheckedLabel))
            .assertExists()
    }

    @Test
    fun litHubMarkdown_interactiveTaskCheckboxesKeepToggleableBehavior() {
        var toggledEvent: Pair<Int, Boolean>? = null

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdown(
                    markdown = "- [x] Completed task\n- [ ] Pending task",
                    onTaskCheckboxToggle = { index, nextChecked ->
                        toggledEvent = index to nextChecked
                    },
                )
            }
        }

        val checkboxes = composeRule.onAllNodes(isToggleable())
        checkboxes.assertCountEquals(2)
        checkboxes[1].performClick()
        composeRule.waitForIdle()
        assertEquals(1 to true, toggledEvent)
    }

    @Test
    fun litHubMarkdown_detailsHeaderExposesButtonRoleAndStateDescription() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val collapsedLabel = context.getString(R.string.designsystem_markdown_details_collapsed)
        val expandedLabel = context.getString(R.string.designsystem_markdown_details_expanded)

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdown(
                    markdown = "<details><summary>Release details</summary>\n\nExpanded content\n</details>",
                )
            }
        }

        val headerNode = composeRule.onNodeWithText("Release details")
        headerNode
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, collapsedLabel))
            .performClick()

        composeRule.waitForIdle()
        headerNode
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expandedLabel))
        composeRule.onNodeWithText("Expanded content").assertIsDisplayed()
    }

    @Test
    fun litHubMarkdown_alertCardOmitsDuplicateIconContentDescription() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val noteLabel = context.getString(R.string.designsystem_markdown_alert_note)

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdown(
                    markdown = "> [!NOTE]\n> Helpful context",
                )
            }
        }

        composeRule.onNodeWithText(noteLabel).assertIsDisplayed()
        composeRule
            .onAllNodesWithContentDescription(noteLabel, useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun litHubMarkdown_codeBlockCopyConfirmationUsesPoliteLiveRegionWithoutDuplicateIconLabel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val copyCodeLabel = context.getString(R.string.designsystem_markdown_copy_code)
        val copiedLabel = context.getString(R.string.designsystem_markdown_copied)

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdown(
                    markdown = "```kotlin\nval answer = 42\n```",
                )
            }
        }

        composeRule.onNodeWithContentDescription(copyCodeLabel).performClick()
        composeRule.waitForIdle()

        composeRule
            .onNodeWithText(copiedLabel)
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        composeRule
            .onAllNodesWithContentDescription(copiedLabel, useUnmergedTree = true)
            .assertCountEquals(0)
    }
}
