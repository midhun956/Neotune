package com.example.neotune.data

import android.content.Context
import android.net.Uri
import com.example.neotune.LocalStorage
import com.example.neotune.SongResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class NeoTuneBackup(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val likedSongs: List<SongResult> = emptyList(),
    val playlists: Map<String, List<SongResult>> = emptyMap(),
    val recentlyPlayed: List<SongResult> = emptyList(),
)

/**
 * Local-only backup export & import via Android Storage Access Framework (SAF).
 */
object LocalBackupManager {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    suspend fun exportToUri(context: Context, uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val liked = LocalStorage.loadLikedSongs(context)
            val playlists = LocalStorage.loadPlaylists(context)
            val recent = LocalStorage.loadRecentlyPlayed(context)
            val backup = NeoTuneBackup(
                likedSongs = liked,
                playlists = playlists,
                recentlyPlayed = recent,
            )
            val encoded = json.encodeToString(backup)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(encoded.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file")
            liked.size + playlists.values.sumOf { it.size }
        }
    }

    suspend fun importFromUri(context: Context, uri: Uri): Result<NeoTuneBackup> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: error("Unable to open backup file")
            val backup = json.decodeFromString<NeoTuneBackup>(text)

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

            backup
        }
    }
}
