package com.lithub.android.core.designsystem.component

import android.content.Context
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubLineWrapToggleButtonTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun SemanticsNodeInteraction.assertTouchTargetAtLeast48dp(): SemanticsNodeInteraction {
        val touchBounds = fetchSemanticsNode().touchBoundsInRoot
        with(composeRule.density) {
            assertTrue(
                "Touch target width (${touchBounds.width.toDp()}) must be >= 48dp",
                touchBounds.width.toDp() >= 48.dp,
            )
            assertTrue(
                "Touch target height (${touchBounds.height.toDp()}) must be >= 48dp",
                touchBounds.height.toDp() >= 48.dp,
            )
        }
        return this
    }

    @Test
    fun iconOnlyVariant_exposesToggleableStateRoleDescriptionsClickAnd48dpTouchTarget() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val enableCd = context.getString(R.string.designsystem_line_wrap_enable_cd)
        val disableCd = context.getString(R.string.designsystem_line_wrap_disable_cd)
        var wrapped by mutableStateOf(false)
        var clicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubLineWrapToggleButton(
                    wrapped = wrapped,
                    onToggle = {
                        clicks++
                        wrapped = !wrapped
                    },
                )
            }
        }

        val offNode = composeRule.onNodeWithContentDescription(enableCd)
        offNode
            .assertTouchTargetAtLeast48dp()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertIsOff()
            .performClick()

        composeRule.waitForIdle()
        assertEquals(1, clicks)

        val onNode = composeRule.onNodeWithContentDescription(disableCd)
        onNode
            .assertTouchTargetAtLeast48dp()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertIsOn()
            .performClick()

        composeRule.waitForIdle()
        assertEquals(2, clicks)
        composeRule.onNodeWithContentDescription(enableCd).assertIsOff()
    }

    @Test
    fun iconOnlyVariant_withCompactIconSize_preserves48dpTouchTarget() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val enableCd = context.getString(R.string.designsystem_line_wrap_enable_cd)

        composeRule.setContent {
            LitHubTheme {
                LitHubLineWrapToggleButton(
                    wrapped = false,
                    onToggle = {},
                    iconSize = 17.dp,
                )
            }
        }

        composeRule
            .onNodeWithContentDescription(enableCd)
            .assertTouchTargetAtLeast48dp()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertIsOff()
    }

    @Test
    fun iconOnlyVariant_usesPrimaryContainerAndPrimaryWhenActive_andOnSurfaceVariantWhenInactive() {
        lateinit var activeColors: IconButtonColors
        lateinit var inactiveColors: IconButtonColors
        var expectedPrimaryContainer = Color.Unspecified
        var expectedPrimary = Color.Unspecified
        var expectedOnSurfaceVariant = Color.Unspecified

        composeRule.setContent {
            LitHubTheme {
                expectedPrimaryContainer = MaterialTheme.colorScheme.primaryContainer
                expectedPrimary = MaterialTheme.colorScheme.primary
                expectedOnSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
                activeColors = lineWrapToggleIconButtonColors(wrapped = true)
                inactiveColors = lineWrapToggleIconButtonColors(wrapped = false)
            }
        }

        composeRule.waitForIdle()

        assertEquals(expectedPrimaryContainer, activeColors.containerColor)
        assertEquals(expectedPrimary, activeColors.contentColor)
        assertEquals(Color.Transparent, inactiveColors.containerColor)
        assertEquals(expectedOnSurfaceVariant, inactiveColors.contentColor)
    }

    @Test
    fun labeledVariant_exposesToggleableStateRoleLabelClickAnd48dpTouchTargetWithoutDuplicateIconCd() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val label = context.getString(R.string.designsystem_line_wrap_label)
        val enableCd = context.getString(R.string.designsystem_line_wrap_enable_cd)
        val disableCd = context.getString(R.string.designsystem_line_wrap_disable_cd)
        var wrapped by mutableStateOf(false)
        var clicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubLineWrapLabeledToggleButton(
                    wrapped = wrapped,
                    onToggle = {
                        clicks++
                        wrapped = !wrapped
                    },
                )
            }
        }

        val node = composeRule.onNodeWithText(label)
        node
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertIsOff()
            .performClick()

        composeRule.waitForIdle()
        assertEquals(1, clicks)
        node.assertIsOn()

        // Decorative icon inside the labeled variant must not add duplicate content descriptions.
        composeRule.onNodeWithContentDescription(enableCd, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(disableCd, useUnmergedTree = true).assertDoesNotExist()
    }
}
