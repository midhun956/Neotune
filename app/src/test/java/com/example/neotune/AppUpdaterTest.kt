package com.example.neotune

import com.example.neotune.data.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun `isNewerVersion compares semantic versions accurately`() {
        assertTrue(AppUpdater.isNewerVersion("v1.1.0", "1.0.0"))
        assertTrue(AppUpdater.isNewerVersion("v2.0.0", "1.9.9"))
        assertTrue(AppUpdater.isNewerVersion("1.0.1", "1.0.0"))
        assertTrue(AppUpdater.isNewerVersion("v1.1", "1.0.0"))
        assertTrue(AppUpdater.isNewerVersion("v1.1.0", "1.1.0-beta.1"))

        assertFalse(AppUpdater.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.0", "1.1.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.1.0-rc.1", "1.1.0"))
    }

    @Test
    fun `pickBestApk prefers matching device ABI before universal fallback`() {
        val assets = listOf(
            AppUpdater.GitHubAsset("Neotune.apk", 20_000_000L, "https://example.com/universal.apk"),
            AppUpdater.GitHubAsset("Neotune-v1.1.0-armeabi-v7a.apk", 12_000_000L, "https://example.com/armv7.apk"),
            AppUpdater.GitHubAsset("Neotune-v1.1.0-arm64-v8a.apk", 13_000_000L, "https://example.com/arm64.apk"),
            AppUpdater.GitHubAsset("Neotune-Server.zip", 40_000L, "https://example.com/server.zip"),
        )

        val arm64 = AppUpdater.pickBestApk(assets, listOf("arm64-v8a", "armeabi-v7a"))
        assertEquals("Neotune-v1.1.0-arm64-v8a.apk", arm64?.name)

        val armv7 = AppUpdater.pickBestApk(assets, listOf("armeabi-v7a"))
        assertEquals("Neotune-v1.1.0-armeabi-v7a.apk", armv7?.name)

        val fallback = AppUpdater.pickBestApk(assets, listOf("x86_64"))
        assertEquals("Neotune.apk", fallback?.name)
    }
}
