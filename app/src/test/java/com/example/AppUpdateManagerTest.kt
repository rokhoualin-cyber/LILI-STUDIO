package com.example

import com.example.data.update.AppUpdateManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun `parses GitHub release and selects APK asset`() {
        val release = Json.parseToJsonElement(
            """
            {
              "tag_name": "v1.2.0",
              "body": "Performance improvements",
              "html_url": "https://github.com/example/releases/tag/v1.2.0",
              "assets": [
                {"browser_download_url": "https://example.com/notes.txt"},
                {"browser_download_url": "https://example.com/LILI-STUDIO.apk"}
              ]
            }
            """.trimIndent()
        ).jsonObject

        val info = AppUpdateManager.parseReleaseJson(release)

        assertNotNull(info)
        assertEquals("1.2.0", info?.versionName)
        assertEquals("Performance improvements", info?.releaseNotes)
        assertEquals("https://example.com/LILI-STUDIO.apk", info?.downloadUrl)
    }

    @Test
    fun `parses simple update manifest`() {
        val manifest = Json.parseToJsonElement(
            """{"versionName":"1.1.0","versionCode":2,"apkUrl":"https://example.com/app.apk"}"""
        ).jsonObject

        val info = AppUpdateManager.parseReleaseJson(manifest)

        assertNotNull(info)
        assertEquals(2, info?.versionCode)
        assertEquals("https://example.com/app.apk", info?.downloadUrl)
    }

    @Test
    fun `rejects release metadata without a version`() {
        val invalid = Json.parseToJsonElement("""{"body":"No release version"}""").jsonObject
        assertNull(AppUpdateManager.parseReleaseJson(invalid))
    }

    @Test
    fun `compares version codes and semantic version names`() {
        assertTrue(AppUpdateManager.isNewerVersion("1.1.0", 1, "1.0.9", 1))
        assertTrue(AppUpdateManager.isNewerVersion("1.0.0", 2, "9.9.9", 1))
        assertFalse(AppUpdateManager.isNewerVersion("1.0.0", 1, "1.0.0", 1))
        assertFalse(AppUpdateManager.isNewerVersion("1.0.0", 1, "1.0.1", 1))
    }
}
