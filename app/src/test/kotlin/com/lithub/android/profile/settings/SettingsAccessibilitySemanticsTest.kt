package com.lithub.android.profile.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsAccessibilitySemanticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun settingsToggleRow_exposesSwitchToggleableStateAndSingleFocusStop() {
        var checked by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                SettingsToggleRow(
                    icon = LitHubIcons.Close,
                    title = "Background sync",
                    subtitle = "Refresh notifications periodically",
                    checked = checked,
                    onCheckedChange = { checked = it },
                )
            }
        }

        // Single toggleable node: row owns toggleable semantics and child Switch is decorative.
        assertEquals(1, composeRule.onAllNodes(isToggleable()).fetchSemanticsNodes().size)

        val rowNode = composeRule.onNodeWithText("Background sync")
        rowNode
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertIsOff()
            .performClick()

        composeRule.waitForIdle()
        rowNode
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
            .assertIsOn()
    }

    @Test
    fun settingsChoiceRow_exposesRadioSelectableState() {
        var selectedTheme by mutableStateOf("System")

        composeRule.setContent {
            LitHubTheme {
                Column {
                    SettingsChoiceRow(
                        title = "System",
                        selected = selectedTheme == "System",
                        onClick = { selectedTheme = "System" },
                    )
                    SettingsChoiceRow(
                        title = "Dark",
                        selected = selectedTheme == "Dark",
                        onClick = { selectedTheme = "Dark" },
                    )
                }
            }
        }

        val systemNode = composeRule.onNodeWithText("System")
        val darkNode = composeRule.onNodeWithText("Dark")

        systemNode
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsSelected()
        darkNode
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsNotSelected()
            .performClick()

        composeRule.waitForIdle()
        systemNode.assertIsNotSelected()
        darkNode.assertIsSelected()
    }

    @Test
    fun previewSurfaceChip_exposesRadioSelectableState() {
        var previewDark by mutableStateOf(true)

        composeRule.setContent {
            LitHubTheme {
                Column {
                    PreviewSurfaceChip(
                        label = "Dark",
                        selected = previewDark,
                        onClick = { previewDark = true },
                    )
                    PreviewSurfaceChip(
                        label = "Light",
                        selected = !previewDark,
                        onClick = { previewDark = false },
                    )
                }
            }
        }

        val darkChip = composeRule.onNodeWithText("Dark")
        val lightChip = composeRule.onNodeWithText("Light")

        darkChip
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsSelected()
        lightChip
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsNotSelected()
            .performClick()

        composeRule.waitForIdle()
        darkChip.assertIsNotSelected()
        lightChip.assertIsSelected()
    }
}
