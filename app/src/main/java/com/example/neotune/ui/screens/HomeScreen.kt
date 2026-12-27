package com.example.neotune.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import com.example.neotune.SongResult
import com.example.neotune.data.model.CARD_ART_PX
import com.example.neotune.data.model.HEADER_ART_PX
import com.example.neotune.data.model.ShelfItem
import com.example.neotune.data.model.artworkAt
import com.example.neotune.data.model.scaledArtPx
import com.example.neotune.ui.components.LocalAnimationSpeed
import com.example.neotune.ui.components.LocalArtworkMotion
import com.example.neotune.ui.components.LocalDockClearance
import com.example.neotune.ui.components.LocalReduceMotion
import com.example.neotune.ui.components.NeotuneHaptics
import com.example.neotune.ui.components.PausedWhileScrolling
import com.example.neotune.ui.components.ShelfCardsRowSkeleton
import com.example.neotune.ui.components.ShelfRow
import com.example.neotune.ui.components.lightweightLiquidGlass
import com.example.neotune.ui.components.mochyPressScale
import com.example.neotune.ui.components.scaledSpring
import com.example.neotune.ui.home.HeroEntry
import com.example.neotune.ui.home.HomeUiState
import com.example.neotune.ui.home.buildHeroEntries
import kotlin.math.abs

private val HomeCardShape = RoundedCornerShape(14.dp)
private val ThumbnailBorderColor = Color.White.copy(alpha = 0.08f)
private val HeroHeight = 396.dp
private const val MAX_HERO_ITEMS = 6

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    listState: LazyListState,
    rowStateFor: (String) -> LazyListState,
    onSongClick: (SongResult) -> Unit,
    onSongLongClick: (SongResult) -> Unit,
    onChartClick: (String) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    artworkMotion: Boolean = true,
    likedSongs: List<SongResult> = emptyList(),
    playlists: Map<String, List<SongResult>> = emptyMap(),
    playCounts: Map<String, Int> = emptyMap(),
) {
    val density = LocalDensity.current.density
    val cardArtPx = remember(density) { scaledArtPx(CARD_ART_PX, density) }
    val heroArtPx = remember(density) { scaledArtPx(HEADER_ART_PX, density) }

    val heroEntries = remember(
        state.featuredSong,
        state.recentTracks,
        state.quickPicksSongs,
        state.trendingSongs,
        likedSongs,
        playlists,
        playCounts,
    ) {
        buildHeroEntries(
            featuredSong = state.featuredSong,
            recentTracks = state.recentTracks,
            quickPicksSongs = state.quickPicksSongs,
            trendingSongs = state.trendingSongs,
            likedSongs = likedSongs,
            playlists = playlists,
            playCounts = playCounts,
            maxItems = MAX_HERO_ITEMS,
        )
    }

    val trendingRowState = rowStateFor("trending:${state.chartCountry}")
    val quickPicksRowState = rowStateFor("quick_picks:${state.chartCountry}")
    val recentRowState = rowStateFor("recent")
    val chartsRowState = rowStateFor("charts:${state.chartCountry}")

    val showHero by com.example.neotune.data.settings.AppSettings.showHomeHeroSection.collectAsStateWithLifecycle()

    CompositionLocalProvider(LocalArtworkMotion provides artworkMotion) {
        PausedWhileScrolling(listState) {
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = "home_pull_to_refresh" },
            ) {
                CompositionLocalProvider(LocalOverscrollFactory provides null) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .semantics { contentDescription = "home_feed_list" },
                    ) {
                        if (showHero) {
                            item(key = "home_hero_carousel", contentType = "hero") {
                                HomeHeroCarousel(
                                    entries = heroEntries,
                                    artPx = heroArtPx,
                                    onSongClick = onSongClick,
                                    onSongLongClick = onSongLongClick,
                                    onSearchClick = onSearchClick,
                                    onSettingsClick = onSettingsClick,
                                )
                            }
                        } else {
                            item(key = "home_compact_header", contentType = "header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Home",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        IconButton(
                                            onClick = onSearchClick,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .lightweightLiquidGlass(
                                                    shape = CircleShape,
                                                    fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                ),
                                        ) {
                                            Icon(Icons.Filled.Search, contentDescription = "Search", modifier = Modifier.size(20.dp))
                                        }
                                        IconButton(
                                            onClick = onSettingsClick,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .lightweightLiquidGlass(
                                                    shape = CircleShape,
                                                    fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                ),
                                        ) {
                                            Icon(Icons.Filled.Settings, contentDescription = "Settings", modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }

                        if (state.quickPicksSongs.isNotEmpty() || state.isLoadingQuickPicks) {
                            item(key = "home_quick_picks", contentType = "carousel") {
                                Column {
                                    Spacer(Modifier.height(12.dp))
                                    SectionHeader("Quick picks")
                                    if (state.quickPicksSongs.isEmpty()) {
                                        ShelfCardsRowSkeleton()
                                    } else {
                                        HomeCarousel(
                                            songs = state.quickPicksSongs,
                                            listState = quickPicksRowState,
                                            artPx = cardArtPx,
                                            carouselDescription = "quick_picks_carousel",
                                            onSongClick = onSongClick,
                                            onSongLongClick = onSongLongClick,
                                        )
                                    }
                                }
                            }
                        }

                        if (state.recentTracks.isNotEmpty()) {
                            item(key = "home_recent", contentType = "carousel") {
                                Column {
                                    Spacer(Modifier.height(20.dp))
                                    SectionHeader("Keep listening")
                                    HomeCarousel(
                                        songs = state.recentTracks,
                                        listState = recentRowState,
                                        artPx = cardArtPx,
                                        carouselDescription = "recent_carousel",
                                        onSongClick = onSongClick,
                                        onSongLongClick = onSongLongClick,
                                    )
                                }
                            }
                        }

                        if (state.regionalPlaylists.isNotEmpty()) {
                            item(key = "home_charts", contentType = "charts_carousel") {
                                Column {
                                    Spacer(Modifier.height(20.dp))
                                    SectionHeader("More charts")
                                    PausedWhileScrolling(chartsRowState) {
                                        ShelfRow(
                                            state = chartsRowState,
                                            contentPadding = PaddingValues(horizontal = 20.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            items(
                                                items = state.regionalPlaylists,
                                                key = { chart -> chart.browseId ?: chart.title },
                                                contentType = { "chart_card" },
                                            ) { chart ->
                                                HomeChartCard(
                                                    chart = chart,
                                                    artPx = cardArtPx,
                                                    onChartClick = onChartClick,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "home_trending_header", contentType = "section_header") {
                            Column {
                                Spacer(Modifier.height(20.dp))
                                SectionHeader("Trending")
                            }
                        }

                        item(key = "home_trending_carousel", contentType = "carousel") {
                            when {
                                state.trendingSongs.isNotEmpty() -> HomeCarousel(
                                    songs = state.trendingSongs,
                                    listState = trendingRowState,
                                    artPx = cardArtPx,
                                    carouselDescription = "trending_carousel",
                                    onSongClick = onSongClick,
                                    onSongLongClick = onSongLongClick,
                                )
                                state.isLoadingTrending -> ShelfCardsRowSkeleton()
                                else -> Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        state.trendingError ?: "Trending tracks are unavailable.",
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(onClick = onRetry) { Text("Retry") }
                                }
                            }
                        }

                        item(key = "home_clearance", contentType = "clearance") {
                            HomeDockClearanceSpacer()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDockClearanceSpacer() {
    Spacer(Modifier.height(24.dp + LocalDockClearance.current.value))
}

@Composable
private fun rememberHomeArtworkRequest(url: String?, artPx: Int): ImageRequest? {
    val context = LocalContext.current
    return remember(context, url, artPx) {
        url.artworkAt(artPx)?.let { artwork ->
            ImageRequest.Builder(context)
                .data(artwork)
                .size(artPx)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
}

/**
 * Full-bleed edge-to-edge swipeable hero carousel inspired by Mochy Music:
 * artwork fades seamlessly into the page background with subtle parallax motion,
 * floating top chrome, a pill Play CTA, and animated capsule indicators.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeHeroCarousel(
    entries: List<HeroEntry>,
    artPx: Int,
    onSongClick: (SongResult) -> Unit,
    onSongLongClick: (SongResult) -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val isLight = backgroundColor.luminance() > 0.5f
    val heroTextColor = if (isLight) Color(0xFF111111) else Color.White
    val heroMutedColor = heroTextColor.copy(alpha = 0.78f)
    val dotActiveColor = if (isLight) Color(0xFF111111) else Color.White
    val dotInactiveColor = dotActiveColor.copy(alpha = 0.34f)
    val playContainer = if (isLight) Color(0xFF111111).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.88f)
    val playContent = if (isLight) Color.White else Color.Black
    val speed = LocalAnimationSpeed.current
    val reduceMotion = LocalReduceMotion.current

    val bottomScrim = remember(backgroundColor) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.34f to backgroundColor.copy(alpha = 0.12f),
            0.62f to backgroundColor.copy(alpha = 0.62f),
            0.84f to backgroundColor.copy(alpha = 0.92f),
            1.0f to backgroundColor,
        )
    }
    val topScrim = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.44f),
            1.0f to Color.Transparent,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(HeroHeight)
            .clipToBounds()
            .background(backgroundColor),
    ) {
        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                backgroundColor,
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Welcome to NeoTune",
                    style = MaterialTheme.typography.labelLarge,
                    color = heroMutedColor,
                )
                Text(
                    text = "Find your next song",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = heroTextColor,
                )
                val searchInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = onSearchClick,
                    shape = RoundedCornerShape(50),
                    interactionSource = searchInteraction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = playContainer,
                        contentColor = playContent,
                    ),
                    modifier = Modifier.mochyPressScale(searchInteraction, 0.94f),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Search music", fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { entries.size })
            val view = LocalView.current

            // Layer 1: Full-bleed swipeable artwork with Mochy parallax strictly clipped to bounds
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .semantics { contentDescription = "home_hero_pager" },
                key = { page -> entries[page].song.videoId },
                beyondViewportPageCount = 1,
            ) { page ->
                val entry = entries[page]
                val artwork = rememberHomeArtworkRequest(entry.song.thumbnailUrl, artPx)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .combinedClickable(
                            onClick = { onSongClick(entry.song) },
                            onLongClick = {
                                NeotuneHaptics.playLongPress(view)
                                onSongLongClick(entry.song)
                            },
                        ),
                ) {
                    if (artwork != null) {
                        AsyncImage(
                            model = artwork,
                            contentDescription = entry.song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                                    val baseScale = if (reduceMotion) 1f else 1.08f
                                    scaleX = baseScale
                                    scaleY = baseScale
                                    translationX = if (reduceMotion) 0f else {
                                        (pageOffset * size.width * 0.28f)
                                            .coerceIn(-size.width * 0.35f, size.width * 0.35f)
                                    }
                                },
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.size(64.dp),
                            )
                        }
                    }
                }
            }

            // Layer 2: Pinned seamless gradient scrims so the bottom seam never tears during swipes
            Box(
                Modifier
                    .fillMaxSize()
                    .background(bottomScrim),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .align(Alignment.TopCenter)
                    .background(topScrim),
            )

            // Layer 3: Text & Play CTA overlay crossfading smoothly inside the clipped hero bounds
            val currentIdx = pagerState.currentPage.coerceIn(0, entries.lastIndex)
            val fraction = pagerState.currentPageOffsetFraction
            val activeEntry = entries[currentIdx]
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp, top = 8.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .graphicsLayer {
                            if (!reduceMotion) {
                                val absOffset = abs(fraction)
                                alpha = (1f - absOffset * 1.45f).coerceIn(0f, 1f)
                                translationX = fraction * -20.dp.toPx()
                                translationY = -absOffset * 5.dp.toPx()
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = activeEntry.eyebrow,
                        style = MaterialTheme.typography.labelLarge,
                        color = heroMutedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = activeEntry.song.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = heroTextColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    activeEntry.song.artist?.takeIf { it.isNotBlank() }?.let { artist ->
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = heroMutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    val playInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = { onSongClick(activeEntry.song) },
                        shape = RoundedCornerShape(50),
                        interactionSource = playInteraction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = playContainer,
                            contentColor = playContent,
                        ),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                        modifier = Modifier.mochyPressScale(playInteraction, 0.94f),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (entries.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(entries.size) { index ->
                        val active = pagerState.currentPage == index
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 18.dp else 6.dp,
                            animationSpec = scaledSpring(
                                dampingRatio = 0.72f,
                                baseStiffness = 380f,
                                speed = speed,
                                reduceMotion = reduceMotion,
                            ),
                            label = "heroDotWidth",
                        )
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(if (active) dotActiveColor else dotInactiveColor),
                        )
                    }
                }
            }
        }

        // Floating top bar over the hero artwork
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "NeoTune",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (entries.isEmpty() && isLight) Color.Black else Color.White,
            )
            val settingsInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .mochyPressScale(settingsInteraction, 0.9f)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.38f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(
                    onClick = onSettingsClick,
                    interactionSource = settingsInteraction,
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeChartCard(
    chart: ShelfItem,
    artPx: Int,
    onChartClick: (String) -> Unit,
) {
    val artwork = rememberHomeArtworkRequest(chart.thumbnailUrl, artPx)
    val onClick = remember(chart.browseId, onChartClick) {
        {
            chart.browseId?.let(onChartClick)
            Unit
        }
    }
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        Modifier
            .width(150.dp)
            .mochyPressScale(interactionSource, 0.96f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            Modifier
                .size(150.dp)
                .clip(HomeCardShape)
                .border(0.5.dp, ThumbnailBorderColor, HomeCardShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (artwork != null) {
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(Icons.Default.Album, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            chart.title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    val baseStyle = MaterialTheme.typography.titleMedium
    val style = remember(baseStyle) { baseStyle.copy(fontWeight = FontWeight.Bold) }
    Text(
        title,
        style = style,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
    )
}

@Composable
private fun HomeCarousel(
    songs: List<SongResult>,
    listState: LazyListState,
    artPx: Int,
    carouselDescription: String,
    onSongClick: (SongResult) -> Unit,
    onSongLongClick: (SongResult) -> Unit,
) {
    PausedWhileScrolling(listState) {
        ShelfRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.semantics { contentDescription = carouselDescription },
        ) {
            items(
                items = songs,
                key = { song -> song.videoId },
                contentType = { "song_card" },
            ) { song ->
                val cardClick = remember(song, onSongClick) { { onSongClick(song) } }
                val cardLongClick = remember(song, onSongLongClick) { { onSongLongClick(song) } }
                HomeCard(
                    song = song,
                    artPx = artPx,
                    onClick = cardClick,
                    onLongClick = cardLongClick,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeCard(song: SongResult, artPx: Int, onClick: () -> Unit, onLongClick: () -> Unit) {
    val view = LocalView.current
    val handleLongClick = remember(view, onLongClick) {
        {
            NeotuneHaptics.playLongPress(view)
            onLongClick()
        }
    }
    val artwork = rememberHomeArtworkRequest(song.thumbnailUrl, artPx)
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .width(150.dp)
            .mochyPressScale(interactionSource, 0.96f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = handleLongClick,
            )
            .padding(bottom = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(150.dp)
                .clip(HomeCardShape)
                .border(0.5.dp, ThumbnailBorderColor, HomeCardShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (artwork != null) {
                AsyncImage(
                    model = artwork,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HomeCardCaption(song.title, song.artist.orEmpty())
    }
}

@Composable
private fun HomeCardCaption(title: String, artist: String) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val artistColor = remember(onSurface) { onSurface.copy(alpha = 0.6f) }
    Spacer(Modifier.height(8.dp))
    Text(
        title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        artist,
        style = MaterialTheme.typography.bodySmall,
        color = artistColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
