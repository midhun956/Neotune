/*
 * Ported from BitChord (com.music.bitchord.ui.components.ShelfRow), GPL-3.0-or-later.
 */
package com.example.neotune.ui.components

import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier

/**
 * Sideways-scrolling shelf adapting BitChord's [ShelfRow] pattern:
 * snaps to card boundaries on fling rather than stopping mid-card.
 */
@Composable
fun ShelfRow(
    contentPadding: PaddingValues,
    horizontalArrangement: Arrangement.Horizontal,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    flingBehavior: FlingBehavior = rememberSnapFlingBehavior(lazyListState = state),
    content: LazyListScope.() -> Unit,
) {
    // Disable nested IosOverscroll LayoutModifierNode layers inside horizontal carousels.
    CompositionLocalProvider(LocalOverscrollFactory provides null) {
        LazyRow(
            modifier = modifier,
            state = state,
            contentPadding = contentPadding,
            horizontalArrangement = horizontalArrangement,
            flingBehavior = flingBehavior,
            content = content,
        )
    }
}
