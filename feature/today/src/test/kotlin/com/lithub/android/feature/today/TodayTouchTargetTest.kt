package com.lithub.android.feature.today

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TodayTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun todaySectionHeaderActions_areAtLeast48dpAndInvokeCallbacks() {
        var cycleClicks = 0
        var pinClicks = 0

        composeRule.setContent {
            LitHubTheme {
                Column {
                    LitHubSectionHeader(
                        title = "TRACKED",
                        trailing = {
                            TrackedKindHeaderAction(
                                trackedFilter = TrackedFilter.ASSIGNED,
                                trackedKind = TrackedItemKind.ALL,
                                onCycleTrackedKind = { cycleClicks++ },
                            )
                        },
                    )
                    LitHubSectionHeader(
                        title = "RECENT REPOSITORIES",
                        trailing = {
                            PinnedReposHeaderAction(
                                isUsingPinnedRepos = false,
                                onClick = { pinClicks++ },
                            )
                        },
                    )
                }
            }
        }

        composeRule
            .onNodeWithText(TrackedItemKind.ALL.label)
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule
            .onNodeWithText("Pin")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, cycleClicks)
        assertEquals(1, pinClicks)
    }
}
