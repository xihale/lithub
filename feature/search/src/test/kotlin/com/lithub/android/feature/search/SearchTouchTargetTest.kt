package com.lithub.android.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchTouchTargetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun parsedQualifiersStrip_removeButtonsAreAtLeast48dpAndNonOverlapping() {
        val removed = mutableListOf<String>()
        val qualifiers = listOf(
            ParsedSearchQualifier(
                key = "language",
                value = "kotlin",
                rawText = "language:kotlin",
                startIndex = 0,
                endIndex = 15,
            ),
            ParsedSearchQualifier(
                key = "is",
                value = "open",
                rawText = "is:open",
                startIndex = 16,
                endIndex = 23,
            ),
        )

        composeRule.setContent {
            LitHubTheme {
                ParsedQualifiersStrip(
                    qualifiers = qualifiers,
                    onRemoveQualifier = { removed += it.canonicalToken },
                )
            }
        }

        val firstRemove = composeRule.onNodeWithContentDescription("Remove language:kotlin")
        val secondRemove = composeRule.onNodeWithContentDescription("Remove is:open")

        firstRemove.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        secondRemove.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "Adjacent qualifier remove buttons must not overlap",
            firstRemove.fetchSemanticsNode().touchBoundsInRoot
                .overlaps(secondRemove.fetchSemanticsNode().touchBoundsInRoot),
        )

        firstRemove.performClick()
        secondRemove.performClick()
        assertEquals(listOf("language:kotlin", "is:open"), removed)
    }

    @Test
    fun filterOptionPills_areAtLeast48dpAndNonOverlapping() {
        val clicked = mutableListOf<String>()

        composeRule.setContent {
            LitHubTheme {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterOptionPill(
                        label = "Kotlin",
                        selected = true,
                        onClick = { clicked += "Kotlin" },
                    )
                    FilterOptionPill(
                        label = "Rust",
                        selected = false,
                        onClick = { clicked += "Rust" },
                    )
                }
            }
        }

        val kotlinPill = composeRule.onNodeWithText("Kotlin")
        val rustPill = composeRule.onNodeWithText("Rust")

        kotlinPill.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        rustPill.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "Adjacent FilterOptionPills must not overlap",
            kotlinPill.fetchSemanticsNode().touchBoundsInRoot
                .overlaps(rustPill.fetchSemanticsNode().touchBoundsInRoot),
        )

        kotlinPill.performClick()
        rustPill.performClick()
        assertEquals(listOf("Kotlin", "Rust"), clicked)
    }

    @Test
    fun topicPickerClearIcon_isAtLeast48dpAndClearsQuery() {
        var latestQuery = "kotlin"

        composeRule.setContent {
            LitHubTheme {
                ExploreTopicPickerSheet(
                    selectedTopic = null,
                    searchQuery = latestQuery,
                    topics = persistentListOf(),
                    isLoading = false,
                    isLoadingMore = false,
                    hasMore = false,
                    errorMessage = null,
                    onSearchQueryChange = { latestQuery = it },
                    onSelectTopic = {},
                    onSelectCustomSlug = {},
                    onLoadMore = {},
                    onRetry = {},
                    onDismiss = {},
                )
            }
        }

        val clearButton = composeRule.onNodeWithContentDescription("Clear topic search")
        clearButton
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals("", latestQuery)
    }
}
