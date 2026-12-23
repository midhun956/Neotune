package com.example.neotune.ui.components

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt

/**
 * Global animation speed multiplier (0.5x = slower/silky, 1.0x = normal, 2.0x = fast).
 * Provided at app root from [com.example.neotune.data.settings.AppSettings.animationSpeed].
 */
val LocalAnimationSpeed = compositionLocalOf { 1f }

/**
 * Whether reduced motion is active, provided from
 * [com.example.neotune.data.settings.AppSettings.reduceAnimation].
 */
val LocalReduceMotion = compositionLocalOf { false }

/** Converts a base duration in ms using the active speed multiplier (2.0x = half duration). */
fun scaledDurationMs(baseMs: Int, speed: Float, reduceMotion: Boolean = false): Int {
    if (reduceMotion) return 0
    val safeSpeed = speed.coerceIn(0.5f, 2.0f)
    return (baseMs / safeSpeed).roundToInt().coerceAtLeast(1)
}

/**
 * Time-scales a spring while preserving its exact damping ratio:
 * scaling speed by `s` scales stiffness by `s^2`.
 */
fun <T> scaledSpring(
    dampingRatio: Float = Spring.DampingRatioNoBouncy,
    baseStiffness: Float = Spring.StiffnessMediumLow,
    speed: Float = 1f,
    reduceMotion: Boolean = false,
): FiniteAnimationSpec<T> {
    if (reduceMotion) return snap()
    val safeSpeed = speed.coerceIn(0.5f, 2.0f)
    return spring(
        dampingRatio = dampingRatio,
        stiffness = baseStiffness * safeSpeed * safeSpeed,
    )
}

/** Builds a tween scaled by the user's animation speed multiplier. */
fun <T> scaledTween(
    baseMs: Int,
    speed: Float = 1f,
    reduceMotion: Boolean = false,
    easing: Easing = FastOutSlowInEasing,
): FiniteAnimationSpec<T> {
    if (reduceMotion) return snap()
    return tween(
        durationMillis = scaledDurationMs(baseMs, speed, reduceMotion),
        easing = easing,
    )
}

/** Format an animation speed multiplier nicely for Settings labels (e.g. "1.0×", "1.25×"). */
fun formatAnimationSpeed(speed: Float): String {
    val rounded = (speed * 20f).roundToInt() / 20f
    return if (rounded % 1f == 0f) {
        "${rounded.toInt()}.0×"
    } else if ((rounded * 10f) % 1f == 0f) {
        String.format(java.util.Locale.US, "%.1f×", rounded)
    } else {
        String.format(java.util.Locale.US, "%.2f×", rounded)
    }
}

/**
 * Subtle spring press-scale feedback inspired by Mochy Music's fluid touch response.
 * Reads scale strictly inside [graphicsLayer] so pressing never triggers relayout.
 */
@Composable
fun Modifier.mochyPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current
    val scale = animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) pressedScale else 1f,
        animationSpec = scaledSpring(
            dampingRatio = 0.68f,
            baseStiffness = 520f,
            speed = speed,
            reduceMotion = reduceMotion,
        ),
        label = "mochyPressScale",
    )
    return graphicsLayer {
        val s = scale.value
        scaleX = s
        scaleY = s
    }
}
