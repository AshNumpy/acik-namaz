package com.aciknamaz.app

import com.aciknamaz.app.update.formatSize
import com.aciknamaz.app.update.isNewerVersion
import com.aciknamaz.app.update.normalizeVersion
import com.aciknamaz.app.update.parseLatestRelease
import com.aciknamaz.app.update.parseSha256
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateModelsTest {
    private val digest = "6e58a1b8398223eac8307f34b57d81e240d90832119d10051902d2827e517bec"

    private val releaseJson = """
        {
          "url": "https://api.github.com/repos/AshNumpy/acik-namaz/releases/1",
          "tag_name": "v1.0.4",
          "name": "Açık Namaz v1.0.4",
          "body": "  Yeni özellikler  ",
          "draft": false,
          "prerelease": false,
          "assets": [
            {
              "name": "notes.txt",
              "size": 12,
              "browser_download_url": "https://github.com/AshNumpy/acik-namaz/releases/download/v1.0.4/notes.txt"
            },
            {
              "name": "acik-namaz.apk",
              "size": 12369938,
              "digest": "sha256:$digest",
              "content_type": "application/vnd.android.package-archive",
              "browser_download_url": "https://github.com/AshNumpy/acik-namaz/releases/download/v1.0.4/acik-namaz.apk"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `newer release parses apk asset and digest`() {
        val update = parseLatestRelease(releaseJson, "1.0.3")!!
        assertEquals("1.0.4", update.versionName)
        assertEquals("Yeni özellikler", update.notes)
        assertEquals(12369938L, update.sizeBytes)
        assertEquals(digest, update.sha256)
        assertEquals(
            "https://github.com/AshNumpy/acik-namaz/releases/download/v1.0.4/acik-namaz.apk",
            update.downloadUrl,
        )
    }

    @Test
    fun `same or older release returns null`() {
        assertNull(parseLatestRelease(releaseJson, "1.0.4"))
        assertNull(parseLatestRelease(releaseJson, "1.0.5"))
    }

    @Test
    fun `release without apk asset is rejected`() {
        val withoutApk = releaseJson.replace("\"name\": \"acik-namaz.apk\"", "\"name\": \"other.apk\"")
        val error = runCatching { parseLatestRelease(withoutApk, "1.0.3") }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertTrue(error?.message?.contains("acik-namaz.apk") == true)
    }

    @Test
    fun `version comparison handles prefixes and multi digit parts`() {
        assertTrue(isNewerVersion("v1.0.4", "1.0.3"))
        assertTrue(isNewerVersion("1.0.10", "1.0.9"))
        assertTrue(isNewerVersion("2", "1.9.9"))
        assertTrue(isNewerVersion("1.0.4", "1.0"))
        assertFalse(isNewerVersion("1.0.3", "1.0.3"))
        assertFalse(isNewerVersion("1.0.2", "1.0.3"))
        assertFalse(isNewerVersion("nightly", "1.0.3"))
        assertEquals("1.0.4", normalizeVersion(" V1.0.4 "))
    }

    @Test
    fun `invalid or missing digest is ignored`() {
        assertEquals(digest, parseSha256("sha256:$digest"))
        assertEquals(digest, parseSha256("SHA256:${digest.uppercase()}"))
        assertNull(parseSha256(null))
        assertNull(parseSha256(""))
        assertNull(parseSha256("md5:abc"))
        assertNull(parseSha256("sha256:not-a-hash"))
    }

    @Test
    fun `size formatter uses mb and kb`() {
        assertEquals("", formatSize(0))
        assertEquals("11.8 MB", formatSize(12369938))
        assertEquals("512 KB", formatSize(512 * 1024))
        assertEquals("1 KB", formatSize(1))
    }
}
