package com.lithub.android.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AndroidFileDownloadControllerTest {
    @Test
    fun `validateHttpsDownloadUrl accepts valid HTTPS URLs and trims surrounding whitespace`() {
        assertEquals(
            "https://github.com/owner/repo/releases/download/v1.0/app.apk",
            AndroidFileDownloadController.validateHttpsDownloadUrl(
                "  https://github.com/owner/repo/releases/download/v1.0/app.apk  ",
            ),
        )
        assertEquals(
            "HTTPS://ghes.internal.example/owner/repo/releases/download/v1.0/app.apk",
            AndroidFileDownloadController.validateHttpsDownloadUrl(
                "HTTPS://ghes.internal.example/owner/repo/releases/download/v1.0/app.apk",
            ),
        )
    }

    @Test
    fun `validateHttpsDownloadUrl rejects cleartext HTTP and non-HTTPS schemes`() {
        assertNull(
            AndroidFileDownloadController.validateHttpsDownloadUrl(
                "http://github.com/owner/repo/releases/download/v1.0/app.apk",
            ),
        )
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("HTTP://example.com/app.apk"))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("ftp://example.com/app.apk"))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("file:///sdcard/Download/app.apk"))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("javascript:alert(1)"))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("https://"))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl(""))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("   "))
    }
}
