package com.example.neotune.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.neotune.AlbumResult
import com.example.neotune.SearchViewModel
import com.example.neotune.SongOptionsSheet
import com.example.neotune.SongResult
import com.example.neotune.data.model.CARD_ART_PX
import com.example.neotune.data.model.HEADER_ART_PX
import com.example.neotune.data.model.ROW_ART_PX
import com.example.neotune.data.model.artworkAt
import com.example.neotune.ui.components.FloatingDetailTopBar
import com.example.neotune.ui.components.LocalDockClearance
import com.example.neotune.ui.components.LocalReduceMotion
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.components.mochyPressScale

@Composable
fun ArtistDetailScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onSongClick: (SongResult) -> Unit,
    onAlbumClick: (AlbumResult) -> Unit,
) {
    val artistDetails by viewModel.artistDetails
    val isLoading by viewModel.isLoadingArtistDetails
    val selectedSong by viewModel.selectedSong
    val downloadedSongs by viewModel.downloadedSongs
    val listState = rememberLazyListState()
    var showAllSongs by remember(artistDetails?.name) { mutableStateOf(false) }
    var expandedReleaseSection by remember(artistDetails?.name) { mutableStateOf<ArtistReleaseSection?>(null) }
    var descriptionExpanded by remember(artistDetails?.name) { mutableStateOf(false) }
    var optionsSong by remember { mutableStateOf<SongResult?>(null) }

    val context = LocalContext.current
    val view = LocalView.current

    when {
        isLoading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(12.dp)
                        .align(Alignment.TopStart)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), CircleShape),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        }
        artistDetails == null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(12.dp)
                        .align(Alignment.TopStart)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), CircleShape),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Could not load artist details",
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
                        FilledTonalButton(onClick = { viewModel.retryArtistDetails() }) {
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
            val details = artistDetails!!
            val reduceMotion = LocalReduceMotion.current
            val scrolled by remember {
                derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 260 }
            }
            val heroArtRequest = remember(details.thumbnailUrl, context) {
                details.thumbnailUrl.artworkAt(HEADER_ART_PX)?.let { url ->
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(HEADER_ART_PX)
                        .precision(Precision.INEXACT)
                        .crossfade(true)
                        .build()
                }
            }
            val visibleSongs = remember(details.topSongs, showAllSongs) {
                if (showAllSongs || details.topSongs.size <= 5) details.topSongs else details.topSongs.take(5)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
            ) {
                // Full-bleed Hero Header extending smoothly under the status bar
                item(key = "artist_hero", contentType = "artist_hero") {
                    val bgColor = MaterialTheme.colorScheme.background
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                            .clipToBounds(),
                    ) {
                        if (heroArtRequest != null) {
                            AsyncImage(
                                model = heroArtRequest,
                                contentDescription = details.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        if (!reduceMotion && listState.firstVisibleItemIndex == 0) {
                                            translationY = listState.firstVisibleItemScrollOffset * 0.35f
                                        }
                                    },
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = details.name,
                                    modifier = Modifier.size(100.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Gradient scrim readable in both light and dark themes
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.36f),
                                        0.32f to Color.Transparent,
                                        0.58f to bgColor.copy(alpha = 0.56f),
                                        0.84f to bgColor.copy(alpha = 0.92f),
                                        1.0f to bgColor,
                                    ),
                                ),
                        )

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = details.name,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val totalReleases = details.albums.size + details.singlesAndEps.size
                            val statsText = listOfNotNull(
                                details.topSongs.takeIf { it.isNotEmpty() }?.let { "${it.size} top tracks" },
                                totalReleases.takeIf { it > 0 }?.let { "$it release${if (it == 1) "" else "s"}" },
                            ).joinToString(" • ")
                            if (statsText.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = statsText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Play & Shuffle Actions
                if (details.topSongs.isNotEmpty()) {
                    item(key = "artist_actions", contentType = "artist_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val playInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = {
                                    NeotuneHaptics.playClick(view)
                                    viewModel.playArtistSongs(details, startIndex = 0, shuffle = false)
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
                                    viewModel.playArtistSongs(details, startIndex = 0, shuffle = true)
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
                        val savedArtists by viewModel.savedArtists
                        val artistBrowseId = viewModel.currentArtistBrowseId
                        val isFollowing = remember(savedArtists, artistBrowseId, details.name) {
                            viewModel.isArtistSaved(artistBrowseId, details.name)
                        }
                        val followInteraction = remember { MutableInteractionSource() }
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                NeotuneHaptics.playTick(view)
                                viewModel.toggleSaveArtist(details, artistBrowseId)
                            },
                            shape = RoundedCornerShape(50),
                            interactionSource = followInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 8.dp)
                                .mochyPressScale(followInteraction, 0.97f),
                            contentPadding = PaddingValues(vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = if (isFollowing) Icons.Default.CheckCircle else Icons.Default.Person,
                                contentDescription = null,
                                tint = if (isFollowing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isFollowing) "Following" else "Follow",
                                fontWeight = FontWeight.SemiBold,
                                color = if (isFollowing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    item(key = "artist_songs_header", contentType = "section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Top Songs",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            if (details.topSongs.size > 5) {
                                TextButton(onClick = { showAllSongs = !showAllSongs }) {
                                    Text(if (showAllSongs) "Show less" else "See all (${details.topSongs.size})")
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = visibleSongs,
                        key = { index, song -> "${index}_${song.videoId}" },
                        contentType = { _, _ -> "artist_song_row" },
                    ) { index, song ->
                        com.example.neotune.ui.components.SwipeableSongRow(
                            song = song,
                            viewModel = viewModel,
                        ) {
                            ArtistSongRow(
                                rank = index + 1,
                                song = song,
                                fallbackArtist = details.name,
                                isCurrentTrack = selectedSong?.videoId == song.videoId,
                                isDownloaded = downloadedSongs.containsKey(song.videoId),
                                onClick = { viewModel.playArtistSongs(details, startIndex = index) },
                                onMoreClick = { optionsSong = song },
                            )
                        }
                    }
                }

                // Albums Carousel Section
                if (details.albums.isNotEmpty()) {
                    item(key = "artist_albums", contentType = "artist_albums") {
                        ArtistReleaseCarousel(
                            title = ArtistReleaseSection.ALBUMS.title,
                            items = details.albums,
                            onShowAll = { expandedReleaseSection = ArtistReleaseSection.ALBUMS },
                            onAlbumClick = onAlbumClick,
                        )
                    }
                }

                // Singles & EPs Carousel Section
                if (details.singlesAndEps.isNotEmpty()) {
                    item(key = "artist_singles_eps", contentType = "artist_singles_eps") {
                        ArtistReleaseCarousel(
                            title = ArtistReleaseSection.SINGLES_AND_EPS.title,
                            items = details.singlesAndEps,
                            onShowAll = { expandedReleaseSection = ArtistReleaseSection.SINGLES_AND_EPS },
                            onAlbumClick = onAlbumClick,
                        )
                    }
                }

                // About Section
                details.description?.takeIf { it.isNotBlank() }?.let { desc ->
                    item(key = "artist_about", contentType = "artist_about") {
                        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                            Text(
                                text = "About",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { descriptionExpanded = !descriptionExpanded }
                                    .animateContentSize(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = if (descriptionExpanded) Int.MAX_VALUE else 4,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (desc.length > 160) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (descriptionExpanded) "Show less" else "Read more",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "artist_clearance", contentType = "clearance") {
                    Spacer(modifier = Modifier.height(24.dp + LocalDockClearance.current.value))
                }
            }

            FloatingDetailTopBar(
                title = details.name,
                scrolled = scrolled,
                onBack = onBack,
                forceLightIcons = true,
            )

            AnimatedVisibility(
                visible = expandedReleaseSection != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                val activeSection = expandedReleaseSection
                val sectionItems = when (activeSection) {
                    ArtistReleaseSection.ALBUMS -> details.albums
                    ArtistReleaseSection.SINGLES_AND_EPS -> details.singlesAndEps
                    null -> emptyList()
                }
                BackHandler(enabled = activeSection != null) {
                    expandedReleaseSection = null
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { expandedReleaseSection = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeSection?.title.orEmpty(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = details.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(148.dp),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 6.dp,
                            bottom = 24.dp + LocalDockClearance.current.value,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        gridItemsIndexed(
                            items = sectionItems,
                            key = { index, album -> "${index}_${album.browseId ?: album.title}" },
                        ) { _, album ->
                            ArtistAlbumCard(
                                album = album,
                                onClick = {
                                    expandedReleaseSection = null
                                    onAlbumClick(album)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            }
        }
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
            onViewAlbum = { viewModel.openAlbumForSong(song) },
            onSongDetails = { viewModel.songForDetails.value = song },
            showViewArtist = false,
            isDownloaded = isDownloaded,
            isDownloading = isDownloading,
            onDownloadToggle = { viewModel.toggleDownload(song) },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtistSongRow(
    rank: Int,
    song: SongResult,
    fallbackArtist: String,
    isCurrentTrack: Boolean,
    isDownloaded: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val artRequest = remember(song.thumbnailUrl, context) {
        song.thumbnailUrl.artworkAt(ROW_ART_PX)?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(ROW_ART_PX)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }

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
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.width(26.dp), contentAlignment = Alignment.Center) {
            if (isCurrentTrack) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = "Playing",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Text(
                    text = rank.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (artRequest != null) {
                AsyncImage(
                    model = artRequest,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.Medium,
                    color = if (isCurrentTrack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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
            val subtitle = listOfNotNull(
                song.album?.takeIf { it.isNotBlank() },
                song.artist?.takeIf { it.isNotBlank() && it != fallbackArtist },
            ).joinToString(" • ").ifEmpty { fallbackArtist }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        song.duration?.takeIf { it.isNotBlank() }?.let { dur ->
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
                contentDescription = "Song options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private enum class ArtistReleaseSection(val title: String) {
    ALBUMS("Albums"),
    SINGLES_AND_EPS("Singles & EPs"),
}

@Composable
private fun ArtistReleaseCarousel(
    title: String,
    items: List<AlbumResult>,
    onShowAll: () -> Unit,
    onAlbumClick: (AlbumResult) -> Unit,
) {
    val view = LocalView.current
    val listState = rememberLazyListState()
    Column(modifier = Modifier.padding(top = 18.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Show all",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        NeotuneHaptics.playTick(view)
                        onShowAll()
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = items,
                key = { index, album -> "${index}_${album.browseId ?: album.title}" },
                contentType = { _, _ -> "artist_album_card" },
            ) { _, album ->
                ArtistAlbumCard(album = album, onClick = { onAlbumClick(album) })
            }
        }
    }
}

@Composable
private fun ArtistAlbumCard(
    album: AlbumResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(146.dp),
) {
    val context = LocalContext.current
    val view = LocalView.current
    val artRequest = remember(album.thumbnailUrl, context) {
        album.thumbnailUrl.artworkAt(CARD_ART_PX)?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(CARD_ART_PX)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                NeotuneHaptics.playClick(view)
                onClick()
            }
            .padding(bottom = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Album,
                contentDescription = album.title,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
            )
            if (artRequest != null) {
                AsyncImage(
                    model = artRequest,
                    contentDescription = album.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        album.year?.takeIf { it.isNotBlank() }?.let { yr ->
            Text(
                text = yr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
