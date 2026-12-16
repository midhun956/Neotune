package com.example.neotune.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.neotune.data.lyrics.LyricAlignment
import com.example.neotune.data.lyrics.LyricLine
import com.example.neotune.playback.PlaybackPosition
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

private val SECTION_HEADER_REGEX = Regex("""^\[[^\]]+]$""")
private val LYRIC_EASING = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)
private val LINE_FALLOFF_ALPHA_PHONE = floatArrayOf(1f, 0.74f, 0.6f, 0.48f, 0.4f, 0.34f)
private val SKELETON_BLOCKS = listOf(
    floatArrayOf(0.95f, 0.54f),
    floatArrayOf(0.90f, 0.98f, 0.41f),
    floatArrayOf(0.68f),
    floatArrayOf(0.94f, 0.73f),
    floatArrayOf(0.88f, 0.95f, 0.37f),
)

@Composable
fun CurrentLyricStrip(
    lines: List<LyricLine>,
    position: PlaybackPosition,
    isPlaying: Boolean,
    offsetMs: Long,
    isLoading: Boolean,
    lyricsUnavailable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayLines = remember(lines) { lines.filter { it.text.isNotBlank() } }
    val isSynced = remember(displayLines) { displayLines.any { it.timeMs > 0L } }
    val currentText by remember(displayLines, offsetMs, isSynced, isLoading, lyricsUnavailable, position) {
        derivedStateOf {
            val adjusted = (position.positionMs + offsetMs).coerceAtLeast(0L)
            when {
                displayLines.isEmpty() && isLoading -> "Loading lyrics…"
                displayLines.isEmpty() && lyricsUnavailable -> "Lyrics unavailable"
                displayLines.isEmpty() -> "Tap to view lyrics"
                !isSynced -> displayLines.firstOrNull { !SECTION_HEADER_REGEX.matches(it.text.trim()) }?.text ?: "Lyrics"
                else -> {
                    val active = displayLines.lastOrNull { it.timeMs in 0..adjusted }
                    active?.text ?: displayLines.firstOrNull()?.text ?: "Instrumental"
                }
            }
        }
    }
    val hasActiveLine = displayLines.isNotEmpty()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Lyrics,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (hasActiveLine) 0.72f else 0.45f),
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = currentText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (hasActiveLine && isPlaying) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = Color.White.copy(alpha = if (hasActiveLine) 0.85f else 0.50f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun SyncedLyricsPanel(
    lines: List<LyricLine>,
    isLoading: Boolean,
    error: String?,
    sourceLabel: String?,
    position: PlaybackPosition,
    isPlaying: Boolean,
    offsetMs: Long,
    onOffsetChange: (Long) -> Unit,
    onSeekToLine: (Long) -> Unit,
    onRetry: () -> Unit,
    onChangeProvider: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val displayLines = remember(lines) { lines.filter { it.text.isNotBlank() || it.isGap } }
    val isSynced = remember(displayLines) { displayLines.any { it.timeMs > 0L } }
    val hasWordSync = remember(displayLines) { displayLines.any { it.isWordSynced } }
    val isDuet = remember(displayLines) { displayLines.any { it.alignment == LyricAlignment.End } }

    // 60fps interpolated frame clock for smooth word karaoke sweep without recomposing the list.
    val smoothPosState = remember(displayLines, position) { mutableLongStateOf(position.positionMs) }
    LaunchedEffect(position, displayLines) {
        snapshotFlow { position.positionMs }.collectLatest { pos ->
            smoothPosState.longValue = pos
        }
    }
    LaunchedEffect(isPlaying, isSynced, hasWordSync, displayLines) {
        if (!isPlaying || !isSynced || !hasWordSync) return@LaunchedEffect
        var lastNanos = System.nanoTime()
        while (true) {
            withFrameNanos { frameNanos ->
                val dtMs = ((frameNanos - lastNanos) / 1_000_000L).coerceIn(0L, 120L)
                lastNanos = frameNanos
                smoothPosState.longValue = smoothPosState.longValue + dtMs
            }
        }
    }

    val activeIndex by remember(displayLines, isSynced, offsetMs, position) {
        derivedStateOf {
            val pos = (position.positionMs + offsetMs).coerceAtLeast(0L)
            if (!isSynced || displayLines.isEmpty()) -1
            else displayLines.indexOfLast { it.timeMs in 0..pos }
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val density = LocalDensity.current
    var autoFollow by remember(displayLines) { mutableStateOf(true) }

    // Detect manual drag gestures; snap back automatically after brief idle while playing (BitChord behavior).
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                autoFollow = false
            }
        }
    }
    LaunchedEffect(autoFollow, listState.isScrollInProgress, isPlaying) {
        if (!autoFollow && isPlaying && !listState.isScrollInProgress) {
            delay(4_500L)
            autoFollow = true
        }
    }

    var placed by remember(displayLines) { mutableStateOf(false) }
    LaunchedEffect(activeIndex, autoFollow, isSynced) {
        if (autoFollow && isSynced && activeIndex >= 0 && activeIndex in displayLines.indices) {
            while (listState.layoutInfo.viewportSize.height <= 0) {
                androidx.compose.runtime.withFrameNanos {}
            }
            val layout = listState.layoutInfo
            val anchor = -(layout.viewportSize.height * 0.24f).toInt()
            val visible = layout.visibleItemsInfo.firstOrNull { it.index == activeIndex }
            if (!placed || visible == null) {
                if (!placed) {
                    listState.scrollToItem(activeIndex, scrollOffset = anchor)
                    placed = true
                } else {
                    listState.animateScrollToItem(activeIndex, scrollOffset = anchor)
                }
            } else {
                val targetY = -anchor
                val delta = (visible.offset - targetY).toFloat()
                if (abs(delta) > 4f) {
                    listState.animateScrollBy(
                        value = delta,
                        animationSpec = tween(durationMillis = 400, easing = LYRIC_EASING),
                    )
                }
            }
        }
    }

    val offsetLabel = remember(offsetMs) {
        if (offsetMs == 0L) "0.0s"
        else String.format(Locale.US, "%+.1fs", offsetMs / 1000.0)
    }

    Column(modifier = modifier.fillMaxSize()) {
        // BitChord-style understated source link + timing controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = if (onChangeProvider != null) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            NeotuneHaptics.playTick(view)
                            onChangeProvider()
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                } else {
                    Modifier.padding(vertical = 4.dp)
                },
            ) {
                val syncTag = when {
                    displayLines.isEmpty() -> null
                    hasWordSync -> "Word sync"
                    isSynced -> "Synced"
                    else -> "Plain"
                }
                Text(
                    text = listOfNotNull(sourceLabel, syncTag).joinToString(" • ").ifEmpty { "Lyrics" },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (onChangeProvider != null) TextDecoration.Underline else null,
                )
                if (onChangeProvider != null) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Change lyrics source",
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            if (isSynced && displayLines.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    TextButton(
                        onClick = {
                            NeotuneHaptics.playTick(view)
                            onOffsetChange(offsetMs - 500L)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp),
                    ) {
                        Text("-0.5s", color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp)
                    }
                    Text(
                        text = offsetLabel,
                        color = if (offsetMs == 0L) Color.White.copy(alpha = 0.65f) else Color(0xFF9CD4FF),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = offsetMs != 0L) {
                                NeotuneHaptics.playTick(view)
                                onOffsetChange(0L)
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                    TextButton(
                        onClick = {
                            NeotuneHaptics.playTick(view)
                            onOffsetChange(offsetMs + 500L)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp),
                    ) {
                        Text("+0.5s", color = Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp)
                    }
                }
            } else if (!isLoading && onChangeProvider == null) {
                FilledTonalIconButton(
                    onClick = onRetry,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.1f),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Retry", modifier = Modifier.size(16.dp))
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isLoading -> {
                    LyricsSkeleton(Modifier.fillMaxSize())
                }
                displayLines.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Lyrics,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = error ?: "No lyrics found for this track",
                                color = Color.White.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilledTonalButton(onClick = onRetry) {
                                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                                if (onChangeProvider != null) {
                                    TextButton(onClick = onChangeProvider) {
                                        Text("Try another source", color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 36.dp,
                            bottom = 96.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .fadingEdges(
                                topPx = with(density) { 28.dp.toPx() },
                                bottomPx = with(density) { 56.dp.toPx() },
                            ),
                    ) {
                        itemsIndexed(
                            items = displayLines,
                            key = { index, line -> "${index}_${line.timeMs}_${line.text.hashCode()}" },
                            contentType = { _, _ -> "lyric_line" },
                        ) { index, line ->
                            if (!isSynced && SECTION_HEADER_REGEX.matches(line.text.trim())) {
                                val sectionTitle = line.text.trim().removePrefix("[").removeSuffix("]")
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = if (index == 0) 6.dp else 20.dp, bottom = 4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .padding(horizontal = 11.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = sectionTitle.uppercase(Locale.US),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                letterSpacing = 1.3.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                            ),
                                            color = Color.White.copy(alpha = 0.9f),
                                        )
                                    }
                                }
                                return@itemsIndexed
                            }

                            if (line.isGap && isSynced) {
                                val isActiveGap = index == activeIndex
                                val gapSwell by animateFloatAsState(
                                    targetValue = if (isActiveGap) 1f else 0f,
                                    animationSpec = tween(durationMillis = if (isActiveGap) 400 else 320, easing = LYRIC_EASING),
                                    label = "gapSwell",
                                )
                                if (gapSwell > 0.01f) {
                                    Box(
                                        contentAlignment = Alignment.CenterStart,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp * gapSwell)
                                            .alpha(gapSwell)
                                            .clickable {
                                                NeotuneHaptics.playTick(view)
                                                autoFollow = true
                                                onSeekToLine((line.timeMs - offsetMs).coerceAtLeast(0L))
                                            },
                                    ) {
                                        InstrumentalBreakDots(isPlaying = isPlaying && isActiveGap)
                                    }
                                }
                                return@itemsIndexed
                            } else if (line.isGap) {
                                Spacer(Modifier.height(10.dp))
                                return@itemsIndexed
                            }

                            val isActive = isSynced && index == activeIndex
                            val step = if (activeIndex < 0) 0 else abs(index - activeIndex).coerceAtMost(LINE_FALLOFF_ALPHA_PHONE.lastIndex)
                            val targetAlpha = when {
                                !isSynced -> 0.95f
                                isActive -> 1f
                                !autoFollow -> 0.80f
                                else -> LINE_FALLOFF_ALPHA_PHONE[step]
                            }
                            val lineAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = tween(400, easing = LYRIC_EASING),
                                label = "lyricAlpha",
                            )
                            val scaleTarget = if (isSynced && !isActive) 0.98f else 1f
                            val interaction = remember { MutableInteractionSource() }
                            val pressed by interaction.collectIsPressedAsState()
                            val rowScale by animateFloatAsState(
                                targetValue = if (pressed) 0.96f else scaleTarget,
                                animationSpec = tween(220, easing = LYRIC_EASING),
                                label = "lyricScale",
                            )

                            val alignEnd = isDuet && line.alignment == LyricAlignment.End
                            val textAlign = if (alignEnd) TextAlign.End else TextAlign.Start

                            Column(
                                horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = if (isDuet && alignEnd) 44.dp else 0.dp,
                                        end = if (isDuet && !alignEnd) 44.dp else 0.dp,
                                    )
                                    .graphicsLayer {
                                        alpha = lineAlpha
                                        scaleX = rowScale
                                        scaleY = rowScale
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = androidx.compose.foundation.LocalIndication.current,
                                        enabled = isSynced && line.timeMs >= 0L,
                                    ) {
                                        NeotuneHaptics.playTick(view)
                                        autoFollow = true
                                        onSeekToLine((line.timeMs - offsetMs).coerceAtLeast(0L))
                                    }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                            ) {
                                val lineStyle = TextStyle(
                                    fontSize = if (isSynced) 29.sp else 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = if (isSynced) 36.sp else 28.sp,
                                    textAlign = textAlign,
                                )
                                if (isActive && line.isWordSynced) {
                                    SweptLyricText(
                                        line = line,
                                        positionProvider = { (smoothPosState.longValue + offsetMs).coerceAtLeast(0L) },
                                        style = lineStyle,
                                    )
                                } else {
                                    Text(
                                        text = line.text,
                                        color = Color.White,
                                        style = lineStyle,
                                    )
                                }

                                val backing = line.background
                                if (backing != null && backing.text.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = backing.text,
                                        color = Color.White.copy(alpha = if (isActive) 0.72f else 0.56f),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontStyle = FontStyle.Italic,
                                        lineHeight = 26.sp,
                                        textAlign = textAlign,
                                    )
                                }
                            }
                        }
                    }

                    // Floating "Sync" pill when user manually scrolls away
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isSynced && !autoFollow && activeIndex >= 0,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 20.dp, bottom = 16.dp),
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                NeotuneHaptics.playTick(view)
                                autoFollow = true
                                scope.launch {
                                    val viewportHeight = listState.layoutInfo.viewportSize.height
                                    val anchor = if (viewportHeight > 0) -(viewportHeight * 0.24f).toInt() else 0
                                    listState.animateScrollToItem(activeIndex, scrollOffset = anchor)
                                }
                            },
                            containerColor = Color.White,
                            contentColor = Color(0xFF121216),
                            shape = CircleShape,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.MyLocation, contentDescription = "Resync lyrics", modifier = Modifier.size(16.dp))
                                Text("Sync", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "lyricsSkeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.22f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
        label = "lyricsPulse",
    )
    Column(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(30.dp),
    ) {
        SKELETON_BLOCKS.forEach { block ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                block.forEach { widthFraction ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(widthFraction)
                            .height(24.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = pulse)),
                    )
                }
            }
        }
    }
}

@Composable
private fun InstrumentalBreakDots(isPlaying: Boolean) {
    val transition = rememberInfiniteTransition(label = "gapDots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "gapPhase",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { dot ->
            val lit = if (!isPlaying) 0.35f else (1f - abs(phase - (dot + 0.5f)).coerceIn(0f, 1f) * 0.7f)
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = lit)),
            )
        }
    }
}

private fun Modifier.fadingEdges(topPx: Float, bottomPx: Float): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            if (size.height <= 0f) return@drawWithContent
            if (topPx > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to Color.Black,
                        startY = 0f,
                        endY = topPx.coerceAtMost(size.height),
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (bottomPx > 0f) {
                val start = (size.height - bottomPx).coerceAtLeast(0f)
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black,
                        1f to Color.Transparent,
                        startY = start,
                        endY = size.height,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

/**
 * Dual-layer feathered word/syllable karaoke sweep reading [positionProvider] solely inside draw.
 */
@Composable
private fun SweptLyricText(
    line: LyricLine,
    positionProvider: () -> Long,
    style: TextStyle,
) {
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    val featherPx = with(LocalDensity.current) { 26.dp.toPx() }
    Box {
        Text(
            text = line.text,
            color = Color.White.copy(alpha = 0.45f),
            style = style,
            onTextLayout = { layout = it },
        )
        Text(
            text = line.text,
            color = Color.White,
            style = style,
            modifier = Modifier
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    val result = layout
                    if (result == null) {
                        drawContent()
                        return@drawWithContent
                    }
                    val revealed = line.revealedChars(positionProvider()).coerceIn(0f, line.text.length.toFloat())
                    if (revealed <= 0f) return@drawWithContent
                    if (revealed >= line.text.length.toFloat()) {
                        drawContent()
                        return@drawWithContent
                    }
                    drawContent()
                    for (visualLine in 0 until result.lineCount) {
                        val startChar = result.getLineStart(visualLine)
                        val endChar = result.getLineEnd(visualLine, visibleEnd = true)
                        val top = result.getLineTop(visualLine)
                        val bottom = result.getLineBottom(visualLine)
                        val lineLeft = result.getLineLeft(visualLine)
                        val lineRight = result.getLineRight(visualLine)
                        when {
                            revealed >= endChar -> Unit
                            revealed > startChar -> {
                                val wholeIdx = revealed.toInt().coerceIn(startChar, (endChar - 1).coerceAtLeast(startChar))
                                val frac = (revealed - wholeIdx).coerceIn(0f, 1f)
                                val box = result.getBoundingBox(wholeIdx)
                                val cutX = (box.left + (box.right - box.left) * frac).coerceIn(lineLeft, lineRight)
                                val fadeStart = (cutX - featherPx * 0.5f).coerceAtLeast(lineLeft)
                                val fadeEnd = (cutX + featherPx * 0.5f).coerceAtMost(lineRight)
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0f to Color.Black,
                                        1f to Color.Transparent,
                                        startX = fadeStart,
                                        endX = fadeEnd.coerceAtLeast(fadeStart + 1f),
                                    ),
                                    topLeft = Offset(fadeStart, top),
                                    size = androidx.compose.ui.geometry.Size((lineRight - fadeStart).coerceAtLeast(0f), bottom - top),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                            else -> {
                                drawRect(
                                    color = Color.Transparent,
                                    topLeft = Offset(lineLeft, top),
                                    size = androidx.compose.ui.geometry.Size((lineRight - lineLeft).coerceAtLeast(0f), bottom - top),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        }
                    }
                },
        )
    }
}
