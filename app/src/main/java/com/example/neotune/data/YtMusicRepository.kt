/*
 * Ported from BitChord (com.music.bitchord.data.YtMusicRepository), GPL-3.0-or-later.
 * Account/cookie/library-write endpoints omitted to keep NeoTune strictly account-free.
 */
package com.example.neotune.data

import com.example.neotune.data.DebugLog as Log
import com.example.neotune.data.innertube.Innertube
import com.example.neotune.data.innertube.InnertubeParser
import com.example.neotune.data.model.ArtistPage
import com.example.neotune.data.model.BrowseType
import com.example.neotune.data.model.HomeFeed
import com.example.neotune.data.model.HomeShelf
import com.example.neotune.data.model.MoodGenreSection
import com.example.neotune.data.model.SearchFilter
import com.example.neotune.data.model.SearchResult
import com.example.neotune.data.model.ShelfItem
import com.example.neotune.data.model.Song
import com.example.neotune.data.model.WatchTarget
import com.example.neotune.data.model.isExactArtistMatch
import com.example.neotune.data.model.normalizedArtistName
import com.example.neotune.data.model.preferSongsOverVideos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.util.concurrent.ConcurrentHashMap

/** Suspend API over Innertube. Every call returns a Result so the UI can show real errors. */
object YtMusicRepository {

    private const val TAG = "NeoTune"
    private val moodGenreShelfCache = ConcurrentHashMap<String, List<HomeShelf>>()
    private val showByToken = ConcurrentHashMap<String, String>()

    const val MAX_PAGES = 10

    val HOME_SUPPLEMENT_BROWSE_IDS = listOf(
        "FEmusic_new_releases",
        "FEmusic_explore",
    )

    suspend fun home(): Result<HomeFeed> = call("home") {
        val home = Innertube.browse("FEmusic_home")
        HomeFeed(InnertubeParser.parseHome(home), InnertubeParser.continuationToken(home))
    }

    @androidx.compose.runtime.Immutable
    data class RegionalCharts(val songs: List<Song>, val otherCharts: List<ShelfItem>)

    suspend fun regionalCharts(country: String): Result<RegionalCharts> = call("charts:$country") {
        val region = country.takeUnless { it == "ZZ" }
        val charts = InnertubeParser.parseTwoRowItemsDeep(Innertube.charts(country))
            .filter { it.browseId?.startsWith("VL") == true }
            .distinctBy { it.browseId }
        val audioCharts = charts.filterNot {
            it.title.contains("video", ignoreCase = true) ||
                it.title.contains("live", ignoreCase = true)
        }
        val chartPool = audioCharts.ifEmpty { charts }
        val featured = chartPool.firstOrNull {
            it.title.contains("Top Songs", ignoreCase = true) ||
                it.title.startsWith("Daily Top Music", ignoreCase = true)
        }
            ?: chartPool.firstOrNull { it.title.startsWith("Daily Top", ignoreCase = true) }
            ?: chartPool.firstOrNull { it.title.startsWith("Weekly Top", ignoreCase = true) }
            ?: chartPool.firstOrNull { it.title.startsWith("Trending", ignoreCase = true) }
            ?: chartPool.firstOrNull { it.title.contains("Top", ignoreCase = true) }
            ?: error("No regional chart available")
        val rawSongs = browseSongs(
            browseId = requireNotNull(featured.browseId),
            region = region,
            useVisitorData = false,
        ).getOrThrow().songs.distinctBy { it.videoId }
        val songs = rawSongs.preferSongsOverVideos(minPreferredCount = 6)
        check(songs.isNotEmpty()) { "Regional chart has no playable tracks" }
        val otherCharts = audioCharts.filter {
            it.browseId != featured.browseId && !it.title.startsWith("Trending", ignoreCase = true)
        }
        RegionalCharts(songs, otherCharts)
    }

    suspend fun homeSupplement(browseId: String): Result<List<HomeShelf>> = call("home:$browseId") {
        shelvesOf(browseId)
    }

    suspend fun moreHome(token: String): Result<HomeFeed> = call("home:more") {
        val response = Innertube.browseContinuation(token)
        HomeFeed(
            shelves = InnertubeParser.parseHomeContinuation(response),
            continuation = InnertubeParser.continuationToken(response),
        )
    }

    private suspend fun shelvesOf(browseId: String): List<HomeShelf> =
        InnertubeParser.parseHome(Innertube.browse(browseId))

    suspend fun moodAndGenres(): Result<List<MoodGenreSection>> = call("moods-and-genres") {
        InnertubeParser.parseMoodAndGenres(Innertube.browse("FEmusic_moods_and_genres"))
    }

    suspend fun moodGenreShelves(browseId: String, params: String?): Result<List<HomeShelf>> {
        val key = "$browseId:${params.orEmpty()}"
        moodGenreShelfCache[key]?.let { return Result.success(it) }
        return call("mood-genre:$browseId") {
            InnertubeParser.parseHome(Innertube.browse(browseId, params))
        }.also { result -> result.getOrNull()?.let { moodGenreShelfCache.putIfAbsent(key, it) } }
    }

    data class SearchPage(
        val rows: List<SearchResult>,
        val continuation: String?,
    )

    suspend fun searchPage(query: String, filter: SearchFilter): Result<SearchPage> =
        call("search:${filter.name}") {
            InnertubeParser.parseSearchPage(
                Innertube.search(query, filter.params),
                includeVideos = filter == SearchFilter.VIDEOS,
            ).let { page ->
                SearchPage(page.rows.distinctBy { it.identityKey() }, page.continuation)
            }
        }

    suspend fun searchContinuation(token: String, filter: SearchFilter): Result<SearchPage> =
        call("search:continuation") {
            InnertubeParser.parseSearchPage(
                Innertube.searchContinuation(token),
                includeVideos = filter == SearchFilter.VIDEOS,
            ).let { page ->
                SearchPage(page.rows.distinctBy { it.identityKey() }, page.continuation)
            }
        }

    suspend fun search(query: String, filter: SearchFilter): Result<List<SearchResult>> =
        searchPage(query, filter).map { it.rows }

    private fun SearchResult.identityKey(): String = when (this) {
        is SearchResult.TopTrack -> "v:${song.videoId}"
        is SearchResult.Track -> "v:${song.videoId}"
        is SearchResult.Browse -> "b:${item.browseId}"
    }

    suspend fun searchSuggestions(input: String): Result<List<String>> =
        call("suggest") {
            InnertubeParser.parseSearchSuggestions(Innertube.searchSuggestions(input))
        }

    suspend fun searchTypeahead(input: String): Result<SearchPage> =
        call("typeahead:$input") {
            val cards = InnertubeParser.parseSearchSuggestionEntities(Innertube.searchSuggestions(input))
                .distinctBy { it.identityKey() }
            if (cards.isNotEmpty()) return@call SearchPage(cards, continuation = null)
            InnertubeParser.parseSearchPage(
                Innertube.searchTypeahead(input),
                includeVideos = false,
            ).let { page ->
                SearchPage(page.rows.distinctBy { it.identityKey() }, page.continuation)
            }
        }

    suspend fun radio(videoId: String, preferVideo: Boolean = false, region: String? = Innertube.currentRegion): Result<List<Song>> =
        call("radio:$videoId:$preferVideo") {
            val queue = InnertubeParser.parseWatchQueue(Innertube.next(videoId, region), preferVideo = preferVideo)
            if (preferVideo) queue else queue.preferSongsOverVideos()
        }

    suspend fun watchQueue(target: WatchTarget): Result<List<Song>> = call("watch:${target.playlistId}") {
        InnertubeParser.parseWatchQueue(
            Innertube.nextPlaylist(target.playlistId, target.videoId, target.params),
        ).filterNot { it.isVideo }
    }

    suspend fun findArtistPageId(name: String): Result<String?> = call("artistByName:$name") {
        if (normalizedArtistName(name).isEmpty()) return@call null
        val filter = SearchFilter.ARTISTS
        InnertubeParser.parseSearchPage(Innertube.search(name, filter.params)).rows
            .filterIsInstance<SearchResult.Browse>()
            .map { it.item }
            .firstOrNull { it.type == BrowseType.ARTIST && isExactArtistMatch(it.title, name) }
            ?.browseId
    }

    suspend fun trackLinks(videoId: String): Result<Song> = call("links:$videoId") {
        InnertubeParser.parseWatchQueue(Innertube.next(videoId))
            .firstOrNull { it.videoId == videoId }
            ?: error("no watch entry for $videoId")
    }

    data class SongPage(
        val songs: List<Song>,
        val continuation: String?,
        val suggested: List<Song> = emptyList(),
        val header: InnertubeParser.BrowseHeader? = null,
        val description: String? = null,
    )

    suspend fun browseSongs(
        browseId: String,
        region: String? = null,
        useVisitorData: Boolean = true,
    ): Result<SongPage> = call("browse:$browseId") {
        val response = Innertube.browse(
            browseId = browseId,
            region = region ?: Innertube.currentRegion,
            useVisitorData = useVisitorData,
        )
        if (browseId.startsWith("MPREb")) {
            albumPageOf(response)
        } else {
            pageOf(response)
        }
    }

    private suspend fun albumPageOf(albumResponse: JsonObject): SongPage {
        val metadata = pageOf(albumResponse)
        val playlist = albumPlaylistOf(albumResponse, metadata.songs.size) ?: return metadata
        return pageOf(playlist).copy(
            header = metadata.header,
            description = metadata.description,
        )
    }

    private suspend fun albumPlaylistOf(albumResponse: JsonObject, albumRows: Int): JsonObject? {
        val playlistId = InnertubeParser.parseAlbumPlaylistId(albumResponse) ?: return null
        val response = try {
            Innertube.browse("VL${playlistId.removePrefix("VL")}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "album playlist $playlistId failed, keeping album rows: ${e.message}")
            return null
        }
        val shelf = InnertubeParser.parsePlaylistShelf(response)
        val rows = (shelf?.songs ?: InnertubeParser.collectSongsDeep(response)).size
        val more = (shelf?.continuation ?: InnertubeParser.continuationToken(response)) != null
        if (rows < albumRows && !more) {
            Log.w(TAG, "album playlist $playlistId has $rows rows vs album's $albumRows, keeping album rows")
            return null
        }
        return response
    }

    suspend fun moreSongs(token: String): Result<SongPage> = call("browse:more") {
        pageOf(Innertube.browseContinuation(token), showByToken[token])
    }

    private fun pageOf(response: JsonObject, show: String? = null): SongPage {
        val header = InnertubeParser.parseBrowseHeader(response)
        InnertubeParser.parsePlaylistShelf(response)?.let { shelf ->
            return SongPage(shelf.songs, shelf.continuation, shelf.suggested, header = header)
        }
        val podcast = InnertubeParser.podcastShow(response) ?: show
        val continuation = InnertubeParser.continuationToken(response)
        if (podcast != null && continuation != null) showByToken[continuation] = podcast
        return SongPage(
            songs = InnertubeParser.collectSongsDeep(response, podcast).distinctBy { it.videoId },
            continuation = continuation,
            header = header,
            description = InnertubeParser.parseDescription(response),
        )
    }

    suspend fun allSongs(browseId: String): Result<List<Song>> = call("all:$browseId") {
        songsPaged(browseId).ifEmpty { error("No tracks here") }
    }

    private suspend fun songsPaged(browseId: String): List<Song> {
        val out = LinkedHashMap<String, Song>()
        var response = Innertube.browse(browseId)
        if (browseId.startsWith("MPREb")) {
            val albumRows = InnertubeParser.collectSongsDeep(response).size
            albumPlaylistOf(response, albumRows)?.let { response = it }
        }
        var page = 1
        val show = InnertubeParser.podcastShow(response)
        while (true) {
            val shelf = InnertubeParser.parsePlaylistShelf(response)
            (shelf?.songs ?: InnertubeParser.collectSongsDeep(response, show)).forEach { out[it.videoId] = it }
            val token = shelf?.continuation ?: InnertubeParser.continuationToken(response)
            if (token == null || page++ >= MAX_PAGES) break
            response = runCatching { Innertube.browseContinuation(token) }.getOrNull() ?: break
        }
        return out.values.toList()
    }

    private suspend fun itemsPaged(browseId: String, params: String? = null): List<ShelfItem> {
        val out = LinkedHashMap<String, ShelfItem>()
        var response = Innertube.browse(browseId, params)
        var page = 1
        while (true) {
            val parsed = InnertubeParser.parseLibraryItemPage(response)
            parsed.items.forEach { item ->
                val key = item.browseId ?: item.videoId ?: "${item.title}\n${item.subtitle}"
                out.putIfAbsent(key, item)
            }
            val token = parsed.continuation ?: break
            if (page++ >= MAX_PAGES) break
            response = runCatching { Innertube.browseContinuation(token) }.getOrNull() ?: break
        }
        return out.values.toList()
    }

    suspend fun artistPage(browseId: String): Result<ArtistPage> = call("artist:$browseId") {
        val page = InnertubeParser.parseArtistPage(Innertube.browse(browseId))
        coroutineScope {
            val fullSongsDeferred = async {
                page.moreSongsBrowseId?.let { playlistId ->
                    runCatching { songsPaged(playlistId) }.getOrNull()
                }
            }
            val shelvesDeferred = page.sections.map { shelf ->
                async {
                    val moreBrowseId = shelf.moreBrowseId
                    if (moreBrowseId != null) {
                        val fullItems = runCatching {
                            itemsPaged(moreBrowseId, shelf.moreParams)
                        }.getOrNull()
                        if (!fullItems.isNullOrEmpty()) {
                            shelf.copy(items = fullItems)
                        } else {
                            shelf
                        }
                    } else {
                        shelf
                    }
                }
            }
            val fullSongs = fullSongsDeferred.await()
            val fullShelves = shelvesDeferred.awaitAll()
            val resolvedSongs = (if (!fullSongs.isNullOrEmpty()) fullSongs else page.songs)
                .preferSongsOverVideos(minPreferredCount = 3)
            page.copy(songs = resolvedSongs, sections = fullShelves)
        }
    }

    private suspend inline fun <T> call(name: String, crossinline block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "$name failed: ${e.message}")
                Result.failure(e)
            }
        }
}
