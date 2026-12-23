/*
 * Ported from BitChord (com.music.bitchord.ui.components.BottomFadeScrim), GPL-3.0-or-later.
 */
package com.example.neotune.ui.components

import androidx.compose.animation.core.EaseInCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

private val FADE_HEIGHT = 180.dp
private val FADE_HEIGHT_WITH_MINI_PLAYER = 254.dp
private val FADE_HEIGHT_DELTA = FADE_HEIGHT_WITH_MINI_PLAYER - FADE_HEIGHT
private const val STOPS = 16
private val TAP_GUARD_MARGIN = 8.dp

/**
 * The floor the floating bars sit on: the page's own colour, faded in from
 * nothing at the top to solid at the very bottom.
 */
@Composable
fun BottomFadeScrim(
    modifier: Modifier = Modifier,
    withMiniPlayer: Boolean = false,
    pageColor: Color = MaterialTheme.colorScheme.background,
) {
    val inset = floatingBarInsets.asPaddingValues().calculateBottomPadding()
    val maxHeight = inset + FADE_HEIGHT_WITH_MINI_PLAYER
    val animationSpeed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current
    val expandedProgress = animateFloatAsState(
        targetValue = if (withMiniPlayer) 1f else 0f,
        animationSpec = scaledTween(220, animationSpeed, reduceMotion),
        label = "bottomScrimOffset",
    )

    val brush = remember(pageColor) {
        Brush.verticalGradient(
            colorStops = Array(STOPS) { i ->
                val t = i / (STOPS - 1f)
                t to pageColor.copy(alpha = EaseInCubic.transform(t))
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(maxHeight)
            .graphicsLayer {
                translationY = FADE_HEIGHT_DELTA.toPx() * (1f - expandedProgress.value)
            }
            .background(brush),
    )
}

/**
 * A dead strip across the foot of the screen, as tall as the floating bars plus [TAP_GUARD_MARGIN],
 * so taps near the bars never click items scrolling underneath. [barsHeight] is read in layout only.
 */
@Composable
fun FloatingBarsTapGuard(
    barsHeight: () -> Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .layout { measurable, constraints ->
                val bars = barsHeight()
                val height = if (bars <= 0) 0 else (bars + TAP_GUARD_MARGIN.roundToPx())
                val placeable = measurable.measure(
                    Constraints.fixed(
                        width = constraints.maxWidth,
                        height = height.coerceAtMost(constraints.maxHeight),
                    ),
                )
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            },
    )
}
