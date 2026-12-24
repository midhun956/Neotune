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

    @Test
    fun splitArtistReleases_separatesAlbumsAndSinglesAndIgnoresOtherShelves() {
        val sections = listOf(
            com.example.neotune.data.model.HomeShelf(
                title = "Albums",
                items = listOf(
                    com.example.neotune.data.model.ShelfItem("Album A", "2024", null, null, "MPREb_1"),
                    com.example.neotune.data.model.ShelfItem("Album A Dup", "2024", null, null, "MPREb_1"),
                    com.example.neotune.data.model.ShelfItem("Album B", "2022", null, null, "MPREb_2"),
                ),
            ),
            com.example.neotune.data.model.HomeShelf(
                title = "Singles & EPs",
                items = listOf(
                    com.example.neotune.data.model.ShelfItem("Single X", "Single • 2025", null, null, "MPREb_3"),
                    com.example.neotune.data.model.ShelfItem("EP Y", "EP • 2023", null, null, "MPREb_4"),
                ),
            ),
            com.example.neotune.data.model.HomeShelf(
                title = "Releases",
                items = listOf(
                    com.example.neotune.data.model.ShelfItem("Generic Single", "Single • 2021", null, null, "MPREb_5"),
                    com.example.neotune.data.model.ShelfItem("Generic Album", "Album • 2020", null, null, "MPREb_6"),
                ),
            ),
            com.example.neotune.data.model.HomeShelf(
                title = "Fans might also like",
                items = listOf(
                    com.example.neotune.data.model.ShelfItem("Other Artist", "10M monthly audience", null, null, "UC_other"),
                ),
            ),
            com.example.neotune.data.model.HomeShelf(
                title = "Videos",
                items = listOf(
                    com.example.neotune.data.model.ShelfItem("MV", "1M views", null, "vid1", "VL_1", isVideo = true),
                ),
            ),
        )

        val (albums, singles) = splitArtistReleases(sections, "Test Artist")
        assertEquals(listOf("Album A", "Album B", "Generic Album"), albums.map { it.title })
        assertEquals(listOf("Single X", "EP Y", "Generic Single"), singles.map { it.title })
        assertEquals("Test Artist", albums.first().artists)
        assertEquals("Single • 2025", singles.first().year)
    }

    @Test
    fun lyricsCache_roundTripsWordSyncedLines() {
        val original = listOf(
            com.example.neotune.data.lyrics.LyricLine(
                timeMs = 12_000L,
                text = "Hello world",
                words = listOf(
                    com.example.neotune.data.lyrics.LyricWord(12_000L, 12_500L, "Hello"),
                    com.example.neotune.data.lyrics.LyricWord(12_500L, 13_200L, "world"),
                ),
            ),
            com.example.neotune.data.lyrics.LyricLine(
                timeMs = 14_000L,
                text = "Second line",
                words = listOf(
                    com.example.neotune.data.lyrics.LyricWord(14_000L, 14_600L, "Second"),
                    com.example.neotune.data.lyrics.LyricWord(14_600L, 15_300L, "line"),
                ),
            ),
        )
        val encoded = com.example.neotune.data.lyrics.LyricsCache.encodeForCache(
            com.example.neotune.data.lyrics.LyricsSource.LRC_RED,
            original,
        )
        assertTrue(encoded.contains("[format:enhanced]"))
        val body = encoded.lineSequence().drop(2).joinToString("\n")
        val decoded = com.example.neotune.data.lyrics.LyricsCache.parseCachedBody(body, isEnhancedFormat = true)
        assertTrue(decoded.any { it.isWordSynced })
        val firstLine = decoded.first { !it.isGap }
        assertEquals("Hello world", firstLine.text)
        assertEquals(2, firstLine.words.size)
        assertEquals(12_000L, firstLine.words[0].startMs)
        assertEquals(12_500L, firstLine.words[1].startMs)
    }

    @Test
    fun releaseNotesMarkdown_parsesBlocksAndInlineStyles() {
        val sample = """
            ## What's New in v1.4.0

            ### Library
            - **Revamped Library** with `Show all` grids
              - Nested *item*
            1. First [release link](https://example.com)
            ---
            Plain note line.
        """.trimIndent()

        val blocks = com.example.neotune.ui.components.parseReleaseNotesBlocks(sample)
        assertEquals(7, blocks.size)
        assertEquals(
            com.example.neotune.ui.components.ReleaseNotesBlock.Heading(2, "What's New in v1.4.0"),
            blocks[0],
        )
        assertEquals(
            com.example.neotune.ui.components.ReleaseNotesBlock.Heading(3, "Library"),
            blocks[1],
        )
        assertEquals(
            com.example.neotune.ui.components.ReleaseNotesBlock.Bullet(0, "**Revamped Library** with `Show all` grids"),
            blocks[2],
        )
        assertEquals(
            com.example.neotune.ui.components.ReleaseNotesBlock.Bullet(1, "Nested *item*"),
            blocks[3],
        )
        assertEquals(
            com.example.neotune.ui.components.ReleaseNotesBlock.Numbered("1.", "First [release link](https://example.com)"),
            blocks[4],
        )
        assertEquals(com.example.neotune.ui.components.ReleaseNotesBlock.Divider, blocks[5])
        assertEquals(
            com.example.neotune.ui.components.ReleaseNotesBlock.Paragraph("Plain note line."),
            blocks[6],
        )

        val formatted = com.example.neotune.ui.components.buildInlineMarkdown(
            text = "**Bold** `code` [link](https://example.com) *italic*",
            boldColor = androidx.compose.ui.graphics.Color.White,
            codeBg = androidx.compose.ui.graphics.Color.DarkGray,
            linkColor = androidx.compose.ui.graphics.Color.Cyan,
        )
        assertEquals("Bold  code  link italic", formatted.text)
    }
}
