package com.example.neotune.ui.components

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.neotune.SearchViewModel
import com.example.neotune.SongResult
import com.example.neotune.data.settings.AppSettings
import com.example.neotune.data.settings.SwipeSongAction
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun SwipeableSongRow(
    song: SongResult,
    viewModel: SearchViewModel,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val swipeRightAction by AppSettings.swipeRightAction.collectAsStateWithLifecycle()
    val swipeLeftAction by AppSettings.swipeLeftAction.collectAsStateWithLifecycle()

    val rightEnabled = enabled && swipeRightAction != SwipeSongAction.OFF
    val leftEnabled = enabled && swipeLeftAction != SwipeSongAction.OFF
    if (!rightEnabled && !leftEnabled) {
        Box(modifier = modifier) { content() }
        return
    }

    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offsetX = remember(song.videoId) { Animatable(0f) }
    var triggeredThreshold by remember { mutableStateOf(false) }

    val thresholdPx = with(density) { 68.dp.toPx() }
    val maxDragPx = with(density) { 108.dp.toPx() }

    val dragValue = offsetX.value
    val activeAction = when {
        dragValue > 2f -> swipeRightAction
        dragValue < -2f -> swipeLeftAction
        else -> SwipeSongAction.OFF
    }
    val progress = (abs(dragValue) / thresholdPx).coerceIn(0f, 1f)
    val isPastThreshold = abs(dragValue) >= thresholdPx

    val backdropColor = when (activeAction) {
        SwipeSongAction.ADD_TO_QUEUE -> MaterialTheme.colorScheme.primaryContainer.copy(
            alpha = (0.35f + 0.55f * progress).coerceIn(0f, 1f),
        )
        SwipeSongAction.PLAY_NEXT -> MaterialTheme.colorScheme.tertiaryContainer.copy(
            alpha = (0.35f + 0.55f * progress).coerceIn(0f, 1f),
        )
        SwipeSongAction.OFF -> Color.Transparent
    }
    val contentTint = when (activeAction) {
        SwipeSongAction.ADD_TO_QUEUE -> MaterialTheme.colorScheme.onPrimaryContainer
        SwipeSongAction.PLAY_NEXT -> MaterialTheme.colorScheme.onTertiaryContainer
        SwipeSongAction.OFF -> Color.Transparent
    }
    val actionIcon = when (activeAction) {
        SwipeSongAction.ADD_TO_QUEUE -> Icons.AutoMirrored.Filled.QueueMusic
        SwipeSongAction.PLAY_NEXT -> Icons.Filled.SkipNext
        SwipeSongAction.OFF -> Icons.AutoMirrored.Filled.QueueMusic
    }
    val actionLabel = when (activeAction) {
        SwipeSongAction.ADD_TO_QUEUE -> "Queue"
        SwipeSongAction.PLAY_NEXT -> "Next"
        SwipeSongAction.OFF -> ""
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp)),
    ) {
        if (abs(dragValue) > 4f && activeAction != SwipeSongAction.OFF) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(backdropColor)
                    .padding(horizontal = 18.dp),
                contentAlignment = if (dragValue > 0f) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.graphicsLayer {
                        val s = 0.84f + 0.2f * progress + if (isPastThreshold) 0.06f else 0f
                        scaleX = s
                        scaleY = s
                        alpha = (0.4f + 0.6f * progress).coerceIn(0f, 1f)
                    },
                ) {
                    if (dragValue < 0f) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = contentTint,
                        )
                    }
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = activeAction.label,
                        tint = contentTint,
                        modifier = Modifier.size(20.dp),
                    )
                    if (dragValue > 0f) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = contentTint,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offsetX.value }
                .background(MaterialTheme.colorScheme.background.copy(alpha = if (abs(dragValue) > 0.5f) 1f else 0f))
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        val minBound = if (leftEnabled) -maxDragPx else 0f
                        val maxBound = if (rightEnabled) maxDragPx else 0f
                        val current = offsetX.value
                        val resistance = if (abs(current) >= thresholdPx) 0.4f else 1f
                        val next = (current + delta * resistance).coerceIn(minBound, maxBound)
                        scope.launch { offsetX.snapTo(next) }
                        val crossed = abs(next) >= thresholdPx
                        if (crossed && !triggeredThreshold) {
                            triggeredThreshold = true
                            NeotuneHaptics.playTick(view)
                        } else if (!crossed && triggeredThreshold) {
                            triggeredThreshold = false
                        }
                    },
                    onDragStopped = {
                        val finalOffset = offsetX.value
                        val chosenAction = when {
                            rightEnabled && finalOffset >= thresholdPx -> swipeRightAction
                            leftEnabled && finalOffset <= -thresholdPx -> swipeLeftAction
                            else -> SwipeSongAction.OFF
                        }
                        triggeredThreshold = false
                        if (chosenAction == SwipeSongAction.ADD_TO_QUEUE) {
                            viewModel.addToQueue(song)
                            Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                        } else if (chosenAction == SwipeSongAction.PLAY_NEXT) {
                            viewModel.playNext(song)
                            Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT).show()
                        }
                        scope.launch {
                            offsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            )
                        }
                    },
                ),
        ) {
            content()
        }
    }
}
