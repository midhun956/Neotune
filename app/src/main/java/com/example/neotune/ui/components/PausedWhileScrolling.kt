/*
 * Ported from BitChord (com.music.bitchord.ui.screens.PausedWhileScrolling), GPL-3.0-or-later.
 */
package com.example.neotune.ui.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/** Whether continuous artwork/shimmer motion on the current feed is permitted. */
val LocalArtworkMotion = compositionLocalOf { true }

/**
 * Whether any enclosing scrollable container is actively scrolling or flinging.
 * Provided as a lambda rather than a boolean value so starting/ending a scroll
 * does not recompose the entire subtree — animated readers poll it in draw or
 * coroutine phases.
 */
val LocalArtworkScrolling = staticCompositionLocalOf<() -> Boolean> { { false } }

/** Adds [state.isScrollInProgress] to [LocalArtworkScrolling] for [content]. */
@Composable
fun PausedWhileScrolling(
    state: ScrollableState,
    content: @Composable () -> Unit,
) {
    val outer = LocalArtworkScrolling.current
    val scrolling = remember(outer, state) { { outer() || state.isScrollInProgress } }
    CompositionLocalProvider(LocalArtworkScrolling provides scrolling, content = content)
}
