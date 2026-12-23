/*
 * Ported from BitChord (com.music.bitchord.ui.components.GlassNavBar), GPL-3.0-or-later.
 */
package com.example.neotune.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.neotune.data.model.ROW_ART_PX
import com.example.neotune.data.model.Song
import com.example.neotune.ui.utils.ArtworkImage
import com.example.neotune.ui.components.floatingtabbar.FloatingTabBar
import com.example.neotune.ui.components.floatingtabbar.FloatingTabBarDefaults
import com.example.neotune.ui.components.floatingtabbar.FloatingTabBarScrollConnection
import com.example.neotune.ui.haptics.Haptic
import com.example.neotune.ui.haptics.rememberHaptics

/**
 * BitChord's Liquid Glass floating navigation bar + integrated now-playing pill.
 * Uses [FloatingTabBar], [Modifier.liquidGlass], and [LocalAppBackdrop] on API 31+,
 * and falls back cleanly on older Android versions or when Liquid Glass is disabled.
 */
@Composable
fun GlassNavBar(
    miniModifier: Modifier,
    tabs: List<BottomTab>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    scrollConnection: FloatingTabBarScrollConnection,
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit,
    onPull: (Float) -> Unit,
    onPullEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onActiveTabTap: () -> Unit = {},
    onPillAnimatingChanged: (Boolean) -> Unit = {},
) {
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val contentColor = glassContentColor()
    val selectedColor = contentColor
    val unselectedColor = contentColor.copy(alpha = 0.65f)
    val haptics = rememberHaptics()
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    val standaloneIndex = tabs.lastIndex
    val animationSpeed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current

    val useLiveGlass = LocalLiveBackdropActive.current
    val surfaceFallback = MaterialTheme.colorScheme.surface
    val glassSurface: @Composable () -> Modifier = remember(useLiveGlass, pillShape, surfaceFallback) {
        {
            if (useLiveGlass) {
                Modifier.liquidGlass(shape = pillShape)
            } else {
                Modifier.lightweightLiquidGlass(shape = pillShape, fallbackColor = surfaceFallback)
            }
        }
    }

    FloatingTabBar(
        selectedTabKey = selectedIndex,
        scrollConnection = scrollConnection,
        modifier = modifier
            .windowInsetsPadding(floatingBarInsets)
            .padding(horizontal = NAV_BAR_GUTTER)
            .padding(bottom = NAV_BAR_LIFT)
            .fillMaxWidth(),
        tabBarContentModifier = glassSurface,
        onPillAnimatingChanged = onPillAnimatingChanged,
        inlineAccessory = song?.let { current ->
            { accessoryModifier, _ ->
                GlassNowPlaying(
                    song = current,
                    isInline = true,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    contentColor = contentColor,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onExpand = onExpand,
                    onPull = onPull,
                    onPullEnd = onPullEnd,
                    modifier = accessoryModifier.then(miniModifier).then(glassSurface()),
                )
            }
        },
        expandedAccessory = song?.let { current ->
            { accessoryModifier, _ ->
                GlassNowPlaying(
                    song = current,
                    isInline = false,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    contentColor = contentColor,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onExpand = onExpand,
                    onPull = onPull,
                    onPullEnd = onPullEnd,
                    modifier = accessoryModifier.fillMaxWidth().then(miniModifier).then(glassSurface()),
                )
            }
        },
        colors = FloatingTabBarDefaults.colors(
            backgroundColor = Color.Transparent,
            accessoryBackgroundColor = Color.Transparent,
            indicatorColor = glassIndicatorColor(),
        ),
        elevations = FloatingTabBarDefaults.elevations(
            inlineElevation = 0.dp,
            expandedElevation = 0.dp,
        ),
        sizes = FloatingTabBarDefaults.sizes(
            tabBarContentPadding = PaddingValues(PILL_INSET),
            tabExpandedContentPadding = PaddingValues(vertical = TAB_VERTICAL_PADDING),
            inlineComponentSpacing = INLINE_SPACING,
            inlineBarPadding = PaddingValues(
                start = INLINE_GUTTER - NAV_BAR_GUTTER,
                end = INLINE_GUTTER - NAV_BAR_GUTTER,
                bottom = INLINE_LIFT,
            ),
        ),
        contentKey = remember(selectedIndex, tabs, contentColor, animationSpeed, reduceMotion) {
            listOf(selectedIndex, tabs, contentColor, animationSpeed, reduceMotion)
        },
        mergeStandaloneWhenExpanded = true,
    ) {
        tabs.forEachIndexed { index, tab ->
            val isSelected = index == selectedIndex
            val targetTint = if (isSelected) selectedColor else unselectedColor
            val onClick = {
                if (isSelected) {
                    onActiveTabTap()
                } else {
                    haptics.play(Haptic.Select)
                }
                currentOnTabSelected(index)
            }
            val icon = @Composable {
                val animatedTint by animateColorAsState(
                    targetValue = targetTint,
                    animationSpec = scaledTween(200, animationSpeed, reduceMotion),
                    label = "tabIconTint",
                )
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = animatedTint,
                    modifier = Modifier.size(TAB_ICON_SIZE),
                )
            }
            val title = @Composable {
                val animatedTint by animateColorAsState(
                    targetValue = targetTint,
                    animationSpec = scaledTween(200, animationSpeed, reduceMotion),
                    label = "tabLabelTint",
                )
                Text(
                    text = tab.label,
                    style = tabLabelStyle(),
                    color = animatedTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = TAB_ICON_LABEL_GAP),
                )
            }
            // Disable Material ripple indication on glass tabs so no extra grey pill appears
            // underneath (or inside the refracted layer of) the shifting Liquid Glass pill.
            if (index == standaloneIndex) {
                standaloneTab(
                    key = index,
                    icon = icon,
                    onClick = onClick,
                    indication = null,
                    title = title,
                )
            } else {
                tab(
                    key = index,
                    icon = icon,
                    title = title,
                    onClick = onClick,
                    indication = null,
                )
            }
        }
    }
}

@Composable
private fun GlassNowPlaying(
    song: Song,
    isInline: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    contentColor: Color,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit,
    onPull: (Float) -> Unit,
    onPullEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val pressSource = remember { MutableInteractionSource() }
    val isPressed by pressSource.collectIsPressedAsState()
    val animationSpeed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 1.035f else 1f,
        animationSpec = scaledSpring(
            dampingRatio = 0.68f,
            baseStiffness = Spring.StiffnessMediumLow,
            speed = animationSpeed,
            reduceMotion = reduceMotion,
        ),
        label = "accessoryPressScale",
    )

    val typography = MaterialTheme.typography
    val titleStyle = remember(typography) {
        typography.titleMedium.copy(
            fontSize = ACCESSORY_TITLE_SIZE,
            fontWeight = ACCESSORY_TITLE_WEIGHT,
            letterSpacing = ACCESSORY_TITLE_TRACKING,
        )
    }
    val artistStyle = remember(typography) {
        typography.bodyMedium.copy(
            fontSize = ACCESSORY_ARTIST_SIZE,
            letterSpacing = ACCESSORY_ARTIST_TRACKING,
        )
    }
    val glyphSlot = if (isInline) 32.dp else 40.dp
    val glyphSize = if (isInline) 24.dp else EXPANDED_GLYPH_SIZE

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .draggable(state = rememberDraggableState(onPull), orientation = Orientation.Vertical,
                onDragStopped = { onPullEnd(it) })
            .clickable(
                interactionSource = pressSource,
                indication = null,
                onClick = {
                    haptics.play(Haptic.Expand)
                    onExpand()
                },
            )
            .padding(
                horizontal = if (isInline) 10.dp else 14.dp,
                vertical = if (isInline) 6.dp else 8.dp,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val artUrl = song.thumbnailUrl
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(ACCESSORY_ART_SIZE)
                    .clip(RoundedCornerShape(ACCESSORY_ART_CORNER))
                    .background(contentColor.copy(alpha = 0.1f)),
            ) {
                if (!artUrl.isNullOrBlank()) {
                    ArtworkImage(
                        url = artUrl,
                        basePx = ROW_ART_PX,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = contentColor.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(Modifier.width(if (isInline) 8.dp else 12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = titleStyle,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (song.artist.isNotBlank()) {
                    Text(
                        text = song.artist,
                        style = artistStyle,
                        color = contentColor.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(4.dp))

            if (isLoading) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(glyphSlot)) {
                    CircularProgressIndicator(
                        color = contentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(if (isInline) 18.dp else 20.dp),
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        haptics.play(if (isPlaying) Haptic.Pause else Haptic.Resume)
                        onPlayPause()
                    },
                    modifier = Modifier.size(glyphSlot),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = contentColor,
                        modifier = Modifier.size(glyphSize),
                    )
                }
            }

            if (!isInline) {
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        haptics.play(Haptic.SkipNext)
                        onNext()
                    },
                    modifier = Modifier.size(glyphSlot),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = contentColor,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

private val INLINE_GUTTER = 28.dp
private val INLINE_SPACING = 14.dp
private val INLINE_LIFT = 7.dp
private val ACCESSORY_TITLE_SIZE = 13.sp
private val ACCESSORY_TITLE_WEIGHT = FontWeight.W700
private val ACCESSORY_TITLE_TRACKING = 0.15.sp
private val ACCESSORY_ARTIST_SIZE = 12.sp
private val ACCESSORY_ARTIST_TRACKING = 0.35.sp
private val ACCESSORY_ART_SIZE = 30.4.dp
private val ACCESSORY_ART_CORNER = 5.7.dp
private val EXPANDED_GLYPH_SIZE = 29.dp
