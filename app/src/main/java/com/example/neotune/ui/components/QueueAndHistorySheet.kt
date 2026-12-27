package com.example.neotune.ui.components

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import com.example.neotune.SearchViewModel
import com.example.neotune.SongOptionsSheet
import com.example.neotune.SongResult
import com.example.neotune.data.model.ROW_ART_PX
import com.example.neotune.data.model.artworkAt
import com.example.neotune.data.model.scaledArtPx
import com.example.neotune.ui.theme.LocalIsLiquidGlassTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class UpNextEntry(val uid: Long, val song: SongResult)

/**
 * Computes the queue swap step cleanly from drag offset and row heights.
 * Exposed as internal for unit testing.
 */
internal fun computeQueueSwapStep(
    dragOffsetPx: Float,
    currentIndex: Int,
    lastIndex: Int,
    rowHeightPx: Float,
): Int {
    val safeHeight = rowHeightPx.coerceAtLeast(1f)
    val threshold = safeHeight * 0.52f
    return when {
        dragOffsetPx > threshold && currentIndex < lastIndex -> 1
        dragOffsetPx < -threshold && currentIndex > 0 -> -1
        else -> 0
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun QueueAndHistorySheet(
    currentSong: SongResult,
    isPlaying: Boolean,
    autoplayEnabled: Boolean,
    viewModel: SearchViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current
    val isGlass = LocalIsLiquidGlassTheme.current
    val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val queue = viewModel.queue.value
    val history = viewModel.playbackHistory.value
    val historyItemCount = if (history.isNotEmpty()) 2 + history.size else 0

    // Always open straight at Up Next (scrolling up reveals History naturally).
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (queue.isNotEmpty()) historyItemCount else 0,
        initialFirstVisibleItemScrollOffset = 0,
    )

    val nextUid = remember { mutableLongStateOf(1L) }
    val localQueue = remember { mutableStateListOf<UpNextEntry>() }
    val rowHeightsPx = remember { mutableStateMapOf<Long, Float>() }
    val defaultRowHeightPx = with(density) { 66.dp.toPx() }

    var draggedUid by remember { mutableStateOf<Long?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    // Populate synchronously on first composition frame so opening scrolled to Up Next never flashes.
    if (localQueue.isEmpty() && queue.isNotEmpty() && draggedUid == null) {
        queue.forEach { song ->
            localQueue.add(UpNextEntry(uid = nextUid.longValue++, song = song))
        }
    }
    LaunchedEffect(queue) {
        if (draggedUid == null) {
            val matches = localQueue.size == queue.size &&
                localQueue.indices.all { localQueue[it].song.videoId == queue[it].videoId }
            if (!matches) {
                localQueue.clear()
                rowHeightsPx.clear()
                queue.forEach { song ->
                    localQueue.add(UpNextEntry(uid = nextUid.longValue++, song = song))
                }
            }
        }
    }

    // Smooth auto-scroll when dragging a row near the top or bottom edge of the viewport.
    val edgeZonePx = with(density) { 76.dp.toPx() }
    val maxAutoScrollPx = with(density) { 14.dp.toPx() }
    LaunchedEffect(draggedUid) {
        val activeUid = draggedUid ?: return@LaunchedEffect
        while (draggedUid == activeUid) {
            val layout = listState.layoutInfo
            val key = "upnext_$activeUid"
            val itemInfo = layout.visibleItemsInfo.firstOrNull { it.key == key }
            if (itemInfo != null && layout.viewportSize.height > 0) {
                val visualCenter = itemInfo.offset + dragOffsetY + (itemInfo.size / 2f)
                val topEdge = layout.viewportStartOffset + edgeZonePx
                val bottomEdge = layout.viewportEndOffset - edgeZonePx
                val scrollStep = when {
                    visualCenter < topEdge -> {
                        val factor = ((topEdge - visualCenter) / edgeZonePx).coerceIn(0f, 1f)
                        -maxAutoScrollPx * factor
                    }
                    visualCenter > bottomEdge -> {
                        val factor = ((visualCenter - bottomEdge) / edgeZonePx).coerceIn(0f, 1f)
                        maxAutoScrollPx * factor
                    }
                    else -> 0f
                }
                if (abs(scrollStep) > 0.5f) {
                    val consumed = listState.scrollBy(scrollStep)
                    if (abs(consumed) > 0.5f) {
                        dragOffsetY += consumed
                        val curIdx = localQueue.indexOfFirst { it.uid == activeUid }
                        if (curIdx >= 0) {
                            val rowH = rowHeightsPx[activeUid] ?: defaultRowHeightPx
                            val dir = computeQueueSwapStep(dragOffsetY, curIdx, localQueue.lastIndex, rowH)
                            if (dir != 0) {
                                val nextIdx = curIdx + dir
                                val neighborH = rowHeightsPx[localQueue[nextIdx].uid] ?: rowH
                                val moved = localQueue.removeAt(curIdx)
                                localQueue.add(nextIdx, moved)
                                dragOffsetY -= dir * neighborH
                                NeotuneHaptics.playDragSnap(view)
                            }
                        }
                    }
                }
            }
            delay(16L)
        }
    }

    val upNextDuration = remember(localQueue.toList()) {
        formatSongsTotalDuration(localQueue.map { it.song })
    }
    var optionsSong by remember { mutableStateOf<SongResult?>(null) }

    NeotuneBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Queue & History",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = buildString {
                        if (localQueue.isNotEmpty()) {
                            append("${localQueue.size} upcoming")
                            if (upNextDuration.isNotBlank()) append(" • $upNextDuration")
                        } else if (history.isNotEmpty()) {
                            append("${history.size} played")
                        } else {
                            append("Queue is empty")
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // AutoPlay toggle pill (flat matte — zero harsh bevel)
                val autoPlayBg by animateColorAsState(
                    targetValue = when {
                        autoplayEnabled && isGlass -> Color.White
                        autoplayEnabled -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    },
                    animationSpec = tween(scaledDurationMs(180, speed, reduceMotion)),
                    label = "autoplayBg",
                )
                val autoPlayFg by animateColorAsState(
                    targetValue = when {
                        autoplayEnabled && isGlass -> Color(0xFF141418)
                        autoplayEnabled -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(scaledDurationMs(180, speed, reduceMotion)),
                    label = "autoplayFg",
                )
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(autoPlayBg)
                        .clickable {
                            NeotuneHaptics.playToggle(view, !autoplayEnabled)
                            viewModel.toggleAutoplay()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        tint = autoPlayFg,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "AutoPlay",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = autoPlayFg,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                if (localQueue.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            NeotuneHaptics.playReject(view)
                            localQueue.clear()
                            rowHeightsPx.clear()
                            viewModel.clearQueue()
                            Toast.makeText(context, "Cleared upcoming queue", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Clear upcoming queue",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Pinned Now Playing context strip
            NowPlayingQueueStrip(
                song = currentSong,
                isPlaying = isPlaying,
                onLongClick = {
                    NeotuneHaptics.playLongPress(view)
                    optionsSong = currentSong
                },
            )

            Spacer(Modifier.height(10.dp))

            if (localQueue.isEmpty() && history.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp, bottom = 36.dp + navBottomPad),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = "Nothing queued yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Swipe any song to add it to Up Next",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f, fill = false),
                    contentPadding = PaddingValues(bottom = 18.dp + navBottomPad),
                ) {
                    if (history.isNotEmpty()) {
                        item(key = "history_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "History",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${history.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                )
                            }
                        }
                        itemsIndexed(
                            items = history,
                            key = { index, song -> "history_${index}_${song.videoId}" },
                            contentType = { _, _ -> "history_row" },
                        ) { _, historySong ->
                            HistoryQueueRow(
                                song = historySong,
                                onClick = {
                                    NeotuneHaptics.playClick(view)
                                    viewModel.selectSong(historySong, clearQueue = false)
                                    onDismiss()
                                },
                                onLongClick = {
                                    NeotuneHaptics.playLongPress(view)
                                    optionsSong = historySong
                                },
                            )
                        }
                        if (localQueue.isNotEmpty()) {
                            item(key = "history_queue_divider") {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                )
                            }
                        }
                    }

                    if (localQueue.isNotEmpty()) {
                        item(key = "up_next_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Up Next",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Drag handle • Swipe to remove",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                )
                            }
                        }
                        itemsIndexed(
                            items = localQueue,
                            key = { _, entry -> "upnext_${entry.uid}" },
                            contentType = { _, _ -> "upnext_row" },
                        ) { _, entry ->
                            val isDragged = draggedUid == entry.uid
                            val placementAnim = Modifier.animateItem(
                                fadeInSpec = tween(scaledDurationMs(180, speed, reduceMotion)),
                                fadeOutSpec = tween(scaledDurationMs(150, speed, reduceMotion)),
                                placementSpec = if (isDragged || reduceMotion) {
                                    null
                                } else {
                                    scaledSpring(
                                        dampingRatio = 0.82f,
                                        baseStiffness = 460f,
                                        speed = speed,
                                        reduceMotion = false,
                                    )
                                },
                            )

                            Box(
                                modifier = placementAnim
                                    .zIndex(if (isDragged) 10f else 0f)
                                    .onSizeChanged { size ->
                                        if (size.height > 0) {
                                            rowHeightsPx[entry.uid] = size.height.toFloat()
                                        }
                                    },
                            ) {
                                QueueSwipeToRemove(
                                    enabled = draggedUid == null,
                                    onRemove = {
                                        val removeIdx = localQueue.indexOfFirst { it.uid == entry.uid }
                                        if (removeIdx >= 0) {
                                            localQueue.removeAt(removeIdx)
                                            rowHeightsPx.remove(entry.uid)
                                            viewModel.removeFromQueueAt(removeIdx)
                                            NeotuneHaptics.playReject(view)
                                            Toast.makeText(context, "Removed from queue", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                ) {
                                    SmoothQueueRow(
                                        song = entry.song,
                                        dragKey = entry.uid,
                                        isDragged = isDragged,
                                        dragOffsetPx = if (isDragged) dragOffsetY else 0f,
                                        isGlass = isGlass,
                                        onClick = {
                                            val targetIdx = localQueue.indexOfFirst { it.uid == entry.uid }
                                            if (targetIdx >= 0) {
                                                NeotuneHaptics.playClick(view)
                                                viewModel.jumpToUpcomingIndex(targetIdx)
                                            }
                                            onDismiss()
                                        },
                                        onLongClick = {
                                            NeotuneHaptics.playLongPress(view)
                                            optionsSong = entry.song
                                        },
                                        onDragStart = {
                                            val startIdx = localQueue.indexOfFirst { it.uid == entry.uid }
                                            if (startIdx >= 0) {
                                                draggedUid = entry.uid
                                                dragStartIndex = startIdx
                                                dragOffsetY = 0f
                                                NeotuneHaptics.playGestureStart(view)
                                            }
                                        },
                                        onDragEnd = {
                                            val activeUid = draggedUid
                                            val from = dragStartIndex
                                            val to = if (activeUid != null) {
                                                localQueue.indexOfFirst { it.uid == activeUid }
                                            } else {
                                                -1
                                            }
                                            draggedUid = null
                                            dragStartIndex = -1
                                            dragOffsetY = 0f
                                            if (from >= 0 && to >= 0 && from != to) {
                                                NeotuneHaptics.playConfirm(view)
                                                viewModel.moveQueueSong(from, to)
                                            }
                                        },
                                        onDrag = { deltaY ->
                                            val activeUid = draggedUid ?: return@SmoothQueueRow
                                            val curIdx = localQueue.indexOfFirst { it.uid == activeUid }
                                            if (curIdx < 0) return@SmoothQueueRow
                                            val rowH = rowHeightsPx[activeUid] ?: defaultRowHeightPx
                                            dragOffsetY += deltaY
                                            val dir = computeQueueSwapStep(dragOffsetY, curIdx, localQueue.lastIndex, rowH)
                                            if (dir != 0) {
                                                val nextIdx = curIdx + dir
                                                val neighborH = rowHeightsPx[localQueue[nextIdx].uid] ?: rowH
                                                val moved = localQueue.removeAt(curIdx)
                                                localQueue.add(nextIdx, moved)
                                                dragOffsetY -= dir * neighborH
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

    optionsSong?.let { song ->
        SongOptionsSheet(
            song = song,
            isLiked = viewModel.isLiked(song),
            onDismiss = { optionsSong = null },
            onPlayNext = { viewModel.playNext(song) },
            onAddToPlaylist = {
                viewModel.songToAddToPlaylist.value = song
                viewModel.showAddToPlaylistSheet.value = true
            },
            onAddToQueue = { viewModel.addToQueue(song) },
            onLike = { viewModel.toggleLike(song) },
            onViewArtist = { viewModel.openArtistForSong(song) },
            onViewArtistName = { name -> viewModel.openArtistByName(name, song) },
            onViewAlbum = { viewModel.openAlbumForSong(song) },
            onSongDetails = { viewModel.songForDetails.value = song },
            isDownloaded = viewModel.downloadedSongs.value.containsKey(song.videoId),
            isDownloading = viewModel.activeDownloads.value.contains(song.videoId),
            onDownloadToggle = { viewModel.toggleDownload(song) },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NowPlayingQueueStrip(
    song: SongResult,
    isPlaying: Boolean,
    onLongClick: () -> Unit,
) {
    val isGlass = LocalIsLiquidGlassTheme.current
    val stripShape = RoundedCornerShape(14.dp)
    val bg = if (isGlass) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(stripShape)
            .background(bg)
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                shape = stripShape,
            )
            .combinedClickable(onClick = {}, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QueueArtThumb(url = song.thumbnailUrl, title = song.title, sizeDp = 44)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = song.artist ?: "Unknown Artist",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(10.dp))
        MiniPlayingBars(
            isPlaying = isPlaying,
            color = if (isGlass) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(4.dp))
    }
}

@Composable
private fun MiniPlayingBars(
    isPlaying: Boolean,
    color: Color,
) {
    val reduceMotion = LocalReduceMotion.current
    val transition = rememberInfiniteTransition(label = "eqBars")
    val b1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "bar1",
    )
    val b2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(540, easing = LinearEasing), RepeatMode.Reverse),
        label = "bar2",
    )
    val b3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
        label = "bar3",
    )
    val heights = if (isPlaying && !reduceMotion) listOf(b1, b2, b3) else listOf(0.42f, 0.72f, 0.42f)

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(16.dp),
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((16f * frac).dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryQueueRow(
    song: SongResult,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .graphicsLayer { alpha = 0.80f }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QueueArtThumb(url = song.thumbnailUrl, title = song.title, sizeDp = 46)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = song.artist ?: "Unknown Artist",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!song.duration.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = song.duration,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SmoothQueueRow(
    song: SongResult,
    dragKey: Long,
    isDragged: Boolean,
    dragOffsetPx: Float,
    isGlass: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onDrag: (Float) -> Unit,
) {
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current

    val scale by animateFloatAsState(
        targetValue = if (isDragged && !reduceMotion) 1.03f else 1f,
        animationSpec = scaledSpring(
            dampingRatio = 0.72f,
            baseStiffness = 500f,
            speed = speed,
            reduceMotion = reduceMotion,
        ),
        label = "queueDragScale",
    )
    val elevation by animateDpAsState(
        targetValue = if (isDragged) 14.dp else 0.dp,
        animationSpec = tween(scaledDurationMs(140, speed, reduceMotion)),
        label = "queueDragElevation",
    )
    val rowBg by animateColorAsState(
        targetValue = when {
            isDragged && isGlass -> Color(0xFF232329)
            isDragged -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> Color.Transparent
        },
        animationSpec = tween(scaledDurationMs(120, speed, reduceMotion)),
        label = "queueDragBg",
    )
    val rowShape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = dragOffsetPx
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = elevation,
                shape = rowShape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.45f),
            )
            .clip(rowShape)
            .background(rowBg)
            .then(
                if (isDragged) {
                    Modifier.border(0.5.dp, Color.White.copy(alpha = 0.14f), rowShape)
                } else {
                    Modifier
                },
            )
            .combinedClickable(
                enabled = !isDragged,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(start = 6.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QueueArtThumb(url = song.thumbnailUrl, title = song.title, sizeDp = 48)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = song.artist ?: "Unknown Artist",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!song.duration.isNullOrBlank()) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = song.duration,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.DragHandle,
                contentDescription = "Reorder track",
                tint = if (isDragged) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f)
                },
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun QueueSwipeToRemove(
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
    var armed by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }

    val thresholdPx = with(density) { 74.dp.toPx() }
    val dismissDistancePx = with(density) { 420.dp.toPx() }
    val dx = offsetX.value
    val progress = (abs(dx) / thresholdPx).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp)),
    ) {
        if (abs(dx) > 4f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        MaterialTheme.colorScheme.errorContainer.copy(
                            alpha = (0.32f + 0.65f * progress).coerceIn(0f, 1f),
                        ),
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = if (dx > 0f) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.graphicsLayer {
                        val s = 0.85f + 0.15f * progress + if (armed) 0.08f else 0f
                        scaleX = s
                        scaleY = s
                        alpha = (0.4f + 0.6f * progress).coerceIn(0f, 1f)
                    },
                ) {
                    if (dx < 0f) {
                        Text(
                            text = "Remove",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    if (dx > 0f) {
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
                .graphicsLayer { translationX = dx }
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = enabled && !removing,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            val next = (offsetX.value + delta).coerceIn(-dismissDistancePx, dismissDistancePx)
                            offsetX.snapTo(next)
                            val crossed = abs(next) >= thresholdPx
                            if (crossed && !armed) {
                                NeotuneHaptics.playTick(view)
                                armed = true
                            } else if (!crossed && armed) {
                                NeotuneHaptics.playTick(view)
                                armed = false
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
                            armed = false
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

@Composable
private fun QueueArtThumb(
    url: String?,
    title: String,
    sizeDp: Int,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val artPx = remember(density) { scaledArtPx(ROW_ART_PX, density) }
    val request = remember(context, url, artPx) {
        url.artworkAt(artPx)?.let { sized ->
            ImageRequest.Builder(context)
                .data(sized)
                .size(artPx)
                .precision(Precision.INEXACT)
                .build()
        }
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size((sizeDp * 0.45f).dp),
            )
        }
    }
}
