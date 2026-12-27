package com.example.neotune.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.neotune.AlbumResult
import com.example.neotune.ArtistResult
import com.example.neotune.Playlist
import com.example.neotune.PlaylistCard
import com.example.neotune.SearchViewModel
import com.example.neotune.data.model.CARD_ART_PX
import com.example.neotune.ui.components.LocalAnimationSpeed
import com.example.neotune.ui.components.LocalDockClearance
import com.example.neotune.ui.components.LocalReduceMotion
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.components.PlaylistNameDialog
import com.example.neotune.ui.components.mochyPressScale
import com.example.neotune.ui.components.scaledDurationMs
import com.example.neotune.ui.utils.ArtworkImage

private enum class LibrarySectionView(val title: String) {
    OVERVIEW("Library"),
    PLAYLISTS("Playlists"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onPlaylistClick: (String) -> Unit,
    onLikedSongsClick: () -> Unit,
    onDownloadsClick: () -> Unit,
    onAlbumClick: (String) -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    viewModel: SearchViewModel,
) {
    val likedSongsCount = viewModel.likedSongs.value.size
    val downloadedCount = viewModel.downloadedSongs.value.size
    val playlists = viewModel.playlists.value
    val playlistSongCounts = viewModel.playlistSongCounts.value
    val savedAlbums by viewModel.savedAlbums
    val savedArtists by viewModel.savedArtists
    val view = LocalView.current
    val animSpeed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current

    var sectionView by remember { mutableStateOf(LibrarySectionView.OVERVIEW) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var activePlaylistForSheet by remember { mutableStateOf<String?>(null) }
    var showOptionsSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = sectionView != LibrarySectionView.OVERVIEW) {
        sectionView = LibrarySectionView.OVERVIEW
    }

    val playlistNames = remember(playlists) { playlists.keys.toList() }

    val openAlbum: (AlbumResult) -> Unit = { album ->
        val id = album.browseId
        if (!id.isNullOrBlank()) {
            onAlbumClick(id)
        } else {
            viewModel.searchAndNavigateToAlbum(album.title)
        }
    }
    val openArtist: (ArtistResult) -> Unit = { artist ->
        val id = artist.browseId
        if (!id.isNullOrBlank()) {
            onArtistClick(id)
        } else {
            viewModel.searchAndNavigateToArtist(artist.name, splitPrimary = false)
        }
    }

    val cardWidth = 158.dp
    val enterMs = scaledDurationMs(220, animSpeed, reduceMotion)
    val exitMs = scaledDurationMs(160, animSpeed, reduceMotion)

    AnimatedContent(
        targetState = sectionView,
        transitionSpec = {
            if (reduceMotion) {
                androidx.compose.animation.EnterTransition.None togetherWith
                    androidx.compose.animation.ExitTransition.None
            } else if (targetState != LibrarySectionView.OVERVIEW) {
                (slideInHorizontally(tween(enterMs)) { it / 5 } + fadeIn(tween(enterMs))) togetherWith
                    (slideOutHorizontally(tween(exitMs)) { -it / 8 } + fadeOut(tween(exitMs)))
            } else {
                (slideInHorizontally(tween(enterMs)) { -it / 5 } + fadeIn(tween(enterMs))) togetherWith
                    (slideOutHorizontally(tween(exitMs)) { it / 8 } + fadeOut(tween(exitMs)))
            }
        },
        label = "librarySectionSwitch",
    ) { currentView ->
        when (currentView) {
            LibrarySectionView.OVERVIEW -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp + LocalDockClearance.current.value),
                    verticalArrangement = Arrangement.spacedBy(26.dp),
                ) {
                    item(key = "library_top_bar") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Library",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            FilledTonalIconButton(
                                onClick = {
                                    NeotuneHaptics.playClick(view)
                                    showCreateDialog = true
                                },
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "New playlist")
                            }
                        }
                    }

                    // ── Playlists (Horizontal Carousel) ─────────────────────────
                    item(key = "library_playlists_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            LibrarySectionHeader(
                                title = "Playlists",
                                showAll = true,
                                onShowAll = {
                                    NeotuneHaptics.playTick(view)
                                    sectionView = LibrarySectionView.PLAYLISTS
                                },
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                item(key = "liked_songs") {
                                    Box(modifier = Modifier.width(cardWidth)) {
                                        PlaylistCard(
                                            playlist = Playlist(
                                                name = "Liked Songs",
                                                icon = Icons.Filled.Favorite,
                                                isLiked = true,
                                                songCount = likedSongsCount,
                                            ),
                                            songs = viewModel.likedSongs.value,
                                            onClick = onLikedSongsClick,
                                        )
                                    }
                                }
                                item(key = "downloads") {
                                    Box(modifier = Modifier.width(cardWidth)) {
                                        PlaylistCard(
                                            playlist = Playlist(
                                                name = "Downloads",
                                                icon = Icons.Filled.Download,
                                                isLiked = false,
                                                songCount = downloadedCount,
                                            ),
                                            songs = viewModel.downloadedSongs.value.values.map { it.song },
                                            onClick = onDownloadsClick,
                                        )
                                    }
                                }
                                items(playlistNames, key = { "pl_$it" }) { playlistName ->
                                    Box(modifier = Modifier.width(cardWidth)) {
                                        PlaylistCard(
                                            playlist = Playlist(
                                                name = playlistName,
                                                songCount = playlistSongCounts[playlistName] ?: 0,
                                                isUserCreated = true,
                                            ),
                                            songs = playlists[playlistName] ?: emptyList(),
                                            onClick = { onPlaylistClick(playlistName) },
                                            onLongClick = {
                                                NeotuneHaptics.playLongPress(view)
                                                activePlaylistForSheet = playlistName
                                                showOptionsSheet = true
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ── Albums (Horizontal Carousel) ────────────────────────────
                    item(key = "library_albums_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            LibrarySectionHeader(
                                title = "Albums",
                                showAll = savedAlbums.isNotEmpty(),
                                onShowAll = {
                                    NeotuneHaptics.playTick(view)
                                    sectionView = LibrarySectionView.ALBUMS
                                },
                            )
                            if (savedAlbums.isEmpty()) {
                                LibraryEmptyRowHint(
                                    icon = Icons.Filled.Album,
                                    message = "No saved albums yet. Open an album and tap Add to library.",
                                )
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(savedAlbums, key = { it.browseId ?: "${it.title}_${it.artists}" }) { album ->
                                        LibraryAlbumCard(
                                            album = album,
                                            modifier = Modifier.width(cardWidth),
                                            onClick = {
                                                NeotuneHaptics.playClick(view)
                                                openAlbum(album)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ── Artists (Horizontal Carousel) ───────────────────────────
                    item(key = "library_artists_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            LibrarySectionHeader(
                                title = "Artists",
                                showAll = savedArtists.isNotEmpty(),
                                onShowAll = {
                                    NeotuneHaptics.playTick(view)
                                    sectionView = LibrarySectionView.ARTISTS
                                },
                            )
                            if (savedArtists.isEmpty()) {
                                LibraryEmptyRowHint(
                                    icon = Icons.Filled.Person,
                                    message = "No followed artists yet. Open an artist page and tap Follow.",
                                )
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(savedArtists, key = { it.browseId ?: it.name }) { artist ->
                                        LibraryArtistCard(
                                            artist = artist,
                                            modifier = Modifier.width(cardWidth),
                                            onClick = {
                                                NeotuneHaptics.playClick(view)
                                                openArtist(artist)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LibrarySectionView.PLAYLISTS -> {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                    LibraryShowAllTopBar(
                        title = "Playlists",
                        onBack = { sectionView = LibrarySectionView.OVERVIEW },
                        trailing = {
                            FilledTonalIconButton(
                                onClick = {
                                    NeotuneHaptics.playClick(view)
                                    showCreateDialog = true
                                },
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "New playlist")
                            }
                        },
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(148.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        contentPadding = PaddingValues(bottom = 24.dp + LocalDockClearance.current.value),
                    ) {
                        item(key = "grid_liked") {
                            PlaylistCard(
                                playlist = Playlist("Liked Songs", icon = Icons.Filled.Favorite, isLiked = true, songCount = likedSongsCount),
                                songs = viewModel.likedSongs.value,
                                onClick = onLikedSongsClick,
                            )
                        }
                        item(key = "grid_downloads") {
                            PlaylistCard(
                                playlist = Playlist("Downloads", icon = Icons.Filled.Download, isLiked = false, songCount = downloadedCount),
                                songs = viewModel.downloadedSongs.value.values.map { it.song },
                                onClick = onDownloadsClick,
                            )
                        }
                        items(playlistNames, key = { "grid_pl_$it" }) { playlistName ->
                            PlaylistCard(
                                playlist = Playlist(
                                    name = playlistName,
                                    songCount = playlistSongCounts[playlistName] ?: 0,
                                    isUserCreated = true,
                                ),
                                songs = playlists[playlistName] ?: emptyList(),
                                onClick = { onPlaylistClick(playlistName) },
                                onLongClick = {
                                    NeotuneHaptics.playLongPress(view)
                                    activePlaylistForSheet = playlistName
                                    showOptionsSheet = true
                                },
                            )
                        }
                    }
                }
            }

            LibrarySectionView.ALBUMS -> {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                    LibraryShowAllTopBar(
                        title = "Albums",
                        onBack = { sectionView = LibrarySectionView.OVERVIEW },
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(148.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        contentPadding = PaddingValues(bottom = 24.dp + LocalDockClearance.current.value),
                    ) {
                        items(savedAlbums, key = { it.browseId ?: "${it.title}_${it.artists}" }) { album ->
                            LibraryAlbumCard(
                                album = album,
                                onClick = {
                                    NeotuneHaptics.playClick(view)
                                    openAlbum(album)
                                },
                            )
                        }
                    }
                }
            }

            LibrarySectionView.ARTISTS -> {
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                    LibraryShowAllTopBar(
                        title = "Artists",
                        onBack = { sectionView = LibrarySectionView.OVERVIEW },
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(148.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        contentPadding = PaddingValues(bottom = 24.dp + LocalDockClearance.current.value),
                    ) {
                        items(savedArtists, key = { it.browseId ?: it.name }) { artist ->
                            LibraryArtistCard(
                                artist = artist,
                                onClick = {
                                    NeotuneHaptics.playClick(view)
                                    openArtist(artist)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Options Modal Bottom Sheet on Long Press ---
    if (showOptionsSheet && activePlaylistForSheet != null) {
        val playlistName = activePlaylistForSheet!!
        com.example.neotune.ui.components.NeotuneBottomSheet(
            onDismissRequest = { showOptionsSheet = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    text = playlistName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            NeotuneHaptics.playTick(view)
                            showOptionsSheet = false
                            showRenameDialog = true
                        }
                        .padding(vertical = 12.dp, horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.width(16.dp))
                    Text("Rename Playlist", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            NeotuneHaptics.playTick(view)
                            showOptionsSheet = false
                            showDeleteDialog = true
                        }
                        .padding(vertical = 12.dp, horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(16.dp))
                    Text(
                        "Delete Playlist",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        PlaylistNameDialog(playlists.keys, onDismiss = { showCreateDialog = false }) { name ->
            viewModel.createPlaylist(name)
            showCreateDialog = false
        }
    }

    if (showRenameDialog && activePlaylistForSheet != null) {
        val playlistName = activePlaylistForSheet!!
        PlaylistNameDialog(playlists.keys, playlistName, onDismiss = { showRenameDialog = false }) { name ->
            viewModel.renamePlaylist(playlistName, name)
            showRenameDialog = false
        }
    }

    if (showDeleteDialog && activePlaylistForSheet != null) {
        val playlistName = activePlaylistForSheet!!
        com.example.neotune.ui.components.NeotuneDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Playlist") },
            text = { Text("Are you sure you want to delete the playlist \"$playlistName\"? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePlaylist(playlistName)
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun LibrarySectionHeader(
    title: String,
    showAll: Boolean,
    onShowAll: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        if (showAll) {
            Text(
                text = "Show all",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onShowAll)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun LibraryShowAllTopBar(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
private fun LibraryEmptyRowHint(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryAlbumCard(
    album: AlbumResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val subtitle = remember(album.artists, album.year) {
        listOfNotNull("Album", album.artists?.takeIf { it.isNotBlank() }, album.year?.takeIf { it.isNotBlank() })
            .joinToString(" • ")
    }
    Column(
        modifier = modifier
            .mochyPressScale(interactionSource, 0.96f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Album,
                contentDescription = album.title,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(44.dp),
            )
            if (!album.thumbnailUrl.isNullOrBlank()) {
                ArtworkImage(
                    url = album.thumbnailUrl,
                    basePx = CARD_ART_PX,
                    contentDescription = album.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryArtistCard(
    artist: ArtistResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .mochyPressScale(interactionSource, 0.96f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = artist.name,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(48.dp),
            )
            if (!artist.thumbnailUrl.isNullOrBlank()) {
                ArtworkImage(
                    url = artist.thumbnailUrl,
                    basePx = CARD_ART_PX,
                    contentDescription = artist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "Artist",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
