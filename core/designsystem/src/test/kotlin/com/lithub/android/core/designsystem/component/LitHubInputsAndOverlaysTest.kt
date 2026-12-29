package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.ThemeContrast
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

    @Test
    fun searchField_submitsOnImeSearchAndClearsWith48dpButton() {
        var query by mutableStateOf("")
        var submitCount = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search items",
                    onSearch = { submitCount++ },
                    modifier = Modifier.testTag("search-field"),
                )
            }
        }

        composeRule.onNodeWithText("Search items").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Clear search").assertDoesNotExist()

        composeRule.onNodeWithTag("search-field").performClick()
        composeRule.onNodeWithText("Search items").performTextInput("kotlin")
        composeRule.waitForIdle()

        assertEquals("kotlin", query)
        composeRule.onNodeWithText("kotlin").performImeAction()
        composeRule.waitForIdle()
        assertEquals(1, submitCount)

        composeRule
            .onNodeWithContentDescription("Clear search")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertEquals("", query)
        composeRule.onNodeWithContentDescription("Clear search").assertDoesNotExist()
    }

    @Test
    fun searchField_nullOnSearch_handlesImeSearchAndContrastThemes() {
        var contrast by mutableStateOf(ThemeContrast.STANDARD)
        var query by mutableStateOf("repo")

        composeRule.setContent {
            LitHubTheme(themeContrast = contrast) {
                LitHubSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Filter list",
                )
            }
        }

        composeRule.onNodeWithText("repo").assertIsDisplayed().performImeAction()
        composeRule.waitForIdle()
        assertEquals("repo", query)

        composeRule.runOnIdle { contrast = ThemeContrast.MEDIUM }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("repo").assertIsDisplayed()

        composeRule.runOnIdle { contrast = ThemeContrast.HIGH }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("repo").assertIsDisplayed()
    }

    @Test
    fun searchField_disabled_ignoresInputAndClearClicks() {
        var query by mutableStateOf("kotlin")
        var clearClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search items",
                    enabled = false,
                    onClear = { clearClicks++ },
                    modifier = Modifier.testTag("disabled-search-field"),
                )
            }
        }

        composeRule.onNodeWithText("kotlin").assertIsDisplayed().assertIsNotEnabled()
        composeRule
            .onNodeWithContentDescription("Clear search")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(0, clearClicks)
        assertEquals("kotlin", query)
    }
}
