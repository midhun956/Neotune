package com.example.neotune

import com.example.neotune.data.model.Song
import com.example.neotune.data.model.isCleanSquareArtworkUrl
import com.example.neotune.data.model.preferSongsOverVideos
import com.example.neotune.ui.home.buildHeroEntries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroCuratorAndSongPreferenceTest {

    private val squareArt = "https://lh3.googleusercontent.com/cover=w544-h544-l90-rj"
    private val videoThumb = "https://i.ytimg.com/vi/abc123/hqdefault.jpg"

    private fun songResult(
        id: String,
        title: String = "Track $id",
        artist: String = "Artist $id",
        thumb: String? = squareArt,
    ) = SongResult(
        title = title,
        artist = artist,
        thumbnailUrl = thumb,
        videoId = id,
        album = "Album $id",
    )

    @Test
    fun `isCleanSquareArtworkUrl distinguishes album art from youtube video frames`() {
        assertTrue(isCleanSquareArtworkUrl(squareArt))
        assertFalse(isCleanSquareArtworkUrl(videoThumb))
        assertFalse(isCleanSquareArtworkUrl(null))
        assertFalse(isCleanSquareArtworkUrl(""))
    }

    @Test
    fun `preferSongsOverVideos filters videos and prioritizes square album art`() {
        val songs = listOf(
            Song(videoId = "v1", title = "MV", artist = "A", thumbnailUrl = videoThumb, isVideo = true),
            Song(videoId = "s_yt", title = "Audio on ytimg", artist = "A", thumbnailUrl = videoThumb, isVideo = false),
            Song(videoId = "s_sq", title = "Clean Audio", artist = "A", thumbnailUrl = squareArt, isVideo = false),
        )
        assertEquals(listOf("s_sq", "s_yt"), songs.preferSongsOverVideos().map { it.videoId })

        val videosOnly = listOf(
            Song(videoId = "v1", title = "MV1", artist = "A", thumbnailUrl = videoThumb, isVideo = true),
        )
        assertEquals(listOf("v1"), videosOnly.preferSongsOverVideos().map { it.videoId })
    }

    @Test
    fun `buildHeroEntries produces authentic personalized eyebrows`() {
        val recent = listOf(
            songResult("recent_1", artist = "Daft Punk"),
            songResult("repeat_1", artist = "Mazzy Star"),
        )
        val liked = listOf(
            songResult("liked_mazzy", artist = "Mazzy Star, Hope Sandoval"),
        )
        val quickPicks = listOf(
            songResult("qp_video", artist = "Mazzy Star", thumb = videoThumb),
            songResult("qp_clean", artist = "Mazzy Star", thumb = squareArt),
        )
        val playlists = mapOf(
            "Late Night" to listOf(songResult("pl_1", artist = "Beach House")),
        )
        val playCounts = mapOf(
            "recent_1" to 4,
            "repeat_1" to 3,
        )

        val entries = buildHeroEntries(
            featuredSong = recent.first(),
            recentTracks = recent,
            quickPicksSongs = quickPicks,
            trendingSongs = listOf(songResult("trend_1")),
            likedSongs = liked,
            playlists = playlists,
            playCounts = playCounts,
            maxItems = 6,
        )

        assertEquals("Play again", entries[0].eyebrow)
        assertEquals("recent_1", entries[0].song.videoId)

        assertEquals("On repeat", entries[1].eyebrow)
        assertEquals("repeat_1", entries[1].song.videoId)

        assertEquals("Because you liked Mazzy Star", entries[2].eyebrow)
        assertEquals("qp_clean", entries[2].song.videoId)

        assertEquals("From Late Night", entries[3].eyebrow)
        assertEquals("pl_1", entries[3].song.videoId)
    }

    @Test
    fun `buildHeroEntries never invents fake labels when user has no library or history`() {
        val entries = buildHeroEntries(
            featuredSong = null,
            recentTracks = emptyList(),
            quickPicksSongs = emptyList(),
            trendingSongs = listOf(
                songResult("t_vid", thumb = videoThumb),
                songResult("t_sq", thumb = squareArt),
            ),
            likedSongs = emptyList(),
            playlists = emptyMap(),
            playCounts = emptyMap(),
            maxItems = 6,
        )

        assertEquals(2, entries.size)
        assertTrue(entries.all { it.eyebrow == "Trending now" })
        // Square artwork is ranked first in the hero carousel
        assertEquals("t_sq", entries.first().song.videoId)
    }
}
