package com.lithub.android.feature.repo

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoCodeTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codeBreadcrumbBar_rootAndIntermediateSegmentsAreAtLeast48dpAndNonOverlapping() {
        val selectedPaths = mutableListOf<String>()

        composeRule.setContent {
            LitHubTheme {
                CodeBreadcrumbBar(
                    repoName = "lithub",
                    currentPath = "feature/repo/RepoCodeScreen.kt",
                    isFile = true,
                    onSelectPath = { selectedPaths += it },
                )
            }
        }

        val rootNode = composeRule.onNodeWithText("lithub")
        val featureNode = composeRule.onNodeWithText("feature")
        val repoNode = composeRule.onNodeWithText("repo")

        rootNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        featureNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        repoNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "Root breadcrumb and first directory segment must not overlap",
            rootNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(featureNode.fetchSemanticsNode().touchBoundsInRoot),
        )
        assertFalse(
            "Adjacent directory breadcrumb segments must not overlap",
            featureNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(repoNode.fetchSemanticsNode().touchBoundsInRoot),
        )

        rootNode.performClick()
        featureNode.performClick()
        repoNode.performClick()

        assertEquals(listOf("", "feature", "feature/repo"), selectedPaths)
    }
}
