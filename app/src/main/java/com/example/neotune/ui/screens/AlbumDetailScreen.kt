package com.example.neotune.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import com.example.neotune.AlbumTrack
import com.example.neotune.SearchViewModel
import com.example.neotune.SongOptionsSheet
import com.example.neotune.SongResult
import com.example.neotune.data.model.HEADER_ART_PX
import com.example.neotune.data.model.artworkAt
import com.example.neotune.data.model.durationMillis
import com.example.neotune.ui.components.FloatingDetailTopBar
import com.example.neotune.ui.components.LocalDockClearance
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.components.mochyPressScale
import com.example.neotune.ui.components.rememberArtworkAccentColor

@Composable
fun AlbumDetailScreen(viewModel: SearchViewModel, onBack: () -> Unit) {
    val albumDetails by viewModel.albumDetails
    val isLoading by viewModel.isLoadingAlbumDetails
    val selectedSong by viewModel.selectedSong
    val downloadedSongs by viewModel.downloadedSongs
    val listState = rememberLazyListState()
    val scrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 140 }
    }
    var optionsSong by remember { mutableStateOf<SongResult?>(null) }
    var descriptionExpanded by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val view = LocalView.current
    val bgColor = MaterialTheme.colorScheme.background
    val isLight = bgColor.luminance() > 0.5f
    val accentColor by rememberArtworkAccentColor(
        url = albumDetails?.thumbnailUrl,
        fallback = MaterialTheme.colorScheme.primaryContainer,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            albumDetails == null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Album,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Could not load album details",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Check your connection and try again.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FilledTonalButton(onClick = { viewModel.retryAlbumDetails() }) {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry")
                            }
                            TextButton(onClick = onBack) { Text("Back") }
                        }
                    }
                }
            }
            else -> {
                val details = albumDetails!!
                val totalMinutes = remember(details.tracks) {
                    val totalMs = details.tracks.sumOf { it.duration.durationMillis() }
                    if (totalMs > 0L) (totalMs / 60_000L).coerceAtLeast(1L) else 0L
                }
                val metaLine = remember(details.year, details.tracks.size, totalMinutes) {
                    listOfNotNull(
                        details.year?.takeIf { it.isNotBlank() },
                        "${details.tracks.size} ${if (details.tracks.size == 1) "song" else "songs"}",
                        totalMinutes.takeIf { it > 0L }?.let { "$it min" },
                    ).joinToString(" • ")
                }
                val artRequest = remember(details.thumbnailUrl, context) {
                    details.thumbnailUrl.artworkAt(HEADER_ART_PX)?.let { url ->
                        ImageRequest.Builder(context)
                            .data(url)
                            .size(HEADER_ART_PX)
                            .precision(Precision.INEXACT)
                            .crossfade(true)
                            .build()
                    }
                }

                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    item(key = "album_header", contentType = "album_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to accentColor.copy(alpha = if (isLight) 0.42f else 0.56f),
                                        0.55f to accentColor.copy(alpha = if (isLight) 0.14f else 0.22f),
                                        1.0f to bgColor,
                                    ),
                                )
                                .statusBarsPadding()
                                .padding(start = 20.dp, end = 20.dp, top = 60.dp, bottom = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(212.dp)
                                    .shadow(20.dp, RoundedCornerShape(18.dp))
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Album,
                                    contentDescription = "Album",
                                    modifier = Modifier.size(72.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (artRequest != null) {
                                    AsyncImage(
                                        model = artRequest,
                                        contentDescription = details.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = details.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            details.artist?.takeIf { it.isNotBlank() }?.let { artist ->
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = artist,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { viewModel.searchAndNavigateToArtist(artist) }
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                            if (metaLine.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = metaLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            if (details.tracks.isNotEmpty()) {
                                Spacer(Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    val playInteraction = remember { MutableInteractionSource() }
                                    Button(
                                        onClick = {
                                            NeotuneHaptics.playClick(view)
                                            viewModel.playAlbumSong(details, 0)
                                        },
                                        shape = RoundedCornerShape(50),
                                        interactionSource = playInteraction,
                                        modifier = Modifier
                                            .weight(1f)
                                            .mochyPressScale(playInteraction, 0.95f),
                                        contentPadding = PaddingValues(vertical = 12.dp),
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Play", fontWeight = FontWeight.SemiBold)
                                    }
                                    val shuffleInteraction = remember { MutableInteractionSource() }
                                    FilledTonalButton(
                                        onClick = {
                                            NeotuneHaptics.playClick(view)
                                            viewModel.playAlbumShuffled(details)
                                        },
                                        shape = RoundedCornerShape(50),
                                        interactionSource = shuffleInteraction,
                                        modifier = Modifier
                                            .weight(1f)
                                            .mochyPressScale(shuffleInteraction, 0.95f),
                                        contentPadding = PaddingValues(vertical = 12.dp),
                                    ) {
                                        Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Shuffle", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            val savedAlbums by viewModel.savedAlbums
                            val albumBrowseId = viewModel.currentAlbumBrowseId
                            val isSaved = remember(savedAlbums, albumBrowseId, details.title) {
                                viewModel.isAlbumSaved(albumBrowseId, details.title)
                            }
                            Spacer(Modifier.height(10.dp))
                            val saveInteraction = remember { MutableInteractionSource() }
                            androidx.compose.material3.OutlinedButton(
                                onClick = {
                                    NeotuneHaptics.playTick(view)
                                    viewModel.toggleSaveAlbum(details, albumBrowseId)
                                },
                                shape = RoundedCornerShape(50),
                                interactionSource = saveInteraction,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .mochyPressScale(saveInteraction, 0.97f),
                                contentPadding = PaddingValues(vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = if (isSaved) {
                                        Icons.Default.CheckCircle
                                    } else {
                                        androidx.compose.material.icons.Icons.Default.Album
                                    },
                                    contentDescription = null,
                                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isSaved) "In library" else "Add to library",
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            details.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                Spacer(Modifier.height(14.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { descriptionExpanded = !descriptionExpanded }
                                        .animateContentSize(),
                                ) {
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = if (descriptionExpanded) Int.MAX_VALUE else 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        )
                    }

                    itemsIndexed(
                        items = details.tracks,
                        key = { index, track -> "${index}_${track.videoId}" },
                        contentType = { _, _ -> "album_track" },
                    ) { index, track ->
                        val isPlayingThis = selectedSong?.videoId == track.videoId
                        val isDownloaded = downloadedSongs.containsKey(track.videoId)
                        val trackSong = remember(track, details) {
                            SongResult(
                                title = track.title,
                                artist = track.artists ?: details.artist,
                                thumbnailUrl = details.thumbnailUrl,
                                videoId = track.videoId,
                                album = details.title,
                                duration = track.duration,
                            )
                        }
                        com.example.neotune.ui.components.SwipeableSongRow(
                            song = trackSong,
                            viewModel = viewModel,
                        ) {
                            AlbumTrackRowItem(
                                track = track,
                                trackNumber = index + 1,
                                fallbackArtist = details.artist,
                                isCurrentTrack = isPlayingThis,
                                isDownloaded = isDownloaded,
                                onClick = { viewModel.playAlbumSong(details, index) },
                                onMoreClick = { optionsSong = trackSong },
                            )
                        }
                    }

                    item(key = "album_clearance", contentType = "clearance") {
                        Spacer(modifier = Modifier.height(24.dp + LocalDockClearance.current.value))
                    }
                }
            }
        }

        FloatingDetailTopBar(
            title = albumDetails?.title.orEmpty(),
            scrolled = scrolled && albumDetails != null,
            onBack = onBack,
        )
    }

    optionsSong?.let { song ->
        val isDownloaded = downloadedSongs.containsKey(song.videoId)
        val isDownloading = viewModel.activeDownloads.value.contains(song.videoId)
        SongOptionsSheet(
            song = song,
            isLiked = viewModel.isLiked(song),
            onDismiss = { optionsSong = null },
            onPlayNext = { viewModel.playNext(song) },
            onAddToPlaylist = {
                viewModel.songToAddToPlaylist.value = song
                viewModel.showAddToPlaylistSheet.value = true
            },
            onAddToQueue = { viewModel.addToQueue(song) },
            onLike = { viewModel.toggleLike(song) },
            onViewArtist = { viewModel.openArtistForSong(song) },
            onViewArtistName = { artistName -> viewModel.openArtistByName(artistName, song) },
            onViewAlbum = {},
            onSongDetails = { viewModel.songForDetails.value = song },
            showViewAlbum = false,
            isDownloaded = isDownloaded,
            isDownloading = isDownloading,
            onDownloadToggle = { viewModel.toggleDownload(song) },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumTrackRowItem(
    track: AlbumTrack,
    trackNumber: Int,
    fallbackArtist: String?,
    isCurrentTrack: Boolean,
    isDownloaded: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val view = LocalView.current
    val titleColor = if (isCurrentTrack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val artistText = track.artists?.takeIf { it.isNotBlank() } ?: fallbackArtist

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    NeotuneHaptics.playLongPress(view)
                    onMoreClick()
                },
            )
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(34.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isCurrentTrack) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = "Playing",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Text(
                    text = trackNumber.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.Medium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isDownloaded) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Downloaded",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            if (!artistText.isNullOrBlank()) {
                Text(
                    text = artistText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        track.duration?.takeIf { it.isNotBlank() }?.let { dur ->
            Text(
                text = dur,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        IconButton(onClick = {
            NeotuneHaptics.playTick(view)
            onMoreClick()
        }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Track options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
