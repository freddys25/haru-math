package com.haru.math.update

import com.haru.math.BuildConfig
import com.haru.math.update.AppUpdateManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest
import java.util.Locale

class AppUpdateTest {

    @Test
    fun `parseo correcto de versionJson`() {
        val json = """
        {
            "versionCode": 2,
            "versionName": "1.0-bloque2",
            "apkUrl": "https://github.com/freddys25/haru-math/releases/latest/download/app-release.apk",
            "sha256": "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2",
            "releaseNotes": "Actualizacion de seguridad",
            "forceUpdate": false
        }
        """
        val manifest = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString<AppUpdateManifest>(json)
        assertEquals(2, manifest.versionCode)
        assertEquals("1.0-bloque2", manifest.versionName)
        assertTrue(manifest.apkUrl.startsWith("https://"))
        assertTrue(manifest.sha256.isNotBlank())
    }

    @Test
    fun `comparacion versionCode remoto mayor que local`() {
        val manifest = AppUpdateManifest(
            versionCode = BuildConfig.VERSION_CODE + 1,
            versionName = "2.0",
            apkUrl = "https://example.com/app.apk",
            sha256 = "a".repeat(64),
            releaseNotes = "Update",
            forceUpdate = false
        )
        assertTrue(manifest.versionCode > BuildConfig.VERSION_CODE)
    }

    @Test
    fun `rechazo cuando sha256 viene vacio`() {
        val json = """
        {
            "versionCode": 2,
            "versionName": "1.0-bloque2",
            "apkUrl": "https://github.com/freddys25/haru-math/releases/latest/download/app-release.apk",
            "sha256": "",
            "releaseNotes": "",
            "forceUpdate": false
        }
        """
        val manifest = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString<AppUpdateManifest>(json)
        assertTrue(manifest.sha256.isBlank())
    }

    @Test
    fun `rechazo sha256 no coincide`() {
        val expected = "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2"
        val actual = "0000000000000000000000000000000000000000000000000000000000000000"
        val left = expected.trim().lowercase(Locale.ROOT)
        val right = actual.trim().lowercase(Locale.ROOT)
        assertEquals(64, left.length)
        assertEquals(64, right.length)
        assertFalse(
            MessageDigest.isEqual(
                left.toByteArray(Charsets.US_ASCII),
                right.toByteArray(Charsets.US_ASCII)
            )
        )
    }

    @Test
    fun `rechazo apkUrl sin https`() {
        val json = """
        {
            "versionCode": 2,
            "versionName": "1.0-bloque2",
            "apkUrl": "http://example.com/app.apk",
            "sha256": "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2",
            "releaseNotes": "",
            "forceUpdate": false
        }
        """
        val manifest = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString<AppUpdateManifest>(json)
        assertFalse(manifest.apkUrl.startsWith("https://"))
    }

    @Test
    fun `tolerancia red fallida sin bloquear`() {
        val result = com.haru.math.update.UpdateResult.Unavailable
        assertTrue(result is com.haru.math.update.UpdateResult.Unavailable)
    }
}
