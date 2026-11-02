package com.emutoolbox.details

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadsTest {
    @Test
    fun `ZIP names are announced as ZIP, everything else as APK`() {
        assertEquals("application/zip", mimeTypeFor("turnip-v24.zip"))
        assertEquals("application/zip", mimeTypeFor("turnip-v24 (1).ZIP"))
        assertEquals("application/vnd.android.package-archive", mimeTypeFor("app.apk"))
    }
}
