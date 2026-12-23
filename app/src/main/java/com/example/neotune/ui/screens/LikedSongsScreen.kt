package com.example.neotune.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.example.neotune.SearchViewModel
import com.example.neotune.SongResult
import com.example.neotune.ui.components.CollectionHeroHeader
import com.example.neotune.ui.components.CollectionStatus
import com.example.neotune.ui.components.FloatingDetailTopBar
import com.example.neotune.ui.components.LikedGradientMid
import com.example.neotune.ui.components.LikedSongsGradientCover
import com.example.neotune.ui.components.LocalDockClearance
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.components.SongRowItem
import com.example.neotune.ui.components.formatSongsTotalDuration

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LikedSongsScreen(
    likedSongs: List<SongResult>,
    onBack: () -> Unit,
    onSongClick: (SongResult) -> Unit,
    viewModel: SearchViewModel,
) {
    val listState = rememberLazyListState()
    val scrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 140 }
    }
    val view = LocalView.current
    val totalDuration = remember(likedSongs) { formatSongsTotalDuration(likedSongs) }
    val subtitle = remember(likedSongs.size, totalDuration) {
        val count = "${likedSongs.size} song${if (likedSongs.size != 1) "s" else ""}"
        if (totalDuration.isNotEmpty()) "$count • $totalDuration" else count
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp + LocalDockClearance.current.value),
        ) {
            item(key = "liked_hero") {
                CollectionHeroHeader(
                    accentColor = LikedGradientMid,
                    title = "Liked Songs",
                    subtitle = subtitle,
                    playEnabled = likedSongs.isNotEmpty(),
                    onPlayClick = {
                        NeotuneHaptics.playClick(view)
                        viewModel.playCollection("Liked Songs", likedSongs, shuffle = false)
                    },
                    onShuffleClick = {
                        NeotuneHaptics.playClick(view)
                        viewModel.playCollection("Liked Songs", likedSongs, shuffle = true)
                    },
                    cover = {
                        LikedSongsGradientCover(
                            modifier = Modifier.fillMaxSize(),
                            iconSize = 68.dp,
                        )
                    },
                )
            }

            if (likedSongs.isEmpty()) {
                item(key = "liked_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                    ) {
                        CollectionStatus(
                            Icons.Default.FavoriteBorder,
                            "No liked songs yet",
                            "Tap the heart on a song to save it here.",
                        )
                    }
                }
            } else {
                item(key = "liked_divider") {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    )
                }
                items(likedSongs, key = { it.videoId }) { song ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SongRowItem(
                            song = song,
                            onSongClick = onSongClick,
                            viewModel = viewModel,
                            showMoreButton = true,
                        )
                    }
                }
            }

            item(key = "liked_bottom_space") {
                Spacer(Modifier.height(12.dp))
            }
        }

        FloatingDetailTopBar(
            title = "Liked Songs",
            scrolled = scrolled,
            onBack = onBack,
        )
    }
}
