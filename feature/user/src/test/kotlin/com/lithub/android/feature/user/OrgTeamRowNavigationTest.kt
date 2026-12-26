package com.lithub.android.feature.user

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.model.OrgTeamSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OrgTeamRowNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun buildOrgTeamUrl_validatesOrgLoginAndTeamSlug() {
        assertEquals(
            "https://github.com/orgs/lithub-org/teams/android-core",
            buildOrgTeamUrl(" lithub-org ", " android-core "),
        )
        assertNull(buildOrgTeamUrl("", "android-core"))
        assertNull(buildOrgTeamUrl("lithub-org", "   "))
    }

    @Test
    fun tappingOrgTeamRow_opensGitHubTeamUrlViaExternalUrlOpener() {
        val openedUrls = mutableListOf<String>()
        val team =
            OrgTeamSummary(
                id = 1L,
                name = "Android Core",
                slug = "android-core",
                description = "Maintains the Android client",
                membersCount = 8,
                reposCount = 4,
                privacy = "closed",
            )

        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(LocalExternalUrlOpener provides { openedUrls += it }) {
                    OrgTeamRow(orgLogin = "lithub-org", team = team)
                }
            }
        }

        composeRule.onNodeWithText("Android Core").performClick()
        assertEquals(
            listOf("https://github.com/orgs/lithub-org/teams/android-core"),
            openedUrls,
        )
    }

    @Test
    fun tappingOrgTeamRowWithBlankSlug_doesNotOpenUrl() {
        val openedUrls = mutableListOf<String>()
        val team =
            OrgTeamSummary(
                id = 2L,
                name = "Unnamed Slug Team",
                slug = "   ",
            )

        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(LocalExternalUrlOpener provides { openedUrls += it }) {
                    OrgTeamRow(orgLogin = "lithub-org", team = team)
                }
            }
        }

        composeRule.onNodeWithText("Unnamed Slug Team").performClick()
        assertTrue(openedUrls.isEmpty())
    }

    @Test
    fun tappingOrgTeamRowWithBlankOrgLogin_doesNotOpenUrl() {
        val openedUrls = mutableListOf<String>()
        val team =
            OrgTeamSummary(
                id = 3L,
                name = "Missing Org Team",
                slug = "android-core",
            )

        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(LocalExternalUrlOpener provides { openedUrls += it }) {
                    OrgTeamRow(orgLogin = "   ", team = team)
                }
            }
        }

        composeRule.onNodeWithText("Missing Org Team").performClick()
        assertTrue(openedUrls.isEmpty())
    }
}
