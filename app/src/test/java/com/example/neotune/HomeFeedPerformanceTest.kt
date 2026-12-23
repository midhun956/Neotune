package com.example.neotune

import com.example.neotune.data.HomeFeedRepository
import com.example.neotune.data.YtMusicRepository
import com.example.neotune.data.model.CARD_ART_PX
import com.example.neotune.data.model.PLAYER_ART_PX
import com.example.neotune.data.model.ROW_ART_PX
import com.example.neotune.data.model.ShelfItem
import com.example.neotune.data.model.Song
import com.example.neotune.data.model.artworkAt
import com.example.neotune.data.model.scaledArtPx
import com.example.neotune.data.model.youTubeThumbnailFallback
import com.example.neotune.playback.PlaybackPosition
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

class HomeFeedPerformanceTest {

    private class FakeRemoteSource(
        var chartsHandler: suspend (String) -> Result<YtMusicRepository.RegionalCharts> = {
            Result.success(YtMusicRepository.RegionalCharts(emptyList(), emptyList()))
        },
        var radioHandler: suspend (String, String?) -> Result<List<SongResult>> = { _, _ ->
            Result.success(emptyList())
        },
    ) : HomeFeedRepository.RemoteSource {
        override suspend fun regionalCharts(country: String) = chartsHandler(country)
        override suspend fun radio(seedVideoId: String, region: String?) = radioHandler(seedVideoId, region)
    }

    private fun sampleSong(id: String, title: String = "Song $id") = SongResult(
        title = title,
        artist = "Artist $id",
        thumbnailUrl = "https://lh3.googleusercontent.com/art=w544-h544-l90-rj",
        videoId = id,
        album = "Album $id",
    )

    private fun sampleTrack(id: String) = Song(
        videoId = id,
        title = "Track $id",
        artist = "Artist $id",
        thumbnailUrl = "https://lh3.googleusercontent.com/art=w544-h544-l90-rj",
    )

    @Test
    fun `stale while revalidate shows cached content immediately and survives backend failure`() = runBlocking {
        val cacheDir = Files.createTempDirectory("neotune_swr_test").toFile()
        try {
            var nowMs = 1_000L
            val initialRemote = FakeRemoteSource(
                chartsHandler = {
                    Result.success(
                        YtMusicRepository.RegionalCharts(
                            songs = listOf(sampleTrack("t1"), sampleTrack("t1"), sampleTrack("t2")),
                            otherCharts = listOf(ShelfItem("Top 100", "Chart", null, null, "VL1")),
                        ),
                    )
                },
                radioHandler = { seed, _ ->
                    Result.success(listOf(sampleSong(seed), sampleSong("qp1"), sampleSong("qp1")))
                },
            )
            val repo1 = HomeFeedRepository(
                cacheDir = cacheDir,
                remote = initialRemote,
                clockMs = { nowMs },
                ioDispatcher = Dispatchers.Unconfined,
                defaultDispatcher = Dispatchers.Unconfined,
            )
            repo1.loadHome(this, "US", listOf(sampleSong("seed1")), emptyList(), forceRefresh = false)
            delay(50)

            assertEquals(listOf("t1", "t2"), repo1.state.value.trendingSongs.map { it.videoId })
            assertEquals(listOf("qp1"), repo1.state.value.quickPicksSongs.map { it.videoId })

            // Advance past TTL and simulate offline / failing backend on second cold start
            nowMs += 120 * 60_000L
            val failingRemote = FakeRemoteSource(
                chartsHandler = { Result.failure(IOException("Offline")) },
                radioHandler = { _, _ -> Result.failure(IOException("Offline")) },
            )
            val repo2 = HomeFeedRepository(
                cacheDir = cacheDir,
                remote = failingRemote,
                clockMs = { nowMs },
                ioDispatcher = Dispatchers.Unconfined,
                defaultDispatcher = Dispatchers.Unconfined,
            )
            repo2.loadHome(this, "US", listOf(sampleSong("seed1")), emptyList(), forceRefresh = true)
            delay(50)

            // Cached content stays visible and no blocking error replaces it
            assertEquals(listOf("t1", "t2"), repo2.state.value.trendingSongs.map { it.videoId })
            assertEquals(listOf("qp1"), repo2.state.value.quickPicksSongs.map { it.videoId })
            assertNull(repo2.state.value.trendingError)
            assertFalse(repo2.state.value.isRefreshing)
        } finally {
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun `concurrent requests coalesce and stale country response is discarded`() = runBlocking {
        val cacheDir = Files.createTempDirectory("neotune_gen_test").toFile()
        try {
            val chartCalls = AtomicInteger(0)
            val usStarted = CompletableDeferred<Unit>()
            val usGate = CompletableDeferred<Unit>()
            val remote = FakeRemoteSource(
                chartsHandler = { country ->
                    chartCalls.incrementAndGet()
                    if (country == "US") {
                        usStarted.complete(Unit)
                        usGate.await()
                        Result.success(YtMusicRepository.RegionalCharts(listOf(sampleTrack("us_old")), emptyList()))
                    } else {
                        Result.success(YtMusicRepository.RegionalCharts(listOf(sampleTrack("jp_new")), emptyList()))
                    }
                },
            )
            val repo = HomeFeedRepository(
                cacheDir = cacheDir,
                remote = remote,
                ioDispatcher = Dispatchers.Unconfined,
                defaultDispatcher = Dispatchers.Unconfined,
            )

            // Duplicate non-forced loads should coalesce
            repo.loadHome(this, "US", emptyList(), emptyList(), forceRefresh = false)
            repo.loadHome(this, "US", emptyList(), emptyList(), forceRefresh = false)
            kotlinx.coroutines.withTimeout(5_000) { usStarted.await() }
            assertEquals(1, chartCalls.get())

            // Switch country while US is still blocked, then release US
            repo.loadHome(this, "JP", emptyList(), emptyList(), forceRefresh = false)
            usGate.complete(Unit)
            kotlinx.coroutines.withTimeout(5_000) {
                while (repo.state.value.trendingSongs.isEmpty()) {
                    delay(10)
                }
            }
            delay(50)

            assertEquals("JP", repo.state.value.chartCountry)
            assertEquals(listOf("jp_new"), repo.state.value.trendingSongs.map { it.videoId })
        } finally {
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun `switching country scopes caches and seeds quick picks from new region`() = runBlocking {
        val cacheDir = Files.createTempDirectory("neotune_country_test").toFile()
        try {
            val capturedRadioCalls = mutableListOf<Pair<String, String?>>()
            val remote = FakeRemoteSource(
                chartsHandler = { country ->
                    when (country) {
                        "IN" -> Result.success(
                            YtMusicRepository.RegionalCharts(
                                listOf(sampleTrack("in_track")),
                                listOf(ShelfItem("Top IN", "Chart", null, null, "VL_IN")),
                            ),
                        )
                        "GB" -> Result.success(
                            YtMusicRepository.RegionalCharts(
                                listOf(sampleTrack("gb_track")),
                                listOf(ShelfItem("Top UK", "Chart", null, null, "VL_GB")),
                            ),
                        )
                        else -> Result.success(YtMusicRepository.RegionalCharts(emptyList(), emptyList()))
                    }
                },
                radioHandler = { seed, region ->
                    capturedRadioCalls += seed to region
                    Result.success(listOf(sampleSong("${region ?: "ZZ"}_pick_1")))
                },
            )
            val repo = HomeFeedRepository(
                cacheDir = cacheDir,
                remote = remote,
                ioDispatcher = Dispatchers.Unconfined,
                defaultDispatcher = Dispatchers.Unconfined,
            )

            // User starts with Indian listening history on IN
            val indianHistory = listOf(sampleSong("in_history_1"))
            repo.loadHome(this, "IN", indianHistory, emptyList())
            delay(50)
            assertEquals(listOf("in_track"), repo.state.value.trendingSongs.map { it.videoId })
            assertEquals(listOf("IN_pick_1"), repo.state.value.quickPicksSongs.map { it.videoId })

            // Selecting UK ("GB") must fetch GB trending + seed GB quick picks without reusing IN cache
            repo.loadHome(this, "GB", indianHistory, emptyList(), preferCountryQuickPicks = true)
            delay(50)
            assertEquals("GB", repo.state.value.chartCountry)
            assertEquals(listOf("gb_track"), repo.state.value.trendingSongs.map { it.videoId })
            assertEquals(listOf("VL_GB"), repo.state.value.regionalPlaylists.map { it.browseId })
            assertEquals(listOf("GB_pick_1"), repo.state.value.quickPicksSongs.map { it.videoId })
            assertTrue(capturedRadioCalls.contains("gb_track" to "GB"))
        } finally {
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun `backend config gate runs before initial network requests`() = runBlocking {
        val cacheDir = Files.createTempDirectory("neotune_gate_test").toFile()
        try {
            val gate = CompletableDeferred<Unit>()
            val networkStarted = AtomicInteger(0)
            val remote = FakeRemoteSource(
                chartsHandler = {
                    networkStarted.incrementAndGet()
                    Result.success(YtMusicRepository.RegionalCharts(listOf(sampleTrack("t1")), emptyList()))
                },
            )
            val repo = HomeFeedRepository(
                cacheDir = cacheDir,
                remote = remote,
                awaitBackendConfig = { gate.await() },
                ioDispatcher = Dispatchers.Unconfined,
                defaultDispatcher = Dispatchers.Unconfined,
            )
            repo.loadHome(this, "ZZ", emptyList(), emptyList())
            delay(30)
            assertEquals(0, networkStarted.get())

            gate.complete(Unit)
            delay(50)
            assertEquals(1, networkStarted.get())
        } finally {
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun `playback position updates atomically with seek generation`() {
        val pos = PlaybackPosition()
        pos.seeks++
        pos.report(positionMs = 42_500L, bufferedMs = 90_000L, sampledAtNanos = 123_456L, isPlaying = true)
        assertEquals(42_500L, pos.positionMs)
        assertEquals(90_000L, pos.bufferedMs)
        assertEquals(123_456L, pos.sampledAtNanos)
        assertEquals(true, pos.isPlaying)
        assertEquals(1, pos.sampledSeeks)
    }

    @Test
    fun `context specific artwork resolution scales cleanly without forcing 544px`() {
        val googleArt = "https://lh3.googleusercontent.com/xyz=w544-h544-l90-rj"
        val rowPx = scaledArtPx(ROW_ART_PX, density = 2.5f)
        val cardPx = scaledArtPx(CARD_ART_PX, density = 2.5f)
        assertEquals(160, rowPx)
        assertEquals(480, cardPx)
        assertEquals("https://lh3.googleusercontent.com/xyz=w160-h160-l90-rj", googleArt.artworkAt(rowPx))
        assertEquals("https://lh3.googleusercontent.com/xyz=w480-h480-l90-rj", googleArt.artworkAt(cardPx))
        assertEquals("https://lh3.googleusercontent.com/xyz=w1200-h1200-l90-rj", googleArt.artworkAt(PLAYER_ART_PX))

        val ytThumb = "https://i.ytimg.com/vi/abc123/hqdefault.jpg"
        assertEquals("https://i.ytimg.com/vi/abc123/hqdefault.jpg", ytThumb.artworkAt(ROW_ART_PX))
        val maxRes = ytThumb.artworkAt(PLAYER_ART_PX)
        assertNotNull(maxRes)
        assertTrue(maxRes!!.endsWith("/maxresdefault.jpg"))
        assertEquals("https://i.ytimg.com/vi/abc123/hqdefault.jpg", youTubeThumbnailFallback(maxRes))
    }
}
