/*
 * Ported & adapted from BitChord (com.music.bitchord.ui.components.Skeletons), GPL-3.0-or-later.
 */
package com.example.neotune.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val SHIMMER_PERIOD_MS = 1400
private val BlockShape = RoundedCornerShape(12.dp)
private val LineShape = RoundedCornerShape(4.dp)

private val TitleWidths = listOf(0.72f, 0.56f, 0.64f)
private val SubtitleWidths = listOf(0.42f, 0.34f, 0.48f)

/**
 * Lightweight placeholder block whose shimmer sweep is read solely in the draw
 * phase and pauses while an enclosing list is scrolling via [LocalArtworkScrolling].
 */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = BlockShape,
) {
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.onSurfaceVariant
        .copy(alpha = 0.16f)
        .compositeOver(base)
    val motionAllowed = LocalArtworkMotion.current
    val isScrolling = LocalArtworkScrolling.current
    val frozenPhase = remember { mutableFloatStateOf(0.25f) }
    val sweep = if (motionAllowed) {
        rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(SHIMMER_PERIOD_MS, easing = LinearEasing)),
            label = "sweep",
        )
    } else {
        frozenPhase
    }

    val shimmerColors = remember(base, highlight) { listOf(base, highlight, base) }

    Box(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                onDrawBehind {
                    if (isScrolling()) {
                        drawRect(base)
                        return@onDrawBehind
                    }
                    val phase = sweep.value
                    frozenPhase.floatValue = phase
                    val band = size.width * 0.5f
                    val startX = -band + phase * (size.width + band * 2)
                    val brush = Brush.horizontalGradient(
                        colors = shimmerColors,
                        startX = startX,
                        endX = startX + band,
                    )
                    drawRect(brush)
                }
            },
    )
}

@Composable
private fun SkeletonLine(
    fraction: Float,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    ShimmerBox(
        modifier = modifier
            .fillMaxWidth(fraction)
            .height(height),
        shape = LineShape,
    )
}

@Composable
fun SectionHeaderSkeleton(index: Int = 0) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp)) {
        SkeletonLine(fraction = TitleWidths[index % TitleWidths.size] * 0.55f, height = 18.dp)
    }
}

/**
 * Matches [HomeCard] exact dimensions (150.dp square + 8.dp gap + two text
 * lines + 4.dp bottom padding) so replacing the skeleton causes zero layout shift.
 */
@Composable
fun ShelfCardsRowSkeleton(
    cardSize: Dp = 150.dp,
    cardCorner: Dp = 12.dp,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
    ) {
        items(3, key = { "skeleton_card:$it" }, contentType = { "skeleton_card" }) { card ->
            Column(
                Modifier
                    .width(cardSize)
                    .padding(bottom = 4.dp),
            ) {
                ShimmerBox(
                    modifier = Modifier.size(cardSize),
                    shape = RoundedCornerShape(cardCorner),
                )
                Spacer(Modifier.height(8.dp))
                SkeletonLine(fraction = TitleWidths[card % TitleWidths.size], height = 14.dp)
                Spacer(Modifier.height(5.dp))
                SkeletonLine(fraction = SubtitleWidths[card % SubtitleWidths.size], height = 12.dp)
            }
        }
    }
}

@Composable
fun ShelfSkeleton(index: Int = 0) {
    Column {
        Spacer(Modifier.height(20.dp))
        SectionHeaderSkeleton(index = index)
        ShelfCardsRowSkeleton()
    }
}

fun LazyListScope.feedMoreSkeleton() {
    item(key = "skeleton:more", contentType = "skeleton_shelf") {
        ShelfSkeleton(index = 0)
    }
}
