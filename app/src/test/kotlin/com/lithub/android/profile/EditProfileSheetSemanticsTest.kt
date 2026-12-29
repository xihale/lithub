package com.lithub.android.profile

import android.app.Application
import android.content.Context
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.R
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.UserProfileDetail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class EditProfileSheetSemanticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun profileSheetHeader_exposesHeadingSemantics() {
        composeRule.setContent {
            LitHubTheme {
                ProfileSheetHeader(
                    title = "Edit profile",
                    isSaving = false,
                    saveEnabled = true,
                    onSaveClick = {},
                )
            }
        }

        composeRule
            .onNodeWithText("Edit profile")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun editProfileSheet_exposesPoliteLiveRegionWhenBioExceedsLimit() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bioTooLongError =
            context.getString(
                R.string.profile_field_bio_too_long,
                UserProfileDetail.MAX_BIO_LENGTH,
            )
        val overLimitBio = "a".repeat(UserProfileDetail.MAX_BIO_LENGTH + 5)

        composeRule.setContent {
            LitHubTheme {
                EditProfileSheet(
                    initialDraft = EditProfileDraft(name = "Octocat", bio = overLimitBio),
                    isSaving = false,
                    errorMessage = null,
                    onSave = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule
            .onNodeWithText(bioTooLongError)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }
}
