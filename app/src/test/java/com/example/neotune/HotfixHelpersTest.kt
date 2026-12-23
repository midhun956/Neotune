package com.example.neotune

import com.example.neotune.data.model.ArtistRef
import com.example.neotune.ui.components.splitArtistNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HotfixHelpersTest {

    @Test
    fun splitArtistNames_prefersStructuredRefsWhenMultiple() {
        val refs = listOf(
            ArtistRef(name = "Tyler, The Creator", browseId = "UC1"),
            ArtistRef(name = "Kali Uchis", browseId = "UC2"),
        )
        assertEquals(
            listOf("Tyler, The Creator", "Kali Uchis"),
            splitArtistNames("Tyler, The Creator & Kali Uchis", refs),
        )
    }

    @Test
    fun splitArtistNames_splitsCommonSeparatorsAndDeduplicates() {
        assertEquals(
            listOf("Artist One", "Artist Two", "Artist Three"),
            splitArtistNames("Artist One, Artist Two feat. Artist Three"),
        )
        assertEquals(
            listOf("Daft Punk", "Pharrell Williams"),
            splitArtistNames("Daft Punk & Pharrell Williams"),
        )
        assertEquals(
            listOf("Solo Artist"),
            splitArtistNames("Solo Artist"),
        )
        assertEquals(emptyList<String>(), splitArtistNames("Unknown Artist"))
        assertEquals(emptyList<String>(), splitArtistNames("   "))
    }

    @Test
    fun downloadManager_validatesAudioContentTypes() {
        assertTrue(DownloadManager.isValidAudioContentType("audio/webm; codecs=\"opus\""))
        assertTrue(DownloadManager.isValidAudioContentType("audio/mp4"))
        assertTrue(DownloadManager.isValidAudioContentType("application/octet-stream"))
        assertTrue(DownloadManager.isValidAudioContentType(null))
        assertFalse(DownloadManager.isValidAudioContentType("text/html; charset=utf-8"))
        assertFalse(DownloadManager.isValidAudioContentType("application/json"))
    }

    @Test
    fun downloadManager_rejectsStaleOrOversizedTempResume() {
        val meta = "5000000|audio/webm"
        assertTrue(DownloadManager.canResumeTempFile(1024L, 5_000_000L, meta, meta))
        assertFalse(DownloadManager.canResumeTempFile(0L, 5_000_000L, meta, meta))
        assertFalse(DownloadManager.canResumeTempFile(5_000_000L, 5_000_000L, meta, meta))
        assertFalse(DownloadManager.canResumeTempFile(6_000_000L, 5_000_000L, meta, meta))
        assertFalse(DownloadManager.canResumeTempFile(1024L, 5_000_000L, "4000000|audio/mp4", meta))
        assertFalse(DownloadManager.canResumeTempFile(1024L, 5_000_000L, null, meta))
    }
}
