/*
 * Adapted from BitChord (com.music.bitchord.ui.MainViewModel home feed pipeline), GPL-3.0-or-later.
 */
package com.example.neotune.data

import com.example.neotune.SongResult
import com.example.neotune.data.model.ShelfItem
import com.example.neotune.playback.toSongResult
import com.example.neotune.ui.home.HomeUiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Dedicated repository for NeoTune's anonymous 4-section home feed:
 * Trending, Quick picks, Keep listening (local history), and More charts.
 *
 * Implements BitChord's stale-while-revalidate caching, monotonic generation
 * guards, duplicate in-flight coalescing, song deduplication, and strict
 * dispatcher separation (disk I/O on [ioDispatcher], JSON parsing and
 * transforms on [defaultDispatcher]).
 */
class HomeFeedRepository(
    private val cacheDir: File,
    private val remote: RemoteSource = YtMusicRemoteSource,
    private val awaitBackendConfig: suspend () -> Unit = {},
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    interface RemoteSource {
        suspend fun regionalCharts(country: String): Result<YtMusicRepository.RegionalCharts>
        suspend fun radio(seedVideoId: String, region: String?): Result<List<SongResult>>
    }

    object YtMusicRemoteSource : RemoteSource {
        override suspend fun regionalCharts(country: String): Result<YtMusicRepository.RegionalCharts> =
            YtMusicRepository.regionalCharts(country)

        override suspend fun radio(seedVideoId: String, region: String?): Result<List<SongResult>> =
            YtMusicRepository.radio(seedVideoId, region = region).map { songs ->
                songs.map { it.toSongResult() }
            }
    }

    @Serializable
    internal data class TrendingCache(
        val country: String,
        val timestampMs: Long,
        val songs: List<SongResult>,
        val playlists: List<ShelfItem>,
    )

    @Serializable
    internal data class QuickPicksCache(
        val seedVideoId: String?,
        val country: String,
        val timestampMs: Long,
        val songs: List<SongResult>,
    )

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val loadGeneration = AtomicLong(0L)
    private val requestMutex = Mutex()

    private var activeLoadJob: Job? = null
    private var activeTrendingCountry: String? = null
    private var activeQuickPicksKey: String? = null
    private var preferRegionalQuickPicks = false

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    fun updateHistory(recentHistory: List<SongResult>, likedSongs: List<SongResult>, scope: CoroutineScope) {
        val dedupedRecent = recentHistory.distinctBy { it.videoId }.take(20)
        val featured = dedupedRecent.firstOrNull()
        val previousFeaturedId = _state.value.featuredSong?.videoId
        if (featured?.videoId != null && featured.videoId != previousFeaturedId) {
            // User played a new track — resume local listening-history seeding.
            preferRegionalQuickPicks = false
        }
        _state.update { current ->
            current.copy(
                recentTracks = dedupedRecent,
                featuredSong = featured,
            )
        }
        if (!preferRegionalQuickPicks) {
            val newSeed = resolveQuickPicksSeed(dedupedRecent, likedSongs, _state.value.trendingSongs, preferRegional = false)
            if (newSeed != null && (newSeed != previousFeaturedId || _state.value.quickPicksSongs.isEmpty())) {
                refreshQuickPicksIfNeeded(scope, _state.value.chartCountry, newSeed, force = false)
            }
        }
    }

    fun loadHome(
        scope: CoroutineScope,
        country: String,
        recentHistory: List<SongResult>,
        likedSongs: List<SongResult>,
        forceRefresh: Boolean = false,
        preferCountryQuickPicks: Boolean = false,
    ) {
        val currentState = _state.value
        val countryChanged = currentState.chartCountry != country
        if (!forceRefresh && !countryChanged && activeLoadJob?.isActive == true) {
            return
        }

        val generation = loadGeneration.incrementAndGet()
        if (countryChanged) {
            activeLoadJob?.cancel()
            preferRegionalQuickPicks = preferCountryQuickPicks
        } else if (preferCountryQuickPicks) {
            preferRegionalQuickPicks = true
        }

        val dedupedRecent = recentHistory.distinctBy { it.videoId }.take(20)
        _state.update { state ->
            state.copy(
                chartCountry = country,
                recentTracks = dedupedRecent,
                featuredSong = dedupedRecent.firstOrNull(),
                isRefreshing = forceRefresh,
                trendingError = null,
                isLoadingTrending = if (countryChanged) true else state.trendingSongs.isEmpty(),
                isLoadingQuickPicks = if (countryChanged) true else state.quickPicksSongs.isEmpty(),
            )
        }

        activeLoadJob = scope.launch {
            // Phase 1: Stale-while-revalidate — load country-scoped disk caches immediately.
            val cachedTrending = readCache<TrendingCache>(trendingFile(country), TrendingCache.serializer())
            val cachedQuickPicks = readCache<QuickPicksCache>(quickPicksFile(country), QuickPicksCache.serializer())

            if (generation != loadGeneration.get()) return@launch

            val now = clockMs()
            if (cachedTrending != null) {
                val dedupedSongs = withContext(defaultDispatcher) {
                    cachedTrending.songs.distinctBy { it.videoId }
                }
                val dedupedPlaylists = withContext(defaultDispatcher) {
                    cachedTrending.playlists.distinctBy { it.browseId ?: it.title }
                }
                _state.update {
                    it.copy(
                        trendingSongs = dedupedSongs,
                        regionalPlaylists = dedupedPlaylists,
                        isLoadingTrending = false,
                        trendingError = null,
                    )
                }
            } else if (countryChanged) {
                _state.update {
                    it.copy(
                        trendingSongs = emptyList(),
                        regionalPlaylists = emptyList(),
                        isLoadingTrending = true,
                    )
                }
            }

            if (cachedQuickPicks != null && cachedQuickPicks.songs.isNotEmpty() && cachedQuickPicks.country == country) {
                val dedupedPicks = withContext(defaultDispatcher) {
                    cachedQuickPicks.songs.distinctBy { it.videoId }
                }
                _state.update {
                    it.copy(
                        quickPicksSongs = dedupedPicks,
                        isLoadingQuickPicks = false,
                    )
                }
            } else if (countryChanged) {
                _state.update {
                    it.copy(
                        quickPicksSongs = emptyList(),
                        isLoadingQuickPicks = true,
                    )
                }
            }

            val trendingStale = forceRefresh || cachedTrending == null || (now - cachedTrending.timestampMs) > TRENDING_TTL_MS
            val seed = resolveQuickPicksSeed(
                recent = dedupedRecent,
                liked = likedSongs,
                trending = _state.value.trendingSongs,
                preferRegional = preferRegionalQuickPicks,
            )
            val quickPicksStale = forceRefresh ||
                cachedQuickPicks == null ||
                cachedQuickPicks.country != country ||
                (seed != null && cachedQuickPicks.seedVideoId != seed) ||
                (now - cachedQuickPicks.timestampMs) > QUICK_PICKS_TTL_MS

            if (!trendingStale && !quickPicksStale) {
                _state.update { it.copy(isRefreshing = false, isLoadingTrending = false, isLoadingQuickPicks = false) }
                return@launch
            }

            // Phase 2: Ensure backend/settings configuration is settled before issuing network calls.
            awaitBackendConfig()
            if (generation != loadGeneration.get()) return@launch

            coroutineScope {
                val trendingJob = if (trendingStale) {
                    async { fetchTrending(country, generation) }
                } else null

                val picksJob = if (quickPicksStale) {
                    async {
                        if (preferRegionalQuickPicks) {
                            trendingJob?.await()
                        }
                        val resolvedSeed = resolveQuickPicksSeed(
                            recent = dedupedRecent,
                            liked = likedSongs,
                            trending = _state.value.trendingSongs,
                            preferRegional = preferRegionalQuickPicks,
                        ) ?: run {
                            trendingJob?.await()
                            resolveQuickPicksSeed(
                                recent = dedupedRecent,
                                liked = likedSongs,
                                trending = _state.value.trendingSongs,
                                preferRegional = preferRegionalQuickPicks,
                            )
                        }
                        if (resolvedSeed != null && generation == loadGeneration.get()) {
                            fetchQuickPicks(country, resolvedSeed, generation)
                        } else if (generation == loadGeneration.get()) {
                            _state.update { it.copy(isLoadingQuickPicks = false) }
                        }
                    }
                } else null

                trendingJob?.await()
                picksJob?.await()
            }

            if (generation == loadGeneration.get()) {
                _state.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private fun refreshQuickPicksIfNeeded(
        scope: CoroutineScope,
        country: String,
        seed: String,
        force: Boolean,
    ) {
        val key = "$country:$seed"
        if (!force && activeQuickPicksKey == key) return
        val generation = loadGeneration.get()
        scope.launch {
            val cached = readCache<QuickPicksCache>(quickPicksFile(country), QuickPicksCache.serializer())
            val freshEnough = !force &&
                cached != null &&
                cached.country == country &&
                cached.seedVideoId == seed &&
                (clockMs() - cached.timestampMs) <= QUICK_PICKS_TTL_MS
            if (freshEnough) return@launch
            awaitBackendConfig()
            if (generation != loadGeneration.get()) return@launch
            fetchQuickPicks(country, seed, generation)
        }
    }

    private suspend fun fetchTrending(country: String, generation: Long) {
        val shouldFetch = requestMutex.withLock {
            if (activeTrendingCountry == country) false
            else {
                activeTrendingCountry = country
                true
            }
        }
        if (!shouldFetch) return
        if (_state.value.trendingSongs.isEmpty()) {
            _state.update { it.copy(isLoadingTrending = true, trendingError = null) }
        }
        try {
            val result = remote.regionalCharts(country)
            if (generation != loadGeneration.get()) return
            result.fold(
                onSuccess = { charts ->
                    val (songs, playlists) = withContext(defaultDispatcher) {
                        charts.songs.map { it.toSongResult() }.distinctBy { it.videoId } to
                            charts.otherCharts.distinctBy { it.browseId ?: it.title }
                    }
                    if (generation != loadGeneration.get()) return
                    _state.update {
                        it.copy(
                            trendingSongs = songs,
                            regionalPlaylists = playlists,
                            isLoadingTrending = false,
                            trendingError = null,
                        )
                    }
                    writeCache(
                        trendingFile(country),
                        TrendingCache(country, clockMs(), songs, playlists),
                        TrendingCache.serializer(),
                    )
                },
                onFailure = { err ->
                    if (generation != loadGeneration.get()) return
                    _state.update {
                        it.copy(
                            isLoadingTrending = false,
                            trendingError = if (it.trendingSongs.isEmpty()) {
                                err.message ?: "Trending tracks are unavailable."
                            } else null,
                        )
                    }
                },
            )
        } finally {
            requestMutex.withLock {
                if (activeTrendingCountry == country) activeTrendingCountry = null
            }
        }
    }

    private suspend fun fetchQuickPicks(country: String, seed: String, generation: Long) {
        val key = "$country:$seed"
        val shouldFetch = requestMutex.withLock {
            if (activeQuickPicksKey == key) false
            else {
                activeQuickPicksKey = key
                true
            }
        }
        if (!shouldFetch) return
        if (_state.value.quickPicksSongs.isEmpty()) {
            _state.update { it.copy(isLoadingQuickPicks = true) }
        }
        try {
            val region = country.takeUnless { it == "ZZ" }
            val result = remote.radio(seed, region)
            if (generation != loadGeneration.get()) return
            result.onSuccess { rawSongs ->
                val deduped = withContext(defaultDispatcher) {
                    rawSongs.asSequence()
                        .filterNot { it.videoId == seed }
                        .distinctBy { it.videoId }
                        .toList()
                }
                if (generation != loadGeneration.get()) return
                if (deduped.isNotEmpty()) {
                    _state.update {
                        it.copy(
                            quickPicksSongs = deduped,
                            isLoadingQuickPicks = false,
                        )
                    }
                    writeCache(
                        quickPicksFile(country),
                        QuickPicksCache(seed, country, clockMs(), deduped),
                        QuickPicksCache.serializer(),
                    )
                }
            }
        } finally {
            if (generation == loadGeneration.get()) {
                _state.update { it.copy(isLoadingQuickPicks = false) }
            }
            requestMutex.withLock {
                if (activeQuickPicksKey == key) activeQuickPicksKey = null
            }
        }
    }

    private fun resolveQuickPicksSeed(
        recent: List<SongResult>,
        liked: List<SongResult>,
        trending: List<SongResult>,
        preferRegional: Boolean,
    ): String? = if (preferRegional) {
        trending.firstOrNull()?.videoId
            ?: recent.firstOrNull()?.videoId
            ?: liked.lastOrNull()?.videoId
    } else {
        recent.firstOrNull()?.videoId
            ?: liked.lastOrNull()?.videoId
            ?: trending.firstOrNull()?.videoId
    }

    private suspend fun <T> readCache(
        file: File,
        serializer: kotlinx.serialization.KSerializer<T>,
    ): T? {
        val raw = withContext(ioDispatcher) {
            runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()
        } ?: return null
        return withContext(defaultDispatcher) {
            runCatching { json.decodeFromString(serializer, raw) }.getOrNull()
        }
    }

    private suspend fun <T> writeCache(
        file: File,
        value: T,
        serializer: kotlinx.serialization.KSerializer<T>,
    ) {
        val encoded = withContext(defaultDispatcher) {
            runCatching { json.encodeToString(serializer, value) }.getOrNull()
        } ?: return
        withContext(ioDispatcher) {
            runCatching {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(encoded)
                if (!tmp.renameTo(file)) {
                    file.writeText(encoded)
                    tmp.delete()
                }
            }
        }
    }

    private fun trendingFile(country: String) = File(cacheDir, "trending_${country.uppercase(Locale.ROOT)}.json")
    private fun quickPicksFile(country: String) = File(cacheDir, "quick_picks_${country.uppercase(Locale.ROOT)}.json")

    companion object {
        private const val TRENDING_TTL_MS = 30L * 60_000L
        private const val QUICK_PICKS_TTL_MS = 60L * 60_000L
    }
}
