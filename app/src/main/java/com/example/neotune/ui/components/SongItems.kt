package com.example.neotune.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.neotune.AlbumResult
import com.example.neotune.ArtistResult
import com.example.neotune.PlaylistResult
import com.example.neotune.SearchViewModel
import com.example.neotune.SongOptionsSheet
import com.example.neotune.SongResult
import androidx.compose.ui.platform.LocalView
import com.example.neotune.data.model.CARD_ART_PX
import com.example.neotune.data.model.ROW_ART_PX
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.utils.ArtworkImage

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HorizontalSongItem(
        song: SongResult,
        onSongClick: (SongResult) -> Unit,
        viewModel: SearchViewModel,
        onViewArtist: (() -> Unit)? = null,
        onViewAlbum: (() -> Unit)? = null
) {
        var showOptionsSheet by remember { mutableStateOf(false) }
        val view = LocalView.current

        Column(
                modifier =
                        Modifier.width(140.dp)
                                .combinedClickable(
                                        onClick = {
                                            onSongClick(song)
                                        },
                                        onLongClick = {
                                            NeotuneHaptics.playLongPress(view)
                                            showOptionsSheet = true
                                        }
                                )
                                .padding(bottom = 8.dp)
        ) {
                if (song.thumbnailUrl != null) {
                        ArtworkImage(
                                url = song.thumbnailUrl,
                                basePx = CARD_ART_PX,
                                contentDescription = song.title,
                                contentScale = ContentScale.Crop,
                                modifier =
                                        Modifier.size(140.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                )
                        )
                } else {
                        Box(
                                modifier =
                                        Modifier.size(140.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                ),
                                contentAlignment = Alignment.Center
                        ) {
                                Icon(
                                        Icons.Default.MusicNote,
                                        contentDescription = "Song",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                        }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                        song.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                )
                if (song.artist != null) {
                        Text(
                                song.artist,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                }
        }

        if (showOptionsSheet) {
                val isDownloaded = viewModel.downloadedSongs.value.containsKey(song.videoId)
                val isDownloading = viewModel.activeDownloads.value.contains(song.videoId)
                SongOptionsSheet(
                        song = song,
                        isLiked = viewModel.isLiked(song),
                        onDismiss = { showOptionsSheet = false },
                        onPlayNext = { viewModel.playNext(song) },
                        onAddToPlaylist = {
                            viewModel.songToAddToPlaylist.value = song
                            viewModel.showAddToPlaylistSheet.value = true
                        },
                        onAddToQueue = { viewModel.addToQueue(song) },
                        onLike = { viewModel.toggleLike(song) },
                        onViewArtist = {
                            if (onViewArtist != null) onViewArtist.invoke()
                            else song.artist?.let { viewModel.searchAndNavigateToArtist(it) }
                        },
                        onViewAlbum = {
                            if (onViewAlbum != null) onViewAlbum.invoke()
                            else song.album?.let { viewModel.searchAndNavigateToAlbum(it) }
                        },
                        isDownloaded = isDownloaded,
                        isDownloading = isDownloading,
                        onDownloadToggle = {
                            viewModel.toggleDownload(song)
                        }
                )
        }
}

@Composable
fun HorizontalAlbumItem(album: AlbumResult, onAlbumClick: (AlbumResult) -> Unit) {
        val view = LocalView.current
        Column(
                modifier =
                        Modifier.width(140.dp)
                                .clickable {
                                    NeotuneHaptics.playClick(view)
                                    onAlbumClick(album)
                                }
                                .padding(bottom = 8.dp)
        ) {
                if (album.thumbnailUrl != null) {
                        ArtworkImage(
                                url = album.thumbnailUrl,
                                basePx = CARD_ART_PX,
                                contentDescription = album.title,
                                contentScale = ContentScale.Crop,
                                modifier =
                                        Modifier.size(140.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                )
                        )
                } else {
                        Box(
                                modifier =
                                        Modifier.size(140.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                ),
                                contentAlignment = Alignment.Center
                        ) {
                                Icon(
                                        Icons.Default.Album,
                                        contentDescription = "Album",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                        }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                        album.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                )
                if (album.year != null) {
                        Text(
                                album.year,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                }
        }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRowItem(
        song: SongResult,
        onSongClick: (SongResult) -> Unit,
        viewModel: SearchViewModel,
        onViewArtist: (() -> Unit)? = null,
        onViewAlbum: (() -> Unit)? = null,
        showMoreButton: Boolean = false,
) {
        var showOptionsSheet by remember { mutableStateOf(false) }
        val view = LocalView.current

        SwipeableSongRow(song = song, viewModel = viewModel) {
        Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                        Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                        onClick = {
                                            onSongClick(song)
                                        },
                                        onLongClick = {
                                            NeotuneHaptics.playLongPress(view)
                                            showOptionsSheet = true
                                        }
                                )
                                .padding(horizontal = 4.dp, vertical = 8.dp)
        ) {
                if (song.thumbnailUrl != null) {
                        ArtworkImage(
                                url = song.thumbnailUrl,
                                basePx = ROW_ART_PX,
                                contentDescription = song.title,
                                contentScale = ContentScale.Crop,
                                modifier =
                                        Modifier.size(54.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                )
                        )
                } else {
                        Box(
                                modifier =
                                        Modifier.size(54.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                ),
                                contentAlignment = Alignment.Center
                        ) {
                                Icon(
                                        Icons.Default.MusicNote,
                                        contentDescription = "Song",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                        }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                        Text(
                                song.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                        )
                        Text(
                                song.artist ?: "Unknown Artist",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                        )
                }
                val isDownloaded = viewModel.downloadedSongs.value.containsKey(song.videoId)
                val isDownloading = viewModel.activeDownloads.value.contains(song.videoId)

                if (isDownloading) {
                        CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                } else if (isDownloaded) {
                        Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Downloaded",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                }

                if (song.duration != null) {
                        Text(
                                song.duration,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp)
                        )
                }

                if (showMoreButton) {
                        IconButton(
                                onClick = {
                                        NeotuneHaptics.playTick(view)
                                        showOptionsSheet = true
                                },
                                modifier = Modifier.size(36.dp),
                        ) {
                                Icon(
                                        imageVector = androidx.compose.material.icons.Icons.Default.MoreVert,
                                        contentDescription = "Song options",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                )
                        }
                }
        }
        }

        if (showOptionsSheet) {
                val isDownloaded = viewModel.downloadedSongs.value.containsKey(song.videoId)
                val isDownloading = viewModel.activeDownloads.value.contains(song.videoId)
                SongOptionsSheet(
                        song = song,
                        isLiked = viewModel.isLiked(song),
                        onDismiss = { showOptionsSheet = false },
                        onPlayNext = { viewModel.playNext(song) },
                        onAddToPlaylist = {
                            viewModel.songToAddToPlaylist.value = song
                            viewModel.showAddToPlaylistSheet.value = true
                        },
                        onAddToQueue = { viewModel.addToQueue(song) },
                        onLike = { viewModel.toggleLike(song) },
                        onViewArtist = {
                            if (onViewArtist != null) onViewArtist.invoke()
                            else viewModel.openArtistForSong(song)
                        },
                        onViewArtistName = { artistName ->
                            if (onViewArtist != null) onViewArtist.invoke()
                            else viewModel.openArtistByName(artistName, song)
                        },
                        onViewAlbum = {
                            if (onViewAlbum != null) onViewAlbum.invoke()
                            else viewModel.openAlbumForSong(song)
                        },
                        onSongDetails = { viewModel.songForDetails.value = song },
                        isDownloaded = isDownloaded,
                        isDownloading = isDownloading,
                        onDownloadToggle = {
                            viewModel.toggleDownload(song)
                        }
                )
        }
}

@Composable
fun AlbumRowItem(album: AlbumResult, onClick: () -> Unit) {
        val view = LocalView.current
        Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                        Modifier.fillMaxWidth()
                                .clickable {
                                    NeotuneHaptics.playClick(view)
                                    onClick()
                                }
                                .padding(vertical = 8.dp)
        ) {
                if (album.thumbnailUrl != null) {
                        ArtworkImage(
                                url = album.thumbnailUrl,
                                basePx = ROW_ART_PX,
                                contentDescription = album.title,
                                contentScale = ContentScale.Crop,
                                modifier =
                                        Modifier.size(56.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                )
                        )
                } else {
                        Box(
                                modifier =
                                        Modifier.size(56.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                ),
                                contentAlignment = Alignment.Center
                        ) {
                                Icon(
                                        Icons.Default.Album,
                                        contentDescription = "Album",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                        }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                        Text(
                                album.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                                collectionSubtitle("Album", album.artists),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                        )
                }
        }
}

@Composable
fun PlaylistRowItem(
    playlist: PlaylistResult,
    onClick: () -> Unit = {},
) {
        Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                        Modifier.fillMaxWidth()
                                .clickable { onClick() }
                                .padding(vertical = 8.dp)
        ) {
                if (playlist.thumbnailUrl != null) {
                        ArtworkImage(
                                url = playlist.thumbnailUrl,
                                basePx = ROW_ART_PX,
                                contentDescription = playlist.name,
                                contentScale = ContentScale.Crop,
                                modifier =
                                        Modifier.size(56.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                )
                        )
                } else {
                        Box(
                                modifier =
                                        Modifier.size(56.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                ),
                                contentAlignment = Alignment.Center
                        ) {
                                Icon(
                                        Icons.AutoMirrored.Filled.PlaylistPlay,
                                        contentDescription = "Playlist",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                        }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                        Text(
                                playlist.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                                collectionSubtitle("Playlist", playlist.author),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                        )
                }
        }
}

@Composable
fun ArtistRowItem(artist: ArtistResult, onClick: () -> Unit) {
        val view = LocalView.current
        Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                        Modifier.fillMaxWidth()
                                .clickable {
                                    NeotuneHaptics.playClick(view)
                                    onClick()
                                }
                                .padding(vertical = 8.dp)
        ) {
                if (artist.thumbnailUrl != null) {
                        ArtworkImage(
                                url = artist.thumbnailUrl,
                                basePx = ROW_ART_PX,
                                contentDescription = artist.name,
                                contentScale = ContentScale.Crop,
                                modifier =
                                        Modifier.size(56.dp)
                                                .clip(CircleShape)
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                )
                        )
                } else {
                        Box(
                                modifier =
                                        Modifier.size(56.dp)
                                                .clip(CircleShape)
                                                .background(
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                ),
                                contentAlignment = Alignment.Center
                        ) {
                                Icon(
                                        Icons.Default.Person,
                                        contentDescription = "Artist",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                        }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                        Text(
                                artist.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                                "Artist",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                }
        }
}

private fun collectionSubtitle(kind: String, credit: String?): String {
    val parts = credit.orEmpty().split(" • ").map { it.trim() }.filter { it.isNotEmpty() }
    return (listOf(kind) + parts.dropWhile { it.equals(kind, ignoreCase = true) }).joinToString(" • ")
}
