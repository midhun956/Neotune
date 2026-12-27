package com.example.neotune

import android.content.Context
import android.content.SharedPreferences
import com.example.neotune.data.model.ShelfItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

object LocalStorage {
    private const val PREFS_NAME = "neotune_prefs"
    private const val KEY_LIKED_SONGS = "liked_songs"
    private const val KEY_PLAYLISTS = "playlists"
    private const val KEY_RECENTLY_PLAYED = "recently_played"
    private const val KEY_NP_BACKGROUND_STYLE = "np_background_style"

    private val json = Json { ignoreUnknownKeys = true }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun observePlaybackLibrary(
        context: Context,
        onRecentChanged: () -> Unit,
        onLikesChanged: () -> Unit,
        onPlayCountsChanged: () -> Unit = {},
    ): () -> Unit {
        val preferences = prefs(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                KEY_RECENTLY_PLAYED -> onRecentChanged()
                KEY_LIKED_SONGS -> onLikesChanged()
                KEY_PLAY_COUNTS -> onPlayCountsChanged()
            }
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    @Serializable
    data class ChartSnapshot(val songs: List<SongResult>, val playlists: List<ShelfItem>)

    fun loadChartSnapshot(context: Context, country: String): ChartSnapshot? {
        val cache = context.getSharedPreferences("regional_chart_$country", Context.MODE_PRIVATE)
        val encoded = cache.getString("snapshot", null) ?: return null
        return try {
            json.decodeFromString<ChartSnapshot>(encoded)
        } catch (_: SerializationException) {
            null
        }
    }

    fun saveChartSnapshot(context: Context, country: String, snapshot: ChartSnapshot) {
        context.getSharedPreferences("regional_chart_$country", Context.MODE_PRIVATE)
            .edit().putString("snapshot", json.encodeToString(snapshot)).apply()
    }

    fun loadChartCountry(context: Context): String {
        val saved = prefs(context).getString("chart_country", null)
        return saved?.takeIf { it in chartCountries }
            ?: java.util.Locale.getDefault().country.takeIf { it in chartCountries } ?: "ZZ"
    }

    fun saveChartCountry(context: Context, code: String) {
        prefs(context).edit().putString("chart_country", code).apply()
    }

    fun loadLastPlayCountry(context: Context): String? =
        prefs(context).getString("last_play_country", null)

    // Markets offered by the anonymous YouTube Music charts country menu. ZZ is worldwide.
    val chartCountries = ("ZZ AR AU AT BE BO BR CA CL CO CR CZ DK DO EC EG SV EE FI FR DE GT HN HK HU IS IN ID IE IL IT " +
        "JP KE LU MY MX NL NZ NI NG NO PA PY PE PH PL PT RO RU SA RS SG ZA KR ES SE CH TW TZ TH TR UG UA AE GB US UY VN ZW").split(" ")

    // --- Liked Songs ---
    fun saveLikedSongs(context: Context, songs: List<SongResult>) {
        val encoded = json.encodeToString(ListSerializer(SongResult.serializer()), songs)
        prefs(context).edit().putString(KEY_LIKED_SONGS, encoded).apply()
    }

    fun loadLikedSongs(context: Context): List<SongResult> {
        val encoded = prefs(context).getString(KEY_LIKED_SONGS, null) ?: return emptyList()
        return try {
            json.decodeFromString(ListSerializer(SongResult.serializer()), encoded)
        } catch (e: Exception) {
            emptyList()
        }
    }

    // --- Playlists ---
    fun savePlaylists(context: Context, playlists: Map<String, List<SongResult>>) {
        val encoded = json.encodeToString(
            MapSerializer(String.serializer(), ListSerializer(SongResult.serializer())),
            playlists
        )
        prefs(context).edit().putString(KEY_PLAYLISTS, encoded).apply()
    }

    fun loadPlaylists(context: Context): Map<String, List<SongResult>> {
        val encoded = prefs(context).getString(KEY_PLAYLISTS, null) ?: return emptyMap()
        return try {
            json.decodeFromString(
                MapSerializer(String.serializer(), ListSerializer(SongResult.serializer())),
                encoded
            )
        } catch (e: Exception) {
            emptyMap()
        }
    }

    // --- Recently Played ---
    fun saveRecentlyPlayed(context: Context, songs: List<SongResult>) {
        val encoded = json.encodeToString(ListSerializer(SongResult.serializer()), songs)
        prefs(context).edit()
            .putString(KEY_RECENTLY_PLAYED, encoded)
            .putString("last_play_country", loadChartCountry(context))
            .apply()
    }

    fun loadRecentlyPlayed(context: Context): List<SongResult> {
        val encoded = prefs(context).getString(KEY_RECENTLY_PLAYED, null) ?: return emptyList()
        return try {
            json.decodeFromString(ListSerializer(SongResult.serializer()), encoded)
        } catch (e: Exception) {
            emptyList()
        }
    }

    // --- Now Playing Background Style ---
    fun saveNPBackgroundStyle(context: Context, style: String) {
        prefs(context).edit().putString(KEY_NP_BACKGROUND_STYLE, style).apply()
    }

    fun loadNPBackgroundStyle(context: Context): String {
        return prefs(context).getString(KEY_NP_BACKGROUND_STYLE, "gradient") ?: "gradient"
    }

    // --- App Theme Style ---
    fun saveAppThemeStyle(context: Context, style: String) {
        prefs(context).edit().putString("app_theme_style", style).apply()
    }

    fun loadAppThemeStyle(context: Context): String {
        return prefs(context).getString("app_theme_style", "amoled") ?: "amoled"
    }

    // --- AMOLED Accent Color ---
    fun saveAmoledAccent(context: Context, accent: String) {
        prefs(context).edit().putString("amoled_accent_color", accent).apply()
    }

    fun loadAmoledAccent(context: Context): String {
        return prefs(context).getString("amoled_accent_color", "purple") ?: "purple"
    }

    // --- Cache Storage Limit ---
    fun saveCacheLimit(context: Context, limit: String) {
        prefs(context).edit().putString("cache_storage_limit", limit).apply()
    }

    fun loadCacheLimit(context: Context): String {
        return prefs(context).getString("cache_storage_limit", "1.0 GB") ?: "1.0 GB"
    }

    // --- Play Counts (powers "On repeat" hero curation) ---
    private const val KEY_PLAY_COUNTS = "play_counts"
    private const val MAX_PLAY_COUNT_ENTRIES = 120

    fun loadPlayCounts(context: Context): Map<String, Int> {
        val encoded = prefs(context).getString(KEY_PLAY_COUNTS, null) ?: return emptyMap()
        return try {
            json.decodeFromString(MapSerializer(String.serializer(), Int.serializer()), encoded)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun incrementPlayCount(context: Context, videoId: String): Map<String, Int> {
        if (videoId.isBlank()) return loadPlayCounts(context)
        val current = loadPlayCounts(context).toMutableMap()
        current[videoId] = (current[videoId] ?: 0) + 1
        val trimmed = if (current.size > MAX_PLAY_COUNT_ENTRIES) {
            current.entries.sortedByDescending { it.value }.take(MAX_PLAY_COUNT_ENTRIES).associate { it.key to it.value }
        } else {
            current
        }
        val encoded = json.encodeToString(MapSerializer(String.serializer(), Int.serializer()), trimmed)
        prefs(context).edit().putString(KEY_PLAY_COUNTS, encoded).apply()
        return trimmed
    }

    fun savePlayCounts(context: Context, counts: Map<String, Int>) {
        val trimmed = if (counts.size > MAX_PLAY_COUNT_ENTRIES) {
            counts.entries.sortedByDescending { it.value }.take(MAX_PLAY_COUNT_ENTRIES).associate { it.key to it.value }
        } else {
            counts
        }
        val encoded = json.encodeToString(MapSerializer(String.serializer(), Int.serializer()), trimmed)
        prefs(context).edit().putString(KEY_PLAY_COUNTS, encoded).apply()
    }

    // --- Recent Search Queries ---
    private const val KEY_RECENT_SEARCHES = "recent_searches"
    private const val MAX_RECENT_SEARCHES = 12

    fun loadRecentSearches(context: Context): List<String> {
        val encoded = prefs(context).getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        return try {
            json.decodeFromString(ListSerializer(String.serializer()), encoded)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRecentSearches(context: Context, queries: List<String>) {
        val normalized = queries.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_RECENT_SEARCHES)
        val encoded = json.encodeToString(ListSerializer(String.serializer()), normalized)
        prefs(context).edit().putString(KEY_RECENT_SEARCHES, encoded).apply()
    }

    // --- Saved Albums (Library) ---
    private const val KEY_SAVED_ALBUMS = "saved_albums"

    fun loadSavedAlbums(context: Context): List<AlbumResult> {
        val encoded = prefs(context).getString(KEY_SAVED_ALBUMS, null) ?: return emptyList()
        return try {
            json.decodeFromString(ListSerializer(AlbumResult.serializer()), encoded)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSavedAlbums(context: Context, albums: List<AlbumResult>) {
        val encoded = json.encodeToString(ListSerializer(AlbumResult.serializer()), albums)
        prefs(context).edit().putString(KEY_SAVED_ALBUMS, encoded).apply()
    }

    // --- Saved / Followed Artists (Library) ---
    private const val KEY_SAVED_ARTISTS = "saved_artists"

    fun loadSavedArtists(context: Context): List<ArtistResult> {
        val encoded = prefs(context).getString(KEY_SAVED_ARTISTS, null) ?: return emptyList()
        return try {
            json.decodeFromString(ListSerializer(ArtistResult.serializer()), encoded)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSavedArtists(context: Context, artists: List<ArtistResult>) {
        val encoded = json.encodeToString(ListSerializer(ArtistResult.serializer()), artists)
        prefs(context).edit().putString(KEY_SAVED_ARTISTS, encoded).apply()
    }
}
