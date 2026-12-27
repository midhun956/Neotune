package com.example.neotune.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.media3.common.Player
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import android.widget.Toast
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.neotune.SearchViewModel
import com.example.neotune.SongResult
import com.example.neotune.data.NerdStats
import com.example.neotune.data.TelemetryProvenance
import com.example.neotune.data.innertube.StreamResolver
import com.example.neotune.data.lyrics.LyricLine
import com.example.neotune.data.lyrics.LyricsCache
import com.example.neotune.data.lyrics.LyricsRepository
import com.example.neotune.data.lyrics.LyricsSource
import com.example.neotune.data.settings.AppSettings
import com.example.neotune.formatTime
import java.util.Locale
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import com.example.neotune.SongOptionsSheet
import androidx.compose.ui.platform.LocalView
import com.example.neotune.data.model.ROW_ART_PX
import com.example.neotune.data.model.artworkAt
import com.example.neotune.data.model.scaledArtPx
import com.example.neotune.playback.PlaybackPosition
import com.example.neotune.ui.player.rememberPlayerArtwork
import com.example.neotune.ui.player.rememberPlayerScrub
import com.example.neotune.ui.components.NeotuneHaptics

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpandedPlayerSheet(
        song: SongResult,
        isPlaying: Boolean,
        position: PlaybackPosition,
        duration: Long,
        onPlayPause: () -> Unit,
        onSeek: (Long) -> Unit,
        onClose: () -> Unit,
        onPull: (Float) -> Float,
        onPullEnd: (Float) -> Boolean,
        onNext: () -> Unit,
        onPrevious: () -> Unit,
        isLiked: Boolean,
        onLike: () -> Unit,
        repeatMode: Int,
        onToggleLoop: () -> Unit,
        onAddToPlaylist: () -> Unit,
        viewModel: SearchViewModel
) {
    var showMenu by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showLyricsProviders by remember { mutableStateOf(false) }
    var showSongDetails by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showArtistPicker by remember { mutableStateOf(false) }
    var showAudioOutput by remember { mutableStateOf(false) }
    var lyricLines by remember(song.videoId) { mutableStateOf<List<LyricLine>>(emptyList()) }
    var lyricsLoading by remember(song.videoId) { mutableStateOf(false) }
    var lyricsError by remember(song.videoId) { mutableStateOf<String?>(null) }
    var lyricsSource by remember(song.videoId) { mutableStateOf<String?>(null) }
    var selectedLyricsProvider by remember(song.videoId) { mutableStateOf<LyricsSource?>(null) }
    var lyricsReloadKey by remember(song.videoId) { mutableIntStateOf(0) }
    val ctxForLyrics = LocalContext.current
    var lyricsOffsetMs by remember(song.videoId) {
        mutableLongStateOf(LyricsCache.getOffsetMs(ctxForLyrics, song.videoId))
    }
    val autoplayEnabled by AppSettings.autoplay.collectAsStateWithLifecycle()
    val selectedOutputDeviceId by com.example.neotune.playback.PlaybackService.preferredAudioDeviceId.collectAsStateWithLifecycle()
    val isShuffled = viewModel.isShuffled.value
    val playbackSong = viewModel.selectedPlaybackSong.value?.takeIf { it.videoId == song.videoId }
    val artists = remember(song.artist, playbackSong?.artists) {
        splitArtistNames(song.artist, playbackSong?.artists.orEmpty())
    }
    val openArtist: () -> Unit = {
        if (artists.size > 1) {
            showArtistPicker = true
        } else {
            val single = artists.firstOrNull()
            onClose()
            if (single != null) {
                viewModel.openArtistByName(single, song, playbackSong)
            } else {
                viewModel.openArtistForSong(song)
            }
        }
    }

    BackHandler(enabled = showLyrics) {
        showLyrics = false
    }

    LaunchedEffect(song.videoId, lyricsReloadKey, selectedLyricsProvider) {
        val forcedProvider = selectedLyricsProvider
        if (lyricLines.isNotEmpty() && lyricsReloadKey == 0 && forcedProvider == null) {
            return@LaunchedEffect
        }
        lyricsLoading = true
        lyricsError = null
        if (lyricsReloadKey == 0 && forcedProvider == null) {
            val cached = LyricsCache.load(ctxForLyrics, song.videoId)
            if (cached != null) {
                lyricsSource = cached.first
                lyricLines = cached.second
                lyricsLoading = false
                return@LaunchedEffect
            }
        }
        val result = if (forcedProvider != null) {
            LyricsRepository.lyrics(
                videoId = song.videoId,
                title = song.title,
                artist = song.artist ?: "",
                durationMs = duration,
                album = song.album,
                sources = setOf(forcedProvider),
                order = listOf(forcedProvider),
            )
        } else {
            val enabledSources = AppSettings.enabledLyricsSources.value
            val sourceOrder = AppSettings.lyricsSourceOrder.value
            val prioritizeWord = AppSettings.lyricsPrioritizeWordSync.value
            LyricsRepository.lyrics(
                videoId = song.videoId,
                title = song.title,
                artist = song.artist ?: "",
                durationMs = duration,
                album = song.album,
                sources = enabledSources,
                order = sourceOrder,
                prioritizeSyllableSync = prioritizeWord,
            )
        }
        if (result != null && result.lines.isNotEmpty()) {
            lyricsSource = result.source.label
            lyricLines = result.lines
            LyricsCache.save(ctxForLyrics, song.videoId, result.source, result.lines)
        } else {
            lyricLines = emptyList()
            lyricsError = if (forcedProvider != null) {
                "No lyrics from ${forcedProvider.label}"
            } else {
                "No lyrics found for this track"
            }
        }
        lyricsLoading = false
    }

    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current.density
    val rowArtPx = remember(density) { scaledArtPx(ROW_ART_PX, density) }
    val backgroundStyle = viewModel.nowPlayingBackgroundStyle.value
    val playerArtwork = rememberPlayerArtwork(song.thumbnailUrl)
    val compactArtRequest = remember(context, song.thumbnailUrl, rowArtPx) {
        song.thumbnailUrl.artworkAt(rowArtPx)?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(rowArtPx)
                .precision(Precision.INEXACT)
                .build()
        }
    }

    val bgStyle = remember(backgroundStyle) { NowPlayingBackgroundStyle.fromId(backgroundStyle) }
    val artworkPalette = rememberArtworkPaletteColors(
        videoId = song.videoId,
        thumbnailUrl = song.thumbnailUrl,
    )
    val usesLightFg = bgStyle.usesLightForeground
    val contentColor = if (usesLightFg) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryContentColor = if (usesLightFg) Color.White.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurfaceVariant
    val isGlassTheme = com.example.neotune.ui.theme.LocalIsLiquidGlassTheme.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = if (usesLightFg) Color(0xFF08080C) else MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NowPlayingBackground(
                style = bgStyle,
                thumbnailUrl = song.thumbnailUrl,
                palette = artworkPalette,
                isPlaying = isPlaying,
                modifier = Modifier.fillMaxSize(),
            )
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
                ) {
                val landscape = maxWidth > maxHeight && maxWidth >= 560.dp
                val artSize = if (landscape) minOf(maxWidth * 0.36f, maxHeight - 72.dp, 320.dp)
                    else minOf(maxWidth - 48.dp, maxHeight * 0.45f, 404.dp)
                val artScale by animateFloatAsState(
                    targetValue = if (isPlaying) 1f else 0.96f,
                    animationSpec = tween(durationMillis = 280, easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)),
                    label = "artPauseScale",
                )
                val animSpeed = LocalAnimationSpeed.current
                val reduceMotion = LocalReduceMotion.current
                val switchEnterMs = scaledDurationMs(290, animSpeed, reduceMotion)
                val switchExitMs = scaledDurationMs(190, animSpeed, reduceMotion)
                val smoothEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                val scroll = rememberScrollState()
                val pull by rememberUpdatedState(onPull)
                val finish by rememberUpdatedState(onPullEnd)
                val queueSwipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
                var swipeUpAccum by remember { mutableFloatStateOf(0f) }
                var isPullingDown by remember { mutableStateOf(false) }
                val onVerticalDragStarted: () -> Unit = {
                    swipeUpAccum = 0f
                    isPullingDown = false
                }
                val onVerticalDrag: (Float) -> Unit = { delta ->
                    if (!isPullingDown && !showLyrics && !showQueue && (delta < 0f || swipeUpAccum < 0f)) {
                        swipeUpAccum = (swipeUpAccum + delta).coerceAtMost(0f)
                    } else {
                        isPullingDown = true
                        pull(delta)
                    }
                }
                val onVerticalDragStopped: (Float) -> Unit = { velocity ->
                    val shouldOpenQueue = !isPullingDown && !showLyrics && !showQueue &&
                        (swipeUpAccum <= -queueSwipeThresholdPx || velocity < -650f)
                    val hadPullDown = isPullingDown
                    swipeUpAccum = 0f
                    isPullingDown = false
                    if (shouldOpenQueue) {
                        NeotuneHaptics.playTick(view)
                        showQueue = true
                    } else if (hadPullDown) {
                        finish(velocity)
                    }
                }
                val sheetScroll = remember(scroll, showLyrics) {
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (showLyrics) return Offset.Zero
                            if (source != NestedScrollSource.UserInput || scroll.canScrollBackward) return Offset.Zero
                            return Offset(0f, pull(available.y))
                        }
                        override suspend fun onPreFling(available: Velocity): Velocity =
                            if (!showLyrics && finish(available.y)) Velocity(0f, available.y) else Velocity.Zero
                    }
                }
                val artworkBox: @Composable () -> Unit = {
                    Box(
                        Modifier
                            .size(artSize.coerceAtLeast(0.dp))
                            .graphicsLayer {
                                scaleX = artScale
                                scaleY = artScale
                            }
                            .shadow(if (isPlaying) 16.dp else 6.dp, RoundedCornerShape(16.dp), clip = false)
                            .clip(RoundedCornerShape(16.dp))
                            .background(contentColor.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.MusicNote, null, Modifier.size(64.dp), tint = secondaryContentColor)
                        if (playerArtwork.url != null) {
                            AsyncImage(
                                model = playerArtwork.request,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                onState = playerArtwork::onState,
                                modifier = Modifier.matchParentSize(),
                            )
                        }
                    }
                }

                @Composable
                fun PlayerBottomControls(compact: Boolean) {
                    val outputInfo = remember(context, selectedOutputDeviceId, showAudioOutput) {
                        activeAudioOutputInfo(context, selectedOutputDeviceId)
                    }
                    PlayerScrubberSection(
                        songId = song.videoId,
                        position = position,
                        duration = duration,
                        contentColor = contentColor,
                        secondaryContentColor = secondaryContentColor,
                        onSeek = onSeek,
                    )
                    Spacer(Modifier.height(if (compact) 10.dp else 18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val playPauseDescription = if (isPlaying) "Pause" else "Play"
                        val shuffleTint = if (isShuffled) MaterialTheme.colorScheme.primary else secondaryContentColor
                        val loopIcon = when (repeatMode) {
                            Player.REPEAT_MODE_ONE -> Icons.Rounded.RepeatOne
                            else -> Icons.Rounded.Repeat
                        }
                        val loopActive = repeatMode != Player.REPEAT_MODE_OFF
                        val loopIconTint = if (loopActive) MaterialTheme.colorScheme.primary else secondaryContentColor
                        val loopDescription = when (repeatMode) {
                            Player.REPEAT_MODE_ONE -> "Repeat one"
                            Player.REPEAT_MODE_ALL -> "Repeat all"
                            else -> "Repeat off"
                        }
                        val playButtonCorner by animateDpAsState(
                            targetValue = when {
                                isGlassTheme -> 36.dp
                                isPlaying -> 18.dp
                                else -> 36.dp
                            },
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "playCornerMorph",
                        )

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isShuffled && isGlassTheme -> Color.White.copy(alpha = 0.16f)
                                        isShuffled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        else -> Color.Transparent
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(onClick = {
                                NeotuneHaptics.playTick(view)
                                viewModel.toggleShuffle()
                            }) {
                                Icon(
                                    imageVector = if (isGlassTheme) Icons.Default.Shuffle else Icons.Rounded.Shuffle,
                                    contentDescription = if (isShuffled) "Shuffle on" else "Shuffle off",
                                    tint = if (isShuffled && isGlassTheme) Color.White else shuffleTint,
                                )
                            }
                        }
                        IconButton(onClick = {
                            NeotuneHaptics.playClick(view)
                            onPrevious()
                        }, modifier = Modifier.size(50.dp)) {
                            if (isGlassTheme) {
                                GlassSkipGlyph(forward = false, color = contentColor, size = 34.dp)
                            } else {
                                Icon(
                                    Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    modifier = Modifier.size(36.dp),
                                    tint = contentColor,
                                )
                            }
                        }
                        val playShape = RoundedCornerShape(playButtonCorner)
                        val playBg = if (isGlassTheme) {
                            if (usesLightFg) Color.White.copy(alpha = 0.20f) else MaterialTheme.colorScheme.primary
                        } else {
                            if (usesLightFg) Color.White else MaterialTheme.colorScheme.primaryContainer
                        }
                        val playFg = if (isGlassTheme) {
                            if (usesLightFg) Color.White else MaterialTheme.colorScheme.onPrimary
                        } else {
                            if (usesLightFg) Color(0xFF18181C) else MaterialTheme.colorScheme.onPrimaryContainer
                        }
                        Box(
                            modifier = Modifier
                                .size(if (compact) 58.dp else 68.dp)
                                .clip(playShape)
                                .background(playBg)
                                .clickable(onClick = {
                                    NeotuneHaptics.playClick(view)
                                    onPlayPause()
                                }),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (viewModel.isBuffering.value) {
                                CircularProgressIndicator(Modifier.size(24.dp), color = playFg, strokeWidth = 2.2.dp)
                            } else if (isGlassTheme) {
                                if (isPlaying) {
                                    GlassPauseGlyph(color = playFg, size = if (compact) 30.dp else 34.dp)
                                } else {
                                    GlassPlayGlyph(color = playFg, size = if (compact) 30.dp else 34.dp)
                                }
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = playPauseDescription,
                                    tint = playFg,
                                    modifier = Modifier.size(if (compact) 34.dp else 40.dp),
                                )
                            }
                        }
                        IconButton(onClick = {
                            NeotuneHaptics.playClick(view)
                            onNext()
                        }, modifier = Modifier.size(50.dp)) {
                            if (isGlassTheme) {
                                GlassSkipGlyph(forward = true, color = contentColor, size = 34.dp)
                            } else {
                                Icon(
                                    Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    modifier = Modifier.size(36.dp),
                                    tint = contentColor,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        loopActive && isGlassTheme -> Color.White.copy(alpha = 0.16f)
                                        loopActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        else -> Color.Transparent
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(onClick = {
                                NeotuneHaptics.playTick(view)
                                onToggleLoop()
                            }) {
                                Icon(
                                    imageVector = loopIcon,
                                    contentDescription = loopDescription,
                                    tint = if (loopActive && isGlassTheme) Color.White else loopIconTint,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(if (compact) 6.dp else 14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    when {
                                        showLyrics && isGlassTheme -> Color.White.copy(alpha = 0.20f)
                                        showLyrics -> MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                                        else -> Color.Transparent
                                    },
                                ),
                        ) {
                            IconButton(onClick = {
                                NeotuneHaptics.playTick(view)
                                showLyrics = !showLyrics
                            }) {
                                val lyricsTint = if (showLyrics) {
                                    if (usesLightFg) Color.White else MaterialTheme.colorScheme.primary
                                } else {
                                    secondaryContentColor
                                }
                                if (isGlassTheme) {
                                    GlassLyricsGlyph(color = lyricsTint, filled = showLyrics, size = 22.dp)
                                } else {
                                    Icon(
                                        Icons.Rounded.Lyrics,
                                        contentDescription = if (showLyrics) "Close lyrics" else "Lyrics",
                                        tint = lyricsTint,
                                    )
                                }
                            }
                        }
                        IconButton(onClick = {
                            NeotuneHaptics.playTick(view)
                            showAudioOutput = true
                        }) {
                            Icon(
                                imageVector = outputInfo.first,
                                contentDescription = "Audio output: ${outputInfo.second}",
                                tint = secondaryContentColor,
                            )
                        }
                        IconButton(onClick = {
                            NeotuneHaptics.playTick(view)
                            showQueue = true
                        }) {
                            if (isGlassTheme) {
                                GlassQueueGlyph(color = secondaryContentColor, size = 22.dp)
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = "Show Queue",
                                    tint = secondaryContentColor,
                                )
                            }
                        }
                    }
                    val showOutputLabel by AppSettings.showNowPlayingOutputLabel.collectAsStateWithLifecycle()
                    if (!compact && showOutputLabel) {
                        Spacer(Modifier.height(2.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = outputInfo.second,
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryContentColor.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null,
                                        onClick = {
                                            NeotuneHaptics.playTick(view)
                                            showAudioOutput = true
                                        },
                                    )
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                // Continuous 0f..1f morph progress replicating BitChord / Apple Music artwork-to-thumbnail transition
                val lyricsProgress by animateFloatAsState(
                    targetValue = if (showLyrics) 1f else 0f,
                    animationSpec = if (reduceMotion) {
                        androidx.compose.animation.core.snap()
                    } else {
                        tween(
                            durationMillis = scaledDurationMs(380, animSpeed, reduceMotion),
                            easing = smoothEase,
                        )
                    },
                    label = "lyricsMorphProgress",
                )
                val densityLocal = LocalDensity.current

                // Keep bottom controls anchored and stationary while the upper panel morphs continuously
                Column(modifier = Modifier.fillMaxSize()) {
                    if (landscape) {
                        AnimatedContent(
                            targetState = showLyrics,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            transitionSpec = {
                                if (reduceMotion) {
                                    androidx.compose.animation.EnterTransition.None togetherWith
                                        androidx.compose.animation.ExitTransition.None
                                } else {
                                    (fadeIn(tween(switchEnterMs, easing = smoothEase)) +
                                        androidx.compose.animation.slideInVertically(
                                            tween(switchEnterMs, easing = smoothEase),
                                        ) { it / 16 }) togetherWith
                                        (fadeOut(tween(switchExitMs, easing = smoothEase)) +
                                            androidx.compose.animation.slideOutVertically(
                                                tween(switchExitMs, easing = smoothEase),
                                            ) { -it / 20 })
                                }
                            },
                            label = "landscapeLyricsSwitch",
                        ) { lyricsUp ->
                            if (lyricsUp) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .draggable(
                                                orientation = Orientation.Vertical,
                                                state = rememberDraggableState { pull(it) },
                                                onDragStopped = { finish(it) },
                                            )
                                            .padding(horizontal = 20.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(contentColor.copy(alpha = 0.14f))
                                                .clickable {
                                                    NeotuneHaptics.playTick(view)
                                                    showLyrics = false
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Default.MusicNote, null, tint = secondaryContentColor)
                                            if (compactArtRequest != null) {
                                                AsyncImage(
                                                    model = compactArtRequest,
                                                    contentDescription = "Show artwork",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(14.dp))
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    NeotuneHaptics.playTick(view)
                                                    showLyrics = false
                                                },
                                        ) {
                                            Text(
                                                text = song.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = song.artist ?: "Unknown Artist",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White.copy(alpha = 0.65f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(onClick = {
                                            NeotuneHaptics.playTick(view)
                                            onLike()
                                        }) {
                                            Icon(
                                                imageVector = if (isGlassTheme) {
                                                    if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
                                                } else {
                                                    if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder
                                                },
                                                contentDescription = "Like",
                                                tint = when {
                                                    isLiked && isGlassTheme -> Color.White
                                                    isLiked -> MaterialTheme.colorScheme.primary
                                                    else -> Color.White.copy(alpha = 0.85f)
                                                },
                                            )
                                        }
                                        IconButton(onClick = {
                                            NeotuneHaptics.playTick(view)
                                            showMenu = true
                                        }) {
                                            if (isGlassTheme) {
                                                GlassMoreGlyph(color = Color.White.copy(alpha = 0.85f), size = 22.dp)
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.MoreVert,
                                                    contentDescription = "More",
                                                    tint = Color.White.copy(alpha = 0.85f),
                                                )
                                            }
                                        }
                                    }
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        SyncedLyricsPanel(
                                            lines = lyricLines,
                                            isLoading = lyricsLoading,
                                            error = lyricsError,
                                            sourceLabel = lyricsSource,
                                            position = position,
                                            isPlaying = isPlaying,
                                            offsetMs = lyricsOffsetMs,
                                            onOffsetChange = { newOffset ->
                                                lyricsOffsetMs = newOffset
                                                LyricsCache.setOffsetMs(ctxForLyrics, song.videoId, newOffset)
                                            },
                                            onSeekToLine = { targetMs -> onSeek(targetMs) },
                                            onRetry = {
                                                lyricLines = emptyList()
                                                lyricsReloadKey++
                                            },
                                            onChangeProvider = { showLyricsProviders = true },
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        Modifier
                                            .weight(0.85f)
                                            .draggable(
                                                state = rememberDraggableState { onVerticalDrag(it) },
                                                orientation = Orientation.Vertical,
                                                onDragStarted = { onVerticalDragStarted() },
                                                onDragStopped = { onVerticalDragStopped(it) },
                                            )
                                            .padding(end = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        IconButton(
                                            onClick = onClose,
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Close player")
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        artworkBox()
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .nestedScroll(sheetScroll)
                                            .verticalScroll(scroll),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = song.title,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = contentColor,
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = song.artist ?: "Unknown Artist",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = secondaryContentColor,
                                                    modifier = Modifier.clickable {
                                                        NeotuneHaptics.playTick(view)
                                                        openArtist()
                                                    },
                                                )
                                            }
                                            IconButton(onClick = {
                                                NeotuneHaptics.playTick(view)
                                                onLike()
                                            }) {
                                                Icon(
                                                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                    contentDescription = if (isLiked) "Unlike" else "Like",
                                                    tint = if (isLiked) MaterialTheme.colorScheme.primary else contentColor.copy(alpha = 0.88f),
                                                )
                                            }
                                            IconButton(onClick = {
                                                NeotuneHaptics.playTick(view)
                                                showMenu = true
                                            }) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreVert,
                                                    contentDescription = "More options",
                                                    tint = contentColor.copy(alpha = 0.88f),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(14.dp))
                                        CurrentLyricStrip(
                                            lines = lyricLines,
                                            position = position,
                                            isPlaying = isPlaying,
                                            offsetMs = lyricsOffsetMs,
                                            isLoading = lyricsLoading,
                                            lyricsUnavailable = lyricsError != null && lyricLines.isEmpty(),
                                            onClick = {
                                                NeotuneHaptics.playTick(view)
                                                showLyrics = true
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = rememberDraggableState { onVerticalDrag(it) },
                                    onDragStarted = { onVerticalDragStarted() },
                                    onDragStopped = { onVerticalDragStopped(it) },
                                ),
                        ) {
                            val t = lyricsProgress
                            val upperW = maxWidth
                            val upperH = maxHeight
                            val topChevronH = 34.dp
                            var metaHeightPx by remember(song.videoId) {
                                mutableIntStateOf(with(densityLocal) { 108.dp.roundToPx() })
                            }
                            val metaHeightDp = with(densityLocal) { metaHeightPx.toDp() }
                            val artToMetaGap = 24.dp
                            val artStartSize = minOf(
                                upperW - 48.dp,
                                (upperH - topChevronH - metaHeightDp - artToMetaGap - 16.dp).coerceAtLeast(180.dp),
                                384.dp,
                            )
                            val artStartX = (upperW - artStartSize) / 2f
                            val freeSpace = (upperH - topChevronH - artStartSize - metaHeightDp - artToMetaGap).coerceAtLeast(0.dp)
                            val artStartY = topChevronH + (freeSpace * 0.25f)
                            val metaStartY = (upperH - metaHeightDp).coerceAtLeast(artStartY + artStartSize + 20.dp)

                            val thumbSize = 50.dp
                            val artEndX = 20.dp
                            val artEndY = 10.dp
                            val metaEndX = artEndX + thumbSize + 14.dp
                            val metaEndY = 10.dp

                            val currentArtSize = androidx.compose.ui.unit.lerp(artStartSize, thumbSize, t)
                            val currentArtX = androidx.compose.ui.unit.lerp(artStartX, artEndX, t)
                            val currentArtY = androidx.compose.ui.unit.lerp(artStartY, artEndY, t)
                            val currentArtCorner = androidx.compose.ui.unit.lerp(16.dp, 10.dp, t)
                            val currentArtShadow = androidx.compose.ui.unit.lerp(if (isPlaying) 16.dp else 6.dp, 3.dp, t)
                            val pauseScale = (1f - t) * artScale + t

                            val currentMetaX = androidx.compose.ui.unit.lerp(24.dp, metaEndX, t)
                            val currentMetaY = androidx.compose.ui.unit.lerp(metaStartY, metaEndY, t)
                            val currentMetaEndPad = androidx.compose.ui.unit.lerp(24.dp, 16.dp, t)
                            val titleFontSize = androidx.compose.ui.unit.lerp(
                                MaterialTheme.typography.headlineSmall.fontSize,
                                MaterialTheme.typography.titleMedium.fontSize,
                                t,
                            )
                            val artistFontSize = androidx.compose.ui.unit.lerp(
                                MaterialTheme.typography.titleMedium.fontSize,
                                MaterialTheme.typography.bodyMedium.fontSize,
                                t,
                            )

                            // 1) Top close chevron fades smoothly as artwork morphs upward
                            if (t < 0.35f) {
                                val chevronAlpha = (1f - t / 0.28f).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp)
                                        .graphicsLayer { alpha = chevronAlpha },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    IconButton(
                                        onClick = onClose,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Close player",
                                            tint = secondaryContentColor,
                                        )
                                    }
                                }
                            }

                            // 2) Full lyrics panel glides up smoothly under the compact header
                            if (t > 0.005f) {
                                val panelAlpha = ((t - 0.14f) / 0.86f).coerceIn(0f, 1f)
                                val panelOffsetPx = (1f - t) * with(densityLocal) { 48.dp.toPx() }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = 70.dp)
                                        .graphicsLayer {
                                            alpha = panelAlpha
                                            translationY = panelOffsetPx
                                        },
                                ) {
                                    SyncedLyricsPanel(
                                        lines = lyricLines,
                                        isLoading = lyricsLoading,
                                        error = lyricsError,
                                        sourceLabel = lyricsSource,
                                        position = position,
                                        isPlaying = isPlaying,
                                        offsetMs = lyricsOffsetMs,
                                        onOffsetChange = { newOffset ->
                                            lyricsOffsetMs = newOffset
                                            LyricsCache.setOffsetMs(ctxForLyrics, song.videoId, newOffset)
                                        },
                                        onSeekToLine = { targetMs -> onSeek(targetMs) },
                                        onRetry = {
                                            lyricLines = emptyList()
                                            lyricsReloadKey++
                                        },
                                        onChangeProvider = { showLyricsProviders = true },
                                    )
                                }
                            }

                            // 3) Shared morphing artwork: big square <-> compact top-left thumbnail
                            Box(
                                modifier = Modifier
                                    .offset(x = currentArtX, y = currentArtY)
                                    .size(currentArtSize.coerceAtLeast(1.dp))
                                    .graphicsLayer {
                                        scaleX = pauseScale
                                        scaleY = pauseScale
                                    }
                                    .shadow(currentArtShadow, RoundedCornerShape(currentArtCorner), clip = false)
                                    .clip(RoundedCornerShape(currentArtCorner))
                                    .background(contentColor.copy(alpha = 0.12f))
                                    .clickable(
                                        enabled = showLyrics,
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        NeotuneHaptics.playTick(view)
                                        showLyrics = false
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Default.MusicNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(androidx.compose.ui.unit.lerp(64.dp, 22.dp, t)),
                                    tint = secondaryContentColor,
                                )
                                if (playerArtwork.url != null) {
                                    AsyncImage(
                                        model = playerArtwork.request,
                                        contentDescription = if (showLyrics) "Show artwork" else null,
                                        contentScale = ContentScale.Crop,
                                        onState = playerArtwork::onState,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                }
                            }

                            // 4) Morphing metadata row + borderless lyric strip hand-off
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset(y = currentMetaY)
                                    .padding(start = currentMetaX, end = currentMetaEndPad)
                                    .onSizeChanged { size ->
                                        if (t < 0.01f && size.height > 0 && size.height != metaHeightPx) {
                                            metaHeightPx = size.height
                                        }
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable(
                                                enabled = showLyrics,
                                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                                indication = null,
                                            ) {
                                                NeotuneHaptics.playTick(view)
                                                showLyrics = false
                                            },
                                        horizontalAlignment = Alignment.Start,
                                    ) {
                                        Text(
                                            text = song.title,
                                            maxLines = if (t > 0.45f) 1 else 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontSize = titleFontSize,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = contentColor,
                                            textAlign = TextAlign.Start,
                                        )
                                        Spacer(Modifier.height(androidx.compose.ui.unit.lerp(2.dp, 0.dp, t)))
                                        Text(
                                            text = song.artist ?: "Unknown Artist",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = artistFontSize,
                                            ),
                                            color = secondaryContentColor,
                                            textAlign = TextAlign.Start,
                                            modifier = Modifier.clickable(enabled = !showLyrics) {
                                                NeotuneHaptics.playTick(view)
                                                openArtist()
                                            },
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    IconButton(
                                        onClick = {
                                            NeotuneHaptics.playTick(view)
                                            onLike()
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (isGlassTheme) {
                                                if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
                                            } else {
                                                if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder
                                            },
                                            contentDescription = if (isLiked) "Unlike" else "Like",
                                            tint = when {
                                                isLiked && isGlassTheme -> if (usesLightFg) Color.White else MaterialTheme.colorScheme.onSurface
                                                isLiked -> MaterialTheme.colorScheme.primary
                                                else -> contentColor.copy(alpha = 0.88f)
                                            },
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            NeotuneHaptics.playTick(view)
                                            showMenu = true
                                        },
                                    ) {
                                        if (isGlassTheme) {
                                            GlassMoreGlyph(color = contentColor.copy(alpha = 0.88f), size = 22.dp)
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreVert,
                                                contentDescription = "More options",
                                                tint = contentColor.copy(alpha = 0.88f),
                                            )
                                        }
                                    }
                                }

                                if (t < 0.35f) {
                                    val stripAlpha = (1f - t / 0.28f).coerceIn(0f, 1f)
                                    Column(
                                        modifier = Modifier.graphicsLayer {
                                            alpha = stripAlpha
                                            translationY = -t * with(densityLocal) { 24.dp.toPx() }
                                        },
                                    ) {
                                        if (viewModel.playbackFailed.value) {
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                "This track could not be played. Tap play to retry.",
                                                color = contentColor,
                                                style = MaterialTheme.typography.bodyMedium,
                                                textAlign = TextAlign.Start,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        Spacer(Modifier.height(22.dp))
                                        CurrentLyricStrip(
                                            lines = lyricLines,
                                            position = position,
                                            isPlaying = isPlaying,
                                            offsetMs = lyricsOffsetMs,
                                            isLoading = lyricsLoading,
                                            lyricsUnavailable = lyricsError != null && lyricLines.isEmpty(),
                                            onClick = {
                                                NeotuneHaptics.playTick(view)
                                                showLyrics = true
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { onVerticalDrag(it) },
                                onDragStarted = { onVerticalDragStarted() },
                                onDragStopped = { onVerticalDragStopped(it) },
                            )
                            .padding(horizontal = 24.dp)
                            .padding(top = 0.dp, bottom = if (landscape) 10.dp else 24.dp),
                    ) {
                        PlayerBottomControls(compact = showLyrics || landscape)
                    }
                }
            }
        }
        }
    }

    if (showQueue) {
        val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val queue = viewModel.queue.value
        val history = viewModel.playbackHistory.value
        val historyItemCount = if (history.isNotEmpty()) 1 + history.size else 0
        val queueListState = rememberLazyListState(
            initialFirstVisibleItemIndex = if (queue.isNotEmpty()) historyItemCount else 0,
        )

        // Stable unique IDs prevent LazyColumn from destroying the dragged row mid-gesture.
        val nextUid = remember { mutableLongStateOf(1L) }
        val localQueue = remember { mutableStateListOf<QueueEntry>() }
        var draggedUid by remember { mutableStateOf<Long?>(null) }
        var dragStartIndex by remember { mutableIntStateOf(-1) }
        var dragOffset by remember { mutableFloatStateOf(0f) }
        val defaultRowHeightPx = with(LocalDensity.current) { 68.dp.toPx() }
        var measuredRowHeightPx by remember { mutableFloatStateOf(defaultRowHeightPx) }

        LaunchedEffect(queue) {
            if (draggedUid == null) {
                localQueue.clear()
                queue.forEach { s ->
                    val id = nextUid.longValue++
                    localQueue.add(QueueEntry(uid = id, song = s))
                }
            }
        }
        // Keep initial frame populated immediately on first open before LaunchedEffect runs.
        if (localQueue.isEmpty() && queue.isNotEmpty() && draggedUid == null) {
            queue.forEach { s ->
                val id = nextUid.longValue++
                localQueue.add(QueueEntry(uid = id, song = s))
            }
        }

        NeotuneBottomSheet(
                onDismissRequest = { showQueue = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
                contentWindowInsets = { WindowInsets(0) },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Queue & History",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    FilterChip(
                        selected = autoplayEnabled,
                        onClick = {
                            NeotuneHaptics.playTick(view)
                            viewModel.toggleAutoplay()
                        },
                        label = { Text("AutoPlay", maxLines = 1, softWrap = false) },
                        leadingIcon = {
                            Icon(Icons.Default.AllInclusive, null, modifier = Modifier.size(16.dp))
                        },
                    )
                }

                if (localQueue.isEmpty() && history.isEmpty()) {
                    Text(
                            text = "No songs in queue or history",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 24.dp + navBottomPad)
                    )
                } else {
                    LazyColumn(
                        state = queueListState,
                        modifier = Modifier.weight(1f, fill = false),
                        contentPadding = PaddingValues(bottom = 16.dp + navBottomPad),
                    ) {
                        if (history.isNotEmpty()) {
                            item(key = "history_header") {
                                Text(
                                        text = "History",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                            itemsIndexed(
                                items = history,
                                key = { index, historySong -> "history_${index}_${historySong.videoId}" },
                            ) { _, historySong ->
                                SongRowItem(
                                        song = historySong,
                                        onSongClick = {
                                            viewModel.selectSong(historySong, clearQueue = false)
                                            showQueue = false
                                        },
                                        viewModel = viewModel
                                )
                            }
                        }

                        if (localQueue.isNotEmpty()) {
                            item(key = "up_next_header") {
                                Text(
                                        text = "Up Next",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                                )
                            }
                            itemsIndexed(
                                items = localQueue,
                                key = { _, entry -> "q_${entry.uid}" },
                            ) { index, entry ->
                                val isDragged = draggedUid == entry.uid
                                SwipeToRemoveQueueItem(
                                    enabled = draggedUid == null,
                                    onRemove = {
                                        val removeIdx = localQueue.indexOfFirst { it.uid == entry.uid }
                                        if (removeIdx >= 0) {
                                            localQueue.removeAt(removeIdx)
                                            viewModel.removeFromQueueAt(removeIdx)
                                            Toast.makeText(context, "Removed from queue", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                ) {
                                    QueueSongRow(
                                            song = entry.song,
                                            dragKey = entry.uid,
                                            isDragged = isDragged,
                                            dragOffset = if (isDragged) dragOffset else 0f,
                                            modifier = Modifier
                                                .zIndex(if (isDragged) 2f else 0f)
                                                .onSizeChanged { size ->
                                                    if (size.height > 0 && draggedUid == null) {
                                                        measuredRowHeightPx = size.height.toFloat()
                                                    }
                                                },
                                            onSongClick = {
                                                val targetIdx = localQueue.indexOfFirst { it.uid == entry.uid }
                                                if (targetIdx >= 0) {
                                                    viewModel.jumpToUpcomingIndex(targetIdx)
                                                }
                                                showQueue = false
                                            },
                                            viewModel = viewModel,
                                            onDragStart = {
                                                val startIdx = localQueue.indexOfFirst { it.uid == entry.uid }
                                                if (startIdx >= 0) {
                                                    draggedUid = entry.uid
                                                    dragStartIndex = startIdx
                                                    dragOffset = 0f
                                                    NeotuneHaptics.playGestureStart(view)
                                                }
                                            },
                                            onDragEnd = {
                                                val uid = draggedUid
                                                val from = dragStartIndex
                                                val to = if (uid != null) localQueue.indexOfFirst { it.uid == uid } else -1
                                                draggedUid = null
                                                dragStartIndex = -1
                                                dragOffset = 0f
                                                if (from >= 0 && to >= 0 && from != to) {
                                                    viewModel.moveQueueSong(from, to)
                                                }
                                            },
                                            onDrag = { delta ->
                                                val uid = draggedUid ?: return@QueueSongRow
                                                val curIdx = localQueue.indexOfFirst { it.uid == uid }
                                                if (curIdx < 0) return@QueueSongRow
                                                val stepPx = measuredRowHeightPx.coerceAtLeast(1f)
                                                dragOffset += delta
                                                val swapThreshold = stepPx * 0.6f
                                                if (dragOffset > swapThreshold && curIdx < localQueue.lastIndex) {
                                                    val moved = localQueue.removeAt(curIdx)
                                                    localQueue.add(curIdx + 1, moved)
                                                    dragOffset -= stepPx
                                                    NeotuneHaptics.playDragSnap(view)
                                                } else if (dragOffset < -swapThreshold && curIdx > 0) {
                                                    val moved = localQueue.removeAt(curIdx)
                                                    localQueue.add(curIdx - 1, moved)
                                                    dragOffset += stepPx
                                                    NeotuneHaptics.playDragSnap(view)
                                                }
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

    // 3-Dot Options Bottom Sheet
    if (showMenu) {
        NeotuneBottomSheet(
            onDismissRequest = { showMenu = false },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)
            ) {
                // Song Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (compactArtRequest != null) {
                        AsyncImage(
                            model = compactArtRequest,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.MusicNote, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = song.artist ?: "Unknown Artist",
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                )

                // Option: Add to playlist
                OptionItem(
                    icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                    title = "Add to playlist",
                    subtitle = "Add this song to your playlists",
                    onClick = {
                        showMenu = false
                        onAddToPlaylist()
                    }
                )

                // Option: Download / Caching
                val videoId = song.videoId
                val isDownloaded = viewModel.downloadedSongs.value.containsKey(videoId)
                val isDownloading = viewModel.activeDownloads.value.contains(videoId)

                if (isDownloading) {
                    val progressMap by com.example.neotune.DownloadManager.progress.collectAsState()
                    val pct = ((progressMap[videoId] ?: 0f) * 100f).toInt().coerceIn(0, 100)
                    OptionItem(
                        icon = Icons.Filled.Cancel,
                        title = "Stop downloading",
                        subtitle = if (pct > 0) "Downloading ($pct%) — tap to cancel" else "Starting download — tap to cancel",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = {
                            viewModel.cancelDownload(videoId)
                            showMenu = false
                        }
                    )
                } else {
                    OptionItem(
                        icon = if (isDownloaded) Icons.Filled.CheckCircle else Icons.Filled.Download,
                        title = if (isDownloaded) "Remove download" else "Download song",
                        subtitle = if (isDownloaded) "Delete cached audio from device" else "Save track for offline playback",
                        tint = if (isDownloaded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            if (isDownloaded) {
                                viewModel.removeDownload(videoId)
                            } else {
                                viewModel.downloadSong(song)
                            }
                            showMenu = false
                        }
                    )
                }

                OptionItem(
                    icon = Icons.Filled.Album,
                    title = "Open album",
                    subtitle = song.album ?: "View album details",
                    onClick = {
                        showMenu = false
                        onClose()
                        viewModel.openAlbumForSong(song)
                    }
                )

                OptionItem(
                    icon = Icons.Filled.Person,
                    title = if (artists.size > 1) "Open artists" else "Open artist",
                    subtitle = if (artists.size > 1) artists.joinToString(", ") else (song.artist ?: "View artist page"),
                    onClick = {
                        showMenu = false
                        openArtist()
                    }
                )

                OptionItem(
                    icon = Icons.Filled.Info,
                    title = "Song details",
                    subtitle = "Audio quality, codec, source & track info",
                    onClick = {
                        showMenu = false
                        showSongDetails = true
                    }
                )

                OptionItem(
                    icon = Icons.Filled.Lyrics,
                    title = "Lyrics source",
                    subtitle = lyricsSource ?: "Choose lyrics provider",
                    onClick = {
                        showMenu = false
                        showLyricsProviders = true
                    }
                )

                OptionItem(
                    icon = Icons.Filled.Bedtime,
                    title = "Sleep timer",
                    subtitle = "Stop playback after a set duration or track end",
                    onClick = {
                        showMenu = false
                        showSleepTimer = true
                    }
                )
            }
        }
    }

    if (showSongDetails) {
        SongDetailsBottomSheet(
            song = song,
            durationMs = duration,
            viewModel = viewModel,
            onViewArtist = {
                showSongDetails = false
                openArtist()
            },
            onViewAlbum = {
                showSongDetails = false
                onClose()
                viewModel.openAlbumForSong(song)
            },
            onDismiss = { showSongDetails = false },
        )
    }

    if (showLyricsProviders) {
        NeotuneBottomSheet(
            onDismissRequest = { showLyricsProviders = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "Lyrics Source",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
                ListItem(
                    headlineContent = { Text("Automatic (Best available)", fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("Prefer synced & syllable-timed providers in priority order") },
                    trailingContent = {
                        if (selectedLyricsProvider == null) {
                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable {
                        selectedLyricsProvider = null
                        lyricLines = emptyList()
                        lyricsReloadKey++
                        showLyricsProviders = false
                    },
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                LyricsSource.offered.forEach { source ->
                    val isSelected = selectedLyricsProvider == source ||
                        (selectedLyricsProvider == null && lyricsSource == source.label)
                    ListItem(
                        headlineContent = { Text(source.label, fontWeight = FontWeight.Medium) },
                        supportingContent = { Text(source.detail, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (source.wordSynced) {
                                    AssistChip(
                                        onClick = {},
                                        enabled = false,
                                        label = { Text("Word", style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable {
                            selectedLyricsProvider = source
                            lyricLines = emptyList()
                            lyricsReloadKey++
                            showLyricsProviders = false
                        },
                    )
                }
            }
        }
    }

    if (showSleepTimer) {
        NeotuneDialog(
            onDismissRequest = { showSleepTimer = false },
            title = { Text("Sleep Timer") },
            text = {
                Column {
                    listOf(15, 30, 45, 60).forEach { mins ->
                        TextButton(
                            onClick = {
                                viewModel.setSleepTimer(mins, endOfTrack = false)
                                showSleepTimer = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("$mins minutes", modifier = Modifier.fillMaxWidth())
                        }
                    }
                    TextButton(
                        onClick = {
                            viewModel.setSleepTimer(0, endOfTrack = true)
                            showSleepTimer = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("End of current track", modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(
                        onClick = {
                            viewModel.cancelSleepTimer()
                            showSleepTimer = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Turn off timer", color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimer = false }) { Text("Close") }
            }
        )
    }

    if (showArtistPicker) {
        ArtistPickerSheet(
            artists = artists,
            onSelect = { selectedName ->
                showArtistPicker = false
                onClose()
                viewModel.openArtistByName(selectedName, song, playbackSong)
            },
            onDismiss = { showArtistPicker = false },
        )
    }

    if (showAudioOutput) {
        AudioOutputSheet(
            selectedDeviceId = selectedOutputDeviceId,
            onSelectDevice = { deviceId ->
                NeotuneHaptics.playTick(view)
                viewModel.setAudioOutputDevice(deviceId)
            },
            onDismiss = { showAudioOutput = false },
        )
    }

}

@Composable
private fun OptionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(24.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = tint
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SwipeToRemoveQueueItem(
    enabled: Boolean,
    onRemove: () -> Unit,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current
    val offsetX = remember { Animatable(0f) }
    var triggeredThreshold by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }

    val thresholdPx = with(density) { 68.dp.toPx() }
    val dismissDistancePx = with(density) { 420.dp.toPx() }
    val dragValue = offsetX.value
    val progress = (abs(dragValue) / thresholdPx).coerceIn(0f, 1f)
    val isPastThreshold = abs(dragValue) >= thresholdPx

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp)),
    ) {
        if (abs(dragValue) > 4f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        MaterialTheme.colorScheme.errorContainer.copy(
                            alpha = (0.35f + 0.6f * progress).coerceIn(0f, 1f),
                        ),
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = if (dragValue > 0f) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.graphicsLayer {
                        val s = 0.85f + 0.18f * progress + if (isPastThreshold) 0.06f else 0f
                        scaleX = s
                        scaleY = s
                        alpha = (0.4f + 0.6f * progress).coerceIn(0f, 1f)
                    },
                ) {
                    if (dragValue < 0f) {
                        Text(
                            text = "Remove",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Remove from queue",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    if (dragValue > 0f) {
                        Text(
                            text = "Remove",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = dragValue }
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = enabled && !removing,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            val next = (offsetX.value + delta).coerceIn(-dismissDistancePx, dismissDistancePx)
                            offsetX.snapTo(next)
                            val crossed = abs(next) >= thresholdPx
                            if (crossed && !triggeredThreshold) {
                                NeotuneHaptics.playTick(view)
                                triggeredThreshold = true
                            } else if (!crossed) {
                                triggeredThreshold = false
                            }
                        }
                    },
                    onDragStopped = {
                        val current = offsetX.value
                        if (abs(current) >= thresholdPx) {
                            removing = true
                            scope.launch {
                                if (!reduceMotion) {
                                    val target = if (current > 0f) dismissDistancePx else -dismissDistancePx
                                    offsetX.animateTo(
                                        target,
                                        animationSpec = tween(scaledDurationMs(160, speed, reduceMotion)),
                                    )
                                }
                                onRemove()
                            }
                        } else {
                            triggeredThreshold = false
                            scope.launch {
                                if (reduceMotion) {
                                    offsetX.snapTo(0f)
                                } else {
                                    offsetX.animateTo(
                                        0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    )
                                }
                            }
                        }
                    },
                ),
        ) {
            content()
        }
    }
}

private data class QueueEntry(val uid: Long, val song: SongResult)

@Composable
fun QueueSongRow(
    song: SongResult,
    dragKey: Any,
    isDragged: Boolean,
    dragOffset: Float,
    onSongClick: () -> Unit,
    viewModel: SearchViewModel,
    modifier: Modifier = Modifier,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onDrag: (Float) -> Unit
) {
    var showOptionsSheet by remember { mutableStateOf(false) }
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDrag by rememberUpdatedState(onDrag)

    val scale by animateFloatAsState(targetValue = if (isDragged) 1.03f else 1.0f, label = "scale")
    val elevation = if (isDragged) 10.dp else 0.dp

    Box(
        modifier = modifier
            .graphicsLayer {
                translationY = if (isDragged) dragOffset else 0f
                scaleX = scale
                scaleY = scale
            }
            .fillMaxWidth()
            .shadow(elevation, shape = RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isDragged) {
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f)
                } else {
                    Color.Transparent
                }
            )
            .combinedClickable(
                onClick = onSongClick,
                onLongClick = { showOptionsSheet = true }
            )
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            val rowContext = LocalContext.current
            val rowDensity = LocalDensity.current.density
            val rowArtPx = remember(rowDensity) { scaledArtPx(ROW_ART_PX, rowDensity) }
            val queueArtRequest = remember(rowContext, song.thumbnailUrl, rowArtPx) {
                song.thumbnailUrl.artworkAt(rowArtPx)?.let { url ->
                    ImageRequest.Builder(rowContext)
                        .data(url)
                        .size(rowArtPx)
                        .precision(Precision.INEXACT)
                        .build()
                }
            }
            // Thumbnail
            if (queueArtRequest != null) {
                AsyncImage(
                    model = queueArtRequest,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.MusicNote,
                        contentDescription = "Song",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            Spacer(Modifier.width(16.dp))
            
            // Details
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    song.artist ?: "Unknown Artist",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Duration
            if (song.duration != null) {
                Text(
                    song.duration,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            // Reorder Handle keyed on stable dragKey with rememberUpdatedState lambdas
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .pointerInput(dragKey) {
                        detectDragGestures(
                            onDragStart = { latestOnDragStart() },
                            onDragEnd = { latestOnDragEnd() },
                            onDragCancel = { latestOnDragEnd() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                latestOnDrag(dragAmount.y)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DragHandle,
                    contentDescription = "Drag to reorder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    if (showOptionsSheet) {
        val isDownloaded = viewModel.downloadedSongs.value.containsKey(song.videoId)
        val isDownloading = viewModel.activeDownloads.value.contains(song.videoId)
        SongOptionsSheet(
                song = song,
                isLiked = viewModel.isLiked(song),
                onDismiss = { showOptionsSheet = false },
                onPlayNext = { viewModel.playNext(song) },
                onAddToPlaylist = {
                    viewModel.songToAddToPlaylist.value = song
                    viewModel.showAddToPlaylistSheet.value = true
                    showOptionsSheet = false
                },
                onAddToQueue = {
                    viewModel.addToQueue(song)
                    showOptionsSheet = false
                },
                onLike = {
                    viewModel.toggleLike(song)
                    showOptionsSheet = false
                },
                onViewArtist = {
                    viewModel.openArtistForSong(song)
                    showOptionsSheet = false
                },
                onViewArtistName = { artistName ->
                    viewModel.openArtistByName(artistName, song)
                    showOptionsSheet = false
                },
                onViewAlbum = {
                    viewModel.openAlbumForSong(song)
                    showOptionsSheet = false
                },
                onSongDetails = {
                    viewModel.songForDetails.value = song
                    showOptionsSheet = false
                },
                isDownloaded = isDownloaded,
                isDownloading = isDownloading,
                onDownloadToggle = {
                    viewModel.toggleDownload(song)
                    showOptionsSheet = false
                }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDetailsBottomSheet(
    song: SongResult,
    durationMs: Long,
    viewModel: SearchViewModel,
    onViewArtist: () -> Unit,
    onViewAlbum: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val stats by NerdStats.current.collectAsStateWithLifecycle()
    val qualitySetting by AppSettings.audioQuality.collectAsStateWithLifecycle()
    val loudnessNorm by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val downloadedTrack = viewModel.downloadedSongs.value[song.videoId]

    val activeStats = stats?.takeIf { it.mediaId == null || it.mediaId == song.videoId }
    val resolvedBitrate = activeStats?.bitrateKbps ?: NerdStats.resolvedBitrate(song.videoId)
    val resolvedMime = activeStats?.mimeType ?: NerdStats.resolvedMime(song.videoId)
    val loudnessDb = remember(song.videoId) { StreamResolver.loudnessDbFor(song.videoId) }

    val qualityBadge = when {
        activeStats?.isHiRes == true -> "Hi-Res Lossless"
        activeStats?.isLossless == true -> "Lossless"
        activeStats?.isDolbyAtmos == true -> "Dolby Atmos"
        (resolvedBitrate ?: 0) >= 192 -> "High Quality"
        resolvedBitrate != null -> "Standard Quality"
        else -> qualitySetting.label
    }

    val codecDisplay = remember(resolvedMime) {
        when {
            resolvedMime == null -> "Pending decoder"
            resolvedMime.contains("opus", ignoreCase = true) -> "Opus ($resolvedMime)"
            resolvedMime.contains("mp4a", ignoreCase = true) || resolvedMime.contains("aac", ignoreCase = true) -> "AAC ($resolvedMime)"
            resolvedMime.contains("mp4", ignoreCase = true) -> "AAC / MP4 Audio ($resolvedMime)"
            resolvedMime.contains("webm", ignoreCase = true) -> "Opus / WebM ($resolvedMime)"
            resolvedMime.contains("flac", ignoreCase = true) -> "FLAC ($resolvedMime)"
            else -> resolvedMime
        }
    }

    val durationText = song.duration ?: if (durationMs > 0L) formatTime(durationMs) else "Unknown"
    val bitrateText = resolvedBitrate?.let {
        val tag = when (activeStats?.bitrateProvenance) {
            TelemetryProvenance.AUTHORITATIVE -> "measured"
            TelemetryProvenance.DERIVED -> "stream"
            else -> "resolved"
        }
        "$it kbps ($tag)"
    } ?: "Measuring..."
    val sampleRateText = activeStats?.sampleRateHz?.let {
        String.format(Locale.US, "%.1f kHz (%d Hz)", it / 1000.0, it)
    } ?: "Unknown"
    val channelsText = activeStats?.channels?.let {
        when (it) {
            1 -> "Mono (1 channel)"
            2 -> "Stereo (2 channels)"
            else -> "$it channels"
        }
    } ?: "Unknown"
    val sourceText = activeStats?.sourceName
        ?: if (downloadedTrack != null) "Offline Download" else "YouTube Music"
    val storageText = downloadedTrack?.let {
        val mb = it.fileSize / (1024.0 * 1024.0)
        String.format(Locale.US, "Downloaded offline (%.2f MB)", mb)
    } ?: "Streaming / Auto-cached"
    val loudnessText = buildString {
        if (loudnessDb != null) {
            append(String.format(Locale.US, "%.2f dB", loudnessDb))
        } else {
            append("Not reported")
        }
        append(if (loudnessNorm) " • Normalization On" else " • Normalization Off")
    }

    val summaryCopyText = remember(
        song,
        qualityBadge,
        sourceText,
        codecDisplay,
        bitrateText,
        sampleRateText,
        channelsText,
        durationText,
        storageText,
        loudnessText,
    ) {
        buildString {
            appendLine("${song.title} — ${song.artist ?: "Unknown Artist"}")
            song.album?.takeIf { it.isNotBlank() }?.let { appendLine("Album: $it") }
            appendLine("Duration: $durationText")
            appendLine("Video ID: ${song.videoId}")
            appendLine("Source: $sourceText ($storageText)")
            appendLine("Quality: $qualityBadge (Setting: ${qualitySetting.label})")
            appendLine("Codec: $codecDisplay")
            appendLine("Bitrate: $bitrateText")
            appendLine("Sample Rate: $sampleRateText")
            appendLine("Channels: $channelsText")
            activeStats?.bitDepth?.let { appendLine("Bit Depth: ${it}-bit") }
            activeStats?.container?.let { appendLine("Container: $it") }
            appendLine("Loudness: $loudnessText")
        }.trim()
    }

    NeotuneBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header with artwork + song identity
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    val detailsContext = LocalContext.current
                    val detailsDensity = LocalDensity.current.density
                    val detailsArtPx = remember(detailsDensity) { scaledArtPx(ROW_ART_PX, detailsDensity) }
                    val detailsArtRequest = remember(detailsContext, song.thumbnailUrl, detailsArtPx) {
                        song.thumbnailUrl.artworkAt(detailsArtPx)?.let { url ->
                            ImageRequest.Builder(detailsContext)
                                .data(url)
                                .size(detailsArtPx)
                                .precision(Precision.INEXACT)
                                .build()
                        }
                    }
                    Icon(Icons.Filled.MusicNote, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (detailsArtRequest != null) {
                        AsyncImage(
                            model = detailsArtRequest,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.artist ?: "Unknown Artist",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(enabled = !song.artist.isNullOrBlank()) { onViewArtist() },
                    )
                    song.album?.takeIf { it.isNotBlank() }?.let { albumName ->
                        Text(
                            text = albumName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { onViewAlbum() },
                        )
                    }
                }
            }

            // Highlight Audio Badge Card
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = qualityBadge,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        val concise = listOfNotNull(
                            resolvedMime?.substringAfter('/')?.uppercase(Locale.US),
                            resolvedBitrate?.let { "${it}kbps" },
                            activeStats?.sampleRateHz?.let { String.format(Locale.US, "%.1fkHz", it / 1000.0) },
                            activeStats?.channels?.let { "${it}ch" },
                        ).joinToString(" • ").ifEmpty { "Waiting for stream stats" }
                        Text(
                            text = concise,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }
            }

            Text(
                text = "Audio Quality & Stream",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    DetailSpecRow("Source", sourceText)
                    DetailSpecRow("Codec", codecDisplay)
                    activeStats?.container?.takeIf { it != resolvedMime }?.let {
                        DetailSpecRow("Container", it)
                    }
                    DetailSpecRow("Bitrate", bitrateText)
                    DetailSpecRow("Sample Rate", sampleRateText)
                    DetailSpecRow("Channels", channelsText)
                    activeStats?.bitDepth?.let { DetailSpecRow("Bit Depth", "$it-bit") }
                    DetailSpecRow("Quality Preset", qualitySetting.label)
                    DetailSpecRow("Loudness", loudnessText)
                    DetailSpecRow("Storage", storageText)
                }
            }

            Text(
                text = "Track Info",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    DetailSpecRow("Title", song.title)
                    DetailSpecRow("Artist", song.artist ?: "Unknown Artist")
                    DetailSpecRow("Album", song.album?.takeIf { it.isNotBlank() } ?: "Single / Not specified")
                    DetailSpecRow("Duration", durationText)
                    DetailSpecRow(
                        label = "Video ID",
                        value = song.videoId,
                        onClick = {
                            clipboard.setText(AnnotatedString(song.videoId))
                            Toast.makeText(context, "Copied Video ID", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString("https://music.youtube.com/watch?v=${song.videoId}"))
                        Toast.makeText(context, "Copied track link", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Link, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Link")
                }
                FilledTonalButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(summaryCopyText))
                        Toast.makeText(context, "Copied song details", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Details")
                }
            }
        }
    }
}

@Composable
private fun DetailSpecRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 16.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun PlayerScrubberSection(
    songId: String,
    position: PlaybackPosition,
    duration: Long,
    contentColor: Color,
    secondaryContentColor: Color,
    onSeek: (Long) -> Unit,
) {
    val scrub = rememberPlayerScrub(songId, position, duration)
    val fraction = scrub.shown(position.positionMs, duration).coerceIn(0f, 1f)
    val shownMs = if (duration > 0L) (fraction * duration).toLong() else 0L
    val remainingMs = if (duration > 0L) (duration - shownMs).coerceAtLeast(0L) else 0L
    var isDragging by remember { mutableStateOf(false) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val barHeight by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isDragging) 10.dp else 6.dp,
        animationSpec = tween(durationMillis = 150),
        label = "scrubberHeight",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .pointerInput(songId, duration) {
                    if (duration <= 0L) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitPointerEvent().changes.firstOrNull() ?: continue
                            if (!down.pressed) continue
                            trackWidthPx = size.width.toFloat().coerceAtLeast(1f)
                            isDragging = true
                            scrub.drag((down.position.x / trackWidthPx).coerceIn(0f, 1f))
                            down.consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) {
                                    isDragging = false
                                    scrub.release { targetFraction ->
                                        onSeek((targetFraction * duration).toLong())
                                    }
                                    break
                                }
                                scrub.drag((change.position.x / trackWidthPx).coerceIn(0f, 1f))
                                change.consume()
                            }
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.24f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(contentColor.copy(alpha = if (isDragging) 1f else 0.90f)),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(
                formatTime(shownMs),
                style = MaterialTheme.typography.labelSmall,
                color = secondaryContentColor.copy(alpha = 0.78f),
            )
            Text(
                if (duration > 0L) "-${formatTime(remainingMs)}" else "0:00",
                style = MaterialTheme.typography.labelSmall,
                color = secondaryContentColor.copy(alpha = 0.78f),
            )
        }
    }
}

