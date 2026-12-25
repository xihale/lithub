package com.lithub.android.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetConfigSaveResolutionTest {

    @Test
    fun resolveWidgetConfigSaveSelection_appliesValidManualInputWithoutApplyTap() {
        val result = resolveWidgetConfigSaveSelection(
            selectedRepoFullName = null,
            manualInput = "  octocat/hello-world  ",
        )
        assertEquals(WidgetConfigSaveResolution.Valid("octocat/hello-world"), result)
    }

    @Test
    fun resolveWidgetConfigSaveSelection_prefersValidManualInputOverPreviousSelection() {
        val result = resolveWidgetConfigSaveSelection(
            selectedRepoFullName = "old/repo",
            manualInput = "https://github.com/xihale/lithub",
        )
        assertEquals(WidgetConfigSaveResolution.Valid("xihale/lithub"), result)
    }

    @Test
    fun resolveWidgetConfigSaveSelection_rejectsInvalidNonBlankInputEvenWithStaleSelection() {
        val result = resolveWidgetConfigSaveSelection(
            selectedRepoFullName = "old/repo",
            manualInput = "not-a-valid-repo",
        )
        assertEquals(WidgetConfigSaveResolution.InvalidManualInput, result)
    }

    @Test
    fun resolveWidgetConfigSaveSelection_keepsSelectedRepoWhenManualInputIsBlank() {
        assertEquals(
            WidgetConfigSaveResolution.Valid(null),
            resolveWidgetConfigSaveSelection(selectedRepoFullName = null, manualInput = ""),
        )
        assertEquals(
            WidgetConfigSaveResolution.Valid("xihale/lithub"),
            resolveWidgetConfigSaveSelection(selectedRepoFullName = "xihale/lithub", manualInput = "   "),
        )
    }
}
