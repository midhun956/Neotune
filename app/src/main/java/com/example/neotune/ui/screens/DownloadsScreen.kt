package com.example.neotune.ui.screens

import android.text.format.Formatter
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.example.neotune.SearchViewModel
import com.example.neotune.SongResult
import com.example.neotune.ui.components.CollectionHeroHeader
import com.example.neotune.ui.components.CollectionStatus
import com.example.neotune.ui.components.DownloadsGradientCover
import com.example.neotune.ui.components.DownloadsGradientMid
import com.example.neotune.ui.components.FloatingDetailTopBar
import com.example.neotune.ui.components.LocalDockClearance
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.components.SongRowItem

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    onSongClick: (SongResult) -> Unit,
    viewModel: SearchViewModel,
) {
    val downloadedMap = viewModel.downloadedSongs.value
    val offlineSongs = remember(downloadedMap) { downloadedMap.values.map { it.song } }
    val totalBytes = remember(downloadedMap) { downloadedMap.values.sumOf { it.fileSize } }
    val context = LocalContext.current
    val view = LocalView.current
    val listState = rememberLazyListState()
    val scrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 140 }
    }

    val subtitle = remember(offlineSongs.size, totalBytes, context) {
        val count = "${offlineSongs.size} song${if (offlineSongs.size != 1) "s" else ""} offline"
        if (totalBytes > 0L) "$count • ${Formatter.formatShortFileSize(context, totalBytes)}" else count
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
            item(key = "downloads_hero") {
                CollectionHeroHeader(
                    accentColor = DownloadsGradientMid,
                    title = "Downloads",
                    subtitle = subtitle,
                    playEnabled = offlineSongs.isNotEmpty(),
                    onPlayClick = {
                        NeotuneHaptics.playClick(view)
                        viewModel.playCollection("Downloads", offlineSongs, shuffle = false)
                    },
                    onShuffleClick = {
                        NeotuneHaptics.playClick(view)
                        viewModel.playCollection("Downloads", offlineSongs, shuffle = true)
                    },
                    cover = {
                        DownloadsGradientCover(
                            modifier = Modifier.fillMaxSize(),
                            iconSize = 64.dp,
                        )
                    },
                )
            }

            if (offlineSongs.isEmpty()) {
                item(key = "downloads_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                    ) {
                        CollectionStatus(
                            Icons.Default.Download,
                            "No downloads yet",
                            "Choose Download from the song menu to listen offline.",
                        )
                    }
                }
            } else {
                item(key = "downloads_divider") {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    )
                }
                items(offlineSongs, key = { it.videoId }) { song ->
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

            item(key = "downloads_bottom_space") {
                Spacer(Modifier.height(12.dp))
            }
        }

        FloatingDetailTopBar(
            title = "Downloads",
            scrolled = scrolled,
            onBack = onBack,
        )
    }
}
