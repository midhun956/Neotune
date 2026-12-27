package com.example.neotune.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap
import com.example.neotune.SongResult
import com.example.neotune.data.model.ROW_ART_PX
import com.example.neotune.data.model.artworkAt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val LikedGradientStart = Color(0xFFFF4D6D)
val LikedGradientMid = Color(0xFFD61C63)
val LikedGradientEnd = Color(0xFFF59E0B)

val DownloadsGradientStart = Color(0xFF10B981)
val DownloadsGradientMid = Color(0xFF0D9488)
val DownloadsGradientEnd = Color(0xFF0284C7)

/**
 * Mochy/BitChord-style warm rose-magenta-gold gradient cover with a crisp white heart emblem.
 */
@Composable
fun LikedSongsGradientCover(
    modifier: Modifier = Modifier,
    iconSize: Dp = 56.dp,
) {
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(LikedGradientMid, LikedGradientStart, LikedGradientEnd),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                ),
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFD166).copy(alpha = 0.42f),
                        Color.Transparent,
                    ),
                    center = Offset(0f, 0f),
                    radius = 520f,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(iconSize * 1.48f)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = "Liked Songs",
                tint = Color.White,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Emerald-teal-cyan gradient cover with a crisp white download emblem.
 */
@Composable
fun DownloadsGradientCover(
    modifier: Modifier = Modifier,
    iconSize: Dp = 52.dp,
) {
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(DownloadsGradientEnd, DownloadsGradientMid, DownloadsGradientStart),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                ),
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF6EE7B7).copy(alpha = 0.36f),
                        Color.Transparent,
                    ),
                    center = Offset(0f, 0f),
                    radius = 520f,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(iconSize * 1.48f)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = "Downloads",
                tint = Color.White,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Extracts a rich, theme-safe dominant tint color from artwork off the main thread
 * using AndroidX Palette (reusing ExpandedPlayerSheet's approach).
 */
@Composable
fun rememberArtworkAccentColor(
    url: String?,
    fallback: Color = MaterialTheme.colorScheme.primaryContainer,
): State<Color> {
    val context = LocalContext.current
    var target by remember(url, fallback) { mutableStateOf(fallback) }
    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current

    LaunchedEffect(url) {
        val sizedUrl = url.artworkAt(ROW_ART_PX) ?: return@LaunchedEffect
        val extracted = runCatching {
            val result = withContext(Dispatchers.IO) {
                val request = ImageRequest.Builder(context)
                    .data(sizedUrl)
                    .size(ROW_ART_PX)
                    .precision(Precision.INEXACT)
                    .allowHardware(false)
                    .build()
                context.imageLoader.execute(request)
            }
            if (result is SuccessResult) {
                val bitmap = result.image.toBitmap()
                val palette = withContext(Dispatchers.IO) { Palette.from(bitmap).generate() }
                val swatch = palette.vibrantSwatch
                    ?: palette.darkVibrantSwatch
                    ?: palette.dominantSwatch
                swatch?.rgb?.let { Color(it) }
            } else null
        }.getOrNull()
        if (extracted != null) {
            target = extracted
        }
    }

    return animateColorAsState(
        targetValue = target,
        animationSpec = tween(scaledDurationMs(420, speed, reduceMotion)),
        label = "collectionHeaderAccent",
    )
}

/**
 * Full-bleed collection hero header extending seamlessly under the status bar.
 */
@Composable
fun CollectionHeroHeader(
    accentColor: Color,
    title: String,
    subtitle: String,
    playLabel: String = "Play",
    isPlayingCollection: Boolean = false,
    playEnabled: Boolean = true,
    onPlayClick: () -> Unit,
    onShuffleClick: () -> Unit,
    cover: @Composable () -> Unit,
    extraActions: (@Composable () -> Unit)? = null,
) {
    val bgColor = MaterialTheme.colorScheme.background
    val isLight = bgColor.luminance() > 0.5f
    val gradientTop = accentColor.copy(alpha = if (isLight) 0.42f else 0.56f)
    val gradientMid = accentColor.copy(alpha = if (isLight) 0.14f else 0.22f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to gradientTop,
                    0.55f to gradientMid,
                    1.0f to bgColor,
                ),
            )
            .statusBarsPadding()
            .padding(top = 60.dp, bottom = 18.dp, start = 20.dp, end = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(216.dp)
                .shadow(22.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .border(0.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center,
        ) {
            cover()
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val playInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = onPlayClick,
                enabled = playEnabled,
                shape = RoundedCornerShape(50),
                interactionSource = playInteraction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isLight) Color(0xFF111111) else Color.White,
                    contentColor = if (isLight) Color.White else Color.Black,
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .mochyPressScale(playInteraction, 0.95f),
            ) {
                Icon(
                    imageVector = if (isPlayingCollection) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isPlayingCollection) "Pause" else playLabel,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            val shuffleInteraction = remember { MutableInteractionSource() }
            FilledTonalButton(
                onClick = onShuffleClick,
                enabled = playEnabled,
                shape = RoundedCornerShape(50),
                interactionSource = shuffleInteraction,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.11f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .mochyPressScale(shuffleInteraction, 0.95f),
            ) {
                Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Shuffle", fontWeight = FontWeight.SemiBold)
            }

            if (extraActions != null) {
                extraActions()
            }
        }
    }
}

/**
 * Floating translucent top bar that sits over full-bleed detail headers under the
 * status bar and fades in a solid background + title when scrolled down.
 */
@Composable
fun FloatingDetailTopBar(
    title: String,
    scrolled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    forceLightIcons: Boolean = false,
    centerContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current
    val isGlass = com.example.neotune.ui.theme.LocalIsLiquidGlassTheme.current
    val scrolledBarBg = if (isGlass) {
        glassSheetContainerColor()
    } else {
        MaterialTheme.colorScheme.background.copy(alpha = 0.94f)
    }
    val barBg by animateColorAsState(
        targetValue = if (scrolled) scrolledBarBg else Color.Transparent,
        animationSpec = tween(scaledDurationMs(220, speed, reduceMotion)),
        label = "floatingTopBarBg",
    )
    val iconBg = if (!scrolled && forceLightIcons) {
        Color.Black.copy(alpha = 0.42f)
    } else if (!scrolled) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.36f)
    } else {
        Color.Transparent
    }
    val iconTint = if (!scrolled && forceLightIcons) Color.White else MaterialTheme.colorScheme.onBackground

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(40.dp)
                .then(
                    if (!scrolled && isGlass) {
                        Modifier.lightweightLiquidGlass(shape = CircleShape, fallbackColor = iconBg)
                    } else {
                        Modifier.clip(CircleShape).background(iconBg)
                    },
                ),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = iconTint,
            )
        }

        Spacer(Modifier.width(8.dp))

        Box(modifier = Modifier.weight(1f)) {
            if (centerContent != null) {
                centerContent()
            } else {
                androidx.compose.animation.AnimatedVisibility(
                    visible = scrolled,
                    enter = fadeIn(tween(scaledDurationMs(180, speed, reduceMotion))),
                    exit = fadeOut(tween(scaledDurationMs(140, speed, reduceMotion))),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (trailingContent != null) {
            Spacer(Modifier.width(8.dp))
            trailingContent()
        }
    }
}

fun formatSongsTotalDuration(songs: List<SongResult>): String {
    var totalSeconds = 0
    for (song in songs) {
        val parts = song.duration?.split(":") ?: continue
        when (parts.size) {
            2 -> {
                totalSeconds += (parts[0].toIntOrNull() ?: 0) * 60 + (parts[1].toIntOrNull() ?: 0)
            }
            3 -> {
                totalSeconds += (parts[0].toIntOrNull() ?: 0) * 3600 +
                    (parts[1].toIntOrNull() ?: 0) * 60 +
                    (parts[2].toIntOrNull() ?: 0)
            }
        }
    }
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return when {
        totalSeconds <= 0 -> ""
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}:${seconds.toString().padStart(2, '0')}"
    }
}
