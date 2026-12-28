package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubInputsAndOverlaysTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun outlinedTextField_textFieldStateOverload_enforcesInputTransformation() {
        composeRule.setContent {
            LitHubTheme {
                val state = rememberTextFieldState(initialText = "")
                LitHubOutlinedTextField(
                    state = state,
                    modifier = Modifier.testTag("filter-name"),
                    inputTransformation = InputTransformation.maxLengthReject(5),
                    label = { Text("Filter name") },
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
            }
        }

        composeRule.onNodeWithTag("filter-name").performTextInput("abcde")
        composeRule.onNodeWithTag("filter-name").assertTextEquals("Filter name", "abcde")

        // Exceeding maxLengthReject(5) is rejected by the inputTransformation
        composeRule.onNodeWithTag("filter-name").performTextInput("f")
        composeRule.onNodeWithTag("filter-name").assertTextEquals("Filter name", "abcde")
    }

    @Test
    fun dropdownMenuItem_supportsSelectedAndSecondaryItems() {
        var clickedItem = ""

        composeRule.setContent {
            LitHubTheme {
                LitHubDropdownMenu(
                    expanded = true,
                    onDismissRequest = {},
                ) {
                    LitHubDropdownMenuItem(
                        text = "None",
                        secondary = true,
                        onClick = { clickedItem = "none" },
                    )
                    LitHubDropdownMenuItem(
                        text = "Production",
                        selected = true,
                        onClick = { clickedItem = "prod" },
                    )
                }
            }
        }

        composeRule.onNodeWithText("None").assertIsDisplayed()
        composeRule.onNodeWithText("Production").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("prod", clickedItem)
    }
}
