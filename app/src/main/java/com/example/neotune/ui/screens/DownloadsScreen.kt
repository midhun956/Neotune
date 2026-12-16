package com.example.neotune.ui.screens

import com.example.neotune.ui.components.LocalDockClearance

import com.example.neotune.ui.components.CollectionStatus
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.neotune.SearchViewModel
import com.example.neotune.SongResult

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(
        onBack: () -> Unit,
        onSongClick: (SongResult) -> Unit,
        viewModel: SearchViewModel
) {
    val downloadedMap = viewModel.downloadedSongs.value
    val offlineSongs = remember(downloadedMap) { downloadedMap.values.map { it.song } }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                        "Downloads",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                        "${offlineSongs.size} song${if (offlineSongs.size != 1) "s" else ""} offline",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
            }
        }

        if (offlineSongs.isEmpty()) {
            CollectionStatus(Icons.Default.Download, "No downloads yet", "Choose Download from the song menu to listen offline.")
        } else {
            LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp + LocalDockClearance.current.value)
            ) {
                items(offlineSongs) { song ->
                    com.example.neotune.ui.components.SongRowItem(
                        song = song,
                        onSongClick = onSongClick,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}
