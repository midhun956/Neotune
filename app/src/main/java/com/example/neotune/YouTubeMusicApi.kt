package com.example.neotune

import com.example.neotune.data.YtMusicRepository
import com.example.neotune.data.innertube.Innertube
import com.example.neotune.data.innertube.StreamResolver
import com.example.neotune.data.model.ArtistPage
import com.example.neotune.data.model.BrowseItem
import com.example.neotune.data.model.BrowseType
import com.example.neotune.data.model.HomeFeed
import com.example.neotune.data.model.HomeShelf
import com.example.neotune.data.model.MoodGenreSection
import com.example.neotune.data.model.SearchFilter
import com.example.neotune.data.model.SearchResult
import com.example.neotune.data.model.Song
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * NeoTune's native on-device YouTube Music API facade backed by BitChord's
 * [YtMusicRepository] and [StreamResolver].
 *
 * Completely serverless and account-free: no FastAPI, no Python, no yt-dlp, no cookies.
 */
object YouTubeMusicApi {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    // ─── Native Typed API ─────────────────────────────────────────────────────

    suspend fun searchPage(query: String, filter: SearchFilter): Result<YtMusicRepository.SearchPage> =
        YtMusicRepository.searchPage(query, filter)

    suspend fun searchContinuation(token: String, filter: SearchFilter): Result<YtMusicRepository.SearchPage> =
        YtMusicRepository.searchContinuation(token, filter)

    suspend fun searchSuggestions(input: String): Result<List<String>> =
        YtMusicRepository.searchSuggestions(input)

    suspend fun searchTypeahead(input: String): Result<YtMusicRepository.SearchPage> =
        YtMusicRepository.searchTypeahead(input)

    suspend fun getArtistPage(browseId: String): Result<ArtistPage> =
        YtMusicRepository.artistPage(browseId)

    suspend fun getBrowseSongs(browseId: String): Result<YtMusicRepository.SongPage> =
        YtMusicRepository.browseSongs(browseId)

    suspend fun getMoreSongs(token: String): Result<YtMusicRepository.SongPage> =
        YtMusicRepository.moreSongs(token)

    suspend fun getAllSongs(browseId: String): Result<List<Song>> =
        YtMusicRepository.allSongs(browseId)

    suspend fun getHomeFeed(): Result<HomeFeed> =
        YtMusicRepository.home()

    suspend fun getMoreHome(token: String): Result<HomeFeed> =
        YtMusicRepository.moreHome(token)

    suspend fun getExploreShelves(): Result<List<HomeShelf>> =
        YtMusicRepository.homeSupplement("FEmusic_explore")

    suspend fun getMoodAndGenres(): Result<List<MoodGenreSection>> =
        YtMusicRepository.moodAndGenres()

    suspend fun getRadio(videoId: String): Result<List<Song>> =
        YtMusicRepository.radio(videoId)

    suspend fun resolveStreamUrl(videoId: String): String? =
        runCatching { StreamResolver.resolve(videoId) }.getOrNull()

    // ─── Compatibility Facade for Existing ViewModel/UI Callers ───────────────

    suspend fun search(query: String, scope: String?): String {
        val filter = when (scope?.lowercase()) {
            "songs" -> SearchFilter.SONGS
            "artists" -> SearchFilter.ARTISTS
            "albums" -> SearchFilter.ALBUMS
            "playlists" -> SearchFilter.PLAYLISTS
            else -> SearchFilter.ALL
        }
        val page = YtMusicRepository.searchPage(query, filter).getOrThrow()
        return encodeSearchResults(page.rows)
    }

    suspend fun getArtist(browseId: String): String {
        val page = YtMusicRepository.artistPage(browseId).getOrNull() ?: return "{}"
        val albumItems = page.sections
            .flatMap { it.items }
            .filter { it.browseId != null }
        return buildJsonObject {
            put("name", page.name ?: "")
            page.description?.let { put("description", it) }
            page.thumbnailUrl?.let { url ->
                put("thumbnails", buildJsonArray { add(buildJsonObject { put("url", url) }) })
            }
            put("songs", buildJsonObject {
                put("results", buildJsonArray { page.songs.forEach { add(encodeSong(it)) } })
            })
            put("albums", buildJsonObject {
                put("results", buildJsonArray {
                    albumItems.forEach { item ->
                        add(buildJsonObject {
                            put("title", item.title)
                            put("artists", buildJsonArray {
                                add(buildJsonObject { put("name", item.subtitle) })
                            })
                            item.browseId?.let { put("browseId", it) }
                            item.thumbnailUrl?.let { url ->
                                put("thumbnails", buildJsonArray { add(buildJsonObject { put("url", url) }) })
                            }
                        })
                    }
                })
            })
        }.toString()
    }

    suspend fun getAlbum(browseId: String): String {
        val page = YtMusicRepository.browseSongs(browseId).getOrNull() ?: return "{}"
        val header = page.header
        return buildJsonObject {
            put("title", header?.title ?: "")
            page.description?.let { put("description", it) }
            header?.thumbnailUrl?.let { url ->
                put("thumbnails", buildJsonArray { add(buildJsonObject { put("url", url) }) })
            }
            header?.subtitle?.let { sub ->
                put("artists", buildJsonArray { add(buildJsonObject { put("name", sub) }) })
            }
            put("tracks", buildJsonArray {
                page.songs.forEach { song ->
                    add(buildJsonObject {
                        put("title", song.title)
                        put("videoId", song.videoId)
                        song.durationText?.let { put("duration", it) }
                        put("artists", buildJsonArray {
                            add(buildJsonObject { put("name", song.artist) })
                        })
                    })
                }
            })
        }.toString()
    }

    suspend fun getRecommended(videoId: String? = null): String {
        val seedId = videoId ?: return "[]"
        val songs = YtMusicRepository.radio(seedId).getOrDefault(emptyList())
        return encodeSongList(songs)
    }

    suspend fun getTrending(country: String = Innertube.currentRegion): String =
        encodeSongList(YtMusicRepository.regionalCharts(country).getOrNull()?.songs.orEmpty())

    suspend fun getStreamInfo(videoId: String): Pair<String, String>? {
        val url = runCatching { StreamResolver.resolve(videoId) }.getOrNull() ?: return null
        val mime = com.example.neotune.data.NerdStats.resolvedMime(videoId) ?: "audio/mp4"
        return url to mime
    }

    // ─── JSON Encoding Helpers ────────────────────────────────────────────────

    private fun encodeSongList(songs: List<Song>): String {
        val arr = buildJsonArray {
            songs.forEach { add(encodeSong(it)) }
        }
        return json.encodeToString(JsonArray.serializer(), arr)
    }

    private fun encodeSong(s: Song): JsonObject = buildJsonObject {
        put("title", s.title)
        put("videoId", s.videoId)
        put("artists", buildJsonArray { add(buildJsonObject { put("name", s.artist) }) })
        s.albumName?.let { put("album", buildJsonObject { put("name", it) }) }
        s.durationText?.let { put("duration", it) }
        s.thumbnailUrl?.let { url ->
            put("thumbnails", buildJsonArray { add(buildJsonObject { put("url", url) }) })
        }
    }

    private fun encodeSearchResults(results: List<SearchResult>): String {
        val arr = buildJsonArray {
            results.forEach { result ->
                when (result) {
                    is SearchResult.TopTrack -> add(encodeSearchSong(result.song))
                    is SearchResult.Track -> add(encodeSearchSong(result.song))
                    is SearchResult.Browse -> add(encodeBrowseItem(result.item))
                }
            }
        }
        return json.encodeToString(JsonArray.serializer(), arr)
    }

    private fun encodeSearchSong(s: Song): JsonObject = buildJsonObject {
        put("category", "songs")
        put("title", s.title)
        put("videoId", s.videoId)
        put("artists", buildJsonArray { add(buildJsonObject { put("name", s.artist) }) })
        s.albumName?.let { put("album", buildJsonObject { put("name", it) }) }
        s.durationText?.let { put("duration", it) }
        s.thumbnailUrl?.let { url ->
            put("thumbnails", buildJsonArray { add(buildJsonObject { put("url", url) }) })
        }
    }

    private fun encodeBrowseItem(item: BrowseItem): JsonObject = buildJsonObject {
        val category = when (item.type) {
            BrowseType.ARTIST -> "artists"
            BrowseType.ALBUM -> "albums"
            BrowseType.PLAYLIST -> "playlists"
            BrowseType.OTHER -> "playlists"
        }
        put("category", category)
        if (item.type == BrowseType.ARTIST) {
            put("name", item.title)
        } else {
            put("title", item.title)
        }
        if (item.type == BrowseType.ALBUM) {
            put("artists", buildJsonArray { add(buildJsonObject { put("name", item.subtitle) }) })
        } else if (item.type == BrowseType.PLAYLIST) {
            put("author", item.subtitle)
        }
        put("browseId", item.browseId)
        item.thumbnailUrl?.let { url ->
            put("thumbnails", buildJsonArray { add(buildJsonObject { put("url", url) }) })
        }
    }
}
