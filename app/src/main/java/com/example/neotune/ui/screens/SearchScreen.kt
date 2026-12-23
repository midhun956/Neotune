package com.example.neotune.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.neotune.AlbumResult
import com.example.neotune.ArtistResult
import com.example.neotune.PlaylistResult
import com.example.neotune.SearchResultItem
import com.example.neotune.SearchViewModel
import com.example.neotune.SongResult
import com.example.neotune.data.model.CARD_ART_PX
import com.example.neotune.ui.components.AlbumRowItem
import com.example.neotune.ui.components.ArtistRowItem
import com.example.neotune.ui.components.CollectionStatus
import com.example.neotune.ui.components.LocalAnimationSpeed
import com.example.neotune.ui.components.LocalDockClearance
import com.example.neotune.ui.components.LocalReduceMotion
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.components.PlaylistRowItem
import com.example.neotune.ui.components.SongRowItem
import com.example.neotune.ui.components.mochyPressScale
import com.example.neotune.ui.components.scaledDurationMs
import com.example.neotune.ui.utils.ArtworkImage

/**
 * BitChord-inspired search experience with elevated pill search bar,
 * sleek filter pills, featured Top Result card with quick play,
 * grouped result sections, recent searches, and Jump Back In shortcuts.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun YouTubeMusicSearchScreen(
    focusRequested: Boolean,
    onFocusHandled: () -> Unit,
    searchResults: List<SearchResultItem>,
    isLoading: Boolean,
    error: String?,
    onSongClick: (SongResult) -> Unit,
    onArtistClick: (ArtistResult) -> Unit,
    onCollectionClick: (String) -> Unit,
    viewModel: SearchViewModel,
) {
    val query by viewModel.searchQuery
    val selectedFilter by viewModel.selectedFilter
    val recentSearches by viewModel.recentSearches
    val recentlyPlayed by viewModel.recentlyPlayed
    val homeState by viewModel.homeUiState.collectAsState()
    var focused by remember { mutableStateOf(false) }

    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val view = LocalView.current
    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current

    val focusBorderColor by animateColorAsState(
        targetValue = if (focused) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
        },
        animationSpec = tween(scaledDurationMs(180, speed, reduceMotion)),
        label = "searchFocusBorder",
    )

    LaunchedEffect(focusRequested) {
        if (focusRequested) {
            requester.requestFocus()
            keyboard?.show()
            onFocusHandled()
        }
    }
    LaunchedEffect(query, selectedFilter) { listState.scrollToItem(0) }

    val trendingSuggestions = remember(homeState.trendingSongs) {
        homeState.trendingSongs
            .mapNotNull { it.artist?.split(",")?.firstOrNull()?.trim()?.takeIf { name -> name.length in 2..28 } }
            .distinctBy { it.lowercase() }
            .take(8)
    }

    val topResult = remember(searchResults, selectedFilter) {
        if (selectedFilter == "All") searchResults.firstOrNull() else null
    }
    val groupedResults = remember(searchResults, selectedFilter) {
        val rest = if (selectedFilter == "All" && searchResults.isNotEmpty()) {
            searchResults.drop(1)
        } else {
            searchResults
        }
        GroupedSearchResults(
            songs = rest.filterIsInstance<SongResult>(),
            artists = rest.filterIsInstance<ArtistResult>(),
            albums = rest.filterIsInstance<AlbumResult>(),
            playlists = rest.filterIsInstance<PlaylistResult>(),
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Text(
            text = "Search",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
        )

        // Elevated pill search bar
        TextField(
            value = query,
            onValueChange = viewModel::onQueryChange,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    if (query.isNotBlank()) viewModel.runSearch()
                    focus.clearFocus()
                },
            ),
            placeholder = {
                Text(
                    text = "Songs, artists, albums, playlists",
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .border(
                    width = if (focused) 1.5.dp else 1.dp,
                    color = focusBorderColor,
                    shape = RoundedCornerShape(50),
                )
                .focusRequester(requester)
                .onFocusChanged { focused = it.isFocused },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = if (focused) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            },
            trailingIcon = {
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = fadeIn(tween(scaledDurationMs(140, speed, reduceMotion))),
                    exit = fadeOut(tween(scaledDurationMs(120, speed, reduceMotion))),
                ) {
                    IconButton(
                        onClick = {
                            viewModel.onQueryChange("")
                            requester.requestFocus()
                            keyboard?.show()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
            shape = RoundedCornerShape(50),
        )

        // Sleek BitChord-style pill filters
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(viewModel.filters) { filter ->
                val selected = filter == selectedFilter
                val containerColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    animationSpec = tween(scaledDurationMs(180, speed, reduceMotion)),
                    label = "filterBg",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(scaledDurationMs(180, speed, reduceMotion)),
                    label = "filterFg",
                )
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .mochyPressScale(interaction, 0.94f)
                        .clip(RoundedCornerShape(50))
                        .background(containerColor)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                        ) {
                            NeotuneHaptics.playTick(view)
                            viewModel.onFilterChange(filter)
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = filter,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = contentColor,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when {
            isLoading -> {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 3.dp)
                }
            }
            error != null -> {
                CollectionStatus(
                    Icons.Default.Search,
                    "Search unavailable",
                    error,
                    "Retry",
                ) { viewModel.runSearch() }
            }
            query.isBlank() -> {
                SearchDiscoveryContent(
                    recentSearches = recentSearches,
                    trendingSuggestions = trendingSuggestions,
                    recentlyPlayed = recentlyPlayed.take(5),
                    onSelectQuery = { selectedQuery ->
                        viewModel.searchQuery.value = selectedQuery
                        viewModel.runSearch(debounce = false)
                        focus.clearFocus()
                    },
                    onRemoveRecent = viewModel::removeRecentSearch,
                    onClearRecents = viewModel::clearRecentSearches,
                    onSongClick = { song ->
                        focus.clearFocus()
                        onSongClick(song)
                    },
                    viewModel = viewModel,
                )
            }
            searchResults.isEmpty() -> {
                CollectionStatus(
                    Icons.Default.Search,
                    "No results",
                    "Try another search term or switch filter.",
                )
            }
            else -> {
                val commitSearch = { viewModel.recordRecentSearch(query) }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 6.dp,
                        bottom = 24.dp + LocalDockClearance.current.value,
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (selectedFilter == "All" && topResult != null) {
                        item(key = "top_result_header") {
                            SearchSectionHeader("Top result")
                        }
                        item(key = "top_result_card") {
                            TopResultCard(
                                item = topResult,
                                viewModel = viewModel,
                                onSongClick = { song ->
                                    commitSearch()
                                    focus.clearFocus()
                                    onSongClick(song)
                                },
                                onArtistClick = { artist ->
                                    commitSearch()
                                    focus.clearFocus()
                                    onArtistClick(artist)
                                },
                                onCollectionClick = { id ->
                                    commitSearch()
                                    focus.clearFocus()
                                    onCollectionClick(id)
                                },
                            )
                            Spacer(Modifier.height(14.dp))
                        }

                        if (groupedResults.songs.isNotEmpty()) {
                            item(key = "sec_songs") { SearchSectionHeader("Songs") }
                            items(groupedResults.songs, key = { "s_${it.videoId}" }) { song ->
                                SongRowItem(
                                    song = song,
                                    onSongClick = {
                                        commitSearch()
                                        focus.clearFocus()
                                        onSongClick(it)
                                    },
                                    viewModel = viewModel,
                                    showMoreButton = true,
                                )
                            }
                            item(key = "sp_songs") { Spacer(Modifier.height(10.dp)) }
                        }

                        if (groupedResults.artists.isNotEmpty()) {
                            item(key = "sec_artists") { SearchSectionHeader("Artists") }
                            items(groupedResults.artists, key = { "a_${it.browseId ?: it.name}" }) { artist ->
                                ArtistRowItem(
                                    artist = artist,
                                    onClick = {
                                        commitSearch()
                                        focus.clearFocus()
                                        onArtistClick(artist)
                                    },
                                )
                            }
                            item(key = "sp_artists") { Spacer(Modifier.height(10.dp)) }
                        }

                        if (groupedResults.albums.isNotEmpty()) {
                            item(key = "sec_albums") { SearchSectionHeader("Albums") }
                            items(groupedResults.albums, key = { "al_${it.browseId ?: it.title}" }) { album ->
                                AlbumRowItem(
                                    album = album,
                                    onClick = {
                                        commitSearch()
                                        focus.clearFocus()
                                        album.browseId?.let(onCollectionClick)
                                    },
                                )
                            }
                            item(key = "sp_albums") { Spacer(Modifier.height(10.dp)) }
                        }

                        if (groupedResults.playlists.isNotEmpty()) {
                            item(key = "sec_playlists") { SearchSectionHeader("Playlists") }
                            items(groupedResults.playlists, key = { "p_${it.browseId ?: it.name}" }) { playlist ->
                                PlaylistRowItem(
                                    playlist = playlist,
                                    onClick = {
                                        commitSearch()
                                        focus.clearFocus()
                                        playlist.browseId?.let(onCollectionClick)
                                    },
                                )
                            }
                        }
                    } else {
                        items(searchResults) { item ->
                            when (item) {
                                is SongResult -> SongRowItem(
                                    song = item,
                                    onSongClick = { song ->
                                        commitSearch()
                                        focus.clearFocus()
                                        onSongClick(song)
                                    },
                                    viewModel = viewModel,
                                    showMoreButton = true,
                                )
                                is ArtistResult -> ArtistRowItem(
                                    artist = item,
                                    onClick = {
                                        commitSearch()
                                        focus.clearFocus()
                                        onArtistClick(item)
                                    },
                                )
                                is AlbumResult -> AlbumRowItem(
                                    album = item,
                                    onClick = {
                                        commitSearch()
                                        focus.clearFocus()
                                        item.browseId?.let(onCollectionClick)
                                    },
                                )
                                is PlaylistResult -> PlaylistRowItem(
                                    playlist = item,
                                    onClick = {
                                        commitSearch()
                                        focus.clearFocus()
                                        item.browseId?.let(onCollectionClick)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class GroupedSearchResults(
    val songs: List<SongResult>,
    val artists: List<ArtistResult>,
    val albums: List<AlbumResult>,
    val playlists: List<PlaylistResult>,
)

@Composable
private fun SearchSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
    )
}

@Composable
private fun TopResultCard(
    item: SearchResultItem,
    viewModel: SearchViewModel,
    onSongClick: (SongResult) -> Unit,
    onArtistClick: (ArtistResult) -> Unit,
    onCollectionClick: (String) -> Unit,
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    var showSongOptions by remember { mutableStateOf(false) }

    val title: String
    val subtitle: String
    val badge: String
    val artUrl: String?
    val isArtist: Boolean
    val isSong: Boolean

    when (item) {
        is SongResult -> {
            title = item.title
            subtitle = item.artist?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
            badge = "SONG"
            artUrl = item.thumbnailUrl
            isArtist = false
            isSong = true
        }
        is ArtistResult -> {
            title = item.name
            subtitle = "Artist profile"
            badge = "ARTIST"
            artUrl = item.thumbnailUrl
            isArtist = true
            isSong = false
        }
        is AlbumResult -> {
            title = item.title
            subtitle = listOfNotNull(item.artists?.takeIf { it.isNotBlank() }, item.year?.takeIf { it.isNotBlank() })
                .joinToString(" • ")
                .ifBlank { "Album" }
            badge = "ALBUM"
            artUrl = item.thumbnailUrl
            isArtist = false
            isSong = false
        }
        is PlaylistResult -> {
            title = item.name
            subtitle = item.author?.takeIf { it.isNotBlank() } ?: "Playlist"
            badge = "PLAYLIST"
            artUrl = item.thumbnailUrl
            isArtist = false
            isSong = false
        }
    }

    val handleClick = {
        NeotuneHaptics.playClick(view)
        when (item) {
            is SongResult -> onSongClick(item)
            is ArtistResult -> onArtistClick(item)
            is AlbumResult -> item.browseId?.let(onCollectionClick)
            is PlaylistResult -> item.browseId?.let(onCollectionClick)
        }
        Unit
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = container,
        modifier = Modifier
            .fillMaxWidth()
            .mochyPressScale(interaction, 0.97f)
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                shape = RoundedCornerShape(20.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = handleClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            primary.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val artShape = if (isArtist) CircleShape else RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(artShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (artUrl != null) {
                    ArtworkImage(
                        url = artUrl,
                        basePx = CARD_ART_PX,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = when (item) {
                            is ArtistResult -> Icons.Default.Person
                            is AlbumResult -> Icons.Default.Album
                            is PlaylistResult -> Icons.AutoMirrored.Filled.PlaylistPlay
                            is SongResult -> Icons.Default.MusicNote
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                    fontWeight = FontWeight.Bold,
                    color = primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(6.dp))

            if (isSong) {
                IconButton(
                    onClick = {
                        NeotuneHaptics.playTick(view)
                        showSongOptions = true
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Song options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }

    if (showSongOptions && item is SongResult) {
        val isDownloaded = viewModel.downloadedSongs.value.containsKey(item.videoId)
        val isDownloading = viewModel.activeDownloads.value.contains(item.videoId)
        com.example.neotune.SongOptionsSheet(
            song = item,
            isLiked = viewModel.isLiked(item),
            onDismiss = { showSongOptions = false },
            onPlayNext = { viewModel.playNext(item) },
            onAddToPlaylist = {
                viewModel.songToAddToPlaylist.value = item
                viewModel.showAddToPlaylistSheet.value = true
            },
            onAddToQueue = { viewModel.addToQueue(item) },
            onLike = { viewModel.toggleLike(item) },
            onViewArtist = { viewModel.openArtistForSong(item) },
            onViewArtistName = { artistName -> viewModel.openArtistByName(artistName, item) },
            onViewAlbum = { viewModel.openAlbumForSong(item) },
            onSongDetails = { viewModel.songForDetails.value = item },
            isDownloaded = isDownloaded,
            isDownloading = isDownloading,
            onDownloadToggle = { viewModel.toggleDownload(item) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchDiscoveryContent(
    recentSearches: List<String>,
    trendingSuggestions: List<String>,
    recentlyPlayed: List<SongResult>,
    onSelectQuery: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecents: () -> Unit,
    onSongClick: (SongResult) -> Unit,
    viewModel: SearchViewModel,
) {
    if (recentSearches.isEmpty() && trendingSuggestions.isEmpty() && recentlyPlayed.isEmpty()) {
        CollectionStatus(
            Icons.Default.LibraryMusic,
            "Search your music",
            "Find songs, artists, albums, or playlists.",
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 8.dp,
            bottom = 24.dp + LocalDockClearance.current.value,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (recentSearches.isNotEmpty()) {
            item(key = "recent_searches") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Recent searches",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        TextButton(onClick = onClearRecents) {
                            Text("Clear", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    recentSearches.take(6).forEach { term ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectQuery(term) }
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = term,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onRemoveRecent(term) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (trendingSuggestions.isNotEmpty()) {
            item(key = "trending_suggestions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Trending artists",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        trendingSuggestions.forEach { artist ->
                            val interaction = remember { MutableInteractionSource() }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .mochyPressScale(interaction, 0.94f)
                                    .clip(RoundedCornerShape(50))
                                    .border(
                                        0.5.dp,
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                        RoundedCornerShape(50),
                                    )
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = null,
                                    ) { onSelectQuery(artist) },
                            ) {
                                Text(
                                    text = artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (recentlyPlayed.isNotEmpty()) {
            item(key = "jump_back_in_header") {
                Column {
                    if (recentSearches.isNotEmpty() || trendingSuggestions.isNotEmpty()) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
                            modifier = Modifier.padding(bottom = 14.dp),
                        )
                    }
                    Text(
                        text = "Jump back in",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            items(recentlyPlayed, key = { "rp_${it.videoId}" }) { song ->
                SongRowItem(
                    song = song,
                    onSongClick = onSongClick,
                    viewModel = viewModel,
                    showMoreButton = true,
                )
            }
        }
    }
}
