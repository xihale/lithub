package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubHeaderSemanticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun litHubScreenHeader_exposesHeadingSemanticsOnTitleOnly() {
        composeRule.setContent {
            LitHubTheme {
                LitHubScreenHeader(
                    title = "Today",
                    subtitle = "3 open pull requests",
                )
            }
        }

        composeRule
            .onNodeWithText("Today")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule
            .onNodeWithText("3 open pull requests")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Heading))
    }

    @Test
    fun litHubSectionHeader_exposesHeadingSemanticsOnTitle() {
        composeRule.setContent {
            LitHubTheme {
                Column {
                    LitHubSectionHeader(title = "Repositories")
                }
            }
        }

        composeRule
            .onNodeWithText("Repositories")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }
}
