package com.lithub.android.profile

import android.app.Application
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.UserStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.temporal.ChronoUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class UserStatusSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun userStatusSheet_activeFutureExpiration_preservesExpiresAtAndStartsClean() {
        val futureExpiresAt = Instant.now().plus(FUTURE_DAYS, ChronoUnit.DAYS).toString()
        var savedExpiresAt: String? = null
        var savedMessage: String? = null
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                UserStatusSheet(
                    currentStatus =
                        UserStatus(
                            emoji = "💻",
                            message = "Focus",
                            expiresAt = futureExpiresAt,
                        ),
                    isSaving = false,
                    errorMessage = null,
                    onSave = { _, message, _, expiresAt ->
                        savedMessage = message
                        savedExpiresAt = expiresAt
                    },
                    onClear = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule
            .onNodeWithText("Keep current")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsSelected()
        composeRule.onNodeWithText("Never").assertIsNotSelected()

        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput(" mode")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        assertEquals("Focus mode", savedMessage)
        assertEquals(futureExpiresAt, savedExpiresAt)
        assertEquals(0, dismissCount)
    }

    @Test
    fun userStatusSheet_activeFutureExpiration_cleanDragDismissesWithoutPrompt() {
        val futureExpiresAt = Instant.now().plus(FUTURE_DAYS, ChronoUnit.DAYS).toString()
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                UserStatusSheet(
                    currentStatus = UserStatus(emoji = "💻", message = "Focus", expiresAt = futureExpiresAt),
                    isSaving = false,
                    errorMessage = null,
                    onSave = { _, _, _, _ -> },
                    onClear = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit status").performTouchInput {
            swipeDown(startY = top, endY = top + DRAG_DISTANCE_PX, durationMillis = DRAG_DURATION_MS)
        }
        composeRule.waitForIdle()

        assertEquals(1, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun userStatusSheet_selectingNever_marksDirtyAndClearsExpirationOnSave() {
        val futureExpiresAt = Instant.now().plus(FUTURE_DAYS, ChronoUnit.DAYS).toString()
        var savedExpiresAt: String? = "sentinel"
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                UserStatusSheet(
                    currentStatus = UserStatus(emoji = "💻", message = "Focus", expiresAt = futureExpiresAt),
                    isSaving = false,
                    errorMessage = null,
                    onSave = { _, _, _, expiresAt -> savedExpiresAt = expiresAt },
                    onClear = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Never").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Edit status").performTouchInput {
            swipeDown(startY = top, endY = top + DRAG_DISTANCE_PX, durationMillis = DRAG_DURATION_MS)
        }
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
        assertNull(savedExpiresAt)
    }

    @Test
    fun userStatusSheet_selectingRelativePreset_computesNewFutureExpiration() {
        val futureExpiresAt = Instant.now().plus(FUTURE_DAYS, ChronoUnit.DAYS).toString()
        var savedExpiresAt: String? = null
        val beforeSave = Instant.now()

        composeRule.setContent {
            LitHubTheme {
                UserStatusSheet(
                    currentStatus = UserStatus(emoji = "💻", message = "Focus", expiresAt = futureExpiresAt),
                    isSaving = false,
                    errorMessage = null,
                    onSave = { _, _, _, expiresAt -> savedExpiresAt = expiresAt },
                    onClear = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("In 1 hour").performScrollTo().performClick()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        assertNotNull(savedExpiresAt)
        assertNotEquals(futureExpiresAt, savedExpiresAt)
        val parsed = Instant.parse(savedExpiresAt)
        assertTrue(parsed.isAfter(beforeSave.plus(FIFTY_NINE_MINUTES, ChronoUnit.MINUTES)))
    }

    @Test
    fun userStatusSheet_pastExpiration_fallsBackToNeverAndHidesKeepCurrent() {
        var savedExpiresAt: String? = "sentinel"

        composeRule.setContent {
            LitHubTheme {
                UserStatusSheet(
                    currentStatus =
                        UserStatus(
                            emoji = "💻",
                            message = "Expired",
                            expiresAt = "2020-01-01T00:00:00Z",
                        ),
                    isSaving = false,
                    errorMessage = null,
                    onSave = { _, _, _, expiresAt -> savedExpiresAt = expiresAt },
                    onClear = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Keep current").assertDoesNotExist()
        composeRule.onNodeWithText("Never").performScrollTo().assertIsSelected()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        assertNull(savedExpiresAt)
    }

    @Test
    fun userStatusSheet_customUnicodeEmoji_rendersSelectedAndSupportsToggleOffAndBackOn() {
        val savedEmojis = mutableListOf<String?>()

        composeRule.setContent {
            LitHubTheme {
                UserStatusSheet(
                    currentStatus = UserStatus(emoji = "🎉", message = "Shipped"),
                    isSaving = false,
                    errorMessage = null,
                    onSave = { emoji, _, _, _ -> savedEmojis += emoji },
                    onClear = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.waitForIdle()
        val customEmojiNode =
            composeRule
                .onNodeWithText("🎉")
                .assertIsDisplayed()
                .assertIsSelected()
                .assertWidthIsAtLeast(TOUCH_TARGET_DP.dp)
                .assertHeightIsAtLeast(TOUCH_TARGET_DP.dp)

        customEmojiNode.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("🎉").assertIsDisplayed().assertIsNotSelected()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("🎉").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("🎉").assertIsSelected()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(null, "🎉"), savedEmojis)
    }

    @Test
    fun userStatusSheet_shortcodeEmoji_rendersWithin48dpRadioButtonTarget() {
        var savedEmoji: String? = null

        composeRule.setContent {
            LitHubTheme {
                UserStatusSheet(
                    currentStatus = UserStatus(emoji = ":octocat:", message = "Octo"),
                    isSaving = false,
                    errorMessage = null,
                    onSave = { emoji, _, _, _ -> savedEmoji = emoji },
                    onClear = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule
            .onNodeWithText(":octocat:")
            .assertIsDisplayed()
            .assertIsSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertWidthIsAtLeast(TOUCH_TARGET_DP.dp)
            .assertHeightIsAtLeast(TOUCH_TARGET_DP.dp)

        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
        assertEquals(":octocat:", savedEmoji)
    }

    private companion object {
        const val FUTURE_DAYS = 2L
        const val FIFTY_NINE_MINUTES = 59L
        const val DRAG_DISTANCE_PX = 600f
        const val DRAG_DURATION_MS = 200L
        const val TOUCH_TARGET_DP = 48
    }
}
