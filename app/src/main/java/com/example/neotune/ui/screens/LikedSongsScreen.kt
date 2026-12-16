package com.example.neotune.ui.screens

import com.example.neotune.ui.components.LocalDockClearance

import com.example.neotune.ui.components.CollectionStatus
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
fun LikedSongsScreen(
        likedSongs: List<SongResult>,
        onBack: () -> Unit,
        onSongClick: (SongResult) -> Unit,
        viewModel: SearchViewModel
) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(16.dp))
            Text(
                    "Liked Songs",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (likedSongs.isEmpty()) {
            CollectionStatus(Icons.Default.FavoriteBorder, "No liked songs yet", "Tap the heart on a song to save it here.")
        } else LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp + LocalDockClearance.current.value)
        ) {
            items(likedSongs) { song ->
                com.example.neotune.ui.components.SongRowItem(
                    song = song,
                    onSongClick = onSongClick,
                    viewModel = viewModel
                )
            }
        }
    }
}
