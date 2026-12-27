package com.example.neotune

import androidx.compose.ui.graphics.Color
import com.example.neotune.data.LocalBackupManager
import com.example.neotune.data.NeoTuneBackup
import com.example.neotune.data.lyrics.LyricsSource
import com.example.neotune.data.settings.AppSettings
import com.example.neotune.data.settings.GlassStyle
import com.example.neotune.data.settings.ThemeMode
import com.example.neotune.data.settings.ThemeStyle
import com.example.neotune.ui.theme.MaterialYouPalette
import com.example.neotune.ui.theme.buildLiquidGlassDarkScheme
import com.example.neotune.ui.theme.buildLiquidGlassLightScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class V2RevampTest {

    @Test
    fun equalizerBands_parsesSevenBandsAndMigratesLegacyTen() {
        val valid = AppSettings.parseEqualizerBands("3,1.5,0,-2,2.5,14,-15")
        assertEquals(listOf(3f, 1.5f, 0f, -2f, 2.5f, 12f, -12f), valid)

        val legacyTen = AppSettings.parseEqualizerBands("1,2,3,4,5,6,7,8,9,10")
        assertEquals(List(7) { 0f }, legacyTen)

        val tooShort = AppSettings.parseEqualizerBands("1,2,3")
        assertEquals(List(7) { 0f }, tooShort)

        val blank = AppSettings.parseEqualizerBands("")
        assertEquals(List(7) { 0f }, blank)
    }

    @Test
    fun legacyThemeMigration_mapsStyleAndAccentsCleanly() {
        assertEquals(ThemeStyle.LIQUID_GLASS, AppSettings.migrateLegacyThemeStyle(true))
        assertEquals(ThemeStyle.MATERIAL_YOU, AppSettings.migrateLegacyThemeStyle(false))

        assertEquals(MaterialYouPalette.DYNAMIC, AppSettings.migrateLegacyAccent("material", "green"))
        assertEquals(MaterialYouPalette.FOREST, AppSettings.migrateLegacyAccent("amoled", "green"))
        assertEquals(MaterialYouPalette.OCEAN, AppSettings.migrateLegacyAccent("amoled", "blue"))
        assertEquals(MaterialYouPalette.ROSE, AppSettings.migrateLegacyAccent("amoled", "coral"))
        assertEquals(MaterialYouPalette.AMBER, AppSettings.migrateLegacyAccent("amoled", "orange"))
        assertEquals(MaterialYouPalette.VIOLET, AppSettings.migrateLegacyAccent("amoled", "purple"))
    }

    @Test
    fun themeEnums_defaultGracefullyOnUnknownIds() {
        assertEquals(ThemeStyle.LIQUID_GLASS, ThemeStyle.fromId("glass"))
        assertEquals(ThemeStyle.LIQUID_GLASS, ThemeStyle.fromId("liquid_glass"))
        assertEquals(ThemeStyle.MATERIAL_YOU, ThemeStyle.fromId("unknown"))

        assertEquals(ThemeMode.DARK, ThemeMode.fromId("dark"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId("missing"))

        assertEquals(GlassStyle.CLEAR, GlassStyle.fromId("clear"))
        assertEquals(GlassStyle.FROSTED, GlassStyle.fromId("frosted"))
        assertEquals(GlassStyle.BALANCED, GlassStyle.fromId("nope"))
    }

    @Test
    fun lyricsPreferences_dropHiddenSourcesAndPreservePriority() {
        val order = AppSettings.parseLyricsSourceOrder("LRCLIB,SIMP_MUSIC,LRC_RED")
        assertTrue(LyricsSource.SIMP_MUSIC !in order)
        assertEquals(LyricsSource.LRCLIB, order.first())
        assertTrue(order.size == LyricsSource.offered.size)

        val enabledAll = AppSettings.parseEnabledLyricsSources(null)
        assertEquals(LyricsSource.offered.toSet(), enabledAll)

        val enabledNone = AppSettings.parseEnabledLyricsSources("")
        assertTrue(enabledNone.isEmpty())

        val enabledSubset = AppSettings.parseEnabledLyricsSources("LRC_RED,MEGALOBIZ,LRCLIB")
        assertEquals(setOf(LyricsSource.LRC_RED, LyricsSource.LRCLIB), enabledSubset)
    }

    @Test
    fun liquidGlassSchemes_haveZeroAccentChroma() {
        fun assertNeutral(name: String, color: Color) {
            val spread = maxOf(
                abs(color.red - color.green),
                abs(color.green - color.blue),
                abs(color.red - color.blue),
            )
            assertTrue("$name should be neutral monochrome but channel spread was $spread", spread < 0.05f)
        }

        val dark = buildLiquidGlassDarkScheme(pureBlack = true)
        listOf(
            "dark.primary" to dark.primary,
            "dark.secondary" to dark.secondary,
            "dark.tertiary" to dark.tertiary,
            "dark.background" to dark.background,
            "dark.surface" to dark.surface,
            "dark.surfaceContainer" to dark.surfaceContainer,
            "dark.surfaceContainerHigh" to dark.surfaceContainerHigh,
        ).forEach { (name, color) -> assertNeutral(name, color) }

        val light = buildLiquidGlassLightScheme()
        listOf(
            "light.primary" to light.primary,
            "light.secondary" to light.secondary,
            "light.tertiary" to light.tertiary,
            "light.background" to light.background,
            "light.surface" to light.surface,
            "light.surfaceContainer" to light.surfaceContainer,
            "light.surfaceContainerHigh" to light.surfaceContainerHigh,
        ).forEach { (name, color) -> assertNeutral(name, color) }
    }

    @Test
    fun backupV2_roundTripsAndStaysCompatibleWithV1() {
        val v1Json = """
            {
              "version": 1,
              "exportedAt": 1700000000000,
              "likedSongs": [],
              "playlists": {},
              "recentlyPlayed": []
            }
        """.trimIndent()
        val decodedV1 = LocalBackupManager.decodeBackup(v1Json)
        assertEquals(1, decodedV1.version)
        assertTrue(decodedV1.savedAlbums.isEmpty())
        assertTrue(decodedV1.savedArtists.isEmpty())
        assertTrue(decodedV1.playCounts.isEmpty())

        val v2 = NeoTuneBackup(
            version = 2,
            savedAlbums = listOf(AlbumResult(title = "Test Album", artists = "Artist", year = "2026", thumbnailUrl = null, browseId = "MPREb_123")),
            savedArtists = listOf(ArtistResult(name = "Test Artist", thumbnailUrl = null, browseId = "UC_123")),
            playCounts = mapOf("vid1" to 7, "vid2" to 2),
        )
        val encoded = LocalBackupManager.encodeBackup(v2)
        val decodedV2 = LocalBackupManager.decodeBackup(encoded)
        assertEquals(2, decodedV2.version)
        assertEquals("MPREb_123", decodedV2.savedAlbums.first().browseId)
        assertEquals("UC_123", decodedV2.savedArtists.first().browseId)
        assertEquals(7, decodedV2.playCounts["vid1"])

        val merged = LocalBackupManager.mergePlayCounts(
            existing = mapOf("vid1" to 5, "vid3" to 4),
            incoming = mapOf("vid1" to 9, "vid2" to 2, "bad" to 0),
        )
        assertEquals(9, merged["vid1"])
        assertEquals(2, merged["vid2"])
        assertEquals(4, merged["vid3"])
        assertTrue("bad" !in merged)
    }

    @Test
    fun nowPlayingBackgroundStyles_resolveCleanlyWithExpectedForeground() {
        assertEquals(
            com.example.neotune.ui.components.NowPlayingBackgroundStyle.MESH,
            com.example.neotune.ui.components.NowPlayingBackgroundStyle.fromId("mesh"),
        )
        assertEquals(
            com.example.neotune.ui.components.NowPlayingBackgroundStyle.BLURRED,
            com.example.neotune.ui.components.NowPlayingBackgroundStyle.fromId("blurred"),
        )
        assertEquals(
            com.example.neotune.ui.components.NowPlayingBackgroundStyle.AMOLED,
            com.example.neotune.ui.components.NowPlayingBackgroundStyle.fromId("amoled"),
        )
        assertEquals(
            com.example.neotune.ui.components.NowPlayingBackgroundStyle.SOLID,
            com.example.neotune.ui.components.NowPlayingBackgroundStyle.fromId("solid"),
        )
        assertEquals(
            com.example.neotune.ui.components.NowPlayingBackgroundStyle.GRADIENT,
            com.example.neotune.ui.components.NowPlayingBackgroundStyle.fromId("unknown"),
        )
        assertTrue(com.example.neotune.ui.components.NowPlayingBackgroundStyle.MESH.usesLightForeground)
        assertTrue(!com.example.neotune.ui.components.NowPlayingBackgroundStyle.SOLID.usesLightForeground)
    }

    @Test
    fun queueSwapStep_computesThresholdsAndBoundsCorrectly() {
        val h = 100f
        assertEquals(0, com.example.neotune.ui.components.computeQueueSwapStep(40f, 0, 3, h))
        assertEquals(1, com.example.neotune.ui.components.computeQueueSwapStep(55f, 0, 3, h))
        assertEquals(0, com.example.neotune.ui.components.computeQueueSwapStep(80f, 3, 3, h))
        assertEquals(-1, com.example.neotune.ui.components.computeQueueSwapStep(-55f, 2, 3, h))
        assertEquals(0, com.example.neotune.ui.components.computeQueueSwapStep(-80f, 0, 3, h))
    }
}
