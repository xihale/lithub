package com.lithub.android.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetConfigSaveResolutionTest {

    @Test
    fun resolveSpotlightRepoInputState_normalizesTrimmedOwnerRepo() {
        val state = resolveSpotlightRepoInputState("  octocat/hello-world  ")
        assertEquals("octocat/hello-world", state.normalizedRepo)
        assertFalse(state.isBlank)
        assertFalse(state.isInvalid)
        assertTrue(state.canSave)
    }

    @Test
    fun resolveSpotlightRepoInputState_normalizesGitHubUrl() {
        val state = resolveSpotlightRepoInputState("https://github.com/xihale/lithub")
        assertEquals("xihale/lithub", state.normalizedRepo)
        assertFalse(state.isBlank)
        assertFalse(state.isInvalid)
        assertTrue(state.canSave)
    }

    @Test
    fun resolveSpotlightRepoInputState_rejectsInvalidNonBlankInput() {
        val state = resolveSpotlightRepoInputState("not-a-valid-repo")
        assertNull(state.normalizedRepo)
        assertFalse(state.isBlank)
        assertTrue(state.isInvalid)
        assertFalse(state.canSave)
    }

    @Test
    fun resolveSpotlightRepoInputState_allowsBlankInputAsDefaultSelection() {
        for (input in listOf("", "   ")) {
            val state = resolveSpotlightRepoInputState(input)
            assertNull(state.normalizedRepo)
            assertTrue(state.isBlank)
            assertFalse(state.isInvalid)
            assertTrue(state.canSave)
        }
    }
}
