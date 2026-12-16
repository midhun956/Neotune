package com.example.neotune.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import com.example.neotune.SongResult
import com.example.neotune.data.model.ROW_ART_PX
import com.example.neotune.data.model.artworkAt
import com.example.neotune.data.model.scaledArtPx
import com.example.neotune.playback.PlaybackPosition

@Composable
fun AnimatedMiniPlayer(
    song: SongResult,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onClick: () -> Unit,
    isLiked: Boolean,
    onLike: () -> Unit,
    onAddToPlaylist: () -> Unit,
    position: PlaybackPosition,
    durationMs: Long,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val artPx = remember(density) { scaledArtPx(ROW_ART_PX, density) }
    val artRequest = remember(context, song.thumbnailUrl, artPx) {
        song.thumbnailUrl.artworkAt(artPx)?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(artPx)
                .precision(Precision.INEXACT)
                .build()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clickable {
                NeotuneHaptics.playClick(view)
                onClick()
            },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(6.dp),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (artRequest != null) {
                        AsyncImage(
                            model = artRequest,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        song.artist ?: "Unknown Artist",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                val playPauseIcon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow
                val playPauseDescription = if (isPlaying) "Pause" else "Play"

                IconButton(
                    onClick = onPlayPause,
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Icon(
                        imageVector = playPauseIcon,
                        contentDescription = playPauseDescription,
                        modifier = Modifier.size(28.dp),
                    )
                }

                IconButton(
                    onClick = {
                        NeotuneHaptics.playTick(view)
                        onAddToPlaylist()
                    },
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    ),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = "Add to Playlist",
                        modifier = Modifier.size(26.dp),
                    )
                }

                val likeIcon = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
                val likeColor = if (isLiked) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                }
                IconButton(
                    onClick = {
                        NeotuneHaptics.playTick(view)
                        onLike()
                    },
                    colors = IconButtonDefaults.iconButtonColors(contentColor = likeColor),
                ) {
                    Icon(
                        imageVector = likeIcon,
                        contentDescription = "Like",
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            MiniPlayerProgressBar(position = position, durationMs = durationMs)
        }
    }
}

@Composable
private fun MiniPlayerProgressBar(
    position: PlaybackPosition,
    durationMs: Long,
) {
    if (durationMs <= 0L) return
    LinearProgressIndicator(
        progress = { (position.positionMs.coerceIn(0L, durationMs) / durationMs.toFloat()) },
        modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
    )
}
