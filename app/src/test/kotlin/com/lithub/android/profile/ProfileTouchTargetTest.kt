package com.lithub.android.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.UserStatus
import com.lithub.android.feature.user.ProfileHeroHeader
import com.lithub.android.profile.settings.WorkingHoursDayChip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProfileTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun accountSwitcherTrigger_isAtLeast48dpAndInvokesClick() {
        var switcherClicks = 0

        composeRule.setContent {
            LitHubTheme {
                AccountSwitcherTrigger(
                    accountCount = 1,
                    onClick = { switcherClicks++ },
                )
            }
        }

        composeRule
            .onNodeWithText("Switch")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, switcherClicks)
    }

    @Test
    fun profileRepositoriesSeeAllAction_isAtLeast48dpAndInvokesClick() {
        var clicks = 0

        composeRule.setContent {
            LitHubTheme {
                ProfileRepositoriesSeeAllAction(
                    publicRepos = 12,
                    onClick = { clicks++ },
                )
            }
        }

        composeRule
            .onNodeWithText("All 12")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun starredReposRow_isAtLeast48dpAndInvokesClick() {
        var clicks = 0

        composeRule.setContent {
            LitHubTheme {
                StarredReposRow(onClick = { clicks++ })
            }
        }

        composeRule
            .onNodeWithText("Starred repositories")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun workingHoursDayChips_areAtLeast48dpTallAndFitSevenInNarrowRow() {
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val toggled = mutableListOf<String>()

        composeRule.setContent {
            LitHubTheme {
                Row(
                    modifier = Modifier.width(320.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    labels.forEachIndexed { index, label ->
                        WorkingHoursDayChip(
                            label = label,
                            selected = index < 5,
                            onClick = { toggled += label },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        val maxWidthPx = with(composeRule.density) { 320.dp.toPx() }
        val firstBounds = composeRule.onNodeWithText("Mon").fetchSemanticsNode().boundsInRoot
        labels.forEach { label ->
            val node = composeRule.onNodeWithText(label)
            node.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            val bounds = node.fetchSemanticsNode().boundsInRoot
            assertEquals("All 7 day chips must stay on a single row", firstBounds.top, bounds.top, 1f)
            assertTrue("Chip $label must not overflow 320dp row", bounds.right <= maxWidthPx + 1f)
        }

        composeRule.onNodeWithText("Sat").performClick()
        assertEquals(listOf("Sat"), toggled)
    }

    @Test
    fun profileHeroHeader_statusStripAndEditProfile_areAtLeast48dpAndRenderStatus() {
        var statusClicks = 0
        var editClicks = 0

        composeRule.setContent {
            LitHubTheme {
                ProfileHeroHeader(
                    login = "arivera",
                    name = "Alex Rivera",
                    avatarUrl = "",
                    bio = "Building calm mobile tools",
                    company = "LitHub Labs",
                    location = "San Francisco",
                    blog = "https://arivera.dev",
                    createdAt = "2021-01-01T00:00:00Z",
                    followers = 10,
                    following = 5,
                    status =
                        UserStatus(
                            emoji = "💻",
                            message = "Deep focus on v2.4",
                            indicatesLimitedAvailability = true,
                        ),
                    onStatusClick = { statusClicks++ },
                    onEditProfileClick = { editClicks++ },
                    onOpenUrl = {},
                    onOpenFollowers = {},
                    onOpenFollowing = {},
                )
            }
        }

        composeRule
            .onNodeWithText("Deep focus on v2.4")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule
            .onNodeWithText("Busy")
            .assertIsDisplayed()
        composeRule
            .onNodeWithText("Edit profile")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, statusClicks)
        assertEquals(1, editClicks)
    }

    @Test
    fun userStatusExpirationPicker_usesFilterChipTouchBoundsAndPreservesSelectionAndDisabledState() {
        var selected = StatusExpirationPreset.NEVER
        val clicks = mutableListOf<StatusExpirationPreset>()

        composeRule.setContent {
            LitHubTheme {
                UserStatusExpirationPicker(
                    selectedExpiration = selected,
                    enabled = true,
                    onExpirationSelect = {
                        selected = it
                        clicks += it
                    },
                )
            }
        }

        val neverChip = composeRule.onNodeWithText("Never").assertIsDisplayed().assertIsSelected()
        val oneHourChip = composeRule.onNodeWithText("In 1 hour").assertIsDisplayed()
        val bounds = oneHourChip.fetchSemanticsNode().touchBoundsInRoot
        with(composeRule.density) {
            assertTrue(bounds.width.toDp() >= 48.dp)
            assertTrue(bounds.height.toDp() >= 48.dp)
        }
        oneHourChip.performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(StatusExpirationPreset.ONE_HOUR), clicks)
        assertTrue(neverChip.fetchSemanticsNode().touchBoundsInRoot.height > 0f)
    }

    @Test
    fun userStatusExpirationPicker_disabled_blocksSelectionClicks() {
        var clicks = 0

        composeRule.setContent {
            LitHubTheme {
                UserStatusExpirationPicker(
                    selectedExpiration = StatusExpirationPreset.NEVER,
                    enabled = false,
                    onExpirationSelect = { clicks++ },
                )
            }
        }

        composeRule.onNodeWithText("In 1 hour").assertIsNotEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(0, clicks)
    }
}
