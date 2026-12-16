package com.example.neotune.ui.screens

import com.example.neotune.ui.components.LocalDockClearance

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.filled.LibraryMusic
import com.example.neotune.ui.components.CollectionStatus
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.neotune.AlbumResult
import com.example.neotune.ArtistResult
import com.example.neotune.PlaylistResult
import com.example.neotune.SearchResultItem
import com.example.neotune.SearchViewModel
import com.example.neotune.SongResult
import com.example.neotune.ui.components.AlbumRowItem
import com.example.neotune.ui.components.ArtistRowItem
import com.example.neotune.ui.components.PlaylistRowItem
import com.example.neotune.ui.components.SongRowItem

@OptIn(ExperimentalMaterial3Api::class)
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
        viewModel: SearchViewModel
) {
    val query by viewModel.searchQuery
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val selectedFilter by viewModel.selectedFilter

    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    LaunchedEffect(focusRequested) {
        if (focusRequested) {
            requester.requestFocus()
            keyboard?.show()
            onFocusHandled()
        }
    }
    LaunchedEffect(query, selectedFilter) { listState.scrollToItem(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Text("Search", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, top = 16.dp))
        TextField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    if (query.isNotBlank()) viewModel.runSearch()
                    focus.clearFocus()
                }),
                placeholder = {
                    Text(
                            text = "Songs, artists, albums or playlists",
                            overflow = TextOverflow.Ellipsis,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
                    .border(1.dp, if (focused) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                        else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50))
                    .focusRequester(requester).onFocusChanged { focused = it.isFocused },
                leadingIcon = {
                    Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                                onClick = {
                                    viewModel.onQueryChange("")
                                    requester.requestFocus()
                                    keyboard?.show()
                                }
                        ) {
                            Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear",
                                    tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(50)
        )

        LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(viewModel.filters) { filter ->
                FilterChip(
                        selected = filter == selectedFilter,
                        onClick = { viewModel.onFilterChange(filter) },
                        label = { Text(filter) },
                        leadingIcon = {
                            if (filter == selectedFilter) Icon(Icons.Filled.Done, null)
                        }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (isLoading) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        } else if (error != null) {
            CollectionStatus(Icons.Default.Search, "Search unavailable", error, "Retry") { viewModel.runSearch() }
        } else if (query.isBlank()) {
            CollectionStatus(Icons.Default.LibraryMusic, "Search your music", "Find a song, artist, album or playlist.")
        } else if (searchResults.isEmpty()) {
            CollectionStatus(Icons.Default.Search, "No results", "Try another search term or filter.")
        } else {
            LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp + LocalDockClearance.current.value),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(searchResults) { item ->
                    when (item) {
                        is SongResult -> SongRowItem(item, { song -> focus.clearFocus(); onSongClick(song) }, viewModel)
                        is ArtistResult -> ArtistRowItem(item, onClick = { focus.clearFocus(); onArtistClick(item) })
                        is AlbumResult -> AlbumRowItem(item, onClick = { focus.clearFocus(); item.browseId?.let(onCollectionClick) })
                        is PlaylistResult -> PlaylistRowItem(
                            playlist = item,
                            onClick = { focus.clearFocus(); item.browseId?.let(onCollectionClick) },
                        )
                    }
                }
            }
        }
    }
}
