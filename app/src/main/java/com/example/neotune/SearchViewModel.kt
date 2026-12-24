package com.example.neotune

import android.app.Application
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import android.net.Uri
import java.io.File
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import com.example.neotune.data.HomeFeedRepository
import com.example.neotune.data.model.PlaybackSourceType
import com.example.neotune.data.YtMusicRepository
import com.example.neotune.data.model.QueueTier
import com.example.neotune.playback.QueueSource
import com.example.neotune.ui.home.HomeUiState
import kotlinx.coroutines.flow.StateFlow
import com.example.neotune.playback.addToQueue as controllerAddToQueue
import com.example.neotune.playback.cancelSleepTimer as controllerCancelSleepTimer
import com.example.neotune.playback.clearUserQueue as controllerClearUserQueue
import com.example.neotune.playback.cycleRepeatMode as controllerCycleRepeatMode
import com.example.neotune.playback.playNext as controllerPlayNext
import com.example.neotune.playback.playSingleSong as controllerPlaySingleSong
import com.example.neotune.playback.playSongs as controllerPlaySongs
import com.example.neotune.playback.setSleepTimer as controllerSetSleepTimer
import com.example.neotune.playback.toSong
import com.example.neotune.playback.toSongResult
import com.example.neotune.playback.toggleAutoplay as controllerToggleAutoplay
import com.example.neotune.playback.toggleShuffle as controllerToggleShuffle
import com.example.neotune.playback.setPreferredAudioDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class SearchViewModel(application: Application) : AndroidViewModel(application) {
    private val ctx get() = getApplication<Application>()

    // --- Data for Search Screen ---
    private val _searchResults = mutableStateOf<List<SearchResultItem>>(emptyList())
    val searchResults: State<List<SearchResultItem>> = _searchResults
    private val _selectedFilter = mutableStateOf("All")
    val selectedFilter: State<String> = _selectedFilter
    val filters = listOf("All", "Songs", "Artists", "Albums", "Playlists")

    // --- Data for Artist Detail Screen ---
    private val _artistDetails = mutableStateOf<ArtistDetails?>(null)
    val artistDetails: State<ArtistDetails?> = _artistDetails
    private val _isLoadingArtistDetails = mutableStateOf(false)
    val isLoadingArtistDetails: State<Boolean> = _isLoadingArtistDetails
    private var lastArtistBrowseId: String? = null

    // --- Data for Album Detail Screen ---
    private val _albumDetails = mutableStateOf<AlbumDetails?>(null)
    val albumDetails: State<AlbumDetails?> = _albumDetails
    private val _isLoadingAlbumDetails = mutableStateOf(false)
    val isLoadingAlbumDetails: State<Boolean> = _isLoadingAlbumDetails
    private var lastAlbumBrowseId: String? = null

    // --- Navigation triggers (set by ViewModel, consumed by MainActivity) ---
    val navigateToArtistDetail = mutableStateOf(false)
    val navigateToAlbumDetail = mutableStateOf(false)
    val songToAddToPlaylist = mutableStateOf<SongResult?>(null)
    val showAddToPlaylistSheet = mutableStateOf(false)
    private var isNavigatingToArtist = false
    private var isNavigatingToAlbum = false

    // --- General State ---
    private val _isLoading = mutableStateOf(false)
    val isLoading: State<Boolean> = _isLoading
    private val _error = mutableStateOf<String?>(null)
    val error: State<String?> = _error
    private var searchJob: Job? = null
    val searchQuery = mutableStateOf("")

    // --- Player State ---
    private val _selectedSong = mutableStateOf<SongResult?>(null)
    val selectedSong: State<SongResult?> = _selectedSong
    private val _selectedPlaybackSong = mutableStateOf<com.example.neotune.data.model.Song?>(null)
    val selectedPlaybackSong: State<com.example.neotune.data.model.Song?> = _selectedPlaybackSong
    // --- Playback and Queue ---
    private val _currentSong = mutableStateOf<SongResult?>(null)
    val currentSong: State<SongResult?> = _currentSong

    val queue = mutableStateOf<List<SongResult>>(emptyList())
    private val _queue
        get() = queue
    val recommendedVideoIds = mutableSetOf<String>()

    val isPlaying = mutableStateOf(false)
    val isBuffering = mutableStateOf(false)
    val playbackFailed = mutableStateOf(false)

    fun togglePlayback() {
        val player = exoPlayer ?: return
        if (player.isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
            player.play()
        }
    }

    private var timelineQueueDirty = true

    private val playerListener = object : Player.Listener {
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
                timelineQueueDirty = true
            }
        }

        override fun onEvents(player: Player, events: Player.Events) {
            syncFromPlayer(player, events)
        }
    }

    val isShuffled = mutableStateOf(false)
    val songForDetails = mutableStateOf<SongResult?>(null)

    private fun syncFromPlayer(player: Player, events: Player.Events? = null) {
        isPlaying.value = player.isPlaying
        isBuffering.value = player.playbackState == Player.STATE_BUFFERING
        playbackFailed.value = player.playerError != null
        loopMode.intValue = player.repeatMode
        isLooping.value = player.repeatMode != Player.REPEAT_MODE_OFF
        isShuffled.value = player.shuffleModeEnabled

        val itemChanged = events == null || events.containsAny(
            Player.EVENT_MEDIA_ITEM_TRANSITION,
            Player.EVENT_MEDIA_METADATA_CHANGED,
            Player.EVENT_AVAILABLE_COMMANDS_CHANGED,
        )
        val rebuildQueue = events == null || timelineQueueDirty || itemChanged
        if (!rebuildQueue) return
        timelineQueueDirty = false

        val count = player.mediaItemCount
        val curIdx = player.currentMediaItemIndex
        val currentItem = if (curIdx in 0 until count) player.getMediaItemAt(curIdx) else player.currentMediaItem
        val playbackSong = currentItem?.toSong()
        val currentSong = playbackSong?.toSongResult()
        _selectedPlaybackSong.value = playbackSong
        _selectedSong.value = currentSong
        _currentSong.value = currentSong

        val upcoming = if (curIdx >= 0 && curIdx + 1 < count) {
            (curIdx + 1 until count).map { player.getMediaItemAt(it).toSong().toSongResult() }
        } else {
            emptyList()
        }
        _queue.value = upcoming

        val history = if (curIdx > 0) {
            (0 until curIdx).reversed().map { player.getMediaItemAt(it).toSong().toSongResult() }
        } else {
            emptyList()
        }
        playbackHistory.value = history
    }

    private var _exoPlayer: Player? = null
    var exoPlayer: Player?
        get() = _exoPlayer
        set(value) {
            _exoPlayer?.removeListener(playerListener)
            _exoPlayer = value
            _exoPlayer?.let {
                it.addListener(playerListener)
                syncFromPlayer(it)
            }
        }

    private val mediaController: MediaController?
        get() = _exoPlayer as? MediaController

    // --- User Library State ---
    private val _likedSongs = mutableStateOf<List<SongResult>>(emptyList())
    val likedSongs: State<List<SongResult>> = _likedSongs
    private val _playlists = mutableStateOf<Map<String, List<SongResult>>>(emptyMap())
    val playlists: State<Map<String, List<SongResult>>> = _playlists
    private val _playlistSongCounts = mutableStateOf<Map<String, Int>>(emptyMap())
    val playlistSongCounts: State<Map<String, Int>> = _playlistSongCounts
    val isLooping = mutableStateOf(false)
    var loopMode = mutableIntStateOf(Player.REPEAT_MODE_OFF)
    val playbackHistory = mutableStateOf<List<SongResult>>(emptyList())
    val nowPlayingBackgroundStyle = mutableStateOf("gradient")
    val appThemeStyle = mutableStateOf("amoled")
    val amoledAccentColor = mutableStateOf("purple")


    // --- Offline Caching and Downloading States ---
    val downloadedSongs = mutableStateOf<Map<String, OfflineTrack>>(emptyMap())
    val activeDownloads = mutableStateOf<Set<String>>(emptySet())
    val cacheStorageLimit = mutableStateOf("1.0 GB")
    val currentCacheSize = mutableStateOf(0L)
    private var playJob: Job? = null
    private val downloadJobs = mutableMapOf<String, Job>()
    private val removingDownloads = mutableSetOf<String>()

    // --- Recently Played & Play Counts ---
    private val _recentlyPlayed = mutableStateOf<List<SongResult>>(emptyList())
    val recentlyPlayed: State<List<SongResult>> = _recentlyPlayed
    private val _playCounts = mutableStateOf<Map<String, Int>>(emptyMap())
    val playCounts: State<Map<String, Int>> = _playCounts

    // --- Recent Search Queries ---
    private val _recentSearches = mutableStateOf<List<String>>(emptyList())
    val recentSearches: State<List<String>> = _recentSearches

    // --- Saved Library Albums & Artists ---
    private val _savedAlbums = mutableStateOf<List<AlbumResult>>(emptyList())
    val savedAlbums: State<List<AlbumResult>> = _savedAlbums
    private val _savedArtists = mutableStateOf<List<ArtistResult>>(emptyList())
    val savedArtists: State<List<ArtistResult>> = _savedArtists
    val currentAlbumBrowseId: String? get() = lastAlbumBrowseId
    val currentArtistBrowseId: String? get() = lastArtistBrowseId

    // --- Home Feed Repository & State ---
    val chartCountry = mutableStateOf(LocalStorage.loadChartCountry(ctx))
    private val homeFeedRepository = HomeFeedRepository(
        cacheDir = File(ctx.filesDir, "home_cache"),
        awaitBackendConfig = { NeoTuneApp.backendReady.await() },
    )
    val homeUiState: StateFlow<HomeUiState> = homeFeedRepository.state

    private var recentRead: Job? = null

    private fun readRecentTracks() {
        recentRead?.cancel()
        recentRead = viewModelScope.launch {
            val recent = withContext(Dispatchers.IO) {
                LocalStorage.loadRecentlyPlayed(ctx)
            }
            _recentlyPlayed.value = recent
            homeFeedRepository.updateHistory(recent, _likedSongs.value, viewModelScope)
        }
    }

    private val stopObservingLibrary = LocalStorage.observePlaybackLibrary(
        context = ctx,
        onRecentChanged = ::readRecentTracks,
        onLikesChanged = {
            viewModelScope.launch {
                val updated = withContext(Dispatchers.IO) {
                    LocalStorage.loadLikedSongs(ctx)
                }
                _likedSongs.value = updated
                homeFeedRepository.updateHistory(_recentlyPlayed.value, updated, viewModelScope)
            }
        },
        onPlayCountsChanged = {
            viewModelScope.launch {
                val counts = withContext(Dispatchers.IO) {
                    LocalStorage.loadPlayCounts(ctx)
                }
                _playCounts.value = counts
            }
        },
    )

    init {
        viewModelScope.launch {
            val config = withContext(Dispatchers.IO) {
                StartupConfig(
                    npStyle = LocalStorage.loadNPBackgroundStyle(ctx),
                    themeStyle = LocalStorage.loadAppThemeStyle(ctx),
                    accent = LocalStorage.loadAmoledAccent(ctx),
                    cacheLimit = LocalStorage.loadCacheLimit(ctx),
                    recent = LocalStorage.loadRecentlyPlayed(ctx),
                    liked = LocalStorage.loadLikedSongs(ctx),
                    lastPlayCountry = LocalStorage.loadLastPlayCountry(ctx),
                    playCounts = LocalStorage.loadPlayCounts(ctx),
                    recentSearches = LocalStorage.loadRecentSearches(ctx),
                )
            }
            nowPlayingBackgroundStyle.value = config.npStyle
            appThemeStyle.value = config.themeStyle
            amoledAccentColor.value = config.accent
            cacheStorageLimit.value = config.cacheLimit
            _recentlyPlayed.value = config.recent
            _likedSongs.value = config.liked
            _playCounts.value = config.playCounts
            _recentSearches.value = config.recentSearches

            val currentCountry = chartCountry.value
            homeFeedRepository.loadHome(
                scope = viewModelScope,
                country = currentCountry,
                recentHistory = config.recent,
                likedSongs = config.liked,
                forceRefresh = false,
                preferCountryQuickPicks = config.lastPlayCountry != null && config.lastPlayCountry != currentCountry,
            )

            val (playlists, savedAlbumsList, savedArtistsList) = withContext(Dispatchers.IO) {
                Triple(
                    LocalStorage.loadPlaylists(ctx),
                    LocalStorage.loadSavedAlbums(ctx),
                    LocalStorage.loadSavedArtists(ctx),
                )
            }
            _playlists.value = playlists
            _savedAlbums.value = savedAlbumsList
            _savedArtists.value = savedArtistsList
            updatePlaylistSongCounts()
            refreshCacheStats()
        }
    }

    private data class StartupConfig(
        val npStyle: String,
        val themeStyle: String,
        val accent: String,
        val cacheLimit: String,
        val recent: List<SongResult>,
        val liked: List<SongResult>,
        val lastPlayCountry: String?,
        val playCounts: Map<String, Int>,
        val recentSearches: List<String>,
    )

    fun setNowPlayingBackgroundStyle(style: String) {
        nowPlayingBackgroundStyle.value = style
        LocalStorage.saveNPBackgroundStyle(ctx, style)
    }

    fun setAppThemeStyle(style: String) {
        appThemeStyle.value = style
        LocalStorage.saveAppThemeStyle(ctx, style)
    }

    fun setAmoledAccent(accent: String) {
        amoledAccentColor.value = accent
        LocalStorage.saveAmoledAccent(ctx, accent)
    }

    fun clearError() {
        _error.value = null
    }

    fun onQueryChange(query: String) {
        searchQuery.value = query
        runSearch(debounce = true)
    }

    fun onFilterChange(filter: String) {
        _selectedFilter.value = filter
        runSearch()
    }

    fun runSearch(debounce: Boolean = false) {
        searchJob?.cancel()
        val query = searchQuery.value.trim()
        val filter = _selectedFilter.value
        _searchResults.value = emptyList()
        _error.value = null
        _isLoading.value = query.isNotEmpty()
        if (query.isEmpty()) return
        if (!debounce) recordRecentSearch(query)
        searchJob = viewModelScope.launch {
            try {
                if (debounce) delay(300L)
                val response = YouTubeMusicApi.search(query, filter)
                ensureActive()
                _searchResults.value = withContext(Dispatchers.Default) {
                    parseSearchResults(response, filter)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                _error.value = "Search is unavailable. Check your connection and try again."
            } finally {
                if (coroutineContext[Job]?.isActive == true) _isLoading.value = false
            }
        }
    }

    fun recordRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val updated = (listOf(trimmed) + _recentSearches.value.filterNot { it.equals(trimmed, ignoreCase = true) }).take(12)
        if (updated == _recentSearches.value) return
        _recentSearches.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            LocalStorage.saveRecentSearches(ctx, updated)
        }
    }

    fun removeRecentSearch(query: String) {
        val updated = _recentSearches.value.filterNot { it.equals(query, ignoreCase = true) }
        _recentSearches.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            LocalStorage.saveRecentSearches(ctx, updated)
        }
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
        viewModelScope.launch(Dispatchers.IO) {
            LocalStorage.saveRecentSearches(ctx, emptyList())
        }
    }

    private fun broadcastLikeState(song: SongResult?) {
        if (song == null) return
        val isLiked = isLiked(song)
        val intent = android.content.Intent("com.example.neotune.ACTION_UPDATE_LIKE").apply {
            setPackage(ctx.packageName)
            putExtra("is_liked", isLiked)
        }
        ctx.sendBroadcast(intent)
    }

    fun selectSong(song: SongResult, clearQueue: Boolean = true, addToHistory: Boolean = true) {
        val mc = mediaController
        if (mc != null) {
            if (clearQueue) {
                mc.controllerPlaySingleSong(song.toSong(QueueTier.CONTEXT))
            } else {
                val idx = (0 until mc.mediaItemCount).firstOrNull {
                    mc.getMediaItemAt(it).mediaId == song.videoId
                }
                if (idx != null) {
                    mc.seekTo(idx, 0L)
                    mc.play()
                } else {
                    mc.controllerPlaySingleSong(song.toSong(QueueTier.CONTEXT))
                }
            }
        } else {
            _selectedSong.value = song
        }
    }

    fun playNext() {
        val player = _exoPlayer ?: return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.play()
        }
    }

    fun moveQueueSong(fromIndex: Int, toIndex: Int) {
        val player = _exoPlayer ?: return
        val curIdx = player.currentMediaItemIndex
        if (curIdx < 0) return
        val actualFrom = curIdx + 1 + fromIndex
        val actualTo = curIdx + 1 + toIndex
        if (actualFrom in (curIdx + 1) until player.mediaItemCount &&
            actualTo in (curIdx + 1) until player.mediaItemCount
        ) {
            player.moveMediaItem(actualFrom, actualTo)
        }
    }

    fun playPrevious() {
        val player = _exoPlayer ?: return
        if (player.currentPosition > 3000) {
            player.seekTo(0)
            return
        }
        if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
            player.play()
        } else {
            player.seekTo(0)
        }
    }

    fun toggleLoop() {
        mediaController?.controllerCycleRepeatMode() ?: _exoPlayer?.let { player ->
            player.repeatMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun jumpToUpcomingIndex(upcomingIndex: Int) {
        val player = _exoPlayer ?: return
        val curIdx = player.currentMediaItemIndex
        val target = curIdx + 1 + upcomingIndex
        if (target in 0 until player.mediaItemCount) {
            player.seekTo(target, 0L)
            player.play()
        }
    }

    fun toggleShuffle() {
        mediaController?.controllerToggleShuffle()
    }

    fun setAudioOutputDevice(deviceId: Int?) {
        mediaController?.setPreferredAudioDevice(deviceId)
    }

    fun toggleAutoplay() {
        val mc = mediaController
        if (mc != null) {
            mc.controllerToggleAutoplay()
        } else {
            val next = !com.example.neotune.data.settings.AppSettings.autoplay.value
            com.example.neotune.data.settings.AppSettings.setAutoplay(next)
        }
    }

    fun setSleepTimer(minutes: Int, endOfTrack: Boolean = false) {
        mediaController?.controllerSetSleepTimer(minutes, endOfTrack)
    }

    fun cancelSleepTimer() {
        mediaController?.controllerCancelSleepTimer()
    }

    fun isLiked(song: SongResult): Boolean {
        return likedSongs.value.any { it.videoId == song.videoId }
    }

    fun toggleLike(song: SongResult) {
        val currentLiked = _likedSongs.value.toMutableList()
        if (isLiked(song)) {
            currentLiked.removeAll { it.videoId == song.videoId }
        } else {
            currentLiked.add(song)
        }
        _likedSongs.value = currentLiked
        viewModelScope.launch(Dispatchers.IO) {
            LocalStorage.saveLikedSongs(ctx, currentLiked)
        }
        if (selectedSong.value?.videoId == song.videoId) {
            broadcastLikeState(song)
        }
    }

    fun createPlaylist(name: String) {
        val currentPlaylists = _playlists.value.toMutableMap()
        if (!currentPlaylists.containsKey(name)) {
            currentPlaylists[name] = emptyList()
            _playlists.value = currentPlaylists
            updatePlaylistSongCounts()
            viewModelScope.launch(Dispatchers.IO) {
                LocalStorage.savePlaylists(ctx, currentPlaylists)
            }
        }
    }

    fun deletePlaylist(name: String) {
        val currentPlaylists = _playlists.value.toMutableMap()
        currentPlaylists.remove(name)
        _playlists.value = currentPlaylists
        updatePlaylistSongCounts()
        viewModelScope.launch(Dispatchers.IO) {
            LocalStorage.savePlaylists(ctx, currentPlaylists)
        }
    }

    fun addSongToPlaylist(playlistName: String, song: SongResult) {
        val currentPlaylists = _playlists.value.toMutableMap()
        val currentSongs = currentPlaylists[playlistName]?.toMutableList() ?: mutableListOf()
        if (!currentSongs.any { it.videoId == song.videoId }) {
            currentSongs.add(song)
            currentPlaylists[playlistName] = currentSongs
            _playlists.value = currentPlaylists
            updatePlaylistSongCounts()
            viewModelScope.launch(Dispatchers.IO) {
                LocalStorage.savePlaylists(ctx, currentPlaylists)
            }
        }
    }

    fun removeSongFromPlaylist(playlistName: String, song: SongResult) {
        val currentPlaylists = _playlists.value.toMutableMap()
        val currentSongs = currentPlaylists[playlistName]?.toMutableList() ?: return
        currentSongs.removeAll { it.videoId == song.videoId }
        currentPlaylists[playlistName] = currentSongs
        _playlists.value = currentPlaylists
        updatePlaylistSongCounts()
        viewModelScope.launch(Dispatchers.IO) {
            LocalStorage.savePlaylists(ctx, currentPlaylists)
        }
    }

    fun renamePlaylist(oldName: String, newName: String) {
        val currentPlaylists = _playlists.value.toMutableMap()
        if (currentPlaylists.containsKey(oldName) && newName.isNotBlank() && newName !in currentPlaylists) {
            val songs = currentPlaylists.remove(oldName) ?: emptyList()
            currentPlaylists[newName] = songs
            _playlists.value = currentPlaylists
            updatePlaylistSongCounts()
            viewModelScope.launch(Dispatchers.IO) {
                LocalStorage.savePlaylists(ctx, currentPlaylists)
            }
        }
    }

    fun playPlaylist(playlistName: String, shuffle: Boolean = false) {
        val songs = _playlists.value[playlistName] ?: return
        if (songs.isEmpty()) return
        val listToPlay = if (shuffle) songs.shuffled() else songs
        mediaController?.controllerPlaySongs(
            songs = listToPlay.map { it.toSong(QueueTier.CONTEXT) },
            startIndex = 0,
            source = QueueSource(playlistName, PlaybackSourceType.BROWSE),
        )
    }

    fun playPlaylistSong(playlistName: String, clickedSong: SongResult) {
        val songs = _playlists.value[playlistName] ?: return
        val startIndex = songs.indexOfFirst { it.videoId == clickedSong.videoId }
        if (startIndex == -1) return
        mediaController?.controllerPlaySongs(
            songs = songs.map { it.toSong(QueueTier.CONTEXT) },
            startIndex = startIndex,
            source = QueueSource(playlistName, PlaybackSourceType.BROWSE),
        )
    }

    fun playCollection(
        title: String,
        songs: List<SongResult>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
    ) {
        if (songs.isEmpty()) return
        val listToPlay = if (shuffle) songs.shuffled() else songs
        val safeStart = if (shuffle) 0 else startIndex.coerceIn(0, listToPlay.lastIndex)
        mediaController?.controllerPlaySongs(
            songs = listToPlay.map { it.toSong(QueueTier.CONTEXT) },
            startIndex = safeStart,
            source = QueueSource(title, PlaybackSourceType.BROWSE),
        )
    }

    fun addToQueue(song: SongResult) {
        mediaController?.controllerAddToQueue(song.toSong(QueueTier.USER_QUEUE))
    }

    fun playNext(song: SongResult) {
        mediaController?.controllerPlayNext(song.toSong(QueueTier.USER_QUEUE))
    }

    fun removeFromQueue(song: SongResult) {
        val player = _exoPlayer ?: return
        val curIdx = player.currentMediaItemIndex
        val start = (curIdx + 1).coerceAtLeast(0)
        for (i in start until player.mediaItemCount) {
            if (player.getMediaItemAt(i).mediaId == song.videoId) {
                player.removeMediaItem(i)
                break
            }
        }
    }

    fun removeFromQueueAt(upcomingIndex: Int) {
        val player = _exoPlayer ?: return
        val curIdx = player.currentMediaItemIndex
        if (curIdx < 0 || upcomingIndex < 0) return
        val targetIndex = curIdx + 1 + upcomingIndex
        if (targetIndex in (curIdx + 1) until player.mediaItemCount) {
            player.removeMediaItem(targetIndex)
        }
    }

    fun movePlaylistSong(playlistName: String, fromIndex: Int, toIndex: Int) {
        val currentPlaylists = _playlists.value.toMutableMap()
        val songs = currentPlaylists[playlistName]?.toMutableList() ?: return
        if (fromIndex in songs.indices && toIndex in songs.indices) {
            val s = songs.removeAt(fromIndex)
            songs.add(toIndex, s)
            currentPlaylists[playlistName] = songs
            _playlists.value = currentPlaylists
            viewModelScope.launch(Dispatchers.IO) {
                LocalStorage.savePlaylists(ctx, currentPlaylists)
            }
        }
    }

    fun playSong(song: SongResult) {
        selectSong(song)
    }

    fun playAlbumSong(albumDetails: AlbumDetails, startIndex: Int) {
        if (startIndex !in albumDetails.tracks.indices) return
        val songs = albumDetails.tracks.map { track ->
            SongResult(
                title = track.title,
                artist = track.artists ?: albumDetails.artist,
                thumbnailUrl = albumDetails.thumbnailUrl,
                videoId = track.videoId,
                album = albumDetails.title,
                duration = track.duration,
            ).toSong(QueueTier.CONTEXT)
        }
        mediaController?.controllerPlaySongs(
            songs = songs,
            startIndex = startIndex,
            source = QueueSource(albumDetails.title, PlaybackSourceType.BROWSE),
        )
    }

    fun playAlbumShuffled(albumDetails: AlbumDetails) {
        if (albumDetails.tracks.isEmpty()) return
        val songs = albumDetails.tracks.map { track ->
            SongResult(
                title = track.title,
                artist = track.artists ?: albumDetails.artist,
                thumbnailUrl = albumDetails.thumbnailUrl,
                videoId = track.videoId,
                album = albumDetails.title,
                duration = track.duration,
            ).toSong(QueueTier.CONTEXT)
        }.shuffled()
        mediaController?.controllerPlaySongs(
            songs = songs,
            startIndex = 0,
            source = QueueSource(albumDetails.title, PlaybackSourceType.BROWSE),
        )
    }

    fun playArtistSongs(artist: ArtistDetails, startIndex: Int = 0, shuffle: Boolean = false) {
        if (artist.topSongs.isEmpty()) return
        val raw = artist.topSongs.map { song ->
            val resolvedArtist = if (song.artist.isNullOrBlank()) song.copy(artist = artist.name) else song
            resolvedArtist.toSong(QueueTier.CONTEXT)
        }
        val queue = if (shuffle) raw.shuffled() else raw
        val safeIndex = if (shuffle) 0 else startIndex.coerceIn(queue.indices)
        mediaController?.controllerPlaySongs(
            songs = queue,
            startIndex = safeIndex,
            source = QueueSource(artist.name, PlaybackSourceType.BROWSE),
        )
    }

    fun clearQueue() {
        val player = _exoPlayer ?: return
        val curIdx = player.currentMediaItemIndex
        if (curIdx >= 0 && curIdx + 1 < player.mediaItemCount) {
            player.removeMediaItems(curIdx + 1, player.mediaItemCount)
        }
    }

    fun loadArtistDetails(browseId: String) {
        lastArtistBrowseId = browseId
        viewModelScope.launch {
            _isLoadingArtistDetails.value = true
            _artistDetails.value = null
            try {
                val page = YouTubeMusicApi.getArtistPage(browseId).getOrNull()
                _artistDetails.value = page?.let { artistPage ->
                    withContext(Dispatchers.Default) {
                        val (albums, singlesAndEps) = splitArtistReleases(
                            sections = artistPage.sections,
                            artistName = artistPage.name.orEmpty(),
                        )
                        ArtistDetails(
                            name = artistPage.name?.takeIf { it.isNotBlank() } ?: return@withContext null,
                            description = artistPage.description,
                            thumbnailUrl = artistPage.thumbnailUrl,
                            topSongs = artistPage.songs.map { it.toSongResult() },
                            albums = albums,
                            singlesAndEps = singlesAndEps,
                        )
                    }
                }
            } catch (e: Exception) {
                _artistDetails.value = null
            } finally {
                _isLoadingArtistDetails.value = false
            }
        }
    }

    fun retryArtistDetails() {
        lastArtistBrowseId?.let(::loadArtistDetails)
    }

    fun openArtistByName(
        artistName: String,
        song: SongResult? = null,
        playbackSong: com.example.neotune.data.model.Song? = _selectedPlaybackSong.value,
    ) {
        val cleanName = artistName.trim()
        if (cleanName.isEmpty()) return
        val matchedRef = playbackSong
            ?.takeIf { song == null || it.videoId == song.videoId }
            ?.artists
            ?.firstOrNull { it.name.trim().equals(cleanName, ignoreCase = true) }
            ?.browseId
            ?.takeIf { it.isNotBlank() }
        if (matchedRef != null) {
            loadArtistDetails(matchedRef)
            navigateToArtistDetail.value = true
            return
        }
        searchAndNavigateToArtist(cleanName, splitPrimary = false)
    }

    fun searchAndNavigateToArtist(artistName: String, splitPrimary: Boolean = true) {
        if (isNavigatingToArtist || _isLoadingArtistDetails.value) return
        isNavigatingToArtist = true
        viewModelScope.launch {
            try {
                val query = if (splitPrimary) {
                    artistName.split(Regex("[,&]|\\b(feat|ft)\\b", RegexOption.IGNORE_CASE))
                        .firstOrNull()?.trim() ?: artistName
                } else {
                    artistName.trim()
                }
                val response = YouTubeMusicApi.search(query, "Artists")
                val results = parseSearchResults(response, "artists")
                    .filterIsInstance<ArtistResult>()
                    .filter { it.browseId != null }
                val artist = results.firstOrNull { it.name.trim().equals(query, ignoreCase = true) }
                    ?: results.firstOrNull()
                if (artist?.browseId != null) {
                    loadArtistDetails(artist.browseId)
                    navigateToArtistDetail.value = true
                }
            } catch (e: Exception) { /* silently ignore */ }
            finally {
                isNavigatingToArtist = false
            }
        }
    }

    fun searchAndNavigateToAlbum(albumName: String) {
        if (isNavigatingToAlbum || _isLoadingAlbumDetails.value) return
        isNavigatingToAlbum = true
        viewModelScope.launch {
            try {
                val response = YouTubeMusicApi.search(albumName, "Albums")
                val results = parseSearchResults(response, "albums")
                val album = results.filterIsInstance<AlbumResult>().firstOrNull { it.browseId != null }
                if (album?.browseId != null) {
                    loadAlbumDetails(album.browseId)
                    navigateToAlbumDetail.value = true
                }
            } catch (e: Exception) { /* silently ignore */ }
            finally {
                isNavigatingToAlbum = false
            }
        }
    }

    fun openArtistForSong(song: SongResult, playbackSong: com.example.neotune.data.model.Song? = _selectedPlaybackSong.value) {
        val directId = playbackSong?.takeIf { it.videoId == song.videoId }?.artistId
        if (!directId.isNullOrBlank()) {
            loadArtistDetails(directId)
            navigateToArtistDetail.value = true
            return
        }
        if (isNavigatingToArtist || _isLoadingArtistDetails.value) return
        isNavigatingToArtist = true
        viewModelScope.launch {
            try {
                val resolved = YtMusicRepository.trackLinks(song.videoId).getOrNull()
                val browseId = resolved?.artistId?.takeIf { it.isNotBlank() }
                if (browseId != null) {
                    loadArtistDetails(browseId)
                    navigateToArtistDetail.value = true
                    return@launch
                }
            } catch (_: Exception) {
            } finally {
                isNavigatingToArtist = false
            }
            song.artist?.takeIf { it.isNotBlank() }?.let { searchAndNavigateToArtist(it) }
        }
    }

    fun openAlbumForSong(song: SongResult, playbackSong: com.example.neotune.data.model.Song? = _selectedPlaybackSong.value) {
        val directId = playbackSong?.takeIf { it.videoId == song.videoId }?.albumId
        if (!directId.isNullOrBlank()) {
            loadAlbumDetails(directId)
            navigateToAlbumDetail.value = true
            return
        }
        if (isNavigatingToAlbum || _isLoadingAlbumDetails.value) return
        isNavigatingToAlbum = true
        viewModelScope.launch {
            try {
                val resolved = YtMusicRepository.trackLinks(song.videoId).getOrNull()
                val browseId = resolved?.albumId?.takeIf { it.isNotBlank() }
                if (browseId != null) {
                    loadAlbumDetails(browseId)
                    navigateToAlbumDetail.value = true
                    return@launch
                }
            } catch (_: Exception) {
            } finally {
                isNavigatingToAlbum = false
            }
            val query = song.album?.takeIf { it.isNotBlank() } ?: song.title
            searchAndNavigateToAlbum(query)
        }
    }

    fun clearArtistNavigation() { navigateToArtistDetail.value = false }
    fun clearAlbumNavigation() { navigateToAlbumDetail.value = false }

    fun setChartCountry(country: String) {
        if (country == chartCountry.value || country !in LocalStorage.chartCountries) return
        chartCountry.value = country
        viewModelScope.launch(Dispatchers.IO) {
            LocalStorage.saveChartCountry(ctx, country)
        }
        homeFeedRepository.loadHome(
            scope = viewModelScope,
            country = country,
            recentHistory = _recentlyPlayed.value,
            likedSongs = _likedSongs.value,
            forceRefresh = false,
            preferCountryQuickPicks = true,
        )
    }

    fun refreshHome() {
        homeFeedRepository.loadHome(
            scope = viewModelScope,
            country = chartCountry.value,
            recentHistory = _recentlyPlayed.value,
            likedSongs = _likedSongs.value,
            forceRefresh = true,
        )
    }

    fun retryHome() {
        homeFeedRepository.loadHome(
            scope = viewModelScope,
            country = chartCountry.value,
            recentHistory = _recentlyPlayed.value,
            likedSongs = _likedSongs.value,
            forceRefresh = true,
        )
    }

    private fun updatePlaylistSongCounts() {
        _playlistSongCounts.value = _playlists.value.mapValues { it.value.size }
    }

    private fun fetchAndQueueRecommendations(videoId: String) {
        viewModelScope.launch {
            try {
                val json = YouTubeMusicApi.getRecommended(videoId)
                if (json.isBlank()) return@launch

                val recommendedSongs = parseSongResultsOnly(json)
                if (recommendedSongs.isNotEmpty()) {
                    val currentQueue = _queue.value
                    val newSongsToAdd =
                            recommendedSongs.filter { newSong ->
                                currentQueue.none { it.videoId == newSong.videoId }
                            }
                    if (newSongsToAdd.isNotEmpty()) {
                        recommendedVideoIds.addAll(newSongsToAdd.map { it.videoId })
                        _queue.value = currentQueue + newSongsToAdd
                    }
                }
            } catch (e: Exception) {
                println("Error fetching recommendations: ${e.message}")
            }
        }
    }

    private fun parseSearchResults(json: String, filter: String): List<SearchResultItem> {
        return try {
            Json.parseToJsonElement(json).jsonArray.mapNotNull { element ->
                when (filter.lowercase()) {
                    "songs" -> parseSongFromJson(element.jsonObject)
                    "artists" -> parseArtistFromJson(element.jsonObject)
                    "albums" -> parseAlbumFromJson(element.jsonObject)
                    "playlists" -> parsePlaylistFromJson(element.jsonObject)
                    "all" -> guessResultType(element.jsonObject)
                    else -> null
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    private fun guessResultType(json: JsonElement): SearchResultItem? {
        val category = json.jsonObject["category"]?.jsonPrimitive?.content?.lowercase()
        return when {
            category == "songs" -> parseSongFromJson(json.jsonObject)
            category == "artists" -> parseArtistFromJson(json.jsonObject)
            category == "albums" -> parseAlbumFromJson(json.jsonObject)
            category == "playlists" -> parsePlaylistFromJson(json.jsonObject)
            json.jsonObject.containsKey("videoId") -> parseSongFromJson(json.jsonObject)
            else -> null
        }
    }

    private fun getThumbnailUrl(json: JsonElement): String? {
        val thumbnailNode = json.jsonObject["thumbnails"] ?: json.jsonObject["thumbnail"]
        return thumbnailNode
            ?.jsonArray
            ?.lastOrNull()
            ?.jsonObject
            ?.get("url")
            ?.jsonPrimitive
            ?.content
    }

    private fun parseSongFromJson(json: JsonElement): SongResult? {
        val obj = json.jsonObject
        return SongResult(
                title = obj["title"]?.jsonPrimitive?.content ?: return null,
                videoId = obj["videoId"]?.jsonPrimitive?.content ?: return null,
                artist =
                        obj["artists"]?.jsonArray?.joinToString(", ") {
                            it.jsonObject["name"]?.jsonPrimitive?.content ?: ""
                        },
                album = obj["album"]?.jsonObject?.get("name")?.jsonPrimitive?.content,
                duration = obj["duration"]?.jsonPrimitive?.content
                                ?: obj["length"]?.jsonPrimitive?.content,
                thumbnailUrl = getThumbnailUrl(json)
        )
    }

    private fun parseArtistFromJson(json: JsonElement): ArtistResult? {
        val obj = json.jsonObject
        return ArtistResult(
                name = obj["artist"]?.jsonPrimitive?.content
                                ?: obj["name"]?.jsonPrimitive?.content ?: return null,
                browseId = obj["browseId"]?.jsonPrimitive?.content,
                thumbnailUrl = getThumbnailUrl(json)
        )
    }

    private fun parseAlbumFromJson(json: JsonElement): AlbumResult? {
        val obj = json.jsonObject
        val artistsString =
                obj["artists"]?.jsonArray?.joinToString(", ") {
                    it.jsonObject["name"]?.jsonPrimitive?.content ?: ""
                }
        val yearString = obj["year"]?.jsonPrimitive?.content ?: obj["type"]?.jsonPrimitive?.content
        return AlbumResult(
                title = obj["title"]?.jsonPrimitive?.content ?: return null,
                artists = artistsString,
                year = yearString,
                browseId = obj["browseId"]?.jsonPrimitive?.content,
                thumbnailUrl = getThumbnailUrl(json)
        )
    }

    private fun parsePlaylistFromJson(json: JsonElement): PlaylistResult? {
        val obj = json.jsonObject
        val author =
                obj["author"]?.jsonPrimitive?.content
                        ?: obj["author"]
                                ?.jsonArray
                                ?.firstOrNull()
                                ?.jsonObject
                                ?.get("name")
                                ?.jsonPrimitive
                                ?.content
        return PlaylistResult(
                name = obj["title"]?.jsonPrimitive?.content ?: return null,
                author = author,
                songCount = obj["itemCount"]?.jsonPrimitive?.content,
                browseId = obj["browseId"]?.jsonPrimitive?.content,
                thumbnailUrl = getThumbnailUrl(json)
        )
    }

    private fun parseSongResultsOnly(json: String): List<SongResult> {
        return try {
            Json.parseToJsonElement(json).jsonArray.mapNotNull { parseSongFromJson(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun loadAlbumDetails(browseId: String) {
        lastAlbumBrowseId = browseId
        viewModelScope.launch {
            _isLoadingAlbumDetails.value = true
            _albumDetails.value = null
            try {
                val response = YouTubeMusicApi.getAlbum(browseId)
                _albumDetails.value = withContext(Dispatchers.Default) {
                    parseAlbumDetails(response)
                }
            } catch (e: Exception) {
                _albumDetails.value = null
            } finally {
                _isLoadingAlbumDetails.value = false
            }
        }
    }

    fun retryAlbumDetails() {
        lastAlbumBrowseId?.let(::loadAlbumDetails)
    }

    private fun parseAlbumDetails(json: String): AlbumDetails? {
        return try {
            val root = Json.parseToJsonElement(json).jsonObject
            val albumTitle = root["title"]?.jsonPrimitive?.content ?: return null

            val tracksList =
                    root["tracks"]?.jsonArray?.mapNotNull { trackElement ->
                        val trObj = trackElement.jsonObject
                        AlbumTrack(
                                title = trObj["title"]?.jsonPrimitive?.content
                                                ?: return@mapNotNull null,
                                videoId = trObj["videoId"]?.jsonPrimitive?.content
                                                ?: return@mapNotNull null,
                                duration = trObj["duration"]?.jsonPrimitive?.content,
                                artists =
                                        trObj["artists"]?.let { el ->
                                            if (el is JsonArray) {
                                                el.joinToString(", ") {
                                                    it.jsonObject["name"]?.jsonPrimitive?.content
                                                            ?: ""
                                                }
                                            } else {
                                                el.jsonPrimitive.content
                                            }
                                        }
                        )
                    }
                            ?: emptyList()

            AlbumDetails(
                    title = albumTitle,
                    description = root["description"]?.jsonPrimitive?.content,
                    thumbnailUrl = getThumbnailUrl(root),
                    year = root["year"]?.jsonPrimitive?.content,
                    artist =
                            root["artists"]?.jsonArray?.joinToString(", ") {
                                it.jsonObject["name"]?.jsonPrimitive?.content ?: ""
                            },
                    tracks = tracksList
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // --- Offline Cache Management Actions ---
    fun refreshCacheStats() {
        viewModelScope.launch {
            downloadedSongs.value = DownloadManager.loadRegistry(ctx)
            currentCacheSize.value = DownloadManager.getTotalCacheSize(ctx)
        }
    }

    fun toggleDownload(song: SongResult) {
        when (song.videoId) {
            in activeDownloads.value -> cancelDownload(song.videoId)
            in downloadedSongs.value -> removeDownload(song.videoId)
            else -> downloadSong(song)
        }
    }

    fun downloadSong(song: SongResult) {
        val videoId = song.videoId
        if (videoId in removingDownloads || videoId in activeDownloads.value || videoId in downloadedSongs.value) return

        activeDownloads.value = activeDownloads.value + videoId
        val job = viewModelScope.launch {
            try {
                val result = DownloadManager.downloadSongWithResult(ctx, song, cacheStorageLimit.value)
                when {
                    result.success && !result.alreadyDownloaded -> {
                        android.widget.Toast.makeText(
                            ctx,
                            "Downloaded \"${song.title}\"",
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                    }
                    !result.success -> {
                        android.widget.Toast.makeText(
                            ctx,
                            result.error ?: "Download failed for \"${song.title}\"",
                            android.widget.Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            } finally {
                activeDownloads.value = activeDownloads.value - videoId
                downloadJobs.remove(videoId)
                refreshCacheStats()
            }
        }
        downloadJobs[videoId] = job
    }

    fun cancelDownload(videoId: String) {
        removeDownload(videoId)
    }

    fun downloadPlaylist(playlistName: String) {
        val songs = playlists.value[playlistName] ?: return
        songs.forEach { song ->
            downloadSong(song)
        }
    }

    fun removeDownload(videoId: String) {
        if (!removingDownloads.add(videoId)) return
        val pending = downloadJobs[videoId]
        pending?.cancel()
        viewModelScope.launch {
            try {
                pending?.join()
                DownloadManager.deleteDownload(ctx, videoId)
                downloadedSongs.value = downloadedSongs.value - videoId
            } finally {
                removingDownloads.remove(videoId)
                refreshCacheStats()
            }
        }
    }

    fun setCacheLimit(limit: String) {
        cacheStorageLimit.value = limit
        LocalStorage.saveCacheLimit(ctx, limit)
        com.example.neotune.data.settings.AppSettings.setAudioCacheLimitBytes(
            com.example.neotune.data.settings.AppSettings.parseCacheLimitBytes(limit)
        )
        viewModelScope.launch {
            refreshCacheStats()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            DownloadManager.clearCache(ctx)
            refreshCacheStats()
        }
    }

    fun isAlbumSaved(browseId: String?, title: String? = null): Boolean {
        val current = _savedAlbums.value
        return when {
            !browseId.isNullOrBlank() -> current.any { it.browseId == browseId }
            !title.isNullOrBlank() -> current.any { it.title.equals(title, ignoreCase = true) }
            else -> false
        }
    }

    fun toggleSaveAlbum(details: AlbumDetails, browseId: String?) {
        val current = _savedAlbums.value.toMutableList()
        val existingIdx = current.indexOfFirst {
            (!browseId.isNullOrBlank() && it.browseId == browseId) ||
                (it.title.equals(details.title, ignoreCase = true) && it.artists.equals(details.artist, ignoreCase = true))
        }
        val added = if (existingIdx >= 0) {
            current.removeAt(existingIdx)
            false
        } else {
            current.add(
                0,
                AlbumResult(
                    title = details.title,
                    artists = details.artist,
                    year = details.year,
                    thumbnailUrl = details.thumbnailUrl,
                    browseId = browseId,
                ),
            )
            true
        }
        _savedAlbums.value = current
        LocalStorage.saveSavedAlbums(ctx, current)
        android.widget.Toast.makeText(
            ctx,
            if (added) "Added album to Library" else "Removed album from Library",
            android.widget.Toast.LENGTH_SHORT,
        ).show()
    }

    fun isArtistSaved(browseId: String?, name: String? = null): Boolean {
        val current = _savedArtists.value
        return when {
            !browseId.isNullOrBlank() -> current.any { it.browseId == browseId }
            !name.isNullOrBlank() -> current.any { it.name.equals(name, ignoreCase = true) }
            else -> false
        }
    }

    fun toggleSaveArtist(details: ArtistDetails, browseId: String?) {
        val current = _savedArtists.value.toMutableList()
        val existingIdx = current.indexOfFirst {
            (!browseId.isNullOrBlank() && it.browseId == browseId) ||
                it.name.equals(details.name, ignoreCase = true)
        }
        val added = if (existingIdx >= 0) {
            current.removeAt(existingIdx)
            false
        } else {
            current.add(
                0,
                ArtistResult(
                    name = details.name,
                    thumbnailUrl = details.thumbnailUrl,
                    browseId = browseId,
                ),
            )
            true
        }
        _savedArtists.value = current
        LocalStorage.saveSavedArtists(ctx, current)
        android.widget.Toast.makeText(
            ctx,
            if (added) "Following ${details.name}" else "Unfollowed ${details.name}",
            android.widget.Toast.LENGTH_SHORT,
        ).show()
    }

    fun reloadLibrary() {
        viewModelScope.launch {
            val (liked, playlists, recent) = withContext(Dispatchers.IO) {
                Triple(
                    LocalStorage.loadLikedSongs(ctx),
                    LocalStorage.loadPlaylists(ctx),
                    LocalStorage.loadRecentlyPlayed(ctx),
                )
            }
            val (albums, artists) = withContext(Dispatchers.IO) {
                LocalStorage.loadSavedAlbums(ctx) to LocalStorage.loadSavedArtists(ctx)
            }
            _likedSongs.value = liked
            _playlists.value = playlists
            _recentlyPlayed.value = recent
            _savedAlbums.value = albums
            _savedArtists.value = artists
            updatePlaylistSongCounts()
            homeFeedRepository.updateHistory(recent, liked, viewModelScope)
        }
    }

    override fun onCleared() {
        stopObservingLibrary()
        super.onCleared()
    }
}

private val SINGLE_OR_EP_REGEX = Regex("""\b(?:single|singles|ep|eps)\b""", RegexOption.IGNORE_CASE)
private val ALBUM_WORD_REGEX = Regex("""\balbums?\b""", RegexOption.IGNORE_CASE)
private val GENERIC_RELEASE_REGEX = Regex("""\b(?:releases?|discography)\b""", RegexOption.IGNORE_CASE)

/**
 * Splits an artist page's carousel shelves into separate Albums and Singles & EPs lists,
 * ignoring unrelated sections such as Videos, Featured on, Playlists, or Fans might also like.
 */
internal fun splitArtistReleases(
    sections: List<com.example.neotune.data.model.HomeShelf>,
    artistName: String,
): Pair<List<AlbumResult>, List<AlbumResult>> {
    val albums = mutableListOf<AlbumResult>()
    val singles = mutableListOf<AlbumResult>()
    val seenAlbums = mutableSetOf<String>()
    val seenSingles = mutableSetOf<String>()
    val fallbackArtist = artistName.takeIf { it.isNotBlank() }

    fun addUnique(
        target: MutableList<AlbumResult>,
        seen: MutableSet<String>,
        item: com.example.neotune.data.model.ShelfItem,
    ) {
        val id = item.browseId?.takeIf { it.isNotBlank() } ?: return
        if (item.isVideo) return
        if (!seen.add(id)) return
        target += AlbumResult(
            title = item.title,
            artists = fallbackArtist,
            year = item.subtitle.takeIf { it.isNotBlank() },
            thumbnailUrl = item.thumbnailUrl,
            browseId = id,
        )
    }

    sections.forEach { shelf ->
        val title = shelf.title
        when {
            SINGLE_OR_EP_REGEX.containsMatchIn(title) -> {
                shelf.items.forEach { addUnique(singles, seenSingles, it) }
            }
            ALBUM_WORD_REGEX.containsMatchIn(title) -> {
                shelf.items.forEach { addUnique(albums, seenAlbums, it) }
            }
            GENERIC_RELEASE_REGEX.containsMatchIn(title) -> {
                shelf.items.forEach { item ->
                    when {
                        SINGLE_OR_EP_REGEX.containsMatchIn(item.subtitle) -> addUnique(singles, seenSingles, item)
                        ALBUM_WORD_REGEX.containsMatchIn(item.subtitle) -> addUnique(albums, seenAlbums, item)
                    }
                }
            }
        }
    }

    return albums to singles
}
