package com.lithub.android.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubRoutesTest {

    @Test
    fun settingsAndSavedRepliesRoutesAreSerializableNavKeys() {
        val settings: NavKey = LitHubRoute.Settings
        val savedReplies: NavKey = LitHubRoute.SavedReplies

        assertTrue(settings is LitHubRoute)
        assertTrue(savedReplies is LitHubRoute)

        val encodedSettings = Json.encodeToString<LitHubRoute>(LitHubRoute.Settings)
        val decodedSettings = Json.decodeFromString<LitHubRoute>(encodedSettings)
        assertEquals(LitHubRoute.Settings, decodedSettings)

        val encodedSavedReplies = Json.encodeToString<LitHubRoute>(LitHubRoute.SavedReplies)
        val decodedSavedReplies = Json.decodeFromString<LitHubRoute>(encodedSavedReplies)
        assertEquals(LitHubRoute.SavedReplies, decodedSavedReplies)
    }
}
