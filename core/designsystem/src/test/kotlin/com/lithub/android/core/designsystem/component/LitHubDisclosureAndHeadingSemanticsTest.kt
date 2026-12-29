package com.lithub.android.core.designsystem.component

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubDisclosureAndHeadingSemanticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun litHubZenDisclosureRow_exposesButtonRoleStateDescriptionAndNullChevronDescription() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val collapsedLabel = context.getString(R.string.designsystem_disclosure_collapsed)
        val expandedLabel = context.getString(R.string.designsystem_disclosure_expanded)
        var expanded by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                LitHubZenDisclosureRow(
                    label = "Older notifications",
                    expanded = expanded,
                    onToggle = { expanded = !expanded },
                    countText = "4",
                    showCountInZen = true,
                )
            }
        }

        val rowNode = composeRule.onNodeWithText("Older notifications")
        rowNode
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, collapsedLabel))

        composeRule
            .onAllNodesWithContentDescription("Expand", useUnmergedTree = true)
            .assertCountEquals(0)
        composeRule
            .onAllNodesWithContentDescription("Collapse", useUnmergedTree = true)
            .assertCountEquals(0)

        rowNode.performClick()
        composeRule.waitForIdle()

        rowNode
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expandedLabel))
    }

    @Test
    fun litHubHeading_exposesHeadingSemantics() {
        composeRule.setContent {
            LitHubTheme {
                Text(
                    text = "Edit profile",
                    modifier = Modifier.litHubHeading(),
                )
            }
        }

        composeRule
            .onNodeWithText("Edit profile")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }
}
