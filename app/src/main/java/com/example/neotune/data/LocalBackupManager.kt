package com.example.neotune.data

import android.content.Context
import android.net.Uri
import com.example.neotune.AlbumResult
import com.example.neotune.ArtistResult
import com.example.neotune.LocalStorage
import com.example.neotune.SongResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class NeoTuneBackup(
    val version: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val likedSongs: List<SongResult> = emptyList(),
    val playlists: Map<String, List<SongResult>> = emptyMap(),
    val recentlyPlayed: List<SongResult> = emptyList(),
    val savedAlbums: List<AlbumResult> = emptyList(),
    val savedArtists: List<ArtistResult> = emptyList(),
    val playCounts: Map<String, Int> = emptyMap(),
)

/**
 * Local-only backup export & import via Android Storage Access Framework (SAF).
 * Backward compatible with v1 backups.
 */
object LocalBackupManager {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    internal fun encodeBackup(backup: NeoTuneBackup): String = json.encodeToString(backup)

    internal fun decodeBackup(raw: String): NeoTuneBackup = json.decodeFromString<NeoTuneBackup>(raw)

    internal fun mergePlayCounts(existing: Map<String, Int>, incoming: Map<String, Int>): Map<String, Int> {
        val merged = existing.toMutableMap()
        incoming.forEach { (videoId, count) ->
            if (videoId.isNotBlank() && count > 0) {
                merged[videoId] = maxOf(merged[videoId] ?: 0, count)
            }
        }
        return if (merged.size > 120) {
            merged.entries.sortedByDescending { it.value }.take(120).associate { it.key to it.value }
        } else {
            merged
        }
    }

    suspend fun exportToUri(context: Context, uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val liked = LocalStorage.loadLikedSongs(context)
            val playlists = LocalStorage.loadPlaylists(context)
            val recent = LocalStorage.loadRecentlyPlayed(context)
            val savedAlbums = LocalStorage.loadSavedAlbums(context)
            val savedArtists = LocalStorage.loadSavedArtists(context)
            val playCounts = LocalStorage.loadPlayCounts(context)
            val backup = NeoTuneBackup(
                version = 2,
                likedSongs = liked,
                playlists = playlists,
                recentlyPlayed = recent,
                savedAlbums = savedAlbums,
                savedArtists = savedArtists,
                playCounts = playCounts,
            )
            val encoded = encodeBackup(backup)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(encoded.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file")
            liked.size + playlists.values.sumOf { it.size } + savedAlbums.size + savedArtists.size
        }
    }

    suspend fun importFromUri(context: Context, uri: Uri): Result<NeoTuneBackup> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: error("Unable to open backup file")
            val backup = decodeBackup(text)

            // Non-destructive merge with existing local library
            val existingLiked = LocalStorage.loadLikedSongs(context).toMutableList()
            backup.likedSongs.forEach { song ->
                if (existingLiked.none { it.videoId == song.videoId }) {
                    existingLiked.add(song)
                }
            }
            LocalStorage.saveLikedSongs(context, existingLiked)

            val existingPlaylists = LocalStorage.loadPlaylists(context).toMutableMap()
            backup.playlists.forEach { (name, songs) ->
                val target = existingPlaylists[name]?.toMutableList() ?: mutableListOf()
                songs.forEach { song ->
                    if (target.none { it.videoId == song.videoId }) {
                        target.add(song)
                    }
                }
                existingPlaylists[name] = target
            }
            LocalStorage.savePlaylists(context, existingPlaylists)

            val existingRecent = LocalStorage.loadRecentlyPlayed(context).toMutableList()
            backup.recentlyPlayed.forEach { song ->
                if (existingRecent.none { it.videoId == song.videoId }) {
                    existingRecent.add(song)
                }
            }
            LocalStorage.saveRecentlyPlayed(context, existingRecent.take(50))

            val existingAlbums = LocalStorage.loadSavedAlbums(context).toMutableList()
            backup.savedAlbums.forEach { album ->
                if (existingAlbums.none { it.browseId == album.browseId }) {
                    existingAlbums.add(album)
                }
            }
            LocalStorage.saveSavedAlbums(context, existingAlbums)

            val existingArtists = LocalStorage.loadSavedArtists(context).toMutableList()
            backup.savedArtists.forEach { artist ->
                if (existingArtists.none { it.browseId == artist.browseId }) {
                    existingArtists.add(artist)
                }
            }
            LocalStorage.saveSavedArtists(context, existingArtists)

            if (backup.playCounts.isNotEmpty()) {
                val mergedCounts = mergePlayCounts(LocalStorage.loadPlayCounts(context), backup.playCounts)
                LocalStorage.savePlayCounts(context, mergedCounts)
            }

            backup
        }
    }
}
