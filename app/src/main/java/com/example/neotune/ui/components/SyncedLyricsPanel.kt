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
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.ui.graphics.TransformOrigin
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
private val LYRIC_EASING = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val LINE_FALLOFF_ALPHA_PHONE = floatArrayOf(1f, 0.62f, 0.44f, 0.32f, 0.24f, 0.18f)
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
                displayLines.isEmpty() && lyricsUnavailable -> ""
                displayLines.isEmpty() -> "Lyrics"
                !isSynced -> displayLines.firstOrNull { !SECTION_HEADER_REGEX.matches(it.text.trim()) }?.text ?: "Lyrics"
                else -> {
                    val active = displayLines.lastOrNull { it.timeMs in 0..adjusted }
                    active?.text ?: displayLines.firstOrNull()?.text ?: "Instrumental"
                }
            }
        }
    }
    if (currentText.isEmpty()) return

    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current
    val hasActiveLine = displayLines.isNotEmpty()
    val animMs = scaledDurationMs(280, speed, reduceMotion)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(top = 2.dp, bottom = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = androidx.compose.material.icons.Icons.Default.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (hasActiveLine) 0.72f else 0.45f),
            modifier = Modifier.size(16.dp),
        )
        androidx.compose.animation.AnimatedContent(
            targetState = currentText,
            transitionSpec = {
                if (reduceMotion) {
                    androidx.compose.animation.EnterTransition.None togetherWith
                        androidx.compose.animation.ExitTransition.None
                } else {
                    (fadeIn(tween(animMs, easing = LYRIC_EASING)) +
                        androidx.compose.animation.slideInVertically(tween(animMs, easing = LYRIC_EASING)) { it / 2 }) togetherWith
                        (fadeOut(tween((animMs * 0.7f).toInt().coerceAtLeast(1))) +
                            androidx.compose.animation.slideOutVertically(tween(animMs, easing = LYRIC_EASING)) { -it / 2 })
                }
            },
            label = "lyricStripLine",
            modifier = Modifier.weight(1f, fill = false),
        ) { lineText ->
            Text(
                text = lineText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (hasActiveLine && isPlaying) FontWeight.Medium else FontWeight.Normal,
                ),
                color = Color.White.copy(alpha = if (hasActiveLine) 0.78f else 0.48f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open lyrics",
            tint = Color.White.copy(alpha = 0.50f),
            modifier = Modifier.size(18.dp),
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
    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current

    LaunchedEffect(autoFollow, listState.isScrollInProgress, isPlaying) {
        if (!autoFollow && isPlaying && !listState.isScrollInProgress) {
            delay(3_500L)
            autoFollow = true
        }
    }

    var placed by remember(displayLines) { mutableStateOf(false) }
    LaunchedEffect(activeIndex, autoFollow, isSynced, speed, reduceMotion) {
        if (autoFollow && isSynced && activeIndex >= 0 && activeIndex in displayLines.indices) {
            while (listState.layoutInfo.viewportSize.height <= 0) {
                androidx.compose.runtime.withFrameNanos {}
            }
            val layout = listState.layoutInfo
            val anchor = -(layout.viewportSize.height * 0.28f).toInt()
            val visible = layout.visibleItemsInfo.firstOrNull { it.index == activeIndex }
            if (!placed || visible == null || reduceMotion) {
                if (!placed || reduceMotion) {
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
                        animationSpec = tween(
                            durationMillis = scaledDurationMs(460, speed, reduceMotion),
                            easing = LYRIC_EASING,
                        ),
                    )
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Minimal BitChord-style source label (no offset clutter)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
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
                val label = sourceLabel?.takeIf { it.isNotBlank() } ?: "Lyrics"
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.56f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (onChangeProvider != null) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Change lyrics source",
                        tint = Color.White.copy(alpha = 0.48f),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            if (!isLoading && displayLines.isEmpty() && onChangeProvider == null) {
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
                    val alphaAnimMs = scaledDurationMs(380, speed, reduceMotion)
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 28.dp,
                            bottom = 84.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .fadingEdges(
                                topPx = with(density) { 28.dp.toPx() },
                                bottomPx = with(density) { 52.dp.toPx() },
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
                                        .padding(top = if (index == 0) 6.dp else 18.dp, bottom = 4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .padding(horizontal = 10.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = sectionTitle.uppercase(Locale.US),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                letterSpacing = 1.2.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                            ),
                                            color = Color.White.copy(alpha = 0.88f),
                                        )
                                    }
                                }
                                return@itemsIndexed
                            }

                            if (line.isGap && isSynced) {
                                val isActiveGap = index == activeIndex
                                val gapSwell by animateFloatAsState(
                                    targetValue = if (isActiveGap) 1f else 0f,
                                    animationSpec = tween(
                                        durationMillis = scaledDurationMs(if (isActiveGap) 320 else 240, speed, reduceMotion),
                                        easing = LYRIC_EASING,
                                    ),
                                    label = "gapSwell",
                                )
                                if (gapSwell > 0.01f) {
                                    Box(
                                        contentAlignment = Alignment.CenterStart,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(38.dp * gapSwell)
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
                                !isSynced -> 0.92f
                                isActive -> 1f
                                !autoFollow -> 0.72f
                                else -> LINE_FALLOFF_ALPHA_PHONE[step]
                            }
                            val lineAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = tween(alphaAnimMs, easing = LYRIC_EASING),
                                label = "lyricAlpha",
                            )
                            val lineScale by animateFloatAsState(
                                targetValue = if (isSynced && !isActive) 0.94f else 1f,
                                animationSpec = tween(alphaAnimMs, easing = LYRIC_EASING),
                                label = "lyricScale",
                            )
                            val targetOffsetYDp = when {
                                !isSynced || !autoFollow || activeIndex < 0 -> 0f
                                index < activeIndex -> -4f
                                index > activeIndex -> 4f
                                else -> 0f
                            }
                            val lineOffsetYDp by animateFloatAsState(
                                targetValue = targetOffsetYDp,
                                animationSpec = tween(scaledDurationMs(420, speed, reduceMotion), easing = LYRIC_EASING),
                                label = "lyricWaveY",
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
                                        scaleX = lineScale
                                        scaleY = lineScale
                                        translationY = lineOffsetYDp.dp.toPx()
                                        transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, 0.5f)
                                    }
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = isSynced && line.timeMs >= 0L) {
                                        NeotuneHaptics.playTick(view)
                                        autoFollow = true
                                        onSeekToLine((line.timeMs - offsetMs).coerceAtLeast(0L))
                                    }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                            ) {
                                val fontScale by com.example.neotune.data.settings.AppSettings.lyricsFontSizeScale.collectAsStateWithLifecycle()
                                val baseSize = if (isSynced) 27f else 20f
                                val baseLineHeight = if (isSynced) 34f else 28f
                                val lineStyle = TextStyle(
                                    fontSize = (baseSize * fontScale).sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = (baseLineHeight * fontScale).sp,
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
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = backing.text,
                                        color = Color.White.copy(alpha = if (isActive) 0.72f else 0.52f),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontStyle = FontStyle.Italic,
                                        lineHeight = 24.sp,
                                        textAlign = textAlign,
                                    )
                                }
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
    val featherPx = with(LocalDensity.current) { 32.dp.toPx() }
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
