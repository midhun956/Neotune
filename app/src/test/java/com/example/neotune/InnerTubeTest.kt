package com.example.neotune

import com.example.neotune.data.NeoTuneBackup
import com.example.neotune.data.innertube.PlayerClient
import com.example.neotune.data.lyrics.EnhancedLrc
import com.example.neotune.data.lyrics.LrcLib
import com.example.neotune.data.lyrics.toLrc
import com.example.neotune.data.model.PlaybackSourceType
import com.example.neotune.data.model.QueueTier
import com.example.neotune.data.model.Song
import com.example.neotune.data.model.artworkAt
import com.example.neotune.data.model.durationMillis
import com.example.neotune.data.model.playingRowMatcher
import com.example.neotune.playback.QueueSource
import com.example.neotune.playback.QueueTimeline
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InnerTubeTest {

    @Test
    fun testDurationMillisParsing() {
        assertEquals(225_000L, "3:45".durationMillis())
        assertEquals(3_661_000L, "1:01:01".durationMillis())
        assertEquals(0L, "".durationMillis())
        assertEquals(0L, (null as String?).durationMillis())
    }

    @Test
    fun testArtworkUpgrading() {
        val ytThumb = "https://i.ytimg.com/vi/abc123/hqdefault.jpg?sqp=123"
        assertEquals("https://i.ytimg.com/vi/abc123/maxresdefault.jpg", ytThumb.artworkAt(1200))
        val ggUrl = "https://lh3.googleusercontent.com/xyz=w120-h120-l90-rj"
        assertEquals("https://lh3.googleusercontent.com/xyz=w544-h544-l90-rj", ggUrl.artworkAt(544))
    }

    @Test
    fun testPlayerClientIdentification() {
        val iosClient = PlayerClient.forStreamUrl("https://rr1.googlevideo.com/videoplayback?c=IOS&cver=21.26.4")
        assertEquals("IOS", iosClient.clientName)
        assertTrue(iosClient.mediaHeaders()["User-Agent"]?.contains("ios") == true)

        val webClient = PlayerClient.forStreamUrl("https://rr1.googlevideo.com/videoplayback?c=WEB_REMIX&cver=1.20260707.12.00")
        assertEquals("WEB_REMIX", webClient.clientName)
        assertEquals("https://music.youtube.com", webClient.mediaHeaders()["Origin"])
    }

    @Test
    fun testQueueTimelinePreservesUserQueueAndAvoidsSelfInsertion() {
        val existing = listOf(
            Song("v1", "Current", "A", null, queueTier = QueueTier.CONTEXT, queueEntryId = "e1"),
            Song("u1", "User Queued", "B", null, queueTier = QueueTier.USER_QUEUE, queueEntryId = "e2"),
            Song("v2", "Old Context", "C", null, queueTier = QueueTier.CONTEXT, queueEntryId = "e3"),
        )
        val newContext = listOf(
            Song("n1", "Track 1", "A", null),
            Song("n2", "Track 2", "A", null),
            Song("n3", "Track 3", "A", null),
        )
        val result = QueueTimeline.buildContextQueue(
            currentTimeline = existing,
            currentIndex = 0,
            newContextSongs = newContext,
            selectedIndex = 1,
            contextSource = QueueSource("Album", PlaybackSourceType.BROWSE),
        )
        assertEquals(1, result.startIndex)
        assertEquals("n2", result.timeline[result.startIndex].videoId)
        // User queue item stays right after the newly selected track
        assertEquals("u1", result.timeline[result.startIndex + 1].videoId)
        assertEquals(QueueTier.USER_QUEUE, result.timeline[result.startIndex + 1].queueTier)
        // Selected track is not duplicated into upcoming context
        assertEquals(1, result.timeline.count { it.videoId == "n2" })
    }

    @Test
    fun testLrcParseAndFormatRoundTrip() {
        val lrc = "[00:12.50]Hello world\n[00:18.00]Second line"
        val parsed = LrcLib.parseLrc(lrc)
        assertTrue(parsed.any { it.timeMs == 12_500L && it.text == "Hello world" })
        assertTrue(parsed.any { it.timeMs == 18_000L && it.text == "Second line" })
        val formatted = parsed.toLrc()
        assertTrue(formatted.contains("Hello world"))
        assertTrue(formatted.contains("Second line"))
    }

    @Test
    fun testEnhancedLrcWordTiming() {
        val eLrc = "[00:27.39]<00:27.39>I <00:27.54>been <00:27.74>tryna\n[00:30.00]<00:30.00>call <00:30.50>you"
        val parsed = EnhancedLrc.parse(eLrc)
        assertTrue(parsed.isNotEmpty())
        val firstLine = parsed.first { it.text.isNotBlank() }
        assertTrue(firstLine.isWordSynced)
        assertEquals(3, firstLine.words.size)
    }

    @Test
    fun testPlayingRowMatcher() {
        val s1 = Song("v1", "Song 1", "Artist", null, setVideoId = "slot1")
        val s2 = Song("v1", "Song 1", "Artist", null, setVideoId = "slot2")
        val matcher = playingRowMatcher(listOf(s1, s2), s2)
        assertFalse(matcher(s1))
        assertTrue(matcher(s2))
    }

    @Test
    fun testBackupSerialization() {
        val song = SongResult("Title", "Artist", "https://example.com/art.jpg", "vid1", "Album", "3:00")
        val backup = NeoTuneBackup(
            likedSongs = listOf(song),
            playlists = mapOf("Favorites" to listOf(song)),
            recentlyPlayed = listOf(song),
        )
        val json = Json { ignoreUnknownKeys = true }
        val encoded = json.encodeToString(backup)
        val decoded = json.decodeFromString<NeoTuneBackup>(encoded)
        assertEquals(1, decoded.likedSongs.size)
        assertEquals("vid1", decoded.likedSongs.first().videoId)
        assertEquals(1, decoded.playlists["Favorites"]?.size)
    }
}
