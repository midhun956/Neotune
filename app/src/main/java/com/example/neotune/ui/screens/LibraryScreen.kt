package com.example.neotune.ui.screens

import com.example.neotune.ui.components.LocalDockClearance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import com.example.neotune.ui.components.PlaylistNameDialog
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.neotune.Playlist
import com.example.neotune.PlaylistCard
import com.example.neotune.SearchViewModel
import androidx.compose.ui.platform.LocalView
import com.example.neotune.ui.components.NeotuneHaptics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
        onPlaylistClick: (String) -> Unit,
        onLikedSongsClick: () -> Unit,
        onDownloadsClick: () -> Unit,
        viewModel: SearchViewModel
) {
    val likedSongsCount = viewModel.likedSongs.value.size
    val playlists = viewModel.playlists.value
    val playlistSongCounts = viewModel.playlistSongCounts.value
    val view = LocalView.current

    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    var activePlaylistForSheet by remember { mutableStateOf<String?>(null) }
    var showOptionsSheet by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Library", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            FilledTonalIconButton(onClick = {
                NeotuneHaptics.playClick(view)
                showCreateDialog = true
            }) { Icon(Icons.Filled.Add, contentDescription = "New playlist") }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(144.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 20.dp + LocalDockClearance.current.value)
        ) {
                // Dedicated Liked Songs card
                item {
                    PlaylistCard(
                            playlist =
                                    Playlist(
                                            "Liked Songs",
                                            icon = Icons.Filled.Favorite,
                                            isLiked = true,
                                            songCount = likedSongsCount
                                    ),
                            songs = viewModel.likedSongs.value,
                            onClick = {
                                onLikedSongsClick()
                            }
                    )
                }

                // Dedicated Downloads card
                item {
                    PlaylistCard(
                            playlist =
                                    Playlist(
                                            "Downloads",
                                            icon = Icons.Filled.Download,
                                            isLiked = false,
                                            songCount = viewModel.downloadedSongs.value.size
                                    ),
                            songs = viewModel.downloadedSongs.value.values.map { it.song },
                            onClick = {
                                onDownloadsClick()
                            }
                    )
                }

                // User playlists
                items(playlists.keys.toList()) { playlistName ->
                    val songs = playlists[playlistName] ?: emptyList()
                    PlaylistCard(
                            playlist =
                                    Playlist(
                                            name = playlistName,
                                            songCount = playlistSongCounts[playlistName] ?: 0
                                    ),
                            songs = songs,
                            onClick = {
                                onPlaylistClick(playlistName)
                            },
                            onLongClick = {
                                NeotuneHaptics.playLongPress(view)
                                activePlaylistForSheet = playlistName
                                showOptionsSheet = true
                            }
                    )
                }
        }
    }

    // --- Options Modal Bottom Sheet on Long Press ---
    if (showOptionsSheet && activePlaylistForSheet != null) {
        val playlistName = activePlaylistForSheet!!
        ModalBottomSheet(
                onDismissRequest = { showOptionsSheet = false },
                containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
            ) {
                Text(
                        text = playlistName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurface
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                Row(
                        modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    NeotuneHaptics.playTick(view)
                                    showOptionsSheet = false
                                    showRenameDialog = true
                                }
                                .padding(vertical = 12.dp, horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically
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
                        verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(16.dp))
                    Text("Delete Playlist", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    // --- Create Playlist Dialog ---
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

    // --- Delete Playlist Dialog ---
    if (showDeleteDialog && activePlaylistForSheet != null) {
        val playlistName = activePlaylistForSheet!!
        AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("Delete Playlist") },
                text = { Text("Are you sure you want to delete the playlist \"$playlistName\"? This action cannot be undone.") },
                confirmButton = {
                    TextButton(
                            onClick = {
                                viewModel.deletePlaylist(playlistName)
                                showDeleteDialog = false
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Delete") }
                },
                dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } }
        )
    }
}
